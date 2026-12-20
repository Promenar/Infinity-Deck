package com.promenar.infinity.voice.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.desktop.nativebridge.MacAudioBridge
import com.promenar.infinity.desktop.nativebridge.MacMicrophoneAuthStatus
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.recording.DesktopAudioCaptureSource
import com.promenar.infinity.recording.RecordingMessage
import com.promenar.infinity.recording.RecordingUiPlayback
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.createVoiceDesktopPlatformPaths
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import com.promenar.infinity.voice.runtime.createDesktopVoiceRuntimeGraph
import com.promenar.infinity.voice.ui.InfinityVoiceApp
import com.promenar.infinity.voice.ui.VoiceAppCommand
import com.promenar.infinity.voice.ui.VoicePlatformHost
import com.promenar.infinity.voice.ui.rememberDesktopVoicePlayback
import java.awt.Desktop
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Taskbar
import java.awt.desktop.AppReopenedEvent
import java.awt.desktop.AppReopenedListener
import java.awt.desktop.QuitHandler
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val DEFAULT_WINDOW_WIDTH_DP = 1180
private const val DEFAULT_WINDOW_HEIGHT_DP = 760
private const val MIN_WINDOW_WIDTH_PX = 880
private const val MIN_WINDOW_HEIGHT_PX = 600
private const val GRACEFUL_RECORDING_FINISH_TIMEOUT_MS = 4_000L

