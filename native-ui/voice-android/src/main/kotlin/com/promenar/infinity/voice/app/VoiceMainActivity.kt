package com.promenar.infinity.voice.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.promenar.infinity.recording.RecordingExportFile
import com.promenar.infinity.recording.RecordingExportResult
import com.promenar.infinity.recording.RecordingMessage
import com.promenar.infinity.recording.RecordingService
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingUiMessage
import com.promenar.infinity.recording.recordingUiMessageCode
import com.promenar.infinity.recording.requestAddRecordingTile
import com.promenar.infinity.util.LocaleHelper
import com.promenar.infinity.voice.runtime.EXTRA_AUTO_START_RECORDING
import com.promenar.infinity.voice.ui.InfinityVoiceApp
import com.promenar.infinity.voice.ui.VoiceAppCommand
import com.promenar.infinity.voice.ui.VoiceExportDeliveryRequest
import com.promenar.infinity.voice.ui.VoicePlatformHost
import com.promenar.infinity.voice.ui.rememberAndroidVoicePlayback
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Infinity Voice Android 单 Activity 沉浸宿主：
 * 负责系统麦克风/通知权限申请、SAF 外部音视频选择与缓存暂存、`ACTION_SEND` 分享接收、
 * 深链/快捷方式起录、7 格式导出另存为与 `FileProvider` 系统分享、以及 `RecordingService` 前台采集桥接。
 */
public class VoiceMainActivity : ComponentActivity() {

    private val app: VoiceApplication
        get() = VoiceApplication.from(this)

    private val commandsChannel = Channel<VoiceAppCommand>(Channel.BUFFERED)
    private val commandsFlow: Flow<VoiceAppCommand> = commandsChannel.receiveAsFlow()

    private var pendingCaptureSessionAfterPermission: String? = null
    private var waitingForCapturePermission: Boolean = false
    private var pendingPermissionCallbacks = mutableListOf<(Boolean) -> Unit>()
    private var notificationPermissionPromptedThisSession: Boolean = false

    private var pendingImportPickerCallback: ((File, String?) -> Unit)? = null
    private var pendingLocalModelPickerCallback: ((File, String?) -> Unit)? = null
    private var pendingBackupArchivePickerCallback: ((File, String?) -> Unit)? = null
    private var pendingBackupSaveRequest: PendingBackupSaveRequest? = null
    private var pendingExportDelivery: VoiceExportDeliveryRequest? = null
    private var activeSharedExportResult: RecordingExportResult? = null

    private val microphonePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || hasMicrophonePermission()
        val callbacks = pendingPermissionCallbacks.toList()
        pendingPermissionCallbacks.clear()
        callbacks.forEach { callback -> callback(micGranted) }

