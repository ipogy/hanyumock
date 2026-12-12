package com.hanyumock.hsk.domain.model

import kotlinx.serialization.Serializable

/** HSK 3.0 (Level 6) sections covered by this mock exam. */
@Serializable
enum class ExamSection {
    LISTENING,
    READING,
    WRITING
}

/** Exam paper format: legacy HSK 2.0 (101 items) or HSK 3.0 (82 items). */
@Serializable
enum class HskFormat(val labelJa: String, val totalQuestions: Int) {
    HSK_2_0(labelJa = "HSK 2.0（旧形式・101問）", totalQuestions = 101),
    HSK_3_0(labelJa = "HSK 3.0（新形式・82問）", totalQuestions = 82)
}

/** Sequential generation units. HSK has no adaptive branching; units only chunk generation. */
@Serializable
enum class ExamUnit {
    UNIT_1,
    UNIT_2
}

/**
 * HSK Level 6 task types shared by the 2.0 and 3.0 papers.
 *
 * Part numbering depends on the paper format, so labels describe the task itself and the
 * blueprint supplies the official order and item counts.
 */
@Serializable
enum class HskPart(
    val number: Int,
    val section: ExamSection,
    val labelJa: String,
    val labelZh: String,
    val optionCount: Int
) {
    LISTENING_1(
        number = 1,
        section = ExamSection.LISTENING,
        labelJa = "听力 · 内容一致",
        labelZh = "听力内容一致",
        optionCount = 4
    ),
    LISTENING_2(
        number = 2,
        section = ExamSection.LISTENING,
        labelJa = "听力 · 长文",
        labelZh = "听力长文",
        optionCount = 4
    ),
    LISTENING_3(
        number = 3,
        section = ExamSection.LISTENING,
        labelJa = "听力 · 采访",
        labelZh = "听力采访",
        optionCount = 4
    ),
    READING_ERROR(
        number = 4,
        section = ExamSection.READING,
        labelJa = "阅读 · 病句（誤文選択）",
        labelZh = "阅读病句",
        optionCount = 4
    ),
    READING_1(
        number = 5,
        section = ExamSection.READING,
        labelJa = "阅读 · 词语填空",
        labelZh = "阅读词语填空",
        optionCount = 4
    ),
    READING_2(
        number = 6,
        section = ExamSection.READING,
        labelJa = "阅读 · 句子填空",
        labelZh = "阅读句子填空",
        optionCount = 6
    ),
    READING_3(
        number = 7,
        section = ExamSection.READING,
        labelJa = "阅读 · 長文読解",
        labelZh = "阅读长文",
        optionCount = 4
    ),
    WRITING_SUMMARY(
        number = 8,
        section = ExamSection.WRITING,
        labelJa = "书写 · 缩写（要約）",
        labelZh = "书写缩写",
        optionCount = 0
    ),
    WRITING_1(
        number = 9,
        section = ExamSection.WRITING,
        labelJa = "书写 · 实用文",
        labelZh = "书写实用文",
        optionCount = 0
    ),
    WRITING_2(
        number = 10,
        section = ExamSection.WRITING,
        labelJa = "书写 · 作文",
        labelZh = "书写作文",
        optionCount = 0
    );

    /** Part number within its own section for the given paper format. */
    fun partNumber(format: HskFormat): Int = PART_NUMBERS.getValue(format).getValue(this)

    /** Display label including the section part number for the given format. */
    fun labelFor(format: HskFormat): String = "第${partNumber(format)}部 · $labelJa"

    private companion object {
        val PART_NUMBERS: Map<HskFormat, Map<HskPart, Int>> = mapOf(
            HskFormat.HSK_3_0 to mapOf(
                LISTENING_1 to 1,
                LISTENING_2 to 2,
                LISTENING_3 to 3,
                READING_1 to 1,
                READING_2 to 2,
                READING_3 to 3,
                WRITING_1 to 1,
                WRITING_2 to 2
            ),
            HskFormat.HSK_2_0 to mapOf(
                LISTENING_1 to 1,
                LISTENING_3 to 2,
                LISTENING_2 to 3,
                READING_ERROR to 1,
                READING_1 to 2,
                READING_2 to 3,
                READING_3 to 4,
                WRITING_SUMMARY to 1
            )
        )
    }
}

