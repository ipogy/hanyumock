package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.ConversationSetResponseDto
import com.hanyumock.hsk.domain.model.DialogueBatchResponseDto
import com.hanyumock.hsk.domain.model.MonologueSetResponseDto
import com.hanyumock.hsk.domain.model.ReadingClozeSetResponseDto
import com.hanyumock.hsk.domain.model.ReadingErrorBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingFillBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingPassageSetResponseDto
import com.hanyumock.hsk.domain.model.SentenceFillSetResponseDto
import com.hanyumock.hsk.domain.model.WritingGradeResponseDto
import com.hanyumock.hsk.domain.model.WritingSummaryTaskDto
import com.hanyumock.hsk.domain.model.WritingTaskSetResponseDto

/** Deterministic validator enforcing HSK structural invariants on LLM JSON outputs. */
object QuestionValidator {
    private const val STANDARD_CHOICES = 4
    private const val AUDIO_SET_QUESTIONS = 4
    private const val CLOZE_QUESTIONS = 4
    private const val CLOZE_MARKER_COUNT = 4
    private const val SENTENCE_FILL_OPTIONS = 6
    private const val SENTENCE_FILL_BLANKS = 5
    private const val MIN_PRACTICAL_CHARS = 150
    private const val MIN_ESSAY_CHARS = 300
    private const val MIN_SUMMARY_SOURCE_CHARS = 400
    private const val MIN_SUMMARY_KEY_POINTS = 3
    private const val MAX_WRITING_SCORE = 100
    private const val BLANK_TOKEN = "____"

    fun validateDialogueBatch(dto: DialogueBatchResponseDto, expectedCount: Int, optionCount: Int): List<String> {
        val errors = mutableListOf<String>()
        if (dto.questions.size != expectedCount) {
            errors += "Listening dialogue: expected $expectedCount questions, got ${dto.questions.size}."
        }
        dto.questions.forEachIndexed { idx, q ->
            if (q.prompt.isBlank()) errors += "Dialogue[$idx] prompt blank."
            if (SpeechScriptCleaner.containsSpeakerLabel(q.prompt)) {
                errors += "Dialogue[$idx] prompt contains a speaker label; labels are spoken by TTS."
            }
            if (q.options.size != optionCount) errors += "Dialogue[$idx] must have $optionCount options."
            if (q.correctIndex !in 0 until optionCount) errors += "Dialogue[$idx] correctIndex out of range."
            if (q.options.any { it.text.isBlank() }) errors += "Dialogue[$idx] has blank option."
            if (q.options.map { it.text.trim() }.distinct().size != optionCount) {
                errors += "Dialogue[$idx] contains duplicate option text."
            }
        }
        return errors
    }

    fun validateConversationSet(
        dto: ConversationSetResponseDto,
        expectGraphic: Boolean,
        questionCount: Int = AUDIO_SET_QUESTIONS
    ): List<String> {
        val errors = mutableListOf<String>()
        val speakerIds = dto.speakers.map { it.speakerId }.toSet()
        if (dto.speakers.size != 2) errors += "Conversation requires 2 speakers."
        if (dto.turns.isEmpty()) errors += "Conversation turns cannot be empty."
        if (dto.turns.any { it.speakerId !in speakerIds || it.text.isBlank() }) {
            errors += "Conversation contains undefined speakerId or empty turn text."
        }
        if (dto.turns.any { SpeechScriptCleaner.containsSpeakerLabel(it.text) }) {
            errors += "Conversation turn text contains a speaker label; labels are spoken by TTS."
        }
        if (expectGraphic && dto.graphic == null) {
            errors += "Conversation graphic expected but graphic object is null."
        }
        dto.graphic?.let { g ->
            if (g.headers.isEmpty() || g.rows.any { it.size != g.headers.size }) {
                errors += "Conversation graphic row width does not match headers."
            }
        }
        if (dto.questions.size != questionCount) {
            errors += "Conversation must have $questionCount questions."
        }
        errors +=
            validateAudioSetQuestions(
                "Conversation",
                dto.questions.size,
                dto.questions.map {
                    it.options.size to
                        it.correctIndex
                }
            )
        return errors
    }

    fun validateMonologueSet(dto: MonologueSetResponseDto, expectGraphic: Boolean): List<String> {
        val errors = mutableListOf<String>()
        if (dto.segments.isEmpty() || dto.segments.any { it.text.isBlank() }) {
            errors += "Monologue segments cannot be empty."
        }
        if (dto.segments.any { SpeechScriptCleaner.containsSpeakerLabel(it.text) }) {
            errors += "Monologue segment text contains a speaker label; labels are spoken by TTS."
        }
        if (expectGraphic && dto.graphic == null) {
            errors += "Monologue graphic expected but graphic object is null."
        }
        dto.graphic?.let { g ->
            if (g.headers.isEmpty() || g.rows.any { it.size != g.headers.size }) {
                errors += "Monologue graphic row width does not match headers."
            }
        }
        if (dto.questions.size != AUDIO_SET_QUESTIONS) {
            errors += "Monologue must have $AUDIO_SET_QUESTIONS questions."
        }
        errors +=
            validateAudioSetQuestions(
                "Monologue",
                dto.questions.size,
                dto.questions.map {
                    it.options.size to
                        it.correctIndex
                }
            )
        return errors
    }

