package com.promenar.infinity.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.nativebridge.MacSeatbeltTier
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay

internal enum class DesktopWorkspace(val icon: ImageVector) {
    CHAT(Icons.Rounded.ChatBubbleOutline),
    THEATER(Icons.Rounded.Theaters),
    RECORDING(Icons.Rounded.MicNone),
    SYNC(Icons.Rounded.Sync),
    SETTINGS(Icons.Rounded.Settings),
}

internal enum class TheaterDetail(val label: String) {
    STATE("状态"), DICE("判定"), BOOKMARKS("存档"), RELATIONS("关系"),
    PORTRAITS("立绘"), REHEARSAL("试演"), CONTRACT("能力"),
}

internal enum class SyncLayer(val label: String, val size: String) {
    CORE("核心会话与设置", "18.4 MB"), SECRETS("API 密钥与 SSH 凭据", "24 KB"),
    AVATARS("自定义头像", "4.1 MB"), WORKSPACE("工作区文件", "32.7 MB"), VOICES("声纹库", "3.6 MB"),
}

internal data class DesktopPrototypeState(
    val workspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    val dark: Boolean = true,
    val inspector: Boolean = true,
    val commands: Boolean = false,
    val liveTerminal: Boolean = false,
    val terminalTier: MacSeatbeltTier = MacSeatbeltTier.READ_ONLY,
    val terminalGeneration: Int = 0,
    val chatSession: Int = 0,
    val theaterDetail: TheaterDetail = TheaterDetail.STATE,
    val theaterScene: Int = 0,
    val recording: Boolean = false,
    val voiceIndex: Int = 0,
    val syncLayers: Set<SyncLayer> = SyncLayer.entries.toSet(),
    val syncReceive: Boolean = false,
)

