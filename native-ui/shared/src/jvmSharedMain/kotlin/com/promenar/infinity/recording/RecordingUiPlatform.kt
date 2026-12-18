package com.promenar.infinity.recording

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_asr_integrity
import com.promenar.infinity.resources.recording_asr_network
import com.promenar.infinity.resources.recording_asr_other
import com.promenar.infinity.resources.recording_asr_storage
import com.promenar.infinity.resources.recording_capture_failed
import com.promenar.infinity.resources.recording_export_failed
import com.promenar.infinity.resources.recording_hotword_invalid
import com.promenar.infinity.resources.recording_hotword_storage
import com.promenar.infinity.resources.recording_mode_raw
import com.promenar.infinity.resources.recording_organize_failed
import com.promenar.infinity.resources.recording_permission_denied
import com.promenar.infinity.resources.recording_play_failed
import com.promenar.infinity.resources.recording_publish_failed
import com.promenar.infinity.resources.recording_recognize_failed
import com.promenar.infinity.resources.recording_route_cloud
import com.promenar.infinity.resources.recording_route_consent
import com.promenar.infinity.resources.recording_route_local
import com.promenar.infinity.resources.recording_route_unavailable
import com.promenar.infinity.resources.recording_speaker_analysis_failed
import com.promenar.infinity.resources.recording_speaker_download_failed
import com.promenar.infinity.resources.recording_speaker_integrity
import com.promenar.infinity.resources.recording_speaker_network
import com.promenar.infinity.resources.recording_speaker_storage
import com.promenar.infinity.resources.recording_storage_failed
import java.io.File
import java.util.Locale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 仅由界面层上报的非后端消息枚举，统一映射为稳定的负整数消息码。 */
internal enum class RecordingUiMessage {
    PERMISSION_DENIED,
    PLAY_FAILED,
    MODE_RAW,
    ROUTE_UNAVAILABLE,
}

/** 跨端音频回放状态与控制端口，由各端播放器实现。 */
internal interface RecordingUiPlayback {
    val playing: Boolean
    var position: Float
    val playbackSpeed: Float get() = 1.0f
    fun refreshPosition()
    fun play(file: File, timeMs: Long, onError: () -> Unit): Boolean
    fun pause()
    fun release()
    fun setPlaybackSpeed(speed: Float) = Unit
}

internal fun recordingMessageResource(code: Int): StringResource? =
    when (RecordingMessage.entries.firstOrNull { it.code == code }) {
        RecordingMessage.ASR_INTEGRITY -> Res.string.recording_asr_integrity
        RecordingMessage.ASR_NETWORK -> Res.string.recording_asr_network
        RecordingMessage.ASR_OTHER -> Res.string.recording_asr_other
        RecordingMessage.ASR_STORAGE -> Res.string.recording_asr_storage
        RecordingMessage.CAPTURE_FAILED -> Res.string.recording_capture_failed
        RecordingMessage.EXPORT_FAILED -> Res.string.recording_export_failed
        RecordingMessage.HOTWORD_INVALID -> Res.string.recording_hotword_invalid
        RecordingMessage.HOTWORD_STORAGE -> Res.string.recording_hotword_storage
        RecordingMessage.ORGANIZE_FAILED -> Res.string.recording_organize_failed
        RecordingMessage.PUBLISH_FAILED -> Res.string.recording_publish_failed
        RecordingMessage.RECOGNIZE_FAILED -> Res.string.recording_recognize_failed
        RecordingMessage.SPEAKER_ANALYSIS_FAILED -> Res.string.recording_speaker_analysis_failed
        RecordingMessage.SPEAKER_DOWNLOAD_FAILED -> Res.string.recording_speaker_download_failed
        RecordingMessage.SPEAKER_INTEGRITY -> Res.string.recording_speaker_integrity
        RecordingMessage.SPEAKER_NETWORK -> Res.string.recording_speaker_network
        RecordingMessage.SPEAKER_STORAGE -> Res.string.recording_speaker_storage
        RecordingMessage.STORAGE_FAILED -> Res.string.recording_storage_failed
        null -> null
    }

internal fun recordingRouteLabel(route: RecordingRoute): StringResource = when (route) {
    RecordingRoute.Cloud -> Res.string.recording_route_cloud
    RecordingRoute.Consent -> Res.string.recording_route_consent
    RecordingRoute.Local -> Res.string.recording_route_local
    RecordingRoute.Raw -> Res.string.recording_mode_raw
    RecordingRoute.Unavailable -> Res.string.recording_route_unavailable
}

internal fun recordingUiMessageCode(message: RecordingUiMessage): Int = -(message.ordinal + 101)

internal fun recordingUiMessageResource(code: Int): StringResource? =
    when (RecordingUiMessage.entries.firstOrNull { recordingUiMessageCode(it) == code }) {
        RecordingUiMessage.PERMISSION_DENIED -> Res.string.recording_permission_denied
        RecordingUiMessage.PLAY_FAILED -> Res.string.recording_play_failed
        RecordingUiMessage.MODE_RAW -> Res.string.recording_mode_raw
        RecordingUiMessage.ROUTE_UNAVAILABLE -> Res.string.recording_route_unavailable
        null -> null
    }

/** 允许特定平台覆盖系统权限引导文案（例如 macOS 隐私设置路径），默认返回 null 走共享资源。 */
@Composable
internal expect fun recordingPlatformMessageTextOverride(code: Int): String?

@Composable
internal fun recordingMessageText(code: Int): String {
    recordingPlatformMessageTextOverride(code)?.let { return it }
    val resource = recordingUiMessageResource(code)
        ?: recordingMessageResource(code)
        ?: Res.string.recording_capture_failed
    return stringResource(resource)
}

@Composable
internal expect fun rememberRecordingLocale(): Locale

@Composable
internal expect fun formatRecordingShortFileSize(bytes: Long): String

@Composable
internal expect fun rememberMicrophonePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit

/** 平台本地文档选择器：读取选中的文本或文档文件（.txt/.md/.csv/.docx/.pdf 等）并返回文件名与正文。 */
@Composable
internal expect fun rememberHotwordFilePicker(
    onReadFile: suspend (File) -> String,
    onPicked: (sourceLabel: String, text: String) -> Unit,
    onError: () -> Unit,
): () -> Unit

internal expect suspend fun captureRecordingVoiceprint(
    durationSeconds: Int,
    onProgress: suspend (Int, Float) -> Unit,
): FloatArray

/** 在宿主进入 ON_STOP 时触发清理回调（兼容 Android 与 Desktop Lifecycle）。 */
@Composable
internal fun RecordingStopLifecycleEffect(onStop: () -> Unit) {
    val currentOnStop by rememberUpdatedState(onStop)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                currentOnStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}
