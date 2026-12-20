package com.promenar.infinity.recording

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import com.promenar.infinity.platform.LocalAppLocale
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun recordingPlatformMessageTextOverride(code: Int): String? = null

@Composable
actual fun rememberRecordingLocale(): Locale {
    val appLocaleTag = LocalAppLocale.current
    val configuration = LocalConfiguration.current
    return remember(appLocaleTag, configuration) {
        if (appLocaleTag != "system" && appLocaleTag.isNotBlank()) {
            if (appLocaleTag == "zh") Locale.forLanguageTag("zh-CN")
            else Locale.forLanguageTag(appLocaleTag).takeUnless { it.language.isBlank() }
                ?: configuration.locales[0]
                ?: Locale.getDefault()
        } else {
            configuration.locales[0] ?: Locale.getDefault()
        }
    }
}

@Composable
actual fun formatRecordingShortFileSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
actual fun rememberMicrophonePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted)
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            onResult(true)
        } else {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

@Composable
actual fun rememberHotwordFilePicker(
    onReadFile: suspend (File) -> String,
    onPicked: (sourceLabel: String, text: String) -> Unit,
    onError: () -> Unit,
): () -> Unit {
    if (LocalInspectionMode.current) return {}
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestRead by rememberUpdatedState(onReadFile)
    val latestPicked by rememberUpdatedState(onPicked)
    val latestError by rememberUpdatedState(onError)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val (displayName, text) = withContext(Dispatchers.IO) {
                    val name = queryHotwordDisplayName(context, uri)
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        .takeIf { it.length in 1..10 && it.all(Char::isLetterOrDigit) }
                    val suffix = if (ext != null) ".$ext" else ".txt"
                    val temp = File.createTempFile("hotword-pick-", suffix, context.cacheDir)
                    try {
                        val maxBytes = 100L * 1024 * 1024
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: throw IOException("无法打开所选文件")
                        stream.use { input ->
                            temp.outputStream().buffered().use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var total = 0L
                                while (true) {
                                    ensureActive()
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > maxBytes) throw IOException("文件超过读取上限")
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                        name to latestRead(temp)
                    } finally {
                        temp.delete()
                    }
                }
                latestPicked(displayName, text)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                latestError()
            }
        }
    }
    return {
        launcher.launch(
            arrayOf(
                "text/*",
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/msword",
                "application/json",
                "application/octet-stream",
            ),
        )
    }
}

private fun queryHotwordDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val value = cursor.getString(idx)?.trim()
                    if (!value.isNullOrBlank()) return value
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank) ?: "hotwords.txt"
}

@SuppressLint("MissingPermission")
actual suspend fun captureRecordingVoiceprint(
    durationSeconds: Int,
    onProgress: suspend (Int, Float) -> Unit,
): FloatArray = withContext(Dispatchers.IO) {
    val rate = RecordingCapturePolicy.SAMPLE_RATE
    val bufferSize = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    require(bufferSize > 0)
    val recorder = AudioRecord(
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        rate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        bufferSize * 2,
    )
    try {
        check(recorder.state == AudioRecord.STATE_INITIALIZED)
        recorder.startRecording()
        check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
        val input = FloatArray(rate * durationSeconds)
        val buffer = ShortArray(rate / 20)
        var cursor = 0
        while (cursor < input.size) {
            ensureActive()
            val length = recorder.read(buffer, 0, minOf(buffer.size, input.size - cursor), AudioRecord.READ_BLOCKING)
            check(length > 0)
            var peak = 0f
            for (index in 0 until length) {
                val value = buffer[index] / 32768f
                input[cursor++] = value
                peak = maxOf(peak, abs(value))
            }
            onProgress(cursor * 1_000 / rate, peak)
        }
        input
    } finally {
        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) runCatching(recorder::stop)
        recorder.release()
    }
}
