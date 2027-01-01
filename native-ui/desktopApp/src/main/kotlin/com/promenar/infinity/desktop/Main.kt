package com.promenar.infinity.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.promenar.infinity.desktop.dragdrop.DesktopWindowDropTarget
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.screensaver.DesktopOledScreensaverHost
import com.promenar.infinity.desktop.shell.DesktopVerificationSeedResult
import com.promenar.infinity.desktop.shell.ProvideDesktopLocaleEnvironment
import com.promenar.infinity.desktop.shell.applyDesktopThemeMode
import com.promenar.infinity.desktop.ui.DesktopAppRoot
import com.promenar.infinity.desktop.ui.DesktopRootUiState
import com.promenar.infinity.desktop.ui.DesktopWorkspace
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.ui.common.DesktopDropRegistry
import com.promenar.infinity.ui.common.LocalDesktopDropRegistry
import com.promenar.infinity.ui.common.enableDesktopNewTextContextMenu
import com.promenar.infinity.ui.screensaver.LocalOledScreensaverPreviewLauncher
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.awt.Color as AwtColor
import java.awt.Component
import java.awt.Container
import java.awt.Desktop
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.Frame
import java.awt.Taskbar
import java.awt.desktop.AppReopenedEvent
import java.awt.desktop.AppReopenedListener
import java.awt.desktop.QuitHandler
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.nio.file.Files
import java.util.Locale
import javax.imageio.ImageIO
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlin.system.exitProcess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skiko.SkiaLayer

internal data class DesktopLaunchOptions(
    val renderOutputDir: File? = null,
    val renderAdeOutputDir: File? = null,
    val baseDir: File? = null,
    val ephemeral: Boolean = false,
    val verificationFixture: Boolean = false,
    val initialWorkspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    val workspaceExplicit: Boolean = false,
    val forceLight: Boolean = false,
)

internal fun parseDesktopLaunchOptions(
    args: Array<String>,
    systemProperties: (String) -> String? = { key -> System.getProperty(key) },
): DesktopLaunchOptions {
    var renderOutputDir: File? = null
    var renderAdeOutputDir: File? = null
    var baseDirPath: String? = systemProperties("infinity.desktop.baseDir")?.trim()?.takeIf { it.isNotEmpty() }
    var ephemeral = systemProperties("infinity.desktop.ephemeral")?.equals("true", ignoreCase = true) == true
    var verificationFixture =
        systemProperties("infinity.desktop.verificationFixture")?.equals("true", ignoreCase = true) == true
    var workspaceRaw: String? = systemProperties("infinity.desktop.workspace")?.trim()?.takeIf { it.isNotEmpty() }
    var forceLight = systemProperties("infinity.desktop.light")?.equals("true", ignoreCase = true) == true

    var index = 0
    while (index < args.size) {
        val arg = args[index]
        when {
            arg == "--render-prototypes" || arg == "--render-verification" -> {
                val path = args.getOrNull(index + 1)
                require(!path.isNullOrBlank() && !path.startsWith("--")) { "请为无头渲染参数指定输出目录" }
                renderOutputDir = File(path)
                index += 2
            }
            arg == "--render-ade-verification" -> {
                val path = args.getOrNull(index + 1)
                require(!path.isNullOrBlank() && !path.startsWith("--")) { "请为 --render-ade-verification 指定输出目录" }
                renderAdeOutputDir = File(path)
                index += 2
            }
            arg == "--base-dir" -> {
                val path = args.getOrNull(index + 1)
                require(!path.isNullOrBlank() && !path.startsWith("--")) { "请为 --base-dir 指定有效的数据根目录" }
                baseDirPath = path.trim()
                index += 2
            }
            arg.startsWith("--base-dir=") -> {
                val path = arg.substringAfter("--base-dir=").trim()
                require(path.isNotEmpty()) { "请为 --base-dir 指定有效的数据根目录" }
                baseDirPath = path
                index += 1
            }
            arg == "--ephemeral" -> {
                ephemeral = true
                index += 1
            }
            arg == "--verification-fixture" -> {
                verificationFixture = true
                index += 1
            }
            arg == "--workspace" -> {
                val value = args.getOrNull(index + 1)
                require(!value.isNullOrBlank() && !value.startsWith("--")) {
                    "请为 --workspace 指定有效工作区（chat|theater|library|recording|settings|sync）"
                }
                workspaceRaw = value.trim()
                index += 2
            }
            arg.startsWith("--workspace=") -> {
                val value = arg.substringAfter("--workspace=").trim()
                require(value.isNotEmpty()) {
                    "请为 --workspace 指定有效工作区（chat|theater|library|recording|settings|sync）"
                }
                workspaceRaw = value
                index += 1
            }
            arg == "--light" -> {
                forceLight = true
                index += 1
            }
            else -> {
                index += 1
            }
        }
    }

    val workspaceExplicit = workspaceRaw != null
    val workspace = workspaceRaw?.let(::parseDesktopWorkspaceOption) ?: DesktopWorkspace.CHAT
    return DesktopLaunchOptions(
        renderOutputDir = renderOutputDir,
        renderAdeOutputDir = renderAdeOutputDir,
        baseDir = baseDirPath?.let { File(it) },
        ephemeral = ephemeral,
        verificationFixture = verificationFixture,
        initialWorkspace = workspace,
        workspaceExplicit = workspaceExplicit,
        forceLight = forceLight,
    )
}

