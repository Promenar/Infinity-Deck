package com.promenar.infinity.recording

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.createPlatformRuntimeShader
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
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

// 60fps 帧率上限节流（留出 60Hz VSync 微抖动余量，120Hz 屏精准二分频至 60fps）。
private const val VOICEPRINT_MIN_FRAME_INTERVAL_NANOS = 15_500_000L
private const val LIVE_CHUNK_COLS = 16
private const val LIVE_RING_CHUNKS = WAVEFORM_HISTORY_SIZE / LIVE_CHUNK_COLS + 2
private const val OFFSCREEN_POINT_COORD = -10_000f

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

/** 定长预分配点缓冲：未用尾部停放在裁剪区外，供实时环形增量绘制零分配复用。 */
private class FixedPointBuffer(maxPoints: Int) {
    private val data = FloatArray(maxPoints * 2) { OFFSCREEN_POINT_COORD }
    var used = 0
        private set

    fun clear() {
        if (used > 0) {
            data.fill(OFFSCREEN_POINT_COORD, 0, used)
            used = 0
        }
    }

    fun add(x: Float, y: Float) {
        if (used + 2 <= data.size) {
            data[used++] = x
            data[used++] = y
        }
    }

    fun draw(scope: DrawScope, paint: Paint, color: Color, width: Float) {
        if (used == 0) return
        paint.color = color
        paint.strokeWidth = width
        scope.drawContext.canvas.drawRawPoints(PointMode.Points, data, paint)
    }
}

/** 实时声纹环形块（固定覆盖 16 柱）：完整保留 10 条纤维、全密度微晶、峰柱、高光点与光渗包络。 */
private class LiveVoiceprintChunk(maxDustPoints: Int, maxBarPoints: Int, maxGlintPoints: Int) {
    var startCol: Long = Long.MIN_VALUE
    val dust = FixedPointBuffer(maxDustPoints)
    val bars = FixedPointBuffer(maxBarPoints)
    val glints = FixedPointBuffer(maxGlintPoints)
    val fibers = Path()
    val body = Path()

    fun reset(newStartCol: Long) {
        startCol = newStartCol
        dust.clear()
        bars.clear()
        glints.clear()
        fibers.rewind()
        body.rewind()
    }
}

/**
 * 实时录音环形 1 柱增量几何引擎：
 * - 预分配全部原始采样环、平滑环与分块点/路径缓冲，实时 10Hz 推柱零堆分配；
 * - 每次仅增量写入 1 个新柱微晶/峰柱，仅重算末尾 3 柱丝线平滑与末尾 1–2 块曲线，
 *   完整保留 10 条声纹纤维、全密度黄金比例微晶与屏幕空间 AGSL 光渗。
 */
