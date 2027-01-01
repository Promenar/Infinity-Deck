package com.promenar.infinity.recording

import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon as AndroidIcon
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.platform.LocalAppLocale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_add_tile
import com.promenar.infinity.resources.recording_pin_shortcut
import com.promenar.infinity.resources.recording_play
import com.promenar.infinity.resources.recording_settings
import com.promenar.infinity.resources.recording_setup_heading
import com.promenar.infinity.resources.recording_setup_title
import com.promenar.infinity.resources.recording_shortcuts
import com.promenar.infinity.resources.recording_tile_manual
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
internal actual fun recordingPlatformMessageTextOverride(code: Int): String? = null

@Composable
internal actual fun rememberRecordingLocale(): Locale {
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
internal actual fun formatRecordingShortFileSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal actual fun rememberMicrophonePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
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
internal actual fun rememberHotwordFilePicker(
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
internal actual suspend fun captureRecordingVoiceprint(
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

private fun Context.recordingShortcut() = ShortcutInfo.Builder(this, "open_recording")
    .setShortLabel(getString(R.string.recording_start))
    .setIcon(AndroidIcon.createWithResource(this, R.drawable.ic_recording_mic))
    .setIntent(recordingIntent(this, autoStart = true))
    .build()

internal fun registerRecordingShortcut(context: Context) {
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return
    runCatching {
        if (manager.dynamicShortcuts.none { it.id == "open_recording" }) {
            manager.addDynamicShortcuts(listOf(context.recordingShortcut()))
        }
    }
}

/** 缓存已解析的录音控制器与桌面固定快捷方式支持状态，避免首帧组合在主线程同步触发懒初始化或系统 Binder IPC。 */
internal object RecordingAndroidFirstFrameCache {
    private val lock = Any()
    private var cachedAppRef: WeakReference<InfinityApplication>? = null
    private var cachedController: RecordingController? = null

    @Volatile
    var pinShortcutSupported: Boolean? = null

    fun peekController(app: InfinityApplication): RecordingController? = synchronized(lock) {
        if (cachedAppRef?.get() === app) cachedController else null
    }

    fun recordController(app: InfinityApplication, controller: RecordingController) {
        synchronized(lock) {
            cachedAppRef = WeakReference(app)
            cachedController = controller
        }
    }

    internal fun resetForTesting() {
        synchronized(lock) {
            cachedAppRef = null
            cachedController = null
        }
        pinShortcutSupported = null
    }
}

@Composable
internal fun rememberAsyncRecordingController(app: InfinityApplication): RecordingController? {
    var controller by remember(app) {
        mutableStateOf(RecordingAndroidFirstFrameCache.peekController(app))
    }
    LaunchedEffect(app) {
        if (controller == null) {
            val resolved = withContext(Dispatchers.IO) { app.recordings }
            RecordingAndroidFirstFrameCache.recordController(app, resolved)
            controller = resolved
        }
    }
    return controller
}

@Composable
private fun rememberPinShortcutSupported(context: Context): Boolean {
    var supported by remember(context) {
        mutableStateOf(RecordingAndroidFirstFrameCache.pinShortcutSupported ?: false)
    }
    LaunchedEffect(context) {
        val cached = RecordingAndroidFirstFrameCache.pinShortcutSupported
        if (cached != null) {
            supported = cached
        } else {
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    context.getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true
                }.getOrDefault(false)
            }
            RecordingAndroidFirstFrameCache.pinShortcutSupported = resolved
            supported = resolved
        }
    }
    return supported
}

/** 兼容既有 Android 导航与 Activity 调用签名，透传至共享 [RecordingSetupPage]。 */
@Composable
internal fun RecordingSetupPage(onFinish: () -> Unit, firstRun: Boolean = true) {
    val app = LocalContext.current.applicationContext as InfinityApplication
    val controller = rememberAsyncRecordingController(app)
    if (controller == null) {
        InfinityPageLayout(
            title = stringResource(if (firstRun) Res.string.recording_setup_heading else Res.string.recording_setup_title),
            onBack = onFinish,
            scrollable = false,
            bodyPadding = PaddingValues(),
        ) {}
        return
    }
    RecordingSetupPage(
        controller = controller,
        onFinish = onFinish,
        firstRun = firstRun,
        supportsLocalInference = app.localInferenceRuntimeGate.isAvailable,
    )
}

/** 兼容既有 Android 导航调用签名，保留快捷磁贴与桌面固定快捷方式分区。 */
@Composable
internal fun RecordingSettingsScreen(
    onBack: () -> Unit,
    onQuickModels: () -> Unit,
    onLocalModels: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val controller = rememberAsyncRecordingController(app)
    val notices = LocalInfinityNoticeController.current
    val pinShortcutSupported = rememberPinShortcutSupported(context)
    if (controller == null) {
        InfinitySettingsPageLayout(
            title = stringResource(Res.string.recording_settings),
            onBack = onBack,
        ) {}
        return
    }
    RecordingSettingsScreen(
        controller = controller,
        onBack = onBack,
        onQuickModels = onQuickModels,
        onLocalModels = onLocalModels,
        localInferenceAvailable = app.localInferenceRuntimeGate.isAvailable,
        shortcutsSection = { ordinal ->
            InfinitySettingsSection(
                title = stringResource(Res.string.recording_shortcuts),
                ordinal = ordinal,
            ) {
                if (Build.VERSION.SDK_INT >= 33) {
                    InfinitySettingsItem(
                        title = stringResource(Res.string.recording_add_tile),
                        onClick = { requestAddRecordingTile(context, notices) },
                    )
                } else {
                    InfinitySettingsItem(
                        title = stringResource(Res.string.recording_add_tile),
                        subtitle = stringResource(Res.string.recording_tile_manual),
                        onClick = {},
                        enabled = false,
                    )
                }
                if (pinShortcutSupported) {
                    InfinitySettingsItem(
                        title = stringResource(Res.string.recording_pin_shortcut),
                        onClick = {
                            runCatching {
                                context.getSystemService(ShortcutManager::class.java)
                                    ?.requestPinShortcut(context.recordingShortcut(), null)
                            }
                        },
                    )
                }
            }
        },
    )
}

@Composable
internal fun LibraryRecordingPlayback(documentId: String) {
    val context = LocalContext.current
    val app = context.applicationContext as? InfinityApplication ?: return
    val controller = rememberAsyncRecordingController(app) ?: return
    val state by controller.state.collectAsStateWithLifecycle()
    if (state.sessions.none { it.id == documentId && it.durationMs > 0 }) return
    InfinityIconButton(
        icon = Icons.Rounded.PlayArrow,
        contentDescription = stringResource(Res.string.recording_play),
        onClick = {
            context.startActivity(recordingIntent(context).putExtra("viewSession", documentId))
        },
    )
}
