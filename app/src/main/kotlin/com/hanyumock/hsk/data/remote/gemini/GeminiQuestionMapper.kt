package com.hanyumock.hsk.data.remote.gemini

import com.hanyumock.hsk.domain.model.ConversationSetResponseDto
import com.hanyumock.hsk.domain.model.DialogueBatchResponseDto
import com.hanyumock.hsk.domain.model.DocumentPassage
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSection
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.GraphicDto
import com.hanyumock.hsk.domain.model.GraphicTableData
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.ListeningTurn
import com.hanyumock.hsk.domain.model.MandarinVoice
import com.hanyumock.hsk.domain.model.MonologueSetResponseDto
import com.hanyumock.hsk.domain.model.QuestionAudioSpec
import com.hanyumock.hsk.domain.model.QuestionOption
import com.hanyumock.hsk.domain.model.ReadingErrorBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingFillBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingPassageSetResponseDto
import com.hanyumock.hsk.domain.model.SentenceFillSetResponseDto
import java.util.UUID
import kotlin.random.Random

/** Maps validated HSK Structured Output DTOs into unified [ExamQuestion] domain objects. */
internal object GeminiQuestionMapper {
    private const val DIALOGUE_ANSWER_PAUSE_SECONDS = 5
    private const val AUDIO_SET_PREREAD_SECONDS = 10
    private const val AUDIO_SET_ANSWER_PAUSE_SECONDS = 8

    fun mapDialogueBatch(
        dto: DialogueBatchResponseDto,
        part: HskPart,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        voices: List<MandarinVoice>,
        random: Random = Random.Default
    ): List<ExamQuestion> = dto.questions.mapIndexed { idx, q ->
        val promptVoice = voices.getOrElse(idx) { MandarinVoice.FEMALE_WARM }
        val rawOptions = q.options.map { opt ->
            QuestionOption(opt.label, opt.text, opt.translationJa, opt.distractorTrapType, opt.pinyin)
        }
        val (shuffledOptions, shuffledCorrectIdx) = randomizeOptionOrder(rawOptions, q.correctIndex, random)
        ExamQuestion(
            questionId = UUID.randomUUID().toString(),
            setGroupId = "${part.name.lowercase()}_${startIndex + idx}",
            section = ExamSection.LISTENING,
            unit = unit,
            part = part,
            indexInUnit = startIndex + idx,
            globalNumber = startGlobal + idx,
            hskLevel = level,
            topic = q.scenario,
            prompt = q.prompt,
            promptPinyin = q.promptPinyin,
            promptJa = q.promptJa,
            options = shuffledOptions,
            correctIndex = shuffledCorrectIdx,
            explanationJa = q.explanationJa,
            listeningTurns = listOf(
                ListeningTurn("NARRATOR", "播音员", promptVoice, q.prompt, q.promptJa)
            ),
            audioSpec = QuestionAudioSpec(
                audioGroupId = "${part.name.lowercase()}_${startIndex + idx}",
                postAnswerPauseSeconds = DIALOGUE_ANSWER_PAUSE_SECONDS,
                voicesLabel = promptVoice.code
            )
        )
    }

    fun mapConversationSet(
        dto: ConversationSetResponseDto,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        random: Random = Random.Default
    ): List<ExamQuestion> {
        val groupId = "l3_${UUID.randomUUID()}"
        val speakerMeta = dto.speakers.associateBy { it.speakerId }
        val turns = dto.turns.map { t ->
            val spk = speakerMeta[t.speakerId]
            ListeningTurn(
                speakerId = t.speakerId,
                roleName = spk?.roleName ?: t.speakerId,
                voice = parseVoice(spk?.voice ?: "F1"),
                text = t.text,
                translationJa = t.translationJa,
                ttsStyleHint = t.ttsStyleHint
            )
        }
        val graphic = dto.graphic?.toGraphicTableData()
        val voiceLabel = dto.speakers.joinToString(" / ") { parseVoice(it.voice).code }
        return dto.questions.mapIndexed { idx, q ->
            val rawOptions = q.options.map { QuestionOption(it.label, it.text, it.translationJa, pinyin = it.pinyin) }
            val (shuffledOptions, shuffledCorrectIdx) = randomizeOptionOrder(rawOptions, q.correctIndex, random)
            ExamQuestion(
                questionId = UUID.randomUUID().toString(),
                setGroupId = groupId,
                section = ExamSection.LISTENING,
                unit = unit,
                part = HskPart.LISTENING_3,
                indexInUnit = startIndex + idx,
                globalNumber = startGlobal + idx,
                hskLevel = level,
                topic = dto.topic,
                prompt = q.question,
                promptPinyin = q.questionPinyin,
                promptJa = q.questionJa,
                options = shuffledOptions,
                correctIndex = shuffledCorrectIdx,
                explanationJa = q.explanationJa,
                evidenceQuote = q.evidenceQuote,
                graphicTable = graphic,
                listeningTurns = turns,
                audioSpec = QuestionAudioSpec(
                    audioGroupId = groupId,
                    preReadSeconds = if (idx == 0) AUDIO_SET_PREREAD_SECONDS else 0,
                    postAnswerPauseSeconds = AUDIO_SET_ANSWER_PAUSE_SECONDS,
                    voicesLabel = voiceLabel
                ),
                vocabulary = dto.vocabulary
            )
        }
    }

