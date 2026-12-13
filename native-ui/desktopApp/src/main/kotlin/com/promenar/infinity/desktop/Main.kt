package com.promenar.infinity.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.promenar.infinity.desktop.nativebridge.MacSeatbeltTier
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skiko.SkiaLayer

fun main(args: Array<String>) {
    val render = args.indexOf("--render-prototypes")
    if (render >= 0) {
        val path = args.getOrNull(render + 1)
        require(!path.isNullOrBlank() && !path.startsWith("--")) { "请为 --render-prototypes 指定输出目录" }
        System.setProperty("java.awt.headless", "true")
        renderDesktopPrototypes(File(path))
        return
    }

    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", "Infinity Deck")
    MacChromeBridge.load()
    WkBridgeNative.load()
    MacPtyBridge.load()
    DesktopAppGraph.create().use { graph ->
        PrototypeTerminalRuntime(graph.paths).use { terminal ->
            application(exitProcessOnExit = false) {
                val strings = desktopShellStrings()
                Window(
                    onCloseRequest = ::exitApplication,
                    title = strings.title,
                    state = rememberWindowState(size = DpSize(1440.dp, 900.dp)),
                ) {
                    DesktopWindowContent(strings, terminal, ::exitApplication)
                }
            }
        }
    }
}

private val exportedPrototypes = linkedMapOf(
    "chat-dark.png" to DesktopPrototypeState(),
    "chat-light.png" to DesktopPrototypeState(dark = false),
    "theater-dark.png" to DesktopPrototypeState(workspace = DesktopWorkspace.THEATER),
    "recording-dark.png" to DesktopPrototypeState(workspace = DesktopWorkspace.RECORDING),
    "sync-dark.png" to DesktopPrototypeState(workspace = DesktopWorkspace.SYNC),
    "settings-dark.png" to DesktopPrototypeState(workspace = DesktopWorkspace.SETTINGS),
)

@OptIn(ExperimentalComposeUiApi::class)
fun renderDesktopPrototypes(outputDir: File) {
    Files.createDirectories(outputDir.toPath())
    val previousLocale = Locale.getDefault()
    Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
    try {
        for ((name, state) in exportedPrototypes) {
            val png = ImageComposeScene(width = 2880, height = 1800, density = Density(2f)) {
                DesktopPrototypeShowcase(state, desktopShellStrings(), fixedTime = 2.6f)
            }.use { scene ->
                scene.render().use { image -> checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes } }
            }
            outputDir.resolve(name).writeBytes(png)
        }
    } finally {
        Locale.setDefault(previousLocale)
    }
}

@Composable
private fun FrameWindowScope.DesktopWindowContent(
    strings: DesktopShellStrings,
    runtime: PrototypeTerminalRuntime,
    close: () -> Unit,
) {
    var state by remember { mutableStateOf(DesktopPrototypeState()) }
    var sidebar by remember { mutableStateOf(Rect.Zero) }
    var chromeReady by remember { mutableStateOf(false) }
    var reduceMotion by remember { mutableStateOf(MacChromeBridge.systemReduceMotion()) }
    var terminal by remember { mutableStateOf<DesktopTerminalController?>(null) }
    var terminalError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(window) {
        var attached = true
        window.minimumSize = Dimension(1080, 720)
        window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
        window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
        window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
        fun attachChrome() {
            if (!attached || !window.isShowing || chromeReady) return
            // 保留有装饰的 AWT 窗口，由 AppKit 托管红绿灯，Skia 绘图层保留材质区域的透明度。
            enableTransparentSkiaLayer(window.contentPane)
            MacChromeBridge.install(strings.title)
            MacChromeBridge.setTrafficLights(19.0, 19.0)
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

    LaunchedEffect(state.liveTerminal, state.terminalTier, state.terminalGeneration) {
        if (state.liveTerminal) {
            terminalError = null
            val tier = state.terminalTier
            try {
                terminal = withContext(Dispatchers.IO) { runtime.open(tier, state.terminalGeneration) }
            } catch (error: java.io.IOException) {
                terminalError = error.message ?: "无法启动终端"
            }
        }
    }

    val baseColor = remember(state.dark) { desktopInfinityColorScheme(state.dark).background.toArgb() }
    LaunchedEffect(chromeReady, state.dark, baseColor) {
        if (chromeReady) {
            MacChromeBridge.setBaseColor(baseColor)
            MacChromeBridge.setAppearance(if (state.dark) 2 else 1)
        }
    }
    LaunchedEffect(chromeReady, sidebar) {
        if (chromeReady && sidebar.width > 0) {
            MacChromeBridge.setMaterialRect(
                sidebar.left.toDouble(), sidebar.top.toDouble(), sidebar.width.toDouble(),
                sidebar.height.toDouble(), 0.0, true,
            )
        }
    }
    SideEffect { WkBridgeNative.setOverlayActive(state.commands) }

    val chooseWorkspace: (DesktopWorkspace) -> Unit = { state = state.copy(workspace = it, commands = false) }
    val toggleInspector = { state = state.copy(inspector = !state.inspector) }
    val toggleDark = { state = state.copy(dark = !state.dark) }
    val toggleCommands = { state = state.copy(commands = !state.commands) }
    val terminalSelected = terminal.takeIf { state.liveTerminal && state.workspace == DesktopWorkspace.CHAT && state.inspector }

    DesktopMenuBar(strings, terminalSelected, chooseWorkspace, close, toggleInspector, toggleDark, toggleCommands)
    CompositionLocalProvider(LocalDesktopReduceMotion provides reduceMotion) {
        DesktopPrototypeShowcase(
            state = state,
            strings = strings,
            onStateChange = { state = it },
            terminal = terminal,
            terminalError = terminalError,
            interactiveTerminal = true,
            nativeSidebar = chromeReady,
            onSidebarBounds = { sidebar = it },
            onDragRegions = { spec -> if (chromeReady) MacChromeBridge.setDragRegions(spec) },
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
    terminal: DesktopTerminalController?,
    chooseWorkspace: (DesktopWorkspace) -> Unit,
    close: () -> Unit,
    toggleInspector: () -> Unit,
    toggleDark: () -> Unit,
    toggleCommands: () -> Unit,
) {
    val alive = terminal?.isAlive?.collectAsState()?.value == true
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
            Item(strings.inspector, shortcut = KeyShortcut(Key.I, alt = true, meta = true), onClick = toggleInspector)
            Item(strings.appearance, shortcut = KeyShortcut(Key.D, shift = true, meta = true), onClick = toggleDark)
            Item(strings.commands, shortcut = KeyShortcut(Key.K, meta = true), onClick = toggleCommands)
        }
        Menu(strings.workspace) {
            val shortcuts = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)
            for (workspace in DesktopWorkspace.entries) {
                Item(strings.workspaces[workspace.ordinal], shortcut = KeyShortcut(shortcuts[workspace.ordinal], meta = true)) {
                    chooseWorkspace(workspace)
                }
            }
        }
    }
}

/** 管理原型终端的宿主资源。工作区选择和预览切换可共享同一会话。 */
private class PrototypeTerminalRuntime(private val paths: DesktopAppPaths) : AutoCloseable {
    private var current: DesktopTerminalController? = null
    private var currentTier: MacSeatbeltTier? = null
    private var currentGeneration = 0
    private var closed = false

    @Synchronized
    fun open(tier: MacSeatbeltTier, generation: Int): DesktopTerminalController {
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
