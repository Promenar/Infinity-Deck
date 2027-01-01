package com.promenar.infinity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformDialogWindowEffect
import com.promenar.infinity.platform.platformConfirmDialogProperties
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.ui.common.motion.ProvideIsolatedOcclusionScope
import com.promenar.infinity.ui.common.motion.trackOpaqueOcclusion
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * 全站唯一的对话框：确认、提示与单字段输入都用它，自带窗口，不再外包 `Dialog`。
 *
 * 点外部与返回调用 [onDismissRequest]（默认同取消）；[content] 放在正文与按钮之间，用于输入框或补充说明。
 * [cancelText] 为 null 时只有确认按钮（纯提示）；[title] 为空时只显示正文。
 * [icon] 显示在标题起始侧；危险操作未指定时用警示图标。选择列表不放进对话框，用贴着触发行的 [InfinityDropdownMenu]。
 *
 * 窗口背后的界面变暗并虚化（Android 12 起，系统支持跨窗口模糊时），卡片以弹性放大淡入。
 */
@Composable
fun InfinityConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String? = stringResource(Res.string.common_btn_cancel),
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    isDestructive: Boolean = false,
    confirmButtonModifier: Modifier = Modifier,
    cancelButtonModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    cancelEnabled: Boolean = true,
    onDismissRequest: () -> Unit = onCancel,
    properties: DialogProperties = platformConfirmDialogProperties(usePlatformDefaultWidth = false),
    icon: ImageVector? = null,
    /** 多段元数据正文：非空时取代 [message]。 */
    messageSegments: List<String>? = null,
    /** 标题右侧附属徽章（如状态标签）。 */
    titleTrailing: (@Composable () -> Unit)? = null,
    content: @Composable (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        CompositionLocalProvider(LocalRowHeightGroup provides null) {
            val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
            PlatformDialogWindowEffect(dimAmount = if (dark && obsidian) 0.60f else if (dark) 0.48f else 0.32f)
            // 预览、截图与开启系统减少动态效果时直接从终态开始；桌面端采用 120ms 无回弹阻尼入场。
            val isDesktop = LocalPlatformCapabilities.current.isDesktop
            val settled = LocalInspectionMode.current || LocalDesktopReduceMotion.current
            val startScale = if (isDesktop) 0.96f else DIALOG_ENTER_SCALE
            val alpha = remember { Animatable(if (settled) 1f else 0f) }
            val scale = remember { Animatable(if (settled) 1f else startScale) }
            LaunchedEffect(Unit) {
                if (!settled) {
                    if (isDesktop) {
                        launch { alpha.animateTo(1f, tween(110)) }
                        launch { scale.animateTo(1f, tween(120, easing = InfinityMotion.EmphasizedDecelerate)) }
                    } else {
                        launch { alpha.animateTo(1f, tween(DIALOG_FADE_MILLIS)) }
                        launch { scale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                    }
                }
            }
            val narrow = isNarrowPanelWindow()
            val occlusionKey = remember { Any() }
            val cornerInsetPx = with(LocalDensity.current) { InfinityPanelCorner.toPx() }
            val cardOpaqueSettled by remember(alpha, scale) {
                derivedStateOf {
                    !alpha.isRunning &&
                        !scale.isRunning &&
                        alpha.value >= 0.999f &&
                        scale.value >= 0.999f
                }
            }
            val dialogWidthModifier = if (properties.usePlatformDefaultWidth) {
                Modifier
            } else {
                Modifier
                    .padding(horizontal = if (narrow) 16.dp else 24.dp)
                    .widthIn(max = 396.dp)
                    .fillMaxWidth()
            }
            InfinityConfirmDialogCard(
                title = title,
                message = message,
                confirmText = confirmText,
                cancelText = cancelText,
                onConfirm = onConfirm,
                onCancel = onCancel,
                isDestructive = isDestructive,
                confirmButtonModifier = confirmButtonModifier,
                cancelButtonModifier = cancelButtonModifier,
                modifier = dialogWidthModifier
                    .then(modifier)
                    .trackOpaqueOcclusion(
                        key = occlusionKey,
                        active = cardOpaqueSettled,
                        cornerInsetPx = cornerInsetPx,
                    )
                    .infinityDismissOnEscape(enabled = properties.dismissOnBackPress, onDismiss = onDismissRequest)
                    .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                },
                confirmEnabled = confirmEnabled,
                cancelEnabled = cancelEnabled,
                messageSegments = messageSegments,
                icon = icon,
                titleTrailing = titleTrailing,
                content = content,
            )
        }
    }
}

