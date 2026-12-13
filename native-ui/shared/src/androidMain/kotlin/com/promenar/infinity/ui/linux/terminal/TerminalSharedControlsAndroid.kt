package com.promenar.infinity.ui.linux.terminal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.promenar.infinity.ui.linux.output.AnsiPalette
import com.promenar.infinity.ui.linux.output.AnsiParser
import com.promenar.infinity.ui.linux.output.OutputDocument
import com.promenar.infinity.ui.linux.output.OutputLineColors
import com.promenar.infinity.ui.linux.output.outputLine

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
    val palette = if (dark) AnsiPalette.Dark else AnsiPalette.Light
    val colors = OutputLineColors(
        foreground = foreground,
        stderr = stderr,
        separator = separator,
        match = match,
        onMatch = onMatch,
        currentMatch = currentMatch,
        onCurrentMatch = onCurrentMatch,
    )
    val document = OutputDocument.of(AnsiParser.parse(text))
    return if (document.text.isEmpty()) null
    else outputLine(document, 0 until document.text.length, emptyList(), null, palette, colors)
}
