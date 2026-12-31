package com.promenar.infinity.ui.media

import com.promenar.infinity.desktop.nativebridge.MacAudioPlaybackBridge
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.sync.withPermit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.recording.DesktopAudioPlaybackPlayer
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_action_exit_fullscreen
import com.promenar.infinity.resources.media_action_fullscreen
import com.promenar.infinity.resources.media_action_open_with
import com.promenar.infinity.resources.media_action_pause
import com.promenar.infinity.resources.media_action_play
import com.promenar.infinity.resources.media_playback_progress
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.UnsupportedAudioFileException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive as coroutineIsActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Stable
actual class MediaPlayerSession internal constructor(
    internal val available: MediaResolution.Available,
    private val coordinator: MediaPlaybackCoordinator,
) {
    actual val id: String = UUID.randomUUID().toString()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioPlayer = DesktopAudioPlaybackPlayer()
    private var opened = false
    private var released = false
    private var transcodedWav: File? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    private var _isActive by mutableStateOf(false)
    actual val isActive: Boolean get() = _isActive
    internal var playing: Boolean by mutableStateOf(false)
        private set
    private var _currentPositionMs by mutableLongStateOf(0L)
    actual val currentPositionMs: Long get() = _currentPositionMs
    private var _durationMs by mutableLongStateOf(available.ref.durationMs?.takeIf { it > 0L } ?: 0L)
    actual val durationMs: Long get() = _durationMs
    private var _playWhenReady by mutableStateOf(false)
    actual val playWhenReady: Boolean get() = _playWhenReady
    private var _hasError by mutableStateOf(false)
    actual val hasError: Boolean get() = _hasError

    actual fun play(startPositionMs: Long) {
        if (released) return
        if (available.ref.kind == MediaKind.VIDEO) {
            val file = (available.source as? MediaSource.LocalFile)?.file
            if (file == null || !openDesktopFileExternally(file)) {
                _hasError = true
            }
            return
        }
        _hasError = false
        _playWhenReady = true
        if (opened) {
            startOpenedAudio(startPositionMs)
            return
        }
        val previousLoad = loadJob
        previousLoad?.cancel()
        loadJob = scope.launch {
            previousLoad?.join()
            if (released) return@launch
            if (opened) {
                if (_playWhenReady) {
                    startOpenedAudio(startPositionMs)
                }
                return@launch
            }
            val pendingPrepared = AtomicReference<PreparedAudioFile?>(null)
            try {
                val preparedFile = withContext(Dispatchers.IO) {
                    openDesktopAudio(available, audioPlayer, pendingPrepared)
                }
                if (released) {
                    pendingPrepared.set(null)
                    runCatching { audioPlayer.close() }
                    cleanupTranscoded(preparedFile)
                    return@launch
                }
                pendingPrepared.set(null)
                if (preparedFile.temporary) {
                    transcodedWav?.delete()
                    transcodedWav = preparedFile.file
                }
                opened = true
                _isActive = true
                val realDuration = audioPlayer.durationMs()
                if (realDuration > 0L) _durationMs = realDuration
                coordinator.register(id) { pause() }
                if (_playWhenReady) {
                    startOpenedAudio(startPositionMs)
                }
            } catch (cancelled: CancellationException) {
                pendingPrepared.getAndSet(null)?.let { leftover ->
                    runCatching { audioPlayer.close() }
                    cleanupTranscoded(leftover)
                }
                throw cancelled
            } catch (_: Throwable) {
                pendingPrepared.getAndSet(null)?.let { leftover ->
                    runCatching { audioPlayer.close() }
                    cleanupTranscoded(leftover)
                }
                _hasError = true
                playing = false
                _playWhenReady = false
                coordinator.onStopped(id)
            }
        }
    }

    private fun startOpenedAudio(startPositionMs: Long) {
        val total = audioPlayer.durationMs().takeIf { it > 0L } ?: _durationMs
        if (total > 0L) _durationMs = total
        val playerPos = audioPlayer.currentPositionMs().coerceAtLeast(0L)
        val target = when {
            startPositionMs > 0L && !isNearEnd(startPositionMs, total) -> startPositionMs
            isNearEnd(playerPos, total) || isNearEnd(_currentPositionMs, total) -> 0L
            else -> playerPos
        }
        audioPlayer.seekTo(target)
        audioPlayer.play()
        _currentPositionMs = target
        playing = true
        _playWhenReady = true
        _isActive = true
        coordinator.onStarted(id)
        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            val startedAtNs = System.nanoTime()
            var observedRunning = false
            while (coroutineIsActive && playing && !released) {
                // CoreAudio 的 Clip.start() 异步拉起，先等待首拍并留出启动宽限期再判停。
                delay(TICK_INTERVAL_MS)
                if (!playing || released) break
                val pos = audioPlayer.currentPositionMs()
                val total = audioPlayer.durationMs()
                if (total > 0L) _durationMs = total
                if (audioPlayer.isPlaying()) {
                    observedRunning = true
                    _currentPositionMs = pos
                } else {
                    val reachedEnd = isNearEnd(pos, total)
                    val graceExpired = System.nanoTime() - startedAtNs >= STARTUP_GRACE_NS
                    if (observedRunning || reachedEnd || graceExpired) {
                        // 到达末尾、被底层暂停或启动宽限期耗尽时同步停止状态。
                        _currentPositionMs = if (reachedEnd && total > 0L) total else pos
                        playing = false
                        _playWhenReady = false
                        coordinator.onStopped(id)
                        break
                    }
                    _currentPositionMs = pos
                }
            }
        }
    }

    actual fun pause() {
        _playWhenReady = false
        tickerJob?.cancel()
        tickerJob = null
        if (opened) {
            audioPlayer.pause()
            _currentPositionMs = audioPlayer.currentPositionMs()
        }
        if (playing) {
            playing = false
            coordinator.onStopped(id)
        }
    }

    actual fun seekTo(positionMs: Long) {
        val clamped = if (_durationMs > 0L) positionMs.coerceIn(0L, _durationMs) else positionMs.coerceAtLeast(0L)
        _currentPositionMs = clamped
        if (opened) {
            audioPlayer.seekTo(clamped)
        }
    }

    actual fun resetIfEnded() {
        if (opened && (isNearEnd(_currentPositionMs, _durationMs) || isNearEnd(audioPlayer.currentPositionMs(), _durationMs))) {
            audioPlayer.seekTo(0L)
            _currentPositionMs = 0L
        }
    }

    actual fun retry() {
        _hasError = false
        opened = false
        tickerJob?.cancel()
        tickerJob = null
        playing = false
        audioPlayer.close()
        play(_currentPositionMs)
    }

    actual fun release() {
        if (released) return
        released = true
        loadJob?.cancel()
        tickerJob?.cancel()
        coordinator.unregister(id)
        runCatching { audioPlayer.close() }
        transcodedWav?.let { runCatching { it.delete() } }
        transcodedWav = null
        playing = false
        _playWhenReady = false
        _isActive = false
        scope.cancel()
    }

    private fun cleanupTranscoded(prepared: PreparedAudioFile) {
        if (prepared.temporary) runCatching { prepared.file.delete() }
    }
}

