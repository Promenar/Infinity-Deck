package com.promenar.infinity.ui.common

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.promenar.infinity.core.design.R as DesignR
import com.promenar.infinity.ui.theme.InfinityAvatarInitialShadow

@Composable
internal actual fun rememberAvatarGlyphDrawer(symbols: Boolean): AvatarGlyphDrawer {
    val context = LocalContext.current
    val typeface = remember(context, symbols) {
        if (symbols) {
            runCatching { ResourcesCompat.getFont(context, DesignR.font.infinity_avatar_symbols) }.getOrNull()
        } else {
            Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    return remember(typeface) {
        AvatarGlyphDrawer { text, color, textSizePx, shadow ->
            drawAndroidCenteredText(text, typeface, color, textSizePx, shadow)
        }
    }
}

private fun DrawScope.drawAndroidCenteredText(
    text: String,
    typeface: Typeface?,
    color: Color,
    textSize: Float,
    shadow: Boolean,
) {
    if (textSize <= 0f) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        this.textSize = textSize
    }
    val bounds = Rect()
    paint.getTextBounds(text, 0, text.length, bounds)
    val x = center.x - bounds.exactCenterX()
    val y = center.y - bounds.exactCenterY()
    drawIntoCanvas { canvas ->
        // 投影用同一字形下移一小段先画一遍，再叠正文，让白字在浅色渐变上也有轮廓。
        if (shadow) {
            paint.color = InfinityAvatarInitialShadow.toArgb()
            canvas.nativeCanvas.drawText(text, x, y + textSize * 0.03f, paint)
        }
        paint.color = color.toArgb()
        canvas.nativeCanvas.drawText(text, x, y, paint)
    }
}