private fun loadDesktopAppIconImage(): java.awt.image.BufferedImage? = runCatching {
    val stream = Thread.currentThread().contextClassLoader
        ?.getResourceAsStream("icons/infinity-deck-512.png")
        ?: DesktopLaunchOptions::class.java.getResourceAsStream("/icons/infinity-deck-512.png")
    stream?.use { ImageIO.read(it) }
}.getOrNull()

private fun parseDesktopWorkspaceOption(raw: String): DesktopWorkspace = when (raw.lowercase(Locale.US)) {
    "chat" -> DesktopWorkspace.CHAT
    "theater" -> DesktopWorkspace.THEATER
    "library" -> DesktopWorkspace.LIBRARY
    "recording" -> DesktopWorkspace.RECORDING
    "settings" -> DesktopWorkspace.SETTINGS
    "sync" -> DesktopWorkspace.SYNC
    else -> throw IllegalArgumentException(
        "不支持的 --workspace 参数「$raw」，可选值：chat|theater|library|recording|settings|sync",
    )
}

fun main(args: Array<String>) {
    InfinityMotion.desktopProfile = true
    DesktopImageLoader.install()
    val options = parseDesktopLaunchOptions(args)
    options.renderOutputDir?.let { outputDir ->
        System.setProperty("java.awt.headless", "true")
        renderDesktopPrototypes(outputDir)
        exitProcess(0)
    }
    options.renderAdeOutputDir?.let { outputDir ->
        System.setProperty("java.awt.headless", "true")
        renderDesktopAdeVerificationScreens(outputDir)
        exitProcess(0)
    }

    enableDesktopNewTextContextMenu()
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", "Infinity Deck")
    val appIconImage = loadDesktopAppIconImage()
    // 打包后的 .app 由 macOS 原生读取 CFBundleIconFile（多分辨率 .icns）；仅在开发直跑（无 jpackage.app-path）时补设 Dock 图标。
    if (appIconImage != null && System.getProperty("jpackage.app-path").isNullOrBlank()) {
        runCatching {
            if (Taskbar.isTaskbarSupported()) {
                val taskbar = Taskbar.getTaskbar()
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    taskbar.iconImage = appIconImage
                }
            }
        }
    }
    // 仅在窗前同步加载 MacChromeBridge 支撑首帧透明标题栏与红绿灯；WkBridgeNative / MacPtyBridge 下沉至 Stage 2 后台并行加载。
    MacChromeBridge.load()

    // 若指定 --ephemeral 或 --verification-fixture 且未显式提供 --base-dir，自动分配隔离临时目录，退出后清理。
    val useEphemeral = options.ephemeral || options.verificationFixture
    val autoEphemeralDir: File? = if (useEphemeral && options.baseDir == null) {
        Files.createTempDirectory("infinity-desktop-ephemeral-").toFile()
    } else {
        null
    }
    val resolvedBaseDir = options.baseDir ?: autoEphemeralDir
    val paths = resolvedBaseDir?.let { DesktopAppPaths.fromBaseDir(it) } ?: DesktopAppPaths.default()
    val deferStage2 = !options.verificationFixture
    val graph = if (useEphemeral) {
        DesktopAppGraph.createEphemeral(paths, deferStage2 = deferStage2, loadNativeBridges = true)
    } else {
        DesktopAppGraph.create(paths, deferStage2 = deferStage2, loadNativeBridges = true)
    }

    try {
        graph.use { activeGraph ->
            val seedResult: DesktopVerificationSeedResult? = if (options.verificationFixture) {
                DesktopVerificationSeeder.seed(activeGraph)
            } else {
                null
            }
            if (options.forceLight) {
                applyDesktopThemeMode(activeGraph, dark = false)
            }
            val bypassOnboarding = options.verificationFixture || options.workspaceExplicit
            val keepAlive = DesktopKeepAliveController(activeGraph, enableNativeTray = !useEphemeral)
            keepAlive.start()
            try {
                application(exitProcessOnExit = false) {
                    val windowIcon = remember(appIconImage) {
                        appIconImage?.toComposeImageBitmap()?.let(::BitmapPainter)
                    }
                    var windowVisible by remember { mutableStateOf(true) }
                    var showQuitDialog by remember { mutableStateOf(false) }
                    var quitCheckInProgress by remember { mutableStateOf(false) }
                    val quitScope = rememberCoroutineScope()
                    var trayNewChatTrigger by remember { mutableIntStateOf(0) }
                    var manualScreensaverTriggerSeq by remember { mutableIntStateOf(0) }
                    var screensaverNativeWakeSeq by remember { mutableIntStateOf(0) }
                    var externalOpenSessionRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
                    var externalOpenSettingsRouteRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
                    var externalSeq by remember { mutableIntStateOf(0) }

                    fun showMainWindow() {
                        windowVisible = true
                        keepAlive.windowHidden = false
                        MacChromeBridge.activate()
                        MacChromeBridge.setTrafficLights(12.0, 14.0)
                    }

                    fun hideMainWindow() {
                        showQuitDialog = false
                        windowVisible = false
                        keepAlive.windowHidden = true
                        MacChromeBridge.hideWindow()
                    }

                    fun performQuit() {
                        showQuitDialog = false
                        keepAlive.close()
                        exitApplication()
                    }

                    fun requestExplicitQuit() {
                        if (useEphemeral) {
                            performQuit()
                            return
                        }
                        if (showQuitDialog || quitCheckInProgress) return
                        quitCheckInProgress = true
                        quitScope.launch {
                            try {
                                if (keepAlive.shouldConfirmQuit()) {
                                    showMainWindow()
                                    showQuitDialog = true
                                } else {
                                    performQuit()
                                }
                            } finally {
                                quitCheckInProgress = false
                            }
                        }
                    }

                    fun handleWindowClose() {
                        if (!useEphemeral && activeGraph.settingsStore.state.value.keepRunningInBackground) {
                            hideMainWindow()
                        } else {
                            requestExplicitQuit()
                        }
                    }

                    val currentShowMainWindow by rememberUpdatedState(::showMainWindow)
                    val currentRequestExplicitQuit by rememberUpdatedState(::requestExplicitQuit)

                    DisposableEffect(useEphemeral) {
                        if (useEphemeral || !Desktop.isDesktopSupported()) {
                            return@DisposableEffect onDispose {}
                        }
                        val desktop = Desktop.getDesktop()
                        val reopenListener = object : AppReopenedListener {
                            override fun appReopened(e: AppReopenedEvent?) {
                                EventQueue.invokeLater { currentShowMainWindow() }
                            }
                        }
                        runCatching { desktop.addAppEventListener(reopenListener) }
                        val quitHandler = QuitHandler { _, response ->
                            response.cancelQuit()
                            EventQueue.invokeLater { currentRequestExplicitQuit() }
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

                    LaunchedEffect(keepAlive) {
                        keepAlive.commands.collect { cmd ->
                            when (cmd) {
                                DesktopHostCommand.StartScreensaver -> {
                                    manualScreensaverTriggerSeq += 1
                                }
                                DesktopHostCommand.ScreensaverWake -> {
                                    screensaverNativeWakeSeq += 1
                                }
                                DesktopHostCommand.ShowWindow -> showMainWindow()
                                DesktopHostCommand.NewChat -> {
                                    showMainWindow()
                                    trayNewChatTrigger += 1
                                }
                                DesktopHostCommand.OpenBackgroundSettings -> {
                                    showMainWindow()
                                    externalSeq += 1
                                    externalOpenSettingsRouteRequest = NavDestinations.BACKGROUND_ACTIVITY to externalSeq
                                }
                                is DesktopHostCommand.OpenSession -> {
                                    showMainWindow()
                                    externalSeq += 1
                                    externalOpenSessionRequest = cmd.sessionId to externalSeq
                                }
                                DesktopHostCommand.RequestQuit -> requestExplicitQuit()
                            }
                        }
                    }

                    DesktopOledScreensaverHost(
                        graph = activeGraph,
                        autoIdleEnabled = !useEphemeral,
                        manualTriggerSeq = manualScreensaverTriggerSeq,
                        nativeWakeSeq = screensaverNativeWakeSeq,
                        onFocusMainWindow = ::showMainWindow,
                    )

                    Window(
                        visible = windowVisible,
                        onCloseRequest = ::handleWindowClose,
                        title = "Infinity Deck",
                        icon = windowIcon,
                        state = rememberWindowState(size = DpSize(1440.dp, 900.dp)),
                    ) {
                        val localeTag by activeGraph.platformServices.localeController.languageTag.collectAsState()
                        val localeKey = remember(localeTag) {
                            activeGraph.platformServices.localeController.currentLocale().toLanguageTag()
                        }
                        val strings = androidx.compose.runtime.key(localeKey) { desktopShellStrings() }
                        LaunchedEffect(strings.title) {
                            window.title = strings.title
                        }
                        ProvideDesktopLocaleEnvironment(
                            localeController = activeGraph.platformServices.localeController,
                            recreateSubtreeOnChange = false,
                        ) {
                            DesktopWindowContent(
                                graph = activeGraph,
                                strings = strings,
                                initialWorkspace = options.initialWorkspace,
                                bypassOnboarding = bypassOnboarding,
                                initialSessionId = seedResult?.primarySessionId,
                                initialTheaterRoomId = seedResult?.primaryTheaterRoomId,
                                windowVisible = windowVisible,
                                keepAliveSnapshot = keepAlive.snapshot,
                                externalNewChatTrigger = trayNewChatTrigger,
                                externalOpenSessionRequest = externalOpenSessionRequest,
                                externalOpenSettingsRouteRequest = externalOpenSettingsRouteRequest,
                                showQuitDialog = showQuitDialog,
                                onDismissQuitDialog = { showQuitDialog = false },
                                onHideToBackgroundFromQuit = ::hideMainWindow,
                                onConfirmQuit = ::performQuit,
                                onStartScreensaver = { manualScreensaverTriggerSeq += 1 },
                                close = ::handleWindowClose,
                            )
                        }
                    }
                }
            } finally {
                keepAlive.close()
            }
        }
    } finally {
        autoEphemeralDir?.deleteRecursively()
    }
}

private data class VerificationShot(
    val filename: String,
    val workspace: DesktopWorkspace,
    val dark: Boolean = true,
)

private val seededVerificationShots = listOf(
    VerificationShot("chat-dark.png", DesktopWorkspace.CHAT, dark = true),
    VerificationShot("chat-light.png", DesktopWorkspace.CHAT, dark = false),
    VerificationShot("theater-dark.png", DesktopWorkspace.THEATER, dark = true),
    VerificationShot("library-dark.png", DesktopWorkspace.LIBRARY, dark = true),
    VerificationShot("recording-dark.png", DesktopWorkspace.RECORDING, dark = true),
    VerificationShot("sync-dark.png", DesktopWorkspace.SYNC, dark = true),
    VerificationShot("settings-dark.png", DesktopWorkspace.SETTINGS, dark = true),
)

/**
 * 使用真实临时 Room 数据库与真实生产级 `DesktopAppRoot` 导出 8 张 Retina 2x (2880×1800) 验收截图：
 * `onboarding-dark.png`（纯净未播种冷启动引导页）+ 7 张真实数据主工作区视图。
 */
@OptIn(ExperimentalComposeUiApi::class)
fun renderDesktopPrototypes(outputDir: File) {
    DesktopImageLoader.install()
    Files.createDirectories(outputDir.toPath())
    val previousLocale = Locale.getDefault()
    val stagingDir = Files.createTempDirectory("infinity-desktop-verify-").toFile()
    try {
        // 1. 纯净未播种冷启动实例导出真实共享初始化向导截图（显式通过 localeController 切换 "zh" 验收运行时语言切换路径）
        val onboardingDir = stagingDir.resolve("onboarding")
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(onboardingDir)).use { onboardingGraph ->
            onboardingGraph.platformServices.localeController.applyLanguage("zh")
            applyDesktopThemeMode(onboardingGraph, dark = true)
            val png = renderDesktopScenePng {
                DesktopAppRoot(
                    graph = onboardingGraph,
                    uiState = DesktopRootUiState(workspace = DesktopWorkspace.CHAT),
                    onUiStateChange = {},
                    forceOnboarding = true,
                )
            }
            outputDir.resolve("onboarding-dark.png").writeBytes(png)
        }

        // 2. 写入真实演示实体，导出全部 7 张工作区生产 UI 截图
        val seededDir = stagingDir.resolve("seeded")
        DesktopVerificationSeeder.seedAndRun(seededDir) { graph, seed ->
            graph.platformServices.localeController.applyLanguage("zh")
            for (shot in seededVerificationShots) {
                applyDesktopThemeMode(graph, dark = shot.dark)
                val uiState = DesktopRootUiState(workspace = shot.workspace)
                val png = renderDesktopScenePng {
                    DesktopAppRoot(
                        graph = graph,
                        uiState = uiState,
                        onUiStateChange = {},
                        bypassOnboarding = true,
                        initialSessionId = seed.primarySessionId.takeIf { shot.workspace == DesktopWorkspace.CHAT },
                        initialTheaterRoomId = seed.primaryTheaterRoomId.takeIf { shot.workspace == DesktopWorkspace.THEATER },
                    )
                }
                outputDir.resolve(shot.filename).writeBytes(png)
            }
        }
    } finally {
        Locale.setDefault(previousLocale)
        stagingDir.deleteRecursively()
    }
}