fun main(args: Array<String>) {
    enableDesktopMotionProfileIfPresent()
    val options = parseVoiceDesktopLaunchOptions(args)
    val brand = VoiceBrandConfig.fromSystemProperties()

    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", brand.displayName)

    val appIconImage = loadOrRenderVoiceAppIcon()
    installDevDockIconIfNeeded(appIconImage)

    // 预热可选 WebKit 导出原生桥；非 arm64 或无头单测环境下静默跳过，不阻断启动。
    runCatching { WkBridgeNative.load() }

    openVoiceDesktopRuntimeSession(options = options, brand = brand).use { session ->
        val runtime = session.runtime
        val commandChannel = Channel<VoiceAppCommand>(Channel.BUFFERED)
        val commandsFlow = commandChannel.receiveAsFlow()

        options.importFiles.forEach { file ->
            commandChannel.trySend(VoiceAppCommand.ImportExternalFile(file = file, displayName = file.name))
        }

        val windowFrameRef = AtomicReference<Frame?>(null)
        val sleepGuard = MacRecordingSleepGuard(enabled = !options.ephemeral)
        var trayRef: VoiceDesktopTrayController = VoiceDesktopTrayController.noop()

        try {
            application(exitProcessOnExit = false) {
                val appScope = rememberCoroutineScope()
                val windowIcon = remember(appIconImage) {
                    appIconImage.toComposeImageBitmap().let(::BitmapPainter)
                }
                var windowVisible by remember { mutableStateOf(true) }
                val quitting = remember { AtomicBoolean(false) }

                val screenState by runtime.controller.state.collectAsState()
                val traySnapshot = remember(brand.displayName, screenState, windowVisible) {
                    deriveVoiceTraySnapshot(
                        brandName = brand.displayName,
                        screenState = screenState,
                        windowVisible = windowVisible,
                    )
                }

                fun dispatchCommand(command: VoiceAppCommand) {
                    commandChannel.trySend(command)
                }

                fun showMainWindow() {
                    windowVisible = true
                    EventQueue.invokeLater {
                        windowFrameRef.get()?.let { frame ->
                            if (frame.extendedState and Frame.ICONIFIED != 0) {
                                frame.extendedState = Frame.NORMAL
                            }
                            frame.toFront()
                            frame.requestFocus()
                        }
                        if (Desktop.isDesktopSupported()) {
                            runCatching { Desktop.getDesktop().requestForeground(false) }
                        }
                    }
                }

                fun hideMainWindowToMenuBar() {
                    windowVisible = false
                }

                fun showAndDispatch(command: VoiceAppCommand) {
                    showMainWindow()
                    dispatchCommand(command)
                }

                fun requestExplicitQuit() {
                    if (!quitting.compareAndSet(false, true)) return
                    appScope.launch {
                        try {
                            awaitFinishActiveCaptureIfNeeded(runtime)
                        } finally {
                            sleepGuard.close()
                            trayRef.close()
                            session.flushPreferences()
                            exitApplication()
                        }
                    }
                }

                fun handleWindowClose() {
                    val activeRecording = runtime.controller.state.value.let { it.activeId != null || it.opening }
                    if (!options.ephemeral && (trayRef.isInstalled || activeRecording)) {
                        hideMainWindowToMenuBar()
                    } else {
                        requestExplicitQuit()
                    }
                }

                val latestShowMainWindow by rememberUpdatedState(::showMainWindow)
                val latestRequestExplicitQuit by rememberUpdatedState(::requestExplicitQuit)
                val latestDispatchCommand by rememberUpdatedState(::dispatchCommand)

                DisposableEffect(options.enableSystemTray) {
                    if (!options.enableSystemTray) {
                        return@DisposableEffect onDispose {}
                    }
                    val installed = VoiceDesktopTrayController.install(
                        initialSnapshot = traySnapshot,
                        onShowMainWindow = { EventQueue.invokeLater { latestShowMainWindow() } },
                        onToggleRecording = {
                            EventQueue.invokeLater {
                                val currentState = runtime.controller.state.value
                                val active = currentState.activeId != null || currentState.opening
                                if (!active && !isMicrophoneAlreadyAuthorized()) {
                                    // 首次授权或权限被拒时唤醒主窗口以便呈现系统提示与引导。
                                    latestShowMainWindow()
                                }
                                latestDispatchCommand(
                                    if (active) VoiceAppCommand.StopRecording else VoiceAppCommand.StartNewRecording,
                                )
                            }
                        },
                        onImportMedia = {
                            EventQueue.invokeLater {
                                latestShowMainWindow()
                                latestDispatchCommand(VoiceAppCommand.OpenImportPicker)
                            }
                        },
                        onQuit = { EventQueue.invokeLater { latestRequestExplicitQuit() } },
                    )
                    trayRef = installed
                    onDispose {
                        installed.close()
                    }
                }

                LaunchedEffect(traySnapshot) {
                    trayRef.update(traySnapshot)
                    sleepGuard.setActive(traySnapshot.isCaptureActive)
                }

                DisposableEffect(options.ephemeral) {
                    if (options.ephemeral || !Desktop.isDesktopSupported()) {
                        return@DisposableEffect onDispose {}
                    }
                    val desktop = Desktop.getDesktop()
                    val reopenListener = object : AppReopenedListener {
                        override fun appReopened(event: AppReopenedEvent?) {
                            EventQueue.invokeLater { latestShowMainWindow() }
                        }
                    }
                    runCatching { desktop.addAppEventListener(reopenListener) }

                    val quitHandler = QuitHandler { _, response ->
                        response.cancelQuit()
                        EventQueue.invokeLater { latestRequestExplicitQuit() }
                    }
                    runCatching {
                        if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
                            desktop.setQuitHandler(quitHandler)
                        }
                    }

                    onDispose {
                        runCatching { desktop.removeAppEventListener(reopenListener) }
                        runCatching {
                            if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
                                desktop.setQuitHandler(null)
                            }
                        }
                    }
                }

                Window(
                    visible = windowVisible,
                    onCloseRequest = ::handleWindowClose,
                    title = brand.displayName,
                    icon = windowIcon,
                    state = rememberWindowState(
                        size = DpSize(DEFAULT_WINDOW_WIDTH_DP.dp, DEFAULT_WINDOW_HEIGHT_DP.dp),
                    ),
                ) {
                    DisposableEffect(window) {
                        windowFrameRef.set(window)
                        window.minimumSize = Dimension(MIN_WINDOW_WIDTH_PX, MIN_WINDOW_HEIGHT_PX)
                        configureMacUnifiedTitleBar(window = window, darkTheme = options.darkTheme)
                        val dropHandle = VoiceDesktopDropTarget.attach(
                            window = window,
                            onCommand = { importCmd -> showAndDispatch(importCmd) },
                        )
                        onDispose {
                            dropHandle.close()
                            windowFrameRef.compareAndSet(window, null)
                        }
                    }

                    LaunchedEffect(options.darkTheme) {
                        applyMacWindowAppearance(window = window, darkTheme = options.darkTheme)
                    }

                    VoiceDesktopMenuBar(
                        isCaptureActive = traySnapshot.isCaptureActive,
                        onStartNewRecording = { showAndDispatch(VoiceAppCommand.StartNewRecording) },
                        onImportMedia = { showAndDispatch(VoiceAppCommand.OpenImportPicker) },
                        onExportCurrent = { showAndDispatch(VoiceAppCommand.OpenExportCurrent) },
                        onCloseWindow = ::handleWindowClose,
                        onToggleRecording = { dispatchCommand(VoiceAppCommand.ToggleRecording) },
                        onFocusSearch = { showAndDispatch(VoiceAppCommand.FocusSearch) },
                        onToggleSidebar = { showAndDispatch(VoiceAppCommand.ToggleSidebar) },
                        onOpenSettings = { showAndDispatch(VoiceAppCommand.OpenSettings) },
                    )

                    VoiceDesktopWindowHost(
                        window = window,
                        runtime = runtime,
                        commands = commandsFlow,
                        options = options,
                    )
                }
            }
        } finally {
            sleepGuard.close()
            trayRef.close()
        }
    }
}

