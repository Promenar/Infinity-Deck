package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** 跨平台头像字形居中绘制器：Android 沿用真实墨迹外框居中，Desktop 通过 TextMeasurer 居中绘制。 */
internal fun interface AvatarGlyphDrawer {
    fun DrawScope.drawCentered(text: String, color: Color, textSizePx: Float, shadow: Boolean)
}

@Composable
internal expect fun rememberAvatarGlyphDrawer(symbols: Boolean): AvatarGlyphDrawer
