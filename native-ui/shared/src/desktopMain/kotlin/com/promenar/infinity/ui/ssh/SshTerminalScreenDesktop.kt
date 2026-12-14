package com.promenar.infinity.ui.ssh

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.terminal.DesktopTerminalCanvas
import com.promenar.infinity.desktop.terminal.DesktopTerminalKeys
import com.promenar.infinity.desktop.terminal.TerminalKey
import com.promenar.infinity.desktop.terminal.TerminalModifiers
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_ssh_terminal_accessibility
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.forInput
import kotlin.math.ceil
import org.jetbrains.compose.resources.stringResource

@Composable
internal actual fun rememberSshTerminalEnvironment(): SshTerminalEnvironment? {
    val host = LocalDesktopKeychainSshHost.current ?: return null
    return remember(host) {
        SshTerminalEnvironment(
            hostStore = host.sshHostStore,
            runtime = host.sshRuntime,
            toolLiveOutputStore = host.toolLiveOutputStore,
        )
    }
}

/** 桌面端 SSH 终端直达入口：绑定 [DesktopAppGraph] 与真实 VT100 终端画布。 */
@Composable
fun DesktopSshTerminalScreen(
    graph: DesktopAppGraph,
    alias: String,
    onBack: (() -> Unit)?,
    sshRuntime: SshRuntime? = null,
    toolLiveOutputStore: ToolLiveOutputStore? = null,
    mountUserPromptHost: Boolean = true,
) {
    ProvideDesktopKeychainSshHost(
        graph = graph,
        sshRuntime = sshRuntime,
        toolLiveOutputStore = toolLiveOutputStore,
        mountUserPromptHost = mountUserPromptHost,
    ) {
        SshTerminalScreen(alias = alias, onBack = onBack)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun SshPlatformShellPane(
    buffer: PlatformSshTerminalBuffer,
    enabled: Boolean,
    scrollToBottomSignal: Int,
    keyboardToggleSignal: Int,
    keyboardVisible: Boolean,
    onInput: (text: String, control: Boolean, alt: Boolean) -> Unit,
    onRawInput: (String) -> Unit,
    onGridChanged: (TerminalGrid) -> Unit,
    onAtBottomChanged: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val uiActions = LocalPlatformUiActions.current
    val accessibleName = stringResource(Res.string.desktop_ssh_terminal_accessibility)
    val revision by buffer.revision.collectAsState()
    var scrollOffset by remember(buffer) { mutableIntStateOf(0) }
    val snapshot = remember(buffer, revision, scrollOffset) { buffer.snapshot(scrollOffset) }
    val focusRequester = remember(buffer) { FocusRequester() }
    var inputValue by remember(buffer) { mutableStateOf(TextFieldValue()) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    // 与 DesktopTerminalCanvas 保持一致的字符单元度量与内边距，确保视口行列与远端 PTY 精确对齐。
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val terminalStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = InfinityMonospace,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
    val density = LocalDensity.current
    val paddingPx = with(density) { 12.dp.toPx() }
    val cellMetrics = remember(measurer, terminalStyle, density) {
        val measured = measurer.measure("M", style = terminalStyle, maxLines = 1, softWrap = false)
        val cellW = measured.getHorizontalPosition(1, usePrimaryDirection = true).coerceAtLeast(1f)
        val cellH = measured.size.height.coerceAtLeast(1)
        cellW to cellH
    }

    LaunchedEffect(buffer, enabled) {
        if (enabled) runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(scrollToBottomSignal) {
        if (scrollToBottomSignal > 0) scrollOffset = 0
    }

    LaunchedEffect(keyboardToggleSignal) {
        if (keyboardToggleSignal > 0 && enabled) runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(snapshot.scrollOffset) {
        if (scrollOffset != snapshot.scrollOffset) {
            scrollOffset = snapshot.scrollOffset
        }
        onAtBottomChanged(snapshot.scrollOffset == 0)
    }

    LaunchedEffect(buffer, viewport, cellMetrics, paddingPx) {
        if (viewport == IntSize.Zero) return@LaunchedEffect
        val usableW = (viewport.width - 2f * paddingPx).toInt()
        val usableH = (viewport.height - 2f * paddingPx).toInt()
        if (usableW <= 0 || usableH <= 0) return@LaunchedEffect
        val grid = TerminalInput.grid(usableW, usableH, cellMetrics.first, cellMetrics.second)
        buffer.resize(grid.columns, grid.rows)
        onGridChanged(grid)
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewport = it }
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (delta == 0f) return@onPointerEvent
                val lines = ceil(kotlin.math.abs(delta) * 3).toInt().coerceIn(1, 24)
                scrollOffset = (snapshot.scrollOffset + if (delta < 0) lines else -lines)
                    .coerceIn(0, snapshot.scrollbackRows)
                event.changes.forEach { it.consume() }
            }
            .pointerInput(focusRequester) {
                detectTapGestures { runCatching { focusRequester.requestFocus() } }
            },
    ) {
        DesktopTerminalCanvas(
            snapshot = snapshot,
            modifier = Modifier.fillMaxSize(),
        )
        // 通过 Compose 输入会话接收桌面键盘与系统输入法提交，终端像素完全由 DesktopTerminalCanvas 绘制。
        BasicTextField(
            value = inputValue,
            onValueChange = { next ->
                if (!enabled) {
                    inputValue = TextFieldValue()
                    return@BasicTextField
                }
                if (next.composition != null) {
                    inputValue = next
                } else {
                    if (next.text.isNotEmpty()) {
                        scrollOffset = 0
                        onInput(next.text, false, false)
                    }
                    inputValue = TextFieldValue()
                }
            },
            textStyle = terminalStyle.forInput(),
            cursorBrush = SolidColor(Color.Transparent),
            singleLine = true,
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .semantics { contentDescription = accessibleName }
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isMetaPressed && !event.isCtrlPressed && !event.isAltPressed) {
                        when (event.key) {
                            Key.C -> {
                                val text = buffer.copyText()
                                if (text.isNotEmpty()) uiActions.copyToClipboard(text)
                                return@onPreviewKeyEvent true
                            }
                            Key.V -> {
                                if (!enabled) return@onPreviewKeyEvent false
                                val pasted = uiActions.readClipboardText()
                                if (!pasted.isNullOrEmpty()) {
                                    scrollOffset = 0
                                    onInput(pasted, false, false)
                                }
                                return@onPreviewKeyEvent true
                            }
                            else -> return@onPreviewKeyEvent false
                        }
                    }
                    if (!enabled) return@onPreviewKeyEvent false
                    val encoded = encodeDesktopSshKeyEvent(event) ?: return@onPreviewKeyEvent false
                    scrollOffset = 0
                    onRawInput(encoded)
                    true
                },
        )
    }
}

internal actual fun copySshTerminalBufferText(buffer: PlatformSshTerminalBuffer): String? =
    buffer.copyText()

private val desktopSshKeyMap = mapOf(
    Key.DirectionUp to TerminalKey.UP, Key.DirectionDown to TerminalKey.DOWN,
    Key.DirectionLeft to TerminalKey.LEFT, Key.DirectionRight to TerminalKey.RIGHT,
    Key.MoveHome to TerminalKey.HOME, Key.MoveEnd to TerminalKey.END,
    Key.PageUp to TerminalKey.PAGE_UP, Key.PageDown to TerminalKey.PAGE_DOWN,
    Key.Tab to TerminalKey.TAB, Key.Backspace to TerminalKey.BACKSPACE, Key.Delete to TerminalKey.DELETE,
    Key.Enter to TerminalKey.ENTER, Key.NumPadEnter to TerminalKey.ENTER, Key.Escape to TerminalKey.ESCAPE,
    Key.A to TerminalKey.A, Key.B to TerminalKey.B, Key.C to TerminalKey.C, Key.D to TerminalKey.D,
    Key.E to TerminalKey.E, Key.F to TerminalKey.F, Key.G to TerminalKey.G, Key.H to TerminalKey.H,
    Key.I to TerminalKey.I, Key.J to TerminalKey.J, Key.K to TerminalKey.K, Key.L to TerminalKey.L,
    Key.M to TerminalKey.M, Key.N to TerminalKey.N, Key.O to TerminalKey.O, Key.P to TerminalKey.P,
    Key.Q to TerminalKey.Q, Key.R to TerminalKey.R, Key.S to TerminalKey.S, Key.T to TerminalKey.T,
    Key.U to TerminalKey.U, Key.V to TerminalKey.V, Key.W to TerminalKey.W, Key.X to TerminalKey.X,
    Key.Y to TerminalKey.Y, Key.Z to TerminalKey.Z,
)

private val desktopSshFunctionKeys = mapOf(
    Key.F1 to "\u001BOP", Key.F2 to "\u001BOQ", Key.F3 to "\u001BOR", Key.F4 to "\u001BOS",
    Key.F5 to "\u001B[15~", Key.F6 to "\u001B[17~", Key.F7 to "\u001B[18~", Key.F8 to "\u001B[19~",
    Key.F9 to "\u001B[20~", Key.F10 to "\u001B[21~", Key.F11 to "\u001B[23~", Key.F12 to "\u001B[24~",
)

private fun encodeDesktopSshKeyEvent(event: KeyEvent): String? {
    if (event.isMetaPressed) return null
    desktopSshFunctionKeys[event.key]?.let { return it }
    val modifiers = TerminalModifiers(
        ctrl = event.isCtrlPressed,
        alt = event.isAltPressed,
        shift = event.isShiftPressed,
        meta = event.isMetaPressed,
    )
    val key = desktopSshKeyMap[event.key]
    if (key != null && (key <= TerminalKey.ESCAPE || modifiers.ctrl)) {
        return DesktopTerminalKeys.encode(key, modifiers)?.toString(Charsets.UTF_8)
    }
    if (!modifiers.alt) return null
    val point = event.utf16CodePoint
    val input = if (point in 32..0xfffd && !Character.isISOControl(point)) point.toChar().toString() else ""
    return DesktopTerminalKeys.encode(key, modifiers, input)?.toString(Charsets.UTF_8)
}
