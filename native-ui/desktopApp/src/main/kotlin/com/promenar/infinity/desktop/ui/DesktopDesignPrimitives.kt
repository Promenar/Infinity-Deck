package com.promenar.infinity.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

internal enum class DesktopWorkspace(val label: String, val shortcut: String) {
    CHAT("对话", "⌘1"),
    THEATER("剧场", "⌘2"),
    RECORDING("录音", "⌘3"),
    SYNC("同步", "⌘4"),
    SETTINGS("设置", "⌘5"),
}

internal enum class DesktopButtonTone { PRIMARY, SECONDARY, TONAL, DANGER }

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
    style = MaterialTheme.typography.bodyMedium.forReading(),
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
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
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
            .defaultMinSize(minHeight = if (compact) 30.dp else 34.dp)
            .clip(shape)
            .background(background)
            .then(if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .hoverable(interaction)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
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
            fontWeight = FontWeight.Medium,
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
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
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
            .size(size)
            .clip(shape)
            .background(bg)
            .then(if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .hoverable(interaction)
            .semantics { this.contentDescription = contentDescription }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 28.dp else 32.dp)
                    .clip(thumbShape)
                    .background(if (active) scheme.surfaceContainerHighest else Color.Transparent)
                    .then(
                        if (active) Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.80f), thumbShape)
                        else Modifier,
                    )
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
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), shape),
        content = content,
    )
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
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(if (reduce) 0 else 160),
    )
    val thumbColor = if (checked) scheme.onPrimary else scheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.45f))
            .border(1.dp, if (checked) Color.Transparent else scheme.outlineVariant.copy(alpha = 0.8f), CircleShape)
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
) {
    val scheme = MaterialTheme.colorScheme
    val fraction = ((value - range.start) / (range.endInclusive - range.start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    fun updateFromX(x: Float) {
        val ratio = (x / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        onValueChange(range.start + ratio * (range.endInclusive - range.start))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(range) {
                detectTapGestures { offset -> updateFromX(offset.x) }
            }
            .pointerInput(range) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    updateFromX(change.position.x)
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
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(scheme.surfaceContainer)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.78f), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(16.dp).padding(top = if (singleLine) 0.dp else 2.dp),
                tint = scheme.onSurfaceVariant,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (onKeyEvent != null) Modifier.onPreviewKeyEvent(onKeyEvent) else Modifier),
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                textStyle = MaterialTheme.typography.bodyMedium.forInput().copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
            )
        }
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
                        DesktopOneLine(subtitle, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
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

@Composable
internal fun DesktopComposerHalo(
    modifier: Modifier = Modifier,
    generating: Boolean,
    error: Boolean = false,
    fixedTime: Float? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val reduce = LocalDesktopReduceMotion.current
    val shader = remember { createDesktopComposerHalo() }
    var time by remember { mutableFloatStateOf(fixedTime ?: 2.6f) }
    LaunchedEffect(fixedTime, reduce, generating) {
        if (fixedTime != null || reduce) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            time = withFrameNanos { ((it - start) / 1e9).toFloat() }
            delay(if (generating) 24 else 48)
        }
    }
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val padding = 20.dp.toPx()
            if (size.width <= 2 * padding || size.height <= 2 * padding) return@Canvas
            val phase = fixedTime ?: if (reduce) 2.6f else time
            shader.setFloatUniform("center", center.x, center.y)
            shader.setFloatUniform("halfSize", center.x - padding, center.y - padding)
            shader.setFloatUniform("radius", 22.dp.toPx())
            shader.setFloatUniform("density", density)
            shader.setFloatUniform("time", phase)
            shader.setFloatUniform("gen", if (generating) (if (dark) 0.90f else 0.72f) else (if (dark) 0.36f else 0.26f))
            shader.setFloatUniform("err", if (error) 1f else 0f)
            shader.setFloatUniform("head", phase * 0.64f)
            shader.setFloatUniform("lightMode", if (dark) 0f else 1f)
            shader.setColorUniform("colorA", scheme.primary)
            shader.setColorUniform("colorB", scheme.tertiary)
            shader.setColorUniform("colorErr", scheme.error)
            drawRect(shader.toComposeShaderBrush(), topLeft = Offset.Zero)
        }
        Box(Modifier.fillMaxWidth().padding(20.dp), content = content)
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
