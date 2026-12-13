package com.promenar.infinity.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.promenar.infinity.desktop.createDesktopComposerHalo
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/** 桌面端三栏顶栏统一基准高度（56dp + 底部 1dp 细线）。 */
internal val DesktopPaneHeaderHeight: Dp = 56.dp

/**
 * 桌面端工作区路由枚举：
 * 一级主标签对齐 Android `MainTabScaffold.kt`（对话 ⌘1 / 剧场 ⌘2 / 资料 ⌘3 / 设置 ⌘4）；
 * 离线录音（⌘5）位于导航轨下部快捷工具槽；跨设备同步回归「设置 → 跨设备同步与备份」受控路由。
 */
internal enum class DesktopWorkspace(
    val label: String,
    val shortcut: String,
    val isPrimaryNav: Boolean = true,
) {
    CHAT("对话", "⌘1", isPrimaryNav = true),
    THEATER("剧场", "⌘2", isPrimaryNav = true),
    LIBRARY("资料", "⌘3", isPrimaryNav = true),
    SETTINGS("设置", "⌘4", isPrimaryNav = true),
    RECORDING("录音", "⌘5", isPrimaryNav = false),
    SYNC("同步", "", isPrimaryNav = false),
}

internal enum class DesktopButtonTone { PRIMARY, SECONDARY, TONAL, DANGER }

internal enum class DesktopBannerTone { INFO, SUCCESS, WARNING, DANGER }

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
internal fun DesktopReading(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) = Text(
    text = text,
    modifier = modifier,
    color = color,
    style = MaterialTheme.typography.bodyMedium.forReading().copy(fontFeatureSettings = "tnum"),
)

/** 多行不截断辅助说明文本（对齐 DESIGN_SYSTEM.md 去框化排印注记与 T4 说明文规范）。 */
@Composable
internal fun DesktopHelperText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
    style: TextStyle = MaterialTheme.typography.bodySmall,
    maxLines: Int = Int.MAX_VALUE,
) = Text(
    text = text,
    modifier = modifier,
    color = color,
    style = style.forReading().copy(fontFeatureSettings = style.fontFeatureSettings ?: "tnum"),
    maxLines = maxLines,
    overflow = if (maxLines < Int.MAX_VALUE) TextOverflow.Ellipsis else TextOverflow.Clip,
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

/** 统一三栏顶栏基准线原语：固定 56dp 高度 + 可选底部 1dp 细线，确保左/中/右三栏顶栏水平齐平。 */
@Composable
internal fun DesktopPaneHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleMono: Boolean = false,
    horizontalPadding: Dp = 16.dp,
    showDivider: Boolean = true,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DesktopPaneHeaderHeight)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            leading?.invoke(this)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val sub = subtitle?.takeIf { it.isNotBlank() }
                DesktopOneLine(
                    text = title,
                    style = if (sub != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (sub != null) {
                    if (subtitleMono) {
                        DesktopMono(
                            text = sub,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    } else {
                        DesktopOneLine(
                            text = sub,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            if (trailing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = trailing,
                )
            }
        }
        if (showDivider) {
            DesktopHairline()
        }
    }
}

@Composable
internal fun DesktopSectionHeader(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DesktopOneLine(
            text = title,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
        if (trailing != null) {
            DesktopMono(
                text = trailing,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun DesktopButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: DesktopButtonTone = DesktopButtonTone.SECONDARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) 0.975f else 1f,
        animationSpec = tween(durationMillis = if (reduce) 0 else if (pressed) 60 else 150),
        label = "desktopButtonPressScale",
    )
    val shape = RoundedCornerShape(if (compact) 8.dp else 10.dp)
    val background = when (tone) {
        DesktopButtonTone.PRIMARY -> if (hovered) scheme.primary.copy(alpha = 0.90f) else scheme.primary
        DesktopButtonTone.TONAL -> if (hovered) scheme.primary.copy(alpha = 0.24f) else scheme.primary.copy(alpha = 0.16f)
        DesktopButtonTone.DANGER -> if (hovered) scheme.error.copy(alpha = 0.24f) else scheme.error.copy(alpha = 0.14f)
        DesktopButtonTone.SECONDARY -> if (hovered) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh
    }.let { if (enabled) it else it.copy(alpha = 0.45f) }
    val borderColor = when (tone) {
        DesktopButtonTone.PRIMARY -> Color.Transparent
        DesktopButtonTone.TONAL -> scheme.primary.copy(alpha = 0.40f)
        DesktopButtonTone.DANGER -> scheme.error.copy(alpha = 0.42f)
        DesktopButtonTone.SECONDARY -> scheme.outlineVariant.copy(alpha = 0.85f)
    }
    val contentColor = when (tone) {
        DesktopButtonTone.PRIMARY -> scheme.onPrimary
        DesktopButtonTone.TONAL -> scheme.primary
        DesktopButtonTone.DANGER -> scheme.error
        DesktopButtonTone.SECONDARY -> scheme.onSurface
    }.let { if (enabled) it else it.copy(alpha = 0.50f) }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .defaultMinSize(minHeight = if (compact) 30.dp else 34.dp)
            .clip(shape)
            .background(background)
            .then(if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .desktopPointerHand(enabled)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 14.dp else 16.dp), tint = contentColor)
        }
        DesktopOneLine(
            text = label,
            color = contentColor,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = if (tone == DesktopButtonTone.PRIMARY) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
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
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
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
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tint)
    }
}

