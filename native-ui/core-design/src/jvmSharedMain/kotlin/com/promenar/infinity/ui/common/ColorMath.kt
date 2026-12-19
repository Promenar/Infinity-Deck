package com.promenar.infinity.ui.common

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

/**
 * 两色在色相环上沿较短弧线的中点，饱和度与明度取平均。
 * 主色与第三色常为互补色相，直接混合 RGB 或感知色彩会落到灰色；沿色相环取中点保持鲜明。
 */
fun hueMidpoint(a: Color, b: Color): Color {
    val (hueA, satA, valA) = a.toHsv()
    val (hueB, satB, valB) = b.toHsv()
    val hue = when {
        satA < 0.01f -> hueB
        satB < 0.01f -> hueA
        else -> {
            var delta = hueB - hueA
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            (hueA + delta / 2f).mod(360f)
        }
    }
    return Color.hsv(hue, (satA + satB) / 2f, (valA + valB) / 2f, (a.alpha + b.alpha) / 2f)
}

private fun Color.toHsv(): Triple<Float, Float, Float> {
    val maxC = max(red, max(green, blue))
    val delta = maxC - min(red, min(green, blue))
    val hue = when {
        delta < 1e-4f -> 0f
        maxC == red -> 60f * ((green - blue) / delta).mod(6f)
        maxC == green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }
    val saturation = if (maxC < 1e-4f) 0f else delta / maxC
    return Triple(hue, saturation, maxC)
}
