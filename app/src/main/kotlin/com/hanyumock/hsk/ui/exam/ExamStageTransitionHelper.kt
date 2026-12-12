package com.hanyumock.hsk.ui.exam

import com.hanyumock.hsk.domain.engine.HskBlueprint
import com.hanyumock.hsk.domain.model.ExamMode
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.ExamStage

/** Pure state transition and resume decision helpers for [ExamSessionViewModel]. */
internal object ExamStageTransitionHelper {
    sealed interface ResumeAction {
        data object StartInitial : ResumeAction
        data class WaitForStart(val targetStage: ExamStage, val title: String, val prefetchUnit2: Boolean?) :
            ResumeAction
        data class PlayListening(val isUnit2: Boolean) : ResumeAction
        data object GenerateListeningUnit2 : ResumeAction
        data object StartReadingTimer : ResumeAction
        data object TransitionToReadingUnit1 : ResumeAction
        data object GenerateReadingUnit2 : ResumeAction
        data object EnterWriting : ResumeAction
        data object StartWritingTimer : ResumeAction
        data object GradeWriting : ResumeAction
        data object None : ResumeAction
    }

    fun resolveResumeAction(session: ExamSessionState): ResumeAction = when (session.stage) {
        ExamStage.GENERATING_L_U1 -> resolveInitialResume(session)
        ExamStage.LISTENING_U1 -> ResumeAction.PlayListening(isUnit2 = false)
        ExamStage.CAT_BRIDGE_L, ExamStage.GENERATING_L_U2 -> resolveListeningUnit2Resume(session)
        ExamStage.LISTENING_U2 -> ResumeAction.PlayListening(isUnit2 = true)
        ExamStage.READING_U1, ExamStage.READING_U2 -> ResumeAction.StartReadingTimer
        ExamStage.GENERATING_R_U2 -> resolveReadingUnit2Resume(session)
        ExamStage.GENERATING_WRITING -> ResumeAction.EnterWriting
        ExamStage.WRITING -> ResumeAction.StartWritingTimer
        ExamStage.GRADING_WRITING -> ResumeAction.GradeWriting
        ExamStage.COMPLETED -> ResumeAction.None
    }

    private fun resolveInitialResume(session: ExamSessionState): ResumeAction = when {
        session.listeningUnit1.isNotEmpty() -> ResumeAction.WaitForStart(
            ExamStage.LISTENING_U1,
            "テストの準備完了",
            prefetchUnit2 = false
        )
        session.readingUnit1.isNotEmpty() -> ResumeAction.WaitForStart(
            ExamStage.READING_U1,
            "テストの準備完了",
            prefetchUnit2 = null
        )
        else -> ResumeAction.StartInitial
    }

    private fun resolveListeningUnit2Resume(session: ExamSessionState): ResumeAction =
        if (session.listeningUnit2.isNotEmpty()) {
            ResumeAction.WaitForStart(ExamStage.LISTENING_U2, "後半の準備完了", prefetchUnit2 = true)
        } else {
            ResumeAction.GenerateListeningUnit2
        }

    private fun resolveReadingUnit2Resume(session: ExamSessionState): ResumeAction = when {
        session.readingUnit2.isNotEmpty() -> ResumeAction.WaitForStart(
            ExamStage.READING_U2,
            "後半の準備完了",
            prefetchUnit2 = null
        )
        session.readingUnit1.isEmpty() -> ResumeAction.TransitionToReadingUnit1
        else -> ResumeAction.GenerateReadingUnit2
    }

    fun buildStartedUnitSession(session: ExamSessionState, targetStage: ExamStage, nowMs: Long): ExamSessionState =
        when (targetStage) {
            ExamStage.READING_U1 -> session.copy(
                stage = ExamStage.READING_U1,
                currentReadingIndexInUnit = 0,
                readingRemainingSeconds = if (session.mode == ExamMode.PART_PRACTICE) {
                    session.readingRemainingSeconds
                } else {
                    HskBlueprint.readingUnit1.timeLimitSeconds
                },
                updatedAtEpochMs = nowMs
            )
            ExamStage.READING_U2 -> session.copy(
                stage = ExamStage.READING_U2,
                currentReadingIndexInUnit = 0,
                readingRemainingSeconds = HskBlueprint.readingUnit2.timeLimitSeconds,
                updatedAtEpochMs = nowMs
            )
            ExamStage.LISTENING_U2 -> session.copy(
                stage = ExamStage.LISTENING_U2,
                currentListeningIndexInUnit = 0,
                updatedAtEpochMs = nowMs
            )
            else -> session.copy(stage = targetStage, updatedAtEpochMs = nowMs)
        }

    fun replaceGroupInSession(
        session: ExamSessionState,
        groupId: String,
        rebuilt: List<ExamQuestion>,
        nowMs: Long
    ): ExamSessionState {
        fun replaceInList(list: List<ExamQuestion>): List<ExamQuestion> {
            val firstIdx = list.indexOfFirst { it.setGroupId == groupId }
            if (firstIdx < 0) return list
            val without = list.filterNot { it.setGroupId == groupId }.toMutableList()
            without.addAll(firstIdx.coerceAtMost(without.size), rebuilt)
            return without
        }
        return session.copy(
            listeningUnit1 = replaceInList(session.listeningUnit1),
            listeningUnit2 = replaceInList(session.listeningUnit2),
            readingUnit1 = replaceInList(session.readingUnit1),
            readingUnit2 = replaceInList(session.readingUnit2),
            updatedAtEpochMs = nowMs
        )
    }
}
