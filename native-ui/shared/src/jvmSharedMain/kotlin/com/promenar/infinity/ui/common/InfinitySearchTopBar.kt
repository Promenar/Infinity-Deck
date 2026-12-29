package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_search_placeholder
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/** 二级页顶栏搜索的状态；查询与开关由调用方持有。 */
data class InfinityPageSearch(
    val query: String,
    val active: Boolean,
    val onQueryChange: (String) -> Unit,
    val onActiveChange: (Boolean) -> Unit,
    val placeholder: String? = null,
    val fieldTag: String? = null,
)

/**
 * 二级页与检视器页签的顶栏搜索：点放大镜后标题位换成紧凑搜索框，返回先退出搜索。
 *
 * 退出搜索时清空查询，回到页面完整内容。[search] 为 null（例如内容尚未就绪）时只显示标题与操作。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun InfinitySearchTopBar(
    title: String? = null,
    search: InfinityPageSearch?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.background,
    windowInsets: androidx.compose.foundation.layout.WindowInsets = TopAppBarDefaults.windowInsets,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val placeholder = search?.placeholder ?: stringResource(Res.string.common_search_placeholder)
    val searching = search?.active == true
    // 桌面根页没有常驻返回键，临时返回键随输入框一同淡入，避免退场标题横移。
    val inlineReturn = LocalPlatformCapabilities.current.isDesktop &&
        LocalInfinitySettingsPaneRoot.current && LocalInfinitySettingsLeading.current == null
    val exitSearch: () -> Unit = {
        focusManager.clearFocus()
        search?.onQueryChange?.invoke("")
        search?.onActiveChange?.invoke(false)
    }

    BackHandler(enabled = searching) { exitSearch() }

    LaunchedEffect(searching) {
        if (searching) focusRequester.requestFocus()
    }

    val motion = rememberAnimationsEnabled()
    TopAppBar(
        modifier = modifier,
        title = {
            AnimatedContent(
                targetState = searching,
                // 标题和操作共享固定宽度，退出搜索时不挤占返回键。
                modifier = Modifier.fillMaxWidth().clipToBounds(),
                contentAlignment = Alignment.CenterStart,
                transitionSpec = {
                    val out = if (motion) 90 else 0
                    (fadeIn(tween(if (motion) 120 else 0, delayMillis = out)) togetherWith
                        fadeOut(tween(out))).using(null)
                },
                label = "infinity-search-top-bar",
            ) { active ->
                if (active && search != null) {
                    val input: @Composable (Modifier) -> Unit = { field ->
                        InfinitySearchBar(
                            value = search.query,
                            onValueChange = search.onQueryChange,
                            placeholder = placeholder,
                            onSearch = { focusManager.clearFocus() },
                            onEscape = exitSearch,
                            modifier = field.padding(end = InfinitySpacing.Small)
                                .then(search.fieldTag?.let { Modifier.testTag(it) } ?: Modifier),
                            fieldModifier = Modifier.focusRequester(focusRequester),
                        )
                    }
                    if (inlineReturn) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            InfinityBackButton(onClick = exitSearch)
                            input(Modifier.weight(1f))
                        }
                    } else {
                        input(Modifier)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            title?.takeIf(String::isNotBlank)?.let {
                                InfinityHeaderTitle(
                                    text = it,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (search != null) {
                            InfinityIconButton(
                                icon = Icons.Rounded.Search,
                                contentDescription = placeholder,
                                onClick = { search.onActiveChange(true) },
                                modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                            )
                        }
                        actions()
                    }
                }
            }
        },
        navigationIcon = {
            val leading = LocalInfinitySettingsLeading.current
            when {
                searching && !inlineReturn -> InfinityBackButton(onClick = exitSearch)
                leading != null -> leading()
                onBack != null && !LocalInfinitySettingsPaneRoot.current -> InfinityBackButton(onClick = onBack)
            }
        },
        windowInsets = windowInsets,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = containerColor,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/**
 * 没有顶栏的面板（如检视器页签）里的工具行搜索：平时显示 [title] 与操作按钮，
 * 点放大镜后整行换成搜索框；关闭按钮或系统返回退出搜索并清空查询。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InfinityToolbarSearch(
    search: InfinityPageSearch,
    modifier: Modifier = Modifier,
    title: String? = null,
    openButtonTag: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val placeholder = search.placeholder ?: stringResource(Res.string.common_search_placeholder)
    val exitSearch: () -> Unit = {
        focusManager.clearFocus()
        search.onQueryChange("")
        search.onActiveChange(false)
    }

    BackHandler(enabled = search.active) { exitSearch() }

    LaunchedEffect(search.active) {
        if (search.active) focusRequester.requestFocus()
    }

    AnimatedContent(
        targetState = search.active,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
        modifier = modifier.fillMaxWidth(),
        label = "infinity-toolbar-search",
    ) { active ->
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = InfinitySpacing.MinimumTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active) {
                InfinitySearchBar(
                    value = search.query,
                    onValueChange = search.onQueryChange,
                    placeholder = placeholder,
                    onSearch = { focusManager.clearFocus() },
                    onEscape = exitSearch,
                    modifier = Modifier.weight(1f)
                        .then(search.fieldTag?.let { Modifier.testTag(it) } ?: Modifier),
                    fieldModifier = Modifier.focusRequester(focusRequester),
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_btn_cancel),
                    onClick = exitSearch,
                    modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                )
            } else {
                Text(
                    text = title.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = placeholder,
                    onClick = { search.onActiveChange(true) },
                    modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget)
                        .then(openButtonTag?.let { Modifier.testTag(it) } ?: Modifier),
                )
                actions()
            }
        }
    }
}