private data class PreparedAudioFile(val file: File, val temporary: Boolean)

private const val TICK_INTERVAL_MS = 150L
private const val STARTUP_GRACE_NS = 450_000_000L
private const val END_OF_TRACK_TOLERANCE_MS = 50L
private const val TRANSCODE_POLL_MS = 50L
private val TRANSCODE_TIMEOUT_NS = TimeUnit.SECONDS.toNanos(20L)
private val DIRECT_PCM_BIT_DEPTHS = setOf(8, 16)

private fun isNearEnd(positionMs: Long, totalMs: Long): Boolean =
    totalMs > 0L && positionMs >= (totalMs - END_OF_TRACK_TOLERANCE_MS).coerceAtLeast(1L)

private fun isDirectlyPlayablePcm(source: File): Boolean = try {
    AudioSystem.getAudioInputStream(source).use { stream ->
        val format = stream.format
        format.encoding == AudioFormat.Encoding.PCM_SIGNED &&
            format.sampleSizeInBits in DIRECT_PCM_BIT_DEPTHS
    }
} catch (_: UnsupportedAudioFileException) {
    false
} catch (_: IOException) {
    false
}

/**
 * 打开桌面可播放音频：仅 8/16-bit PCM_SIGNED 尝试直开，直开失败或为 24-bit/Float/压缩格式时
 * 自动回退 macOS 系统 afconvert 转码为 16-bit 44.1kHz PCM WAV。
 */