internal enum class DesktopBadgeTone { NEUTRAL, ACCENT, SUCCESS, WARNING, DANGER }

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
internal fun DesktopSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val trackShape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val thumbShape = RoundedCornerShape(if (compact) 8.dp else 9.dp)
    Row(
        modifier = modifier
            .clip(trackShape)
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), trackShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selectedIndex
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val bg = when {
                active -> scheme.surfaceContainerHighest
                hovered -> scheme.surfaceContainerHigh.copy(alpha = 0.65f)
                else -> Color.Transparent
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 28.dp else 32.dp)
                    .clip(thumbShape)
                    .background(bg)
                    .then(
                        if (active) Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.80f), thumbShape)
                        else Modifier,
                    )
                    .desktopPointerHand(true)
                    .hoverable(interaction)
                    .semantics { selected = active }
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                DesktopOneLine(
                    text = label,
                    color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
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
internal fun DesktopListGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = InfinityShapeTokens.ListGroup
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), shape),
        content = content,
    )
}

/**
 * 对齐 Android `InfinitySettingsSection`：分组标题 + 连续 20dp 圆角列表组 + 去框化排印脚注。
 */
@Composable
internal fun DesktopSettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    trailingHeader: String? = null,
    footer: String? = null,
    bottomSpacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        DesktopSectionHeader(
            title = title,
            trailing = trailingHeader,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        DesktopListGroup(content = content)
        if (!footer.isNullOrBlank()) {
            DesktopHelperText(
                text = footer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (bottomSpacing > 0.dp) {
            Spacer(Modifier.height(bottomSpacing))
        }
    }
}

/**
 * 对齐 Android `InfinitySettingsItem`：统一行高档位（48 / 60 / 72dp）、图标槽、层级防倒挂与悬浮/选中反馈。
 */
@Composable
internal fun DesktopSettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
    subtitleMaxLines: Int = 1,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val hasSubtitle = !subtitle.isNullOrBlank()
    val minHeight = when {
        !hasSubtitle -> 48.dp
        subtitleMaxLines > 1 -> 72.dp
        else -> 60.dp
    }
    val rowBg = when {
        selected -> scheme.primary.copy(alpha = 0.14f)
        hovered && onClick != null && enabled -> scheme.surfaceContainerHigh.copy(alpha = 0.65f)
        else -> Color.Transparent
    }
    val titleColor = when {
        destructive -> scheme.error
        selected -> scheme.primary
        else -> scheme.onSurface
    }
    val iconTint = when {
        destructive -> scheme.error
        selected -> scheme.primary
        else -> scheme.onSurfaceVariant
    }

    val clickMod = if (onClick != null) {
        Modifier
            .desktopPointerHand(enabled)
            .hoverable(interaction)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(rowBg)
            .alpha(if (enabled) 1f else 0.42f)
            .semantics { if (selected) this.selected = true }
            .then(clickMod)
            .padding(horizontal = 16.dp, vertical = if (hasSubtitle) 10.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingContent != null) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { leadingContent() }
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconTint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DesktopOneLine(
                text = title,
                color = titleColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                if (subtitleMaxLines <= 1) {
                    DesktopOneLine(
                        text = subtitle,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    DesktopHelperText(
                        text = subtitle,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = subtitleMaxLines,
                    )
                }
            }
        }
        if (trailingContent != null) {
            trailingContent()
        } else if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 对齐 Android `InfinityValueRow`：左侧标题/副标题 + 右侧等宽数字或等宽标识取值 + 可选右箭头。
 */
@Composable
internal fun DesktopValueRow(
    title: String,
    value: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    monoValue: Boolean = false,
    enabled: Boolean = true,
    showChevron: Boolean = onClick != null,
) {
    val scheme = MaterialTheme.colorScheme
    DesktopSettingsItem(
        title = title,
        subtitle = subtitle,
        icon = icon,
        enabled = enabled,
        onClick = onClick,
        modifier = modifier.semantics { stateDescription = value },
        trailingContent = {
            Row(
                modifier = Modifier.widthIn(max = 280.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (monoValue) {
                    DesktopMono(
                        text = value,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                } else {
                    DesktopOneLine(
                        text = value,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (showChevron) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

/**
 * 双列键值属性行（对齐 Android `InfinityPropertyRow`）：左列定宽键名，右列自然换行取值，支持等宽与尾部槽。
 */
@Composable
internal fun DesktopKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelWidth: Dp = 112.dp,
    monoValue: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DesktopOneLine(
            text = label,
            modifier = Modifier.width(labelWidth).padding(top = 1.dp),
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = value,
                color = valueColor,
                style = if (monoValue) {
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                    )
                } else {
                    MaterialTheme.typography.bodyMedium.forReading().copy(fontFeatureSettings = "tnum")
                },
            )
            if (!supporting.isNullOrBlank()) {
                DesktopHelperText(
                    text = supporting,
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * 统一空态占位组件：矢量图标方砖 + 层级标题 + 不截断多行说明 + 可选行动按钮（零 Emoji、零裸文字按钮）。
 */
@Composable
internal fun DesktopEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    primaryActionIcon: ImageVector? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    secondaryActionIcon: ImageVector? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val iconShape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(iconShape)
                .background(scheme.primary.copy(alpha = 0.12f))
                .border(1.dp, scheme.primary.copy(alpha = 0.28f), iconShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = scheme.primary)
        }
        DesktopOneLine(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        DesktopHelperText(
            text = description,
            style = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
            color = scheme.onSurfaceVariant,
        )
        val primaryLabel = primaryActionLabel?.takeIf { it.isNotBlank() }
        val primaryAction = onPrimaryAction
        val secondaryLabel = secondaryActionLabel?.takeIf { it.isNotBlank() }
        val secondaryAction = onSecondaryAction
        if ((primaryLabel != null && primaryAction != null) || (secondaryLabel != null && secondaryAction != null)) {
            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (primaryLabel != null && primaryAction != null) {
                    DesktopButton(
                        label = primaryLabel,
                        icon = primaryActionIcon,
                        tone = DesktopButtonTone.PRIMARY,
                        onClick = primaryAction,
                    )
                }
                if (secondaryLabel != null && secondaryAction != null) {
                    DesktopButton(
                        label = secondaryLabel,
                        icon = secondaryActionIcon,
                        tone = DesktopButtonTone.SECONDARY,
                        onClick = secondaryAction,
                    )
                }
            }
        }
    }
}

/**
 * 对齐 Android `InfinityStatusStrip` 的四语义持久状态横幅（信息 / 成功 / 警示 / 错误）。
 */
@Composable
internal fun DesktopBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: DesktopBannerTone = DesktopBannerTone.INFO,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = InfinityShapeTokens.Medium
    val (bg, border, accent, defaultIcon) = when (tone) {
        DesktopBannerTone.INFO -> BannerPalette(
            bg = domain.info.copy(alpha = 0.12f),
            border = domain.info.copy(alpha = 0.30f),
            accent = domain.info,
            icon = Icons.Rounded.Info,
        )
        DesktopBannerTone.SUCCESS -> BannerPalette(
            bg = domain.success.copy(alpha = 0.12f),
            border = domain.success.copy(alpha = 0.30f),
            accent = domain.success,
            icon = Icons.Rounded.CheckCircle,
        )
        DesktopBannerTone.WARNING -> BannerPalette(
            bg = domain.warning.copy(alpha = 0.14f),
            border = domain.warning.copy(alpha = 0.34f),
            accent = domain.warning,
            icon = Icons.Rounded.WarningAmber,
        )
        DesktopBannerTone.DANGER -> BannerPalette(
            bg = scheme.error.copy(alpha = 0.12f),
            border = scheme.error.copy(alpha = 0.36f),
            accent = scheme.error,
            icon = Icons.Rounded.ErrorOutline,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .semantics {
                liveRegion = if (tone == DesktopBannerTone.DANGER) LiveRegionMode.Assertive else LiveRegionMode.Polite
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon ?: defaultIcon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = accent,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!title.isNullOrBlank()) {
                DesktopOneLine(
                    text = title,
                    color = accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            DesktopHelperText(
                text = message,
                color = scheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            DesktopButton(
                label = actionLabel,
                tone = if (tone == DesktopBannerTone.DANGER) DesktopButtonTone.DANGER else DesktopButtonTone.SECONDARY,
                compact = true,
                onClick = onAction,
            )
        }
        if (onDismiss != null) {
            DesktopIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "关闭提示",
                size = 28.dp,
                onClick = onDismiss,
            )
        }
    }
}

private data class BannerPalette(
    val bg: Color,
    val border: Color,
    val accent: Color,
    val icon: ImageVector,
)

/**
 * 对齐 Android `InfinityLinearProgressIndicator` 的全胶囊进度条：
 * 传入 `progress`（0f..1f）为确定进度微光渐变；传 `null` 为不确定扫光，并严格尊重 `LocalDesktopReduceMotion`。
 */
@Composable
internal fun DesktopProgressBar(
    progress: Float? = null,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val reduce = LocalDesktopReduceMotion.current
    val borderColor = if (domain.isDark) {
        domain.overlayContent.copy(alpha = 0.10f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.55f)
    }
    val brightEnd = if (domain.isDark) lerp(color, domain.overlayContent, 0.28f) else color

    if (progress != null) {
        val clamped = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
        val startColor = color.copy(alpha = 0.80f)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .progressSemantics(clamped)
                .clip(CircleShape)
                .background(trackColor)
                .border(0.5.dp, borderColor, CircleShape)
                .drawWithCache {
                    onDrawBehind {
                        if (clamped > 0f && size.width > 0f && size.height > 0f) {
                            val fillWidth = (size.width * clamped).coerceAtLeast(size.height.coerceAtMost(size.width))
                            val radius = size.height / 2f
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(startColor, brightEnd),
                                    startX = 0f,
                                    endX = fillWidth,
                                ),
                                topLeft = Offset.Zero,
                                size = Size(fillWidth, size.height),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        }
                    }
                },
        )
    } else {
        val phaseState = if (!reduce) {
            val transition = rememberInfiniteTransition(label = "desktopProgressBar")
            transition.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1350, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "desktopProgressBarPhase",
            )
        } else {
            null
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .progressSemantics()
                .clip(CircleShape)
                .background(trackColor)
                .border(0.5.dp, borderColor, CircleShape)
                .drawWithCache {
                    onDrawBehind {
                        val phase = phaseState?.value ?: 0.48f
                        val segmentW = size.width * 0.42f
                        val left = (phase * size.width) - segmentW / 2f
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                0f to color.copy(alpha = 0f),
                                0.32f to color.copy(alpha = 0.85f),
                                0.68f to brightEnd,
                                1f to color.copy(alpha = 0f),
                                startX = left,
                                endX = left + segmentW,
                            ),
                            topLeft = Offset(left, 0f),
                            size = Size(segmentW, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                    }
                },
        )
    }
}

@Composable
internal fun DesktopSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = "切换开关",
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = tween(if (reduce) 0 else 160),
        label = "desktopSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(if (reduce) 0 else 160),
        label = "desktopSwitchThumb",
    )
    val thumbColor = if (checked) scheme.onPrimary else scheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.45f))
            .border(1.dp, if (checked) Color.Transparent else scheme.outlineVariant.copy(alpha = 0.8f), CircleShape)
            .desktopPointerHand(enabled)
            .semantics { this.contentDescription = contentDescription }
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
internal fun DesktopSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val fraction = ((value - range.start) / (range.endInclusive - range.start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    fun updateFromX(x: Float) {
        if (!enabled) return
        val ratio = (x / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        onValueChange(range.start + ratio * (range.endInclusive - range.start))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .desktopPointerHand(enabled)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(range, enabled) {
                if (enabled) detectTapGestures { offset -> updateFromX(offset.x) }
            }
            .pointerInput(range, enabled) {
                if (enabled) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val trackY = size.height / 2f
            val trackHeight = 6.dp.toPx()
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            drawRoundRect(
                color = scheme.surfaceContainerHighest,
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = radius,
            )
            val activeWidth = (size.width * fraction).coerceAtLeast(trackHeight)
            drawRoundRect(
                color = scheme.primary,
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(activeWidth, trackHeight),
                cornerRadius = radius,
            )
            val thumbCenterX = (size.width * fraction).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
            drawCircle(color = scheme.onPrimary, radius = 8.dp.toPx(), center = Offset(thumbCenterX, trackY))
            drawCircle(color = scheme.primary, radius = 8.dp.toPx(), center = Offset(thumbCenterX, trackY), style = Stroke(2.dp.toPx()))
        }
    }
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
    masked: Boolean = false,
    leadingIcon: ImageVector? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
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
                textStyle = MaterialTheme.typography.bodyMedium.forInput().copy(
                    color = scheme.onSurface,
                    fontFeatureSettings = "tnum",
                ),
                cursorBrush = SolidColor(scheme.primary),
                visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
            )
        }
        trailingContent?.invoke()
    }
}

@Composable
internal fun DesktopModalDialog(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    width: Dp = 480.dp,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .widthIn(max = width)
                .fillMaxWidth()
                .clip(shape)
                .background(scheme.surfaceContainerLow)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopOneLine(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (!subtitle.isNullOrBlank()) {
                        DesktopHelperText(
                            text = subtitle,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                DesktopIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭弹窗",
                    onClick = onDismiss,
                    size = 28.dp,
                )
            }
            DesktopHairline()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            DesktopHairline()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                content = footer,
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

private fun desktopVividAccent(color: Color): Color {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    if (delta < 1e-4f) {
        val v = max(maxC, 0.95f)
        return Color(v, v, v, color.alpha)
    }
    val hue = when (maxC) {
        r -> 60f * (((g - b) / delta).mod(6f))
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    val saturation = max(delta / maxC, 0.75f)
    val value = max(maxC, 0.95f)
    return Color.hsv(hue, saturation, value, color.alpha)
}

/**
 * 桌面端输入浮岛容器：
 * - 空闲态（`!generating && !error`）不绘制发灰外扩光晕与矩形边界，也不申请动画帧，仅呈现克制的黑曜石玻璃边界与顶缘高光（对齐 Android 空闲态）；
 * - 生成态 / 错误态启用与 Android 逐字同源的 `ComposerHaloAgslSource` SkSL 流光环，外扩 30dp 留白并额外延伸绘制区至 48dp（>44dp 归零衰减半径），实现自然衰减至透明零裁切。
 */
@Composable
internal fun DesktopComposerHalo(
    modifier: Modifier = Modifier,
    generating: Boolean,
    error: Boolean = false,
    fixedTime: Float? = null,
    cornerRadius: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val reduce = LocalDesktopReduceMotion.current
    val haloPadding = 30.dp
    val instant = fixedTime != null || reduce

    val targetGen = if (generating) (if (dark) 0.90f else 0.72f) else 0f
    val targetErr = if (error) 1f else 0f
    val animatedGen by animateFloatAsState(
        targetValue = targetGen,
        animationSpec = tween(durationMillis = if (instant) 0 else if (generating) 320 else 480),
        label = "desktopComposerHaloGen",
    )
    val animatedErr by animateFloatAsState(
        targetValue = targetErr,
        animationSpec = tween(durationMillis = if (instant) 0 else if (error) 220 else 480),
        label = "desktopComposerHaloErr",
    )
    val effectiveGen = if (instant) targetGen else animatedGen
    val effectiveErr = if (instant) targetErr else animatedErr
    val haloVisible = effectiveGen > 0.004f || effectiveErr > 0.004f

    var time by remember { mutableFloatStateOf(fixedTime ?: 2.6f) }
    LaunchedEffect(fixedTime, reduce, haloVisible) {
        if (fixedTime != null || reduce || !haloVisible) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            time = withFrameNanos { ((it - start) / 1e9).toFloat() }
            delay(24)
        }
    }

    val shader = remember(haloVisible) { if (haloVisible) createDesktopComposerHalo() else null }
    val colorA = if (dark) scheme.primary else desktopVividAccent(scheme.primary)
    val colorB = if (dark) scheme.tertiary else desktopVividAccent(scheme.tertiary)
    val topGlintColor = if (dark) domain.overlayContent.copy(alpha = 0.14f) else domain.overlayContent.copy(alpha = 0.90f)
    val idleRimColor = if (dark) domain.overlayContent.copy(alpha = 0.11f) else scheme.outlineVariant.copy(alpha = 0.48f)

    Box(modifier) {
        if (haloVisible && shader != null) {
            Canvas(Modifier.matchParentSize()) {
                val padPx = haloPadding.toPx()
                if (size.width <= 2f * padPx || size.height <= 2f * padPx) return@Canvas
                // 30dp 布局留白 + 18dp 透明衰减延展 = 48dp > Shader 44dp 归零阈值，彻底杜绝矩形边缘硬裁切。
                val extraBleedPx = 18.dp.toPx()
                val phase = fixedTime ?: if (reduce) 2.6f else time
                shader.setFloatUniform("center", center.x, center.y)
                shader.setFloatUniform("halfSize", center.x - padPx, center.y - padPx)
                shader.setFloatUniform("radius", cornerRadius.toPx())
                shader.setFloatUniform("density", density)
                shader.setFloatUniform("time", phase)
                shader.setFloatUniform("gen", effectiveGen)
                shader.setFloatUniform("err", effectiveErr)
                shader.setFloatUniform("head", phase * 0.64f)
                shader.setFloatUniform("lightMode", if (dark) 0f else 1f)
                shader.setColorUniform("colorA", colorA)
                shader.setColorUniform("colorB", colorB)
                shader.setColorUniform("colorErr", domain.signalDown)
                drawRect(
                    brush = shader.toComposeShaderBrush(),
                    topLeft = Offset(-extraBleedPx, -extraBleedPx),
                    size = Size(size.width + extraBleedPx * 2f, size.height + extraBleedPx * 2f),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(haloPadding)
                .drawWithContent {
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    val r = cornerRadius.toPx()
                    val rectTopLeft = Offset(strokePx / 2f, strokePx / 2f)
                    val rectSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f),
                    )
                    if (!haloVisible) {
                        drawRoundRect(
                            color = idleRimColor,
                            topLeft = rectTopLeft,
                            size = rectSize,
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(strokePx),
                        )
                    }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0f to topGlintColor,
                            0.38f to Color.Transparent,
                        ),
                        topLeft = rectTopLeft,
                        size = rectSize,
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(strokePx),
                    )
                },
            content = content,
        )
    }
}

/** 复用 Android 运行期 LED 点阵示波器视觉语言（只用于智能体会话，绝不用于剧场输入栏）。 */
@Composable
internal fun DesktopLedMatrixScope(
    active: Boolean,
    modifier: Modifier = Modifier,
    fixedTime: Float? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    var phase by remember { mutableFloatStateOf(fixedTime ?: 2.4f) }
    LaunchedEffect(active, fixedTime, reduce) {
        if (!active || fixedTime != null || reduce) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            phase = withFrameNanos { ((it - start) / 1e9).toFloat() }
            delay(36)
        }
    }
    val shape = RoundedCornerShape(6.dp)
    Canvas(
        modifier
            .size(width = 64.dp, height = 22.dp)
            .clip(shape)
            .background(scheme.surfaceContainerHighest.copy(alpha = 0.72f))
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), shape)
            .padding(horizontal = 4.dp, vertical = 3.dp),
    ) {
        val cols = 12
        val rows = 4
        val stepX = size.width / cols
        val stepY = size.height / rows
        val radius = minOf(stepX, stepY) * 0.26f
        for (c in 0 until cols) {
            val wave = if (active) {
                0.5f + 0.5f * sin(phase * 3.2f + c * 0.55f)
            } else {
                0.18f
            }
            val litRows = (wave * rows).roundToInt().coerceIn(0, rows)
            for (r in 0 until rows) {
                val fromBottom = rows - 1 - r
                val lit = fromBottom < litRows
                val alpha = if (lit) (0.45f + 0.55f * (1f - abs(c - cols / 2f) / cols)) else 0.14f
                drawCircle(
                    color = if (lit) scheme.primary.copy(alpha = alpha) else scheme.onSurfaceVariant.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(stepX * (c + 0.5f), stepY * (r + 0.5f)),
                )
            }
        }
    }
}