    fun mapMonologueSet(
        dto: MonologueSetResponseDto,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        random: Random = Random.Default
    ): List<ExamQuestion> {
        val groupId = "l2_${UUID.randomUUID()}"
        val voice = parseVoice(dto.speaker.voice)
        val turns = dto.segments.map { seg ->
            ListeningTurn("SPEAKER", dto.speaker.roleName, voice, seg.text, seg.translationJa, seg.ttsStyleHint)
        }
        val graphic = dto.graphic?.toGraphicTableData()
        return dto.questions.mapIndexed { idx, q ->
            val rawOptions = q.options.map { QuestionOption(it.label, it.text, it.translationJa, pinyin = it.pinyin) }
            val (shuffledOptions, shuffledCorrectIdx) = randomizeOptionOrder(rawOptions, q.correctIndex, random)
            ExamQuestion(
                questionId = UUID.randomUUID().toString(),
                setGroupId = groupId,
                section = ExamSection.LISTENING,
                unit = unit,
                part = HskPart.LISTENING_2,
                indexInUnit = startIndex + idx,
                globalNumber = startGlobal + idx,
                hskLevel = level,
                topic = dto.topic,
                prompt = q.question,
                promptPinyin = q.questionPinyin,
                promptJa = q.questionJa,
                options = shuffledOptions,
                correctIndex = shuffledCorrectIdx,
                explanationJa = q.explanationJa,
                evidenceQuote = q.evidenceQuote,
                graphicTable = graphic,
                listeningTurns = turns,
                audioSpec = QuestionAudioSpec(
                    audioGroupId = groupId,
                    preReadSeconds = if (idx == 0) AUDIO_SET_PREREAD_SECONDS else 0,
                    postAnswerPauseSeconds = AUDIO_SET_ANSWER_PAUSE_SECONDS,
                    voicesLabel = voice.code
                ),
                vocabulary = dto.vocabulary
            )
        }
    }

    fun mapReadingErrorBatch(
        dto: ReadingErrorBatchResponseDto,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        random: Random = Random.Default
    ): List<ExamQuestion> = dto.questions.mapIndexed { idx, q ->
        val rawOptions = q.options.map { QuestionOption(it.label, it.text) }
        val (shuffledOptions, shuffledCorrectIdx) = randomizeOptionOrder(rawOptions, q.correctIndex, random)
        ExamQuestion(
            questionId = UUID.randomUUID().toString(),
            setGroupId = "rerr_${startIndex + idx}",
            section = ExamSection.READING,
            unit = unit,
            part = HskPart.READING_ERROR,
            indexInUnit = startIndex + idx,
            globalNumber = startGlobal + idx,
            hskLevel = level,
            topic = q.errorType,
            prompt = "请选出有语病的一句。",
            promptJa = "文法・語法の誤りがある文を1つ選びなさい。",
            options = shuffledOptions,
            correctIndex = shuffledCorrectIdx,
            explanationJa = q.explanationJa,
            distractorNotesJa = "订正: ${q.correctedSentence}"
        )
    }

    fun mapReadingFillBatch(
        dto: ReadingFillBatchResponseDto,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        random: Random = Random.Default
    ): List<ExamQuestion> = dto.questions.mapIndexed { idx, q ->
        val rawOptions = q.options.map {
            QuestionOption(it.label, it.text, noteJa = it.partOfSpeech, pinyin = it.pinyin)
        }
        val (shuffledOptions, shuffledCorrectIdx) = randomizeOptionOrder(rawOptions, q.correctIndex, random)
        ExamQuestion(
            questionId = UUID.randomUUID().toString(),
            setGroupId = "r1_${startIndex + idx}",
            section = ExamSection.READING,
            unit = unit,
            part = HskPart.READING_1,
            indexInUnit = startIndex + idx,
            globalNumber = startGlobal + idx,
            hskLevel = level,
            topic = q.grammarCategory,
            prompt = q.sentenceWithBlank,
            promptJa = q.translationJa,
            options = shuffledOptions,
            correctIndex = shuffledCorrectIdx,
            explanationJa = q.explanationJa,
            distractorNotesJa = q.distractorNotesJa
        )
    }