@Composable
internal fun DesktopPrototypeShowcase(
    state: DesktopPrototypeState,
    strings: DesktopShellStrings,
    onStateChange: (DesktopPrototypeState) -> Unit = {},
    terminal: DesktopTerminalController? = null,
    terminalError: String? = null,
    interactiveTerminal: Boolean = false,
    nativeSidebar: Boolean = false,
    fixedTime: Float? = null,
    onSidebarBounds: (Rect) -> Unit = {},
    onDragRegions: (String) -> Unit = {},
) {
    InfinityTheme(darkTheme = state.dark) {
        val scheme = MaterialTheme.colorScheme
        val reduce = LocalDesktopReduceMotion.current
        val density = LocalDensity.current.density
        val inspectorVisible = state.inspector && state.workspace in setOf(DesktopWorkspace.CHAT, DesktopWorkspace.THEATER)
        Box(
            Modifier.fillMaxSize().onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Escape && state.commands) {
                    onStateChange(state.copy(commands = false))
                    true
                } else false
            },
        ) {
            Column(Modifier.fillMaxSize()) {
                ShellHeader(state, strings, onStateChange, nativeSidebar) { bounds ->
                    val width = bounds.width / density
                    val height = bounds.height / density
                    // 红绿灯与右侧操作区保持原生点击分发，中间留作窗口拖动。
                    onDragRegions("0,0,$width,$height|0,0,90,$height;${(width - 350).coerceAtLeast(90f)},0,350,$height")
                }
                Row(Modifier.fillMaxSize()) {
                    ShellSidebar(
                        state, strings, onStateChange, nativeSidebar,
                        Modifier.width(226.dp).fillMaxHeight().onGloballyPositioned {
                            val bounds = it.boundsInWindow()
                            onSidebarBounds(Rect(bounds.left / density, bounds.top / density, bounds.right / density, bounds.bottom / density))
                        },
                    )
                    EdgeDivider()
                    Box(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
                        when (state.workspace) {
                            DesktopWorkspace.CHAT -> ChatPrototype(state, fixedTime)
                            DesktopWorkspace.THEATER -> TheaterStagePrototype(state)
                            DesktopWorkspace.RECORDING -> RecordingPrototype(state, onStateChange)
                            DesktopWorkspace.SYNC -> SyncPrototype(state, onStateChange)
                            DesktopWorkspace.SETTINGS -> SettingsPrototype(state, onStateChange)
                        }
                    }

                    AnimatedVisibility(
                        visible = inspectorVisible,
                        enter = if (reduce) EnterTransition.None else expandHorizontally(tween(200)) + fadeIn(tween(180)),
                        exit = if (reduce) ExitTransition.None else shrinkHorizontally(tween(200)) + fadeOut(tween(125)),
                    ) {
                        Row(Modifier.fillMaxHeight().width(352.dp)) {
                            EdgeDivider()
                            Column(Modifier.fillMaxSize().background(scheme.surfaceContainerLowest)) {
                                if (state.workspace == DesktopWorkspace.THEATER) {
                                    TheaterInspectorPrototype(state, onStateChange)
                                } else {
                                    TerminalInspector(state, onStateChange, terminal, terminalError, interactiveTerminal)
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.commands,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = if (reduce) EnterTransition.None else fadeIn(tween(145)),
                exit = if (reduce) ExitTransition.None else fadeOut(tween(115)),
            ) {
                CommandPalette(state, strings, onStateChange)
            }
        }
    }
}

@Composable
private fun ShellHeader(
    state: DesktopPrototypeState,
    strings: DesktopShellStrings,
    onStateChange: (DesktopPrototypeState) -> Unit,
    native: Boolean,
    onBounds: (Rect) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(scheme.surfaceContainerLowest.copy(alpha = if (native) .93f else 1f))) {
        Row(
            Modifier.fillMaxWidth().height(54.dp).onGloballyPositioned { onBounds(it.boundsInWindow()) }
                .padding(start = 20.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (native) Spacer(Modifier.width(67.dp))
            BrandMark(Modifier.size(24.dp))
            OneLine(strings.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.width(8.dp))
            OneLine(strings.workspaces[state.workspace.ordinal], color = scheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            DesktopAction(strings.commands, Icons.Rounded.Search) { onStateChange(state.copy(commands = !state.commands)) }
            DesktopAction(strings.inspector, Icons.AutoMirrored.Rounded.ViewSidebar, active = state.inspector, iconOnly = true) {
                onStateChange(state.copy(inspector = !state.inspector))
            }
            DesktopAction(strings.appearance, if (state.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, iconOnly = true) {
                onStateChange(state.copy(dark = !state.dark))
            }
        }
        Hairline()
    }
}

@Composable
private fun ShellSidebar(
    state: DesktopPrototypeState,
    strings: DesktopShellStrings,
    onStateChange: (DesktopPrototypeState) -> Unit,
    native: Boolean,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.background(scheme.surfaceContainerLow.copy(alpha = if (native) .66f else 1f))
            .padding(horizontal = 14.dp, vertical = 18.dp),
    ) {
        SectionLabel(strings.workspace, Modifier.padding(horizontal = 6.dp))
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DesktopWorkspace.entries.forEach { workspace ->
                DesktopAction(
                    strings.workspaces[workspace.ordinal], workspace.icon,
                    modifier = Modifier.fillMaxWidth(),
                    active = state.workspace == workspace,
                    trailing = "⌘${workspace.ordinal + 1}",
                ) { onStateChange(state.copy(workspace = workspace, commands = false)) }
            }
        }
        Spacer(Modifier.height(26.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))
        when (state.workspace) {
            DesktopWorkspace.CHAT -> {
                SectionLabel("最近会话", Modifier.padding(horizontal = 6.dp))
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    chatSessions.forEachIndexed { index, label ->
                        DesktopAction(label, modifier = Modifier.fillMaxWidth(), active = index == state.chatSession) {
                            onStateChange(state.copy(chatSession = index))
                        }
                    }
                }
            }
            DesktopWorkspace.THEATER -> {
                SectionLabel("场次", Modifier.padding(horizontal = 6.dp))
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    theaterScenes.forEachIndexed { index, label ->
                        DesktopAction(label, modifier = Modifier.fillMaxWidth(), active = state.theaterScene == index) {
                            onStateChange(state.copy(theaterScene = index))
                        }
                    }
                }
            }
            else -> Unit
        }
        Spacer(Modifier.weight(1f))
        Hairline()
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                OneLine("本地工作区", style = MaterialTheme.typography.labelMedium)
                OneLine("桌面原型", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun CommandPalette(
    state: DesktopPrototypeState,
    strings: DesktopShellStrings,
    onStateChange: (DesktopPrototypeState) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier.padding(top = 72.dp).width(412.dp).focusRequester(focus).focusable().clip(InfinityShapeTokens.Large)
            .background(scheme.surfaceContainerHigh).border(1.dp, scheme.outlineVariant, InfinityShapeTokens.Large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OneLine(strings.commands, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            DesktopAction("关闭快速命令", Icons.Rounded.Close, iconOnly = true) {
                onStateChange(state.copy(commands = false))
            }
        }
        Hairline()
        DesktopWorkspace.entries.forEach { workspace ->
            DesktopAction(
                strings.workspaces[workspace.ordinal], workspace.icon,
                modifier = Modifier.fillMaxWidth(), active = state.workspace == workspace,
                trailing = "⌘${workspace.ordinal + 1}",
            ) { onStateChange(state.copy(workspace = workspace, commands = false)) }
        }
    }
}

@Composable
internal fun DesktopAction(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    iconOnly: Boolean = false,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = InfinityShapeTokens.Chip
    val ink = if (active) scheme.primary else scheme.onSurface
    Row(
        modifier.defaultMinSize(minWidth = if (iconOnly) 36.dp else 52.dp, minHeight = 36.dp)
            .clip(shape)
            .background(if (active) scheme.primary.copy(alpha = .12f) else scheme.surfaceContainerHigh.copy(alpha = .64f))
            .border(1.dp, if (active) scheme.primary.copy(alpha = .58f) else scheme.outlineVariant.copy(alpha = .70f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                if (iconOnly) contentDescription = label
                if (active) selected = true
            }
            .padding(horizontal = if (iconOnly) 8.dp else 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = ink)
        if (!iconOnly) {
            val textModifier = if (trailing != null) Modifier.weight(1f) else Modifier
            OneLine(label, textModifier, ink, MaterialTheme.typography.labelMedium)
        }
        if (trailing != null) Mono(trailing, color = scheme.onSurfaceVariant)
    }
}

@Composable
internal fun OneLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) = Text(
    text, modifier, color = color,
    style = style.copy(fontFeatureSettings = style.fontFeatureSettings ?: "tnum"),
    maxLines = 1, overflow = TextOverflow.Ellipsis,
)

@Composable
internal fun Mono(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    style: TextStyle = MaterialTheme.typography.labelMedium,
) = OneLine(text, modifier, color, style.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"))

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    OneLine(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.typography.labelMedium)
}

@Composable
internal fun Hairline() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .68f))

@Composable
private fun EdgeDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .68f)))
}

