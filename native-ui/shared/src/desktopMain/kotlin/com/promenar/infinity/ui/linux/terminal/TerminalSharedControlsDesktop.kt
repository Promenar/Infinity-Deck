package com.promenar.infinity.ui.linux.terminal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.promenar.infinity.ui.theme.InfinityAnsiDark
import com.promenar.infinity.ui.theme.InfinityAnsiLight

private sealed interface DesktopAnsiColor {
    data class Indexed(val index: Int) : DesktopAnsiColor
    data class Rgb(val r: Int, val g: Int, val b: Int) : DesktopAnsiColor
}

private data class DesktopAnsiStyle(
    val foreground: DesktopAnsiColor? = null,
    val background: DesktopAnsiColor? = null,
    val bold: Boolean = false,
    val dim: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val inverse: Boolean = false,
) {
    val isPlain: Boolean get() = this == PLAIN
    companion object {
        val PLAIN = DesktopAnsiStyle()
    }
}

private data class DesktopAnsiSpan(val start: Int, val end: Int, val style: DesktopAnsiStyle)

internal actual fun formatTerminalAnsiOutput(
    text: String,
    dark: Boolean,
    foreground: Color,
    stderr: Color,
    separator: Color,
    match: Color,
    onMatch: Color,
    currentMatch: Color,
    onCurrentMatch: Color,
): AnnotatedString? {
    if (text.isEmpty()) return null
    val basePalette = if (dark) InfinityAnsiDark else InfinityAnsiLight
    val out = StringBuilder(text.length)
    val spans = ArrayList<DesktopAnsiSpan>()
    var style = DesktopAnsiStyle.PLAIN
    var runStart = 0
    var lineStart = 0

    fun closeRun() {
        if (!style.isPlain && out.length > runStart) spans += DesktopAnsiSpan(runStart, out.length, style)
        runStart = out.length
    }

    fun truncateTo(from: Int) {
        closeRun()
        out.setLength(from)
        while (spans.isNotEmpty() && spans.last().end > from) {
            val last = spans.removeAt(spans.lastIndex)
            if (last.start < from) spans += last.copy(end = from)
        }
        runStart = from
    }

    var index = 0
    while (index < text.length) {
        val ch = text[index]
        when {
            ch == '\u001B' -> {
                val next = text.getOrNull(index + 1)
                when (next) {
                    '[' -> {
                        var cursor = index + 2
                        while (cursor < text.length && text[cursor].code in 0x30..0x3F) cursor++
                        val paramEnd = cursor
                        while (cursor < text.length && text[cursor].code in 0x20..0x2F) cursor++
                        if (cursor >= text.length) {
                            index = text.length
                            continue
                        }
                        if (text[cursor] == 'm' && paramEnd == cursor) {
                            val updated = applyDesktopSgr(style, text.substring(index + 2, paramEnd))
                            if (updated != style) {
                                closeRun()
                                style = updated
                            }
                        }
                        index = cursor + 1
                    }
                    ']' -> {
                        var cursor = index + 2
                        while (cursor < text.length) {
                            if (text[cursor] == '\u0007') { cursor++; break }
                            if (text[cursor] == '\u001B' && text.getOrNull(cursor + 1) == '\\') { cursor += 2; break }
                            cursor++
                        }
                        index = cursor
                    }
                    null -> index++
                    '(', ')', '*', '+' -> index += 3
                    else -> index += 2
                }
            }
            ch == '\r' -> {
                if (text.getOrNull(index + 1) == '\n') index++
                else {
                    truncateTo(lineStart)
                    index++
                }
            }
            ch == '\n' -> {
                out.append('\n')
                lineStart = out.length
                index++
            }
            ch == '\b' -> {
                if (out.length > lineStart) truncateTo(out.length - 1)
                index++
            }
            ch == '\t' -> {
                out.append('\t')
                index++
            }
            ch.code < 0x20 || ch.code == 0x7F -> index++
            else -> {
                out.append(ch)
                index++
            }
        }
    }
    closeRun()
    if (out.isEmpty()) return null
    val plain = out.toString()
    return buildAnnotatedString {
        append(plain)
        spans.forEach { span ->
            if (span.start < span.end) {
                addStyle(span.style.toSpanStyle(basePalette, foreground), span.start, span.end)
            }
        }
    }
}

