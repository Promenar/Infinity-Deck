package com.promenar.infinity.ui

/** 可见图标与点击区域共用同一条边界。按下时保留该帧几何，避免手指没动而选项换位。 */
internal class IslandSlots(span: Float, bonus: Float, mix: FloatArray) {
    private val stops = FloatArray(6)

    init {
        val amount =
            if (mix.sum() <= 0f) 0f
            else bonus.coerceIn(0f, minOf(span * .16f, (span - 240f).coerceAtLeast(0f)))
        val total = mix.sum().coerceAtLeast(.0001f)
        for (i in 0..4) stops[i + 1] = stops[i] + (span - amount) / 5 + mix[i] * amount / total
        stops[5] = span
    }

    fun start(i: Int) = stops[i]

    fun width(i: Int) = stops[i + 1] - stops[i]

    fun center(i: Int) = (stops[i] + stops[i + 1]) * .5f

    fun hit(x: Float) = (0..3).firstOrNull { x < stops[it + 1] } ?: 4

    fun index(x: Float): Float {
        val i = hit(x)
        return (i + (x - center(i)) / width(i).coerceAtLeast(1f)).coerceIn(0f, 4f)
    }

    fun at(index: Float): Float {
        val i = index.toInt().coerceIn(0, 3)
        return center(i) + (center(i + 1) - center(i)) * (index - i).coerceIn(0f, 1f)
    }
}
