package com.promenar.infinity.desktop.terminal

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.resolveTerminalColor
import kotlinx.coroutines.delay
import kotlin.math.ceil

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopTerminalCanvas(
    controller: DesktopTerminalController,
    modifier: Modifier = Modifier,
    accessibleName: String = "本地终端",
) {
    val revision by controller.revision.collectAsState()
    val alive by controller.isAlive.collectAsState()
    var scroll by remember(controller) { mutableIntStateOf(0) }
    val snapshot = remember(controller, revision, scroll) { controller.snapshot(scroll) }
    val focus = remember(controller) { FocusRequester() }
    var focused by remember(controller) { mutableStateOf(false) }
    var input by remember(controller) { mutableStateOf(TextFieldValue()) }
    val reduceMotion = LocalDesktopReduceMotion.current
    val workspaceVisible = LocalWorkspaceVisible.current
    val motionPaused = LocalMotionPaused.current
    var blink by remember(controller) { mutableStateOf(true) }
    LaunchedEffect(controller) { focus.requestFocus() }
    LaunchedEffect(focused, alive, reduceMotion, workspaceVisible, motionPaused, revision) {
        blink = true
        while (focused && alive && !reduceMotion && workspaceVisible && !motionPaused) {
            delay(530)
            blink = !blink
        }
    }

    val painter = rememberTerminalPainter()
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(controller, viewport, painter) {
        if (viewport == IntSize.Zero) return@LaunchedEffect
        val cols = ((viewport.width - 2 * painter.padding) / painter.cellWidth).toInt()
        val rows = ((viewport.height - 2 * painter.padding) / painter.lineHeight).toInt()
        controller.resize(cols, rows)
    }
    Box(
        modifier.clipToBounds()
            .onSizeChanged { viewport = it }
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (delta == 0f) return@onPointerEvent
                val lines = (ceil(kotlin.math.abs(delta) * 3).toInt()).coerceIn(1, 24)
                scroll = (snapshot.scrollOffset + if (delta < 0) lines else -lines).coerceIn(0, snapshot.scrollbackRows)
                event.changes.forEach { it.consume() }
            }
            .pointerInput(focus) { detectTapGestures { focus.requestFocus() } },
    ) {
        painter.Draw(snapshot, Modifier.fillMaxSize(), blink && alive, focused)
        // 使用 Compose 文本输入会话接收系统输入法提交，像素只由终端画布绘制。
        BasicTextField(
            value = input,
            onValueChange = { next ->
                if (next.composition != null) {
                    input = next
                } else {
                    if (next.text.isNotEmpty()) {
                        controller.sendText(next.text)
                        scroll = 0
                        blink = true
                    }
                    input = TextFieldValue()
                }
            },
            textStyle = painter.style.forInput(),
            cursorBrush = SolidColor(Color.Transparent),
            singleLine = true,
            modifier = Modifier.size(1.dp).alpha(0f)
                .semantics { contentDescription = accessibleName }
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val encoded = encodeEvent(event) ?: return@onPreviewKeyEvent false
                    scroll = 0
                    blink = true
                    controller.sendInput(encoded)
                    true
                },
        )
    }
}

@Composable
fun DesktopTerminalCanvas(
    snapshot: TerminalScreenSnapshot,
    modifier: Modifier = Modifier,
) {
    rememberTerminalPainter().Draw(snapshot, modifier, showCursor = true, focused = false)
}