/** HSK 1-6 target levels, used both as generation difficulty and as the score band. */
@Serializable
enum class HskLevel(val level: Int, val vocabularySize: Int, val scoreWeight: Double) {
    LEVEL_1(level = 1, vocabularySize = 150, scoreWeight = 0.85),
    LEVEL_2(level = 2, vocabularySize = 300, scoreWeight = 0.92),
    LEVEL_3(level = 3, vocabularySize = 600, scoreWeight = 1.00),
    LEVEL_4(level = 4, vocabularySize = 1200, scoreWeight = 1.08),
    LEVEL_5(level = 5, vocabularySize = 2500, scoreWeight = 1.16),
    LEVEL_6(level = 6, vocabularySize = 5000, scoreWeight = 1.24);

    val title: String
        get() = "HSK $level"

    val bandLabel: String
        get() = "HSK $level · 约 $vocabularySize 词"

    companion object {
        fun fromLevel(level: Int): HskLevel = entries.firstOrNull { it.level == level } ?: LEVEL_3

        fun clamped(level: Int): HskLevel = fromLevel(level.coerceIn(1, entries.size))
    }
}

/**
 * Voice profiles for Mandarin TTS. The provider still decides the actual timbre; these profiles
 * give the question writer and the audio synthesizer a stable way to distinguish speakers.
 */
@Serializable
enum class MandarinVoice(val code: String, val displayLabel: String, val styleDirective: String) {
    FEMALE_WARM("F1", "女声 A", "warm standard Mandarin female voice, natural conversational pace"),
    FEMALE_CLEAR("F2", "女声 B", "clear standard Mandarin female narrator, exam-announcer pace"),
    MALE_CALM("M1", "男声 A", "calm standard Mandarin male voice, natural conversational pace"),
    MALE_YOUNG("M2", "男声 B", "young standard Mandarin male voice, light and clear")
}

/** Practice vs. full HSK mock exam mode. */
@Serializable
enum class ExamMode {
    MOCK_EXAM,
    PART_PRACTICE
}

/** Overall progression stage of an active or completed exam session. */
@Serializable
enum class ExamStage {
    GENERATING_L_U1,
    LISTENING_U1,
    CAT_BRIDGE_L,
    GENERATING_L_U2,
    LISTENING_U2,
    READING_U1,
    GENERATING_R_U2,
    READING_U2,
    GENERATING_WRITING,
    WRITING,
    GRADING_WRITING,
    COMPLETED
}

/** Answer option displayed in UI or spoken in listening audio. */
@Serializable
data class QuestionOption(
    val label: String,
    val text: String,
    val translationJa: String = "",
    val noteJa: String = "",
    val pinyin: String = ""
)

/** Key vocabulary item attached to a question set for review. */
@Serializable
data class VocabularyEntry(val word: String, val pinyin: String = "", val meaningJa: String)

/** Structured graphic table rendered natively in Compose. */
@Serializable
data class GraphicTableData(
    val graphicType: String = "TABLE",
    val title: String,
    val subtitle: String = "",
    val headers: List<String>,
    val rows: List<List<String>>,
    val footnote: String = ""
)

/** Reading passage document. */
@Serializable
data class DocumentPassage(
    val docLabel: String,
    val docType: String,
    val titleOrSubject: String = "",
    val metadataLines: List<String> = emptyList(),
    val bodyText: String,
    val tableData: GraphicTableData? = null,
    val translationJa: String = ""
)

/** Individual spoken turn in Listening scripts (used for TTS and bilingual review). */
@Serializable
data class ListeningTurn(
    val speakerId: String,
    val roleName: String = "",
    val voice: MandarinVoice = MandarinVoice.FEMALE_WARM,
    val text: String,
    val translationJa: String = "",
    val ttsStyleHint: String = ""
)

/** Reference to generated or bundled audio clips for a listening question or set. */
@Serializable
data class QuestionAudioSpec(
    val audioGroupId: String,
    val mainAudioPath: String? = null,
    val optionAudioPaths: List<String> = emptyList(),
    val segmentAudioPaths: List<String> = emptyList(),
    val questionPromptAudioPath: String? = null,
    val preReadSeconds: Int = 0,
    val postAnswerPauseSeconds: Int = 5,
    val voicesLabel: String = "F1"
)

