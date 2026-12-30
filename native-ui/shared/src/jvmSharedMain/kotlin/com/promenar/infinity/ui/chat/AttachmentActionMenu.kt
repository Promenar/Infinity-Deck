@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.chat

import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_attach_files
import com.promenar.infinity.resources.desktop_attach_files_hint
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.resources.annotation_menu_sketch
import com.promenar.infinity.resources.annotation_menu_sketch_hint
import com.promenar.infinity.resources.chat_menu_attach_document
import com.promenar.infinity.resources.chat_menu_attach_document_hint
import com.promenar.infinity.resources.chat_menu_attach_image
import com.promenar.infinity.resources.chat_menu_attach_image_hint
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityPopupHaloPadding
import com.promenar.infinity.ui.common.InfinityPopupHaloPx
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.infinityMenuColors
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.infinityPopupDropShadow
import com.promenar.infinity.ui.common.obsidianTopGlint
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens

private const val MenuFadeEnterMillis = 110
private const val MenuSlideEnterMillis = 140
private const val MenuExitDurationMillis = 100
private val MenuRiseOffset = 6.dp
private val MenuExitDropOffset = 4.dp
private val AttachmentMenuEnterSpring = spring<Float>(
    dampingRatio = InfinityMotion.MenuEnterSpringDampingRatio,
    stiffness = InfinityMotion.MenuEnterSpringStiffness,
)