    private fun validateAudioSetQuestions(
        label: String,
        questionCount: Int,
        optionInfo: List<Pair<Int, Int>>
    ): List<String> {
        val errors = mutableListOf<String>()
        if (questionCount != AUDIO_SET_QUESTIONS) return errors
        optionInfo.forEachIndexed { idx, (optionCount, correctIndex) ->
            if (optionCount != STANDARD_CHOICES) errors += "$label Q[$idx] needs $STANDARD_CHOICES options."
            if (correctIndex !in 0 until STANDARD_CHOICES) errors += "$label Q[$idx] correctIndex invalid."
        }
        return errors
    }

    fun validateReadingFillBatch(dto: ReadingFillBatchResponseDto, expectedCount: Int): List<String> {
        val errors = mutableListOf<String>()
        if (dto.questions.size != expectedCount) {
            errors += "Reading fill: expected $expectedCount questions, got ${dto.questions.size}."
        }
        dto.questions.forEachIndexed { idx, q ->
            val blankMatches = Regex(Regex.escape(BLANK_TOKEN)).findAll(q.sentenceWithBlank).count()
            if (blankMatches != 1) {
                errors += "Reading fill[$idx] must contain '$BLANK_TOKEN' exactly once (found $blankMatches)."
            }
            if (q.options.size != STANDARD_CHOICES) errors += "Reading fill[$idx] needs $STANDARD_CHOICES options."
            if (q.correctIndex !in 0 until STANDARD_CHOICES) errors += "Reading fill[$idx] correctIndex invalid."
            if (q.options.map { it.text.trim() }.distinct().size != STANDARD_CHOICES) {
                errors += "Reading fill[$idx] has duplicate choice text."
            }
        }
        return errors
    }

    fun validateReadingClozeSet(dto: ReadingClozeSetResponseDto): List<String> {
        val errors = mutableListOf<String>()
        if (dto.questions.size != CLOZE_QUESTIONS) {
            errors += "Reading cloze must have $CLOZE_QUESTIONS questions."
        }
        for (marker in 1..CLOZE_MARKER_COUNT) {
            val count = Regex("\\[$marker]").findAll(dto.passageWithMarkers).count()
            if (count != 1) {
                errors += "Cloze passage must contain [$marker] exactly once (found $count)."
            }
        }
        val markerSet = dto.questions.map { it.markerNumber }.toSet()
        if (markerSet != (1..CLOZE_MARKER_COUNT).toSet()) {
            errors += "Cloze questions must map cleanly to markers 1..4."
        }
        dto.questions.forEachIndexed { idx, q ->
            if (q.options.size != STANDARD_CHOICES) errors += "Cloze[$idx] needs $STANDARD_CHOICES options."
            if (q.correctIndex !in 0 until STANDARD_CHOICES) errors += "Cloze[$idx] correctIndex invalid."
        }
        return errors
    }

    fun validateReadingPassageSet(dto: ReadingPassageSetResponseDto, spec: PassageSetSpec): List<String> {
        val errors = mutableListOf<String>()
        if (dto.documents.size != spec.passageCount) {
            errors += "Reading passage expected ${spec.passageCount} documents, got ${dto.documents.size}."
        }
        if (dto.questions.size != spec.questionCount) {
            errors += "Reading passage expected ${spec.questionCount} questions, got ${dto.questions.size}."
        }
        if (dto.documents.any { it.bodyText.isBlank() }) {
            errors += "Reading passage document body cannot be blank."
        }
        dto.questions.forEachIndexed { idx, q ->
            if (q.options.size != STANDARD_CHOICES) errors += "Reading passage[$idx] needs $STANDARD_CHOICES options."
            if (q.correctIndex !in 0 until STANDARD_CHOICES) errors += "Reading passage[$idx] correctIndex invalid."
            if (q.evidenceDocIndex !in dto.documents.indices) {
                errors += "Reading passage[$idx] evidenceDocIndex ${q.evidenceDocIndex} out of bounds."
            }
            if (q.questionType == "SENTENCE_INSERTION") {
                val docText = dto.documents.getOrNull(q.evidenceDocIndex)?.bodyText.orEmpty()
                val hasAllMarkers = (1..CLOZE_MARKER_COUNT).all { m -> docText.contains("[$m]") }
                if (!hasAllMarkers) {
                    errors += "Reading passage[$idx] SENTENCE_INSERTION requires [1]..[4] markers in target document."
                }
            }
        }
        return errors
    }