    fun mapSentenceFillSet(
        dto: SentenceFillSetResponseDto,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        domain: String,
        random: Random = Random.Default
    ): List<ExamQuestion> {
        val groupId = "r2_${UUID.randomUUID()}"
        val passage = DocumentPassage(
            docLabel = dto.documentType,
            docType = dto.documentType,
            bodyText = dto.passageWithMarkers,
            translationJa = dto.translationJa
        )
        // Shuffle the shared 6-sentence bank once so every blank shows the same A-F order.
        val order = dto.options.indices.shuffled(random)
        val newIndexOf = IntArray(dto.options.size)
        order.forEachIndexed { newIdx, origIdx -> newIndexOf[origIdx] = newIdx }
        val bank = order.mapIndexed { newIdx, origIdx ->
            val opt = dto.options[origIdx]
            QuestionOption(('A' + newIdx).toString(), opt.text, pinyin = opt.pinyin)
        }
        return dto.answers.sortedBy { it.markerNumber }.mapIndexed { idx, answer ->
            val correctIdx = newIndexOf.getOrElse(answer.correctOptionIndex) { 0 }
            ExamQuestion(
                questionId = UUID.randomUUID().toString(),
                setGroupId = groupId,
                section = ExamSection.READING,
                unit = unit,
                part = HskPart.READING_2,
                indexInUnit = startIndex + idx,
                globalNumber = startGlobal + idx,
                hskLevel = level,
                topic = domain,
                prompt = "选择最合适的句子填入 [${answer.markerNumber}]。",
                promptJa = "空欄 [${answer.markerNumber}] に入る最も適切な文を選びなさい。",
                options = bank,
                correctIndex = correctIdx,
                explanationJa = answer.explanationJa,
                passages = listOf(passage),
                vocabulary = dto.vocabulary,
                blankMarkerNumber = answer.markerNumber
            )
        }
    }

    fun mapReadingPassageSet(
        dto: ReadingPassageSetResponseDto,
        unit: ExamUnit,
        startIndex: Int,
        startGlobal: Int,
        level: HskLevel,
        domain: String,
        random: Random = Random.Default
    ): List<ExamQuestion> {
        val groupId = "r3_${UUID.randomUUID()}"
        val passages = dto.documents.map { doc ->
            DocumentPassage(
                docLabel = doc.docLabel,
                docType = doc.docType,
                titleOrSubject = doc.titleOrSubject,
                metadataLines = doc.metadataPairs.map { "${it.key}: ${it.value}" },
                bodyText = doc.bodyText,
                tableData = doc.tableData?.let { tbl ->
                    GraphicTableData("TABLE", doc.titleOrSubject, headers = tbl.headers, rows = tbl.rows)
                },
                translationJa = doc.translationJa
            )
        }
        return dto.questions.mapIndexed { idx, q ->
            val rawOptions = q.options.map { QuestionOption(it.label, it.text, it.translationJa, pinyin = it.pinyin) }
            val (shuffledOptions, shuffledCorrectIdx) = randomizeOptionOrder(rawOptions, q.correctIndex, random)
            ExamQuestion(
                questionId = UUID.randomUUID().toString(),
                setGroupId = groupId,
                section = ExamSection.READING,
                unit = unit,
                part = HskPart.READING_3,
                indexInUnit = startIndex + idx,
                globalNumber = startGlobal + idx,
                hskLevel = level,
                topic = domain,
                prompt = q.question,
                promptPinyin = q.questionPinyin,
                promptJa = q.questionJa,
                options = shuffledOptions,
                correctIndex = shuffledCorrectIdx,
                explanationJa = q.explanationJa,
                evidenceQuote = q.evidenceQuote,
                evidenceDocIndex = q.evidenceDocIndex,
                passages = passages,
                vocabulary = dto.vocabulary
            )
        }
    }

    internal fun randomizeOptionOrder(
        options: List<QuestionOption>,
        originalCorrectIndex: Int,
        random: Random = Random.Default
    ): Pair<List<QuestionOption>, Int> {
        if (options.isEmpty()) return options to originalCorrectIndex
        val indexed = options.mapIndexed { idx, opt -> idx to opt }.shuffled(random)
        val relabeled = indexed.mapIndexed { newIdx, (_, opt) ->
            opt.copy(label = ('A' + newIdx).toString())
        }
        val newCorrectIdx = indexed.indexOfFirst { it.first == originalCorrectIndex }.coerceAtLeast(0)
        return relabeled to newCorrectIdx
    }

    private fun GraphicDto.toGraphicTableData(): GraphicTableData =
        GraphicTableData(graphicType, title, subtitle, headers, rows, footnote)

    internal fun parseVoice(raw: String): MandarinVoice =
        MandarinVoice.entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) }
            ?: MandarinVoice.FEMALE_WARM
}
