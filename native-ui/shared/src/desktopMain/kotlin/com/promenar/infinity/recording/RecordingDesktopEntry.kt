package com.promenar.infinity.recording

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.desktop.DesktopRecordingRuntime
import com.promenar.infinity.desktop.nativebridge.MacMicrophoneAuthStatus
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_recording_mic_denied_desc
import com.promenar.infinity.resources.desktop_recording_mic_denied_title
import com.promenar.infinity.resources.desktop_recording_mic_open_settings
import com.promenar.infinity.resources.desktop_recording_mic_recheck
import com.promenar.infinity.resources.recording_capture_failed
import com.promenar.infinity.resources.recording_mode_raw
import com.promenar.infinity.resources.recording_play_failed
import com.promenar.infinity.resources.recording_route_unavailable
import com.promenar.infinity.resources.session_export_failed
import com.promenar.infinity.resources.session_export_save_failed
import com.promenar.infinity.resources.session_export_saved
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val DESKTOP_MSG_PERMISSION_DENIED = -101
private const val DESKTOP_MSG_PLAY_FAILED = -102
private const val DESKTOP_MSG_MODE_RAW = -103
private const val DESKTOP_MSG_ROUTE_UNAVAILABLE = -104

private val DesktopExportFormats = listOf(
    SessionExportFormat.MARKDOWN,
    SessionExportFormat.TXT,
)

internal actual fun recordingUiMessageCode(message: RecordingUiMessage): Int = when (message) {
    RecordingUiMessage.PERMISSION_DENIED -> DESKTOP_MSG_PERMISSION_DENIED
    RecordingUiMessage.PLAY_FAILED -> DESKTOP_MSG_PLAY_FAILED
    RecordingUiMessage.MODE_RAW -> DESKTOP_MSG_MODE_RAW
    RecordingUiMessage.ROUTE_UNAVAILABLE -> DESKTOP_MSG_ROUTE_UNAVAILABLE
}

@Composable
internal actual fun recordingMessageText(code: Int): String {
    val isZh = rememberRecordingLocale().language.equals("zh", ignoreCase = true)
    return when (code) {
        DESKTOP_MSG_PERMISSION_DENIED -> if (isZh) {
            "未获得麦克风权限，请前往「系统设置 → 隐私与安全性 → 麦克风」允许 Infinity Deck 访问麦克风后重试。"
        } else {
            "Microphone permission is required. Open System Settings → Privacy & Security → Microphone and allow Infinity Deck."
        }
        RecordingMessage.CAPTURE_FAILED.code -> if (isZh) {
            "录音采集失败，请检查麦克风输入，并前往「系统设置 → 隐私与安全性 → 麦克风」确认已授权 Infinity Deck 访问麦克风。"
        } else {
            "Couldn't start recording. Check your microphone and allow Infinity Deck in System Settings → Privacy & Security → Microphone."
        }
        DESKTOP_MSG_PLAY_FAILED -> stringResource(Res.string.recording_play_failed)
        DESKTOP_MSG_MODE_RAW -> stringResource(Res.string.recording_mode_raw)
        DESKTOP_MSG_ROUTE_UNAVAILABLE -> stringResource(Res.string.recording_route_unavailable)
        else -> {
            val resource = recordingMessageResource(code)
            if (resource != null) stringResource(resource) else stringResource(Res.string.recording_capture_failed)
        }
    }
}

@Composable
internal actual fun rememberRecordingLocale(): Locale = rememberAppDisplayLocale()

@Composable
internal actual fun formatRecordingShortFileSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)

@Composable
internal actual fun rememberMicrophonePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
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

