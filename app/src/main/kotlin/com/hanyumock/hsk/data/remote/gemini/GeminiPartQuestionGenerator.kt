package com.hanyumock.hsk.data.remote.gemini

import com.hanyumock.hsk.domain.engine.HskBlueprint
import com.hanyumock.hsk.domain.engine.PassageSetSpec
import com.hanyumock.hsk.domain.engine.QuestionValidator
import com.hanyumock.hsk.domain.engine.TopicDiversityEngine
import com.hanyumock.hsk.domain.gateway.AiModelConfig
import com.hanyumock.hsk.domain.gateway.StructuredLlmClient
import com.hanyumock.hsk.domain.model.ConversationSetResponseDto
import com.hanyumock.hsk.domain.model.DialogueBatchResponseDto
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.MonologueSetResponseDto
import com.hanyumock.hsk.domain.model.ReadingErrorBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingFillBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingPassageSetResponseDto
import com.hanyumock.hsk.domain.model.SentenceFillSetResponseDto

/**
 * Generates validated HSK 3.0 Level 6 question units via [GeminiStructuredRunner].
 *
 * Listening Part 2 uses the monologue schema (passage + 4 questions) and Part 3 the conversation
 * schema (interview + 4 questions). Reading Part 2 uses the sentence-fill schema (6-option bank).
 */
class GeminiPartQuestionGenerator(private val runner: GeminiStructuredRunner) {
    suspend fun rebuildPartGroup(
        part: HskPart,
        level: HskLevel,
        first: ExamQuestion,
        groupSize: Int,
        domain: String,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> {
        val unit = first.unit
        val idx = first.indexInUnit
        val num = first.globalNumber
        val hasGraphic = first.graphicTable != null
        return when (part) {
            HskPart.LISTENING_1 -> generateListening1Batch(unit, groupSize, idx, num, level, avoidTopics, config)
            HskPart.LISTENING_2 ->
                generateListening2Set(unit, idx, num, level, domain, hasGraphic, avoidTopics, config)
            HskPart.LISTENING_3 ->
                generateListening3Set(unit, idx, num, level, domain, hasGraphic, avoidTopics, config)
            HskPart.READING_1 -> generateReading1Batch(unit, groupSize, idx, num, level, avoidTopics, config)
            HskPart.READING_ERROR -> generateReadingErrorBatch(
                unit = unit,
                count = groupSize,
                startIndex = idx,
                startGlobal = num,
                level = level,
                avoidTopics = avoidTopics,
                config = config
            )
            HskPart.READING_2 -> generateReading2Set(unit, idx, num, level, domain, avoidTopics, config)
            HskPart.READING_3 -> {
                val spec = PassageSetSpec(
                    passageCount = first.passages.size.coerceIn(1, MAX_PASSAGES),
                    questionCount = groupSize.coerceIn(2, MAX_READING_3_QUESTIONS)
                )
                generateReading3Set(unit, spec, idx, num, level, domain, avoidTopics, config)
            }
            HskPart.WRITING_SUMMARY, HskPart.WRITING_1, HskPart.WRITING_2 -> emptyList()
        }
    }

    suspend fun generateListening1Batch(
        unit: ExamUnit,
        count: Int,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> {
        val voices = TopicDiversityEngine.balancedVoices(2)
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.listeningDialoguePrompt(
                count = count,
                level = level,
                isPartOne = true,
                voices = voices,
                avoidTopics = avoidTopics
            ),
            schema = GeminiJsonSchemas.dialogueBatchSchema(count, HskPart.LISTENING_1.optionCount),
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = DialogueBatchResponseDto.serializer(),
            validator = { QuestionValidator.validateDialogueBatch(it, count, HskPart.LISTENING_1.optionCount) }
        )
        return GeminiQuestionMapper.mapDialogueBatch(
            dto = dto,
            part = HskPart.LISTENING_1,
            unit = unit,
            startIndex = startIndex,
            startGlobal = startGlobal,
            level = level,
            voices = voices
        )
    }

    suspend fun generateListening2Set(
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        domain: String,
        includeGraphic: Boolean = false,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> {
        val voice = TopicDiversityEngine.balancedVoices(1).first()
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.monologueSetPrompt(level, domain, voice, includeGraphic, avoidTopics),
            schema = GeminiJsonSchemas.monologueSetSchema,
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = MonologueSetResponseDto.serializer(),
            validator = { QuestionValidator.validateMonologueSet(it, includeGraphic) }
        )
        return runner.verifyWithSolverIfEnabled(
            GeminiQuestionMapper.mapMonologueSet(dto, unit, startIndex, startGlobal, level),
            config
        )
    }

    suspend fun generateListening3Set(
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        domain: String,
        includeGraphic: Boolean,
        avoidTopics: List<String>,
        config: AiModelConfig,
        questionCount: Int = 4
    ): List<ExamQuestion> {
        val voices = TopicDiversityEngine.balancedVoices(2)
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.conversationSetPrompt(
                level = level,
                domain = domain,
                voices = voices,
                includeGraphic = includeGraphic,
                avoidTopics = avoidTopics,
                questionCount = questionCount
            ),
            schema = GeminiJsonSchemas.conversationSetSchema(questionCount),
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = ConversationSetResponseDto.serializer(),
            validator = { QuestionValidator.validateConversationSet(it, includeGraphic, questionCount) }
        )
        return runner.verifyWithSolverIfEnabled(
            GeminiQuestionMapper.mapConversationSet(dto, unit, startIndex, startGlobal, level),
            config
        )
    }

