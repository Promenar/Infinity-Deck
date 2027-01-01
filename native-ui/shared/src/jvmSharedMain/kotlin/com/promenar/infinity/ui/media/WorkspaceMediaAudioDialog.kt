package com.promenar.infinity.ui.media

import com.promenar.infinity.ui.common.rememberChildNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_action_pause
import com.promenar.infinity.resources.media_action_play
import com.promenar.infinity.ui.common.FullscreenHeader
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.promenar.infinity.ui.common.ImmersiveSystemBars
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.fullscreenBodyInsets
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.stringResource

// 只在系统保存状态时读取播放头，暂停后拖动也能恢复，无需空转轮询。
@Composable
internal fun rememberMediaPosition(session: MediaPlayerSession, path: String): MutableLongState {
    val saver = remember(session) {
        Saver<MutableLongState, Long>(
            save = { if (session.isActive) session.currentPositionMs.coerceAtLeast(0L) else it.longValue },
            restore = { mutableLongStateOf(it) },
        )
    }
    return rememberSaveable(path, saver = saver) { mutableLongStateOf(0L) }
}

@Composable
internal fun rememberMediaIntent(session: MediaPlayerSession, path: String): MutableState<Boolean> {
    val saver = remember(session) {
        Saver<MutableState<Boolean>, Boolean>(
            save = { if (session.isActive) session.playWhenReady else it.value },
            restore = { mutableStateOf(it) },
        )
    }
    return rememberSaveable(path, saver = saver) { mutableStateOf(true) }
}

@Composable
internal fun WorkspaceAudioFullscreen(available: MediaResolution.Available, onDismiss: () -> Unit) {
    val session = rememberMediaPlayerSession(available)
    val position by rememberMediaPosition(session, available.ref.path)
    val autoplay by rememberMediaIntent(session, available.ref.path)
    LaunchedEffect(session) {
        session.play(position)
        if (!autoplay) session.pause()
    }
    FilmAudioDialog(session, rememberFilmPeaks(available, session.durationMs), mediaDisplayName(available.ref.path), onDismiss) {
        WorkspaceFilmActions(available)
    }
}

@Composable
internal fun Modifier.filmPlaybackKeys(session: MediaPlayerSession): Modifier {
    val focus = remember(session) { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return focusRequester(focus).onKeyEvent {
        if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (it.key) {
            Key.Spacebar -> if (session.playWhenReady && (session.durationMs <= 0L ||
                    session.currentPositionMs < session.durationMs)) session.pause() else session.play(session.currentPositionMs)
            Key.DirectionLeft, Key.DirectionRight -> {
                if (session.durationMs <= 0L) return@onKeyEvent false
                val delta = if (it.key == Key.DirectionLeft) -5000L else 5000L
                session.seekTo((session.currentPositionMs + delta).coerceIn(0L, session.durationMs))
            }
            else -> return@onKeyEvent false
        }
        true
    }.focusable()
}

@Composable
internal fun FilmAudioDialog(
    session: MediaPlayerSession,
    levels: List<Float>,
    title: String,
    onDismiss: () -> Unit,
    actions: (@Composable () -> Unit)?,
) {
    val playing = rememberPlayerIsPlaying(session)
    val visible = LocalWorkspaceVisible.current
    LaunchedEffect(visible) { if (!visible) session.pause() }
    InfinityFullscreenDialog(onDismissRequest = onDismiss, systemBarColor = MaterialTheme.colorScheme.surface) {
        ImmersiveSystemBars()
        val notices = rememberChildNoticeController()
        val messenger = remember(notices) {
            MediaMessenger { message, error ->
                notices.show(
                    severity = if (error) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                    message = message,
                    source = InfinityNoticeSource.MEDIA,
                )
            }
        }
        CompositionLocalProvider(LocalInfinityNoticeController provides notices, LocalMediaMessenger provides messenger) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
                    .filmPlaybackKeys(session), horizontalAlignment = Alignment.CenterHorizontally) {
                    FullscreenHeader(onClose = onDismiss) {
                        Spacer(Modifier.weight(1f))
                        actions?.invoke()
                    }
                    Column(Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(14.dp))
                        if (session.hasError) {
                            MediaPlaybackError(session::retry)
                        } else if (session.isActive && levels.isNotEmpty()) {
                            CompositionLocalProvider(LocalFilmLevels provides levels, LocalFilmVoiceprint provides playing) {
                                MediaProgressSlider(session, Modifier.fillMaxWidth().heightIn(max = 170.dp))
                            }
                        } else {
                            Icon(Icons.Rounded.AudioFile, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(Modifier.widthIn(max = 820.dp).fillMaxWidth().fullscreenBodyInsets().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        InfinityIconButton(
                            icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (playing) Res.string.media_action_pause else Res.string.media_action_play),
                            variant = InfinityIconButtonVariant.Primary,
                            onClick = { if (playing) session.pause() else session.play(session.currentPositionMs) },
                        )
                        AnimatedVisibility(session.isActive, modifier = Modifier.weight(1f),
                            enter = fadeIn(tween(InfinityMotion.effectiveDurationShort)),
                            exit = fadeOut(tween(InfinityMotion.effectiveDurationShort))) {
                            MediaProgressSlider(session, Modifier.fillMaxWidth())
                        }
                        if (session.isActive) MediaPositionText(session, Modifier.widthIn(max = 145.dp))
                    }
                }
                InfinityNoticeHost(controller = notices, backdrop = null, respectStatusBarInset = true)
            }
        }
    }
}

internal val LocalFilmVoiceprint = compositionLocalOf<Boolean?> { null }
