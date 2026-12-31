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
    var pixels = IntArray(width * height)
        private set
    private val brushes = LinkedHashMap<Int, Brush>()
    internal val cachedBrushCount get() = brushes.size

    /** 切换写入目标到调用方管理的双缓冲像素数组，共享同一份 64-bin 亚像素笔刷查找表。 */
    fun bindPixels(target: IntArray) {
        require(target.size == width * height) { "像素缓冲尺寸与光栅画布不一致" }
        pixels = target
    }

    fun clear(background: Int) = pixels.fill(background)

    private class Brush(diameter: Float, width: Int) {
        private val radius = diameter / 2
        val pad = ceil(radius + 1f).toInt()
        val stride = pad * 2 + 1
        private val maximum = stride * stride
        val ends = IntArray(64)
        val offsets: IntArray
        val weights: ByteArray
        val xs: ByteArray
        val ys: ByteArray
        val lights: IntArray
        private var color = -1
        private var intensity = -1f
        private val palette = IntArray(256)

        // 每种覆盖率只调色一次。投影位置变化时仍复用同一组亚像素笔刷。
        fun tint(rgb: Int, strength: Float) {
            if (rgb == color && strength == intensity) return
            color = rgb
            intensity = strength
            val scale = strength.coerceAtMost(1f) / 255
            val r = ((rgb ushr 16) and 255) * scale
            val g = ((rgb ushr 8) and 255) * scale
            val b = (rgb and 255) * scale
            for (i in palette.indices) {
                palette[i] = ((r * i + .5f).toInt() shl 16) or ((g * i + .5f).toInt() shl 8) or (b * i + .5f).toInt()
            }
            for (i in lights.indices) lights[i] = palette[weights[i].toInt() and 255]
        }

        init {
            val offset = IntArray(maximum * 64)
            val samples = ByteArray(offset.size)
            val x = ByteArray(offset.size)
            val y = ByteArray(offset.size)
            var index = 0
            for (bin in 0 until 64) {
                val u = ((bin and 7) + .5f) / 8 - .5f
                val v = ((bin shr 3) + .5f) / 8 - .5f
                for (dy in -pad..pad) for (dx in -pad..pad) {
                    val distance = sqrt((dx - u) * (dx - u) + (dy - v) * (dy - v))
                    val coverage = ((radius + .5f - distance) * 255).roundToInt().coerceIn(0, 255)
                    if (coverage == 0) continue
                    offset[index] = dy * width + dx
                    x[index] = dx.toByte()
                    y[index] = dy.toByte()
                    samples[index++] = coverage.toByte()
                }
                ends[bin] = index
            }
            offsets = offset.copyOf(index)
            weights = samples.copyOf(index)
            xs = x.copyOf(index)
            ys = y.copyOf(index)
            lights = IntArray(index)
        }
    }

    fun points(xy: FloatArray, rgb: Int, strength: Float, diameter: Float) {
        if (strength <= 0 || xy.isEmpty()) return
        if (maxOf(rgb and 255, (rgb ushr 8) and 255, (rgb ushr 16) and 255) * strength < .49f) return
        val key = (diameter * 32).roundToInt().coerceIn(26, 1024)
        val brush = brushes.getOrPut(key) {
            if (brushes.size >= 64) brushes.remove(brushes.keys.first())
            Brush(key / 32f, width)
        }
        brush.tint(rgb, strength)
        val offsets = brush.offsets
        val lights = brush.lights
        val pad = brush.pad
        val data = pixels
        // 宽光晕的大部分像素可直接累加。任一通道接近饱和时走完整的逐通道加法。
        val faint = diameter >= 5f && strength <= .02f
        var j = 0
        while (j < xy.size) {
            val fx = xy[j++] * 8
            val fy = xy[j++] * 8
            val sx = if (fx >= 0f) fx.toInt() else floor(fx).toInt()
            val sy = if (fy >= 0f) fy.toInt() else floor(fy).toInt()
            val x = sx shr 3
            val y = sy shr 3
            val base = y * width + x
            val bin = (sx and 7) or ((sy and 7) shl 3)
            var i = if (bin == 0) 0 else brush.ends[bin - 1]
            val end = brush.ends[bin]
            if (x >= pad && y >= pad && x < width - pad && y < height - pad) {
                if (faint) {
                    while (i < end) {
                        val p = base + offsets[i]
                        val before = data[p]
                        val color = lights[i++]
                        data[p] = if (before and 0x808080 == 0) before + color else plus(before, color)
                    }
                } else {
                    while (i < end) {
                        val p = base + offsets[i]
                        data[p] = plus(data[p], lights[i++])
                    }
                }
            } else {
                while (i < end) {
                    if (x + brush.xs[i] in 0 until width && y + brush.ys[i] in 0 until height) {
                        val p = base + offsets[i]
                        data[p] = plus(data[p], lights[i])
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