@Composable
internal fun PanelHeading(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        OneLine(title, style = MaterialTheme.typography.headlineLarge)
        OneLine(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = InfinityShapeTokens.Large
    Column(
        modifier.clip(shape).background(tint)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .67f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
        content = content,
    )
}

@Composable
internal fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        content = content,
    )
}

@Composable
internal fun StatusDot(text: String, color: Color = MaterialTheme.infinityDomainColors.success) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Canvas(Modifier.size(7.dp)) { drawCircle(color) }
        OneLine(text, color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun BrandMark(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier.clip(InfinityShapeTokens.Small).background(scheme.primary.copy(alpha = .18f))) {
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * .19f, center.y)
            cubicTo(size.width * .19f, size.height * .15f, size.width * .50f, size.height * .21f, center.x, center.y)
            cubicTo(size.width * .65f, size.height * .81f, size.width * .81f, size.height * .74f, size.width * .81f, center.y)
            cubicTo(size.width * .81f, size.height * .19f, size.width * .64f, size.height * .23f, center.x, center.y)
            cubicTo(size.width * .42f, size.height * .80f, size.width * .19f, size.height * .77f, size.width * .19f, center.y)
        }
        drawPath(path, scheme.primary, style = Stroke(1.4.dp.toPx()))
    }
}

@Composable
internal fun ComposerGlow(modifier: Modifier, fixedTime: Float?, content: @Composable BoxScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val reduce = LocalDesktopReduceMotion.current
    val shader = remember { createDesktopComposerHalo() }
    var time by remember { mutableFloatStateOf(fixedTime ?: 2.6f) }
    LaunchedEffect(fixedTime, reduce) {
        if (fixedTime != null || reduce) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            time = withFrameNanos { ((it - start) / 1e9).toFloat() }
            delay(24)
        }
    }
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val padding = 24.dp.toPx()
            if (size.width <= 2 * padding || size.height <= 2 * padding) return@Canvas
            val phase = fixedTime ?: if (reduce) 2.6f else time
            shader.setFloatUniform("center", center.x, center.y)
            shader.setFloatUniform("halfSize", center.x - padding, center.y - padding)
            shader.setFloatUniform("radius", 24.dp.toPx())
            shader.setFloatUniform("density", density)
            shader.setFloatUniform("time", phase)
            shader.setFloatUniform("gen", if (dark) .86f else .62f)
            shader.setFloatUniform("err", 0f)
            shader.setFloatUniform("head", phase * .64f)
            shader.setFloatUniform("lightMode", if (dark) 0f else 1f)
            shader.setColorUniform("colorA", scheme.primary)
            shader.setColorUniform("colorB", scheme.tertiary)
            shader.setColorUniform("colorErr", scheme.error)
            drawRect(shader.toComposeShaderBrush(), topLeft = Offset.Zero)
        }
        Box(Modifier.fillMaxWidth().padding(24.dp), content = content)
    }
}