@Composable
private fun FrameWindowScope.VoiceDesktopMenuBar(
    isCaptureActive: Boolean,
    onStartNewRecording: () -> Unit,
    onImportMedia: () -> Unit,
    onExportCurrent: () -> Unit,
    onCloseWindow: () -> Unit,
    onToggleRecording: () -> Unit,
    onFocusSearch: () -> Unit,
    onToggleSidebar: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    MenuBar {
        Menu("文件") {
            Item("新建录音", shortcut = KeyShortcut(Key.N, meta = true), onClick = onStartNewRecording)
            Item("导入音视频…", shortcut = KeyShortcut(Key.I, meta = true), onClick = onImportMedia)
            Item("导出当前录音…", shortcut = KeyShortcut(Key.E, meta = true), onClick = onExportCurrent)
            Separator()
            Item("关闭窗口", shortcut = KeyShortcut(Key.W, meta = true), onClick = onCloseWindow)
        }
        Menu("录音") {
            Item(
                if (isCaptureActive) "停止录音" else "开始录音",
                shortcut = KeyShortcut(Key.R, meta = true, shift = true),
                onClick = onToggleRecording,
            )
        }
        Menu("视图") {
            Item("搜索录音", shortcut = KeyShortcut(Key.K, meta = true), onClick = onFocusSearch)
            Item("切换侧边栏", shortcut = KeyShortcut(Key.Backslash, meta = true), onClick = onToggleSidebar)
            Separator()
            Item("设置…", shortcut = KeyShortcut(Key.Comma, meta = true), onClick = onOpenSettings)
        }
    }
}

@Composable
private fun VoiceDesktopWindowHost(
    window: Frame,
    runtime: VoiceRuntimeGraph,
    commands: Flow<VoiceAppCommand>,
    options: VoiceDesktopLaunchOptions,
) {
    val scope = rememberCoroutineScope()
    val playback = rememberDesktopVoicePlayback()

    DisposableEffect(playback) {
        onDispose { playback.release() }
    }

    val platformHost = remember(runtime, playback, window, scope) {
        buildDesktopVoicePlatformHost(
            window = window,
            runtime = runtime,
            playback = playback,
            scope = scope,
        )
    }

    InfinityVoiceApp(
        runtime = runtime,
        platformHost = platformHost,
        commands = commands,
        initialSessionId = options.initialSessionId,
        autoStartRecording = options.autoStartRecording,
        darkTheme = options.darkTheme,
        useDynamicColor = false,
    )
}