private class LiveVoiceprintRing(
    val width: Float,
    val height: Float,
    val density: Float,
) {
    val pitch = width / WAVEFORM_HISTORY_SIZE
    private val mid = height * .5f
    private val wing = height * .46f
    private val dots = (pitch / density * 6f).toInt().coerceIn(7, 42)
    private val maxBarSteps = ceil(height * .421f / (density * 1.6f)).toInt().coerceAtLeast(1)
    private val maxBarPtsPerCol = maxBarSteps * 2 + 1

    private val rawLevels = FloatArray(WAVEFORM_HISTORY_SIZE)
    private val rawSilk = FloatArray(WAVEFORM_HISTORY_SIZE)
    private val allChunks = Array(LIVE_RING_CHUNKS) {
        LiveVoiceprintChunk(
            maxDustPoints = LIVE_CHUNK_COLS * dots,
            maxBarPoints = LIVE_CHUNK_COLS * maxBarPtsPerCol,
            maxGlintPoints = LIVE_CHUNK_COLS * 2,
        )
    }
    private val activeChunks = ArrayList<LiveVoiceprintChunk>(LIVE_RING_CHUNKS)
    private val freeChunks = ArrayList<LiveVoiceprintChunk>(LIVE_RING_CHUNKS).apply { addAll(allChunks) }

    private var lastSequence: Long = Long.MIN_VALUE
    private var windowStart: Long = 0L
    private var windowEnd: Long = 0L
    private var validStart: Long = 0L

    private fun ringSlot(col: Long): Int =
        ((col % WAVEFORM_HISTORY_SIZE) + WAVEFORM_HISTORY_SIZE).toInt() % WAVEFORM_HISTORY_SIZE

    private fun sanitize(raw: Float): Float = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f

    private fun levelAt(col: Long): Float =
        if (col < validStart || col >= windowEnd) 0f else rawLevels[ringSlot(col)]

    private fun silkAt(col: Long): Float =
        if (col < validStart || col >= windowEnd) 0f else rawSilk[ringSlot(col)]

    private fun computeSilk(col: Long): Float {
        val amp = levelAt(col)
        if (amp <= 0f) return 0f
        var sum = 3f * amp
        var weight = 3
        for (direction in -1..1 step 2) {
            for (step in 1..2) {
                val neighbor = levelAt(col + step * direction)
                if (neighbor <= 0f) break
                val w = 3 - step
                sum += w * neighbor
                weight += w
            }
        }
        return sum / weight
    }

    private fun chunkStartFor(col: Long): Long =
        Math.floorDiv(col, LIVE_CHUNK_COLS.toLong()) * LIVE_CHUNK_COLS

    private fun acquireChunk(startCol: Long): LiveVoiceprintChunk {
        val chunk = if (freeChunks.isNotEmpty()) {
            freeChunks.removeAt(freeChunks.lastIndex)
        } else {
            activeChunks.removeAt(0)
        }
        chunk.reset(startCol)
        activeChunks.add(chunk)
        return chunk
    }

    private fun releaseAllChunks() {
        for (i in activeChunks.indices) {
            freeChunks.add(activeChunks[i])
        }
        activeChunks.clear()
    }

    private fun appendColumnPoints(chunk: LiveVoiceprintChunk, col: Long) {
        val amp = levelAt(col)
        if (amp <= 0f) return
        val localIdx = (col - chunk.startCol).toInt()
        val lx0 = localIdx * pitch
        val lx = (localIdx + .5f) * pitch
        val half = amp.pow(1.12f) * height * .421f
        val steps = ceil(half / (density * 1.6f)).toInt().coerceAtLeast(1)
        for (step in -steps..steps) chunk.bars.add(lx, mid + half * step / steps)
        chunk.glints.add(lx, mid - half)
        chunk.glints.add(lx, mid + half)
        for (j in 0 until dots) {
            val u = (j * .618034f) % 1f
            val v = ((j + 1) * .7548777f) % 1f
            chunk.dust.add(lx0 + u * pitch, mid + (2 * v - 1) * half)
        }
    }

    private fun rebuildChunkCurves(chunk: LiveVoiceprintChunk) {
        chunk.fibers.rewind()
        chunk.body.rewind()
        val begin = maxOf(chunk.startCol, validStart)
        val end = minOf(chunk.startCol + LIVE_CHUNK_COLS, windowEnd)
        for (col in begin until end) {
            val amp = levelAt(col)
            if (amp <= 0f) continue
            val a = silkAt(col)
            val left = silkAt(col - 1)
            val right = silkAt(col + 1)
            val l = if (left > 0f) (left + a) * .5f else 0f
            val r = if (right > 0f) (right + a) * .5f else 0f
            val localIdx = (col - chunk.startCol).toInt()
            val lx0 = localIdx * pitch
            val lx = (localIdx + .5f) * pitch
            val lx1 = (localIdx + 1) * pitch
            for (strand in -5..5) {
                if (strand == 0) continue
                val dy = strand * .20f * wing
                chunk.fibers.moveTo(lx0, mid + dy * l)
                chunk.fibers.quadraticTo(lx, mid + dy * a, lx1, mid + dy * r)
            }
            val sx0 = (col - windowStart) * pitch
            val sx = sx0 + .5f * pitch
            val sx1 = sx0 + pitch
            chunk.body.apply {
                moveTo(sx0, mid - wing * l)
                quadraticTo(sx, mid - wing * a, sx1, mid - wing * r)
                lineTo(sx1, mid + wing * r)
                quadraticTo(sx, mid + wing * a, sx0, mid + wing * l)
                close()
            }
        }
    }

    fun update(samples: RecordingWaveformSamples) {
        val levels = samples.displayLevels
        val seq = samples.sequence
        if (seq == lastSequence) return
        if (levels.isEmpty()) {
            releaseAllChunks()
            lastSequence = seq
            windowEnd = seq
            windowStart = seq - WAVEFORM_HISTORY_SIZE
            validStart = seq
            return
        }
        val expectedValidStart = seq - min(levels.size, WAVEFORM_HISTORY_SIZE)
        val incremental = lastSequence != Long.MIN_VALUE &&
            seq == lastSequence + 1L &&
            activeChunks.isNotEmpty() &&
            expectedValidStart >= validStart
        if (incremental) {
            val newCol = seq - 1L
            windowEnd = seq
            windowStart = seq - WAVEFORM_HISTORY_SIZE
            validStart = expectedValidStart
            lastSequence = seq

            rawLevels[ringSlot(newCol)] = sanitize(levels.last())
            val silkBegin = maxOf(validStart, newCol - 2L)
            for (col in silkBegin..newCol) {
                rawSilk[ringSlot(col)] = computeSilk(col)
            }
            while (activeChunks.isNotEmpty() && activeChunks[0].startCol + LIVE_CHUNK_COLS <= windowStart) {
                freeChunks.add(activeChunks.removeAt(0))
            }
            val tailStart = chunkStartFor(newCol)
            val needsPrevRebuild = (newCol - tailStart) < 3L
            val prevStart = tailStart - LIVE_CHUNK_COLS
            val shift = Offset(-pitch, 0f)
            var tailChunk: LiveVoiceprintChunk? = null
            var prevChunk: LiveVoiceprintChunk? = null
            for (i in activeChunks.indices) {
                val chunk = activeChunks[i]
                when {
                    chunk.startCol == tailStart -> tailChunk = chunk
                    needsPrevRebuild && chunk.startCol == prevStart -> prevChunk = chunk
                    else -> chunk.body.translate(shift)
                }
            }
            val activeTail = tailChunk ?: acquireChunk(tailStart)
            appendColumnPoints(activeTail, newCol)
            rebuildChunkCurves(activeTail)
            if (prevChunk != null) rebuildChunkCurves(prevChunk)
        } else {
            rebuildFull(samples)
        }
    }

    private fun rebuildFull(samples: RecordingWaveformSamples) {
        releaseAllChunks()
        val levels = samples.displayLevels
        val count = min(levels.size, WAVEFORM_HISTORY_SIZE)
        val srcOffset = levels.size - count
        windowEnd = samples.sequence
        windowStart = windowEnd - WAVEFORM_HISTORY_SIZE
        validStart = windowEnd - count
        lastSequence = samples.sequence

        for (i in 0 until count) {
            val col = validStart + i
            rawLevels[ringSlot(col)] = sanitize(levels[srcOffset + i])
        }
        for (i in 0 until count) {
            val col = validStart + i
            rawSilk[ringSlot(col)] = computeSilk(col)
        }
        var currentChunk: LiveVoiceprintChunk? = null
        for (col in validStart until windowEnd) {
            val startCol = chunkStartFor(col)
            val chunk = if (currentChunk != null && currentChunk.startCol == startCol) {
                currentChunk
            } else {
                acquireChunk(startCol).also { currentChunk = it }
            }
            appendColumnPoints(chunk, col)
        }
        for (i in activeChunks.indices) {
            rebuildChunkCurves(activeChunks[i])
        }
    }

    fun draw(
        scope: DrawScope,
        paint: Paint,
        color: Color,
        core: Color,
        gain: Float,
        fiberStroke: Stroke,
        lightBrush: ShaderBrush?,
    ) {
        val pointScale = min(1f, pitch / (2.3f * density)).coerceAtLeast(.62f)
        val bodyColor = color.copy(alpha = gain * .075f)
        val fiberColor = color.copy(alpha = gain * .41f)
        val dustColor = color.copy(alpha = gain * .51f)
        val barColor = color.copy(alpha = gain * .78f)
        val glintColor = core.copy(alpha = gain * .84f)
        val dustWidth = .70f * density * pointScale
        val barWidth = 1.05f * density * pointScale
        val glintWidth = 1.19f * density * pointScale
        for (i in activeChunks.indices) {
            val chunk = activeChunks[i]
            val chunkScreenX = (chunk.startCol - windowStart) * pitch
            scope.drawPath(chunk.body, bodyColor)
            scope.translate(left = chunkScreenX) {
                drawPath(chunk.fibers, fiberColor, style = fiberStroke)
                chunk.dust.draw(this, paint, dustColor, dustWidth)
                chunk.bars.draw(this, paint, barColor, barWidth)
                chunk.glints.draw(this, paint, glintColor, glintWidth)
            }
            if (lightBrush != null) scope.drawPath(chunk.body, lightBrush)
        }
    }
}