        if (waitingForCapturePermission) {
            val targetSessionId = pendingCaptureSessionAfterPermission
            waitingForCapturePermission = false
            pendingCaptureSessionAfterPermission = null
            if (micGranted) {
                startCaptureForegroundService(targetSessionId)
            } else {
                app.runtimeGraph.controller.report(
                    recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED),
                )
            }
        }
    }

    private val notificationPermissionOnlyLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Android 13+ 通知权限为可选增强，拒绝时不阻断前台麦克风录音。
    }

    private val openMediaDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val callback = pendingImportPickerCallback
        pendingImportPickerCallback = null
        if (uri == null) return@registerForActivityResult
        stageAndDispatchExternalMedia(
            uri = uri,
            fallbackMimeType = null,
            directCallback = callback,
        )
    }

    private val openLocalModelDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val callback = pendingLocalModelPickerCallback
        pendingLocalModelPickerCallback = null
        if (uri == null || callback == null) return@registerForActivityResult
        stageAndDispatchPickedFile(
            uri = uri,
            stagingDirName = MODEL_IMPORT_STAGING_DIR_NAME,
            fallbackFileName = "local-model.gguf",
            maxBytes = MAX_LOCAL_MODEL_IMPORT_BYTES,
            onStaged = callback,
        )
    }

    private val createBackupArchiveLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { targetUri: Uri? ->
        val request = pendingBackupSaveRequest
        pendingBackupSaveRequest = null
        if (request == null) return@registerForActivityResult
        if (targetUri == null) {
            runCatching { request.stagedFile.delete() }
            request.onDone(false)
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            var saved = false
            try {
                withContext(Dispatchers.IO) {
                    writeFileToContentUri(source = request.stagedFile, target = targetUri)
                }
                saved = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                saved = false
            } finally {
                runCatching { request.stagedFile.delete() }
            }
            request.onDone(saved)
        }
    }

    private val openBackupArchiveDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val callback = pendingBackupArchivePickerCallback
        pendingBackupArchivePickerCallback = null
        if (uri == null || callback == null) return@registerForActivityResult
        stageAndDispatchPickedFile(
            uri = uri,
            stagingDirName = BACKUP_IMPORT_STAGING_DIR_NAME,
            fallbackFileName = "backup.ivb",
            maxBytes = MAX_BACKUP_IMPORT_BYTES,
            onStaged = callback,
        )
    }

    private val createSingleExportDocumentLauncher = registerForActivityResult(
        CreateTypedExportDocumentContract(),
    ) { targetUri: Uri? ->
        val request = pendingExportDelivery
        pendingExportDelivery = null
        if (request == null) return@registerForActivityResult
        if (targetUri == null) {
            app.runtimeGraph.exporter.release(request.result)
            return@registerForActivityResult
        }
        val singleFile = request.result.files.singleOrNull()
        if (singleFile == null) {
            app.runtimeGraph.exporter.release(request.result)
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    writeFileToContentUri(source = singleFile.file, target = targetUri)
                }
                Toast.makeText(
                    this@VoiceMainActivity,
                    getString(R.string.voice_export_saved_single, singleFile.displayName),
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                Toast.makeText(
                    this@VoiceMainActivity,
                    R.string.voice_export_save_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                app.runtimeGraph.exporter.release(request.result)
            }
        }
    }

    private val openExportFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri: Uri? ->
        val request = pendingExportDelivery
        pendingExportDelivery = null
        if (request == null) return@registerForActivityResult
        if (treeUri == null) {
            app.runtimeGraph.exporter.release(request.result)
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            try {
                val savedCount = withContext(Dispatchers.IO) {
                    writeExportFilesToTree(files = request.result.files, treeUri = treeUri)
                }
                Toast.makeText(
                    this@VoiceMainActivity,
                    getString(R.string.voice_export_saved_multiple, savedCount),
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                Toast.makeText(
                    this@VoiceMainActivity,
                    R.string.voice_export_save_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                app.runtimeGraph.exporter.release(request.result)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, LocaleHelper.getSavedLanguage(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val runtime = app.runtimeGraph
        val coldStartParsed = if (savedInstanceState == null) {
            VoiceAndroidIntentParser.parse(intent, app.brandConfig)
        } else {
            null
        }

        setContent {
            val playback = rememberAndroidVoicePlayback()
            val platformHost = remember(playback) {
                VoicePlatformHost(
                    playback = playback,
                    onBeginCapture = ::beginCaptureWithPermission,
                    onFinishCapture = { RecordingService.finish(this@VoiceMainActivity) },
                    onDiscardCapture = { RecordingService.discard(this@VoiceMainActivity) },
                    onPickImportMediaFile = ::pickImportMediaFile,
                    onDeliverExportedFile = ::deliverExportedFile,
                    onOpenSystemMicrophoneSettings = ::openSystemAppSettings,
                    onAddQuickTile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        { requestAddRecordingTile(this@VoiceMainActivity) }
                    } else {
                        null
                    },
                    onPinShortcut = if (app.isPinShortcutSupported()) {
                        { app.requestPinStartRecordingShortcut(this@VoiceMainActivity) }
                    } else {
                        null
                    },
                    onRequestMicrophonePermission = ::requestMicrophonePermission,
                    isDesktopWindow = false,
                    onPickLocalModelFile = ::pickLocalModelFile,
                    onSaveBackupArchive = ::saveBackupArchive,
                    onPickBackupArchiveFile = ::pickBackupArchiveFile,
                )
            }

            InfinityVoiceApp(
                runtime = runtime,
                platformHost = platformHost,
                commands = commandsFlow,
                initialSessionId = coldStartParsed?.viewSessionId,
                autoStartRecording = coldStartParsed?.autoStartRecording == true,
            )
        }

        if (coldStartParsed != null) {
            dispatchNonInitialIntentActions(coldStartParsed)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val parsed = VoiceAndroidIntentParser.parse(intent, app.brandConfig)
        parsed.viewSessionId?.let { sessionId ->
            commandsChannel.trySend(VoiceAppCommand.OpenSession(sessionId))
        }
        if (parsed.autoStartRecording && app.runtimeGraph.controller.state.value.activeId == null) {
            commandsChannel.trySend(VoiceAppCommand.StartNewRecording)
        }
        dispatchNonInitialIntentActions(parsed)
    }

    override fun onDestroy() {
        if (isFinishing) {
            pendingExportDelivery?.let { app.runtimeGraph.exporter.release(it.result) }
            pendingExportDelivery = null
            activeSharedExportResult?.let { app.runtimeGraph.exporter.release(it) }
            activeSharedExportResult = null
            pendingBackupSaveRequest?.let { req ->
                runCatching { req.stagedFile.delete() }
                req.onDone(false)
            }
            pendingBackupSaveRequest = null
        }
        super.onDestroy()
    }

    private fun dispatchNonInitialIntentActions(parsed: ParsedVoiceIntent) {
        if (parsed.openImportPicker) {
            commandsChannel.trySend(VoiceAppCommand.OpenImportPicker)
        }
        val sharedUriString = parsed.sharedMediaUri
        if (sharedUriString != null) {
            stageAndDispatchExternalMedia(
                uri = Uri.parse(sharedUriString),
                fallbackMimeType = parsed.sharedMimeType,
                directCallback = null,
            )
        }
    }

    private fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun buildRequestedPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            notificationPermissionPromptedThisSession = true
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }

    private fun maybeRequestNotificationPermissionNonBlocking() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationPermissionPromptedThisSession &&
            !hasNotificationPermission()
        ) {
            notificationPermissionPromptedThisSession = true
            runCatching {
                notificationPermissionOnlyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun requestMicrophonePermission(onResult: (Boolean) -> Unit) {
        if (hasMicrophonePermission()) {
            maybeRequestNotificationPermissionNonBlocking()
            onResult(true)
            return
        }
        pendingPermissionCallbacks.add(onResult)
        microphonePermissionsLauncher.launch(buildRequestedPermissions())
    }

    private fun beginCaptureWithPermission(sessionId: String?) {
        if (hasMicrophonePermission()) {
            maybeRequestNotificationPermissionNonBlocking()
            startCaptureForegroundService(sessionId)
            return
        }
        pendingCaptureSessionAfterPermission = sessionId
        waitingForCapturePermission = true
        microphonePermissionsLauncher.launch(buildRequestedPermissions())
    }

    private fun startCaptureForegroundService(sessionId: String?) {
        try {
            RecordingService.begin(this, sessionId)
        } catch (_: IllegalStateException) {
            app.runtimeGraph.controller.report(RecordingMessage.CAPTURE_FAILED.code)
        } catch (_: SecurityException) {
            app.runtimeGraph.controller.report(RecordingMessage.CAPTURE_FAILED.code)
        }
    }

    private fun pickImportMediaFile(onPicked: (File, String?) -> Unit) {
        pendingImportPickerCallback = onPicked
        try {
            openMediaDocumentLauncher.launch(arrayOf("audio/*", "video/*"))
        } catch (_: ActivityNotFoundException) {
            pendingImportPickerCallback = null
            Toast.makeText(this, R.string.voice_export_no_target, Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickLocalModelFile(onPicked: (File, String?) -> Unit) {
        pendingLocalModelPickerCallback = onPicked
        try {
            openLocalModelDocumentLauncher.launch(arrayOf("application/octet-stream", "*/*"))
        } catch (_: ActivityNotFoundException) {
            pendingLocalModelPickerCallback = null
            Toast.makeText(this, R.string.voice_export_no_target, Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveBackupArchive(
        stagedFile: File,
        suggestedFileName: String,
        onDone: (Boolean) -> Unit,
    ) {
        pendingBackupSaveRequest?.let { previous ->
            if (previous.stagedFile != stagedFile) {
                runCatching { previous.stagedFile.delete() }
            }
            previous.onDone(false)
        }
        pendingBackupSaveRequest = PendingBackupSaveRequest(
            stagedFile = stagedFile,
            onDone = onDone,
        )
        try {
            createBackupArchiveLauncher.launch(suggestedFileName)
        } catch (_: ActivityNotFoundException) {
            pendingBackupSaveRequest = null
            runCatching { stagedFile.delete() }
            Toast.makeText(this, R.string.voice_export_no_target, Toast.LENGTH_SHORT).show()
            onDone(false)
        }
    }

    private fun pickBackupArchiveFile(onPicked: (File, String?) -> Unit) {
        pendingBackupArchivePickerCallback = onPicked
        try {
            openBackupArchiveDocumentLauncher.launch(arrayOf("application/octet-stream", "application/zip", "*/*"))
        } catch (_: ActivityNotFoundException) {
            pendingBackupArchivePickerCallback = null
            Toast.makeText(this, R.string.voice_export_no_target, Toast.LENGTH_SHORT).show()
        }
    }

    private fun stageAndDispatchPickedFile(
        uri: Uri,
        stagingDirName: String,
        fallbackFileName: String,
        maxBytes: Long,
        onStaged: (File, String?) -> Unit,
    ) {
        lifecycleScope.launch {
            try {
                val (stagedFile, displayName) = withContext(Dispatchers.IO) {
                    stageUriToPrivateCache(
                        uri = uri,
                        stagingDirName = stagingDirName,
                        fallbackFileName = fallbackFileName,
                        maxBytes = maxBytes,
                    )
                }
                onStaged(stagedFile, displayName)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                Toast.makeText(
                    this@VoiceMainActivity,
                    R.string.voice_import_read_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private suspend fun stageUriToPrivateCache(
        uri: Uri,
        stagingDirName: String,
        fallbackFileName: String,
        maxBytes: Long,
    ): Pair<File, String> = withContext(Dispatchers.IO) {
        verifyExternalUriNotPrivateStorage(uri)

        val queriedName = queryDisplayName(uri)
        val cleanLeaf = sanitizeSafLeafName(queriedName, fallbackFileName)

        val stagingRoot = File(cacheDir, stagingDirName).apply { mkdirs() }
        pruneExpiredStagingDirectories(stagingRoot)
        val slotDir = File(stagingRoot, UUID.randomUUID().toString())
        check(slotDir.mkdirs()) { "无法创建外部文件导入缓存目录" }

        val targetFile = File(slotDir, cleanLeaf)
        try {
            val inputStream = contentResolver.openInputStream(uri)
                ?: throw IOException("无法打开所选文件输入流：$uri")
            inputStream.use { input ->
                targetFile.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        copied += read
                        if (copied > maxBytes) {
                            throw IOException("所选文件体积超过上限")
                        }
                        output.write(buffer, 0, read)
                    }
                    if (copied <= 0L) {
                        throw IOException("所选文件为空")
                    }
                }
            }
            slotDir.setLastModified(System.currentTimeMillis())
            targetFile to cleanLeaf
        } catch (error: Throwable) {
            slotDir.deleteRecursively()
            throw error
        }
    }

    private fun sanitizeSafLeafName(rawName: String?, fallback: String): String {
        val leaf = rawName.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\x00-\\x1F]+"), "_")
            .trim()
        return if (leaf.isEmpty() || leaf == "." || leaf == "..") fallback else leaf.take(180)
    }

    private fun stageAndDispatchExternalMedia(
        uri: Uri,
        fallbackMimeType: String?,
        directCallback: ((File, String?) -> Unit)?,
    ) {
        lifecycleScope.launch {
            try {
                val (stagedFile, displayName) = withContext(Dispatchers.IO) {
                    stageUriToImportCache(uri = uri, fallbackMimeType = fallbackMimeType)
                }
                if (directCallback != null) {
                    directCallback(stagedFile, displayName)
                } else {
                    commandsChannel.send(
                        VoiceAppCommand.ImportExternalFile(
                            file = stagedFile,
                            displayName = displayName,
                        ),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                Toast.makeText(
                    this@VoiceMainActivity,
                    R.string.voice_import_read_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (_: UnsupportedOperationException) {
                Toast.makeText(
                    this@VoiceMainActivity,
                    R.string.voice_import_unsupported,
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (_: Throwable) {
                Toast.makeText(
                    this@VoiceMainActivity,
                    R.string.voice_import_read_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private suspend fun stageUriToImportCache(
        uri: Uri,
        fallbackMimeType: String?,
    ): Pair<File, String> = withContext(Dispatchers.IO) {
        verifyExternalUriNotPrivateStorage(uri)

        val resolvedMime = contentResolver.getType(uri)?.takeIf(String::isNotBlank) ?: fallbackMimeType
        val queriedName = queryDisplayName(uri)
        if (!VoiceAndroidIntentParser.isSupportedShareMimeType(resolvedMime, queriedName ?: uri.toString())) {
            throw UnsupportedOperationException("不支持的外部媒体类型：$resolvedMime")
        }

        val (safeStagingName, cleanDisplayName) = VoiceAndroidIntentParser.resolveImportStagingFileName(
            displayName = queriedName,
            mimeType = resolvedMime,
            fallbackUri = uri.toString(),
        )

        val stagingRoot = File(cacheDir, IMPORT_STAGING_DIR_NAME).apply { mkdirs() }
        pruneExpiredStagingDirectories(stagingRoot)
        val slotDir = File(stagingRoot, UUID.randomUUID().toString())
        check(slotDir.mkdirs()) { "无法创建外部音视频导入缓存目录" }

        val targetFile = File(slotDir, safeStagingName)
        val maxSourceBytes = RecordingStore.MAX_AUDIO_BYTES * 2L
        try {
            val inputStream = contentResolver.openInputStream(uri)
                ?: throw IOException("无法打开外部媒体输入流：$uri")
            inputStream.use { input ->
                targetFile.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        copied += read
                        if (copied > maxSourceBytes) {
                            throw IOException("导入媒体体积超过安全上限")
                        }
                        output.write(buffer, 0, read)
                    }
                    if (copied <= 0L) {
                        throw IOException("所选媒体文件为空")
                    }
                }
            }
            slotDir.setLastModified(System.currentTimeMillis())
            targetFile to cleanDisplayName
        } catch (error: Throwable) {
            slotDir.deleteRecursively()
            throw error
        }
    }

    private fun verifyExternalUriNotPrivateStorage(uri: Uri) {
        if (!uri.scheme.equals("file", ignoreCase = true)) return
        val rawPath = uri.path ?: throw SecurityException("无效的 file URI")
        val targetCanonical = File(rawPath).canonicalFile.toPath()
        val protectedRoots = listOfNotNull(
            applicationInfo?.dataDir?.let { File(it).canonicalFile.toPath() },
            filesDir.canonicalFile.toPath(),
            noBackupFilesDir.canonicalFile.toPath(),
            cacheDir.canonicalFile.toPath(),
        )
        if (protectedRoots.any { root -> targetCanonical.startsWith(root) }) {
            throw SecurityException("拒绝通过外部 file URI 访问应用私有存储")
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (!uri.scheme.equals("content", ignoreCase = true)) {
            return uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        }
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (column >= 0) {
                        val name = cursor.getString(column)?.trim()
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
    }

    private fun pruneExpiredStagingDirectories(stagingRoot: File) {
        val cutoff = System.currentTimeMillis() - STAGING_TTL_MS
        stagingRoot.listFiles().orEmpty()
            .filter { it.isDirectory && it.lastModified() < cutoff }
            .forEach { runCatching { it.deleteRecursively() } }
    }

    private fun deliverExportedFile(request: VoiceExportDeliveryRequest) {
        val files = request.result.files
        if (files.isEmpty()) {
            app.runtimeGraph.exporter.release(request.result)
            Toast.makeText(this, R.string.voice_export_save_failed, Toast.LENGTH_SHORT).show()
            return
        }
        if (request.shareDirectly) {
            shareExportedResult(request.result)
        } else {
            pendingExportDelivery?.let { previous ->
                if (previous.result.workDir != request.result.workDir) {
                    app.runtimeGraph.exporter.release(previous.result)
                }
            }
            pendingExportDelivery = request
            try {
                if (files.size == 1) {
                    createSingleExportDocumentLauncher.launch(files.single())
                } else {
                    openExportFolderLauncher.launch(null)
                }
            } catch (_: ActivityNotFoundException) {
                pendingExportDelivery = null
                app.runtimeGraph.exporter.release(request.result)
                Toast.makeText(this, R.string.voice_export_no_target, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun shareExportedResult(result: RecordingExportResult) {
        try {
            val shareIntent = buildExportShareIntent(this, result)
            val previous = activeSharedExportResult
            activeSharedExportResult = result
            if (previous != null && previous.workDir != result.workDir) {
                app.runtimeGraph.exporter.release(previous)
            }
            startActivity(
                Intent.createChooser(
                    shareIntent,
                    getString(R.string.voice_export_share_chooser),
                ),
            )
        } catch (_: ActivityNotFoundException) {
            app.runtimeGraph.exporter.release(result)
            Toast.makeText(this, R.string.voice_export_no_target, Toast.LENGTH_SHORT).show()
        } catch (_: IllegalArgumentException) {
            app.runtimeGraph.exporter.release(result)
            Toast.makeText(this, R.string.voice_export_share_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun writeFileToContentUri(source: File, target: Uri) {
        val output = contentResolver.openOutputStream(target, "wt")
            ?: throw IOException("无法打开目标输出流：$target")
        output.use { out ->
            source.inputStream().buffered().use { input ->
                input.copyTo(out)
            }
        }
    }

    private suspend fun writeExportFilesToTree(
        files: List<RecordingExportFile>,
        treeUri: Uri,
    ): Int = withContext(Dispatchers.IO) {
        val folderUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
        var count = 0
        for (exportFile in files) {
            ensureActive()
            val createdDoc = DocumentsContract.createDocument(
                contentResolver,
                folderUri,
                exportFile.mimeType,
                exportFile.displayName,
            ) ?: throw IOException("无法在所选目录创建文件：${exportFile.displayName}")
            writeFileToContentUri(source = exportFile.file, target = createdDoc)
            count++
        }
        count
    }

    private fun openSystemAppSettings() {
        val settingsIntent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(settingsIntent) }
    }

    public companion object {
        private const val IMPORT_STAGING_DIR_NAME: String = "voice-import-staging"
        private const val MODEL_IMPORT_STAGING_DIR_NAME: String = "voice-model-import-staging"
        private const val BACKUP_IMPORT_STAGING_DIR_NAME: String = "voice-backup-import-staging"
        private const val MAX_LOCAL_MODEL_IMPORT_BYTES: Long = 16L * 1024L * 1024L * 1024L
        private const val MAX_BACKUP_IMPORT_BYTES: Long = 2L * 1024L * 1024L * 1024L
        private const val STAGING_TTL_MS: Long = 24L * 60L * 60L * 1000L

        public fun createLaunchIntent(
            context: Context,
            autoStart: Boolean = false,
            viewSessionId: String? = null,
            openImportPicker: Boolean = false,
        ): Intent = Intent(context, VoiceMainActivity::class.java).apply {
            action = when {
                autoStart -> VoiceAndroidIntentParser.ACTION_START_RECORDING
                openImportPicker -> VoiceAndroidIntentParser.ACTION_OPEN_IMPORT_PICKER
                else -> Intent.ACTION_MAIN
            }
            if (autoStart) {
                putExtra(EXTRA_AUTO_START_RECORDING, true)
            }
            if (!viewSessionId.isNullOrBlank()) {
                putExtra(VoiceAndroidIntentParser.EXTRA_VIEW_SESSION, viewSessionId)
            }
            if (openImportPicker) {
                putExtra(VoiceAndroidIntentParser.EXTRA_OPEN_IMPORT_PICKER, true)
            }
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

        internal fun buildExportShareIntent(
            context: Context,
            result: RecordingExportResult,
        ): Intent {
            require(result.files.isNotEmpty()) { "导出文件列表不能为空" }
            val authority = "${context.packageName}.fileprovider"
            val uris = result.files.map { item ->
                FileProvider.getUriForFile(context, authority, item.file, item.displayName)
            }
            val mimeType = VoiceAndroidIntentParser.resolveShareMimeType(result.files.map { it.mimeType })
            val clip = ClipData.newUri(context.contentResolver, result.files.first().displayName, uris.first())
            uris.drop(1).forEach { uri -> clip.addItem(ClipData.Item(uri)) }

            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM,
                    ArrayList(uris),
                )
            }
            return intent
                .setType(mimeType)
                .putExtra(Intent.EXTRA_TITLE, result.files.first().displayName)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .also { it.clipData = clip }
        }
    }
}

private data class PendingBackupSaveRequest(
    val stagedFile: File,
    val onDone: (Boolean) -> Unit,
)

private class CreateTypedExportDocumentContract : ActivityResultContract<RecordingExportFile, Uri?>() {
    override fun createIntent(context: Context, input: RecordingExportFile): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mimeType)
            .putExtra(Intent.EXTRA_TITLE, input.displayName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent.takeIf { resultCode == Activity.RESULT_OK }?.data
}
