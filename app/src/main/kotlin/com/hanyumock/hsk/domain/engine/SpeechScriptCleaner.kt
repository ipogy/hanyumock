package com.hanyumock.hsk.domain.engine

/**
 * TTS に渡す直前に、行頭の話者ラベルだけを取り除く。
 *
 * 生成モデルが「男：…」「女：…」のような朗読用でないラベルを混ぜた場合でも、
 * 音声として読み上げられないようにするための最後の防波堤。
 * 画面表示用のテキストは変更しない。
 */
object SpeechScriptCleaner {
    private val SPEAKER_LABEL = Regex(
        """^\s*(?:男士|女士|男|女|先生|主持人|嘉宾|说话人\s*\d*|SPEAKER_[A-Za-z0-9]+)\s*[:：]\s*"""
    )

    fun clean(text: String): String = text
        .lines()
        .map { SPEAKER_LABEL.replace(it, "") }
        .filter { it.isNotBlank() }
        .joinToString("\n")
        .trim()

    fun containsSpeakerLabel(text: String): Boolean = text.lines().any { SPEAKER_LABEL.containsMatchIn(it) }
}