/** 渲染桌面端 ADE 升级新增界面（沙箱目录配置、后台保活控制、退出确认弹窗）的 Retina 2x 视觉验收帧。 */
@OptIn(ExperimentalComposeUiApi::class)
fun renderDesktopAdeVerificationScreens(outputDir: File) {
    DesktopImageLoader.install()
    Files.createDirectories(outputDir.toPath())
    val previousLocale = Locale.getDefault()
    val stagingDir = Files.createTempDirectory("infinity-desktop-ade-verify-").toFile()
    try {
        DesktopVerificationSeeder.seedAndRun(stagingDir.resolve("seeded")) { graph, seed ->
            graph.platformServices.localeController.applyLanguage("zh")
            val activeSnap = MutableStateFlow(
                DesktopKeepAliveSnapshot(
                    activeGenerations = 1,
                    runningJobs = 2,
                    pendingApprovals = 1,
                    enabledSchedules = 3,
                    isRecording = false,
                    keepAliveAsserted = true,
                ),
            )
            val targets = listOf(
                Triple("settings-sandbox-dark.png", true, NavDestinations.DESKTOP_SANDBOX),
                Triple("settings-sandbox-light.png", false, NavDestinations.DESKTOP_SANDBOX),
                Triple("settings-background-dark.png", true, NavDestinations.BACKGROUND_ACTIVITY),
            )
            for ((filename, dark, route) in targets) {
                applyDesktopThemeMode(graph, dark = dark)
                val png = renderDesktopScenePng {
                    DesktopAppRoot(
                        graph = graph,
                        uiState = DesktopRootUiState(workspace = DesktopWorkspace.SETTINGS),
                        onUiStateChange = {},
                        bypassOnboarding = true,
                        keepAliveSnapshot = activeSnap,
                        externalOpenSettingsRouteRequest = route to 1,
                    )
                }
                outputDir.resolve(filename).writeBytes(png)
            }
            applyDesktopThemeMode(graph, dark = true)
            val dialogPng = renderDesktopScenePng {
                DesktopAppRoot(
                    graph = graph,
                    uiState = DesktopRootUiState(workspace = DesktopWorkspace.CHAT),
                    onUiStateChange = {},
                    bypassOnboarding = true,
                    initialSessionId = seed.primarySessionId,
                    keepAliveSnapshot = activeSnap,
                    showQuitDialog = true,
                )
            }
            outputDir.resolve("quit-dialog-dark.png").writeBytes(dialogPng)
        }
    } finally {
        Locale.setDefault(previousLocale)
        stagingDir.deleteRecursively()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun renderDesktopScenePng(content: @Composable () -> Unit): ByteArray {
    fun <T> onEdt(block: () -> T): T {
        if (EventQueue.isDispatchThread()) return block()
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }
    val scene = onEdt {
        ImageComposeScene(width = 2880, height = 1800, density = Density(2f)) {
            CompositionLocalProvider(LocalDesktopReduceMotion provides true) {
                content()
            }
        }
    }
    return try {
        // 帧渲染在 AWT EDT 上执行（满足 NavHost/LifecycleRegistry 主线程要求），帧间退回调用线程让 Dispatchers.Main、Room IO Flow 与过渡动画（含骨架屏淡出与列表定位动画）充分落定。
        repeat(18) { frame ->
            onEdt { scene.render(frame * 32_000_000L).close() }
            if (!EventQueue.isDispatchThread()) Thread.sleep(45L)
        }
        onEdt {
            scene.render(18 * 32_000_000L).use { image ->
                checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
            }
        }
    } finally {
        onEdt { scene.close() }
    }
}

@Composable
private fun FrameWindowScope.DesktopWindowContent(
    graph: DesktopAppGraph,
    strings: DesktopShellStrings,
    initialWorkspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    bypassOnboarding: Boolean = false,
    initialSessionId: String? = null,
    initialTheaterRoomId: String? = null,
    windowVisible: Boolean = true,
    keepAliveSnapshot: StateFlow<DesktopKeepAliveSnapshot>? = null,
    externalNewChatTrigger: Int = 0,
    externalOpenSessionRequest: Pair<String, Int>? = null,
    externalOpenSettingsRouteRequest: Pair<String, Int>? = null,
    showQuitDialog: Boolean = false,
    onDismissQuitDialog: () -> Unit = {},
    onHideToBackgroundFromQuit: () -> Unit = {},
    onConfirmQuit: () -> Unit = {},
    onStartScreensaver: () -> Unit = {},
    close: () -> Unit,
) {
    val desktopSettings by graph.settingsStore.state.collectAsState()
    var uiState by remember(initialWorkspace) { mutableStateOf(DesktopRootUiState(workspace = initialWorkspace)) }
    var sidebarBounds by remember { mutableStateOf(Rect.Zero) }
    var dragRegionsSpec by remember { mutableStateOf("") }
    var chromeReady by remember { mutableStateOf(false) }
    var windowIconified by remember(window) {
        mutableStateOf((window.extendedState and Frame.ICONIFIED) != 0)
    }
    val effectiveWindowVisible = windowVisible && !windowIconified
    var materialActive by remember { mutableStateOf(false) }
    var reduceMotion by remember { mutableStateOf(MacChromeBridge.systemReduceMotion()) }
    var reduceTransparency by remember { mutableStateOf(MacChromeBridge.systemReduceTransparency()) }
    var chromeDark by remember { mutableStateOf(true) }
    var chromeBaseColor by remember { mutableIntStateOf(0xFF0A0A0C.toInt()) }
    var overlayActive by remember { mutableStateOf(false) }
    var createNewChatTrigger by remember { mutableIntStateOf(0) }
    var toggleDarkTrigger by remember { mutableIntStateOf(0) }
    var handledExternalNewChat by remember { mutableIntStateOf(externalNewChatTrigger) }
    var chromeSyncTrigger by remember { mutableIntStateOf(0) }
    var chromeResizedTrigger by remember { mutableIntStateOf(0) }
    val dropRegistry = remember { DesktopDropRegistry() }

    // 窗体首帧挂载后触发 Stage 2 后台并行初始化（原生桥、录音恢复、清理、同步与排期）。
    LaunchedEffect(graph) {
        graph.startStage2()
    }

    DisposableEffect(window, chromeReady, windowVisible) {
        val handle = DesktopWindowDropTarget.attach(window, dropRegistry)
        onDispose { handle.close() }
    }

    LaunchedEffect(externalNewChatTrigger) {
        if (externalNewChatTrigger != handledExternalNewChat) {
            handledExternalNewChat = externalNewChatTrigger
            createNewChatTrigger += 1
            uiState = uiState.copy(workspace = DesktopWorkspace.CHAT, commandPaletteOpen = false)
        }
    }

    DisposableEffect(window) {
        var attached = true
        window.minimumSize = Dimension(1080, 720)
        window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
        window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
        window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
        fun attachChrome() {
            if (!attached || !window.isShowing || chromeReady) return
            enableTransparentSkiaLayer(window.contentPane)
            MacChromeBridge.install(strings.title)
            // 76pt 导航轨宽度内左右各留 12pt，严格对称居中 52pt 三颗红绿灯，绝不碰触右侧分隔线。
            MacChromeBridge.setTrafficLights(12.0, 14.0)
            MacChromeBridge.activate()
            chromeReady = true
        }
        val listener = object : WindowAdapter() {
            override fun windowOpened(event: WindowEvent) {
                attachChrome()
                chromeSyncTrigger += 1
            }
            override fun windowActivated(event: WindowEvent) {
                windowIconified = (window.extendedState and Frame.ICONIFIED) != 0
                chromeSyncTrigger += 1
            }
            override fun windowIconified(event: WindowEvent) {
                windowIconified = true
            }
            override fun windowDeiconified(event: WindowEvent) {
                windowIconified = false
                chromeSyncTrigger += 1
            }
            override fun windowStateChanged(event: WindowEvent) {
                windowIconified = (event.newState and Frame.ICONIFIED) != 0
                chromeSyncTrigger += 1
            }
        }
        val resizeListener = object : ComponentAdapter() {
            override fun componentResized(event: ComponentEvent) {
                chromeResizedTrigger += 1
            }
            override fun componentShown(event: ComponentEvent) {
                chromeSyncTrigger += 1
            }
        }
        window.addWindowListener(listener)
        window.addWindowStateListener(listener)
        window.addComponentListener(resizeListener)
        windowIconified = (window.extendedState and Frame.ICONIFIED) != 0
        EventQueue.invokeLater { attachChrome() }
        onDispose {
            attached = false
            window.removeWindowListener(listener)
            window.removeWindowStateListener(listener)
            window.removeComponentListener(resizeListener)
        }
    }

    LaunchedEffect(window, windowVisible) {
        if (windowVisible) {
            windowIconified = (window.extendedState and Frame.ICONIFIED) != 0
            chromeSyncTrigger += 1
        }
    }

    // 事件驱动 + 尺寸防抖刷新辅助功能与原生毛玻璃材质，彻底消除每秒 1 次 JNI 轮询。
    LaunchedEffect(
        chromeReady,
        effectiveWindowVisible,
        desktopSettings.frostedSidebar,
        sidebarBounds,
        chromeSyncTrigger,
        chromeResizedTrigger,
    ) {
        if (chromeResizedTrigger > 0) delay(120)
        reduceMotion = MacChromeBridge.systemReduceMotion()
        reduceTransparency = MacChromeBridge.systemReduceTransparency()
        val live = MacChromeBridge.isMaterialActive()
        if (live != materialActive) materialActive = live
        if (chromeReady && effectiveWindowVisible && desktopSettings.frostedSidebar && !reduceTransparency &&
            sidebarBounds.width > 0f && sidebarBounds.height > 0f && !live
        ) {
            EventQueue.invokeLater { enableTransparentSkiaLayer(window.contentPane) }
            MacChromeBridge.refreshChrome(strings.title)
            repeat(5) {
                delay(60)
                val reattached = MacChromeBridge.isMaterialActive()
                if (reattached != materialActive) materialActive = reattached
                if (reattached) return@LaunchedEffect
            }
        }
    }

    LaunchedEffect(chromeReady, windowVisible, strings.title) {
        if (chromeReady && windowVisible) {
            EventQueue.invokeLater { enableTransparentSkiaLayer(window.contentPane) }
            MacChromeBridge.refreshChrome(strings.title)
            MacChromeBridge.setBaseColor(chromeBaseColor)
            MacChromeBridge.setAppearance(if (chromeDark) 2 else 1)
            val enabled = desktopSettings.frostedSidebar && !reduceTransparency &&
                sidebarBounds.width > 0f && sidebarBounds.height > 0f
            MacChromeBridge.setMaterialRect(
                sidebarBounds.left.toDouble(),
                sidebarBounds.top.toDouble(),
                sidebarBounds.width.toDouble(),
                sidebarBounds.height.toDouble(),
                0.0,
                enabled,
            )
            MacChromeBridge.activate()
            MacChromeBridge.setTrafficLights(12.0, 14.0)
            repeat(5) {
                delay(60)
                val live = MacChromeBridge.isMaterialActive()
                if (live != materialActive) materialActive = live
                if (live || !enabled) return@LaunchedEffect
            }
        }
    }
    LaunchedEffect(chromeReady, chromeDark, chromeBaseColor) {
        if (chromeReady) {
            MacChromeBridge.setBaseColor(chromeBaseColor)
            MacChromeBridge.setAppearance(if (chromeDark) 2 else 1)
        }
    }
    LaunchedEffect(chromeReady, sidebarBounds, desktopSettings.frostedSidebar, reduceTransparency, windowVisible) {
        if (chromeReady) {
            val enabled = windowVisible && desktopSettings.frostedSidebar && !reduceTransparency &&
                sidebarBounds.width > 0f && sidebarBounds.height > 0f
            MacChromeBridge.setMaterialRect(
                sidebarBounds.left.toDouble(),
                sidebarBounds.top.toDouble(),
                sidebarBounds.width.toDouble(),
                sidebarBounds.height.toDouble(),
                0.0,
                enabled,
            )
            if (!enabled) {
                materialActive = false
            } else {
                repeat(5) {
                    delay(50)
                    val live = MacChromeBridge.isMaterialActive()
                    if (live != materialActive) materialActive = live
                    if (live) return@LaunchedEffect
                }
            }
        }
    }
    LaunchedEffect(chromeReady, dragRegionsSpec) {
        if (chromeReady && dragRegionsSpec.isNotEmpty()) {
            MacChromeBridge.setDragRegions(dragRegionsSpec)
        }
    }
    SideEffect {
        if (graph.isNativeBridgesLoaded) {
            runCatching { WkBridgeNative.setOverlayActive(overlayActive) }
        }
    }
    LaunchedEffect(graph, overlayActive) {
        graph.stage2Ready.await()
        if (graph.isNativeBridgesLoaded) {
            runCatching { WkBridgeNative.setOverlayActive(overlayActive) }
        }
    }

    val chooseWorkspace: (DesktopWorkspace) -> Unit = {
        uiState = uiState.copy(workspace = it, commandPaletteOpen = false)
    }
    val createNewChat = {
        createNewChatTrigger += 1
        uiState = uiState.copy(workspace = DesktopWorkspace.CHAT, commandPaletteOpen = false)
    }
    val openSettings = {
        uiState = uiState.copy(workspace = DesktopWorkspace.SETTINGS, commandPaletteOpen = false)
    }
    val toggleDark = {
        toggleDarkTrigger += 1
    }
    val toggleCommands = {
        uiState = uiState.copy(commandPaletteOpen = !uiState.commandPaletteOpen)
    }

    DesktopMenuBar(
        strings = strings,
        chooseWorkspace = chooseWorkspace,
        createNewChat = createNewChat,
        openSettings = openSettings,
        close = close,
        toggleDark = toggleDark,
        toggleCommands = toggleCommands,
    )
    CompositionLocalProvider(
        LocalDesktopReduceMotion provides reduceMotion,
        LocalDesktopDropRegistry provides dropRegistry,
        LocalOledScreensaverPreviewLauncher provides onStartScreensaver,
    ) {
        DesktopAppRoot(
            graph = graph,
            uiState = uiState,
            onUiStateChange = { uiState = it },
            windowTitle = strings.title,
            windowVisible = effectiveWindowVisible,
            // 仅当原生 NSVisualEffectView 实测在线且系统未开启「降低透明度」时才放行 Compose 透明叠层，杜绝无毛玻璃透底。
            nativeSidebar = chromeReady && materialActive && !reduceTransparency,
            bypassOnboarding = bypassOnboarding,
            initialSessionId = initialSessionId,
            initialTheaterRoomId = initialTheaterRoomId,
            createNewChatTrigger = createNewChatTrigger,
            toggleDarkTrigger = toggleDarkTrigger,
            keepAliveSnapshot = keepAliveSnapshot,
            externalOpenSessionRequest = externalOpenSessionRequest,
            externalOpenSettingsRouteRequest = externalOpenSettingsRouteRequest,
            showQuitDialog = showQuitDialog,
            onDismissQuitDialog = onDismissQuitDialog,
            onHideToBackgroundFromQuit = onHideToBackgroundFromQuit,
            onConfirmQuit = onConfirmQuit,
            onSidebarBounds = { sidebarBounds = it },
            onDragRegions = { spec -> dragRegionsSpec = spec },
            onThemeChromeChange = { dark, baseColorArgb ->
                chromeDark = dark
                chromeBaseColor = baseColorArgb
            },
            onOverlayActiveChange = { active -> overlayActive = active },
        )
    }
}

private fun enableTransparentSkiaLayer(component: Component) {
    when (component) {
        is SkiaLayer -> {
            component.background = AwtColor(0, true)
            component.transparency = true
        }
        is Container -> component.components.forEach(::enableTransparentSkiaLayer)
    }
}

@Composable
private fun FrameWindowScope.DesktopMenuBar(
    strings: DesktopShellStrings,
    chooseWorkspace: (DesktopWorkspace) -> Unit,
    createNewChat: () -> Unit,
    openSettings: () -> Unit,
    close: () -> Unit,
    toggleDark: () -> Unit,
    toggleCommands: () -> Unit,
) {
    // strings.workspaces 顺序保持与既有资源表兼容：[0]=对话, [1]=剧场, [2]=离线录音, [3]=多端同步, [4]=设置
    val chatLabel = strings.workspaces.getOrNull(0) ?: DesktopWorkspace.CHAT.label
    val theaterLabel = strings.workspaces.getOrNull(1) ?: DesktopWorkspace.THEATER.label
    val recordingLabel = strings.workspaces.getOrNull(2) ?: DesktopWorkspace.RECORDING.label
    val syncLabel = strings.workspaces.getOrNull(3) ?: DesktopWorkspace.SYNC.label
    val settingsLabel = strings.workspaces.getOrNull(4) ?: DesktopWorkspace.SETTINGS.label
    val libraryLabel = strings.library
    val newChatLabel = strings.newChat
    val preferencesLabel = strings.preferences

    MenuBar {
        Menu(strings.file) {
            Item(newChatLabel, shortcut = KeyShortcut(Key.N, meta = true), onClick = createNewChat)
            Item(preferencesLabel, shortcut = KeyShortcut(Key.Comma, meta = true), onClick = openSettings)
            Separator()
            Item(strings.close, shortcut = KeyShortcut(Key.W, meta = true), onClick = close)
        }
        Menu(strings.view) {
            Item(strings.appearance, shortcut = KeyShortcut(Key.D, shift = true, meta = true), onClick = toggleDark)
            Item(strings.commands, shortcut = KeyShortcut(Key.K, meta = true), onClick = toggleCommands)
        }
        Menu(strings.workspace) {
            Item(chatLabel, shortcut = KeyShortcut(Key.One, meta = true)) {
                chooseWorkspace(DesktopWorkspace.CHAT)
            }
            Item(theaterLabel, shortcut = KeyShortcut(Key.Two, meta = true)) {
                chooseWorkspace(DesktopWorkspace.THEATER)
            }
            Item(libraryLabel, shortcut = KeyShortcut(Key.Three, meta = true)) {
                chooseWorkspace(DesktopWorkspace.LIBRARY)
            }
            Item(recordingLabel, shortcut = KeyShortcut(Key.Four, meta = true)) {
                chooseWorkspace(DesktopWorkspace.RECORDING)
            }
            Separator()
            Item(syncLabel) {
                chooseWorkspace(DesktopWorkspace.SYNC)
            }
            Item(settingsLabel) {
                chooseWorkspace(DesktopWorkspace.SETTINGS)
            }
        }
    }
}