private suspend fun openDesktopAudio(
    available: MediaResolution.Available,
    audioPlayer: DesktopAudioPlaybackPlayer,
    pendingPrepared: AtomicReference<PreparedAudioFile?>,
): PreparedAudioFile {
    val source = (available.source as? MediaSource.LocalFile)?.file
        ?: throw IOException("桌面播放仅支持本地文件")
    if (!source.isFile) throw IOException("音频文件不存在")
    currentCoroutineContext().ensureActive()

    if (isDirectlyPlayablePcm(source)) {
        try {
            audioPlayer.open(source)
            val direct = PreparedAudioFile(source, temporary = false)
            pendingPrepared.set(direct)
            currentCoroutineContext().ensureActive()
            return direct
        } catch (cancelled: CancellationException) {
            pendingPrepared.getAndSet(null)?.let { runCatching { audioPlayer.close() } }
            throw cancelled
        } catch (directFailure: Throwable) {
            // 部分采样率、声道或设备约束仍可能导致 Clip.open 失败；回退标准 16-bit PCM WAV 重试。
            val transcoded = try {
                transcodeToDesktopWav(source)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (transcodeFailure: Throwable) {
                directFailure.addSuppressed(transcodeFailure)
                throw directFailure
            }
            return openTranscodedAudio(transcoded, audioPlayer, pendingPrepared)
        }
    }

    val transcoded = transcodeToDesktopWav(source)
    return openTranscodedAudio(transcoded, audioPlayer, pendingPrepared)
}

private suspend fun openTranscodedAudio(
    transcoded: PreparedAudioFile,
    audioPlayer: DesktopAudioPlaybackPlayer,
    pendingPrepared: AtomicReference<PreparedAudioFile?>,
): PreparedAudioFile {
    try {
        currentCoroutineContext().ensureActive()
        audioPlayer.open(transcoded.file)
        pendingPrepared.set(transcoded)
        currentCoroutineContext().ensureActive()
        return transcoded
    } catch (failure: Throwable) {
        pendingPrepared.set(null)
        runCatching { audioPlayer.close() }
        runCatching { transcoded.file.delete() }
        throw failure
    }
}

/** 通过 macOS 系统 afconvert 转码为临时 16-bit PCM WAV；丢弃子进程输出并响应协程取消。 */
private suspend fun transcodeToDesktopWav(source: File): PreparedAudioFile {
    val afconvert = File("/usr/bin/afconvert")
    if (!afconvert.canExecute()) {
        throw IOException("当前音频格式需要系统转码器支持")
    }
    currentCoroutineContext().ensureActive()
    val tempWav = File.createTempFile("infinity-audio-", ".wav")
    var process: Process? = null
    try {
        process = ProcessBuilder(
            afconvert.path,
            "-f", "WAVE",
            "-d", "LEI16@44100",
            source.absolutePath,
            tempWav.absolutePath,
        )
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        val deadlineNs = System.nanoTime() + TRANSCODE_TIMEOUT_NS
        while (!process.waitFor(TRANSCODE_POLL_MS, TimeUnit.MILLISECONDS)) {
            currentCoroutineContext().ensureActive()
            if (System.nanoTime() >= deadlineNs) {
                throw IOException("音频转码超时")
            }
        }
        currentCoroutineContext().ensureActive()
        if (process.exitValue() != 0 || tempWav.length() <= 0L) {
            throw IOException("音频转码失败")
        }
        return PreparedAudioFile(tempWav, temporary = true)
    } catch (failure: Throwable) {
        process?.let { active ->
            if (active.isAlive) {
                runCatching { active.destroyForcibly() }
            }
        }
        runCatching { tempWav.delete() }
        throw failure
    }
}

@Composable
actual fun rememberMediaPlayerSession(
    available: MediaResolution.Available,
    coordinator: MediaPlaybackCoordinator,
): MediaPlayerSession {
    val session = remember(available.ref.path, available.source, coordinator) {
        MediaPlayerSession(available, coordinator)
    }
    DisposableEffect(session) {
        onDispose { session.release() }
    }
    return session
}

@Composable
internal actual fun VideoSurface(session: MediaPlayerSession, modifier: Modifier) {
    val localFile = (session.available.source as? MediaSource.LocalFile)?.file
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = MaterialTheme.infinityDomainColors.overlayContent.copy(alpha = 0.8f),
                modifier = Modifier.size(44.dp),
            )
            if (localFile != null) {
                InfinityPillButton(
                    text = stringResource(Res.string.media_action_open_with),
                    onClick = { openDesktopFileExternally(localFile) },
                    icon = Icons.Rounded.OpenInNew,
                )
            }
        }
    }
}

@Composable
internal actual fun rememberPlayerIsPlaying(session: MediaPlayerSession): Boolean = session.playing

