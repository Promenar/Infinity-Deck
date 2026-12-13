package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_search_placeholder
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/**
 * 主标签页（对话、资料、设置）共用的大标题页头。
 *
 * 标题与右侧操作同处一行；传入 [onSearchActiveChange] 时右侧出现搜索按钮，进入搜索后
 * 标题行下方展开搜索框并自动聚焦，返回键或“取消”退出搜索并清空查询。
 * 页头自带状态栏内边距，放在 Scaffold 的 topBar 槽位即可。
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = InfinitySpacing.ScreenHorizontal + InfinitySpacing.XSmall, end = InfinitySpacing.ScreenHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityHeaderTitle(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (onSearchActiveChange != null && !searchActive) {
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
        AnimatedVisibility(visible = searchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = InfinitySpacing.ScreenHorizontal, end = InfinitySpacing.XSmall, bottom = InfinitySpacing.Small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinitySearchBar(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = searchPlaceholder,
                    onSearch = { focusManager.clearFocus() },
                    onEscape = if (onSearchActiveChange != null) exitSearch else null,
                    modifier = Modifier
                        .weight(1f)
                        .let { if (searchFieldTag != null) it.testTag(searchFieldTag) else it },
                    fieldModifier = Modifier.focusRequester(focusRequester),
                )
                Spacer(Modifier.width(InfinitySpacing.XSmall))
                InfinityButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = exitSearch,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                )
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