/** Unified domain question unit persisted in DB and rendered across exam & review screens. */
@Serializable
data class ExamQuestion(
    val questionId: String,
    val setGroupId: String,
    val section: ExamSection,
    val unit: ExamUnit,
    val part: HskPart,
    val indexInUnit: Int,
    val globalNumber: Int,
    val hskLevel: HskLevel,
    val topic: String,
    val prompt: String,
    val promptPinyin: String = "",
    val promptJa: String = "",
    val options: List<QuestionOption>,
    val correctIndex: Int,
    val explanationJa: String,
    val distractorNotesJa: String = "",
    val evidenceQuote: String = "",
    val evidenceDocIndex: Int = 0,
    val graphicTable: GraphicTableData? = null,
    val passages: List<DocumentPassage> = emptyList(),
    val listeningTurns: List<ListeningTurn> = emptyList(),
    val audioSpec: QuestionAudioSpec? = null,
    val vocabulary: List<VocabularyEntry> = emptyList(),
    val blankMarkerNumber: Int? = null
)

/** User answer and review markup for a single question. */
@Serializable
data class UserAnswerRecord(
    val selectedIndex: Int? = null,
    val eliminatedIndices: Set<Int> = emptySet(),
    val isFlagged: Boolean = false
)

/** Accuracy summary per HSK Part. */
@Serializable
data class PartAccuracyStat(val part: HskPart, val correctCount: Int, val totalCount: Int) {
    val accuracyPercent: Int
        get() = if (totalCount == 0) 0 else ((correctCount * 100.0) / totalCount).toInt()
}

/** HSK 3.0 Level 6 writing task kind. */
@Serializable
enum class WritingTaskType {
    PRACTICAL_TEXT,
    OPINION_ESSAY,
    SUMMARY
}

/** AI-generated writing prompt (question 81 or 82). */
@Serializable
data class WritingTask(
    val taskId: String,
    val number: Int,
    val type: WritingTaskType,
    val part: HskPart,
    val promptZh: String,
    val promptJa: String,
    val requirements: List<String> = emptyList(),
    val minChars: Int,
    val referenceAnswer: String = "",
    val keyPoints: List<String> = emptyList(),
    /** Source article for HSK 2.0 summary tasks. */
    val sourceText: String = "",
    val sourceTranslationJa: String = ""
)

/** AI grading result for a submitted writing answer. */
@Serializable
data class WritingGrade(
    val taskId: String,
    val score: Int,
    val feedbackJa: String,
    val strengthsJa: List<String> = emptyList(),
    val improvementsJa: List<String> = emptyList(),
    val correctedText: String = "",
    val modelAnswer: String = ""
)

/**
 * Estimated score breakdown computed at exam completion.
 *
 * HSK 3.0 Level 6 reports 100 points per section across Listening / Reading / Writing, so the
 * mock total is 0-300. The reference pass line is 180 (60%), matching the HSK 2.0 convention;
 * CTI does not publish a 3.0 cut-off, so the result screen labels it as a reference value.
 */
@Serializable
data class EstimatedScoreSummary(
    val totalScore: Int,
    val bandLow: Int,
    val bandHigh: Int,
    val listeningScore: Int,
    val readingScore: Int,
    val writingScore: Int = 0,
    val writingTaskScores: List<Int> = emptyList(),
    val writingFeedbackJa: List<String> = emptyList(),
    val lUnit1Correct: Int,
    val lUnit1Total: Int,
    val lUnit2Correct: Int,
    val lUnit2Total: Int,
    val rUnit1Correct: Int,
    val rUnit1Total: Int,
    val rUnit2Correct: Int,
    val rUnit2Total: Int,
    val lLevel: HskLevel,
    val rLevel: HskLevel,
    val partStats: List<PartAccuracyStat>,
    val passLine: Int = DEFAULT_PASS_LINE
) {
    val totalCorrect: Int
        get() = lUnit1Correct + lUnit2Correct + rUnit1Correct + rUnit2Correct

    val totalQuestions: Int
        get() = lUnit1Total + lUnit2Total + rUnit1Total + rUnit2Total

    val passed: Boolean
        get() = totalScore >= passLine

    companion object {
        const val DEFAULT_PASS_LINE = 180
        const val MAX_TOTAL_SCORE = 300
        const val MAX_SECTION_SCORE = 100
    }
}

