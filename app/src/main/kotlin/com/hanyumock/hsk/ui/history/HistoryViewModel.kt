package com.hanyumock.hsk.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hanyumock.hsk.data.local.ExamRepository
import com.hanyumock.hsk.data.security.AppSettings
import com.hanyumock.hsk.data.security.SettingsRepository
import com.hanyumock.hsk.domain.engine.ExistingPoolSummary
import com.hanyumock.hsk.domain.engine.ExistingQuestionBankEngine
import com.hanyumock.hsk.domain.gateway.ApiKeyProvider
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.HskPart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** UI state for study analytics and completed mock history. */
data class HistoryUiState(
    val completedSessions: List<ExamSessionState> = emptyList(),
    val trendPoints: List<Pair<String, Int>> = emptyList(),
    val targetScore: Int = AppSettings.DEFAULT_TARGET_SCORE,
    val weakestPart: HskPart? = null,
    val weakestPartAccuracy: Int = 0,
    val existingPool: ExistingPoolSummary = ExistingPoolSummary(),
    val hasApiKey: Boolean = true
)

/** ViewModel aggregating historical mock scores and part-level weak areas. */
class HistoryViewModel(
    private val examRepository: ExamRepository,
    private val settingsRepository: SettingsRepository,
    private val apiKeyProvider: ApiKeyProvider? = null
) : ViewModel() {
    private val hasApiKeyFlow = MutableStateFlow(true)

    val uiState: StateFlow<HistoryUiState> =
        combine(
            examRepository.observeCompletedSessions(),
            settingsRepository.settingsFlow,
            examRepository.observeAllSessions(),
            hasApiKeyFlow
        ) { sessions, settings, allSessions, hasKey ->
            val withSummary = sessions.filter { it.summary != null }
            val dateFormat = SimpleDateFormat("MM/dd", Locale.JAPAN)
            val points = withSummary
                .sortedBy { it.updatedAtEpochMs }
                .takeLast(MAX_TREND_POINTS)
                .map { session ->
                    dateFormat.format(Date(session.updatedAtEpochMs)) to (session.summary?.totalScore ?: 0)
                }

            val partTotals = mutableMapOf<HskPart, Pair<Int, Int>>()
            withSummary.forEach { session ->
                session.summary?.partStats?.forEach { stat ->
                    val prev = partTotals[stat.part] ?: (0 to 0)
                    partTotals[stat.part] = (prev.first + stat.correctCount) to (prev.second + stat.totalCount)
                }
            }
            val weakest = partTotals.entries
                .filter { it.value.second > 0 }
                .minByOrNull { (_, pair) -> pair.first.toDouble() / pair.second.toDouble() }

            val weakestAccuracy = weakest?.let {
                ((it.value.first * PERCENT_SCALE) / it.value.second).toInt()
            } ?: 0

            HistoryUiState(
                completedSessions = withSummary,
                trendPoints = points,
                targetScore = settings.targetScore,
                weakestPart = weakest?.key,
                weakestPartAccuracy = weakestAccuracy,
                existingPool = ExistingQuestionBankEngine.summarizePool(allSessions),
                hasApiKey = hasKey
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = HistoryUiState()
        )

    init {
        if (apiKeyProvider != null) {
            viewModelScope.launch {
                settingsRepository.settingsFlow.collect { settings ->
                    hasApiKeyFlow.value =
                        !apiKeyProvider.getApiKeyForProvider(settings.modelConfig.provider).isNullOrBlank()
                }
            }
        }
    }

    fun startWeakPartDrill(part: HskPart, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val session = ExamSessionState(
                sessionId = UUID.randomUUID().toString(),
                title = "${part.labelJa} 弱点克服ドリル",
                mode = com.hanyumock.hsk.domain.model.ExamMode.PART_PRACTICE,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                stage = com.hanyumock.hsk.domain.model.ExamStage.GENERATING_L_U1,
                practicePart = part
            )
            examRepository.saveSession(session)
            onReady(session.sessionId)
        }
    }

    fun startExistingWeakPartDrill(part: HskPart, onReady: (String) -> Unit) {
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
        private const val MAX_TREND_POINTS = 6
        private const val PERCENT_SCALE = 100.0
        private const val STOP_TIMEOUT_MS = 5000L

        fun factory(
            examRepository: ExamRepository,
            settingsRepository: SettingsRepository,
            apiKeyProvider: ApiKeyProvider? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HistoryViewModel(examRepository, settingsRepository, apiKeyProvider) as T
        }
    }
}
