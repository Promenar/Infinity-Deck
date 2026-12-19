package com.promenar.infinity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformDialogWindowEffect
import com.promenar.infinity.platform.platformConfirmDialogProperties
import com.promenar.infinity.design.resources.Res
import com.promenar.infinity.design.resources.common_btn_cancel
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityShapes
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
 * [icon] 显示在标题上方；危险操作未指定时用警示图标。选择列表不放进对话框，用贴着触发行的 [InfinityDropdownMenu]。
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
    Dialog(onDismissRequest = onDismissRequest, properties = properties) { // design-system-check: allow 统一弹层原语底座
        CompositionLocalProvider(LocalRowHeightGroup provides null) {
            PlatformDialogWindowEffect(dimAmount = DIALOG_DIM_AMOUNT)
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
            val dialogWidthModifier = if (properties.usePlatformDefaultWidth) {
                Modifier
            } else {
                Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 360.dp)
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
fun InfinityConfirmDialogCard(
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
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    val accent = if (isDestructive) scheme.error else scheme.primary
    val badge = icon ?: Icons.Rounded.WarningAmber.takeIf { isDestructive }
    val cardColor = when {
        dark && obsidian -> InfinityObsidianDialogContainer.copy(alpha = 0.96f)
        dark -> scheme.surfaceContainerHigh.copy(alpha = DIALOG_CARD_ALPHA)
        else -> scheme.surfaceContainerLowest
    }
    val borderColor = when {
        dark && obsidian -> InfinityPureWhite.copy(alpha = 0.13f)
        dark -> scheme.outlineVariant
        else -> scheme.outlineVariant.copy(alpha = 0.56f)
    }
    val borderWidth = if (dark && obsidian) 1.dp else 0.5.dp
    Surface(
        modifier = modifier
            .clip(InfinityShapes.extraLarge)
            .border(borderWidth, borderColor, InfinityShapes.extraLarge),
        color = cardColor,
        // 半透明底色不是主题里的颜色，contentColorFor 推不出对应内容色，会沿用对话框窗口的默认黑色；
        // content 槽里的文字、图标都继承这里，必须显式给出。
        contentColor = scheme.onSurface,
        shape = InfinityShapes.extraLarge,
        shadowElevation = if (obsidian) 12.dp else 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (dark && obsidian) {
                        Modifier.obsidianTopGlint(
                            color = InfinityPureWhite.copy(alpha = 0.15f),
                            cornerRadius = 28.dp,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
        ) {
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(accent.copy(alpha = 0.14f), InfinityShapeTokens.Field),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(badge, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // 纯提示可以没有标题，此时正文直接在顶部。
            if (title.isNotBlank() && titleTrailing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = title,
                        style = InfinityTypography.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    titleTrailing()
                }
            } else if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = InfinityTypography.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
            }

            if (!messageSegments.isNullOrEmpty()) {
                if (title.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                InfinityMetaLine(
                    segments = messageSegments,
                    style = InfinityTypography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            } else if (message.isNotEmpty()) {
                if (title.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.keepCjkTailTogether(),
                    style = InfinityTypography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }

            if (content != null) {
                Spacer(modifier = Modifier.height(14.dp))
                content()
            }

            Spacer(modifier = Modifier.height(20.dp))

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

/**
 * 按钮组：取消在左、确认在右，两个等宽胶囊并排。任一文字在半宽内单行放不下时整组竖排，确认在上。
 * 只有确认时占满整行。
 */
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
    val style = InfinityTypography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val half = (maxWidth - DIALOG_BUTTON_GAP) / 2 - DIALOG_BUTTON_PADDING * 2
        val widest = with(LocalDensity.current) {
            listOfNotNull(confirmText, cancelText).maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp()
        }
        val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
        val buttonHeight = if (obsidian) DIALOG_BUTTON_HEIGHT else DIALOG_STANDARD_BUTTON_HEIGHT
        val buttonSize = if (obsidian) InfinityButtonSize.Large else InfinityButtonSize.Standard
        val stacked = cancelText != null && widest > half
        val confirm: @Composable (Modifier) -> Unit = { slot ->
            InfinityButton(
                text = confirmText,
                onClick = onConfirm,
                variant = if (isDestructive) InfinityButtonVariant.Destructive else InfinityButtonVariant.Primary,
                size = buttonSize,
                enabled = confirmEnabled,
                modifier = slot.height(buttonHeight).then(confirmButtonModifier),
            )
        }
        val cancel: @Composable (Modifier) -> Unit = { slot ->
            if (cancelText != null) {
                InfinityButton(
                    text = cancelText,
                    onClick = onCancel,
                    variant = InfinityButtonVariant.Surface,
                    size = buttonSize,
                    enabled = cancelEnabled,
                    modifier = slot.height(buttonHeight).then(cancelButtonModifier),
                )
            }
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(DIALOG_BUTTON_GAP)) {
                confirm(Modifier.fillMaxWidth())
                cancel(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(DIALOG_BUTTON_GAP)) {
                cancel(Modifier.weight(1f))
                confirm(Modifier.weight(1f))
            }
        }
    }
}

private const val DIALOG_ENTER_SCALE = 0.92f
private const val DIALOG_FADE_MILLIS = 120
private const val DIALOG_DIM_AMOUNT = 0.56f
private const val DIALOG_CARD_ALPHA = 0.94f
private val DIALOG_BUTTON_HEIGHT: Dp = 46.dp
private val DIALOG_STANDARD_BUTTON_HEIGHT: Dp = 42.dp
private val DIALOG_BUTTON_GAP: Dp = 10.dp
private val DIALOG_BUTTON_PADDING: Dp = 16.dp