/** Complete persisted exam session supporting interruption and resume. */
@Serializable
data class ExamSessionState(
    val sessionId: String,
    val title: String,
    val mode: ExamMode,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val stage: ExamStage,
    val format: HskFormat = HskFormat.HSK_3_0,
    val practicePart: HskPart? = null,
    val targetLevel: HskLevel = HskLevel.LEVEL_6,
    val lLevel: HskLevel = HskLevel.LEVEL_6,
    val rLevel: HskLevel = HskLevel.LEVEL_6,
    val listeningUnit1: List<ExamQuestion> = emptyList(),
    val listeningUnit2: List<ExamQuestion> = emptyList(),
    val readingUnit1: List<ExamQuestion> = emptyList(),
    val readingUnit2: List<ExamQuestion> = emptyList(),
    val writingTasks: List<WritingTask> = emptyList(),
    val answers: Map<String, UserAnswerRecord> = emptyMap(),
    val writingAnswers: Map<String, String> = emptyMap(),
    val writingGrades: Map<String, WritingGrade> = emptyMap(),
    val currentListeningIndexInUnit: Int = 0,
    val currentReadingIndexInUnit: Int = 0,
    val readingRemainingSeconds: Int = 0,
    val writingRemainingSeconds: Int = 0,
    val summary: EstimatedScoreSummary? = null,
    val useExistingPoolOnly: Boolean = false
) {
    fun allQuestions(): List<ExamQuestion> = listeningUnit1 + listeningUnit2 + readingUnit1 + readingUnit2

    fun currentUnitQuestions(): List<ExamQuestion> = when (stage) {
        ExamStage.LISTENING_U1 -> listeningUnit1
        ExamStage.LISTENING_U2 -> listeningUnit2
        ExamStage.READING_U1 -> readingUnit1
        ExamStage.READING_U2 -> readingUnit2
        else -> emptyList()
    }

    fun writingAnswer(taskId: String): String = writingAnswers[taskId].orEmpty()
}

// =========================================================================
// Structured Output Response DTOs (Listening 1-4 / Reading 1-3 + Solver Check)
// =========================================================================

/** Short dialogue item used by HSK Listening Parts 1-2. */
@Serializable
data class DialogueOptionDto(
    val label: String,
    val text: String,
    val pinyin: String = "",
    val translationJa: String,
    val distractorTrapType: String = ""
)

@Serializable
data class DialogueQuestionDto(
    val scenario: String,
    val prompt: String,
    val promptPinyin: String = "",
    val promptJa: String,
    val options: List<DialogueOptionDto>,
    val correctIndex: Int,
    val explanationJa: String
)

@Serializable
data class DialogueBatchResponseDto(val questions: List<DialogueQuestionDto>)

@Serializable
data class ConversationSpeakerDto(val speakerId: String, val roleName: String, val gender: String, val voice: String)

@Serializable
data class ConversationTurnDto(
    val speakerId: String,
    val text: String,
    val pinyin: String = "",
    val ttsStyleHint: String,
    val translationJa: String
)

@Serializable
data class GraphicDto(
    val graphicType: String,
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footnote: String
)

@Serializable
data class AudioSetOptionDto(val label: String, val text: String, val pinyin: String = "", val translationJa: String)

@Serializable
data class AudioSetQuestionDto(
    val questionCategory: String,
    val question: String,
    val questionPinyin: String = "",
    val questionJa: String,
    val options: List<AudioSetOptionDto>,
    val correctIndex: Int,
    val evidenceQuote: String,
    val explanationJa: String
)

@Serializable
data class ConversationSetResponseDto(
    val topic: String,
    val speakers: List<ConversationSpeakerDto>,
    val turns: List<ConversationTurnDto>,
    val hasGraphic: Boolean,
    val graphic: GraphicDto? = null,
    val questions: List<AudioSetQuestionDto>,
    val vocabulary: List<VocabularyEntry>
)

@Serializable
data class MonologueSpeakerDto(val roleName: String, val gender: String, val voice: String, val speechCategory: String)

@Serializable
data class MonologueSegmentDto(
    val text: String,
    val pinyin: String = "",
    val ttsStyleHint: String,
    val translationJa: String
)

@Serializable
data class MonologueSetResponseDto(
    val topic: String,
    val speaker: MonologueSpeakerDto,
    val segments: List<MonologueSegmentDto>,
    val hasGraphic: Boolean,
    val graphic: GraphicDto? = null,
    val questions: List<AudioSetQuestionDto>,
    val vocabulary: List<VocabularyEntry>
)

@Serializable
data class ReadingFillOptionDto(val label: String, val text: String, val pinyin: String = "", val partOfSpeech: String)

