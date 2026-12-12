package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.data.remote.gemini.GeminiPartQuestionGenerator
import com.hanyumock.hsk.data.remote.gemini.GeminiPromptFactory
import com.hanyumock.hsk.data.remote.gemini.GeminiQuestionMapper
import com.hanyumock.hsk.data.remote.gemini.GeminiRestClient
import com.hanyumock.hsk.data.remote.gemini.GeminiStructuredRunner
import com.hanyumock.hsk.domain.gateway.AiModelConfig
import com.hanyumock.hsk.domain.gateway.StructuredLlmClient
import com.hanyumock.hsk.domain.model.AudioSetOptionDto
import com.hanyumock.hsk.domain.model.AudioSetQuestionDto
import com.hanyumock.hsk.domain.model.ClozeOptionDto
import com.hanyumock.hsk.domain.model.ConversationSetResponseDto
import com.hanyumock.hsk.domain.model.ConversationSpeakerDto
import com.hanyumock.hsk.domain.model.ConversationTurnDto
import com.hanyumock.hsk.domain.model.DialogueBatchResponseDto
import com.hanyumock.hsk.domain.model.DialogueOptionDto
import com.hanyumock.hsk.domain.model.DialogueQuestionDto
import com.hanyumock.hsk.domain.model.ExamMode
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.ExamSessionState
import com.hanyumock.hsk.domain.model.ExamStage
import com.hanyumock.hsk.domain.model.ExamUnit
import com.hanyumock.hsk.domain.model.GraphicDto
import com.hanyumock.hsk.domain.model.HskLevel
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.MandarinVoice
import com.hanyumock.hsk.domain.model.QuestionOption
import com.hanyumock.hsk.domain.model.ReadingFillBatchResponseDto
import com.hanyumock.hsk.domain.model.ReadingFillOptionDto
import com.hanyumock.hsk.domain.model.ReadingFillQuestionDto
import com.hanyumock.hsk.domain.model.SentenceFillAnswerDto
import com.hanyumock.hsk.domain.model.SentenceFillSetResponseDto
import com.hanyumock.hsk.domain.model.UserAnswerRecord
import com.hanyumock.hsk.domain.model.VocabularyEntry
import com.hanyumock.hsk.domain.model.WritingGrade
import com.hanyumock.hsk.domain.model.WritingTask
import com.hanyumock.hsk.domain.model.WritingTaskDto
import com.hanyumock.hsk.domain.model.WritingTaskSetResponseDto
import com.hanyumock.hsk.domain.model.WritingTaskType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HskExamAndCatTest {
    @Test
    fun blueprint_matchesHsk3Level6OfficialItemCounts() {
        assertEquals(16, HskBlueprint.listeningUnit1.totalQuestions)
        assertEquals(24, HskBlueprint.listeningUnit2.totalQuestions)
        assertEquals(40, HskBlueprint.listeningUnit1.totalQuestions + HskBlueprint.listeningUnit2.totalQuestions)
        assertEquals(20, HskBlueprint.readingUnit1.totalQuestions)
        assertEquals(20, HskBlueprint.readingUnit2.totalQuestions)
        assertEquals(40, HskBlueprint.readingUnit1.totalQuestions + HskBlueprint.readingUnit2.totalQuestions)
        assertEquals(2, HskBlueprint.hsk30.writingTaskCount)
        assertEquals(1, HskBlueprint.hsk20.writingTaskCount)
        assertEquals(40, HskBlueprint.hsk30.listeningQuestions)
        assertEquals(40, HskBlueprint.hsk30.readingQuestions)
        assertEquals(50, HskBlueprint.hsk20.listeningQuestions)
        assertEquals(50, HskBlueprint.hsk20.readingQuestions)
        assertEquals(4, HskPart.LISTENING_1.optionCount)
        assertEquals(6, HskPart.READING_2.optionCount)
        assertEquals(0, HskPart.WRITING_1.optionCount)
    }

    @Test
    fun scoreEngine_computesThreeHundredPointScoreWithWriting() {
        val l1 = List(16) { idx -> sampleQuestion("l1_$idx", HskPart.LISTENING_1, 0) }
        val l2 = List(24) { idx -> sampleQuestion("l2_$idx", HskPart.LISTENING_3, 0) }
        val r1 = List(20) { idx -> sampleQuestion("r1_$idx", HskPart.READING_1, 1) }
        val r2 = List(20) { idx -> sampleQuestion("r2_$idx", HskPart.READING_3, 1) }
        val answers = buildMap {
            l1.forEach { put(it.questionId, UserAnswerRecord(selectedIndex = 0)) }
            l2.forEach { put(it.questionId, UserAnswerRecord(selectedIndex = 0)) }
            r1.forEach { put(it.questionId, UserAnswerRecord(selectedIndex = 1)) }
            r2.forEach { put(it.questionId, UserAnswerRecord(selectedIndex = 1)) }
        }
        val tasks = listOf(
            WritingTask("w1", 81, WritingTaskType.PRACTICAL_TEXT, HskPart.WRITING_1, "通知", "通知", minChars = 150),
            WritingTask("w2", 82, WritingTaskType.OPINION_ESSAY, HskPart.WRITING_2, "作文", "作文", minChars = 300)
        )
        val grades = mapOf(
            "w1" to WritingGrade("w1", 80, "よく書けています"),
            "w2" to WritingGrade("w2", 90, "構成が明確です")
        )
        val session = ExamSessionState(
            sessionId = "s1",
            title = "HSK 6",
            mode = ExamMode.MOCK_EXAM,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
            stage = ExamStage.COMPLETED,
            listeningUnit1 = l1,
            listeningUnit2 = l2,
            readingUnit1 = r1,
            readingUnit2 = r2,
            writingTasks = tasks,
            answers = answers,
            writingGrades = grades
        )
        val summary = HskScoreEngine.computeSummary(session)
        assertEquals(80, summary.totalCorrect)
        assertEquals(80, summary.totalQuestions)
        assertEquals(100, summary.listeningScore)
        assertEquals(100, summary.readingScore)
        assertEquals(85, summary.writingScore)
        assertEquals(285, summary.totalScore)
        assertTrue(summary.passed)
        assertEquals(180, summary.passLine)
    }

    @Test
    fun validator_enforcesDialogueOptionsReadingFillAndWritingTasks() {
        val badDialogue = DialogueBatchResponseDto(
            questions = listOf(
                DialogueQuestionDto(
                    scenario = "科技",
                    prompt = "这段短文介绍了一种新的环保材料。",
                    promptJa = "この文章は新しい環境配慮型素材を紹介している。",
                    options = listOf(
                        DialogueOptionDto("A", "选项A", "", "A"),
                        DialogueOptionDto("B", "选项B", "", "B")
                    ),
                    correctIndex = 0,
                    explanationJa = "解説"
                )
            )
        )
        assertTrue(
            QuestionValidator.validateDialogueBatch(badDialogue, expectedCount = 1, optionCount = 4).isNotEmpty()
        )

        val badFill = ReadingFillBatchResponseDto(
            questions = listOf(
                ReadingFillQuestionDto(
                    grammarCategory = "COLLOCATION",
                    sentenceWithBlank = "缺少下划线。",
                    translationJa = "和訳",
                    options = listOf(
                        ReadingFillOptionDto("A", "维持", "", "動詞"),
                        ReadingFillOptionDto("B", "保持", "", "動詞"),
                        ReadingFillOptionDto("C", "坚持", "", "動詞"),
                        ReadingFillOptionDto("D", "支持", "", "動詞")
                    ),
                    correctIndex = 1,
                    explanationJa = "解説",
                    distractorNotesJa = "誤答"
                )
            )
        )
        assertTrue(QuestionValidator.validateReadingFillBatch(badFill, expectedCount = 1).isNotEmpty())

        val validTasks = WritingTaskSetResponseDto(
            tasks = listOf(
                WritingTaskDto("PRACTICAL_TEXT", "通知", "通知を作成", listOf("条件1", "条件2"), 150, listOf("p1"), "范文1"),
                WritingTaskDto("OPINION_ESSAY", "议论文", "意見文を作成", listOf("条件1", "条件2"), 300, listOf("p2"), "范文2")
            )
        )
        assertTrue(QuestionValidator.validateWritingTaskSet(validTasks).isEmpty())
        assertTrue(
            QuestionValidator.validateWritingTaskSet(
                validTasks.copy(tasks = listOf(validTasks.tasks.first()))
            ).isNotEmpty()
        )
    }

    @Test
    fun validator_checksSixOptionSentenceFillAndConversationGraphicColumns() {
        val validSentenceFill = SentenceFillSetResponseDto(
            topic = "阅读习惯",
            passageWithMarkers = "段落[1]段落[2]段落[3]段落[4]段落[5]。",
            translationJa = "和訳",
            options = (0..5).map { idx -> ClozeOptionDto(('A' + idx).toString(), "候选句$idx") },
            answers = (1..5).map { marker ->
                SentenceFillAnswerDto(
                    markerNumber = marker,
                    correctOptionIndex = marker - 1,
                    explanationJa = "解説$marker"
                )
            },
            vocabulary = listOf(VocabularyEntry("沉淀", "chéndiàn", "蓄積する"))
        )
        assertTrue(QuestionValidator.validateSentenceFillSet(validSentenceFill).isEmpty())
        assertTrue(
            QuestionValidator.validateSentenceFillSet(
                validSentenceFill.copy(options = validSentenceFill.options.take(5))
            ).isNotEmpty()
        )

        val badGraphic = ConversationSetResponseDto(
            topic = "会议室",
            speakers = listOf(
                ConversationSpeakerDto("SPEAKER_A", "主持人", "MALE", "M1"),
                ConversationSpeakerDto("SPEAKER_B", "嘉宾", "FEMALE", "F1")
            ),
            turns = listOf(
                ConversationTurnDto("SPEAKER_A", "你好。", "", "neutral", "こんにちは。"),
                ConversationTurnDto("SPEAKER_B", "你好。", "", "neutral", "こんにちは。")
            ),
            hasGraphic = true,
            graphic = GraphicDto(
                graphicType = "TABLE",
                title = "会议室",
                subtitle = "一层",
                headers = listOf("房间", "人数"),
                rows = listOf(listOf("A", "10", "多余列")),
                footnote = ""
            ),
            questions = (1..4).map { q -> audioSetQuestion("问题$q") },
            vocabulary = listOf(VocabularyEntry("会议", "huìyì", "会議"))
        )
        assertTrue(QuestionValidator.validateConversationSet(badGraphic, expectGraphic = true).isNotEmpty())
    }

    @Test
    fun mapper_mapsSentenceFillSharedSixOptionsAndListening3Interview() {
        val sentenceDto = SentenceFillSetResponseDto(
            topic = "城市规划",
            passageWithMarkers = "[1][2][3][4][5]",
            translationJa = "和訳",
            options = (0..5).map { idx -> ClozeOptionDto(('A' + idx).toString(), "句子$idx") },
            answers = (1..5).map { marker ->
                SentenceFillAnswerDto(markerNumber = marker, correctOptionIndex = marker, explanationJa = "解説$marker")
            }
        )
        val mappedR2 = GeminiQuestionMapper.mapSentenceFillSet(
            dto = sentenceDto,
            unit = ExamUnit.UNIT_1,
            startIndex = 10,
            startGlobal = 51,
            level = HskLevel.LEVEL_6,
            domain = "城市",
            random = kotlin.random.Random(12)
        )
        assertEquals(5, mappedR2.size)
        assertTrue(mappedR2.all { it.options.size == 6 && it.part == HskPart.READING_2 })
        // Every blank in the set shares the exact same shuffled A-F option bank.
        assertEquals(1, mappedR2.map { q -> q.options.map { it.text } }.distinct().size)
        mappedR2.forEachIndexed { idx, q ->
            assertEquals("句子${idx + 1}", q.options[q.correctIndex].text)
        }

        val interviewDto = ConversationSetResponseDto(
            topic = "人工智能",
            speakers = listOf(
                ConversationSpeakerDto("SPEAKER_A", "主持人", "FEMALE", "F2"),
                ConversationSpeakerDto("SPEAKER_B", "教授", "MALE", "M1")
            ),
            turns = (1..8).map { idx ->
                ConversationTurnDto(
                    speakerId = if (idx % 2 == 0) "SPEAKER_B" else "SPEAKER_A",
                    text = "第${idx}句。",
                    ttsStyleHint = "natural",
                    translationJa = "第${idx}文。"
                )
            },
            hasGraphic = false,
            questions = (1..4).map { q -> audioSetQuestion("问题$q") },
            vocabulary = listOf(VocabularyEntry("前沿", "qiányán", "最前線"))
        )
        val mappedL3 = GeminiQuestionMapper.mapConversationSet(interviewDto, ExamUnit.UNIT_2, 0, 29, HskLevel.LEVEL_6)
        assertEquals(4, mappedL3.size)
        assertTrue(mappedL3.all { it.part == HskPart.LISTENING_3 })
        assertTrue(mappedL3.all { it.audioSpec?.voicesLabel == "F2 / M1" })
    }

    @Test
    fun generator_generatesListeningOneBatchThroughFakeLlmWithThinkingOff() = runTest {
        val capturedThinkingLevels = mutableListOf<String>()
        val fakeLlm = object : StructuredLlmClient {
            override suspend fun generateJson(
                modelId: String,
                systemInstruction: String,
                userPrompt: String,
                responseJsonSchema: String,
                thinkingLevel: String
            ): String {
                capturedThinkingLevels += thinkingLevel
                return """
                    {
                      "questions": [
                        {
                          "scenario": "环境保护",
                          "prompt": "近年来，越来越多的城市开始推广可降解材料，以减少塑料垃圾对海洋生态的影响。",
                          "promptPinyin": "jìnniánlái...",
                          "promptJa": "近年、海洋への影響を減らすため生分解性素材を広める都市が増えている。",
                          "options": [
                            {"label":"A","text":"不少城市正推广可降解材料。","pinyin":"bùshǎo...","translationJa":"多くの都市が生分解性素材を普及させている。","distractorTrapType":""},
                            {"label":"B","text":"海洋塑料垃圾已经完全消失。","pinyin":"hǎiyáng...","translationJa":"海洋プラスチックごみは完全に消滅した。","distractorTrapType":"EXAGGERATION"},
                            {"label":"C","text":"可降解材料比塑料成本更低。","pinyin":"kě jiàngjiě...","translationJa":"生分解性素材はプラスチックより安価だ。","distractorTrapType":"UNMENTIONED"},
                            {"label":"D","text":"人们不再使用任何包装袋。","pinyin":"rénmen...","translationJa":"人々は包装袋を一切使わなくなった。","distractorTrapType":"DISTORTION"}
                          ],
                          "correctIndex": 0,
                          "explanationJa": "短文の主旨と一致するのは可降解材料の普及。"
                        }
                      ]
                    }
                """.trimIndent()
            }
        }
        val generator = GeminiPartQuestionGenerator(
            GeminiStructuredRunner(fakeLlm, GeminiRestClient.defaultJson)
        )
        val questions = generator.generateListening1Batch(
            unit = ExamUnit.UNIT_1,
            count = 1,
            startIndex = 0,
            startGlobal = 1,
            level = HskLevel.LEVEL_6,
            avoidTopics = emptyList(),
            config = AiModelConfig()
        )
        assertEquals(listOf(StructuredLlmClient.THINKING_OFF), capturedThinkingLevels)
        assertEquals(1, questions.size)
        assertEquals(HskPart.LISTENING_1, questions.first().part)
        assertEquals(4, questions.first().options.size)
        assertEquals(1, questions.first().listeningTurns.size)
    }

    @Test
    fun topicDiversityEngine_filtersAvoidedTopicsAndBuildsPrompts() {
        val sample = TopicDiversityEngine.pickDomains(count = 1, avoidTopics = emptyList()).first()
        val avoided = listOf(sample)
        val picked = TopicDiversityEngine.pickDomains(count = 5, avoidTopics = avoided)
        assertEquals(5, picked.size)
        assertTrue(picked.none { it == sample })

        val prompt = GeminiPromptFactory.writingTaskSetPrompt(avoidTopics = avoided)
        assertTrue(prompt.contains("150"))
        assertTrue(prompt.contains("300"))
        assertEquals(MandarinVoice.entries.toSet(), TopicDiversityEngine.balancedVoices(4).toSet())
    }

    private fun audioSetQuestion(prompt: String): AudioSetQuestionDto = AudioSetQuestionDto(
        questionCategory = "DETAIL",
        question = prompt,
        questionJa = "質問",
        options = listOf("A", "B", "C", "D").map { lbl -> AudioSetOptionDto(lbl, "选项$lbl", "", "訳$lbl") },
        correctIndex = 0,
        evidenceQuote = "第1句。",
        explanationJa = "解説"
    )

    private fun sampleQuestion(id: String, part: HskPart, correctIndex: Int): ExamQuestion = ExamQuestion(
        questionId = id,
        setGroupId = "g_$id",
        section = part.section,
        unit = ExamUnit.UNIT_1,
        part = part,
        indexInUnit = 0,
        globalNumber = 1,
        hskLevel = HskLevel.LEVEL_6,
        topic = "社会",
        prompt = "示例题目？",
        options = listOf("A", "B", "C", "D").map { QuestionOption(it, "选项$it") },
        correctIndex = correctIndex,
        explanationJa = "解説"
    )
}
