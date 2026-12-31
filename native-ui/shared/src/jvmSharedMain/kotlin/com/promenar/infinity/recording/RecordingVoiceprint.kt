package com.promenar.infinity.recording

import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.ui.common.motion.createPlatformRuntimeShader
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// 光学层只落在采样轮廓内。时间控制微晶明暗，不改变信号、波峰或发言人归属。
internal const val VoiceprintLightSource = """
uniform float2 extent;
uniform float2 focus;
uniform float phase;
uniform float lightTheme;
half4 main(float2 coord) {
    float2 p = coord / extent;
    float grain = fract(sin(dot(floor(coord), float2(1.397, 7.913))) * 471.37);
    float glint = max(0., cos(phase + 6.283185 * grain + 9. * p.x));
    float d = (p.x - focus.x) * extent.x / max(1., extent.y * .25);
    float beam = exp(-d*d) * focus.y;
    float sparkle = pow(glint, 12.) * smoothstep(.72, .98, grain);
    float energy = .17 * beam + sparkle * (.25 + .39 * beam);
    return half4(half3(half(energy * (1. - lightTheme))), half(energy));
}
"""

/** 微晶和纤维按发言人批绘，保留稳定的采样位置，播放指针移动不重建几何。 */
private class VoiceprintLayer {
    private var data = FloatArray(256)
    private var used = 0
    fun add(x: Float, y: Float) {
        if (used == data.size) data = data.copyOf(data.size * 2)
        data[used++] = x
        data[used++] = y
    }
    fun finish() { data = data.copyOf(used) }
    fun draw(scope: DrawScope, paint: Paint, color: Color, width: Float) {
        if (used == 0) return
        paint.color = color
        paint.strokeWidth = width
        scope.drawContext.canvas.drawRawPoints(PointMode.Points, data, paint)
    }
}

private class VoiceprintInk {
    val dust = VoiceprintLayer()
    val glints = VoiceprintLayer()
    val bars = VoiceprintLayer()
    val fibers = Path()
    val body = Path()
    fun finish() {
        dust.finish()
        glints.finish()
        bars.finish()
    }
}

private class SignalGeometry(
    val profile: VoiceprintProfile,
    val width: Float,
    val height: Float,
    val density: Float,
    playback: Boolean,
) {
    val layers = mutableMapOf<Int, VoiceprintInk>()
    val pitch = width / max(1, profile.levels.size)
    init {
        val mid = height * .5f
        val count = profile.levels.size
        val peaks = if (playback) profile.peakColumns(width, density) else null
        val dots = (pitch / density * 6f).toInt().coerceIn(if (playback) 2 else 7, 42)
        for (i in 0 until count) {
            val amp = profile.levels[i]
            if (amp <= 0f) continue
            val id = profile.speakers[i]
            val layer = layers.getOrPut(id) { VoiceprintInk() }
            val x = (i + .5f) * pitch
            val half = amp.pow(1.12f) * height * .421f
            fun beside(n: Int): Float = if (n in 0 until count && profile.speakers[n] == id) profile.silk[n] else 0f
            val a = profile.silk[i]
            val left = beside(i - 1)
            val right = beside(i + 1)
            val l = if (left > 0f) (left + a) * .5f else 0f
            val r = if (right > 0f) (right + a) * .5f else 0f
            val x0 = i * pitch
            val x1 = (i + 1) * pitch
            val wing = height * .46f
            for (strand in -5..5) {
                if (strand == 0) continue
                val dy = strand * .20f * wing
                layer.fibers.moveTo(x0, mid + dy * l)
                layer.fibers.quadraticTo(x, mid + dy * a, x1, mid + dy * r)
            }
            layer.body.apply {
                moveTo(x0, mid - wing * l)
                quadraticTo(x, mid - wing * a, x1, mid - wing * r)
                lineTo(x1, mid + wing * r)
                quadraticTo(x, mid + wing * a, x0, mid + wing * l)
                close()
            }
            // 细点固定在各自 PCM 窗口内，静音段不补点。边沿依实际幅值收束。
            if (peaks == null || peaks[i]) {
                val steps = ceil(half / (density * 1.6f)).toInt().coerceAtLeast(1)
                for (step in -steps..steps) layer.bars.add(x, mid + half * step / steps)
                layer.glints.add(x, mid - half)
                layer.glints.add(x, mid + half)
            }
            val phase = if (dots < 7) i * .41421356f else 0f
            for (j in 0 until dots) {
                val u = (j * .618034f) % 1f
                val v = ((j + 1) * .7548777f + phase) % 1f
                layer.dust.add(x0 + u * pitch, mid + (2 * v - 1) * half)
            }
        }
        layers.values.forEach { it.finish() }
    }
}