private fun applyDesktopSgr(current: DesktopAnsiStyle, parameters: String): DesktopAnsiStyle {
    val codes = if (parameters.isEmpty()) listOf(0) else parameters.split(';', ':').map { it.toIntOrNull() ?: 0 }
    var style = current
    var index = 0
    while (index < codes.size) {
        when (val code = codes[index]) {
            0 -> style = DesktopAnsiStyle.PLAIN
            1 -> style = style.copy(bold = true)
            2 -> style = style.copy(dim = true)
            3 -> style = style.copy(italic = true)
            4 -> style = style.copy(underline = true)
            7 -> style = style.copy(inverse = true)
            21, 22 -> style = style.copy(bold = false, dim = false)
            23 -> style = style.copy(italic = false)
            24 -> style = style.copy(underline = false)
            27 -> style = style.copy(inverse = false)
            in 30..37 -> style = style.copy(foreground = DesktopAnsiColor.Indexed(code - 30))
            39 -> style = style.copy(foreground = null)
            in 40..47 -> style = style.copy(background = DesktopAnsiColor.Indexed(code - 40))
            49 -> style = style.copy(background = null)
            in 90..97 -> style = style.copy(foreground = DesktopAnsiColor.Indexed(code - 90 + 8))
            in 100..107 -> style = style.copy(background = DesktopAnsiColor.Indexed(code - 100 + 8))
            38, 48 -> {
                val (color, consumed) = desktopExtendedColor(codes, index + 1)
                if (color != null) {
                    style = if (code == 38) style.copy(foreground = color) else style.copy(background = color)
                }
                index += consumed
            }
            else -> Unit
        }
        index++
    }
    return style
}

private fun desktopExtendedColor(codes: List<Int>, from: Int): Pair<DesktopAnsiColor?, Int> = when (codes.getOrNull(from)) {
    5 -> {
        val value = codes.getOrNull(from + 1)
        (value?.takeIf { it in 0..255 }?.let(DesktopAnsiColor::Indexed)) to 2
    }
    2 -> {
        val r = codes.getOrNull(from + 1)
        val g = codes.getOrNull(from + 2)
        val b = codes.getOrNull(from + 3)
        if (r != null && g != null && b != null) {
            DesktopAnsiColor.Rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255)) to 4
        } else null to (codes.size - from)
    }
    else -> null to 0
}

private fun resolveDesktopAnsiColor(color: DesktopAnsiColor, base: List<Color>): Color = when (color) {
    is DesktopAnsiColor.Rgb -> Color(color.r, color.g, color.b)
    is DesktopAnsiColor.Indexed -> when (color.index) {
        in 0..15 -> base[color.index]
        in 16..231 -> {
            val v = color.index - 16
            fun level(step: Int) = if (step == 0) 0 else 55 + step * 40
            Color(level(v / 36), level(v / 6 % 6), level(v % 6))
        }
        in 232..255 -> {
            val gray = 8 + (color.index - 232) * 10
            Color(gray, gray, gray)
        }
        else -> base[7]
    }
}

private fun DesktopAnsiStyle.toSpanStyle(base: List<Color>, defaultForeground: Color): SpanStyle {
    var fg = foreground?.let { resolveDesktopAnsiColor(it, base) }
    var bg = background?.let { resolveDesktopAnsiColor(it, base) }
    if (inverse) {
        val swapped = fg ?: defaultForeground
        fg = bg ?: base[0]
        bg = swapped
    }
    if (dim) fg = (fg ?: defaultForeground).copy(alpha = 0.6f)
    return SpanStyle(
        color = fg ?: Color.Unspecified,
        background = bg ?: Color.Unspecified,
        fontWeight = if (bold) FontWeight.Bold else null,
        fontStyle = if (italic) FontStyle.Italic else null,
        textDecoration = if (underline) TextDecoration.Underline else null,
    )
}
