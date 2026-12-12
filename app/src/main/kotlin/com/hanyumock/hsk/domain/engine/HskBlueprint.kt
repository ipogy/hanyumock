package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.ExamSection
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.HskFormat
import com.hanyumock.hsk.domain.model.HskPart

/** Specification for a reading passage set (Reading long-passage parts). */
data class PassageSetSpec(val passageCount: Int, val questionCount: Int) {
    val passageSetType: String
        get() = when (passageCount) {
            1 -> "SINGLE"
            2 -> "DOUBLE"
            else -> "TRIPLE"
        }
}

/**
 * Structure blueprint for one generation unit.
 *
 * Counts are expressed as material sets plus questions per material so the same class can
 * describe both HSK 2.0 (101 items) and HSK 3.0 (82 items).
 */
data class UnitBlueprint(
    val section: ExamSection,
    val unit: ExamUnit,
    val timeLimitSeconds: Int,
    val l1Count: Int = 0,
    val l2Passages: Int = 0,
    val l2QuestionsPerPassage: Int = HskBlueprint.QUESTIONS_PER_LISTENING_PASSAGE,
    val l3Interviews: Int = 0,
    val l3QuestionsPerInterview: Int = HskBlueprint.QUESTIONS_PER_INTERVIEW,
    val rErrorCount: Int = 0,
    val r1Count: Int = 0,
    val r2Sets: Int = 0,
    val r2BlanksPerSet: Int = HskBlueprint.QUESTIONS_PER_SENTENCE_FILL_SET,
    val r2OptionCount: Int = 6,
    val r3Passages: Int = 0,
    val r3QuestionsPerPassage: Int = HskBlueprint.QUESTIONS_PER_READING_PASSAGE
) {
    val totalQuestions: Int
        get() = l1Count +
            l2Passages * l2QuestionsPerPassage +
            l3Interviews * l3QuestionsPerInterview +
            rErrorCount +
            r1Count +
            r2Sets * r2BlanksPerSet +
            r3Passages * r3QuestionsPerPassage
}

/** The four generation units plus writing configuration for one paper format. */
data class ExamBlueprint(
    val format: HskFormat,
    val listeningUnit1: UnitBlueprint,
    val listeningUnit2: UnitBlueprint,
    val readingUnit1: UnitBlueprint,
    val readingUnit2: UnitBlueprint,
    val writingTaskCount: Int,
    val writingSeconds: Int
) {
    val listeningQuestions: Int get() = listeningUnit1.totalQuestions + listeningUnit2.totalQuestions
    val readingQuestions: Int get() = readingUnit1.totalQuestions + readingUnit2.totalQuestions
}

/** HSK Level 6 exam and Part Practice blueprints for both paper formats. */
object HskBlueprint {
    const val QUESTIONS_PER_LISTENING_PASSAGE = 4
    const val QUESTIONS_PER_INTERVIEW = 4
    const val QUESTIONS_PER_SENTENCE_FILL_SET = 5
    const val QUESTIONS_PER_READING_PASSAGE = 4

    const val LISTENING_SECONDS = 30 * 60
    const val READING_UNIT_1_SECONDS = 20 * 60
    const val READING_UNIT_2_SECONDS = 20 * 60
    const val READING_2_0_UNIT_SECONDS = 25 * 60
    const val WRITING_SECONDS = 45 * 60
    const val PART_PRACTICE_READING_SECONDS = 10 * 60

    /** HSK 3.0 (82 items): Listening 40 / Reading 40 / Writing 2. */
    val hsk30: ExamBlueprint = ExamBlueprint(
        format = HskFormat.HSK_3_0,
        listeningUnit1 = UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = 0,
            l1Count = 8,
            l2Passages = 2
        ),
        listeningUnit2 = UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_2,
            timeLimitSeconds = 0,
            l2Passages = 3,
            l3Interviews = 3
        ),
        readingUnit1 = UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = READING_UNIT_1_SECONDS,
            r1Count = 10,
            r2Sets = 2
        ),
        readingUnit2 = UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_2,
            timeLimitSeconds = READING_UNIT_2_SECONDS,
            r3Passages = 5
        ),
        writingTaskCount = 2,
        writingSeconds = WRITING_SECONDS
    )

    /**
     * HSK 2.0 (101 items): Listening 50 / Reading 50 / Writing 1 (summary).
     *
     * Listening Unit 2 also carries the long-passage part because the session stores only two
     * listening units; both are generated in parallel so the burst stays acceptable.
     */
    val hsk20: ExamBlueprint = ExamBlueprint(
        format = HskFormat.HSK_2_0,
        listeningUnit1 = UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = 0,
            l1Count = 15
        ),
        listeningUnit2 = UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_2,
            timeLimitSeconds = 0,
            l2Passages = 5,
            l3Interviews = 3,
            l3QuestionsPerInterview = 5
        ),
        readingUnit1 = UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = READING_2_0_UNIT_SECONDS,
            rErrorCount = 10,
            r1Count = 10
        ),
        readingUnit2 = UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_2,
            timeLimitSeconds = READING_2_0_UNIT_SECONDS,
            r2Sets = 2,
            r2OptionCount = 5,
            r3Passages = 5
        ),
        writingTaskCount = 1,
        writingSeconds = WRITING_SECONDS
    )

    fun forFormat(format: HskFormat): ExamBlueprint = when (format) {
        HskFormat.HSK_2_0 -> hsk20
        HskFormat.HSK_3_0 -> hsk30
    }

    /** Backwards-compatible aliases for the default (HSK 3.0) paper. */
    val listeningUnit1: UnitBlueprint get() = hsk30.listeningUnit1
    val listeningUnit2: UnitBlueprint get() = hsk30.listeningUnit2
    val readingUnit1: UnitBlueprint get() = hsk30.readingUnit1
    val readingUnit2: UnitBlueprint get() = hsk30.readingUnit2

    /** Focused mini-practice blueprint for quick study by part and paper format. */
    fun partPractice(part: HskPart, format: HskFormat = HskFormat.HSK_3_0): UnitBlueprint = when (part) {
        HskPart.LISTENING_1 -> UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = 0,
            l1Count = if (format == HskFormat.HSK_2_0) 15 else 8
        )
        HskPart.LISTENING_2 -> UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = 0,
            l2Passages = 2
        )
        HskPart.LISTENING_3 -> UnitBlueprint(
            section = ExamSection.LISTENING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = 0,
            l3Interviews = 2,
            l3QuestionsPerInterview = if (format == HskFormat.HSK_2_0) 5 else 4
        )
        HskPart.READING_ERROR -> UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = PART_PRACTICE_READING_SECONDS,
            rErrorCount = 10
        )
        HskPart.READING_1 -> UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = PART_PRACTICE_READING_SECONDS,
            r1Count = 10
        )
        HskPart.READING_2 -> UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = PART_PRACTICE_READING_SECONDS,
            r2Sets = 2,
            r2OptionCount = if (format == HskFormat.HSK_2_0) 5 else 6
        )
        HskPart.READING_3 -> UnitBlueprint(
            section = ExamSection.READING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = PART_PRACTICE_READING_SECONDS,
            r3Passages = 3
        )
        HskPart.WRITING_SUMMARY, HskPart.WRITING_1, HskPart.WRITING_2 -> UnitBlueprint(
            section = ExamSection.WRITING,
            unit = ExamUnit.UNIT_1,
            timeLimitSeconds = WRITING_SECONDS
        )
    }
}
