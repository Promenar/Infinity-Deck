package com.promenar.infinity.desktop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 桌面端工作区路由枚举：
 * 上区 4 项业务工作区：对话 ⌘1 / 剧场 ⌘2 / 资料 ⌘3 / 录音 ⌘4；
 * 下区系统控制：同步悬停监控、外观三态切换（⌘⇧D）与设置（⌘,）；跨设备同步保留 `--workspace sync` 与 ⌘K 直达入口。
 */
internal enum class DesktopWorkspace(
    val label: String,
    val shortcut: String,
    val isPrimaryNav: Boolean = true,
) {
    CHAT("对话", "⌘1", isPrimaryNav = true),
    THEATER("剧场", "⌘2", isPrimaryNav = true),
    LIBRARY("资料", "⌘3", isPrimaryNav = true),
    RECORDING("录音", "⌘4", isPrimaryNav = true),
    SETTINGS("设置", "⌘,", isPrimaryNav = false),
    SYNC("同步", "", isPrimaryNav = false),
}

internal enum class DesktopButtonTone { PRIMARY, SECONDARY, TONAL, DANGER }

internal enum class DesktopBadgeTone { NEUTRAL, ACCENT, SUCCESS, WARNING, DANGER }

private fun Modifier.desktopPointerHand(enabled: Boolean): Modifier =
    if (enabled) pointerHoverIcon(PointerIcon.Hand) else this

@Composable
internal fun DesktopOneLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    fontWeight: FontWeight? = null,
) = Text(
    text = text,
    modifier = modifier,
    color = color,
    style = style.copy(
        fontWeight = fontWeight ?: style.fontWeight,
        fontFeatureSettings = style.fontFeatureSettings ?: "tnum",
    ),
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
)

@Composable
internal fun DesktopMono(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    maxLines: Int = 1,
) = Text(
    text = text,
    modifier = modifier,
    color = color,
    style = style.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
internal fun DesktopHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    )
}

@Composable
internal fun DesktopVerticalDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    )
}

@Composable
internal fun DesktopIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tone: DesktopButtonTone = DesktopButtonTone.SECONDARY,
    enabled: Boolean = true,
    size: Dp = 32.dp,
    circular: Boolean = false,
    onHoverChanged: ((Boolean) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    if (onHoverChanged != null) {
        LaunchedEffect(hovered) {
            onHoverChanged(hovered)
        }
    }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) 0.94f else 1f,
        animationSpec = tween(durationMillis = if (reduce) 0 else if (pressed) 60 else 150),
        label = "desktopIconButtonPressScale",
    )
    val shape = if (circular) CircleShape else RoundedCornerShape(9.dp)
    val bg = when {
        tone == DesktopButtonTone.PRIMARY -> if (hovered) scheme.primary.copy(alpha = 0.88f) else scheme.primary
        tone == DesktopButtonTone.DANGER -> scheme.error.copy(alpha = if (hovered) 0.24f else 0.14f)
        active -> scheme.primary.copy(alpha = 0.18f)
        hovered -> scheme.surfaceContainerHighest
        else -> scheme.surfaceContainerHigh
    }.let { if (enabled) it else it.copy(alpha = 0.45f) }
    val borderColor = when {
        tone == DesktopButtonTone.PRIMARY -> Color.Transparent
        tone == DesktopButtonTone.DANGER -> scheme.error.copy(alpha = 0.40f)
        active -> scheme.primary.copy(alpha = 0.42f)
        else -> scheme.outlineVariant.copy(alpha = 0.75f)
    }
    val tint = when {
        tone == DesktopButtonTone.PRIMARY -> scheme.onPrimary
        tone == DesktopButtonTone.DANGER -> scheme.error
        active -> scheme.primary
        else -> scheme.onSurfaceVariant
    }.let { if (enabled) it else it.copy(alpha = 0.45f) }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .size(size)
            .clip(shape)
            .background(bg)
            .then(if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .desktopPointerHand(enabled)
            .hoverable(interaction)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.52f), tint = tint)
    }
}

@Composable
internal fun DesktopBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: DesktopBadgeTone = DesktopBadgeTone.NEUTRAL,
    mono: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = RoundedCornerShape(7.dp)
    val (bg, border, fg) = when (tone) {
        DesktopBadgeTone.ACCENT -> Triple(scheme.primary.copy(alpha = 0.16f), scheme.primary.copy(alpha = 0.36f), scheme.primary)
        DesktopBadgeTone.SUCCESS -> Triple(domain.success.copy(alpha = 0.14f), domain.success.copy(alpha = 0.36f), domain.success)
        DesktopBadgeTone.WARNING -> Triple(domain.warning.copy(alpha = 0.14f), domain.warning.copy(alpha = 0.36f), domain.warning)
        DesktopBadgeTone.DANGER -> Triple(scheme.error.copy(alpha = 0.14f), scheme.error.copy(alpha = 0.36f), scheme.error)
        DesktopBadgeTone.NEUTRAL -> Triple(scheme.surfaceContainerHigh, scheme.outlineVariant.copy(alpha = 0.72f), scheme.onSurfaceVariant)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (mono) {
            DesktopMono(text, color = fg, style = MaterialTheme.typography.labelSmall)
        } else {
            DesktopOneLine(text, color = fg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun DesktopCard(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
    cornerRadius: Dp = 16.dp,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(tint)
            .border(1.dp, borderColor, shape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
internal fun DesktopTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    leadingIcon: ImageVector? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = InfinityShapeTokens.Field
    var focused by remember { mutableStateOf(false) }
    val borderColor = if (focused && enabled) scheme.primary.copy(alpha = 0.85f) else scheme.outlineVariant.copy(alpha = 0.78f)
    val borderWidth = if (focused && enabled) 1.2.dp else 1.dp

    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.50f)
            .clip(shape)
            .background(scheme.surfaceContainer)
            .border(borderWidth, borderColor, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(16.dp).padding(top = if (singleLine) 0.dp else 2.dp),
                tint = if (focused && enabled) scheme.primary else scheme.onSurfaceVariant,
            )
        }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodyMedium.forInput(),
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .then(if (onKeyEvent != null) Modifier.onPreviewKeyEvent(onKeyEvent) else Modifier),
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                textStyle = MaterialTheme.typography.bodyMedium.forInput().copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
            )
        }
    }
}

@Composable
internal fun DesktopBrandMark(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Canvas(
        modifier
            .clip(shape)
            .background(scheme.primary.copy(alpha = 0.16f))
            .border(1.dp, scheme.primary.copy(alpha = 0.34f), shape),
    ) {
        val path = Path().apply {
            moveTo(size.width * 0.19f, center.y)
            cubicTo(size.width * 0.19f, size.height * 0.16f, size.width * 0.49f, size.height * 0.22f, center.x, center.y)
            cubicTo(size.width * 0.64f, size.height * 0.80f, size.width * 0.81f, size.height * 0.74f, size.width * 0.81f, center.y)
            cubicTo(size.width * 0.81f, size.height * 0.20f, size.width * 0.64f, size.height * 0.24f, center.x, center.y)
            cubicTo(size.width * 0.43f, size.height * 0.79f, size.width * 0.19f, size.height * 0.76f, size.width * 0.19f, center.y)
        }
        drawPath(path, scheme.primary, style = Stroke(1.8.dp.toPx()))
    }
}
