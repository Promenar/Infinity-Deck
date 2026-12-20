package com.promenar.infinity.voice.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.promenar.infinity.platform.DesktopPlatformUiActions
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.recording.DesktopAudioPlaybackPlayer
import com.promenar.infinity.recording.RecordingAudioPlayer
import com.promenar.infinity.recording.RecordingStopLifecycleEffect
import com.promenar.infinity.recording.RecordingUiPlayback
import com.promenar.infinity.recording.normalizeRecordingPlaybackSpeed
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * macOS / Desktop 端录音回放便捷工厂：基于 `:core-recording` 的 [RecordingAudioPlayer]
 * （默认 [DesktopAudioPlaybackPlayer]），在 IO 线程加载音频并支持保调变速与时间轴跳转。
 */
@Composable
public fun rememberDesktopVoicePlayback(): RecordingUiPlayback {
    val player = remember { DesktopAudioPlaybackPlayer() }
    return rememberDesktopVoicePlayback(player)
}

@Composable
public fun rememberDesktopVoicePlayback(player: RecordingAudioPlayer): RecordingUiPlayback {
    val scope = rememberCoroutineScope()
    val playback = remember(player, scope) { DesktopVoicePlayback(player, scope) }
    RecordingStopLifecycleEffect { playback.release() }
    DisposableEffect(playback) {
        onDispose { playback.release() }
    }
    return playback
}

@Composable
internal actual fun rememberFallbackVoicePlatformUiActions(dialogTitle: String): PlatformUiActions {
    val current = LocalPlatformUiActions.current
    if (current !== NoopPlatformUiActions) return current
    return remember(dialogTitle) { DesktopPlatformUiActions(dialogTitle) }
}

internal class DesktopVoicePlayback(
    private val player: RecordingAudioPlayer,
    private val scope: CoroutineScope,
) : RecordingUiPlayback {
    private var loadJob: Job? = null
    private var loadedFileKey: String? = null
    private var startedAtNanos: Long = 0L
    private var seenPlaying: Boolean = false

    override var playing: Boolean by mutableStateOf(false)
        private set

    override var position: Float by mutableFloatStateOf(0f)

    private var currentSpeed: Float by mutableFloatStateOf(1.0f)
    override val playbackSpeed: Float
        get() = currentSpeed

    override fun setPlaybackSpeed(speed: Float) {
        val normalized = normalizeRecordingPlaybackSpeed(speed)
        synchronized(player) {
            player.setPlaybackSpeed(normalized)
            currentSpeed = normalized
        }
    }

    override fun refreshPosition() {
        val currentMs = runCatching { player.currentPositionMs() }.getOrDefault(position.toLong())
        val durationMs = runCatching { player.durationMs() }.getOrDefault(0L)
        val stillPlaying = runCatching { player.isPlaying() }.getOrDefault(false)
        if (stillPlaying) {
            seenPlaying = true
            position = currentMs.toFloat()
            playing = true
            return
        }
        val withinStartupGrace = !seenPlaying && startedAtNanos > 0L &&
            (System.nanoTime() - startedAtNanos) < PLAYBACK_STARTUP_GRACE_NANOS
        if (withinStartupGrace) {
            position = currentMs.toFloat()
            return
        }
        position = if (durationMs > 0L && currentMs >= (durationMs - PLAYBACK_END_TOLERANCE_MS).coerceAtLeast(0L)) {
            0f
        } else {
            currentMs.toFloat()
        }
        seenPlaying = false
        startedAtNanos = 0L
        playing = false
    }

    override fun play(file: File, timeMs: Long, onError: () -> Unit): Boolean {
        loadJob?.cancel()
        position = timeMs.coerceAtLeast(0L).toFloat()
        seenPlaying = false
        startedAtNanos = 0L
        loadJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (!file.isFile) return@withContext null
                val fileKey = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
                val needsOpen = loadedFileKey != fileKey
                runCatching {
                    if (needsOpen) {
                        player.open(file)
                    }
                    val durationMs = player.durationMs()
                    val targetMs = if (durationMs > 0L && timeMs >= (durationMs - PLAYBACK_END_TOLERANCE_MS).coerceAtLeast(0L)) {
                        0L
                    } else {
                        timeMs.coerceAtLeast(0L)
                    }
                    player.seekTo(targetMs)
                    synchronized(player) {
                        player.setPlaybackSpeed(playbackSpeed)
                        player.play()
                    }
                    fileKey to targetMs
                }.getOrNull()
            }
            if (result != null) {
                loadedFileKey = result.first
                position = result.second.toFloat()
                seenPlaying = false
                startedAtNanos = System.nanoTime()
                playing = true
            } else {
                loadedFileKey = null
                seenPlaying = false
                startedAtNanos = 0L
                playing = false
                onError()
            }
        }
        return true
    }

    override fun pause() {
        loadJob?.cancel()
        runCatching { player.pause() }
        val currentMs = runCatching { player.currentPositionMs() }.getOrDefault(position.toLong())
        val durationMs = runCatching { player.durationMs() }.getOrDefault(0L)
        position = if (durationMs > 0L && currentMs >= (durationMs - PLAYBACK_END_TOLERANCE_MS).coerceAtLeast(0L)) {
            0f
        } else {
            currentMs.toFloat()
        }
        seenPlaying = false
        startedAtNanos = 0L
        playing = false
    }

    override fun release() {
        loadJob?.cancel()
        loadJob = null
        loadedFileKey = null
        seenPlaying = false
        startedAtNanos = 0L
        runCatching {
            player.stop()
            player.close()
        }
        playing = false
        position = 0f
    }

    private companion object {
        const val PLAYBACK_END_TOLERANCE_MS = 50L
        const val PLAYBACK_STARTUP_GRACE_NANOS = 400_000_000L
    }
}
