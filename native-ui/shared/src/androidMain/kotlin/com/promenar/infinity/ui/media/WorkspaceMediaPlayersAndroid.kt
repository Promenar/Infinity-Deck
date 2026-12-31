package com.promenar.infinity.ui.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.material3.buttons.MuteButton
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.indicator.PositionAndDurationText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_action_exit_fullscreen
import com.promenar.infinity.resources.media_action_fullscreen
import com.promenar.infinity.resources.media_playback_progress
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.UUID
import org.jetbrains.compose.resources.stringResource

/** 播放源：真实文件用文件 URI，SAF 来源的 content URI 直接交给播放器。 */
fun playbackUri(source: MediaSource): Uri = when (source) {
    is MediaSource.LocalFile -> Uri.fromFile(source.file)
    is MediaSource.ContentUri -> Uri.parse(source.uri)
}

@Stable
actual class MediaPlayerSession internal constructor(
    private val context: Context,
    private val available: MediaResolution.Available,
    private val coordinator: MediaPlaybackCoordinator,
) {
    actual val id: String = UUID.randomUUID().toString()
    var player: ExoPlayer? by mutableStateOf(null)
        private set
    var error: PlaybackException? by mutableStateOf(null)
        private set

    actual val isActive: Boolean get() = player != null
    actual val currentPositionMs: Long get() = player?.currentPosition ?: 0L
    actual val durationMs: Long get() = player?.duration?.takeIf { it > 0L } ?: 0L
    actual val playWhenReady: Boolean get() = player?.playWhenReady == true
    actual val hasError: Boolean get() = error != null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) coordinator.onStarted(id) else coordinator.onStopped(id)
        }

        override fun onPlayerError(playbackError: PlaybackException) {
            error = playbackError
            coordinator.onStopped(id)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) error = null
        }
    }

    private fun ensurePlayer(startPositionMs: Long): ExoPlayer = player ?: ExoPlayer.Builder(context)
        .build()
        .also { created ->
            created.setAudioAttributes(AudioAttributes.DEFAULT, true)
            created.setHandleAudioBecomingNoisy(true)
            created.addListener(listener)
            created.setMediaItem(MediaItem.fromUri(playbackUri(available.source)), startPositionMs.coerceAtLeast(0))
            created.prepare()
            coordinator.register(id) { created.pause() }
            player = created
        }

    actual fun play(startPositionMs: Long) {
        val current = ensurePlayer(startPositionMs)
        if (error != null) {
            retry()
        } else {
            if (current.playbackState == Player.STATE_ENDED) {
                current.seekTo(0L)
            }
            current.play()
        }
    }

    actual fun pause() {
        player?.pause()
    }

    actual fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0L))
    }

    actual fun resetIfEnded() {
        val current = player ?: return
        if (current.playbackState == Player.STATE_ENDED) current.seekTo(0L)
    }

    actual fun retry() {
        val current = player ?: return play()
        error = null
        current.prepare()
        current.play()
    }

    actual fun release() {
        coordinator.unregister(id)
        player?.let { current ->
            current.removeListener(listener)
            current.release()
        }
        player = null
    }
}

@Composable
actual fun rememberMediaPlayerSession(
    available: MediaResolution.Available,
    coordinator: MediaPlaybackCoordinator,
): MediaPlayerSession {
    val context = LocalContext.current.applicationContext
    // 按路径与来源记住：复核解析得到的新对象不应中断正在进行的播放。
    val session = remember(available.ref.path, available.source, coordinator) {
        MediaPlayerSession(context, available, coordinator)
    }
    DisposableEffect(session) {
        onDispose { session.release() }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, session) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) session.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return session
}

@Composable
internal actual fun VideoSurface(session: MediaPlayerSession, modifier: Modifier) {
    val active = session.player
    if (active != null) VideoSurface(active, modifier)
}

@Composable
internal actual fun rememberPlayerIsPlaying(session: MediaPlayerSession): Boolean =
    rememberPlayerIsPlaying(session.player)

@Composable
internal actual fun MediaPositionText(session: MediaPlayerSession, modifier: Modifier) {
    val active = session.player
    if (active != null) MediaPositionText(active, modifier)
}