private fun buildDesktopVoicePlatformHost(
    window: Frame,
    runtime: VoiceRuntimeGraph,
    playback: RecordingUiPlayback,
    scope: CoroutineScope,
): VoicePlatformHost = VoicePlatformHost(
    playback = playback,
    onBeginCapture = { sessionId ->
        scope.launch {
            val granted = withContext(Dispatchers.IO) {
                checkOrRequestDesktopMicrophonePermission()
            }
            if (!granted) {
                runtime.controller.report(RecordingMessage.CAPTURE_FAILED.code)
                return@launch
            }
            val hasInputDevice = withContext(Dispatchers.IO) {
                runCatching { DesktopAudioCaptureSource.listInputDevices().isNotEmpty() }.getOrDefault(true)
            }
            if (!hasInputDevice) {
                runtime.controller.report(RecordingMessage.CAPTURE_FAILED.code)
                return@launch
            }
            runtime.controller.capture(sessionId) {}
        }
    },
    onFinishCapture = {
        runtime.controller.finish {}
    },
    onDiscardCapture = {
        runtime.controller.discardCapture {}
    },
    onPickImportMediaFile = { onPicked ->
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                VoiceDesktopFileDialogs.pickImportMediaFile(parentWindow = window)
            }
            if (picked != null) {
                onPicked(picked, picked.name)
            }
        }
    },
    onDeliverExportedFile = { request ->
        val snapshot = runCatching {
            VoiceDesktopFileDialogs.snapshotExportResult(
                result = request.result,
                cacheRootDir = runtime.paths.cacheDir,
            )
        }.getOrNull()
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    VoiceDesktopFileDialogs.deliverExportedFiles(
                        parentWindow = window,
                        request = request,
                        stagedFiles = snapshot?.files ?: request.result.files,
                        revealInFinderAfterSave = true,
                    )
                }
            } finally {
                snapshot?.close()
                runtime.exporter.release(request.result)
            }
        }
    },
    onOpenSystemMicrophoneSettings = {
        scope.launch(Dispatchers.IO) {
            VoiceDesktopFileDialogs.openSystemMicrophoneSettings()
        }
    },
    onAddQuickTile = null,
    onPinShortcut = null,
    onRequestMicrophonePermission = { onResult ->
        scope.launch {
            val granted = withContext(Dispatchers.IO) {
                checkOrRequestDesktopMicrophonePermission()
            }
            onResult(granted)
        }
    },
    isDesktopWindow = true,
    onPickLocalModelFile = { onPicked ->
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                VoiceDesktopFileDialogs.pickLocalModelFile(parentWindow = window)
            }
            if (picked != null) {
                onPicked(picked, picked.name)
            }
        }
    },
    onSaveBackupArchive = { stagedFile, suggestedFileName, onDone ->
        scope.launch {
            val saved = try {
                withContext(Dispatchers.IO) {
                    VoiceDesktopFileDialogs.saveBackupArchiveFile(
                        parentWindow = window,
                        stagedFile = stagedFile,
                        suggestedFileName = suggestedFileName,
                        revealInFinderAfterSave = true,
                    )
                }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { stagedFile.delete() }
            }
            onDone(saved != null)
        }
    },
    onPickBackupArchiveFile = { onPicked ->
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                VoiceDesktopFileDialogs.pickBackupArchiveFile(parentWindow = window)
            }
            if (picked != null) {
                onPicked(picked, picked.name)
            }
        }
    },
)

private fun isMicrophoneAlreadyAuthorized(): Boolean {
    if (!MacAudioBridge.isAvailable) return true
    return MacAudioBridge.authorizationStatus() == MacMicrophoneAuthStatus.AUTHORIZED
}

/**
 * 在 IO 线程核验并按需请求 macOS 原生麦克风权限：
 * - `AUTHORIZED` 直接放行；
 * - `NOT_DETERMINED` 调用 `AVCaptureDevice.requestAccessForMediaType` 触发系统授权弹窗；
 * - `DENIED` / `RESTRICTED` 返回 `false`；
 * - `UNAVAILABLE`（非 Apple Silicon 回退 JavaSound 时）按输入设备可用性兜底。
 */
private fun checkOrRequestDesktopMicrophonePermission(): Boolean {
    val initial = DesktopAudioCaptureSource.microphoneAuthorizationStatus()
    return when (initial) {
        MacMicrophoneAuthStatus.AUTHORIZED -> true
        MacMicrophoneAuthStatus.NOT_DETERMINED -> {
            DesktopAudioCaptureSource.requestMicrophoneAuthorization() ||
                DesktopAudioCaptureSource.microphoneAuthorizationStatus() == MacMicrophoneAuthStatus.AUTHORIZED
        }
        MacMicrophoneAuthStatus.DENIED,
        MacMicrophoneAuthStatus.RESTRICTED -> false
        MacMicrophoneAuthStatus.UNAVAILABLE -> {
            runCatching { DesktopAudioCaptureSource.listInputDevices().isNotEmpty() }.getOrDefault(true)
        }
    }
}