private fun speakerIdAt(spans: List<RecordingWaveformSpeakerSpan>, fraction: Float): Int =
    spans.firstOrNull {
        fraction >= it.startFraction && (fraction < it.endFraction || fraction == 1f && it.endFraction == 1f)
    }?.speakerId ?: -1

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
    val visible = LocalWorkspaceVisible.current && !LocalMotionPaused.current
    val liveSamples = if (visible) waveform?.collectAsStateWithLifecycle() else null
    val scheme = MaterialTheme.colorScheme
    val speakerTint0 = recordingSpeakerTint(0)
    val speakerTint1 = recordingSpeakerTint(1)
    val speakerTint2 = recordingSpeakerTint(2)
    val speakerTint3 = recordingSpeakerTint(3)
    val speakerTint4 = recordingSpeakerTint(4)
    val speakerTint5 = recordingSpeakerTint(5)
    val palette = remember(
        speakerTint0,
        speakerTint1,
        speakerTint2,
        speakerTint3,
        speakerTint4,
        speakerTint5,
    ) {
        listOf(speakerTint0, speakerTint1, speakerTint2, speakerTint3, speakerTint4, speakerTint5)
    }
    val light = scheme.background.luminance() > .5f
    val inspecting = LocalInspectionMode.current
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val motion = rememberAnimationsEnabled() && !inspecting
    val material = remember(inspecting) {
        if (inspecting) null else createPlatformRuntimeShader(VoiceprintLightSource)
    }
    // Android RuntimeShader 原地更新 uniform，复用单个 ShaderBrush 消除每帧分配；
    // Desktop Skia 每次 makeShader 固化 uniform 快照，按帧重建。
    val reusableLightBrush = remember(material, isDesktop) {
        if (!isDesktop) material?.toComposeShaderBrush() else null
    }
    val flow = remember(waveform, motion) { RecordingWaveformMotion() }
    val stamp = remember { mutableLongStateOf(0L) }
    val playingOrLive = visible && (playing || live)
    LaunchedEffect(playingOrLive, motion) {
        if (playingOrLive && motion) {
            var lastFrameNanos = Long.MIN_VALUE
            try {
                while (true) {
                    withFrameNanos { frameNanos ->
                        if (lastFrameNanos == Long.MIN_VALUE ||
                            frameNanos - lastFrameNanos >= VOICEPRINT_MIN_FRAME_INTERVAL_NANOS
                        ) {
                            lastFrameNanos = frameNanos
                            stamp.longValue = frameNanos
                        }
                    }
                }
            } finally {
                flow.pause()
            }
        }
    }
    val paint = remember { Paint().apply { strokeCap = StrokeCap.Round; isAntiAlias = true } }
    val density = LocalDensity.current.density
    val fiberStroke = remember(density) { Stroke(.42f * density) }
    val playedFiberStroke = remember(density) { Stroke(.46f * density) }
    val samples = liveSamples?.value
    val liveRingCache = remember { arrayOfNulls<LiveVoiceprintRing>(1) }
    val liveMultiSpeakerCache = remember { arrayOfNulls<SignalGeometry>(1) }

    BoxWithConstraints(modifier.graphicsLayer()) {
        val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else 0f
        val heightPx = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else 0f
        val ribbonPx = if (spans.isEmpty()) 0f else 2.5f * density
        val waveHeightPx = heightPx - if (ribbonPx > 0f) ribbonPx + 3f * density else 0f

        // 静态回放包络在后台线程构建 VoiceprintProfile 与 SignalGeometry；预览截图同步直构保持首帧确定。
        val syncStaticGeometry = remember(waveform, inspecting, levels, spans, widthPx, waveHeightPx, density) {
            if (waveform == null && inspecting && levels.isNotEmpty() && widthPx > 0f && waveHeightPx > 0f) {
                SignalGeometry(
                    profile = voiceprintProfile(levels, spans, liveDurationMs = null),
                    width = widthPx,
                    height = waveHeightPx,
                    density = density,
                    playback = true,
                )
            } else {
                null
            }
        }
        val asyncStaticGeometry by produceState<SignalGeometry?>(
            initialValue = syncStaticGeometry,
            waveform,
            inspecting,
            levels,
            spans,
            widthPx,
            waveHeightPx,
            density,
        ) {
            if (waveform != null) {
                value = null
            } else if (inspecting) {
                value = syncStaticGeometry
            } else if (levels.isEmpty() || widthPx <= 0f || waveHeightPx <= 0f) {
                value = null
            } else {
                value = withContext(Dispatchers.Default) {
                    val builtProfile = voiceprintProfile(levels, spans, liveDurationMs = null)
                    SignalGeometry(builtProfile, widthPx, waveHeightPx, density, playback = true)
                }
            }
        }

        val liveMultiSpeakerProfile = remember(
            samples?.displayLevels,
            spans,
            if (samples != null && spans.isNotEmpty()) liveDurationMs else 0L,
            waveform,
        ) {
            if (samples != null && spans.isNotEmpty()) {
                voiceprintProfile(samples.displayLevels, spans, liveDurationMs)
            } else {
                null
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            val clock = stamp.longValue
            val offset = if (samples != null && motion) flow.frame(samples, clock).offset else 0f
            val phase = (clock % 6_000_000_000L) / 6_000_000_000f * 6.2831853f
            val activeSpans = when {
                samples != null && liveMultiSpeakerProfile != null -> liveMultiSpeakerProfile.spans
                samples != null -> emptyList()
                else -> asyncStaticGeometry?.profile?.spans ?: spans
            }
            val ribbon = if (activeSpans.isEmpty()) 0f else 2.5.dp.toPx()
            val h = size.height - if (ribbon > 0f) ribbon + 3.dp.toPx() else 0f
            if (size.width <= 0f || h <= 0f) return@Canvas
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
                reusableLightBrush ?: toComposeShaderBrush()
            } else null

            val liveRing = if (samples != null && spans.isEmpty() && !inspecting && samples.displayLevels.size == WAVEFORM_HISTORY_SIZE) {
                val ring = liveRingCache[0]?.takeIf {
                    it.width == size.width && it.height == h && it.density == density
                } ?: LiveVoiceprintRing(size.width, h, density).also { liveRingCache[0] = it }
                ring.update(samples)
                ring
            } else {
                null
            }
            val liveFallbackProfile = if (samples != null && liveRing == null && liveMultiSpeakerProfile == null) {
                voiceprintProfile(samples.displayLevels, emptyList(), liveDurationMs = 0L)
            } else {
                null
            }
            val geometry = when {
                liveRing != null -> null
                samples != null && liveMultiSpeakerProfile != null -> {
                    liveMultiSpeakerCache[0]?.takeIf {
                        it.profile === liveMultiSpeakerProfile && it.width == size.width && it.height == h && it.density == density
                    } ?: SignalGeometry(liveMultiSpeakerProfile, size.width, h, density, playback = false).also {
                        liveMultiSpeakerCache[0] = it
                    }
                }
                samples != null && liveFallbackProfile != null -> {
                    SignalGeometry(liveFallbackProfile, size.width, h, density, playback = false)
                }
                else -> asyncStaticGeometry?.takeIf {
                    it.width == size.width && it.height == h && it.density == density
                }
            }
            val movement = when {
                liveRing != null -> offset * liveRing.pitch
                geometry != null -> offset * geometry.pitch
                else -> 0f
            }

            clipRect {
                translate(left = movement) {
                    // 未采集区域和短暂停顿只保留细弱时间基线。
                    drawLine(
                        scheme.onSurfaceVariant.copy(alpha = gain * .19f),
                        Offset(0f, h / 2),
                        Offset(size.width, h / 2),
                        .6.dp.toPx(),
                    )
                    if (liveRing != null) {
                        val color = tint(-1)
                        val core = lerp(color, scheme.onSurface, if (light) .12f else .29f)
                        liveRing.draw(
                            scope = this,
                            paint = paint,
                            color = color,
                            core = core,
                            gain = gain,
                            fiberStroke = fiberStroke,
                            lightBrush = lightBrush,
                        )
                    } else if (geometry != null) {
                        val pointScale = min(1f, geometry.pitch / (2.3f * density)).coerceAtLeast(.62f)
                        for ((id, ink) in geometry.layers) {
                            val color = tint(id)
                            val core = lerp(color, scheme.onSurface, if (light) .12f else .29f)
                            drawPath(ink.body, color.copy(alpha = gain * .075f))
                            drawPath(ink.fibers, color.copy(alpha = gain * .41f), style = fiberStroke)
                            ink.dust.draw(this, paint, color.copy(alpha = gain * .51f), .70f * density * pointScale)
                            ink.bars.draw(this, paint, color.copy(alpha = gain * .78f), 1.05f * density * pointScale)
                            ink.glints.draw(this, paint, core.copy(alpha = gain * .84f), 1.19f * density * pointScale)
                            if (lightBrush != null) drawPath(ink.body, lightBrush)
                            if (playhead) clipRect(right = head * size.width) {
                                drawPath(ink.body, color.copy(alpha = .18f))
                                drawPath(ink.fibers, core.copy(alpha = .40f), style = playedFiberStroke)
                            }
                        }
                    }
                    for (span in activeSpans) {
                        val left = span.startFraction * size.width
                        val spanWidth = (span.endFraction - span.startFraction) * size.width
                        val gap = min(spanWidth * .12f, 1.5f * density)
                        val active = playhead && head >= span.startFraction && head < span.endFraction
                        drawRoundRect(
                            tint(span.speakerId).copy(alpha = if (active) 1f else gain * .76f),
                            Offset(left + gap / 2, size.height - ribbon),
                            Size(spanWidth - gap, ribbon),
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
                    val speaker = geometry?.profile?.speakerAt(head) ?: speakerIdAt(activeSpans, head)
                    val color = lerp(tint(speaker), scheme.onSurface, .62f)
                    drawLine(backing, tip, end, stem + 2 * rim, StrokeCap.Round)
                    drawCircle(backing, inset, tip)
                    drawLine(color, tip, end, stem, StrokeCap.Round)
                    drawCircle(color, max(inset / 2, inset - rim), tip)
                }
            }
        }
    }
}