/** 锚定在父布局内的附件动作菜单；位置参数均使用父布局局部坐标。 */
@Composable
internal fun AttachmentActionMenu(
    expanded: Boolean,
    anchorBounds: Rect,
    maximumBottom: Float,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickDocument: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    livePosition: () -> Pair<Rect, Float>? = { null },
    onSketch: (() -> Unit)? = null,
    visibilityState: MutableTransitionState<Boolean> = remember { MutableTransitionState(expanded) },
) {
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val animate = rememberAnimationsEnabled()
    visibilityState.targetState = expanded
    val interceptTouches = visibilityState.currentState || visibilityState.targetState
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val haloPx = remember(density) { InfinityPopupHaloPx.from(density) }
    val enterRisePx = remember(density) { with(density) { MenuRiseOffset.roundToPx() } }
    val exitDropPx = remember(density) { with(density) { MenuExitDropOffset.roundToPx() } }
    val anchor = attachmentMenuAnchor(layoutDirection)
    val placementBottom = minOf(anchorBounds.top, maximumBottom)
    // 锚点落在带阴影呼吸区的真实卡片底角，避免从透明外边缘缩放出偏差。
    val transformOrigin = TransformOrigin(
        pivotFractionX = anchor.pivot,
        pivotFractionY = 0.90f,
    )

    BackHandler(enabled = expanded, onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize(),
    ) {
        if (interceptTouches) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(UiTags.CHAT_ATTACHMENT_DISMISS_LAYER)
                    .pointerInput(onDismiss) {
                        detectTapGestures { onDismiss() }
                    },
            )
        }

        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                AnimatedVisibility(
                    visibleState = visibilityState,
                    enter = if (!animate) EnterTransition.None else fadeIn(tween(MenuFadeEnterMillis, easing = LinearOutSlowInEasing)) + scaleIn(
                        animationSpec = AttachmentMenuEnterSpring,
                        initialScale = InfinityMotion.MenuEnterScale,
                        transformOrigin = transformOrigin,
                    ) + slideInVertically(
                        animationSpec = tween(MenuSlideEnterMillis, easing = InfinityMotion.EmphasizedDecelerate),
                    ) { enterRisePx },
                    exit = if (!animate) ExitTransition.None else fadeOut(tween(MenuExitDurationMillis, easing = FastOutLinearInEasing)) + scaleOut(
                        animationSpec = tween(MenuExitDurationMillis, easing = FastOutLinearInEasing),
                        targetScale = InfinityMotion.MenuExitScale,
                        transformOrigin = transformOrigin,
                    ) + slideOutVertically(
                        animationSpec = tween(MenuExitDurationMillis, easing = FastOutLinearInEasing),
                    ) { exitDropPx },
                ) {
                    val menuColors = infinityMenuColors()
                    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
                    val menuShape = RoundedCornerShape(18.dp)
                    Box(modifier = Modifier.padding(InfinityPopupHaloPadding)) {
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 220.dp, max = 320.dp)
                                .infinityPopupDropShadow(shape = menuShape, dark = dark, obsidian = obsidian)
                                .testTag(UiTags.CHAT_ATTACHMENT_MENU),
                            shape = menuShape,
                            color = menuColors.container,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(0.75.dp, menuColors.edge),
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                        Column(
                            modifier = Modifier
                                .obsidianTopGlint(color = menuColors.highlight, cornerRadius = 18.dp)
                                .width(IntrinsicSize.Max)
                                .padding(6.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            AttachmentAction(
                                label = stringResource(if (desktop) Res.string.desktop_attach_files else Res.string.chat_menu_attach_image),
                                hint = stringResource(if (desktop) Res.string.desktop_attach_files_hint else Res.string.chat_menu_attach_image_hint),
                                icon = if (desktop) Icons.Rounded.AttachFile else Icons.Rounded.Image,
                                tileColor = MaterialTheme.colorScheme.primaryContainer,
                                iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                enabled = enabled,
                                modifier = Modifier.testTag(if (desktop) UiTags.CHAT_ATTACH_MENU_FILES else UiTags.CHAT_ATTACH_MENU_IMAGE),
                                onClick = {
                                    onDismiss()
                                    if (desktop) onPickDocument() else onPickImage()
                                },
                            )
                            if (onSketch != null) {
                                AttachmentAction(
                                    label = stringResource(Res.string.annotation_menu_sketch),
                                    hint = stringResource(Res.string.annotation_menu_sketch_hint),
                                    icon = Icons.Rounded.Draw,
                                    tileColor = MaterialTheme.colorScheme.secondaryContainer,
                                    iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    enabled = enabled,
                                    modifier = Modifier.testTag(UiTags.CHAT_MENU_SKETCH),
                                    onClick = {
                                        onDismiss()
                                        onSketch()
                                    },
                                )
                            }
                            if (!desktop) {
                                AttachmentAction(
                                    label = stringResource(Res.string.chat_menu_attach_document),
                                    hint = stringResource(Res.string.chat_menu_attach_document_hint),
                                    icon = Icons.Rounded.Description,
                                    tileColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    enabled = enabled,
                                    modifier = Modifier.testTag(UiTags.CHAT_ATTACH_MENU_DOCUMENT),
                                    onClick = {
                                        onDismiss()
                                        onPickDocument()
                                    },
                                )
                            }
                        }
                    }
                    }
                }
            },
        ) { measurables, constraints ->
            if (measurables.isEmpty()) {
                layout(constraints.maxWidth, constraints.maxHeight) {}
            } else {
                val margin = 8.dp.roundToPx()
                val gap = 8.dp.roundToPx()
                val maxMenuWidth = (constraints.maxWidth - margin * 2).coerceAtLeast(0)
                val maxMenuHeight = (placementBottom.toInt() - margin - gap).coerceAtLeast(0)
                val placeable = measurables.first().measure(
                    constraints.copy(
                        minWidth = 0,
                        minHeight = 0,
                        maxWidth = maxMenuWidth + haloPx.horizontal,
                        maxHeight = minOf(constraints.maxHeight, maxMenuHeight) + haloPx.vertical,
                    )
                )
                val cardWidth = (placeable.width - haloPx.horizontal).coerceAtLeast(0)
                val cardHeight = (placeable.height - haloPx.vertical).coerceAtLeast(0)
                val leftHaloPx = if (layoutDirection == LayoutDirection.Ltr) haloPx.start else haloPx.end
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val latest = livePosition()
                    val button = latest?.first ?: anchorBounds
                    val bottom = minOf(button.top, latest?.second ?: maximumBottom)
                    val x = anchor.left(button, cardWidth, constraints.maxWidth, margin)
                    val y = (bottom.toInt() - cardHeight - gap).coerceAtLeast(margin)
                    placeable.place(x - leftHaloPx, y - haloPx.top)
                }
            }
        }
    }
}

/** 一项附件来源：彩色图标块、名称与一行说明，10dp 圆角按压高亮。 */
@Composable
private fun AttachmentAction(
    label: String,
    hint: String,
    icon: ImageVector,
    tileColor: Color,
    iconColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalInfinityHaptics.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(InfinityShapeTokens.Medium)
            .infinityPointerHand(enabled)
            .clickable(enabled = enabled, role = Role.Button) {
                haptics.perform(InfinityHapticEvent.SELECTION)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(tileColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.padding(start = 12.dp, end = 8.dp)) {
            Text(
                text = label,
                style = InfinityTypography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = hint,
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 卡片可见尾缘和缩放中心跟随同一个按钮，阴影不参与对齐。 */
internal enum class AttachmentMenuAnchor(val pivot: Float) {
    Left(0.06f), Right(0.94f);

    fun left(button: Rect, cardWidth: Int, available: Int, margin: Int): Int {
        val ideal = if (this == Left) button.left.toInt() else button.right.toInt() - cardWidth
        return ideal.coerceIn(margin, (available - cardWidth - margin).coerceAtLeast(margin))
    }
}

internal fun attachmentMenuAnchor(direction: LayoutDirection): AttachmentMenuAnchor =
    if (direction == LayoutDirection.Ltr) AttachmentMenuAnchor.Right else AttachmentMenuAnchor.Left
