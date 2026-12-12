package com.hanyumock.hsk.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hanyumock.hsk.data.local.ExamRepository
import com.hanyumock.hsk.data.security.AppSettings
import com.hanyumock.hsk.data.security.SettingsRepository
import com.hanyumock.hsk.domain.engine.ExistingPoolSummary
import com.hanyumock.hsk.domain.engine.ExistingQuestionBankEngine
import com.hanyumock.hsk.domain.gateway.ApiKeyProvider
import com.hanyumock.hsk.domain.model.ExamMode
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.ExamStage
import com.hanyumock.hsk.domain.model.HskFormat
import com.hanyumock.hsk.domain.model.HskPart
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Launch target represented by the Home New-vs-Existing mode picker. */
sealed interface StartLaunchTarget {
    data object Mock : StartLaunchTarget
    data class PartPractice(val part: HskPart) : StartLaunchTarget
}

/** UI state for the Home Dashboard screen. */
data class HomeUiState(
    val hasApiKey: Boolean = false,
    val activeModelName: String = "",
    val examFormat: HskFormat = HskFormat.HSK_3_0,
    val targetScore: Int = AppSettings.DEFAULT_TARGET_SCORE,
    val inProgressSession: ExamSessionState? = null,
    val latestCompletedSession: ExamSessionState? = null,
    val existingPool: ExistingPoolSummary = ExistingPoolSummary()
)

/** ViewModel driving Home screen summary and exam session initialization. */
class HomeViewModel(
    private val apiKeyProvider: ApiKeyProvider,
    private val settingsRepository: SettingsRepository,
    private val examRepository: ExamRepository
) : ViewModel() {
    private val hasApiKeyFlow = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> =
        combine(
            hasApiKeyFlow,
            settingsRepository.settingsFlow,
            examRepository.observeLatestInProgress(),
            examRepository.observeCompletedSessions(),
            examRepository.observeAllSessions()
        ) { hasKey, settings, inProgress, completed, allSessions ->
            HomeUiState(
                hasApiKey = hasKey,
                activeModelName = "${settings.modelConfig.provider.displayName} · ${settings.modelConfig.llmModel}",
                examFormat = settings.examFormat,
                targetScore = settings.targetScore,
                inProgressSession = inProgress,
                latestCompletedSession = completed.firstOrNull(),
                existingPool = ExistingQuestionBankEngine.summarizePool(allSessions)
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = HomeUiState()
        )

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                hasApiKeyFlow.value =
                    !apiKeyProvider.getApiKeyForProvider(settings.modelConfig.provider).isNullOrBlank()
            }
        }
        refreshKeyStatus()
    }

    fun refreshKeyStatus() {
        viewModelScope.launch {
            val activeProvider = settingsRepository.currentSettings().modelConfig.provider
            hasApiKeyFlow.value = !apiKeyProvider.getApiKeyForProvider(activeProvider).isNullOrBlank()
        }
    }

    fun startNewMock(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val format = settingsRepository.currentSettings().examFormat
            val session = ExamSessionState(
                sessionId = UUID.randomUUID().toString(),
                title = "HSK 六级 全真模拟",
                mode = ExamMode.MOCK_EXAM,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                stage = ExamStage.GENERATING_L_U1,
                format = format
            )
            examRepository.saveSession(session)
            onReady(session.sessionId)
        }
    }

    fun startPartPractice(part: HskPart, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val format = settingsRepository.currentSettings().examFormat
            val initialStage = if (part.section == com.hanyumock.hsk.domain.model.ExamSection.WRITING) {
                ExamStage.GENERATING_WRITING
            } else {
                ExamStage.GENERATING_L_U1
            }
            val session = ExamSessionState(
                sessionId = UUID.randomUUID().toString(),
                title = "${part.labelJa} 集中演習",
                mode = ExamMode.PART_PRACTICE,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                stage = initialStage,
                format = format,
                practicePart = part
            )
            examRepository.saveSession(session)
            onReady(session.sessionId)
        }
    }

    fun startExistingRandomMock(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val sessions = examRepository.getAllSessions()
            val built = ExistingQuestionBankEngine.buildRandomMockSession(
                sessions = sessions,
                nowMs = System.currentTimeMillis()
            ) ?: return@launch
            examRepository.saveSession(built)
            onReady(built.sessionId)
        }
    }

    fun startExistingRandomPartPractice(part: HskPart, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val sessions = examRepository.getAllSessions()
            val built = ExistingQuestionBankEngine.buildRandomPartPracticeSession(
                part = part,
                sessions = sessions,
                nowMs = System.currentTimeMillis()
            ) ?: return@launch
            examRepository.saveSession(built)
            onReady(built.sessionId)
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5000L

        fun factory(
            apiKeyProvider: ApiKeyProvider,
            settingsRepository: SettingsRepository,
            examRepository: ExamRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HomeViewModel(apiKeyProvider, settingsRepository, examRepository) as T
        }
    }
}
