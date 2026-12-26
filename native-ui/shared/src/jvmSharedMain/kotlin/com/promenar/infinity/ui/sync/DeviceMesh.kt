package com.promenar.infinity.ui.sync

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** 星渡的设备模型沿用原型的种子、三维采样、镜头和尺寸，两个平台共享同一组点。 */
internal class SyncSeeds {
    private var seed = 58679
    fun next(): Float {
        seed = 1664525 * seed + 1013904223
        return (seed ushr 8) / 16777216f
    }
}

internal class DeviceMesh(val desktop: Boolean) {
    private val random = SyncSeeds()
    private val parts = Array(5) { ArrayList<Float>() }
    val clouds: List<FloatArray>

    init {
        val w = if (desktop) 1.56f else .735f
        val h = if (desktop) 1.01f else 1.51f
        val r = if (desktop) .063f else .118f
        outline(0, w, h, r, 0f)
        outline(1, w, h, r, -.054f)
        outline(1, w - .065f, h - .065f, r * .79f, .002f)
        repeat(6800) {
            val x = (random.next() - .5f) * (w - .068f)
            val y = (random.next() - .5f) * (h - .068f)
            if (hypot(max(0f, abs(x) - w / 2 + r), max(0f, abs(y) - h / 2 + r)) < r - .029f) {
                add(if (random.next() > .986f) 4 else 2, x, y, -.01f)
            }
        }
        repeat(40) { i ->
            val a = i * PI.toFloat() / 20
            add(1, .016f * cos(a), h / 2 - .064f + .016f * sin(a), .003f)
        }
        if (desktop) {
            val base = -h / 2
            outline(0, w + .012f, .99f, .061f, base, true, 0f, .46f)
            outline(1, w + .012f, .99f, .061f, base - .045f, true, 0f, .46f)
            for (j in 0..4) for (i in 0..12) {
                outline(3, .087f, .067f, .011f, base + .004f, true, (i - 6) * .105f, .09f + j * .101f)
            }
            outline(1, .57f, .285f, .025f, base + .002f, true, 0f, .737f)
            repeat(1830) { add(2, (random.next() - .5f) * w, base - .01f, random.next() * .92f) }
        } else {
            line(1, -.064f, .722f, .002f, .064f, .722f, .002f)
            line(0, -.117f, -.681f, .004f, .117f, -.681f, .004f)
            line(0, w / 2 + .008f, .32f, -.03f, w / 2 + .008f, .153f, -.03f)
            line(1, -w / 2 - .008f, .37f, -.03f, -w / 2 - .008f, .19f, -.03f)
            line(1, -w / 2 - .008f, .13f, -.03f, -w / 2 - .008f, -.05f, -.03f)
        }
        clouds = parts.map { it.toFloatArray() }
        parts.forEach { it.clear(); it.trimToSize() }
    }

    private fun add(part: Int, x: Float, y: Float, z: Float) {
        parts[part].apply {
            add(x)
            add(y)
            add(if (desktop && y > -.504f) z - .073f * (y + .504f) else z)
        }
    }

    private fun line(part: Int, x: Float, y: Float, z: Float, x1: Float, y1: Float, z1: Float) {
        val dx = x1 - x
        val dy = y1 - y
        val dz = z1 - z
        val n = ceil(sqrt(dx * dx + dy * dy + dz * dz) * 137).toInt().coerceAtLeast(1)
        for (i in 0 until n) {
            val t = i.toFloat() / n
            add(part, x + dx * t, y + dy * t, z + dz * t)
        }
    }

    private fun outline(
        part: Int, w: Float, h: Float, radius: Float, depth: Float,
        base: Boolean = false, cx: Float = 0f, cy: Float = 0f,
    ) {
        var px = 0f
        var py = 0f
        for (j in 0..4) for (i in 0..(if (j == 4) 0 else 8)) {
            val angle = (8 * j + i) * PI.toFloat() / 16
            val x = cx + (w / 2 - radius) * (if (j == 1 || j == 2) -1 else 1) + radius * cos(angle)
            val y = cy + (h / 2 - radius) * (if (j == 2 || j == 3) -1 else 1) + radius * sin(angle)
            if (j != 0 || i != 0) {
                if (base) line(part, px, depth, py, x, depth, y)
                else line(part, px, py, depth, x, y, depth)
            }
            px = x
            py = y
        }
    }
}
