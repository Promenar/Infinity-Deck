package com.promenar.infinity.recording

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.appNoticeHistory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.withResumed
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.domain.export.SessionExportResult
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_export_audio_action_m4a
import com.promenar.infinity.resources.recording_export_audio_action_wav
import com.promenar.infinity.resources.recording_export_share_chooser
import com.promenar.infinity.ui.chat.export.ContentResolverExportWriter
import com.promenar.infinity.ui.chat.export.buildSessionExportShareIntent
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.util.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

class RecordingActivity : ComponentActivity() {
    private val controller get() = recordingController()
    private var resumeAfterPermission: String? = null
    private var incomingDocument by mutableStateOf<String?>(null)
    private var incomingRevision by mutableIntStateOf(0)
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val id = resumeAfterPermission
        resumeAfterPermission = null
        if (granted) beginWhenVisible(id, reopenActive = false)
        else controller.report(recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED))
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, LocaleHelper.getSavedLanguage(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        resumeAfterPermission = savedInstanceState?.getString("permissionSession")
        val app = application as InfinityApplication
        setContent {
            val preferences by app.themePreferenceStore.state.collectAsStateWithLifecycle()
            InfinityTheme(preferences = preferences) {
                val notices = remember { InfinityNoticeController(appNoticeHistory) }
                CompositionLocalProvider(LocalInfinityNoticeController provides notices) {
                    Box {
                        RecordingAndroidHost(
                            app = app,
                            controller = controller,
                            onBack = ::finish,
                            onBegin = ::requestMicrophone,
                            onFinish = { RecordingService.finish(this@RecordingActivity) },
                            onDiscard = { RecordingService.discard(this@RecordingActivity) },
                            incomingDocument = incomingDocument,
                            incomingRevision = incomingRevision,
                        )
                        InfinityNoticeHost(notices, backdrop = null)
                    }
                }
            }
        }
        incomingDocument = intent.getStringExtra("viewSession")
        if (savedInstanceState == null) handleEntry(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("permissionSession", resumeAfterPermission)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingRevision++
        handleEntry(intent)
    }

    private fun handleEntry(intent: Intent) {
        incomingDocument = intent.getStringExtra("viewSession")
        if (intent.action == "recording.start") beginWhenVisible(null, reopenActive = true)
    }

    private fun requestMicrophone(id: String?) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            try {
                RecordingService.begin(this, id)
            } catch (_: IllegalStateException) {
                controller.report(RecordingMessage.CAPTURE_FAILED.code)
            } catch (_: SecurityException) {
                controller.report(RecordingMessage.CAPTURE_FAILED.code)
            }
        } else {
            resumeAfterPermission = id
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun beginWhenVisible(id: String?, reopenActive: Boolean) {
        lifecycleScope.launch {
            controller.state.first { it.ready }
            lifecycle.withResumed {
                if (!reopenActive || controller.state.value.activeId == null) requestMicrophone(id)
            }
        }
    }
}