    /** Validates the HSK 3.0 Level 6 sentence-fill set (6-option bank, 5 blanks, one unused). */
    fun validateSentenceFillSet(dto: SentenceFillSetResponseDto, optionCount: Int = 6): List<String> {
        val errors = mutableListOf<String>()
        if (dto.options.size != optionCount) {
            errors += "Sentence fill needs $optionCount options, got ${dto.options.size}."
        }
        if (dto.answers.size != SENTENCE_FILL_BLANKS) {
            errors += "Sentence fill needs $SENTENCE_FILL_BLANKS answers, got ${dto.answers.size}."
        }
        if (dto.passageWithMarkers.isBlank()) errors += "Sentence fill passage is blank."
        if (dto.answers.map { it.markerNumber }.sorted() != (1..SENTENCE_FILL_BLANKS).toList()) {
            errors += "Sentence fill markers must be 1..$SENTENCE_FILL_BLANKS."
        }
        if (dto.answers.map { it.correctOptionIndex }.distinct().size != dto.answers.size) {
            errors += "Sentence fill answers must use distinct option indices."
        }
        dto.answers.forEach { a ->
            if (a.correctOptionIndex !in dto.options.indices) {
                errors += "Sentence fill marker ${a.markerNumber} option index out of range."
            }
        }
        if (dto.options.any { it.text.isBlank() }) errors += "Sentence fill has a blank option."
        return errors
    }

    /** Validates the two HSK 3.0 Level 6 writing tasks (question 81 practical text, 82 essay). */
    fun validateWritingTaskSet(dto: WritingTaskSetResponseDto): List<String> {
        val errors = mutableListOf<String>()
        if (dto.tasks.size != 2) errors += "Writing set needs 2 tasks, got ${dto.tasks.size}."
        val practical = dto.tasks.count { it.type == "PRACTICAL_TEXT" }
        val essay = dto.tasks.count { it.type == "OPINION_ESSAY" }
        if (practical != 1) errors += "Writing set needs exactly one PRACTICAL_TEXT task."
        if (essay != 1) errors += "Writing set needs exactly one OPINION_ESSAY task."
        dto.tasks.forEach { t ->
            if (t.promptZh.isBlank()) errors += "Writing task promptZh is blank."
            if (t.promptJa.isBlank()) errors += "Writing task promptJa is blank."
            if (t.requirements.size < 2) errors += "Writing task needs at least 2 requirements."
            if (t.type == "PRACTICAL_TEXT" && t.minChars < MIN_PRACTICAL_CHARS) {
                errors += "Practical text minChars must be >= $MIN_PRACTICAL_CHARS."
            }
            if (t.type == "OPINION_ESSAY" && t.minChars < MIN_ESSAY_CHARS) {
                errors += "Opinion essay minChars must be >= $MIN_ESSAY_CHARS."
            }
        }
        return errors
    }

    /** Validates the HSK 2.0 病句 batch (4 sentences, exactly one erroneous). */
    fun validateReadingErrorBatch(dto: ReadingErrorBatchResponseDto, expectedCount: Int): List<String> {
        val errors = mutableListOf<String>()
        if (dto.questions.size != expectedCount) {
            errors += "Reading error batch: expected $expectedCount items, got ${dto.questions.size}."
        }
        dto.questions.forEachIndexed { idx, q ->
            if (q.options.size != STANDARD_CHOICES) {
                errors += "Reading error[$idx] needs $STANDARD_CHOICES sentences."
            }
            if (q.correctIndex !in 0 until STANDARD_CHOICES) {
                errors += "Reading error[$idx] correctIndex out of range."
            }
            if (q.options.any { it.text.isBlank() }) errors += "Reading error[$idx] has a blank sentence."
            if (q.correctedSentence.isBlank()) errors += "Reading error[$idx] correctedSentence is blank."
            if (q.explanationJa.isBlank()) errors += "Reading error[$idx] explanation is blank."
        }
        return errors
    }

    /** Validates a writing summary task. */
    fun validateWritingSummaryTask(dto: WritingSummaryTaskDto): List<String> {
        val errors = mutableListOf<String>()
        if (dto.sourceText.length < MIN_SUMMARY_SOURCE_CHARS) {
            errors += "Summary source text must be at least $MIN_SUMMARY_SOURCE_CHARS characters."
        }
        if (dto.sourceTranslationJa.isBlank()) errors += "Summary source translation is blank."
        if (dto.keyPoints.size < MIN_SUMMARY_KEY_POINTS) {
            errors += "Summary needs at least $MIN_SUMMARY_KEY_POINTS key points."
        }
        if (dto.referenceAnswer.isBlank()) errors += "Summary reference answer is blank."
        return errors
    }

    /** Validates a writing grade response. */
    fun validateWritingGrade(dto: WritingGradeResponseDto): List<String> {
        val errors = mutableListOf<String>()
        if (dto.score !in 0..MAX_WRITING_SCORE) {
            errors += "Writing grade score must be 0..$MAX_WRITING_SCORE."
        }
        if (dto.feedbackJa.isBlank()) errors += "Writing grade feedback is blank."
        if (dto.modelAnswer.isBlank()) errors += "Writing grade model answer is blank."
        return errors
    }
}
