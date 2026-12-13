package com.promenar.infinity.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import com.promenar.infinity.desktop.terminal.TerminalColor

private val cubeLevels = intArrayOf(0, 95, 135, 175, 215, 255)
private val xtermExtended = List(240) { offset ->
    if (offset < 216) {
        Color(cubeLevels[offset / 36], cubeLevels[(offset / 6) % 6], cubeLevels[offset % 6])
    } else {
        val level = 8 + (offset - 216) * 10
        Color(level, level, level)
    }
}

/** 反显由渲染器交换已解析的前景与背景，保留终端默认角色。 */
fun resolveTerminalColor(color: TerminalColor, isDark: Boolean, defaultInk: Color, defaultBg: Color): Color {
    val ansi = if (isDark) InfinityAnsiDark else InfinityAnsiLight
    val fallback = defaultInk.takeOrElse { defaultBg }
    return when (color) {
        TerminalColor.Default -> fallback
        is TerminalColor.Ansi16 -> ansi.getOrElse(color.index) { fallback }
        is TerminalColor.Indexed256 -> if (color.index < 16) {
            ansi.getOrElse(color.index) { fallback }
        } else {
            xtermExtended.getOrElse(color.index - 16) { fallback }
        }
        is TerminalColor.Rgb -> Color(color.r.coerceIn(0, 255), color.g.coerceIn(0, 255), color.b.coerceIn(0, 255))
    }
}
