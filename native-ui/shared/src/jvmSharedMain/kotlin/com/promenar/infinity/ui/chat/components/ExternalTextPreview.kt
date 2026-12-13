package com.promenar.infinity.ui.chat.components

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

internal sealed interface ExternalTextPreview {
    data object Loading : ExternalTextPreview
    data object Failed : ExternalTextPreview
    data object Binary : ExternalTextPreview
    data object TooLarge : ExternalTextPreview
    data class Text(val content: String) : ExternalTextPreview
}

/** 不截断字节流或替换坏字符，避免把损坏内容显示成可信的完整文本。 */
internal fun decodeExternalTextPreview(bytes: ByteArray, maxBytes: Int): ExternalTextPreview {
    if (bytes.size > maxBytes) return ExternalTextPreview.TooLarge
    val text = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: CharacterCodingException) {
        return ExternalTextPreview.Binary
    }
    if (text.any { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' }) {
        return ExternalTextPreview.Binary
    }
    return ExternalTextPreview.Text(text)
}
