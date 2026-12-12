package com.hanyumock.hsk.data.remote.gemini

import com.hanyumock.hsk.data.local.AudioCacheManager
import com.hanyumock.hsk.data.remote.QuestionAudioSynthesizer
import com.hanyumock.hsk.domain.engine.SpeechScriptCleaner
import com.hanyumock.hsk.domain.gateway.AiModelConfig
import com.hanyumock.hsk.domain.gateway.ListeningTtsClient
import com.hanyumock.hsk.domain.model.ExamQuestion
import com.hanyumock.hsk.domain.model.HskPart
import com.hanyumock.hsk.domain.model.MandarinVoice
import com.hanyumock.hsk.domain.model.QuestionAudioSpec

/** Synthesizes and caches WAV clips per HSK Listening part using [ListeningTtsClient]. */
class PartAudioSynthesizer(private val ttsClient: ListeningTtsClient, private val cacheManager: AudioCacheManager) :
    QuestionAudioSynthesizer {
    override suspend fun synthesizeForQuestion(
        sessionId: String,
        question: ExamQuestion,
        config: AiModelConfig
    ): ExamQuestion {
        val spec = question.audioSpec
        return if (spec == null || !spec.mainAudioPath.isNullOrBlank()) {
            question
        } else {
            when (question.part) {
                HskPart.LISTENING_1 -> synthesizeStatementAudio(sessionId, question, spec, config)
                HskPart.LISTENING_2 -> synthesizeMonologueAudio(sessionId, question, spec, config)
                HskPart.LISTENING_3 -> synthesizeConversationAudio(sessionId, question, spec, config)
                else -> question
            }
        }
    }

    private suspend fun synthesizeStatementAudio(
        sessionId: String,
        question: ExamQuestion,
        spec: QuestionAudioSpec,
        config: AiModelConfig
    ): ExamQuestion {
        val promptVoice = question.listeningTurns.getOrNull(0)?.voice ?: MandarinVoice.FEMALE_WARM
        val mainPath = cacheManager.findExistingFile(sessionId, "${spec.audioGroupId}_q.wav") ?: run {
            val wav = ttsClient.synthesizeSingleSpeakerWav(
                modelId = config.ttsSingleModel,
                text = SpeechScriptCleaner.clean(question.prompt),
                voice = promptVoice,
                styleHint = "natural standard Mandarin test narrator",
                voiceName = VOICE_FEMALE
            )
            cacheManager.saveAudioWav(sessionId, "${spec.audioGroupId}_q.wav", wav)
        }
        return question.copy(audioSpec = spec.copy(mainAudioPath = mainPath))
    }

    private suspend fun synthesizeConversationAudio(
        sessionId: String,
        question: ExamQuestion,
        spec: QuestionAudioSpec,
        config: AiModelConfig
    ): ExamQuestion {
        val mainFileName = "${spec.audioGroupId}_conv.wav"
        val mainPath = cacheManager.findExistingFile(sessionId, mainFileName) ?: run {
            val convWav = ttsClient.synthesizeConversationWav(
                modelId = config.ttsConversationModel,
                turns = question.listeningTurns.map { it.copy(text = SpeechScriptCleaner.clean(it.text)) },
                speakerVoices = mapOf(
                    "SPEAKER_A" to VOICE_FEMALE,
                    "SPEAKER_B" to VOICE_MALE
                )
            )
            cacheManager.saveAudioWav(sessionId, mainFileName, convWav)
        }
        val questionPath = synthesizeQuestionPrompt(sessionId, question, spec, config)
        return question.copy(audioSpec = spec.copy(mainAudioPath = mainPath, questionPromptAudioPath = questionPath))
    }

    private suspend fun synthesizeMonologueAudio(
        sessionId: String,
        question: ExamQuestion,
        spec: QuestionAudioSpec,
        config: AiModelConfig
    ): ExamQuestion {
        val mainFileName = "${spec.audioGroupId}_talk.wav"
        val mainPath = cacheManager.findExistingFile(sessionId, mainFileName) ?: run {
            val voice = question.listeningTurns.firstOrNull()?.voice ?: MandarinVoice.MALE_CALM
            val fullScript = SpeechScriptCleaner.clean(
                question.listeningTurns.joinToString("，") { it.text }
            )
            val talkWav = ttsClient.synthesizeSingleSpeakerWav(
                modelId = config.ttsConversationModel,
                text = fullScript,
                voice = voice,
                styleHint = question.listeningTurns.firstOrNull()?.ttsStyleHint
                    ?: "clear standard Mandarin announcement",
                voiceName = VOICE_MALE
            )
            cacheManager.saveAudioWav(sessionId, mainFileName, talkWav)
        }
        val questionPath = synthesizeQuestionPrompt(sessionId, question, spec, config)
        return question.copy(audioSpec = spec.copy(mainAudioPath = mainPath, questionPromptAudioPath = questionPath))
    }

    private suspend fun synthesizeQuestionPrompt(
        sessionId: String,
        question: ExamQuestion,
        spec: QuestionAudioSpec,
        config: AiModelConfig
    ): String {
        val fileName = "${spec.audioGroupId}_q_${question.indexInUnit}.wav"
        return cacheManager.findExistingFile(sessionId, fileName) ?: run {
            val wav = ttsClient.synthesizeSingleSpeakerWav(
                modelId = config.ttsSingleModel,
                text = SpeechScriptCleaner.clean(question.prompt),
                voice = MandarinVoice.FEMALE_CLEAR,
                styleHint = "clear standard Mandarin question narrator",
                voiceName = VOICE_FEMALE
            )
            cacheManager.saveAudioWav(sessionId, fileName, wav)
        }
    }

    private companion object {
        const val VOICE_FEMALE = "Kore"
        const val VOICE_MALE = "Puck"
    }
}
