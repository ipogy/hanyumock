package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.ExamMode
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSection
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.ExamStage
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.HskPart
import java.io.File
import java.util.UUID
import kotlin.random.Random

/** Summary of unique reusable questions available across previously generated sessions. */
data class ExistingPoolSummary(val totalQuestions: Int = 0, val countByPart: Map<HskPart, Int> = emptyMap()) {
    fun countForPart(part: HskPart): Int = countByPart[part] ?: 0
}

/**
 * Deduplicates and samples existing generated questions by cohesive [ExamQuestion.setGroupId]
 * so users can launch zero-cost random drills or full mock exams from previously saved questions.
 */
object ExistingQuestionBankEngine {
    /** Returns true if cached listening audio files for this question currently exist on disk. */
    fun hasAudioFilesOnDisk(question: ExamQuestion): Boolean {
        val spec = question.audioSpec
        val paths = if (spec == null) {
            emptyList()
        } else {
            (listOfNotNull(spec.mainAudioPath) + spec.optionAudioPaths + spec.segmentAudioPaths)
                .filter { it.isNotBlank() }
        }
        return question.section != ExamSection.LISTENING || (paths.isNotEmpty() && paths.all { File(it).exists() })
    }

    fun summarizePool(
        sessions: List<ExamSessionState>,
        questionValidator: (ExamQuestion) -> Boolean = { true }
    ): ExistingPoolSummary {
        val groupedByPart = collectUniqueGroupsByPart(sessions, questionValidator)
        val counts = HskPart.entries.associateWith { part ->
            groupedByPart[part].orEmpty().sumOf { it.size }
        }
        return ExistingPoolSummary(
            totalQuestions = counts.values.sum(),
            countByPart = counts
        )
    }

    fun buildRandomPartPracticeSession(
        part: HskPart,
        sessions: List<ExamSessionState>,
        nowMs: Long,
        sessionId: String = UUID.randomUUID().toString(),
        questionValidator: (ExamQuestion) -> Boolean = { true },
        random: Random = Random.Default
    ): ExamSessionState? {
        val groups = collectUniqueGroupsByPart(sessions, questionValidator)[part].orEmpty()
        val blueprint = HskBlueprint.partPractice(part)
        val selected = takeGroupsUpToLimit(prioritizeAndShuffle(groups, random), blueprint.totalQuestions)
            .flatten()
            .let { renumberUnitQuestions(it, ExamUnit.UNIT_1, startGlobalNumber = 1) }
        val isReading = part.section == ExamSection.READING
        return selected.takeIf { it.isNotEmpty() }?.let { picked ->
            ExamSessionState(
                sessionId = sessionId,
                title = "${part.labelJa}・既存問題ランダム",
                mode = ExamMode.PART_PRACTICE,
                createdAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                stage = ExamStage.GENERATING_L_U1,
                practicePart = part,
                listeningUnit1 = if (isReading) emptyList() else picked,
                readingUnit1 = if (isReading) picked else emptyList(),
                readingRemainingSeconds = if (isReading) blueprint.timeLimitSeconds else 0,
                useExistingPoolOnly = true
            )
        }
    }

    fun buildRandomMockSession(
        sessions: List<ExamSessionState>,
        nowMs: Long,
        sessionId: String = UUID.randomUUID().toString(),
        questionValidator: (ExamQuestion) -> Boolean = { true },
        random: Random = Random.Default
    ): ExamSessionState? {
        val pools = collectUniqueGroupsByPart(sessions, questionValidator)
            .mapValues { (_, groups) -> prioritizeAndShuffle(groups, random).toMutableList() }
        val l1Raw = drainForBlueprint(HskBlueprint.listeningUnit1, pools)
        val l2Raw = drainForBlueprint(HskBlueprint.listeningUnit2, pools)
        val r1Raw = drainForBlueprint(HskBlueprint.readingUnit1, pools)
        val r2Raw = drainForBlueprint(HskBlueprint.readingUnit2, pools)
        if (listOf(l1Raw, l2Raw, r1Raw, r2Raw).all { it.isEmpty() }) return null

        val l1 = renumberUnitQuestions(l1Raw, ExamUnit.UNIT_1, startGlobalNumber = 1)
        val l2 = renumberUnitQuestions(l2Raw, ExamUnit.UNIT_2, startGlobalNumber = l1.size + 1)
        val r1 = renumberUnitQuestions(r1Raw, ExamUnit.UNIT_1, startGlobalNumber = l1.size + l2.size + 1)
        val r2 = renumberUnitQuestions(r2Raw, ExamUnit.UNIT_2, startGlobalNumber = l1.size + l2.size + r1.size + 1)
        return ExamSessionState(
            sessionId = sessionId,
            title = "HSK形式 模拟考试（既存問題ランダム）",
            mode = ExamMode.MOCK_EXAM,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs,
            stage = ExamStage.GENERATING_L_U1,
            listeningUnit1 = l1,
            listeningUnit2 = l2,
            readingUnit1 = r1,
            readingUnit2 = r2,
            readingRemainingSeconds = if (r1.isNotEmpty()) HskBlueprint.readingUnit1.timeLimitSeconds else 0,
            useExistingPoolOnly = true
        )
    }

