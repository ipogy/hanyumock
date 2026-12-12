package com.hanyumock.hsk.di

import android.content.Context
import com.hanyumock.hsk.audio.ListeningAudioController
import com.hanyumock.hsk.audio.Media3ListeningAudioController
import com.hanyumock.hsk.data.local.AudioCacheManager
import com.hanyumock.hsk.data.local.ExamRepository
import com.hanyumock.hsk.data.local.HanyuMockDatabase
import com.hanyumock.hsk.data.remote.RoutingExamGateway
import com.hanyumock.hsk.data.remote.gemini.DirectGoogleAiGateway
import com.hanyumock.hsk.data.remote.gemini.GeminiRestClient
import com.hanyumock.hsk.data.remote.gemini.GoogleGeminiLlmClient
import com.hanyumock.hsk.data.remote.gemini.GoogleGeminiTtsClient
import com.hanyumock.hsk.data.remote.openrouter.OpenRouterExamGateway
import com.hanyumock.hsk.data.remote.openrouter.OpenRouterRestClient
import com.hanyumock.hsk.data.security.AndroidKeystoreApiKeyStore
import com.hanyumock.hsk.data.security.SettingsRepository
import com.hanyumock.hsk.domain.gateway.ApiKeyProvider
import com.hanyumock.hsk.domain.gateway.ExamGenerationGateway
import com.hanyumock.hsk.domain.gateway.ExamNotifier
import com.hanyumock.hsk.notifications.AndroidExamNotifier
import com.hanyumock.hsk.service.AndroidGenerationForegroundController
import com.hanyumock.hsk.service.ExamGenerationManager
import com.hanyumock.hsk.service.GenerationForegroundController
import kotlinx.coroutines.CoroutineScope

/** Manual dependency container decoupling UI/ViewModels from concrete AI and persistence implementations. */
class AppContainer(private val context: Context) {
    val apiKeyProvider: ApiKeyProvider by lazy {
        AndroidKeystoreApiKeyStore(context)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(context)
    }

    val database: HanyuMockDatabase by lazy {
        HanyuMockDatabase.build(context)
    }

    val examRepository: ExamRepository by lazy {
        ExamRepository(database.examSessionDao())
    }

    val audioCacheManager: AudioCacheManager by lazy {
        AudioCacheManager(context)
    }

    val examNotifier: ExamNotifier by lazy {
        AndroidExamNotifier(context)
    }

    private val sharedHttpClient by lazy {
        GeminiRestClient.defaultOkHttpClient()
    }

    private val geminiRestClient: GeminiRestClient by lazy {
        GeminiRestClient(apiKeyProvider = apiKeyProvider, httpClient = sharedHttpClient)
    }

    private val openRouterRestClient: OpenRouterRestClient by lazy {
        OpenRouterRestClient(apiKeyProvider = apiKeyProvider, httpClient = sharedHttpClient)
    }

    private val geminiGateway: DirectGoogleAiGateway by lazy {
        DirectGoogleAiGateway(
            restClient = geminiRestClient,
            llmClient = GoogleGeminiLlmClient(geminiRestClient),
            ttsClient = GoogleGeminiTtsClient(geminiRestClient),
            cacheManager = audioCacheManager,
            settingsRepository = settingsRepository
        )
    }

    private val openRouterGateway: OpenRouterExamGateway by lazy {
        OpenRouterExamGateway(
            restClient = openRouterRestClient,
            cacheManager = audioCacheManager,
            settingsRepository = settingsRepository
        )
    }

    val examGateway: ExamGenerationGateway by lazy {
        RoutingExamGateway(
            settingsRepository = settingsRepository,
            geminiGateway = geminiGateway,
            openRouterGateway = openRouterGateway
        )
    }

    val generationForegroundController: GenerationForegroundController by lazy {
        AndroidGenerationForegroundController(context)
    }

    val examGenerationManager: ExamGenerationManager by lazy {
        ExamGenerationManager(
            examRepository = examRepository,
            gateway = examGateway,
            cacheManager = audioCacheManager,
            settingsRepository = settingsRepository,
            examNotifier = examNotifier,
            foregroundController = generationForegroundController
        )
    }

    fun createAudioController(scope: CoroutineScope): ListeningAudioController =
        Media3ListeningAudioController(context, scope)
}
