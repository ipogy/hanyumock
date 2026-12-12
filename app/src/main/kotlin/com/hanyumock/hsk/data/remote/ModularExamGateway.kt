package com.hanyumock.hsk.data.remote

import com.hanyumock.hsk.data.remote.gemini.GeminiJsonSchemas
import com.hanyumock.hsk.data.remote.gemini.GeminiPartQuestionGenerator
import com.hanyumock.hsk.data.remote.gemini.GeminiPromptFactory
import com.hanyumock.hsk.data.remote.gemini.GeminiRestClient
import com.hanyumock.hsk.data.remote.gemini.GeminiStructuredRunner
import com.hanyumock.hsk.data.security.SettingsRepository
import com.hanyumock.hsk.domain.engine.PassageSetSpec
import com.hanyumock.hsk.domain.engine.QuestionValidator
import com.hanyumock.hsk.domain.engine.TopicDiversityEngine
import com.hanyumock.hsk.domain.engine.UnitBlueprint
import com.hanyumock.hsk.domain.gateway.AiModelConfig
import com.hanyumock.hsk.domain.gateway.ConnectionCheckResult
import com.hanyumock.hsk.domain.gateway.ExamGenerationGateway
import com.hanyumock.hsk.domain.gateway.GenerationProgress
import com.hanyumock.hsk.domain.gateway.RemoteModelDescriptor
import com.hanyumock.hsk.domain.gateway.StructuredLlmClient
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSection
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.HskFormat
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.WritingGrade
import com.hanyumock.hsk.domain.model.WritingGradeResponseDto
import com.hanyumock.hsk.domain.model.WritingSummaryTaskDto
import com.hanyumock.hsk.domain.model.WritingTask
import com.hanyumock.hsk.domain.model.WritingTaskSetResponseDto
import com.hanyumock.hsk.domain.model.WritingTaskType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json

/** Contract for provider-specific Listening audio synthesis & caching per [ExamQuestion]. */
interface QuestionAudioSynthesizer {
    suspend fun synthesizeForQuestion(sessionId: String, question: ExamQuestion, config: AiModelConfig): ExamQuestion
}

/**
 * Shared provider-agnostic [ExamGenerationGateway] engine orchestrating question schema generation,
 * diversity sampling, solver cross-checking, and Listening audio prefetching.
 */