@Serializable
data class ReadingFillQuestionDto(
    val grammarCategory: String,
    val sentenceWithBlank: String,
    val translationJa: String,
    val options: List<ReadingFillOptionDto>,
    val correctIndex: Int,
    val explanationJa: String,
    val distractorNotesJa: String
)

@Serializable
data class ReadingFillBatchResponseDto(val questions: List<ReadingFillQuestionDto>)

@Serializable
data class ClozeOptionDto(val label: String, val text: String, val pinyin: String = "")

@Serializable
data class ClozeQuestionDto(
    val markerNumber: Int,
    val blankType: String,
    val options: List<ClozeOptionDto>,
    val correctIndex: Int,
    val explanationJa: String
)

@Serializable
data class ReadingClozeSetResponseDto(
    val documentType: String,
    val headerLines: List<String>,
    val passageWithMarkers: String,
    val translationJa: String,
    val questions: List<ClozeQuestionDto>,
    val vocabulary: List<VocabularyEntry>
)

@Serializable
data class PassageTableDto(val headers: List<String>, val rows: List<List<String>>)

@Serializable
data class PassageMetadataPairDto(val key: String, val value: String)

@Serializable
data class PassageDocumentDto(
    val docLabel: String,
    val docType: String,
    val titleOrSubject: String,
    val metadataPairs: List<PassageMetadataPairDto>,
    val bodyText: String,
    val tableData: PassageTableDto? = null,
    val translationJa: String
)

@Serializable
data class PassageQuestionDto(
    val questionType: String,
    val question: String,
    val questionPinyin: String = "",
    val questionJa: String,
    val options: List<AudioSetOptionDto>,
    val correctIndex: Int,
    val evidenceDocIndex: Int,
    val evidenceQuote: String,
    val explanationJa: String
)

@Serializable
data class ReadingPassageSetResponseDto(
    val passageSetType: String,
    val documents: List<PassageDocumentDto>,
    val questions: List<PassageQuestionDto>,
    val vocabulary: List<VocabularyEntry>
)

@Serializable
data class SolverCheckResponseDto(val selectedIndex: Int, val isUnambiguous: Boolean, val reason: String)

// =========================================================================
// HSK 3.0 Reading Part 2 (sentence fill) and Writing DTOs
// =========================================================================

/** One shared option bank of 6 sentences for 5 blanks (HSK 6 Reading Part 2). */
@Serializable
data class SentenceFillSetResponseDto(
    val topic: String,
    val documentType: String = "ARTICLE",
    val passageWithMarkers: String,
    val translationJa: String,
    val options: List<ClozeOptionDto>,
    val answers: List<SentenceFillAnswerDto>,
    val vocabulary: List<VocabularyEntry> = emptyList()
)

@Serializable
data class SentenceFillAnswerDto(val markerNumber: Int, val correctOptionIndex: Int, val explanationJa: String)

/** Generated writing task set (questions 81 and 82). */
@Serializable
data class WritingTaskSetResponseDto(val tasks: List<WritingTaskDto>)

@Serializable
data class WritingTaskDto(
    val type: String,
    val promptZh: String,
    val promptJa: String,
    val requirements: List<String>,
    val minChars: Int,
    val keyPoints: List<String>,
    val referenceAnswer: String
)

/** AI grading response for a single writing submission. */
@Serializable
data class WritingGradeResponseDto(
    val score: Int,
    val feedbackJa: String,
    val strengthsJa: List<String>,
    val improvementsJa: List<String>,
    val correctedText: String,
    val modelAnswer: String
)

/** HSK 2.0 Reading Part 1 (病句): choose the one sentence with a grammatical error. */
@Serializable
data class ReadingErrorOptionDto(val label: String, val text: String)

@Serializable
data class ReadingErrorQuestionDto(
    val options: List<ReadingErrorOptionDto>,
    val correctIndex: Int,
    val errorType: String,
    val explanationJa: String,
    val correctedSentence: String
)

@Serializable
data class ReadingErrorBatchResponseDto(val questions: List<ReadingErrorQuestionDto>)

/** HSK 2.0 Writing summary task (read ~1000 chars, write ~400 chars). */
@Serializable
data class WritingSummaryTaskDto(
    val sourceText: String,
    val sourceTranslationJa: String,
    val promptJa: String,
    val keyPoints: List<String>,
    val referenceAnswer: String
)