/** 对话框卡片本身，不含窗口；截图测试与预览直接渲染它。 */
@Composable
internal fun InfinityConfirmDialogCard(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String? = stringResource(Res.string.common_btn_cancel),
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    isDestructive: Boolean = false,
    confirmButtonModifier: Modifier = Modifier,
    cancelButtonModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    cancelEnabled: Boolean = true,
    /** 多段元数据正文（如“3 个文件 · 1.2 MB”）：非空时以 [InfinityMetaLine] 排版并取代 [message]。 */
    messageSegments: List<String>? = null,
    icon: ImageVector? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    content: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val accent = if (isDestructive) scheme.error else scheme.primary
    val hasMessage = !messageSegments.isNullOrEmpty() || message.isNotEmpty()
    val hasHeader = title.isNotBlank() || hasMessage || icon != null || isDestructive
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxHeight = if (windowHeight > 0) with(LocalDensity.current) {
        windowHeight.toDp() * INFINITY_CENTERED_SHEET_HEIGHT_FRACTION
    } else 704.dp
    val inset = when {
        isNarrowPanelWindow() -> 16.dp
        rememberInfinityWideWindow() -> 24.dp
        else -> 20.dp
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(InfinityPanelCorner),
        border = infinityPanelBorder(),
        color = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        shadowElevation = 4.dp,
    ) {
        ProvideIsolatedOcclusionScope {
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .infinityPanelLight(accent, dark)
                    .padding(start = inset, end = inset, top = 20.dp, bottom = 16.dp),
            ) {
                // 短窗和大字号下优先保证按钮可达，只有正文超出剩余高度时才滚动。
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    if (hasHeader) {
                        InfinityPanelHeading(
                            title = title,
                            titleTrailing = titleTrailing,
                            icon = icon ?: if (isDestructive) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                            accent = accent,
                            message = message,
                            messageSegments = messageSegments,
                        )
                    }
                    if (content != null) {
                        if (hasHeader) Spacer(Modifier.height(16.dp))
                        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)) { content() }
                    }
                }
                if (content != null || !hasHeader) {
                    Spacer(Modifier.height(16.dp))
                    Spacer(Modifier.fillMaxWidth().height(0.5.dp).background(scheme.outlineVariant.copy(alpha = 0.55f)))
                }
                Spacer(Modifier.height(8.dp))
                DialogButtons(
                    confirmText = confirmText,
                    cancelText = cancelText,
                    onConfirm = onConfirm,
                    onCancel = onCancel,
                    isDestructive = isDestructive,
                    confirmEnabled = confirmEnabled,
                    cancelEnabled = cancelEnabled,
                    confirmButtonModifier = confirmButtonModifier,
                    cancelButtonModifier = cancelButtonModifier,
                )
            }
        }
    }
}

/** 复用文字动作排布，在窄屏上优先保证完整的确认文案。 */
@Composable
private fun DialogButtons(
    confirmText: String,
    cancelText: String?,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    isDestructive: Boolean,
    confirmEnabled: Boolean,
    cancelEnabled: Boolean,
    confirmButtonModifier: Modifier,
    cancelButtonModifier: Modifier,
) {
    InfinityPillRow(Modifier.fillMaxWidth()) {
        if (cancelText != null) {
            InfinityPillButton(
                text = cancelText, onClick = onCancel, enabled = cancelEnabled,
                modifier = cancelButtonModifier,
            )
        }
        InfinityPillButton(
            text = confirmText, onClick = onConfirm, enabled = confirmEnabled,
            tone = if (isDestructive) InfinityPillTone.DESTRUCTIVE else InfinityPillTone.PRIMARY,
            modifier = confirmButtonModifier,
        )
    }
}

private const val DIALOG_ENTER_SCALE = 0.92f
private const val DIALOG_FADE_MILLIS = 120

internal val InfinityPanelCorner = 18.dp

@Composable
internal fun isNarrowPanelWindow(): Boolean {
    val width = LocalWindowInfo.current.containerSize.width
    return width > 0 && with(LocalDensity.current) { width.toDp() <= 340.dp }
}

@Composable
internal fun infinityPanelBorder(): BorderStroke {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    return BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.45f else 0.56f))
}

/** 浮澜只作固定在面板上缘的环境光，滚动时不随正文移动。 */
internal fun Modifier.infinityPanelLight(accent: Color, dark: Boolean, handle: Boolean = false) = drawWithCache {
    val tint = accent.copy(alpha = if (dark) 0.112f else 0.069f)
    val light = Brush.radialGradient(
        colors = listOf(tint, tint.copy(alpha = 0f)),
        center = Offset(size.width * 0.5f, if (handle) size.height else 0f),
        radius = 194.dp.toPx(),
    )
    onDrawBehind { drawRect(light) }
}

/** 确认框和通用面板共用标题轴，保留业务的尾部控件与多段元数据。 */
@Composable
internal fun InfinityPanelHeading(
    title: String,
    titleTrailing: (@Composable () -> Unit)?,
    icon: ImageVector,
    accent: Color,
    message: String = "",
    messageSegments: List<String>? = null,
    singleLine: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Spacer(Modifier.width(0.75.dp).height(26.dp).background(scheme.outlineVariant.copy(alpha = 0.8f)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (title.isNotBlank() || (singleLine && titleTrailing != null)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val style = InfinityTypography.titleLarge.copy(
                        fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
                    )
                    if (singleLine) {
                        InfinityHeaderTitle(
                            title, modifier = Modifier.weight(1f), style = style, color = scheme.onSurface,
                        )
                    } else {
                        Text(
                            title.keepCjkTailTogether(),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = style, color = scheme.onSurface,
                        )
                    }
                    if (titleTrailing != null) {
                        Spacer(Modifier.width(10.dp))
                        titleTrailing()
                    }
                }
                if (!messageSegments.isNullOrEmpty() || message.isNotEmpty()) Spacer(Modifier.height(4.dp))
            }
            if (!messageSegments.isNullOrEmpty()) {
                InfinityMetaLine(
                    segments = messageSegments,
                    style = InfinityTypography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            } else if (message.isNotEmpty()) {
                Text(
                    message.keepCjkTailTogether(), Modifier.fillMaxWidth(),
                    style = InfinityTypography.bodyMedium, color = scheme.onSurfaceVariant,
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(36.dp).height(1.dp).background(accent.copy(alpha = 0.7f)))
        Spacer(Modifier.weight(1f).height(0.5.dp).background(scheme.outlineVariant.copy(alpha = 0.55f)))
    }
}