@Composable
private fun rememberTerminalPainter(): TerminalPainter {
    // 行布局缓存承担复用，关闭 TextMeasurer 内层缓存，避免保留同一份段落两次。
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val style = MaterialTheme.typography.bodySmall.copy(
        fontFamily = InfinityMonospace,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
    val density = androidx.compose.ui.platform.LocalDensity.current
    val padding = with(density) { 12.dp.toPx() }
    return remember(measurer, scheme, dark, style, density, padding) {
        TerminalPainter(measurer, style, scheme.onSurface, scheme.surface, scheme.primary, dark, padding)
    }
}

private data class GlyphRun(val column: Int, val cells: Int, val text: String, val style: TerminalStyle)
private data class RunLayout(val run: GlyphRun, val text: TextLayoutResult?, val background: Color)

private class TerminalPainter(
    private val measurer: TextMeasurer,
    val style: TextStyle,
    private val ink: Color,
    private val background: Color,
    private val cursor: Color,
    private val dark: Boolean,
    val padding: Float,
) {
    private val metrics = measurer.measure("M", style = style, maxLines = 1, softWrap = false)
    val cellWidth = metrics.getHorizontalPosition(1, usePrimaryDirection = true).coerceAtLeast(1f)
    val lineHeight = metrics.size.height.coerceAtLeast(1).toFloat()

    // 缓冲区为未改动的行复用快照，此处也复用内容相同的布局。
    private val cache = object : LinkedHashMap<TerminalLineSnapshot, List<RunLayout>>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TerminalLineSnapshot, List<RunLayout>>): Boolean =
            size > 256
    }

    @Composable
    fun Draw(snapshot: TerminalScreenSnapshot, modifier: Modifier, showCursor: Boolean, focused: Boolean) {
        Canvas(modifier) {
            drawRect(background)
            val right = size.width - padding
            val bottom = size.height - padding
            if (right <= padding || bottom <= padding) return@Canvas
            clipRect(padding, padding, right, bottom) {
                for ((index, line) in snapshot.lines.withIndex()) {
                    val y = padding + index * lineHeight
                    if (y >= bottom) break
                    val layouts = cache.getOrPut(line) { buildLayouts(line) }
                    for ((run, _, fill) in layouts) {
                        if (fill == background) continue
                        drawRect(fill, Offset(padding + run.column * cellWidth, y), Size(run.cells * cellWidth, lineHeight))
                    }
                    for ((run, text) in layouts) {
                        if (text == null) continue
                        val x = padding + run.column * cellWidth
                        val runWidth = run.cells * cellWidth
                        val textInset = ((runWidth - text.size.width) / 2).coerceAtLeast(0f)
                        clipRect(x, y, x + runWidth, y + lineHeight) {
                            drawText(text, topLeft = Offset(x + textInset, y))
                        }
                    }
                }
                if (showCursor && snapshot.cursorVisible) {
                    val x = padding + snapshot.cursorColumn * cellWidth
                    val y = padding + snapshot.cursorRow * lineHeight
                    if (focused) {
                        drawRect(cursor.copy(alpha = .34f), Offset(x, y), Size(cellWidth, lineHeight))
                        drawRect(cursor, Offset(x, y + lineHeight - 2), Size(cellWidth, 2f))
                    } else {
                        drawRect(cursor, Offset(x, y), Size(cellWidth, lineHeight), style = Stroke(1f))
                    }
                }
            }
        }
    }

    private fun buildLayouts(line: TerminalLineSnapshot): List<RunLayout> = buildList {
        var column = 0
        while (column < line.cells.size) {
            val first = line.cells[column]
            if (first.width == 0) {
                column++
                continue
            }
            var end = column + first.width
            // ASCII 定宽字形可合并成段。其他字形按单元格定位，CJK 回退字体也使用固定列。
            if (isAscii(first)) {
                while (end < line.cells.size && line.cells[end].style == first.style && isAscii(line.cells[end])) end++
            }
            val text = buildString { for (index in column until end) line.cells[index].appendTo(this) }
            val run = GlyphRun(column, end - column, text, first.style)
            val fg = resolveTerminalColor(run.style.foreground, dark, ink, background)
            val bg = resolveTerminalColor(run.style.background, dark, background, ink)
            val foreground = if (run.style.inverse) bg else fg
            val layout = if (run.text.isBlank() && !run.style.underline) null else measurer.measure(
                text = run.text,
                style = style.copy(
                    color = foreground.copy(alpha = if (run.style.faint) .65f else 1f),
                    fontWeight = if (run.style.bold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (run.style.italic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (run.style.underline) TextDecoration.Underline else TextDecoration.None,
                ),
                maxLines = 1,
                softWrap = false,
            )
            add(RunLayout(run, layout, if (run.style.inverse) fg else bg))
            column = end
        }
    }

    private fun isAscii(cell: TerminalCell) = cell.width == 1 && cell.codePoint in 32..126 && cell.combining.isEmpty()
}

private val terminalKeyMap = mapOf(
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

private fun encodeEvent(event: KeyEvent): ByteArray? {
    val modifiers = TerminalModifiers(event.isCtrlPressed, event.isAltPressed, event.isShiftPressed, event.isMetaPressed)
    val key = terminalKeyMap[event.key]
    if (key != null && (key <= TerminalKey.ESCAPE || modifiers.ctrl)) return DesktopTerminalKeys.encode(key, modifiers)
    if (!modifiers.alt || modifiers.meta) return null
    val point = event.utf16CodePoint
    val input = if (point in 32..0xfffd && !Character.isISOControl(point)) point.toChar().toString() else ""
    return DesktopTerminalKeys.encode(key, modifiers, input)
}
