package com.hanyumock.hsk.domain.engine

import com.hanyumock.hsk.domain.model.ConversationSetResponseDto
import com.hanyumock.hsk.domain.model.ConversationSpeakerDto
import com.hanyumock.hsk.domain.model.ConversationTurnDto
import com.hanyumock.hsk.domain.model.DialogueBatchResponseDto
import com.hanyumock.hsk.domain.model.DialogueOptionDto
import com.hanyumock.hsk.domain.model.DialogueQuestionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechScriptCleanerTest {
    @Test
    fun clean_removesChineseSpeakerLabels() {
        val script = "男：会议马上要开始了。\n女：好的，我马上去会议室。"

        val cleaned = SpeechScriptCleaner.clean(script)

        assertEquals("会议马上要开始了。\n好的，我马上去会议室。", cleaned)
        assertFalse(SpeechScriptCleaner.containsSpeakerLabel(cleaned))
    }

    @Test
    fun clean_keepsLegitimateColonText() {
        val script = "营业时间：上午九点到下午六点。"

        assertEquals(script, SpeechScriptCleaner.clean(script))
        assertFalse(SpeechScriptCleaner.containsSpeakerLabel(script))
    }

    @Test
    fun validator_rejectsSpeakerLabelsInListeningPrompt() {
        val dto = DialogueBatchResponseDto(
            questions = listOf(
                DialogueQuestionDto(
                    scenario = "会议",
                    prompt = "男：会议马上要开始了。女：知道了。",
                    promptJa = "会議がまもなく始まります。",
                    options = listOf("A", "B", "C", "D").map {
                        DialogueOptionDto(label = it, text = "选项 $it", translationJa = "選択肢 $it")
                    },
                    correctIndex = 0,
                    explanationJa = "解説"
                )
            )
        )

        val errors = QuestionValidator.validateDialogueBatch(dto, expectedCount = 1, optionCount = 4)

        assertTrue(errors.any { it.contains("speaker label") })
    }

    @Test
    fun validator_rejectsSpeakerLabelsInConversationTurns() {
        val dto = ConversationSetResponseDto(
            topic = "采访",
            speakers = listOf(
                ConversationSpeakerDto("SPEAKER_A", "主持人", "female", "F1"),
                ConversationSpeakerDto("SPEAKER_B", "嘉宾", "male", "M1")
            ),
            turns = listOf(
                ConversationTurnDto("SPEAKER_A", "主持人：欢迎来到节目。", "", "neutral", "ようこそ。"),
                ConversationTurnDto("SPEAKER_B", "嘉宾：谢谢邀请。", "", "neutral", "ありがとうございます。")
            ),
            hasGraphic = false,
            graphic = null,
            questions = emptyList(),
            vocabulary = emptyList()
        )

        val errors = QuestionValidator.validateConversationSet(dto, expectGraphic = false, questionCount = 0)

        assertTrue(errors.any { it.contains("speaker label") })
    }
}