@Composable
internal actual fun MediaProgressSlider(
    session: MediaPlayerSession,
    modifier: Modifier,
    colors: SliderColors?,
) {
    val active = session.player ?: return
    MediaProgressSlider(
        player = active,
        modifier = modifier,
        colors = colors ?: SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
        ),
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
    val active = session.player ?: return
    MediaPlaybackControls(
        player = active,
        modifier = modifier,
        onFullscreen = onFullscreen,
        fullscreen = fullscreen,
        showMute = showMute,
        compactOverlay = compactOverlay,
    )
}

/** 视频画面：Media3 ContentFrame 负责 Surface 绑定与宽高比。 */
@OptIn(UnstableApi::class)
@Composable
internal fun VideoSurface(player: Player, modifier: Modifier = Modifier) {
    ContentFrame(player = player, modifier = modifier, contentScale = ContentScale.Fit)
}

@OptIn(UnstableApi::class, ExperimentalApi::class)
@Composable
internal fun MediaPlayPauseButton(player: Player, modifier: Modifier = Modifier) {
    PlayPauseButton(player = player, modifier = modifier)
}

/** 响应式观察播放器是否处于播放态，供内联圆形播放/暂停按钮做无跳变图标切换。 */
@Composable
internal fun rememberPlayerIsPlaying(player: Player?): Boolean {
    var playing by remember(player) { mutableStateOf(player?.isPlaying == true) }
    DisposableEffect(player) {
        if (player == null) {
            playing = false
            return@DisposableEffect onDispose {}
        }
        playing = player.isPlaying
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                    playing = false
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return playing
}

@OptIn(UnstableApi::class, ExperimentalApi::class)
@Composable
internal fun MediaPositionText(player: Player, modifier: Modifier = Modifier) {
    PositionAndDurationText(player = player, modifier = modifier)
}

@OptIn(UnstableApi::class, ExperimentalApi::class)
@Composable
internal fun MediaProgressSlider(
    player: Player,
    modifier: Modifier = Modifier,
    colors: SliderColors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
    ),
) {
    var duration by remember(player) { mutableLongStateOf(player.duration.coerceAtLeast(0)) }
    var position by remember(player) { mutableLongStateOf(player.currentPosition) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                duration = player.duration.coerceAtLeast(0)
                position = player.currentPosition
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val playing = rememberPlayerIsPlaying(player)
    val visible = LocalWorkspaceVisible.current
    LaunchedEffect(player, playing, visible) {
        if (!visible) return@LaunchedEffect
        do {
            position = player.currentPosition
            if (!playing) break
            delay(100)
        } while (true)
    }
    FilmTimeline(position, duration, { player.seekTo(it) }, modifier, colors.activeTrackColor)
}

/** 进度条与控制行：播放/暂停、时间、静音与全屏切换均使用 Media3 Material3 组件。 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
@Composable
internal fun MediaPlaybackControls(
    player: Player,
    modifier: Modifier = Modifier,
    onFullscreen: (() -> Unit)? = null,
    fullscreen: Boolean = false,
    showMute: Boolean = true,
    compactOverlay: Boolean = false,
) {
    val progressLabel = stringResource(Res.string.media_playback_progress)
    if (compactOverlay || fullscreen) {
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
                        PlayPauseButton(player = player)
                        MediaProgressSlider(
                            player = player,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .semantics { contentDescription = progressLabel },
                            colors = sliderColors,
                        )
                        PositionAndDurationText(player = player)
                        if (showMute) MuteButton(player = player)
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
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MediaProgressSlider(
                            player = player,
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
                            PlayPauseButton(player = player)
                            PositionAndDurationText(
                                player = player,
                                modifier = Modifier.weight(1f),
                            )
                            if (showMute) MuteButton(player = player)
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
            }
        }
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        MediaProgressSlider(
            player = player,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .semantics { contentDescription = progressLabel },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PlayPauseButton(player = player)
            PositionAndDurationText(
                player = player,
                modifier = Modifier.weight(1f),
            )
            if (showMute) MuteButton(player = player)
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
