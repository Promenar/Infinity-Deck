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
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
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
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.nativebridge.MacPtyBridge
import com.promenar.infinity.desktop.nativebridge.MacPtySession
import com.promenar.infinity.desktop.nativebridge.MacSeatbeltTier as NativeMacSeatbeltTier
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.service.MacSeatbeltTier
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
import com.promenar.infinity.desktop.ui.DesktopAppRoot
import com.promenar.infinity.desktop.ui.DesktopRootUiState
import com.promenar.infinity.desktop.ui.DesktopWorkspace
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.desktopInfinityColorScheme
import java.awt.Color as AwtColor
import java.awt.Component
import java.awt.Container
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skiko.SkiaLayer

internal data class DesktopLaunchOptions(
    val renderOutputDir: File? = null,
    val baseDir: File? = null,
    val ephemeral: Boolean = false,
    val initialWorkspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    val forceLight: Boolean = false,
)

internal fun parseDesktopLaunchOptions(
    args: Array<String>,
    systemProperties: (String) -> String? = { key -> System.getProperty(key) },
): DesktopLaunchOptions {
    var renderOutputDir: File? = null
    var baseDirPath: String? = systemProperties("infinity.desktop.baseDir")?.trim()?.takeIf { it.isNotEmpty() }
    var ephemeral = systemProperties("infinity.desktop.ephemeral")?.equals("true", ignoreCase = true) == true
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

    val workspace = workspaceRaw?.let(::parseDesktopWorkspaceOption) ?: DesktopWorkspace.CHAT
    return DesktopLaunchOptions(
        renderOutputDir = renderOutputDir,
        baseDir = baseDirPath?.let { File(it) },
        ephemeral = ephemeral,
        initialWorkspace = workspace,
        forceLight = forceLight,
    )
}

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
    val options = parseDesktopLaunchOptions(args)
    options.renderOutputDir?.let { outputDir ->
        System.setProperty("java.awt.headless", "true")
        renderDesktopPrototypes(outputDir)
        exitProcess(0)
    }

    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", "Infinity Deck")
    MacChromeBridge.load()
    WkBridgeNative.load()
    MacPtyBridge.load()

    // 若指定 --ephemeral 且未显式提供 --base-dir，则自动分配隔离临时目录并在退出后清理，绝不触碰用户数据与系统钥匙串。
    val autoEphemeralDir: File? = if (options.ephemeral && options.baseDir == null) {
        Files.createTempDirectory("infinity-desktop-ephemeral-").toFile()
    } else {
        null
    }
    val resolvedBaseDir = options.baseDir ?: autoEphemeralDir
    val paths = resolvedBaseDir?.let { DesktopAppPaths.fromBaseDir(it) } ?: DesktopAppPaths.default()
    val graph = if (options.ephemeral) {
        DesktopAppGraph.createEphemeral(paths)
    } else {
        DesktopAppGraph.create(paths)
    }

    try {
        graph.use { activeGraph ->
            if (options.forceLight) {
                runBlocking { activeGraph.settingsStore.setDarkMode(false) }
            }
            DesktopTerminalRuntime(activeGraph.paths).use { terminalRuntime ->
                application(exitProcessOnExit = false) {
                    val strings = desktopShellStrings()
                    Window(
                        onCloseRequest = ::exitApplication,
                        title = strings.title,
                        state = rememberWindowState(size = DpSize(1440.dp, 900.dp)),
                    ) {
                        DesktopWindowContent(
                            graph = activeGraph,
                            strings = strings,
                            terminalRuntime = terminalRuntime,
                            initialWorkspace = options.initialWorkspace,
                            close = ::exitApplication,
                        )
                    }
                }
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

private val exportedVerificationShots = listOf(
    VerificationShot("chat-dark.png", DesktopWorkspace.CHAT, dark = true),
    VerificationShot("chat-light.png", DesktopWorkspace.CHAT, dark = false),
    VerificationShot("theater-dark.png", DesktopWorkspace.THEATER, dark = true),
    VerificationShot("recording-dark.png", DesktopWorkspace.RECORDING, dark = true),
    VerificationShot("sync-dark.png", DesktopWorkspace.SYNC, dark = true),
    VerificationShot("settings-dark.png", DesktopWorkspace.SETTINGS, dark = true),
)

/**
 * 使用真实临时 Room v41 数据库与真实生产级 `DesktopAppRoot` 导出 6 张 Retina 2x (2880×1800) 验收截图。
 */
@OptIn(ExperimentalComposeUiApi::class)
fun renderDesktopPrototypes(outputDir: File) {
    Files.createDirectories(outputDir.toPath())
    val previousLocale = Locale.getDefault()
    Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
    val stagingDir = Files.createTempDirectory("infinity-desktop-verify-").toFile()
    try {
        DesktopVerificationSeeder.seedAndRun(stagingDir) { graph, overrides ->
            for (shot in exportedVerificationShots) {
                runBlocking { graph.settingsStore.setDarkMode(shot.dark) }
                val uiState = DesktopRootUiState(workspace = shot.workspace, inspectorVisible = true)
                val png = ImageComposeScene(width = 2880, height = 1800, density = Density(2f)) {
                    DesktopAppRoot(
                        graph = graph,
                        uiState = uiState,
                        onUiStateChange = {},
                        fixedTime = 2.6f,
                        verificationOverrides = overrides,
                    )
                }.use { scene ->
                    scene.render()
                    scene.render().use { image -> checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes } }
                }
                outputDir.resolve(shot.filename).writeBytes(png)
            }
        }
    } finally {
        Locale.setDefault(previousLocale)
        stagingDir.deleteRecursively()
    }
}

@Composable
private fun FrameWindowScope.DesktopWindowContent(
    graph: DesktopAppGraph,
    strings: DesktopShellStrings,
    terminalRuntime: DesktopTerminalRuntime,
    initialWorkspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    close: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val settings by graph.settingsStore.state.collectAsState()
    var uiState by remember(initialWorkspace) { mutableStateOf(DesktopRootUiState(workspace = initialWorkspace)) }
    var sidebarBounds by remember { mutableStateOf(Rect.Zero) }
    var dragRegionsSpec by remember { mutableStateOf("") }
    var chromeReady by remember { mutableStateOf(false) }
    var reduceMotion by remember { mutableStateOf(MacChromeBridge.systemReduceMotion()) }
    var terminal by remember { mutableStateOf<DesktopTerminalController?>(null) }
    var terminalError by remember { mutableStateOf<String?>(null) }
    var terminalTier by remember(settings.defaultSeatbeltTier) { mutableStateOf(settings.defaultSeatbeltTier) }
    var terminalGeneration by remember { mutableIntStateOf(0) }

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
            override fun windowOpened(event: WindowEvent) = attachChrome()
        }
        window.addWindowListener(listener)
        EventQueue.invokeLater { attachChrome() }
        onDispose {
            attached = false
            window.removeWindowListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            reduceMotion = MacChromeBridge.systemReduceMotion()
            delay(1000)
        }
    }

    LaunchedEffect(terminalTier, terminalGeneration) {
        if (terminalGeneration == 0) return@LaunchedEffect
        terminalError = null
        try {
            terminal = withContext(Dispatchers.IO) {
                terminalRuntime.open(toNativeTier(terminalTier), terminalGeneration)
            }
        } catch (error: java.io.IOException) {
            terminalError = error.message ?: "无法启动终端"
        }
    }

    val themePrefs = remember(settings) { settings.toThemePreferences() }
    val baseColor = remember(settings.darkMode, themePrefs) {
        desktopInfinityColorScheme(settings.darkMode, themePrefs).background.toArgb()
    }
    LaunchedEffect(chromeReady, settings.darkMode, baseColor) {
        if (chromeReady) {
            MacChromeBridge.setBaseColor(baseColor)
            MacChromeBridge.setAppearance(if (settings.darkMode) 2 else 1)
        }
    }
    LaunchedEffect(chromeReady, sidebarBounds, settings.frostedSidebar) {
        if (chromeReady && sidebarBounds.width > 0f) {
            MacChromeBridge.setMaterialRect(
                sidebarBounds.left.toDouble(),
                sidebarBounds.top.toDouble(),
                sidebarBounds.width.toDouble(),
                sidebarBounds.height.toDouble(),
                0.0,
                settings.frostedSidebar,
            )
        }
    }
    LaunchedEffect(chromeReady, dragRegionsSpec) {
        if (chromeReady && dragRegionsSpec.isNotEmpty()) {
            MacChromeBridge.setDragRegions(dragRegionsSpec)
        }
    }
    SideEffect { WkBridgeNative.setOverlayActive(uiState.commandPaletteOpen) }

    val chooseWorkspace: (DesktopWorkspace) -> Unit = {
        uiState = uiState.copy(workspace = it, commandPaletteOpen = false)
    }
    val toggleChatSidebar = {
        uiState = uiState.copy(chatSidebarVisible = !uiState.chatSidebarVisible)
    }
    val toggleInspector = { uiState = uiState.copy(inspectorVisible = !uiState.inspectorVisible) }
    val toggleDark = {
        scope.launch { graph.settingsStore.setDarkMode(!settings.darkMode) }
        Unit
    }
    val toggleCommands = { uiState = uiState.copy(commandPaletteOpen = !uiState.commandPaletteOpen) }
    val activeTerminal = terminal.takeIf { uiState.workspace == DesktopWorkspace.CHAT && uiState.inspectorVisible }

    DesktopMenuBar(
        strings = strings,
        terminal = activeTerminal,
        chooseWorkspace = chooseWorkspace,
        close = close,
        toggleChatSidebar = toggleChatSidebar,
        toggleInspector = toggleInspector,
        toggleDark = toggleDark,
        toggleCommands = toggleCommands,
    )
    CompositionLocalProvider(LocalDesktopReduceMotion provides reduceMotion) {
        DesktopAppRoot(
            graph = graph,
            uiState = uiState,
            onUiStateChange = { uiState = it },
            terminal = terminal,
            terminalError = terminalError,
            onStartOrRestartTerminal = { tier ->
                terminalTier = tier
                terminalGeneration += 1
            },
            interactiveTerminal = true,
            nativeSidebar = chromeReady,
            onSidebarBounds = { sidebarBounds = it },
            onDragRegions = { spec -> dragRegionsSpec = spec },
        )
    }
}

