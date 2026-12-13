package com.promenar.infinity.ui.linux.terminal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.linux_terminal_job_waiting
import com.promenar.infinity.resources.linux_terminal_key_down
import com.promenar.infinity.resources.linux_terminal_key_left
import com.promenar.infinity.resources.linux_terminal_key_right
import com.promenar.infinity.resources.linux_terminal_key_up
import com.promenar.infinity.resources.linux_terminal_keyboard
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.common.resolveInfinityButtonSpec
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 额外按键：两行七列的紧凑网格，与 Termux 按键行同为 40dp 高。
 * 上行 `Esc / - | ~ ↑ 键盘`，下行 `Tab Ctrl Alt ← ↓ →`；Ctrl、Alt 各占一格半，使 ↑ 与 ↓ 对齐在同一列。
 * SSH 终端共用同一按键行。
 */
@Composable
internal fun ExtraKeys(
    modifiers: TerminalModifiers,
    enabled: Boolean,
    imeVisible: Boolean,
    onKey: (TerminalExtraKey) -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onToggleKeyboard: () -> Unit,
) {
    val gap = InfinitySpacing.XSmall
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides CompactTouchTarget) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                KeyButton("Esc", TerminalExtraKey.ESC.id, enabled) { onKey(TerminalExtraKey.ESC) }
                KeyButton("/", TerminalExtraKey.SLASH.id, enabled) { onKey(TerminalExtraKey.SLASH) }
                KeyButton("-", TerminalExtraKey.DASH.id, enabled) { onKey(TerminalExtraKey.DASH) }
                KeyButton("|", TerminalExtraKey.PIPE.id, enabled) { onKey(TerminalExtraKey.PIPE) }
                KeyButton("~", TerminalExtraKey.TILDE.id, enabled) { onKey(TerminalExtraKey.TILDE) }
                ArrowKey("↑", TerminalExtraKey.UP, Res.string.linux_terminal_key_up, enabled, onKey)
                KeyButton(
                    label = null,
                    icon = if (imeVisible) Icons.Rounded.KeyboardHide else Icons.Rounded.Keyboard,
                    id = "keyboard",
                    enabled = enabled,
                    selected = imeVisible,
                    description = stringResource(Res.string.linux_terminal_keyboard),
                    tag = UiTags.LINUX_TERMINAL_KEYBOARD,
                    onClick = onToggleKeyboard,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                KeyButton("Tab", TerminalExtraKey.TAB.id, enabled) { onKey(TerminalExtraKey.TAB) }
                KeyButton("Ctrl", "ctrl", enabled, selected = modifiers.ctrl, weight = 1.5f, onClick = onToggleCtrl)
                KeyButton("Alt", "alt", enabled, selected = modifiers.alt, weight = 1.5f, onClick = onToggleAlt)
                ArrowKey("←", TerminalExtraKey.LEFT, Res.string.linux_terminal_key_left, enabled, onKey)
                ArrowKey("↓", TerminalExtraKey.DOWN, Res.string.linux_terminal_key_down, enabled, onKey)
                ArrowKey("→", TerminalExtraKey.RIGHT, Res.string.linux_terminal_key_right, enabled, onKey)
            }
        }
    }
}

/** 方向键是按钮符号而非输入字符；JetBrains Mono 的箭头只占一格宽度，在按键上显得过小，改用系统字体。 */
@Composable
private fun RowScope.ArrowKey(
    label: String,
    key: TerminalExtraKey,
    description: StringResource,
    enabled: Boolean,
    onKey: (TerminalExtraKey) -> Unit,
) = KeyButton(label, key.id, enabled, monospace = false, description = stringResource(description)) { onKey(key) }

/** 终端页签与按键行的紧凑触控高度。 */
private val CompactTouchTarget = 40.dp

@Composable
private fun RowScope.KeyButton(
    label: String?,
    id: String,
    enabled: Boolean,
    selected: Boolean = false,
    description: String? = null,
    weight: Float = 1f,
    monospace: Boolean = true,
    icon: ImageVector? = null,
    tag: String = UiTags.linuxTerminalKey(id),
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.small
    val spec = resolveInfinityButtonSpec(
        variant = if (selected) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
        enabled = enabled,
    )
    val interactionSource = remember { MutableInteractionSource() }
    CompositionLocalProvider(LocalContentColor provides spec.content) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(weight)
                .height(CompactTouchTarget)
                .clip(shape)
                .drawWithCache {
                    val bgBrush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                    onDrawBehind { drawRect(brush = bgBrush) }
                }
                .obsidianTopGlint(spec.topGlint, cornerRadius = 8.dp, strokeWidth = spec.topGlintWidth)
                .then(
                    if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                        Modifier.border(spec.borderWidth, spec.borderColor, shape)
                    } else {
                        Modifier
                    },
                )
                .infinityPointerHand(enabled)
                .selectable(
                    selected = selected,
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = InfinityIndication,
                    onClick = onClick,
                )
                .testTag(tag)
                .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = spec.content)
            } else if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = if (monospace) InfinityMonospace else null,
                    maxLines = 1,
                    softWrap = false,
                    color = spec.content,
                )
            }
        }
    }
}

/** 平台 ANSI 文本着色入口：Android 复用既有 AnsiParser/OutputDocument，Desktop 原生解析并复用 InfinityAnsi 调色板。 */
internal expect fun formatTerminalAnsiOutput(
    text: String,
    dark: Boolean,
    foreground: Color,
    stderr: Color,
    separator: Color,
    match: Color,
    onMatch: Color,
    currentMatch: Color,
    onCurrentMatch: Color,
): AnnotatedString?

/**
 * 只读的等宽输出区：解析 ANSI 颜色，跟随尾部直到用户向上翻看。也用于预览中代替 TerminalView。
 */
@Composable
fun JobOutputPane(
    text: String?,
    scrollState: ScrollState,
    follow: Boolean,
    onFollowChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val annotated = remember(text, dark, scheme) {
        formatTerminalAnsiOutput(
            text = text.orEmpty(),
            dark = dark,
            foreground = scheme.onSurface,
            stderr = scheme.error,
            separator = scheme.onSurfaceVariant,
            match = scheme.tertiaryContainer,
            onMatch = scheme.onTertiaryContainer,
            currentMatch = scheme.primary,
            onCurrentMatch = scheme.onPrimary,
        )
    }
    LaunchedEffect(scrollState, follow) {
        if (!follow) return@LaunchedEffect
        snapshotFlow { scrollState.maxValue }.collect { scrollState.scrollTo(it) }
    }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress to scrollState.value }.collect { (scrolling, value) ->
            if (scrolling) onFollowChange(value >= scrollState.maxValue - 8)
        }
    }
    Surface(
        color = scheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.testTag(UiTags.LINUX_TERMINAL_JOB_OUTPUT),
    ) {
        if (annotated == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.linux_terminal_job_waiting), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        } else {
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, color = scheme.onSurface),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(InfinitySpacing.Medium),
            )
        }
    }
}

/** 预览与截图测试使用：带固定滚动状态的只读输出区。 */
@Composable
fun TerminalTextPreviewPane(text: String, modifier: Modifier = Modifier) {
    JobOutputPane(text = text, scrollState = rememberScrollState(), follow = false, onFollowChange = {}, modifier = modifier)
}