    private fun collectUniqueGroupsByPart(
        sessions: List<ExamSessionState>,
        questionValidator: (ExamQuestion) -> Boolean
    ): Map<HskPart, List<List<ExamQuestion>>> {
        val uniqueGroups = LinkedHashMap<String, List<ExamQuestion>>()
        sessions.forEach { session ->
            val groups = session.allQuestions().groupBy { "${it.part.name}_${it.setGroupId}" }.values
            groups.forEach { group ->
                if (group.isNotEmpty() && group.all(questionValidator)) {
                    val key = groupFingerprint(group)
                    val existing = uniqueGroups[key]
                    val existingHasAudio = existing?.all(::hasAudioFilesOnDisk) == true
                    if (existing == null || (!existingHasAudio && group.all(::hasAudioFilesOnDisk))) {
                        uniqueGroups[key] = group
                    }
                }
            }
        }
        return uniqueGroups.values.groupBy { it.first().part }
    }

    private fun prioritizeAndShuffle(groups: List<List<ExamQuestion>>, random: Random): List<List<ExamQuestion>> {
        val withAudio = groups.filter { it.all(::hasAudioFilesOnDisk) }.shuffled(random)
        val withoutAudio = groups.filterNot { it.all(::hasAudioFilesOnDisk) }.shuffled(random)
        return withAudio + withoutAudio
    }

    private fun drainForBlueprint(
        blueprint: UnitBlueprint,
        pools: Map<HskPart, MutableList<List<ExamQuestion>>>
    ): List<ExamQuestion> {
        val result = mutableListOf<ExamQuestion>()
        val targets = listOf(
            HskPart.LISTENING_1 to blueprint.l1Count,
            HskPart.LISTENING_2 to blueprint.l2Passages * HskBlueprint.QUESTIONS_PER_LISTENING_PASSAGE,
            HskPart.LISTENING_3 to blueprint.l3Interviews * HskBlueprint.QUESTIONS_PER_INTERVIEW,
            HskPart.READING_1 to blueprint.r1Count,
            HskPart.READING_2 to blueprint.r2Sets * HskBlueprint.QUESTIONS_PER_SENTENCE_FILL_SET,
            HskPart.READING_3 to blueprint.r3Passages * HskBlueprint.QUESTIONS_PER_READING_PASSAGE
        )
        targets.forEach { (part, targetCount) ->
            if (targetCount > 0) {
                val pool = pools[part] ?: return@forEach
                val picked = takeGroupsUpToLimit(pool, targetCount)
                pool.removeAll(picked.toSet())
                result += picked.flatten()
            }
        }
        return result
    }

    private fun takeGroupsUpToLimit(groups: List<List<ExamQuestion>>, maxQuestions: Int): List<List<ExamQuestion>> {
        val picked = mutableListOf<List<ExamQuestion>>()
        var count = 0
        for (group in groups) {
            if (count == 0 || count + group.size <= maxQuestions) {
                picked += group
                count += group.size
            }
            if (count >= maxQuestions) break
        }
        return picked
    }

    private fun renumberUnitQuestions(
        questions: List<ExamQuestion>,
        unit: ExamUnit,
        startGlobalNumber: Int
    ): List<ExamQuestion> {
        val groupIdMap = mutableMapOf<String, String>()
        return questions.mapIndexed { idx, q ->
            val oldGroupKey = "${q.part.name}_${q.setGroupId}"
            val freshGroupId = groupIdMap.getOrPut(oldGroupKey) { "pool_${q.part.number}_${UUID.randomUUID()}" }
            q.copy(
                questionId = "pool_q_${UUID.randomUUID()}",
                setGroupId = freshGroupId,
                unit = unit,
                indexInUnit = idx,
                globalNumber = startGlobalNumber + idx
            )
        }
    }

    private fun groupFingerprint(group: List<ExamQuestion>): String {
        val head = group.first()
        val turnsSig = head.listeningTurns.joinToString("|") { it.text.trim() }
        val qsSig = group.joinToString("||") { q ->
            val opts = q.options.joinToString("/") { it.text.trim() }
            "${q.prompt.trim()}::$opts"
        }
        return "${head.part.name}#$turnsSig#$qsSig"
    }
}
