package com.promenar.infinity.ui.sync

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 点阵在帧内按原始物理像素加色，整幅星图只向系统画布提交一张纹理。
 * 每种点径预计算 8×8 亚像素落点覆盖率；光圈、轮廓与屏内微晶共用同一套采样。
 */
internal class StarlaneRaster(val width: Int, val height: Int) {
    val pixels = IntArray(width * height)
    private val palette = IntArray(256)
    private val brushes = mutableMapOf<Int, Brush>()

    fun clear(background: Int) = pixels.fill(background)

    private class Brush(diameter: Float, width: Int) {
        private val radius = diameter / 2
        val pad = ceil(radius + 1f).toInt()
        val stride = pad * 2 + 1
        private val maximum = stride * stride
        val ends = IntArray(64)
        val offsets = IntArray(maximum * 64)
        val weights = IntArray(offsets.size)
        val xs = IntArray(offsets.size)
        val ys = IntArray(offsets.size)

        init {
            var index = 0
            for (bin in 0 until 64) {
                val u = ((bin and 7) + .5f) / 8 - .5f
                val v = ((bin shr 3) + .5f) / 8 - .5f
                for (dy in -pad..pad) for (dx in -pad..pad) {
                    val distance = sqrt((dx - u) * (dx - u) + (dy - v) * (dy - v))
                    val coverage = ((radius + .5f - distance) * 255).roundToInt().coerceIn(0, 255)
                    if (coverage == 0) continue
                    offsets[index] = dy * width + dx
                    xs[index] = dx
                    ys[index] = dy
                    weights[index++] = coverage
                }
                ends[bin] = index
            }
        }
    }

    fun points(xy: FloatArray, rgb: Int, strength: Float, diameter: Float) {
        if (strength <= 0 || xy.isEmpty()) return
        val key = (diameter * 32).roundToInt().coerceIn(26, 1024)
        val brush = brushes.getOrPut(key) { Brush(key / 32f, width) }
        val scale = strength.coerceAtMost(1f) / 255
        val r = ((rgb ushr 16) and 255) * scale
        val g = ((rgb ushr 8) and 255) * scale
        val b = (rgb and 255) * scale
        for (i in palette.indices) {
            palette[i] = ((r * i + .5f).toInt() shl 16) or ((g * i + .5f).toInt() shl 8) or (b * i + .5f).toInt()
        }
        val offsets = brush.offsets
        val weights = brush.weights
        val pad = brush.pad
        val data = pixels
        val colors = palette
        var j = 0
        while (j < xy.size) {
            val sx = floor(xy[j++] * 8).toInt()
            val sy = floor(xy[j++] * 8).toInt()
            val x = sx shr 3
            val y = sy shr 3
            val base = y * width + x
            val bin = (sx and 7) or ((sy and 7) shl 3)
            var i = if (bin == 0) 0 else brush.ends[bin - 1]
            val end = brush.ends[bin]
            if (x >= pad && y >= pad && x < width - pad && y < height - pad) {
                while (i < end) {
                    val p = base + offsets[i]
                    data[p] = plus(data[p], colors[weights[i++]])
                }
            } else {
                while (i < end) {
                    if (x + brush.xs[i] in 0 until width && y + brush.ys[i] in 0 until height) {
                        val p = base + offsets[i]
                        data[p] = plus(data[p], colors[weights[i]])
                    }
                    i++
                }
            }
        }
    }

    // 红蓝共用一次加法；溢出的进位只补满本通道，避免高光串色。
    private fun plus(base: Int, light: Int): Int {
        val rb = (base and 0xff00ff) + (light and 0xff00ff)
        val g = (base and 0x00ff00) + (light and 0x00ff00)
        val carry = (rb and 0x1000100) or (g and 0x10000)
        return (base and -0x1000000) or (rb and 0xff00ff) or (g and 0x00ff00) or (carry - (carry ushr 8))
    }
}