@Composable
internal fun RecordingVoiceprint(
    modifier: Modifier,
    spans: List<RecordingWaveformSpeakerSpan>,
    levels: List<Float> = emptyList(),
    fraction: Float = 0f,
    playing: Boolean = false,
    scrubbing: Boolean = false,
    dimmed: Boolean = false,
    waveform: StateFlow<RecordingWaveformSamples>? = null,
    liveDurationMs: Long = 0,
    live: Boolean = false,
    paused: Boolean = false,
) {
    val visible = LocalWorkspaceVisible.current && !com.promenar.infinity.ui.common.motion.LocalMotionPaused.current
    val liveSamples = if (visible) waveform?.collectAsStateWithLifecycle() else null
    val palette = (0 until 6).map { recordingSpeakerTint(it) }
    val scheme = MaterialTheme.colorScheme
    val light = scheme.background.luminance() > .5f
    val inspecting = LocalInspectionMode.current
    val motion = rememberAnimationsEnabled() && !inspecting
    val material = remember(inspecting) {
        if (inspecting) null else createPlatformRuntimeShader(VoiceprintLightSource)
    }
    val flow = remember(waveform, motion) { RecordingWaveformMotion() }
    val stamp = remember { mutableLongStateOf(0L) }
    val playingOrLive = visible && (playing || live)
    LaunchedEffect(playingOrLive, motion) {
        if (playingOrLive && motion) {
            try {
                while (true) withFrameNanos { stamp.longValue = it }
            } finally {
                flow.pause()
            }
        }
    }
    val paint = remember { Paint().apply { strokeCap = StrokeCap.Round; isAntiAlias = true } }
    val samples = liveSamples?.value
    val input = samples?.displayLevels ?: levels
    val profile = remember(input, spans, if (samples != null && spans.isNotEmpty()) liveDurationMs else 0L, waveform) {
        voiceprintProfile(input, spans, liveDurationMs.takeIf { samples != null })
    }
    val cache = remember { arrayOfNulls<SignalGeometry>(1) }
    Canvas(modifier) {
        val clock = stamp.longValue
        val offset = if (samples != null && motion) flow.frame(samples, clock).offset else 0f
        val phase = (clock % 6_000_000_000L) / 6_000_000_000f * 6.2831853f
        val ribbon = if (profile.spans.isEmpty()) 0f else 2.5.dp.toPx()
        val h = size.height - if (ribbon > 0f) ribbon + 3.dp.toPx() else 0f
        if (size.width <= 0f || h <= 0f) return@Canvas
        val geometry = cache[0]?.takeIf { it.profile === profile && it.width == size.width && it.height == h && it.density == density }
            ?: SignalGeometry(profile, size.width, h, density, playback = samples == null).also { cache[0] = it }
        val head = fraction.coerceIn(0f, 1f)
        val playhead = samples == null && (scrubbing || playing || head > 0f) && !dimmed
        val gain = if (dimmed) .46f else if (paused) .77f else 1f
        fun tint(id: Int): Color = when {
            id >= 0 -> palette[id % palette.size]
            spans.isNotEmpty() -> scheme.onSurfaceVariant
            else -> scheme.primary
        }
        val lightBrush = if (motion && playingOrLive && !dimmed) material?.run {
            setFloatUniform("extent", size.width, h)
            setFloatUniform("focus", if (live) .98f else head, 1f)
            setFloatUniform("phase", phase)
            setFloatUniform("lightTheme", if (light) 1f else 0f)
            toComposeShaderBrush()
        } else null
        val movement = offset * geometry.pitch
        clipRect {
            translate(left = movement) {
                // 未采集区域和短暂停顿只保留细弱时间基线。
                drawLine(scheme.onSurfaceVariant.copy(alpha = gain * .19f), Offset(0f, h / 2), Offset(size.width, h / 2), .6.dp.toPx())
                val pointScale = min(1f, geometry.pitch / (2.3f * density)).coerceAtLeast(.62f)
                for ((id, ink) in geometry.layers) {
                    val color = tint(id)
                    val core = lerp(color, scheme.onSurface, if (light) .12f else .29f)
                    drawPath(ink.body, color.copy(alpha = gain * .075f))
                    drawPath(ink.fibers, color.copy(alpha = gain * .41f), style = Stroke(.42f * density))
                    ink.dust.draw(this, paint, color.copy(alpha = gain * .51f), .70f * density * pointScale)
                    ink.bars.draw(this, paint, color.copy(alpha = gain * .78f), 1.05f * density * pointScale)
                    ink.glints.draw(this, paint, core.copy(alpha = gain * .84f), 1.19f * density * pointScale)
                    if (lightBrush != null) drawPath(ink.body, lightBrush)
                    if (playhead) clipRect(right = head * size.width) {
                        drawPath(ink.body, color.copy(alpha = .18f))
                        drawPath(ink.fibers, core.copy(alpha = .40f), style = Stroke(.46f * density))
                    }
                }
                for (span in profile.spans) {
                    val left = span.startFraction * size.width
                    val width = (span.endFraction - span.startFraction) * size.width
                    val gap = min(width * .12f, 1.5f * density)
                    val active = playhead && head >= span.startFraction && head < span.endFraction
                    drawRoundRect(
                        tint(span.speakerId).copy(alpha = if (active) 1f else gain * .76f),
                        Offset(left + gap / 2, size.height - ribbon),
                        Size(width - gap, ribbon),
                        CornerRadius(ribbon / 2),
                    )
                }
            }
            if (playhead) {
                // 仅将游标整体限在可绘范围内，进度和发言人仍按原始时间坐标计算。
                val rim = .65f * density
                val inset = minOf(size.width / 2, h / 4, (if (scrubbing) 3.4f else 2.3f) * density + rim)
                val x = (head * size.width).coerceIn(inset, size.width - inset)
                val tip = Offset(x, max(inset, min(h / 2, 3.4f * density)))
                val stem = 1.45f * density
                val end = Offset(x, h - min(h / 2, stem / 2 + rim))
                val backing = scheme.surface.copy(alpha = .86f)
                val color = lerp(tint(profile.speakerAt(head)), scheme.onSurface, .62f)
                drawLine(backing, tip, end, stem + 2 * rim, StrokeCap.Round)
                drawCircle(backing, inset, tip)
                drawLine(color, tip, end, stem, StrokeCap.Round)
                drawCircle(color, max(inset / 2, inset - rim), tip)
            }
        }
    }
}