/** 主页签和快捷入口共用应用级控制器，离开页签只停止试听，录制由前台服务继续。 */
@Composable
internal fun RecordingMainTab(
    active: Boolean,
    onDetailVisible: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val controller = rememberAsyncRecordingController(app) ?: return
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tabVisible = androidx.compose.runtime.rememberUpdatedState(active)
    var requested by rememberSaveable { mutableStateOf(false) }
    var pendingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(active) {
        if (!active) {
            requested = false
            pendingId = null
        }
    }
    val request = rememberMicrophonePermissionRequester { granted ->
        if (!requested || !tabVisible.value) return@rememberMicrophonePermissionRequester
        requested = false
        val id = pendingId
        pendingId = null
        if (!granted) {
            controller.report(recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED))
        } else if (active) {
            scope.launch {
                lifecycle.withResumed {
                    if (!tabVisible.value) return@withResumed
                    try {
                        RecordingService.begin(context, id)
                    } catch (_: IllegalStateException) {
                        controller.report(RecordingMessage.CAPTURE_FAILED.code)
                    } catch (_: SecurityException) {
                        controller.report(RecordingMessage.CAPTURE_FAILED.code)
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { onDetailVisible(false) } }
    RecordingAndroidHost(
        app = app,
        controller = controller,
        onBack = {},
        onBegin = { pendingId = it; requested = true; request() },
        onFinish = { RecordingService.finish(context) },
        onDiscard = { RecordingService.discard(context) },
        incomingDocument = null,
        incomingRevision = 0,
        tabActive = active,
        onDetailVisible = onDetailVisible,
        onOpenSettings = onOpenSettings,
    )
}

/** Android 薄宿主：将 Media3 流式回放、SAF 导出、快捷磁贴与输入设备弹层桥接至共享 [RecordingContent]。 */
@Composable
private fun RecordingAndroidHost(
    app: InfinityApplication,
    controller: RecordingController,
    onBack: () -> Unit,
    onBegin: (String?) -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    incomingDocument: String?,
    incomingRevision: Int,
    tabActive: Boolean = true,
    onDetailVisible: ((Boolean) -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    val activityContext = LocalContext.current
    val notices = LocalInfinityNoticeController.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val state by controller.state.collectAsStateWithLifecycle()
    val inputDevices by controller.inputDevices.collectAsStateWithLifecycle()
    val selectedInputDeviceId by controller.selectedInputDeviceId.collectAsStateWithLifecycle()
    val playback = remember(app) { RecordingPlaybackPlayer(app) }
    LaunchedEffect(tabActive) {
        if (!tabActive) playback.release()
    }
    val exporter = remember(activityContext) { RecordingExporter(activityContext) }
    val exportWriter = remember(activityContext) { ContentResolverExportWriter(activityContext) }
    val shareChooserTitle = stringResource(Res.string.recording_export_share_chooser)
    val exportM4aActionLabel = stringResource(Res.string.recording_export_audio_action_m4a)
    val exportWavActionLabel = stringResource(Res.string.recording_export_audio_action_wav)

    var exportRawId by rememberSaveable { mutableStateOf<String?>(null) }
    val exportRawLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val id = exportRawId
        exportRawId = null
        if (id != null && uri != null) controller.exportRaw(id, uri)
    }

    var exportSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportFormat by rememberSaveable { mutableStateOf(SessionExportFormat.PNG) }
    var exportScope by rememberSaveable { mutableStateOf(RecordingExportScope.ORGANIZED_AND_RAW) }
    var exportEstimate by remember { mutableStateOf<SessionExportEstimate?>(null) }
    var exportEstimating by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportingLabel by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var pendingSaveResult by remember { mutableStateOf<SessionExportResult?>(null) }
    var activeShareResult by remember { mutableStateOf<SessionExportResult?>(null) }
    var inputDeviceSheetSessionId by rememberSaveable { mutableStateOf<String?>(null) }

    val exportSession = state.sessions.firstOrNull { it.id == exportSessionId }
    val exportActive = exportSession != null && state.activeId == exportSession.id

    DisposableEffect(exporter, playback) {
        onDispose {
            exportJob?.cancel()
            pendingSaveResult?.let(exporter::release)
            activeShareResult?.let(exporter::release)
            playback.release()
        }
    }

    val saveDocument = rememberLauncherForActivityResult(CreateRecordingExportDocument()) { uri ->
        val result = pendingSaveResult
        pendingSaveResult = null
        if (uri == null || result == null) {
            result?.let(exporter::release)
            exporting = false
            exportingLabel = null
            return@rememberLauncherForActivityResult
        }
        exportJob = coroutineScope.launch {
            try {
                exportWriter.write(result, uri)
                exportSessionId = null
                exportError = null
                notices?.show(
                    InfinityNoticeSeverity.SUCCESS,
                    resources.getString(R.string.session_export_saved, result.files.single().displayName),
                    source = InfinityNoticeSource.RECORDING,
                )
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                exportError = resources.getString(R.string.session_export_save_failed)
            } finally {
                exporting = false
                exportingLabel = null
                exporter.release(result)
            }
        }
    }

    LaunchedEffect(exportActive, exportSession?.id) {
        if (exportActive || exportSession == null) {
            exportJob?.cancel()
            exportJob = null
            exporting = false
            exportingLabel = null
            exportSessionId = null
        }
    }

    LaunchedEffect(state.activeId) {
        if (inputDeviceSheetSessionId != null && state.activeId != inputDeviceSheetSessionId) {
            inputDeviceSheetSessionId = null
        }
    }

    val effectiveExportScope = exportSession?.let { item ->
        val hasOrg = item.organized.isNotBlank()
        val hasRaw = item.segments.isNotEmpty()
        when (exportScope) {
            RecordingExportScope.ORGANIZED_ONLY -> if (hasOrg) RecordingExportScope.ORGANIZED_ONLY else RecordingExportScope.RAW_ONLY
            RecordingExportScope.RAW_ONLY -> if (hasRaw) RecordingExportScope.RAW_ONLY else RecordingExportScope.ORGANIZED_ONLY
            RecordingExportScope.ORGANIZED_AND_RAW -> when {
                hasOrg && hasRaw -> RecordingExportScope.ORGANIZED_AND_RAW
                hasOrg -> RecordingExportScope.ORGANIZED_ONLY
                else -> RecordingExportScope.RAW_ONLY
            }
        }
    } ?: exportScope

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
                exporter.estimate(item, exportFormat, effectiveExportScope)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            null
        } finally {
            exportEstimating = false
        }
    }

    fun launchSave(buildResult: suspend () -> SessionExportResult, label: String?) {
        if (exporting) return
        exportJob?.cancel()
        exportError = null
        exporting = true
        exportingLabel = label
        exportJob = coroutineScope.launch {
            var result: SessionExportResult? = null
            try {
                result = buildResult()
                pendingSaveResult?.let(exporter::release)
                pendingSaveResult = result
                saveDocument.launch(result.files.single())
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                result?.let(exporter::release)
                pendingSaveResult = null
                exporting = false
                exportingLabel = null
                val message = if (e is ActivityNotFoundException) {
                    resources.getString(R.string.session_export_no_target)
                } else {
                    resources.getString(R.string.session_export_failed)
                }
                if (exportSessionId != null) {
                    exportError = message
                } else {
                    notices?.show(InfinityNoticeSeverity.ERROR, message, source = InfinityNoticeSource.RECORDING)
                }
            }
        }
    }

    fun launchShare(buildResult: suspend () -> SessionExportResult, label: String?) {
        if (exporting) return
        exportJob?.cancel()
        exportError = null
        exporting = true
        exportingLabel = label
        exportJob = coroutineScope.launch {
            var result: SessionExportResult? = null
            try {
                result = buildResult()
                activeShareResult?.let(exporter::release)
                activeShareResult = result
                activityContext.startActivity(
                    Intent.createChooser(
                        buildSessionExportShareIntent(activityContext, result),
                        shareChooserTitle,
                    ),
                )
                exporting = false
                exportingLabel = null
                exportSessionId = null
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                result?.let(exporter::release)
                if (activeShareResult === result) activeShareResult = null
                exporting = false
                exportingLabel = null
                exportError = when (e) {
                    is ActivityNotFoundException -> resources.getString(R.string.session_export_no_target)
                    else -> resources.getString(R.string.session_export_failed)
                }
            }
        }
    }

    fun startAudioExport(session: RecordingSession, format: RecordingExportFormat, share: Boolean) {
        val label = format.extension.uppercase()
        val builder: suspend () -> SessionExportResult = {
            exporter.export(session, format, RecordingExportScope.RAW_ONLY).let { staged ->
                SessionExportResult(
                    staged.files.map { file -> SessionExportFile(file.file, file.displayName, file.mimeType) },
                    staged.workDir,
                )
            }
        }
        if (share) launchShare(builder, label) else launchSave(builder, label)
    }

    val host = RecordingUiHost(
        playback = playback,
        onBeginCapture = onBegin,
        onFinishCapture = onFinish,
        onDiscardCapture = onDiscard,
        onExportRaw = { session ->
            exportRawId = session.id
            exportRawLauncher.launch("recording-${session.id.take(8)}.txt")
        },
        onOpenExport = { session ->
            val hasOrg = session.organized.isNotBlank()
            val hasRaw = session.segments.isNotEmpty()
            exportScope = when {
                hasOrg && hasRaw -> RecordingExportScope.ORGANIZED_AND_RAW
                hasOrg -> RecordingExportScope.ORGANIZED_ONLY
                else -> RecordingExportScope.RAW_ONLY
            }
            exportError = null
            exportSessionId = session.id
        },
        localInferenceAvailable = app.localInferenceRuntimeGate.isAvailable,
        onAddTile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            { requestAddRecordingTile(activityContext, notices) }
        } else {
            null
        },
        showModelSettingsRow = false,
        onOpenRecordingSettings = onOpenSettings,
        overflowActions = { session ->
            val availability = remember(
                session.id,
                session.audioBytes,
                session.audio.audioRevision,
                session.audio.representationRevision,
                session.captureRollbackPending,
            ) {
                controller.audioExportAvailability(session)
            }
            buildList {
                if (!session.captureRollbackPending && availability.canExportM4a) {
                    add(
                        RecordingOverflowAction(
                            label = exportM4aActionLabel,
                            icon = Icons.Rounded.GraphicEq,
                            onClick = { startAudioExport(session, RecordingExportFormat.M4A, share = false) },
                        ),
                    )
                }
                if (!session.captureRollbackPending && availability.canExportWav) {
                    add(
                        RecordingOverflowAction(
                            label = exportWavActionLabel,
                            icon = Icons.Rounded.GraphicEq,
                            onClick = { startAudioExport(session, RecordingExportFormat.WAV, share = false) },
                        ),
                    )
                }
            }
        },
        onSwitchAudioInput = {
            inputDeviceSheetSessionId = controller.state.value.activeId
        },
    )

    RecordingContent(
        controller = controller,
        host = host,
        onBack = onBack,
        incomingDocument = incomingDocument,
        incomingRevision = incomingRevision,
        batchOperation = viewModel(),
        onDetailVisible = onDetailVisible?.let { update -> { visible -> update(tabActive && visible) } },
    )

    if (exportSession != null && !exportActive) {
        val audioState = remember(
            exportSession.id,
            exportSession.audioBytes,
            exportSession.audio.audioRevision,
            exportSession.audio.representationRevision,
            exportSession.captureRollbackPending,
        ) {
            recordingAudioExportState(exportSession, controller.audioExportAvailability(exportSession))
        }
        AndroidRecordingExportHost(
            session = exportSession,
            format = exportFormat,
            scope = effectiveExportScope,
            estimate = exportEstimate,
            estimating = exportEstimating,
            exporting = exporting,
            exportingLabel = exportingLabel,
            error = exportError,
            audioExport = audioState,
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
            onSaveDocument = {
                launchSave({ exporter.export(exportSession, exportFormat, effectiveExportScope) }, label = null)
            },
            onShareDocument = {
                launchShare({ exporter.export(exportSession, exportFormat, effectiveExportScope) }, label = null)
            },
            onExportAudioSave = { format -> startAudioExport(exportSession, format, share = false) },
            onExportAudioShare = { format -> startAudioExport(exportSession, format, share = true) },
            onCancelExport = {
                exportJob?.cancel()
                exportJob = null
                pendingSaveResult?.let(exporter::release)
                pendingSaveResult = null
                exporting = false
                exportingLabel = null
            },
        )
    }

    val deviceSheetSessionId = inputDeviceSheetSessionId
    if (deviceSheetSessionId != null && state.activeId == deviceSheetSessionId) {
        RecordingInputDeviceSheet(
            devices = inputDevices,
            selectedDeviceId = selectedInputDeviceId,
            onDismiss = { inputDeviceSheetSessionId = null },
            onConfirmAndResume = { chosenId ->
                controller.selectInputDevice(chosenId)
                inputDeviceSheetSessionId = null
                onBegin(deviceSheetSessionId)
            },
        )
    }
}