@Composable
internal actual fun MediaPositionText(session: MediaPlayerSession, modifier: Modifier) {
    val position = formatMediaDuration(session.currentPositionMs) ?: "00:00"
    val duration = formatMediaDuration(session.durationMs.takeIf { it > 0L }) ?: "--:--"
    Text(
        text = "$position / $duration",
        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = LocalContentColor.current,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

@Composable
internal actual fun MediaProgressSlider(
    session: MediaPlayerSession,
    modifier: Modifier,
    colors: SliderColors?,
) {
    FilmTimeline(
        position = session.currentPositionMs,
        duration = session.durationMs,
        onSeek = session::seekTo,
        modifier = modifier,
        accent = colors?.activeTrackColor ?: MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal actual fun MediaPlaybackControls(
    session: MediaPlayerSession,
    modifier: Modifier,
    onFullscreen: (() -> Unit)?,
    fullscreen: Boolean,
    showMute: Boolean,
    compactOverlay: Boolean,
) {
    val progressLabel = stringResource(Res.string.media_playback_progress)
    val playing = rememberPlayerIsPlaying(session)
    val togglePlay: () -> Unit = { if (playing) session.pause() else session.play(session.currentPositionMs) }
    val playIcon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
    val playDescription = stringResource(if (playing) Res.string.media_action_pause else Res.string.media_action_play)
    if (compactOverlay) {
        val overlayColor = MaterialTheme.infinityDomainColors.overlayContent
        val sliderColors = SliderDefaults.colors(
            thumbColor = overlayColor,
            activeTrackColor = overlayColor,
            inactiveTrackColor = overlayColor.copy(alpha = 0.32f),
        )
        CompositionLocalProvider(LocalContentColor provides overlayColor) {
            BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
                if (useSingleRowCompactOverlayControls(maxWidth.value)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        InfinityIconButton(
                            icon = playIcon,
                            contentDescription = playDescription,
                            onClick = togglePlay,
                            tint = overlayColor,
                        )
                        MediaProgressSlider(
                            session = session,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .semantics { contentDescription = progressLabel },
                            colors = sliderColors,
                        )
                        MediaPositionText(session = session)
                        if (onFullscreen != null) {
                            InfinityIconButton(
                                icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(
                                    if (fullscreen) Res.string.media_action_exit_fullscreen else Res.string.media_action_fullscreen,
                                ),
                                onClick = onFullscreen,
                                tint = overlayColor,
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MediaProgressSlider(
                            session = session,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .semantics { contentDescription = progressLabel },
                            colors = sliderColors,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            InfinityIconButton(
                                icon = playIcon,
                                contentDescription = playDescription,
                                onClick = togglePlay,
                                tint = overlayColor,
                            )
                            MediaPositionText(session = session, modifier = Modifier.weight(1f))
                            if (onFullscreen != null) {
                                InfinityIconButton(
                                    icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = stringResource(
                                        if (fullscreen) Res.string.media_action_exit_fullscreen else Res.string.media_action_fullscreen,
                                    ),
                                    onClick = onFullscreen,
                                    tint = overlayColor,
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        MediaProgressSlider(
            session = session,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .semantics { contentDescription = progressLabel },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InfinityIconButton(
                icon = playIcon,
                contentDescription = playDescription,
                onClick = togglePlay,
                tint = LocalContentColor.current,
            )
            MediaPositionText(session = session, modifier = Modifier.weight(1f))
            if (onFullscreen != null) {
                InfinityIconButton(
                    icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = stringResource(
                        if (fullscreen) Res.string.media_action_exit_fullscreen else Res.string.media_action_fullscreen,
                    ),
                    onClick = onFullscreen,
                    tint = LocalContentColor.current,
                )
            }
        }
    }
}

@Composable
internal actual fun rememberFilmFrames(available: MediaResolution.Available): List<androidx.compose.ui.graphics.ImageBitmap> {
    val file = (available.source as? MediaSource.LocalFile)?.file ?: return emptyList()
    val visible = com.promenar.infinity.ui.sync.LocalWorkspaceVisible.current && !androidx.compose.ui.platform.LocalInspectionMode.current
    var frames by remember(available) { mutableStateOf<List<androidx.compose.ui.graphics.ImageBitmap>?>(null) }
    androidx.compose.runtime.LaunchedEffect(available, visible) {
        if (!visible || frames != null) return@LaunchedEffect
        delay(220)
        frames = try {
            filmDecodeGate.withPermit {
                withContext(Dispatchers.IO) {
                    MacAudioPlaybackBridge.filmFrames(file.absolutePath).orEmpty().map { jpeg ->
                        ensureActive()
                        org.jetbrains.skia.Image.makeFromEncoded(jpeg).use { it.toComposeImageBitmap() }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
    return frames.orEmpty()
}