internal actual suspend fun captureRecordingVoiceprint(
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

/** 桌面端播放桥接：在 IO 线程加载 WAV 并驱动 [RecordingAudioPlayer] 时间轴跳转。 */
private class DesktopRecordingPlayback(
    private val player: RecordingAudioPlayer,
    private val scope: CoroutineScope,
) : RecordingUiPlayback {
    private var loadJob: Job? = null
    private var loadedFileKey: String? = null
    private var startedAtNanos: Long = 0L
    private var seenPlaying: Boolean = false
    override var playing by mutableStateOf(false)
        private set
    override var position by mutableFloatStateOf(0f)
    private var currentSpeed by mutableFloatStateOf(1.0f)
    override val playbackSpeed: Float get() = currentSpeed

    override fun setPlaybackSpeed(speed: Float) {
        val normalized = normalizeRecordingPlaybackSpeed(speed)
        synchronized(player) {
            player.setPlaybackSpeed(normalized)
            currentSpeed = normalized
        }
    }

    override fun refreshPosition() {
        val currentMs = runCatching { player.currentPositionMs() }.getOrDefault(position.toLong())
        val durationMs = runCatching { player.durationMs() }.getOrDefault(0L)
        val stillPlaying = runCatching { player.isPlaying() }.getOrDefault(false)
        if (stillPlaying) {
            seenPlaying = true
            position = currentMs.toFloat()
            playing = true
            return
        }
        val withinStartupGrace = !seenPlaying && startedAtNanos > 0L &&
            (System.nanoTime() - startedAtNanos) < PLAYBACK_STARTUP_GRACE_NANOS
        if (withinStartupGrace) {
            position = currentMs.toFloat()
            return
        }
        position = if (durationMs > 0L && currentMs >= (durationMs - PLAYBACK_END_TOLERANCE_MS).coerceAtLeast(0L)) {
            0f
        } else {
            currentMs.toFloat()
        }
        seenPlaying = false
        startedAtNanos = 0L
        playing = false
    }

    override fun play(file: File, timeMs: Long, onError: () -> Unit): Boolean {
        loadJob?.cancel()
        position = timeMs.coerceAtLeast(0L).toFloat()
        seenPlaying = false
        startedAtNanos = 0L
        loadJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (!file.isFile) return@withContext null
                val fileKey = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
                val needsOpen = loadedFileKey != fileKey
                runCatching {
                    if (needsOpen) {
                        player.open(file)
                    }
                    val durationMs = player.durationMs()
                    val targetMs = if (durationMs > 0L && timeMs >= (durationMs - PLAYBACK_END_TOLERANCE_MS).coerceAtLeast(0L)) {
                        0L
                    } else {
                        timeMs.coerceAtLeast(0L)
                    }
                    player.seekTo(targetMs)
                    synchronized(player) {
                        player.setPlaybackSpeed(playbackSpeed)
                        player.play()
                    }
                    fileKey to targetMs
                }.getOrNull()
            }
            if (result != null) {
                loadedFileKey = result.first
                position = result.second.toFloat()
                seenPlaying = false
                startedAtNanos = System.nanoTime()
                playing = true
            } else {
                loadedFileKey = null
                seenPlaying = false
                startedAtNanos = 0L
                playing = false
                onError()
            }
        }
        return true
    }

    override fun pause() {
        loadJob?.cancel()
        runCatching { player.pause() }
        val currentMs = runCatching { player.currentPositionMs() }.getOrDefault(position.toLong())
        val durationMs = runCatching { player.durationMs() }.getOrDefault(0L)
        position = if (durationMs > 0L && currentMs >= (durationMs - PLAYBACK_END_TOLERANCE_MS).coerceAtLeast(0L)) {
            0f
        } else {
            currentMs.toFloat()
        }
        seenPlaying = false
        startedAtNanos = 0L
        playing = false
    }

    override fun release() {
        loadJob?.cancel()
        loadJob = null
        loadedFileKey = null
        seenPlaying = false
        startedAtNanos = 0L
        runCatching {
            player.stop()
            player.close()
        }
        playing = false
        position = 0f
    }

    private companion object {
        const val PLAYBACK_END_TOLERANCE_MS = 50L
        const val PLAYBACK_STARTUP_GRACE_NANOS = 400_000_000L
    }
}

