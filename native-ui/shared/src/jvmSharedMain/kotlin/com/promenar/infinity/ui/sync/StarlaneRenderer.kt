package com.promenar.infinity.ui.sync

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.ui.theme.InfinityStarCold
import com.promenar.infinity.ui.theme.InfinityStarWarm
import com.promenar.infinity.ui.theme.StarlaneInk
import kotlin.math.*

private const val TAU = (2 * PI).toFloat()

private class Dots(count: Int) {
    private val xy = FloatArray(count * 2)

    fun set(i: Int, x: Float, y: Float) {
        xy[2 * i] = x
        xy[2 * i + 1] = y
    }

    fun emit(scope: DrawScope, paint: Paint, color: Color, alpha: Float, diameter: Float) {
        if (alpha <= 0f || xy.isEmpty()) return
        paint.strokeWidth = max(.8f, diameter)
        paint.color = color.copy(alpha = alpha.coerceAtMost(1f))
        scope.drawContext.canvas.drawRawPoints(PointMode.Points, xy, paint)
    }
}

private class Hull(val mesh: DeviceMesh) {
    val projection = mesh.clouds.map { Dots(it.size / 3) }
}

private val notebook by lazy { DeviceMesh(true) }
private val phone by lazy { DeviceMesh(false) }

/** 设备坐标、视角、景深、双股星流来自星渡原型。将同材质微晶分批投影，逐帧复用坐标缓冲。 */
internal class StarlaneRenderer {
    private val paint = Paint().apply {
        blendMode = BlendMode.Plus
        isAntiAlias = true
        strokeCap = StrokeCap.Round
    }
    private val computer by lazy { Hull(notebook) }
    private val handset by lazy { Hull(phone) }
    private val seed = SyncSeeds()
    private val dust = FloatArray(2200) { seed.next() }
    private val sky = Dots(980)
    private val sparks = Dots(120)
    private val strands = Dots(224 * 18)
    private val grains = Dots(2440)
    private val glints = Dots(188)
    private val pulse = Dots(440)
    private val outgoing = FloatArray(224 * 3)
    private val incoming = FloatArray(224 * 3)
    private val sending = mutableMapOf<DeviceId, Float>()
    private val receiving = mutableMapOf<DeviceId, Float>()
    private val noise = FloatArray(2440 * 3) { seed.next() - .5f }
    private val offsets = FloatArray(18) { (it - 8.5f) / 17 }
    private val sine = FloatArray(18) { sin(1.67f * offsets[it]) }
    private val cosine = FloatArray(18) { cos(1.67f * offsets[it]) }

    fun draw(
        canvas: DrawScope, poses: List<DevicePose>, peers: List<ConstellationPeer>,
        enabled: Boolean, weights: List<Float>, connections: List<Float>, time: Float, motion: Boolean,
    ) = with(canvas) {
        val a = time * TAU / 6
        for (i in 0 until 1100) {
            val x = dust[i * 2] * size.width + 2.2f * density * sin(a + dust[i] * TAU)
            val y = dust[i * 2 + 1] * size.height + 1.3f * density * cos(a + dust[i + 1] * TAU)
            if (i < 980) sky.set(i, x, y) else sparks.set(i - 980, x, y)
        }
        sky.emit(this, paint, StarlaneInk.blue, .145f, .53f * density)
        sparks.emit(this, paint, InfinityStarCold, .13f + .035f * sin(2 * a), .76f * density)
        sending.keys.removeAll { id -> peers.none { it.id == id && it.activity.send } }
        receiving.keys.removeAll { id -> peers.none { it.id == id && it.activity.receive } }
        for ((i, peer) in peers.withIndex()) {
            if (connections[i] <= 0f) continue
            val bend = when {
                peers.size == 1 || peers.size == 3 && i == 0 -> 0f
                i == peers.lastIndex -> .29f
                else -> -.29f
            }
            val hue = StarlaneInk.devices[i + 1]
            val gain = connections[i] * weights[i + 1] * if (peers.size == 1) 1f else .83f
            stream(poses.first(), poses[i + 1], a, bend, gain, hue)
            fun phase(starts: MutableMap<DeviceId, Float>): Float {
                val start = starts.getOrPut(peer.id) { time }
                val elapsed = if (time < start) time - start + 600f else time - start
                return elapsed / .6f % 1f
            }
            if (peer.activity.send) burst(outgoing, phase(sending), gain, motion)
            if (peer.activity.receive) burst(incoming, phase(receiving), gain, motion)
        }
        poses.forEachIndexed { i, p ->
            val online = connections.getOrNull(i - 1) ?: if (enabled) 1f else 0f
            val gain = (.48f + .52f * online) * (.46f + .54f * weights[i])
            val tint = lerp(StarlaneInk.idle, StarlaneInk.devices[i], online)
            hull(p, a, gain, tint)
        }
    }

