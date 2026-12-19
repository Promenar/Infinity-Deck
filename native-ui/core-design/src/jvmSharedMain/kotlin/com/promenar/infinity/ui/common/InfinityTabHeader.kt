package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.design.resources.Res
import com.promenar.infinity.design.resources.common_btn_cancel
import com.promenar.infinity.design.resources.common_search_placeholder
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/**
 * 主标签页（对话、资料、设置）共用的大标题页头。
 *
 * 标题与右侧操作同处一行（64dp）；传入 [onSearchActiveChange] 时右侧出现搜索按钮，
 * 进入搜索后在同一 64dp 顶栏行内从搜索按钮位置原地向左平滑展开输入框与「取消」（+0px 零撑高），
 * 自动聚焦并在返回键或「取消」时退出搜索并清空查询。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InfinityTabHeader(
    title: String,
    modifier: Modifier = Modifier,
    searchActive: Boolean = false,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    onSearchActiveChange: ((Boolean) -> Unit)? = null,
    searchPlaceholder: String = stringResource(Res.string.common_search_placeholder),
    searchFieldTag: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val animationsEnabled = rememberAnimationsEnabled()
    val exitSearch: () -> Unit = {
        focusManager.clearFocus()
        onQueryChange("")
        onSearchActiveChange?.invoke(false)
    }
    BackHandler(enabled = searchActive && onSearchActiveChange != null, onBack = exitSearch)
    LaunchedEffect(searchActive) {
        if (searchActive) focusRequester.requestFocus()
    }

    Column(
        modifier
            .fillMaxWidth()
            .then(if (LocalFrostedChromeMaterial.current != null) Modifier else Modifier.background(MaterialTheme.colorScheme.background))
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        AnimatedContent(
            targetState = searchActive && onSearchActiveChange != null,
            transitionSpec = {
                if (!animationsEnabled) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState) {
                    (fadeIn(tween(180)) + expandHorizontally(
                        expandFrom = Alignment.End,
                        animationSpec = tween(220, easing = InfinityMotion.EmphasizedDecelerate),
                    )) togetherWith fadeOut(tween(120))
                } else {
                    fadeIn(tween(180)) togetherWith (fadeOut(tween(130)) + shrinkHorizontally(
                        shrinkTowards = Alignment.End,
                        animationSpec = tween(180, easing = InfinityMotion.Standard),
                    ))
                }
            },
            label = "infinity_tab_header_search",
        ) { searching ->
            if (searching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    InfinitySearchBar(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = searchPlaceholder,
                        borderless = true,
                        onSearch = { focusManager.clearFocus() },
                        onEscape = exitSearch,
                        modifier = Modifier
                            .weight(1f)
                            .let { if (searchFieldTag != null) it.testTag(searchFieldTag) else it },
                        fieldModifier = Modifier.focusRequester(focusRequester),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.common_btn_cancel),
                        onClick = exitSearch,
                        variant = InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(
                            start = InfinitySpacing.ScreenHorizontal + InfinitySpacing.XSmall,
                            end = InfinitySpacing.ScreenHorizontal,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityHeaderTitle(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (onSearchActiveChange != null) {
                        InfinityIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = searchPlaceholder,
                            onClick = { onSearchActiveChange(true) },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                        )
                        Spacer(Modifier.width(InfinitySpacing.XSmall))
                    }
                    actions()
                }
            }
        }
    }
}

/**
 * 主标签页页头右侧统一的圆形主色图标操作（如对话页「新建会话」、资料页「添加」）。
 * 外层保证 48dp 最小触控区，内层绘制 34dp 精密纯平主色圆与 20dp 图标，按压涟漪裁切在圆形内。
 */
@Composable
fun InfinityTabHeaderCircleAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val spec = resolveInfinityButtonSpec(InfinityButtonVariant.Primary, enabled = true)
    Box(
        modifier = modifier
            .sizeIn(minWidth = InfinitySpacing.MinimumTouchTarget, minHeight = InfinitySpacing.MinimumTouchTarget)
            .infinityPointerHand()
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(spec.fill)
                .then(
                    if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                        Modifier.border(spec.borderWidth, spec.borderColor, CircleShape)
                    } else {
                        Modifier
                    },
                )
                .pressFeedback(interaction, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = spec.content,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
