package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.EstimatedScoreSummary
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.PartAccuracyStat
import com.hanyumock.hsk.domain.model.UserAnswerRecord
import com.hanyumock.hsk.domain.model.WritingGrade

/**
 * Scores an HSK 3.0 Level 6 mock exam.
 *
 * Listening and Reading each contribute up to 100 points from objective accuracy, and Writing
 * contributes up to 100 points from AI grading. HSK has no adaptive difficulty, so the level is
 * fixed at 6 and only the section scores are estimated.
 */
object HskScoreEngine {
    private const val BAND_HALF_WIDTH = 10

    /** Counts correctly answered questions in a list. */
    fun countCorrect(questions: List<ExamQuestion>, answers: Map<String, UserAnswerRecord>): Int =
        questions.count { q -> answers[q.questionId]?.selectedIndex == q.correctIndex }

    /** Computes the full score summary, including writing grades when available. */
    fun computeSummary(session: ExamSessionState): EstimatedScoreSummary {
        val l1Correct = countCorrect(session.listeningUnit1, session.answers)
        val l2Correct = countCorrect(session.listeningUnit2, session.answers)
        val r1Correct = countCorrect(session.readingUnit1, session.answers)
        val r2Correct = countCorrect(session.readingUnit2, session.answers)

        val listeningScore = objectiveSectionScore(
            correct = l1Correct + l2Correct,
            total = session.listeningUnit1.size + session.listeningUnit2.size
        )
        val readingScore = objectiveSectionScore(
            correct = r1Correct + r2Correct,
            total = session.readingUnit1.size + session.readingUnit2.size
        )

        val grades = session.writingTasks.mapNotNull { session.writingGrades[it.taskId] }
        val writingScore = writingSectionScore(grades)
        val total = (listeningScore + readingScore + writingScore)
            .coerceIn(0, EstimatedScoreSummary.MAX_TOTAL_SCORE)

        val allQuestions = session.allQuestions()
        val partStats = HskPart.entries.mapNotNull { part ->
            val partQuestions = allQuestions.filter { it.part == part }
            if (partQuestions.isEmpty()) {
                null
            } else {
                PartAccuracyStat(
                    part = part,
                    correctCount = countCorrect(partQuestions, session.answers),
                    totalCount = partQuestions.size
                )
            }
        }

        return EstimatedScoreSummary(
            totalScore = total,
            bandLow = (total - BAND_HALF_WIDTH).coerceAtLeast(0),
            bandHigh = (total + BAND_HALF_WIDTH).coerceAtMost(EstimatedScoreSummary.MAX_TOTAL_SCORE),
            listeningScore = listeningScore,
            readingScore = readingScore,
            writingScore = writingScore,
            writingTaskScores = grades.map { it.score },
            writingFeedbackJa = grades.map { it.feedbackJa },
            lUnit1Correct = l1Correct,
            lUnit1Total = session.listeningUnit1.size,
            lUnit2Correct = l2Correct,
            lUnit2Total = session.listeningUnit2.size,
            rUnit1Correct = r1Correct,
            rUnit1Total = session.readingUnit1.size,
            rUnit2Correct = r2Correct,
            rUnit2Total = session.readingUnit2.size,
            lLevel = HskLevel.LEVEL_6,
            rLevel = HskLevel.LEVEL_6,
            partStats = partStats
        )
    }

    /** Maps objective accuracy onto the 0-100 section scale. */
    fun objectiveSectionScore(correct: Int, total: Int): Int {
        if (total <= 0) return 0
        val ratio = (correct.toDouble() / total.toDouble()).coerceIn(0.0, 1.0)
        return (ratio * EstimatedScoreSummary.MAX_SECTION_SCORE).toInt()
            .coerceIn(0, EstimatedScoreSummary.MAX_SECTION_SCORE)
    }

    /** Averages AI writing grades onto the 0-100 section scale. */
    fun writingSectionScore(grades: List<WritingGrade>): Int {
        if (grades.isEmpty()) return 0
        val average = grades.sumOf { it.score }.toDouble() / grades.size.toDouble()
        return average.toInt().coerceIn(0, EstimatedScoreSummary.MAX_SECTION_SCORE)
    }
}