@Composable
private fun AndroidRecordingExportHost(
    session: RecordingSession,
    format: SessionExportFormat,
    scope: RecordingExportScope,
    estimate: SessionExportEstimate?,
    estimating: Boolean,
    exporting: Boolean,
    exportingLabel: String?,
    error: String?,
    audioExport: RecordingAudioExportState,
    onDismiss: () -> Unit,
    onFormatChange: (SessionExportFormat) -> Unit,
    onScopeChange: (RecordingExportScope) -> Unit,
    onSaveDocument: () -> Unit,
    onShareDocument: () -> Unit,
    onExportAudioSave: (RecordingExportFormat) -> Unit,
    onExportAudioShare: (RecordingExportFormat) -> Unit,
    onCancelExport: () -> Unit,
) {
    RecordingExportSheet(
        state = RecordingExportSheetState(
            visible = true,
            sessionTitle = session.title,
            durationLabel = recordingTimestamp(session.durationMs),
            segmentCount = session.segments.size,
            hasOrganized = session.organized.isNotBlank(),
            hasRaw = session.segments.isNotEmpty(),
            format = format,
            scope = scope,
            estimate = estimate,
            estimating = estimating,
            exporting = exporting,
            error = error,
            exportingLabel = exportingLabel,
        ),
        onDismiss = onDismiss,
        onFormatChange = onFormatChange,
        onScopeChange = onScopeChange,
        onSave = onSaveDocument,
        onShare = onShareDocument,
        onCancelExport = onCancelExport,
        audioExport = audioExport,
        onExportAudioSave = onExportAudioSave,
        onExportAudioShare = onExportAudioShare,
    )
}

private class CreateRecordingExportDocument : ActivityResultContract<SessionExportFile, Uri?>() {
    override fun createIntent(context: Context, input: SessionExportFile): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mimeType)
            .putExtra(Intent.EXTRA_TITLE, input.displayName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent.takeIf { resultCode == Activity.RESULT_OK }?.data
}