private fun toNativeTier(tier: MacSeatbeltTier): NativeMacSeatbeltTier = when (tier) {
    MacSeatbeltTier.READ_ONLY -> NativeMacSeatbeltTier.READ_ONLY
    MacSeatbeltTier.WORKSPACE_WRITE -> NativeMacSeatbeltTier.WORKSPACE_WRITE
    MacSeatbeltTier.UNRESTRICTED_HOST -> NativeMacSeatbeltTier.UNRESTRICTED_HOST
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
    terminal: DesktopTerminalController?,
    chooseWorkspace: (DesktopWorkspace) -> Unit,
    close: () -> Unit,
    toggleChatSidebar: () -> Unit,
    toggleInspector: () -> Unit,
    toggleDark: () -> Unit,
    toggleCommands: () -> Unit,
) {
    val alive = terminal?.isAlive?.collectAsState()?.value == true
    val isChinese = Locale.getDefault().language.equals("zh", ignoreCase = true)
    // strings.workspaces 顺序保持与既有资源表兼容：[0]=对话, [1]=剧场, [2]=离线录音, [3]=多端同步, [4]=设置
    val chatLabel = strings.workspaces.getOrNull(0) ?: DesktopWorkspace.CHAT.label
    val theaterLabel = strings.workspaces.getOrNull(1) ?: DesktopWorkspace.THEATER.label
    val recordingLabel = strings.workspaces.getOrNull(2) ?: DesktopWorkspace.RECORDING.label
    val syncLabel = strings.workspaces.getOrNull(3) ?: DesktopWorkspace.SYNC.label
    val settingsLabel = strings.workspaces.getOrNull(4) ?: DesktopWorkspace.SETTINGS.label
    val libraryLabel = if (isChinese) DesktopWorkspace.LIBRARY.label else "Library"
    val sidebarLabel = if (isChinese) "会话侧边栏" else "Session Sidebar"

    MenuBar {
        Menu(strings.file) {
            Item(strings.close, shortcut = KeyShortcut(Key.W, meta = true), onClick = close)
        }
        Menu(strings.edit) {
            Item(strings.copy, enabled = terminal != null, shortcut = KeyShortcut(Key.C, meta = true)) {
                terminal?.let { current ->
                    runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(current.copyText()), null)
                    }
                }
            }
            Item(strings.paste, enabled = alive, shortcut = KeyShortcut(Key.V, meta = true)) {
                runCatching { Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String }
                    .getOrNull()?.let { terminal?.sendText(it) }
            }
        }
        Menu(strings.view) {
            Item(sidebarLabel, shortcut = KeyShortcut(Key.Backslash, meta = true), onClick = toggleChatSidebar)
            Item(strings.inspector, shortcut = KeyShortcut(Key.I, alt = true, meta = true), onClick = toggleInspector)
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
            Item(settingsLabel, shortcut = KeyShortcut(Key.Four, meta = true)) {
                chooseWorkspace(DesktopWorkspace.SETTINGS)
            }
            Separator()
            Item(recordingLabel, shortcut = KeyShortcut(Key.Five, meta = true)) {
                chooseWorkspace(DesktopWorkspace.RECORDING)
            }
            Item(syncLabel) {
                chooseWorkspace(DesktopWorkspace.SYNC)
            }
        }
    }
}

private class DesktopTerminalRuntime(private val paths: DesktopAppPaths) : AutoCloseable {
    private var current: DesktopTerminalController? = null
    private var currentTier: NativeMacSeatbeltTier? = null
    private var currentGeneration = 0
    private var closed = false

    @Synchronized
    fun open(tier: NativeMacSeatbeltTier, generation: Int): DesktopTerminalController {
        check(!closed)
        val active = current
        if (currentTier == tier && currentGeneration == generation && active?.isAlive?.value == true) return active
        active?.close()
        current = null
        val controller = DesktopTerminalController(MacPtySession.spawn(workspaceDir = paths.workspacesDir, tier = tier))
        current = controller
        currentTier = tier
        currentGeneration = generation
        return controller
    }

    @Synchronized
    override fun close() {
        closed = true
        current?.close()
        current = null
    }
}
