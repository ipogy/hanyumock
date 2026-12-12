package com.hanyumock.hsk.domain.gateway

import com.hanyumock.hsk.domain.engine.UnitBlueprint
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.HskFormat
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.ListeningTurn
import com.hanyumock.hsk.domain.model.MandarinVoice
import com.hanyumock.hsk.domain.model.WritingGrade
import com.hanyumock.hsk.domain.model.WritingTask
import kotlinx.coroutines.flow.Flow

/** Supported AI API providers in Direct BYOK mode. */
enum class AiProvider(val displayName: String) {
    GEMINI_DIRECT("Google AI Studio"),
    OPEN_ROUTER("OpenRouter")
}

/** Configurable AI model mapping across Google AI Direct and OpenRouter providers. */
data class AiModelConfig(
    val provider: AiProvider = AiProvider.GEMINI_DIRECT,
    val llmModel: String = DEFAULT_LLM_MODEL,
    val ttsConversationModel: String = DEFAULT_TTS_CONVERSATION_MODEL,
    val ttsSingleModel: String = DEFAULT_TTS_SINGLE_MODEL,
    val solverValidationEnabled: Boolean = false
) {
    companion object {
        const val DEFAULT_LLM_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_TTS_CONVERSATION_MODEL = "gemini-3.8-flash-tts"
        const val DEFAULT_TTS_SINGLE_MODEL = "gemini-3.8-flash-lite-tts"

        const val DEFAULT_OPENROUTER_LLM_MODEL = "deepseek/deepseek-v4-flash-0731"
        const val DEFAULT_OPENROUTER_TTS_CONVERSATION_MODEL = "qwen/qwen-audio-3.1-tts-flash"
        const val DEFAULT_OPENROUTER_TTS_SINGLE_MODEL = "hexgrad/kokoro-82m"
        const val DEFAULT_OPENROUTER_TTS_MODEL = DEFAULT_OPENROUTER_TTS_CONVERSATION_MODEL

        val llmCandidates = listOf(
            "gemini-4-hydrogen",
            "gemini-3.8-flash",
            "gemini-3.6-flash",
            "gemini-3.5-flash-lite"
        )
        val ttsCandidates = listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts")

        val openRouterLlmCandidates = listOf(
            "deepseek/deepseek-v4-flash-0731",
            "deepseek/deepseek-v4.1-flash",
            "google/gemini-3.8-flash",
            "google/gemini-4-hydrogen",
            "google/gemini-3.5-flash-lite"
        )

        /** Chinese-capable OpenRouter TTS models, cheapest first. */
        val openRouterTtsCandidates = listOf(
            "hexgrad/kokoro-82m",
            "qwen/qwen-audio-3.1-tts-flash",
            "fish-audio/s3-pro:free",
            "google/gemini-3.8-flash-lite-tts",
            "google/gemini-3.8-flash-tts",
            "heygen/heygen-voice-1-turbo"
        )

        fun defaultForProvider(provider: AiProvider): AiModelConfig = when (provider) {
            AiProvider.GEMINI_DIRECT -> AiModelConfig(provider = AiProvider.GEMINI_DIRECT)
            AiProvider.OPEN_ROUTER -> AiModelConfig(
                provider = AiProvider.OPEN_ROUTER,
                llmModel = DEFAULT_OPENROUTER_LLM_MODEL,
                ttsConversationModel = DEFAULT_OPENROUTER_TTS_CONVERSATION_MODEL,
                ttsSingleModel = DEFAULT_OPENROUTER_TTS_SINGLE_MODEL
            )
        }
    }
}

/** Remote model descriptor returned from models.list. */
data class RemoteModelDescriptor(val id: String, val displayName: String)

/** Result of checking API key connectivity and model availability. */
sealed interface ConnectionCheckResult {
    data class Success(
        val modelsCount: Int,
        val supportsLlm: Boolean,
        val supportsTts: Boolean,
        val availableModelIds: List<String>
    ) : ConnectionCheckResult

    data class Failure(val message: String, val isAuthError: Boolean = false) : ConnectionCheckResult
}

/** Incremental progress emitted during streaming unit generation. */
data class GenerationProgress(
    val stepTitle: String,
    val detail: String,
    val percent: Int,
    val readyForStart: Boolean = false
)

/** Provides user-entered API keys (BYOK) without exposing encryption details. */
interface ApiKeyProvider {
    suspend fun getApiKey(): String?
    suspend fun saveApiKey(rawKey: String)
    suspend fun clearApiKey()
    suspend fun getApiKeyForProvider(provider: AiProvider): String? = getApiKey()
    suspend fun saveApiKeyForProvider(provider: AiProvider, rawKey: String) = saveApiKey(rawKey)
}

/** Placeholder auth contract for a future proxy backend. */
interface BackendAuthProvider {
    suspend fun getBearerToken(): String?
    suspend fun getAppCheckToken(): String?
}

/** Abstract structured JSON question generator. */
interface StructuredLlmClient {
    suspend fun generateJson(
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        responseJsonSchema: String,
        thinkingLevel: String = THINKING_OFF
    ): String

    companion object {
        /** Requests thinking-off (or the model's lowest supported level when thinking is mandatory). */
        const val THINKING_OFF = "off"
    }
}

/** Abstract TTS audio generator. */
interface ListeningTtsClient {
    suspend fun synthesizeSingleSpeakerWav(
        modelId: String,
        text: String,
        voice: MandarinVoice,
        styleHint: String,
        voiceName: String = "Kore"
    ): ByteArray

    suspend fun synthesizeConversationWav(
        modelId: String,
        turns: List<ListeningTurn>,
        speakerVoices: Map<String, String>
    ): ByteArray
}

/**
 * Primary gateway boundary separating Domain/UI from AI transport.
 */
interface ExamGenerationGateway {
    suspend fun testConnection(): ConnectionCheckResult

    suspend fun listAvailableModels(): List<RemoteModelDescriptor>

    fun generateUnitStream(
        sessionId: String,
        blueprint: UnitBlueprint,
        hskLevel: HskLevel,
        format: HskFormat = HskFormat.HSK_3_0,
        startingQuestionNumber: Int,
        avoidTopics: List<String>,
        onUnitPartialReady: suspend (List<ExamQuestion>) -> Unit
    ): Flow<GenerationProgress>

    suspend fun synthesizeListeningAudioForQuestion(sessionId: String, question: ExamQuestion): ExamQuestion

    suspend fun regenerateQuestionSet(
        sessionId: String,
        targetPart: HskPart,
        hskLevel: HskLevel,
        format: HskFormat = HskFormat.HSK_3_0,
        existingGroupQuestions: List<ExamQuestion>,
        avoidTopics: List<String>
    ): List<ExamQuestion>

    /** Generates the writing tasks for the configured paper format. */
    suspend fun generateWritingTasks(sessionId: String, format: HskFormat = HskFormat.HSK_3_0): List<WritingTask>

    /** Grades one writing submission with the LLM and returns a 0-100 score plus feedback. */
    suspend fun gradeWriting(sessionId: String, task: WritingTask, answer: String): WritingGrade
}
