package com.promenar.infinity.ui.media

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
import androidx.compose.material3.Slider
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
import javax.sound.sampled.UnsupportedAudioFileException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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
        loadJob?.cancel()
        loadJob = scope.launch {
            try {
                val preparedFile = withContext(Dispatchers.IO) { prepareDesktopPlayableWav(available) }
                if (released) {
                    cleanupTranscoded(preparedFile)
                    return@launch
                }
                withContext(Dispatchers.IO) { audioPlayer.open(preparedFile.file) }
                if (released) {
                    audioPlayer.close()
                    cleanupTranscoded(preparedFile)
                    return@launch
                }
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
                throw cancelled
            } catch (_: Throwable) {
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
        val target = when {
            startPositionMs > 0L && (total <= 0L || startPositionMs < total) -> startPositionMs
            total > 0L && audioPlayer.currentPositionMs() >= total -> 0L
            else -> audioPlayer.currentPositionMs().coerceAtLeast(0L)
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
            while (coroutineIsActive && playing && !released) {
                val pos = audioPlayer.currentPositionMs()
                val total = audioPlayer.durationMs()
                if (total > 0L) _durationMs = total
                _currentPositionMs = pos
                if (!audioPlayer.isPlaying()) {
                    // 到达末尾或被底层暂停时同步状态。
                    if (total > 0L && pos >= total - 50L) {
                        _currentPositionMs = total
                    }
                    playing = false
                    _playWhenReady = false
                    coordinator.onStopped(id)
                    break
                }
                delay(150L)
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
        if (opened && _durationMs > 0L && _currentPositionMs >= _durationMs) {
            audioPlayer.seekTo(0L)
            _currentPositionMs = 0L
        }
    }

    actual fun retry() {
        _hasError = false
        opened = false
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

/** 优先直接以 javax.sound.sampled 打开 PCM WAV/AIFF/AU；遇压缩格式（MP3/M4A/AAC/FLAC 等）时通过 macOS 系统 afconvert 转码为临时 WAV。 */
private fun prepareDesktopPlayableWav(available: MediaResolution.Available): PreparedAudioFile {
    val source = (available.source as? MediaSource.LocalFile)?.file
        ?: throw IOException("桌面播放仅支持本地文件")
    if (!source.isFile) throw IOException("音频文件不存在")
    val directReadable = try {
        javax.sound.sampled.AudioSystem.getAudioInputStream(source).use { true }
    } catch (_: UnsupportedAudioFileException) {
        false
    }
    if (directReadable) return PreparedAudioFile(source, temporary = false)

    val afconvert = File("/usr/bin/afconvert")
    if (!afconvert.canExecute()) {
        throw IOException("当前音频格式需要系统转码器支持")
    }
    val tempWav = File.createTempFile("infinity-audio-", ".wav")
    try {
        val process = ProcessBuilder(
            afconvert.path,
            "-f", "WAVE",
            "-d", "LEI16@44100",
            source.absolutePath,
            tempWav.absolutePath,
        ).redirectErrorStream(true).start()
        val finished = process.waitFor(20, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            throw IOException("音频转码超时")
        }
        if (process.exitValue() != 0 || tempWav.length() <= 0L) {
            throw IOException("音频转码失败")
        }
        return PreparedAudioFile(tempWav, temporary = true)
    } catch (failure: Throwable) {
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
    val total = session.durationMs
    var scrubbing by remember(session) { mutableStateOf(false) }
    var scrubFraction by remember(session) { mutableStateOf(0f) }
    val fraction = if (scrubbing) {
        scrubFraction
    } else if (total > 0L) {
        (session.currentPositionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val resolvedColors = colors ?: SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
    )
    Slider(
        value = fraction,
        onValueChange = { next ->
            if (total > 0L) {
                scrubbing = true
                scrubFraction = next.coerceIn(0f, 1f)
            }
        },
        onValueChangeFinished = {
            if (scrubbing && total > 0L) {
                session.seekTo((scrubFraction * total).toLong())
            }
            scrubbing = false
        },
        enabled = total > 0L,
        colors = resolvedColors,
        modifier = modifier,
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