class ModularExamGateway(
    private val connectionChecker: suspend () -> ConnectionCheckResult,
    private val modelsLister: suspend () -> List<RemoteModelDescriptor>,
    private val audioSynthesizer: QuestionAudioSynthesizer,
    llmClient: StructuredLlmClient,
    private val settingsRepository: SettingsRepository,
    json: Json = GeminiRestClient.defaultJson
) : ExamGenerationGateway {
    private val runner = GeminiStructuredRunner(llmClient, json)
    private val partGenerator = GeminiPartQuestionGenerator(runner)

    override suspend fun testConnection(): ConnectionCheckResult = connectionChecker()

    override suspend fun listAvailableModels(): List<RemoteModelDescriptor> = modelsLister()

    override fun generateUnitStream(
        sessionId: String,
        blueprint: UnitBlueprint,
        hskLevel: HskLevel,
        format: HskFormat,
        startingQuestionNumber: Int,
        avoidTopics: List<String>,
        onUnitPartialReady: suspend (List<ExamQuestion>) -> Unit
    ): Flow<GenerationProgress> = flow {
        val config = settingsRepository.currentSettings().modelConfig
        val sectionLabel = if (blueprint.section == ExamSection.LISTENING) "听力" else "阅读"
        val unitLabel = if (blueprint.unit == ExamUnit.UNIT_1) "前半" else "后半"
        emit(
            GenerationProgress(
                "${sectionLabel}${unitLabel}の問題を準備中",
                "出題バランスと話題を選んでいます",
                PROGRESS_START
            )
        )

        val questions = if (blueprint.section == ExamSection.LISTENING) {
            generateListeningQuestions(
                blueprint = blueprint,
                level = hskLevel,
                startNumber = startingQuestionNumber,
                avoidTopics = avoidTopics,
                config = config
            )
        } else {
            generateReadingQuestions(blueprint, hskLevel, startingQuestionNumber, avoidTopics, config)
        }

        emit(GenerationProgress("問題の作成が完了しました", "${questions.size}問の品質チェックが完了しました", PROGRESS_JSON_DONE))
        finalizeUnitStream(sessionId, blueprint, questions, config, onUnitPartialReady)
    }

    private suspend fun FlowCollector<GenerationProgress>.finalizeUnitStream(
        sessionId: String,
        blueprint: UnitBlueprint,
        questions: List<ExamQuestion>,
        config: AiModelConfig,
        onUnitPartialReady: suspend (List<ExamQuestion>) -> Unit
    ) {
        if (blueprint.section == ExamSection.LISTENING) {
            val headCount = HEAD_AUDIO_PREFETCH_COUNT.coerceAtMost(questions.size)
            val voicedList = questions.toMutableList()
            for (idx in 0 until headCount) {
                val pct = PROGRESS_JSON_DONE + ((idx + 1) * PROGRESS_HEAD_AUDIO_SPAN / headCount)
                emit(
                    GenerationProgress(
                        "听解音声を準備中 (${idx + 1}/$headCount)",
                        "音声データを作成しています",
                        pct
                    )
                )
                voicedList[idx] = audioSynthesizer.synthesizeForQuestion(sessionId, voicedList[idx], config)
            }
            onUnitPartialReady(voicedList)
            emit(
                GenerationProgress(
                    "準備が完了しました",
                    "スタートボタンを押してテストを開始してください",
                    PROGRESS_DONE,
                    readyForStart = true
                )
            )
        } else {
            onUnitPartialReady(questions)
            emit(
                GenerationProgress(
                    stepTitle = "阅读の準備完了",
                    detail = "全${questions.size}問・スタートボタンを押して開始してください",
                    percent = PROGRESS_DONE,
                    readyForStart = true
                )
            )
        }
    }

    override suspend fun synthesizeListeningAudioForQuestion(sessionId: String, question: ExamQuestion): ExamQuestion =
        audioSynthesizer.synthesizeForQuestion(sessionId, question, settingsRepository.currentSettings().modelConfig)

    override suspend fun regenerateQuestionSet(
        sessionId: String,
        targetPart: HskPart,
        hskLevel: HskLevel,
        format: HskFormat,
        existingGroupQuestions: List<ExamQuestion>,
        avoidTopics: List<String>
    ): List<ExamQuestion> {
        val config = settingsRepository.currentSettings().modelConfig
        val first = existingGroupQuestions.firstOrNull() ?: return emptyList()
        val domain = TopicDiversityEngine.pickDomains(1, avoidTopics).first()
        val rebuilt = partGenerator.rebuildPartGroup(
            part = targetPart,
            level = hskLevel,
            first = first,
            groupSize = existingGroupQuestions.size,
            domain = domain,
            avoidTopics = avoidTopics,
            config = config
        )
        return if (targetPart.section == ExamSection.LISTENING) {
            rebuilt.map { audioSynthesizer.synthesizeForQuestion(sessionId, it, config) }
        } else {
            rebuilt
        }
    }

    override suspend fun generateWritingTasks(sessionId: String, format: HskFormat): List<WritingTask> {
        val config = settingsRepository.currentSettings().modelConfig
        val avoidTopics = emptyList<String>()
        if (format == HskFormat.HSK_2_0) {
            val dto = runner.generateWithRetry(
                modelId = config.llmModel,
                prompt = GeminiPromptFactory.writingSummaryTaskPrompt(avoidTopics),
                schema = GeminiJsonSchemas.writingSummaryTaskSchema,
                thinkingLevel = StructuredLlmClient.THINKING_OFF,
                serializer = WritingSummaryTaskDto.serializer(),
                validator = QuestionValidator::validateWritingSummaryTask
            )
            return listOf(
                WritingTask(
                    taskId = "writing_summary_$sessionId",
                    number = 81,
                    type = WritingTaskType.SUMMARY,
                    part = HskPart.WRITING_SUMMARY,
                    promptZh = "阅读下面的文章，用大约400字写出缩写，并自拟标题。",
                    promptJa = dto.promptJa,
                    requirements = listOf(
                        "10分钟默读后文章会被收回，不能做笔记",
                        "35分钟内写出约400字的缩写",
                        "自拟标题，只复述内容，不加入自己的观点"
                    ) + dto.keyPoints.take(SUMMARY_REQUIREMENT_COUNT),
                    minChars = 400,
                    referenceAnswer = dto.referenceAnswer,
                    keyPoints = dto.keyPoints,
                    sourceText = dto.sourceText,
                    sourceTranslationJa = dto.sourceTranslationJa
                )
            )
        }
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.writingTaskSetPrompt(avoidTopics),
            schema = GeminiJsonSchemas.writingTaskSetSchema,
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = WritingTaskSetResponseDto.serializer(),
            validator = QuestionValidator::validateWritingTaskSet
        )
        return dto.tasks.map { task ->
            val type = if (task.type == "OPINION_ESSAY") {
                WritingTaskType.OPINION_ESSAY
            } else {
                WritingTaskType.PRACTICAL_TEXT
            }
            val part = if (type == WritingTaskType.OPINION_ESSAY) HskPart.WRITING_2 else HskPart.WRITING_1
            WritingTask(
                taskId = "${part.name.lowercase()}_$sessionId",
                number = if (part == HskPart.WRITING_1) WRITING_TASK_1_NUMBER else WRITING_TASK_2_NUMBER,
                type = type,
                part = part,
                promptZh = task.promptZh,
                promptJa = task.promptJa,
                requirements = task.requirements,
                minChars = task.minChars,
                referenceAnswer = task.referenceAnswer,
                keyPoints = task.keyPoints
            )
        }
    }

    override suspend fun gradeWriting(sessionId: String, task: WritingTask, answer: String): WritingGrade {
        val config = settingsRepository.currentSettings().modelConfig
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.writingGradePrompt(
                taskTitleZh = task.promptZh,
                requirements = task.requirements,
                minChars = task.minChars,
                answer = answer.ifBlank { "（未作答）" }
            ),
            schema = GeminiJsonSchemas.writingGradeSchema,
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = WritingGradeResponseDto.serializer(),
            validator = QuestionValidator::validateWritingGrade
        )
        return WritingGrade(
            taskId = task.taskId,
            score = dto.score.coerceIn(0, MAX_WRITING_SCORE),
            feedbackJa = dto.feedbackJa,
            strengthsJa = dto.strengthsJa,
            improvementsJa = dto.improvementsJa,
            correctedText = dto.correctedText,
            modelAnswer = dto.modelAnswer
        )
    }

    private suspend fun generateListeningQuestions(
        blueprint: UnitBlueprint,
        level: HskLevel,
        startNumber: Int,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> = coroutineScope {
        val setCount = blueprint.l2Passages + blueprint.l3Interviews
        val domains = TopicDiversityEngine.pickDomains(setCount + 2, avoidTopics)
        val l1Job = async {
            if (blueprint.l1Count == 0) {
                emptyList()
            } else {
                partGenerator.generateListening1Batch(
                    blueprint.unit,
                    blueprint.l1Count,
                    0,
                    startNumber,
                    level,
                    avoidTopics,
                    config
                )
            }
        }
        val l2Start = blueprint.l1Count
        val l2Jobs = (0 until blueprint.l2Passages).map { idx ->
            val offset = l2Start + idx * blueprint.l2QuestionsPerPassage
            val dom = domains[idx % domains.size]
            async {
                partGenerator.generateListening2Set(
                    unit = blueprint.unit,
                    startIndex = offset,
                    startGlobal = startNumber + offset,
                    level = level,
                    domain = dom,
                    includeGraphic = false,
                    avoidTopics = avoidTopics,
                    config = config
                )
            }
        }
        val l3Start = l2Start + blueprint.l2Passages * blueprint.l2QuestionsPerPassage
        val l3Jobs = (0 until blueprint.l3Interviews).map { idx ->
            val offset = l3Start + idx * blueprint.l3QuestionsPerInterview
            val dom = domains[(blueprint.l2Passages + idx) % domains.size]
            async {
                partGenerator.generateListening3Set(
                    unit = blueprint.unit,
                    startIndex = offset,
                    startGlobal = startNumber + offset,
                    level = level,
                    domain = dom,
                    includeGraphic = false,
                    avoidTopics = avoidTopics,
                    config = config,
                    questionCount = blueprint.l3QuestionsPerInterview
                )
            }
        }
        l1Job.await() + l2Jobs.awaitAll().flatten() + l3Jobs.awaitAll().flatten()
    }

    private suspend fun generateReadingQuestions(
        blueprint: UnitBlueprint,
        level: HskLevel,
        startNumber: Int,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> = coroutineScope {
        val setCount = blueprint.r2Sets + blueprint.r3Passages
        val domains = TopicDiversityEngine.pickDomains(setCount + 2, avoidTopics)
        val errJob = async {
            if (blueprint.rErrorCount == 0) {
                emptyList()
            } else {
                partGenerator.generateReadingErrorBatch(
                    unit = blueprint.unit,
                    count = blueprint.rErrorCount,
                    startIndex = 0,
                    startGlobal = startNumber,
                    level = level,
                    avoidTopics = avoidTopics,
                    config = config
                )
            }
        }
        val r1Start = blueprint.rErrorCount
        val r1Job = async {
            if (blueprint.r1Count == 0) {
                emptyList()
            } else {
                partGenerator.generateReading1Batch(
                    blueprint.unit,
                    blueprint.r1Count,
                    r1Start,
                    startNumber + r1Start,
                    level,
                    avoidTopics,
                    config
                )
            }
        }
        val r2Start = r1Start + blueprint.r1Count
        val r2Jobs = (0 until blueprint.r2Sets).map { idx ->
            val offset = r2Start + idx * blueprint.r2BlanksPerSet
            val dom = domains[idx % domains.size]
            async {
                partGenerator.generateReading2Set(
                    blueprint.unit,
                    offset,
                    startNumber + offset,
                    level,
                    dom,
                    avoidTopics,
                    config,
                    optionCount = blueprint.r2OptionCount
                )
            }
        }
        var runningOffset = r2Start + blueprint.r2Sets * blueprint.r2BlanksPerSet
        val r3Jobs = (0 until blueprint.r3Passages).map { idx ->
            val offset = runningOffset
            runningOffset += blueprint.r3QuestionsPerPassage
            val dom = domains[(blueprint.r2Sets + idx) % domains.size]
            async {
                partGenerator.generateReading3Set(
                    blueprint.unit,
                    PassageSetSpec(passageCount = 1, questionCount = blueprint.r3QuestionsPerPassage),
                    offset,
                    startNumber + offset,
                    level,
                    dom,
                    avoidTopics,
                    config
                )
            }
        }
        errJob.await() + r1Job.await() + r2Jobs.awaitAll().flatten() + r3Jobs.awaitAll().flatten()
    }

    companion object {
        private const val WRITING_TASK_1_NUMBER = 81
        private const val WRITING_TASK_2_NUMBER = 82
        private const val SUMMARY_REQUIREMENT_COUNT = 3
        private const val MAX_WRITING_SCORE = 100
        private const val HEAD_AUDIO_PREFETCH_COUNT = 5
        private const val PROGRESS_START = 10
        private const val PROGRESS_JSON_DONE = 50
        private const val PROGRESS_HEAD_AUDIO_SPAN = 45
        private const val PROGRESS_DONE = 100
    }
}