private suspend fun awaitFinishActiveCaptureIfNeeded(runtime: VoiceRuntimeGraph) {
    val currentState = runtime.controller.state.value
    if (currentState.activeId == null && !currentState.opening) return
    withTimeoutOrNull(GRACEFUL_RECORDING_FINISH_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            runtime.controller.finish {
                if (continuation.isActive) {
                    continuation.resume(Unit)
                }
            }
        }
    }
}

private fun configureMacUnifiedTitleBar(window: Frame, darkTheme: Boolean?) {
    val jFrame = window as? javax.swing.JFrame ?: return
    jFrame.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
    jFrame.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
    jFrame.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
    applyMacWindowAppearance(window = window, darkTheme = darkTheme)
}

private fun applyMacWindowAppearance(window: Frame, darkTheme: Boolean?) {
    val jFrame = window as? javax.swing.JFrame ?: return
    val appearance = when (darkTheme) {
        true -> "NSAppearanceNameDarkAqua"
        false -> "NSAppearanceNameAqua"
        null -> null
    }
    jFrame.rootPane.putClientProperty("apple.awt.windowAppearance", appearance)
}

private fun loadOrRenderVoiceAppIcon(): java.awt.image.BufferedImage = runCatching {
    val resourceStream = Thread.currentThread().contextClassLoader
        ?.getResourceAsStream("icons/infinity-voice-512.png")
        ?: VoiceDesktopLaunchOptions::class.java.getResourceAsStream("/icons/infinity-voice-512.png")
    resourceStream?.use(ImageIO::read)
}.getOrNull() ?: renderVoiceDesktopAppIconImage(sizePx = 512)

private fun installDevDockIconIfNeeded(appIconImage: java.awt.image.BufferedImage) {
    if (GraphicsEnvironment.isHeadless() || !System.getProperty("jpackage.app-path").isNullOrBlank()) {
        return
    }
    runCatching {
        if (Taskbar.isTaskbarSupported()) {
            val taskbar = Taskbar.getTaskbar()
            if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                taskbar.iconImage = appIconImage
            }
        }
    }
}

/**
 * 托管 [VoiceRuntimeGraph] 生命周期、偏好同步刷盘以及 `--ephemeral` 临时目录自动回收。
 */
private class VoiceDesktopRuntimeSession(
    val runtime: VoiceRuntimeGraph,
    private val autoEphemeralDir: File?,
) : Closeable {
    private val closed = AtomicBoolean(false)
    private val shutdownHook = Thread(
        { closeInternal(fromHook = true) },
        "infinity-voice-desktop-shutdown",
    )

    init {
        runCatching { Runtime.getRuntime().addShutdownHook(shutdownHook) }
    }

    fun flushPreferences() {
        runCatching {
            (runtime.preferences as? DesktopKeyValueStoreFactory)?.flushPendingWrites()
        }
    }

    override fun close() {
        closeInternal(fromHook = false)
    }

    private fun closeInternal(fromHook: Boolean) {
        if (!closed.compareAndSet(false, true)) return
        if (!fromHook) {
            runCatching { Runtime.getRuntime().removeShutdownHook(shutdownHook) }
        }
        flushPreferences()
        runCatching { runtime.close() }
        flushPreferences()
        autoEphemeralDir?.let { dir ->
            runCatching { dir.deleteRecursively() }
        }
    }
}

private fun enableDesktopMotionProfileIfPresent() {
    runCatching {
        val motionClass = Class.forName("com.promenar.infinity.ui.theme.InfinityMotion")
        val instance = motionClass.getField("INSTANCE").get(null)
        motionClass.getMethod("setDesktopProfile", Boolean::class.javaPrimitiveType).invoke(instance, true)
    }
}

