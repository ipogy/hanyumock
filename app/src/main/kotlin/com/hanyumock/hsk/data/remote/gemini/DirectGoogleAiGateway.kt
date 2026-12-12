package com.hanyumock.hsk.data.remote.gemini

import com.hanyumock.hsk.data.local.AudioCacheManager
import com.hanyumock.hsk.data.remote.ModularExamGateway
import com.hanyumock.hsk.data.security.SettingsRepository
import com.hanyumock.hsk.domain.gateway.ConnectionCheckResult
import com.hanyumock.hsk.domain.gateway.ExamGenerationGateway
import com.hanyumock.hsk.domain.gateway.ListeningTtsClient
import com.hanyumock.hsk.domain.gateway.StructuredLlmClient
import kotlinx.serialization.json.Json

/**
 * Direct BYOK Gateway orchestrating Google Gemini LLM and TTS for HSK Listening / Reading.
 * Delegates shared exam generation flow to [ModularExamGateway].
 */
class DirectGoogleAiGateway(
    restClient: GeminiRestClient,
    llmClient: StructuredLlmClient,
    ttsClient: ListeningTtsClient,
    cacheManager: AudioCacheManager,
    settingsRepository: SettingsRepository,
    json: Json = GeminiRestClient.defaultJson
) : ExamGenerationGateway by ModularExamGateway(
    connectionChecker = { checkGeminiConnection(restClient) },
    modelsLister = { restClient.listModels() },
    audioSynthesizer = PartAudioSynthesizer(ttsClient, cacheManager),
    llmClient = llmClient,
    settingsRepository = settingsRepository,
    json = json
)

private suspend fun checkGeminiConnection(restClient: GeminiRestClient): ConnectionCheckResult = try {
    val models = restClient.listModels()
    val ids = models.map { it.id }
    ConnectionCheckResult.Success(
        modelsCount = models.size,
        supportsLlm = ids.any { it.contains("gemini") },
        supportsTts = ids.any { it.contains("tts") },
        availableModelIds = ids
    )
} catch (ex: GeminiApiException) {
    ConnectionCheckResult.Failure(message = ex.message ?: "接続に失敗しました", isAuthError = ex.isAuthError)
}
