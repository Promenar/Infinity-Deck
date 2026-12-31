package com.promenar.infinity.ui.media

import com.promenar.infinity.ui.common.fullscreenBodyInsets
import com.promenar.infinity.ui.common.mobileFullscreenExitPadding
import com.promenar.infinity.ui.common.FullscreenExitButton
import com.promenar.infinity.platform.LocalPlatformCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_action_close
import com.promenar.infinity.resources.media_action_retry
import com.promenar.infinity.resources.media_playback_error
import com.promenar.infinity.ui.common.ImmersiveSystemBars
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

/**
 * 一张卡片的播放会话：首次播放时才创建底层播放器，经 [MediaPlaybackCoordinator] 保证同一时刻只播一个；
 * 离开组合时释放。Android 端走 Media3 ExoPlayer，桌面端音频走本地音频引擎。
 */
@Stable
expect class MediaPlayerSession {
    val id: String
    val isActive: Boolean
    val currentPositionMs: Long
    val durationMs: Long
    val playWhenReady: Boolean
    val hasError: Boolean

    fun play(startPositionMs: Long = 0)
    fun pause()
    fun seekTo(positionMs: Long)
    fun resetIfEnded()
    fun retry()
    fun release()
}

/** 记住播放会话；离开组合时释放播放器，应用进入后台时暂停。 */
@Composable
expect fun rememberMediaPlayerSession(
    available: MediaResolution.Available,
    coordinator: MediaPlaybackCoordinator = MediaPlaybackCoordinator.Shared,
): MediaPlayerSession

/** 视频画面：Android 端使用 Media3 ContentFrame 绑定 Surface，桌面端展示预览与外部打开入口。 */
@Composable
internal expect fun VideoSurface(session: MediaPlayerSession, modifier: Modifier = Modifier)

/** 响应式观察播放会话是否处于播放态，供内联圆形播放/暂停按钮做无跳变图标切换。 */
@Composable
internal expect fun rememberPlayerIsPlaying(session: MediaPlayerSession): Boolean

@Composable
internal expect fun MediaPositionText(session: MediaPlayerSession, modifier: Modifier = Modifier)

@Composable
internal expect fun MediaProgressSlider(
    session: MediaPlayerSession,
    modifier: Modifier = Modifier,
    colors: SliderColors? = null,
)

/** 内联叠层播放器控件保持单行排布的最小宽度；窄分屏下进度条独立占满顶行，避免滑块被挤压。 */
internal val CompactOverlaySingleRowMinWidth = 460.dp

internal fun useSingleRowCompactOverlayControls(maxWidthDp: Float): Boolean =
    maxWidthDp >= CompactOverlaySingleRowMinWidth.value

/** 进度条与控制行：播放/暂停、时间、静音与全屏切换。 */
@Composable
internal expect fun MediaPlaybackControls(
    session: MediaPlayerSession,
    modifier: Modifier = Modifier,
    onFullscreen: (() -> Unit)? = null,
    fullscreen: Boolean = false,
    showMute: Boolean = true,
    compactOverlay: Boolean = false,
)

/** 播放出错：错误说明与重试。 */
@Composable
internal fun MediaPlaybackError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = LocalContentColor.current,
) {
    Column(
        modifier = modifier.padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(Res.string.media_playback_error),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
        InfinityRetryButton(onClick = onRetry, text = stringResource(Res.string.media_action_retry))
    }
}

/**
 * 独立全屏层：沿用传入的播放器，退出时保持进度；横竖屏均按画面宽高比居中显示，点按画面切换控件显隐。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FullscreenVideoDialog(
    session: MediaPlayerSession,
    onDismiss: () -> Unit,
) {
    InfinityFullscreenDialog(
        onDismissRequest = onDismiss,
        systemBarColor = MaterialTheme.colorScheme.scrim,
    ) {
        ImmersiveSystemBars()
        BackHandler(onBack = onDismiss)
        var controlsVisible by rememberSaveable { mutableStateOf(true) }
        val overlay = MaterialTheme.infinityDomainColors.overlayContent
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim)
                .filmPlaybackKeys(session)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = null,
                ) { controlsVisible = !controlsVisible },
            contentAlignment = Alignment.Center,
        ) {
            val active = session.isActive
            // 已播完时换到新画面层不会再渲染帧；回到开头以显示首帧，点播放即重播。
            LaunchedEffect(session, active) { if (active) session.resetIfEnded() }
            if (active) VideoSurface(session, Modifier.fillMaxSize())
            val hasError = session.hasError
            CompositionLocalProvider(LocalContentColor provides overlay) {
                AnimatedVisibility(
                    visible = hasError,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    MediaPlaybackError(onRetry = session::retry, contentColor = overlay)
                }
                AnimatedVisibility(
                    visible = controlsVisible || hasError,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)) +
                        slideInVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) { -it / 2 },
                    exit = fadeOut(tween(InfinityMotion.DurationShort)) +
                        slideOutVertically(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) { -it / 2 },
                    modifier = if (LocalPlatformCapabilities.current.isDesktop) {
                        Modifier.align(Alignment.TopEnd).padding(8.dp)
                    } else {
                        Modifier.align(Alignment.TopStart).mobileFullscreenExitPadding()
                    },
                ) {
                    FullscreenExitButton(
                        onClick = onDismiss,
                        contentDescription = stringResource(Res.string.media_action_close),
                    )
                }
                AnimatedVisibility(
                    visible = (controlsVisible || hasError) && active,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)) +
                        slideInVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) { it / 2 },
                    exit = fadeOut(tween(InfinityMotion.DurationShort)) +
                        slideOutVertically(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) { it / 2 },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    if (active) {
                        MediaPlaybackControls(
                            session = session,
                            modifier = Modifier
                                .widthIn(max = 820.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = .86f))))
                                .fullscreenBodyInsets()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            onFullscreen = onDismiss,
                            fullscreen = true,
                        )
                    }
                }
            }
        }
    }
}