    suspend fun generateReading1Batch(
        unit: ExamUnit,
        count: Int,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        avoidTopics: List<String> = emptyList(),
        config: AiModelConfig
    ): List<ExamQuestion> {
        val categories = TopicDiversityEngine.pickReadingFillCategories(count)
        val domains = TopicDiversityEngine.pickDomains(count, avoidTopics)
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.readingFillPrompt(count, level, categories, domains, avoidTopics),
            schema = GeminiJsonSchemas.readingFillBatchSchema(count),
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = ReadingFillBatchResponseDto.serializer(),
            validator = { QuestionValidator.validateReadingFillBatch(it, count) }
        )
        return runner.verifyWithSolverIfEnabled(
            GeminiQuestionMapper.mapReadingFillBatch(dto, unit, startIndex, startGlobal, level),
            config
        )
    }

    suspend fun generateReading2Set(
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        domain: String,
        avoidTopics: List<String>,
        config: AiModelConfig,
        optionCount: Int = 6
    ): List<ExamQuestion> {
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.sentenceFillSetPrompt(level, domain, avoidTopics),
            schema = GeminiJsonSchemas.sentenceFillSetSchema(optionCount, HskBlueprint.QUESTIONS_PER_SENTENCE_FILL_SET),
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = SentenceFillSetResponseDto.serializer(),
            validator = { QuestionValidator.validateSentenceFillSet(it, optionCount) }
        )
        return GeminiQuestionMapper.mapSentenceFillSet(dto, unit, startIndex, startGlobal, level, domain)
    }

    suspend fun generateReadingErrorBatch(
        unit: ExamUnit,
        count: Int,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> {
        val domains = TopicDiversityEngine.pickDomains(count, avoidTopics)
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.readingErrorBatchPrompt(count, level, domains, avoidTopics),
            schema = GeminiJsonSchemas.readingErrorBatchSchema(count),
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = ReadingErrorBatchResponseDto.serializer(),
            validator = { QuestionValidator.validateReadingErrorBatch(it, count) }
        )
        return GeminiQuestionMapper.mapReadingErrorBatch(dto, unit, startIndex, startGlobal, level)
    }

    suspend fun generateReading3Set(
        unit: ExamUnit,
        spec: PassageSetSpec,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        domain: String,
        avoidTopics: List<String>,
        config: AiModelConfig
    ): List<ExamQuestion> {
        val preferredDocFormat = TopicDiversityEngine.pickPassageFormat(startGlobal)
        val dto = runner.generateWithRetry(
            modelId = config.llmModel,
            prompt = GeminiPromptFactory.readingPassagePrompt(spec, level, domain, avoidTopics, preferredDocFormat),
            schema = GeminiJsonSchemas.readingPassageSchema(spec.passageCount, spec.questionCount),
            thinkingLevel = StructuredLlmClient.THINKING_OFF,
            serializer = ReadingPassageSetResponseDto.serializer(),
            validator = { QuestionValidator.validateReadingPassageSet(it, spec) }
        )
        return runner.verifyWithSolverIfEnabled(
            GeminiQuestionMapper.mapReadingPassageSet(dto, unit, startIndex, startGlobal, level, domain),
            config
        )
    }

    companion object {
        private const val MAX_PASSAGES = 3
        private const val MAX_READING_3_QUESTIONS = 5
    }
}
