package com.hanyumock.hsk.data.remote

import com.hanyumock.hsk.data.security.SettingsRepository
import com.hanyumock.hsk.domain.engine.UnitBlueprint
import com.hanyumock.hsk.domain.gateway.AiProvider
import com.hanyumock.hsk.domain.gateway.ConnectionCheckResult
import com.hanyumock.hsk.domain.gateway.ExamGenerationGateway
import com.hanyumock.hsk.domain.gateway.GenerationProgress
import com.hanyumock.hsk.domain.gateway.RemoteModelDescriptor
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.HskFormat
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.WritingGrade
import com.hanyumock.hsk.domain.model.WritingTask
import kotlinx.coroutines.flow.Flow

/**
 * Dynamic router delegating exam generation, audio synthesis, and connection testing
 * to the currently selected [AiProvider] in [SettingsRepository].
 */
class RoutingExamGateway(
    private val settingsRepository: SettingsRepository,
    private val geminiGateway: ExamGenerationGateway,
    private val openRouterGateway: ExamGenerationGateway
) : ExamGenerationGateway {
    private suspend fun activeGateway(): ExamGenerationGateway =
        when (settingsRepository.currentSettings().modelConfig.provider) {
            AiProvider.GEMINI_DIRECT -> geminiGateway
            AiProvider.OPEN_ROUTER -> openRouterGateway
        }

    override suspend fun testConnection(): ConnectionCheckResult = activeGateway().testConnection()

    override suspend fun listAvailableModels(): List<RemoteModelDescriptor> = activeGateway().listAvailableModels()

    override fun generateUnitStream(
        sessionId: String,
        blueprint: UnitBlueprint,
        hskLevel: HskLevel,
        format: HskFormat,
        startingQuestionNumber: Int,
        avoidTopics: List<String>,
        onUnitPartialReady: suspend (List<ExamQuestion>) -> Unit
    ): Flow<GenerationProgress> = kotlinx.coroutines.flow.flow {
        activeGateway()
            .generateUnitStream(
                sessionId = sessionId,
                blueprint = blueprint,
                hskLevel = hskLevel,
                format = format,
                startingQuestionNumber = startingQuestionNumber,
                avoidTopics = avoidTopics,
                onUnitPartialReady = onUnitPartialReady
            )
            .collect { emit(it) }
    }

    override suspend fun synthesizeListeningAudioForQuestion(sessionId: String, question: ExamQuestion): ExamQuestion =
        activeGateway().synthesizeListeningAudioForQuestion(sessionId, question)

    override suspend fun regenerateQuestionSet(
        sessionId: String,
        targetPart: HskPart,
        hskLevel: HskLevel,
        format: HskFormat,
        existingGroupQuestions: List<ExamQuestion>,
        avoidTopics: List<String>
    ): List<ExamQuestion> = activeGateway().regenerateQuestionSet(
        sessionId = sessionId,
        targetPart = targetPart,
        hskLevel = hskLevel,
        format = format,
        existingGroupQuestions = existingGroupQuestions,
        avoidTopics = avoidTopics
    )

    override suspend fun generateWritingTasks(sessionId: String, format: HskFormat): List<WritingTask> =
        activeGateway().generateWritingTasks(sessionId, format)

    override suspend fun gradeWriting(sessionId: String, task: WritingTask, answer: String): WritingGrade =
        activeGateway().gradeWriting(sessionId, task, answer)
}
