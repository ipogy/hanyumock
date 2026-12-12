package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.ExamMode
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.ExamStage
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.QuestionOption
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExistingQuestionBankEngineTest {
    @Test
    fun summarizePool_deduplicatesIdenticalGroupsAcrossSessions() {
        val q1 = makeQuestion("p5_1", HskPart.READING_1, "Prompt 1")
        val q2 = makeQuestion("p5_2", HskPart.READING_1, "Prompt 2")
        val s1 = makeSession("s1", readingU1 = listOf(q1, q2))
        val s2 = makeSession("s2", readingU1 = listOf(q1.copy(questionId = "dup_1"), q2.copy(questionId = "dup_2")))

        val summary = ExistingQuestionBankEngine.summarizePool(listOf(s1, s2), questionValidator = { true })

        assertEquals(2, summary.totalQuestions)
        assertEquals(2, summary.countForPart(HskPart.READING_1))
    }

    @Test
    fun buildRandomPartPractice_preservesPart3GroupAndMarksOfflinePool() {
        val setA = (1..4).map { idx ->
            makeQuestion("p3_setA", HskPart.LISTENING_3, "Conv A Q$idx")
        }
        val setB = (1..4).map { idx ->
            makeQuestion("p3_setB", HskPart.LISTENING_3, "Conv B Q$idx")
        }
        val session = makeSession("s1", listeningU1 = setA + setB)

        val built = ExistingQuestionBankEngine.buildRandomPartPracticeSession(
            part = HskPart.LISTENING_3,
            sessions = listOf(session),
            nowMs = 1000L,
            questionValidator = { true },
            random = Random(42)
        )

        assertNotNull(built)
        val nonNull = built!!
        assertTrue(nonNull.useExistingPoolOnly)
        assertEquals(ExamStage.GENERATING_L_U1, nonNull.stage)
        assertEquals(8, nonNull.listeningUnit1.size)
        val groupCounts = nonNull.listeningUnit1.groupBy { it.setGroupId }.values.map { it.size }
        assertEquals(listOf(4, 4), groupCounts)
    }

    @Test
    fun buildRandomPartPractice_returnsNullWhenPoolEmpty() {
        val built = ExistingQuestionBankEngine.buildRandomPartPracticeSession(
            part = HskPart.LISTENING_2,
            sessions = emptyList(),
            nowMs = 1000L,
            questionValidator = { true }
        )
        assertNull(built)
    }

    @Test
    fun buildRandomMock_allocatesUniqueGroupsWithoutOverlapBetweenUnits() {
        val r1Questions = (1..10).map { idx ->
            makeQuestion("r1_$idx", HskPart.READING_1, "WordFill Q$idx")
        }
        val r3Questions = (1..8).map { idx ->
            makeQuestion("r3_${(idx - 1) / 4}", HskPart.READING_3, "Passage Q$idx")
        }
        val session = makeSession("s_all", readingU1 = r1Questions + r3Questions)

        val built = ExistingQuestionBankEngine.buildRandomMockSession(
            sessions = listOf(session),
            nowMs = 2000L,
            questionValidator = { true },
            random = Random(7)
        )

        assertNotNull(built)
        val nonNull = built!!
        assertTrue(nonNull.useExistingPoolOnly)
        assertEquals(10, nonNull.readingUnit1.size)
        assertEquals(8, nonNull.readingUnit2.size)
        val u1Prompts = nonNull.readingUnit1.map { it.prompt }.toSet()
        val u2Prompts = nonNull.readingUnit2.map { it.prompt }.toSet()
        assertTrue(u1Prompts.intersect(u2Prompts).isEmpty())
    }

    @Test
    fun hasAudioFilesOnDisk_rejectsListeningQuestionsWithoutCachedAudio() {
        val noAudioQ = makeQuestion("l1_a", HskPart.LISTENING_1, "Audio A")

        assertEquals(false, ExistingQuestionBankEngine.hasAudioFilesOnDisk(noAudioQ))
        assertTrue(ExistingQuestionBankEngine.hasAudioFilesOnDisk(makeReading("r1_a")))
    }

    private fun makeReading(groupId: String): ExamQuestion = ExamQuestion(
        questionId = "q_$groupId",
        setGroupId = groupId,
        section = HskPart.READING_1.section,
        unit = ExamUnit.UNIT_1,
        part = HskPart.READING_1,
        indexInUnit = 0,
        globalNumber = 1,
        hskLevel = HskLevel.LEVEL_3,
        topic = "Office",
        prompt = "Reading $groupId",
        options = listOf("A", "B", "C", "D").map { QuestionOption(it, "Choice $it") },
        correctIndex = 0,
        explanationJa = "解説"
    )

    private fun makeQuestion(groupId: String, part: HskPart, prompt: String): ExamQuestion = ExamQuestion(
        questionId = "q_${groupId}_$prompt",
        setGroupId = groupId,
        section = part.section,
        unit = ExamUnit.UNIT_1,
        part = part,
        indexInUnit = 0,
        globalNumber = 1,
        hskLevel = HskLevel.LEVEL_3,
        topic = "Office",
        prompt = prompt,
        options = listOf("A", "B", "C", "D").map { QuestionOption(it, "Choice $it for $prompt") },
        correctIndex = 0,
        explanationJa = "解説"
    )

    private fun makeSession(
        id: String,
        listeningU1: List<ExamQuestion> = emptyList(),
        readingU1: List<ExamQuestion> = emptyList()
    ): ExamSessionState = ExamSessionState(
        sessionId = id,
        title = "Mock $id",
        mode = ExamMode.MOCK_EXAM,
        createdAtEpochMs = 0L,
        updatedAtEpochMs = 0L,
        stage = ExamStage.COMPLETED,
        listeningUnit1 = listeningU1,
        readingUnit1 = readingU1
    )
}
