package com.promenar.infinity.recording

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.desktop.nativebridge.MacMicrophoneAuthStatus
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.platform.rememberPlatformDisplayLocale
import com.promenar.infinity.recording.contracts.RecordingBrandConfig
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun recordingPlatformMessageTextOverride(code: Int): String? {
    val isZh = rememberRecordingLocale().language.equals("zh", ignoreCase = true)
    val brandConfig = LocalRecordingUiHostConfig.current.brandConfig
    return recordingDesktopPermissionMessage(code, isZh, brandConfig)
}

fun recordingDesktopPermissionMessage(
    code: Int,
    isZh: Boolean,
    brandConfig: RecordingBrandConfig = RecordingBrandConfig(),
): String? {
    return when (code) {
        recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED) -> if (isZh) {
            "未获得麦克风权限，请前往「系统设置 → 隐私与安全性 → 麦克风」允许 ${brandConfig.displayName} 访问麦克风后重试。"
        } else {
            "Microphone permission is required. Open System Settings → Privacy & Security → Microphone and allow ${brandConfig.displayName}."
        }
        RecordingMessage.CAPTURE_FAILED.code -> if (isZh) {
            "录音采集失败，请检查麦克风输入，并前往「系统设置 → 隐私与安全性 → 麦克风」确认已授权 ${brandConfig.displayName} 访问麦克风。"
        } else {
            "Couldn't start recording. Check your microphone and allow ${brandConfig.displayName} in System Settings → Privacy & Security → Microphone."
        }
        else -> null
    }
}

@Composable
actual fun rememberRecordingLocale(): Locale = rememberPlatformDisplayLocale()

@Composable
actual fun formatRecordingShortFileSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)

@Composable
actual fun rememberMicrophonePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestOnResult by rememberUpdatedState(onResult)
    return remember(scope) {
        {
            scope.launch {
                val granted = withContext(Dispatchers.IO) {
                    when (DesktopAudioCaptureSource.microphoneAuthorizationStatus()) {
                        MacMicrophoneAuthStatus.AUTHORIZED,
                        MacMicrophoneAuthStatus.UNAVAILABLE,
                        -> true
                        MacMicrophoneAuthStatus.NOT_DETERMINED ->
                            DesktopAudioCaptureSource.requestMicrophoneAuthorization()
                        MacMicrophoneAuthStatus.DENIED,
                        MacMicrophoneAuthStatus.RESTRICTED,
                        -> false
                    }
                }
                latestOnResult(granted)
            }
        }
    }
}

@Composable
actual fun rememberHotwordFilePicker(
    onReadFile: suspend (File) -> String,
    onPicked: (sourceLabel: String, text: String) -> Unit,
    onError: () -> Unit,
): () -> Unit {
    val actions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestRead by rememberUpdatedState(onReadFile)
    val latestPicked by rememberUpdatedState(onPicked)
    val latestError by rememberUpdatedState(onError)
    return remember(actions, scope) {
        {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    runCatching { actions.pickFiles(allowMultiple = false).firstOrNull() }.getOrNull()
                } ?: return@launch
                try {
                    val file = File(picked.pathOrUri)
                    val text = withContext(Dispatchers.IO) { latestRead(file) }
                    latestPicked(picked.displayName.ifBlank { file.name }, text)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    latestError()
                }
            }
        }
    }
}

actual suspend fun captureRecordingVoiceprint(
    durationSeconds: Int,
    onProgress: suspend (Int, Float) -> Unit,
): FloatArray = withContext(Dispatchers.IO) {
    val rate = RecordingCapturePolicy.SAMPLE_RATE
    val source = DesktopAudioCaptureSource()
    try {
        source.start()
        val input = FloatArray(rate * durationSeconds)
        val buffer = ShortArray(rate / 20)
        var cursor = 0
        while (cursor < input.size) {
            ensureActive()
            val length = source.read(buffer)
            check(length > 0) { "麦克风未返回有效音频数据" }
            val copyCount = minOf(length, input.size - cursor)
            var peak = 0f
            for (index in 0 until copyCount) {
                val value = buffer[index] / 32768f
                input[cursor++] = value
                peak = maxOf(peak, abs(value))
            }
            onProgress(cursor * 1_000 / rate, peak)
        }
        input
    } finally {
        runCatching { source.close() }
    }
}
