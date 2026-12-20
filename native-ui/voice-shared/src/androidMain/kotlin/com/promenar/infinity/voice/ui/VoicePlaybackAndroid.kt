package com.promenar.infinity.voice.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.recording.RecordingPlaybackPlayer
import com.promenar.infinity.recording.RecordingStopLifecycleEffect
import com.promenar.infinity.recording.RecordingUiPlayback

/**
 * Android 端录音回放便捷工厂：基于 `:feature-recording-ui` 的 [RecordingPlaybackPlayer]，
 * 在宿主生命周期停止或退出组合时自动释放底层播放器句柄。
 */
@Composable
public fun rememberAndroidVoicePlayback(): RecordingUiPlayback {
    val appContext = LocalContext.current.applicationContext
    val playback = remember(appContext) { RecordingPlaybackPlayer(appContext) }
    RecordingStopLifecycleEffect { playback.release() }
    DisposableEffect(playback) {
        onDispose { playback.release() }
    }
    return playback
}

@Composable
internal actual fun rememberFallbackVoicePlatformUiActions(dialogTitle: String): PlatformUiActions =
    LocalPlatformUiActions.current