/**
 * macOS / Desktop 离线录音全功能主工作台入口：
 * 直连 [DesktopRecordingRuntime]，完整支持模型下载进度与取消、实时分段转写、
 * 按段说话人时间轴与跳转播放、说话人重命名/合并、热词库、声纹库、AI 整理/精修、
 * MD/TXT/WAV 导出与“另存为/在访达中显示”。
 */
@Composable
internal fun RecordingDesktopEntry(
    runtime: DesktopRecordingRuntime,
    onBack: () -> Unit = {},
    onQuickModels: () -> Unit = {},
    onLocalModels: () -> Unit = {},
    incomingDocument: String? = null,
    incomingRevision: Int = 0,
    onNotice: ((String) -> Unit)? = null,
) {
    val controller = runtime.controller
    val exporter = runtime.exporter
    val platformActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val isZh = rememberRecordingLocale().language.equals("zh", ignoreCase = true)
    val playback = remember(runtime.player, scope) { DesktopRecordingPlayback(runtime.player, scope) }
    val state by controller.state.collectAsStateWithLifecycle()

    var exportSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportFormat by rememberSaveable { mutableStateOf(SessionExportFormat.MARKDOWN) }
    var exportScope by rememberSaveable { mutableStateOf(RecordingExportScope.ORGANIZED_AND_RAW) }
    var exportEstimate by remember { mutableStateOf<SessionExportEstimate?>(null) }
    var exportEstimating by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    val savedPaths = remember { mutableStateMapOf<String, String>() }

    val exportSession = state.sessions.firstOrNull { it.id == exportSessionId }
    val exportActive = exportSession != null && state.activeId == exportSession.id

    val exportFailedMsg = stringResource(Res.string.session_export_failed)
    val exportSaveFailedMsg = stringResource(Res.string.session_export_save_failed)
    val currentOnQuickModels by rememberUpdatedState(onQuickModels)
    val currentOnLocalModels by rememberUpdatedState(onLocalModels)
    val currentOnNotice by rememberUpdatedState(onNotice)
    val saveAsLabel = if (isZh) "另存为" else "Save As"
    val saveAndRevealLabel = if (isZh) "保存并访达显示" else "Save & Reveal"
    val revealFinderLabel = if (isZh) "在访达中显示" else "Show in Finder"
    val exportWavLabel = if (isZh) "导出 WAV 音频" else "Export WAV Audio"

    DisposableEffect(exporter, playback) {
        onDispose {
            exportJob?.cancel()
            playback.release()
        }
    }

    LaunchedEffect(exportActive, exportSession?.id) {
        if (exportActive || exportSession == null) {
            exportJob?.cancel()
            exportJob = null
            exporting = false
            exportSessionId = null
        }
    }

    val effectiveExportScope = if (exportSession != null) {
        val hasOrg = exportSession.organized.isNotBlank()
        val hasRaw = exportSession.segments.isNotEmpty()
        when (exportScope) {
            RecordingExportScope.ORGANIZED_ONLY -> if (hasOrg) RecordingExportScope.ORGANIZED_ONLY else RecordingExportScope.RAW_ONLY
            RecordingExportScope.RAW_ONLY -> if (hasRaw) RecordingExportScope.RAW_ONLY else RecordingExportScope.ORGANIZED_ONLY
            RecordingExportScope.ORGANIZED_AND_RAW -> when {
                hasOrg && hasRaw -> RecordingExportScope.ORGANIZED_AND_RAW
                hasOrg -> RecordingExportScope.ORGANIZED_ONLY
                else -> RecordingExportScope.RAW_ONLY
            }
        }
    } else exportScope

    LaunchedEffect(
        exportSession?.id,
        exportSession?.organized,
        exportSession?.segments?.size,
        exportFormat,
        effectiveExportScope,
    ) {
        val item = exportSession?.takeIf { it.organized.isNotBlank() || it.segments.isNotEmpty() } ?: run {
            exportEstimate = null
            exportEstimating = false
            return@LaunchedEffect
        }
        exportEstimating = true
        exportEstimate = try {
            withContext(Dispatchers.Default) {
                val est = exporter.estimate(item, RecordingExportFormat.valueOf(exportFormat.name), effectiveExportScope)
                SessionExportEstimate(est.primaryFileCount, est.hasAttachmentArchive, est.approxBytes, est.approxPages)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            null
        } finally {
            exportEstimating = false
        }
    }

    fun exportWavFor(session: RecordingSession, revealAfterSave: Boolean = false) {
        if (exporting) return
        exportJob?.cancel()
        exportError = null
        exporting = true
        exportJob = scope.launch {
            var staged: RecordingExportResult? = null
            try {
                staged = exporter.exportWav(session, controller.store.audio(session.id))
                val file = staged.files.single()
                val destination = withContext(Dispatchers.IO) {
                    platformActions.saveFile(file.displayName, file.mimeType)
                }
                if (destination != null) {
                    val savedFile = copyStagedFile(file.file, destination)
                    savedPaths[session.id] = savedFile.absolutePath
                    if (revealAfterSave) {
                        withContext(Dispatchers.IO) { platformActions.revealInFileManager(savedFile.absolutePath) }
                    }
                    currentOnNotice?.invoke(getString(Res.string.session_export_saved, savedFile.name))
                    exportSessionId = null
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                exportError = exportSaveFailedMsg
                currentOnNotice?.invoke(exportSaveFailedMsg)
            } finally {
                staged?.let(exporter::release)
                exporting = false
            }
        }
    }

    fun exportTextFor(session: RecordingSession, format: SessionExportFormat, scopeOption: RecordingExportScope, revealAfterSave: Boolean) {
        if (exporting) return
        exportJob?.cancel()
        exportError = null
        exporting = true
        exportJob = scope.launch {
            var staged: RecordingExportResult? = null
            try {
                staged = exporter.export(session, RecordingExportFormat.valueOf(format.name), scopeOption)
                val file = staged.files.single()
                val destination = withContext(Dispatchers.IO) {
                    platformActions.saveFile(file.displayName, file.mimeType)
                }
                if (destination != null) {
                    val savedFile = copyStagedFile(file.file, destination)
                    savedPaths[session.id] = savedFile.absolutePath
                    if (revealAfterSave) {
                        withContext(Dispatchers.IO) { platformActions.revealInFileManager(savedFile.absolutePath) }
                    }
                    currentOnNotice?.invoke(getString(Res.string.session_export_saved, savedFile.name))
                    exportSessionId = null
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                exportError = exportFailedMsg
                currentOnNotice?.invoke(exportFailedMsg)
            } finally {
                staged?.let(exporter::release)
                exporting = false
            }
        }
    }

    fun revealExistingOrExport(session: RecordingSession) {
        val saved = savedPaths[session.id]
        val audioFile = controller.store.audio(session.id).takeIf { session.audioBytes > 0L }
        val fmt = exportFormat
        val sc = effectiveExportScope
        scope.launch {
            val candidate = withContext(Dispatchers.IO) {
                listOfNotNull(
                    saved?.let(::File),
                    audioFile,
                ).firstOrNull { it.isFile }
            }
            if (candidate != null) {
                withContext(Dispatchers.IO) {
                    platformActions.revealInFileManager(candidate.absolutePath)
                }
            } else if (session.organized.isNotBlank() || session.segments.isNotEmpty()) {
                exportTextFor(session, fmt, sc, revealAfterSave = true)
            }
        }
    }

    var micPermissionDialogVisible by remember { mutableStateOf(false) }
    var micPermissionDialogSessionId by remember { mutableStateOf<String?>(null) }

    fun attemptBeginCapture(id: String?) {
        scope.launch {
            val authStatus = withContext(Dispatchers.IO) {
                val initial = DesktopAudioCaptureSource.microphoneAuthorizationStatus()
                if (initial == MacMicrophoneAuthStatus.NOT_DETERMINED) {
                    if (DesktopAudioCaptureSource.requestMicrophoneAuthorization()) {
                        MacMicrophoneAuthStatus.AUTHORIZED
                    } else {
                        DesktopAudioCaptureSource.microphoneAuthorizationStatus()
                    }
                } else {
                    initial
                }
            }
            if (authStatus == MacMicrophoneAuthStatus.DENIED || authStatus == MacMicrophoneAuthStatus.RESTRICTED) {
                micPermissionDialogSessionId = id
                micPermissionDialogVisible = true
                controller.report(DESKTOP_MSG_PERMISSION_DENIED)
                return@launch
            }
            val hasDevice = withContext(Dispatchers.IO) {
                runCatching { DesktopAudioCaptureSource.listInputDevices().isNotEmpty() }.getOrDefault(true)
            }
            if (!hasDevice) {
                controller.report(RecordingMessage.CAPTURE_FAILED.code)
            } else {
                micPermissionDialogVisible = false
                micPermissionDialogSessionId = null
                controller.capture(id) {}
            }
        }
    }

    val host = RecordingUiHost(
        playback = playback,
        onBeginCapture = ::attemptBeginCapture,
        onFinishCapture = { controller.finish {} },
        onDiscardCapture = { controller.discardCapture {} },
        onExportRaw = { session ->
            scope.launch {
                try {
                    val destination = withContext(Dispatchers.IO) {
                        platformActions.saveFile("recording-${session.id.take(8)}.txt", "text/plain")
                    } ?: return@launch
                    val target = withContext(Dispatchers.IO) {
                        val file = File(destination)
                        file.parentFile?.mkdirs()
                        file.bufferedWriter(Charsets.UTF_8).use { it.write(recordingRawText(session)) }
                        file
                    }
                    savedPaths[session.id] = target.absolutePath
                    currentOnNotice?.invoke(getString(Res.string.session_export_saved, target.name))
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    controller.report(RecordingMessage.EXPORT_FAILED.code)
                    currentOnNotice?.invoke(exportSaveFailedMsg)
                }
            }
        },
        onOpenExport = { session ->
            val hasOrg = session.organized.isNotBlank()
            val hasRaw = session.segments.isNotEmpty()
            exportScope = when {
                hasOrg && hasRaw -> RecordingExportScope.ORGANIZED_AND_RAW
                hasOrg -> RecordingExportScope.ORGANIZED_ONLY
                else -> RecordingExportScope.RAW_ONLY
            }
            if (exportFormat !in DesktopExportFormats) {
                exportFormat = SessionExportFormat.MARKDOWN
            }
            exportError = null
            exportSessionId = session.id
        },
        localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
        onAddTile = null,
        onQuickModels = { currentOnQuickModels() },
        onLocalModels = { currentOnLocalModels() },
        showModelSettingsRow = true,
        extraActionRows = { session, dismiss ->
            if (session.audioBytes > 0L && !session.captureRollbackPending) {
                RecordingDialogRow(
                    title = exportWavLabel,
                    onClick = {
                        dismiss()
                        exportWavFor(session, revealAfterSave = true)
                    },
                    icon = Icons.Rounded.GraphicEq,
                )
            }
            val hasLocalArtifact = savedPaths[session.id] != null || session.audioBytes > 0L
            if (hasLocalArtifact) {
                RecordingDialogRow(
                    title = revealFinderLabel,
                    onClick = {
                        dismiss()
                        revealExistingOrExport(session)
                    },
                    icon = Icons.Rounded.FolderOpen,
                )
            }
        },
    )

    RecordingContent(
        controller = controller,
        host = host,
        onBack = onBack,
        incomingDocument = incomingDocument,
        incomingRevision = incomingRevision,
    )

    if (micPermissionDialogVisible) {
        val retrySessionId = micPermissionDialogSessionId
        InfinityConfirmDialog(
            title = stringResource(Res.string.desktop_recording_mic_denied_title),
            message = stringResource(Res.string.desktop_recording_mic_denied_desc),
            confirmText = stringResource(Res.string.desktop_recording_mic_open_settings),
            cancelText = stringResource(Res.string.desktop_recording_mic_recheck),
            icon = Icons.Rounded.MicOff,
            onConfirm = {
                scope.launch(Dispatchers.IO) {
                    DesktopAudioCaptureSource.openMicrophonePrivacySettings()
                }
            },
            onCancel = {
                micPermissionDialogVisible = false
                micPermissionDialogSessionId = null
                attemptBeginCapture(retrySessionId)
            },
            onDismissRequest = {
                micPermissionDialogVisible = false
                micPermissionDialogSessionId = null
            },
        )
    }

    if (exportSession != null && !exportActive) {
        val canExportWav = exportSession.audioBytes > 0L && !exportSession.captureRollbackPending
        RecordingExportSheet(
            state = RecordingExportSheetState(
                visible = true,
                sessionTitle = exportSession.title,
                durationLabel = recordingTimestamp(exportSession.durationMs),
                segmentCount = exportSession.segments.size,
                hasOrganized = exportSession.organized.isNotBlank(),
                hasRaw = exportSession.segments.isNotEmpty(),
                format = exportFormat,
                scope = effectiveExportScope,
                estimate = exportEstimate,
                estimating = exportEstimating,
                exporting = exporting,
                error = exportError,
            ),
            onDismiss = {
                if (!exporting) {
                    exportSessionId = null
                    exportError = null
                }
            },
            onFormatChange = {
                exportFormat = it
                exportError = null
            },
            onScopeChange = {
                exportScope = it
                exportError = null
            },
            onSave = { exportTextFor(exportSession, exportFormat, effectiveExportScope, revealAfterSave = false) },
            onShare = { exportTextFor(exportSession, exportFormat, effectiveExportScope, revealAfterSave = true) },
            onCancelExport = {
                exportJob?.cancel()
                exportJob = null
                exporting = false
            },
            availableFormats = DesktopExportFormats,
            saveLabel = saveAsLabel,
            shareLabel = saveAndRevealLabel,
            shareIcon = Icons.Rounded.FolderOpen,
            extraActionLabel = if (canExportWav) exportWavLabel else null,
            extraActionIcon = if (canExportWav) Icons.Rounded.GraphicEq else null,
            onExtraAction = if (canExportWav) ({ exportWavFor(exportSession, revealAfterSave = true) }) else null,
        )
    }
}

/** Desktop 独立离线录音设置页入口。 */
@Composable
internal fun RecordingDesktopSettingsEntry(
    runtime: DesktopRecordingRuntime,
    onBack: () -> Unit,
    onQuickModels: () -> Unit = {},
    onLocalModels: () -> Unit = {},
) {
    RecordingSettingsScreen(
        controller = runtime.controller,
        onBack = onBack,
        onQuickModels = onQuickModels,
        onLocalModels = onLocalModels,
        localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
        shortcutsSection = null,
    )
}

/** Desktop 独立离线录音模型下载引导页入口。 */
@Composable
internal fun RecordingDesktopSetupEntry(
    runtime: DesktopRecordingRuntime,
    onFinish: () -> Unit,
    firstRun: Boolean = false,
) {
    RecordingSetupPage(
        controller = runtime.controller,
        onFinish = onFinish,
        firstRun = firstRun,
        supportsLocalInference = AppBuildInfo.localInferenceAvailable,
    )
}

private suspend fun copyStagedFile(source: File, destinationPath: String): File = withContext(Dispatchers.IO) {
    val target = File(destinationPath)
    target.parentFile?.mkdirs()
    Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    target
}
