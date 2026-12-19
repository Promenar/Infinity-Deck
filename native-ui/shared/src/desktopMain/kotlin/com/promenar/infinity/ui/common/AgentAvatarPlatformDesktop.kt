package com.promenar.infinity.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.promenar.infinity.design.resources.Res as DesignRes
import com.promenar.infinity.design.resources.infinity_avatar_symbols
import com.promenar.infinity.ui.theme.InfinityAvatarInitialShadow
import org.jetbrains.compose.resources.Font

@Composable
internal actual fun rememberAvatarGlyphDrawer(symbols: Boolean): AvatarGlyphDrawer {
    val symbolFont = if (symbols) Font(DesignRes.font.infinity_avatar_symbols) else null
    val fontFamily = remember(symbols, symbolFont) {
        if (symbolFont != null) FontFamily(symbolFont) else FontFamily.Default
    }
    val fontWeight = if (symbols) FontWeight.Normal else FontWeight.Bold
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = MaterialTheme.typography.titleLarge
    return remember(textMeasurer, baseStyle, fontFamily, fontWeight) {
        AvatarGlyphDrawer { text, color, textSizePx, shadow ->
            drawDesktopCenteredText(
                textMeasurer = textMeasurer,
                text = text,
                baseStyle = baseStyle,
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                color = color,
                textSizePx = textSizePx,
                shadow = shadow,
            )
        }
    }
}

private fun DrawScope.drawDesktopCenteredText(
    textMeasurer: TextMeasurer,
    text: String,
    baseStyle: TextStyle,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    color: Color,
    textSizePx: Float,
    shadow: Boolean,
) {
    if (textSizePx <= 0f) return
    val fontSize = textSizePx.toSp()
    val layout = textMeasurer.measure(
        text = text,
        style = baseStyle.copy(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = fontSize,
            lineHeight = fontSize,
        ),
        maxLines = 1,
        softWrap = false,
    )
    val topLeft = Offset(
        x = (size.width - layout.size.width) / 2f,
        y = (size.height - layout.size.height) / 2f,
    )
    if (shadow) {
        drawText(
            textLayoutResult = layout,
            color = InfinityAvatarInitialShadow,
            topLeft = topLeft + Offset(0f, textSizePx * 0.03f),
        )
    }
    drawText(
        textLayoutResult = layout,
        color = color,
        topLeft = topLeft,
    )
}