@Composable
internal fun DesktopAvatarMonogram(
    name: String,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
) {
    val label = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "I"
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = 0.20f))
            .border(1.dp, accent.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center,
    ) {
        DesktopOneLine(
            text = label,
            color = accent,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

internal object DesktopHostDialogs {
    fun chooseOpenFile(title: String): File? {
        if (java.awt.GraphicsEnvironment.isHeadless()) return null
        val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
        dialog.isVisible = true
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return File(dir, file)
    }

    fun chooseSaveFile(title: String, defaultName: String): File? {
        if (java.awt.GraphicsEnvironment.isHeadless()) return null
        val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE)
        dialog.file = defaultName
        dialog.isVisible = true
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return File(dir, file)
    }

    fun openInFinder(path: File): Boolean = runCatching {
        if (!path.exists()) path.mkdirs()
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(path)
            true
        } else false
    }.getOrDefault(false)
}

internal fun formatBytesHuman(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
    else -> "$bytes B"
}

internal fun formatDurationClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

internal fun formatShortTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
}

internal fun formatTokenCount(tokens: Long): String = when {
    tokens >= 1_000_000L -> String.format(Locale.US, "%.1fM", tokens / 1_000_000.0)
    tokens >= 1_000L -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
    else -> tokens.toString()
}
