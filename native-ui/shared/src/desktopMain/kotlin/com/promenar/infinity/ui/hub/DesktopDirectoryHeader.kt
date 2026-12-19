package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_chat
import com.promenar.infinity.resources.desktop_filter_list_close
import com.promenar.infinity.resources.desktop_filter_list_placeholder
import com.promenar.infinity.resources.desktop_filter_list_tooltip
import com.promenar.infinity.resources.desktop_quick_find_tooltip
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.desktopShortcutLabel
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.infinityMenuColors
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import org.jetbrains.compose.resources.stringResource

/**
 * 桌面端「对话」侧栏顶栏（与剧场 / 资料 / 设置同 64dp 等高）：
 * - 常态显示大标题「对话」与右侧纯动作图标按钮组（快速查找 ⌘K、筛选列表、新建会话），不再伪装为输入框；
 * - 点击筛选按钮原地丝滑展开真正的列表筛选输入框。
 */
@Composable
internal fun DesktopDirectoryHeader(
    state: AgentHubScreenState,
    actions: AgentHubScreenActions,
    onCommands: () -> Unit,
    newChat: @Composable () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val active = state.searchActive
    val cancel = {
        focus.clearFocus()
        actions.onSearch("")
        actions.onSearchActiveChange(false)
    }
    val title = stringResource(Res.string.desktop_chat)
    val quickFindLabel = stringResource(Res.string.desktop_quick_find_tooltip)
    val filterLabel = stringResource(Res.string.desktop_filter_list_tooltip)
    val filterPlaceholder = stringResource(Res.string.desktop_filter_list_placeholder)
    val closeFilterLabel = stringResource(Res.string.desktop_filter_list_close)
    val quickFindShortcut = remember { desktopShortcutLabel("K") }
    val motion = rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current

    AnimatedContent(
        targetState = active,
        transitionSpec = {
            if (!motion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (targetState) {
                (fadeIn(tween(180)) + slideInHorizontally(tween(200, easing = InfinityMotion.EmphasizedDecelerate)) { it / 10 })
                    .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(tween(140)) { -it / 12 })
            } else {
                (fadeIn(tween(180)) + slideInHorizontally(tween(200, easing = InfinityMotion.EmphasizedDecelerate)) { -it / 10 })
                    .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(tween(140)) { it / 12 })
            }
        },
        modifier = Modifier.fillMaxWidth().height(64.dp),
        label = "directory_search_mode",
    ) { filtering ->
        if (filtering) {
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LaunchedEffect(active) { if (active) requester.requestFocus() }
                InfinitySearchBar(
                    value = state.searchQuery,
                    onValueChange = actions.onSearch,
                    placeholder = filterPlaceholder,
                    modifier = Modifier.weight(1f).testTag(UiTags.HUB_SEARCH),
                    fieldModifier = Modifier.focusRequester(requester),
                    borderless = true,
                    onEscape = cancel,
                    onSearch = { focus.clearFocus() },
                )
                DesktopHeaderIconAction(
                    icon = Icons.Rounded.FilterListOff,
                    contentDescription = closeFilterLabel,
                    tooltipLabel = closeFilterLabel,
                    active = true,
                    enabled = filtering == active,
                    modifier = Modifier.testTag("desktop_directory_filter"),
                    onClick = cancel,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 18.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.onBackground,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f).testTag("desktop_directory_title"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DesktopHeaderIconAction(
                        icon = Icons.Rounded.Search,
                        contentDescription = quickFindLabel,
                        tooltipLabel = quickFindLabel,
                        tooltipShortcut = quickFindShortcut,
                        active = false,
                        enabled = !active,
                        modifier = Modifier.testTag("desktop_quick_open"),
                        onClick = onCommands,
                    )
                    DesktopHeaderIconAction(
                        icon = Icons.Rounded.FilterList,
                        contentDescription = filterLabel,
                        tooltipLabel = filterLabel,
                        active = false,
                        enabled = filtering == active,
                        modifier = Modifier.testTag("desktop_directory_filter"),
                        onClick = { actions.onSearchActiveChange(true) },
                    )
                    Spacer(Modifier.width(2.dp))
                    Box(Modifier.width(34.dp)) { newChat() }
                }
            }
        }
    }
}

@Composable
private fun DesktopHeaderIconAction(
    icon: ImageVector,
    contentDescription: String,
    tooltipLabel: String,
    tooltipShortcut: String? = null,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val containerColor = when {
        active -> scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f)
        hovered -> if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val iconTint = when {
        active -> scheme.primary
        hovered -> scheme.onSurface
        else -> scheme.onSurfaceVariant
    }
    val shape = RoundedCornerShape(10.dp)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(shape)
                .background(containerColor)
                .hoverable(interactionSource = interactionSource, enabled = enabled)
                .infinityPointerHand(enabled)
                .dimOnPress(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = contentDescription,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
        if (hovered && enabled) {
            DesktopHeaderHoverTooltip(
                label = tooltipLabel,
                shortcut = tooltipShortcut,
            )
        }
    }
}

@Composable
private fun DesktopHeaderHoverTooltip(
    label: String,
    shortcut: String?,
) {
    val density = LocalDensity.current
    val gapPx = with(density) { 6.dp.roundToPx() }
    val marginPx = with(density) { 10.dp.roundToPx() }
    val provider = remember(gapPx, marginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(marginPx, maxX)
                val y = (anchorBounds.bottom + gapPx).coerceAtMost(
                    (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx),
                )
                return IntOffset(x, y)
            }
        }
    }
    val scheme = MaterialTheme.colorScheme
    val colors = infinityMenuColors()
    val dark = scheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = false),
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = colors.container,
            contentColor = scheme.onSurface,
            border = BorderStroke(if (dark && obsidian) 0.75.dp else 0.5.dp, colors.edge),
            shadowElevation = if (dark) 8.dp else 4.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = label,
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                if (!shortcut.isNullOrBlank()) {
                    Text(
                        text = shortcut,
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