    private fun DrawScope.hull(p: DevicePose, a: Float, gain: Float, tint: Color) {
        val shape = if (p.desktop) computer else handset
        val side = if (p.x < size.width * .45f) -1 else 1
        val lean = side * (.425f + .057f * sin(a))
        val tilt = .305f + .03f * cos(a)
        val co = cos(lean)
        val si = sin(lean)
        val ct = cos(tilt)
        val st = sin(tilt)
        val cx = p.x + if (p.desktop) .087f * side * p.scale else 0f
        val cy = p.y - (.037f * sin(a + if (p.desktop) -.71f else .71f) + if (p.desktop) .13f else 0f) * p.scale
        val pixel = sqrt(p.scale * density / 68f).coerceIn(.58f * density, 1.28f * density)
        val edge = lerp(tint, StarlaneInk.cyan, .27f + .11f * sin(a + side))
        for ((part, xyz) in shape.mesh.clouds.withIndex()) {
            val points = shape.projection[part]
            var j = 0
            while (j < xyz.size) {
                val x = xyz[j] * co - xyz[j + 2] * si
                val depth = xyz[j] * si + xyz[j + 2] * co
                val y = xyz[j + 1] * ct - depth * st
                val z = xyz[j + 1] * st + depth * ct
                val unit = p.scale * 5.9f / (5.9f - z)
                points.set(j / 3, cx + x * unit, cy - y * unit)
                j += 3
            }
            when (part) {
                0 -> {
                    points.emit(this, paint, tint, .012f * gain, 5.3f * pixel)
                    points.emit(this, paint, edge, .08f * gain, 1.94f * pixel)
                    points.emit(this, paint, edge, .47f * gain, .82f * pixel)
                }
                1 -> points.emit(this, paint, edge, .265f * gain, .65f * pixel)
                2 -> points.emit(this, paint, tint, .14f * gain, .59f * pixel)
                3 -> points.emit(this, paint, tint, .29f * gain, .56f * pixel)
                4 -> {
                    points.emit(this, paint, edge, .036f * gain, 2.8f * pixel)
                    points.emit(this, paint, InfinityStarCold, (.33f + .11f * sin(3 * a)) * gain, .86f * pixel)
                }
            }
        }
    }

    private fun DrawScope.stream(from: DevicePose, to: DevicePose, a: Float, bend: Float, gain: Float, tint: Color) {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val length = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / length
        val ny = dx / length
        val unit = min(from.scale, to.scale) * .88f
        val px = sqrt(unit * density / 55f).coerceIn(.65f * density, 1.36f * density)
        for (side in -1..1 step 2) {
            val spine = if (side > 0) outgoing else incoming
            for (i in 0 until 224) {
                val u = (i + .5f) / 224f
                val f = if (side > 0) u else 1 - u
                val arc = sin(PI.toFloat() * u)
                val envelope = arc.pow(.69f)
                val phi = TAU * f + .48f * sin(a + 4 * f) + .33f * sin(2 * a + side) + .4f * side
                val c = cos(phi)
                val s = sin(phi)
                val x = from.x + dx * u + nx * bend * arc * unit
                val y = from.y + dy * u + ny * bend * arc * unit - unit * (.035f + .023f * sin(a + 2 * u))
                val mid = side * .195f * s * envelope * unit
                spine[3 * i] = x + nx * mid
                spine[3 * i + 1] = y + ny * mid
                spine[3 * i + 2] = envelope * unit
                for (j in offsets.indices) {
                    val wave = side * .195f * (s * cosine[j] + c * sine[j])
                    val width = .35f * offsets[j] + .05f * sin(12 * offsets[j] + a + 2.9f * f)
                    val offset = unit * (envelope * (wave + width) + .15f * offsets[j] * (1 - envelope))
                    val jitter = noise[(i * 18 + j) % noise.size] * length / 220
                    strands.set(i * 18 + j, x + nx * offset + jitter, y + ny * offset)
                }
            }
            for (i in 0 until 2440) {
                val j = (i % 224) * 3
                val width = spine[j + 2] * noise[i * 3] * (.23f + abs(noise[i * 3 + 1]))
                val x = spine[j] + nx * width + noise[i * 3 + 2] * length / 210
                val y = spine[j + 1] + ny * width + noise[i * 3 + 1] * 1.3f * density
                grains.set(i, x, y)
                if (i < 188) glints.set(i, x, y)
            }
            val color = if (side > 0) lerp(StarlaneInk.blue, tint, .78f) else StarlaneInk.blue
            strands.emit(this, paint, color, .109f * gain, px * .68f)
            grains.emit(this, paint, color, .29f * gain, px * .68f)
            glints.emit(this, paint, tint, .06f * gain, px * 2.35f)
            glints.emit(this, paint, if (side > 0) InfinityStarWarm else InfinityStarCold, .46f * gain, px * .92f)
        }
    }

    /** 只有当前链路的真实载荷活动才会触发沿其方向运动的暖色波峰。 */
    private fun DrawScope.burst(spine: FloatArray, progress: Float, gain: Float, motion: Boolean) {
        val fraction = if (motion) progress else .67f
        val weight = gain * min(1f, sin(PI.toFloat() * fraction).coerceAtLeast(0f) * 3.8f)
        for (i in 0 until 440) {
            val f = (fraction + noise[i * 3] * .18f).coerceIn(0f, 1f)
            val j = (223 * (if (spine === outgoing) f else 1f - f)).roundToInt() * 3
            val width = spine[j + 2] * (.12f + .42f * abs(noise[i * 3]))
            pulse.set(i, spine[j] + width * noise[3 * i + 1], spine[j + 1] + width * noise[3 * i + 2])
        }
        pulse.emit(this, paint, StarlaneInk.amber, .027f * weight, 3.5f * density)
        pulse.emit(this, paint, InfinityStarWarm, .52f * weight, .91f * density)
    }
}