private fun openVoiceDesktopRuntimeSession(
    options: VoiceDesktopLaunchOptions,
    brand: VoiceBrandConfig,
): VoiceDesktopRuntimeSession {
    val autoEphemeralDir = if (options.ephemeral && options.baseDir == null) {
        Files.createTempDirectory("infinity-voice-desktop-ephemeral-").toFile()
    } else {
        null
    }
    val resolvedBaseDir = options.baseDir ?: autoEphemeralDir
    val platformPaths = if (resolvedBaseDir != null) {
        val appPaths = DesktopAppPaths.fromBaseDir(resolvedBaseDir)
        appPaths.ensureCreated()
        DesktopPlatformPaths(appPaths)
    } else {
        createVoiceDesktopPlatformPaths().also { paths ->
            listOf(paths.dataDir, paths.cacheDir, paths.noBackupFilesDir, paths.recordingsDir, paths.prefsDir)
                .forEach { dir -> Files.createDirectories(dir.toPath()) }
        }
    }
    val preferences = DesktopKeyValueStoreFactory(
        File(platformPaths.filesDir, "preferences").apply { mkdirs() },
    )

    val runtime = try {
        if (options.ephemeral) {
            createDesktopVoiceRuntimeGraph(
                brand = brand,
                paths = platformPaths,
                preferences = preferences,
                secrets = InMemoryVoiceSecretStore(),
            )
        } else {
            createDesktopVoiceRuntimeGraph(
                brand = brand,
                paths = platformPaths,
                preferences = preferences,
            )
        }
    } catch (failure: Throwable) {
        autoEphemeralDir?.let { dir -> runCatching { dir.deleteRecursively() } }
        throw failure
    }

    return VoiceDesktopRuntimeSession(
        runtime = runtime,
        autoEphemeralDir = autoEphemeralDir,
    )
}

/** 一次性验收沙箱专用的进程内内存密钥存储，避免写入或弹窗访问本机系统钥匙串。 */
internal class InMemoryVoiceSecretStore : SecretStore {
    private val entries = ConcurrentHashMap<SecretId, ByteArray>()
    private val revision = MutableStateFlow(0L)
    private val listeners = CopyOnWriteArrayList<(SecretId) -> Unit>()

    override val changes = revision.asStateFlow()

    override fun put(id: SecretId, value: ByteArray) {
        entries.put(id, value.copyOf())?.fill(0)
        notifyChanged(id)
    }

    override fun get(id: SecretId): ByteArray? = entries[id]?.copyOf()

    override fun contains(id: SecretId): Boolean = entries.containsKey(id)

    override fun remove(id: SecretId) {
        val removed = entries.remove(id)
        if (removed != null) {
            removed.fill(0)
            notifyChanged(id)
        }
    }

    override fun ids(): Set<SecretId> = entries.keys.toSet()

    override fun observeChanges(listener: (SecretId) -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }

    private fun notifyChanged(id: SecretId) {
        revision.value += 1L
        listeners.forEach { listener -> runCatching { listener(id) } }
    }
}

/**
 * macOS 后台菜单栏录音休眠防护：
 * 录音进行中通过系统内置 `/usr/bin/caffeinate -i -w <pid>` 声明防空闲睡眠断言（绑定当前 JVM PID，崩溃亦由内核自动回收）。
 */
private class MacRecordingSleepGuard(
    private val enabled: Boolean,
) : Closeable {
    private val lock = Any()
    private var activeProcess: Process? = null
    private var closed = false

    fun setActive(recording: Boolean) {
        if (!enabled || GraphicsEnvironment.isHeadless()) return
        if (!System.getProperty("os.name", "").startsWith("Mac")) return
        synchronized(lock) {
            if (closed) return
            if (recording) {
                if (activeProcess?.isAlive == true) return
                val jvmPid = runCatching { ProcessHandle.current().pid() }.getOrNull() ?: return
                activeProcess = runCatching {
                    ProcessBuilder("/usr/bin/caffeinate", "-i", "-w", jvmPid.toString())
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start()
                }.getOrNull()
            } else {
                stopLocked()
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            closed = true
            stopLocked()
        }
    }

    private fun stopLocked() {
        val proc = activeProcess
        activeProcess = null
        if (proc != null && proc.isAlive) {
            runCatching { proc.destroy() }
        }
    }
}
