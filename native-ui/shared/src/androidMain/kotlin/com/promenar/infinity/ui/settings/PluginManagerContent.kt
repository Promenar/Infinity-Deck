package com.promenar.infinity.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.platform.rememberPlatformSystemLocale
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing

private enum class PluginFilter(val title: Int) {
    All(R.string.plugin_manager_all),
    Installed(R.string.plugin_manager_installed),
    Available(R.string.plugin_manager_available),
}

/** 只保存目录的浏览位置和筛选条件。安装状态、授权和进度完全由宿主提供。 */
@Composable
internal fun PluginManagerContent(
    state: PluginViewState,
    onBack: () -> Unit,
    onAction: (PluginAction, PluginItem?) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(PluginFilter.All) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    val motion = rememberAnimationsEnabled()
    val visible = remember(state.items, query, filter, state.configured) {
        val term = query.trim()
        state.items.filter { item ->
            val matches = when (filter) {
                PluginFilter.All -> true
                PluginFilter.Installed -> item.installedVersion != null
                PluginFilter.Available -> state.configured && item.installedVersion == null &&
                    item.compatible && item.trusted
            }
            matches && (item.label.contains(term, true) || item.entry.id.contains(term, true) ||
                item.entry.summary?.contains(term, true) == true)
        }
    }
    val selected = state.items.firstOrNull { it.entry.id == selectedId }
    // 从可安装目录完成安装后，留在对应插件，用户可以继续手动启用。
    LaunchedEffect(selectedId, selected?.installedVersion) {
        if (selected?.installedVersion != null && filter == PluginFilter.Available) {
            filter = PluginFilter.Installed
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 700.dp && state.items.isNotEmpty()
        val detail = when {
            !wide -> selected
            selected != null && selected in visible -> selected
            else -> visible.firstOrNull()
        }
        val inDetail = !wide && detail != null
        val navigateBack: () -> Unit = { if (inDetail) selectedId = null else onBack() }
        BackHandler(enabled = inDetail, onBack = navigateBack)
        InfinitySettingsPageLayout(
            title = stringResource(R.string.plugin_manager_title),
            onBack = navigateBack,
            maxContentWidth = if (wide) 1160.dp else InfinitySpacing.SettingsMaxWidth,
            search = if (inDetail || state.items.isEmpty()) null else InfinityPageSearch(
                query = query,
                active = searching,
                onQueryChange = {
                    query = it
                    selectedId = null
                    list.requestScrollToItem(0)
                },
                onActiveChange = { searching = it },
                placeholder = stringResource(R.string.plugin_manager_search),
            ),
            actions = {
                if (state.configured) {
                    AnimatedContent(
                        state.busy && state.activeId == null,
                        transitionSpec = { if (motion) InfinityMotion.fadeThrough() else EnterTransition.None togetherWith ExitTransition.None },
                        label = "刷新目录",
                    ) { refreshing ->
                        Box(Modifier.size(InfinitySpacing.MinimumTouchTarget), Alignment.Center) {
                            if (refreshing) InfinityCircularProgressIndicator(Modifier.size(20.dp))
                            else InfinityIconButton(
                                Icons.Rounded.Refresh, stringResource(R.string.plugin_manager_refresh),
                                onClick = { onAction(PluginAction.Refresh, null) }, enabled = !state.busy,
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (state.items.isNotEmpty()) {
                    AnimatedContent(
                        state.message, label = "插件提示",
                        transitionSpec = { if (motion) InfinityMotion.fadeThrough() else EnterTransition.None togetherWith ExitTransition.None },
                    ) { message ->
                        if (message != null) InfinityStatusStrip(
                            InfinityStatusKind.Info, stringResource(message), Modifier.padding(bottom = InfinitySpacing.Small),
                        )
                    }
                }
                val directory: @Composable () -> Unit = {
                    PluginDirectoryList(
                        state, visible, list, filter, query, wide,
                        selectedId = detail?.entry?.id.takeIf { wide },
                        onFilter = {
                            selectedId = null
                            filter = it
                            list.requestScrollToItem(0)
                        },
                        onSelect = {
                            focus.clearFocus()
                            selectedId = it.entry.id
                        },
                        onAction = { action, item ->
                            focus.clearFocus()
                            onAction(action, item)
                        },
                    )
                }
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    if (wide) {
                        Box(Modifier.width(306.dp).fillMaxHeight().padding(end = InfinitySpacing.Large)) { directory() }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                        Spacer(Modifier.width(InfinitySpacing.XLarge))
                    }
                    AnimatedContent(
                        detail, contentKey = { it?.entry?.id }, modifier = Modifier.weight(1f).fillMaxHeight(),
                        transitionSpec = {
                            when {
                                !motion -> EnterTransition.None togetherWith ExitTransition.None
                                wide -> InfinityMotion.fadeThrough()
                                else -> InfinityMotion.sharedAxisX(targetState != null)
                            }
                        },
                        label = "插件详情",
                    ) { item ->
                        when {
                            item != null -> PluginDetails(item, state) { action, plugin ->
                                if (action == PluginAction.Install) selectedId = item.entry.id
                                onAction(action, plugin)
                            }
                            !wide -> directory()
                            else -> PluginEmpty(state, filter, query)
                        }
                    }
                }
                AnimatedContent(
                    state.activeId.takeIf { state.busy }, label = "插件下载",
                    transitionSpec = { if (motion) InfinityMotion.fadeThrough() else EnterTransition.None togetherWith ExitTransition.None },
                ) { id ->
                    if (id != null) {
                        val active = state.items.firstOrNull { it.entry.id == id }
                        PluginDownload(active?.label.orEmpty(), state.progress) { onAction(PluginAction.Cancel, active) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginDirectoryList(
    state: PluginViewState,
    visible: List<PluginItem>,
    list: LazyListState,
    filter: PluginFilter,
    query: String,
    wide: Boolean,
    selectedId: String?,
    onFilter: (PluginFilter) -> Unit,
    onSelect: (PluginItem) -> Unit,
    onAction: (PluginAction, PluginItem) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (state.items.isNotEmpty()) {
            PluginFilters(filter, onFilter)
            Spacer(Modifier.height(InfinitySpacing.Small))
        }
        if (visible.isEmpty()) {
            if (!wide) PluginEmpty(state, filter, query)
        } else {
            CompositionLocalProvider(LocalSettingsObjectId provides selectedId) {
                val density = LocalDensity.current
                val labelWidth = if (rememberPlatformSystemLocale().language == "zh") 56.dp else 80.dp
                LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
                    items(visible, key = { it.entry.id }) { item ->
                        val selected = item.entry.id == selectedId
                        InfinitySettingsItem(
                            title = item.label,
                            subtitleSegments = listOf(
                                item.installedVersion ?: item.entry.versionName,
                                formatPlatformShortFileSize(item.entry.sizeBytes),
                            ),
                            leadingContent = { PluginMark(item, 36.dp) },
                            trailingContent = {
                                PluginRowControl(
                                    item = item, action = state.rowAction(item), busy = state.busy,
                                    progress = state.progress.takeIf { state.activeId == item.entry.id },
                                    labelWidth = labelWidth * density.fontScale.coerceAtLeast(1f),
                                    onAction = onAction,
                                )
                            },
                            horizontalPadding = InfinitySpacing.Medium,
                            titleColor = if (selected) MaterialTheme.colorScheme.primary else null,
                            modifier = Modifier.clip(InfinityShapeTokens.Medium).settingsObjectMark(item.entry.id),
                            onClick = { onSelect(item) },
                        )
                    }
                }
            }
        }
    }
}

/** 整行进入详情。行尾单独命中，下载时沿用同一宽度，避免标题和触控区随进度移动。 */
@Composable
private fun PluginRowControl(
    item: PluginItem,
    action: PluginRowAction,
    busy: Boolean,
    progress: Float?,
    labelWidth: Dp,
    onAction: (PluginAction, PluginItem) -> Unit,
) {
    val motion = rememberAnimationsEnabled()
    BoxWithConstraints {
        val iconOnly = labelWidth > maxWidth * .38f
        val slot = if (iconOnly) InfinitySpacing.MinimumTouchTarget else labelWidth
        AnimatedContent(
            targetState = action,
            modifier = Modifier.width(slot).heightIn(min = InfinitySpacing.MinimumTouchTarget),
            contentAlignment = Alignment.Center,
            transitionSpec = { if (motion) InfinityMotion.fadeThrough() else EnterTransition.None togetherWith ExitTransition.None },
            label = "插件行操作",
        ) { target ->
            when (target) {
                PluginRowAction.Status -> PluginStatus(item)
                PluginRowAction.Cancel -> InfinityIconButton(
                    onClick = { onAction(PluginAction.Cancel, item) },
                    contentDescription = stringResource(R.string.common_cancel) + " " + item.label,
                    enabled = target == action,
                    variant = InfinityIconButtonVariant.Surface,
                ) {
                    val value = progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
                    if (value == null) {
                        InfinityCircularProgressIndicator(Modifier.size(34.dp))
                    } else {
                        InfinityCircularProgressIndicator(progress = { value }, modifier = Modifier.size(34.dp))
                    }
                    Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                }
                PluginRowAction.Install, PluginRowAction.Update -> {
                    val update = target == PluginRowAction.Update
                    val label = stringResource(if (update) R.string.plugin_manager_update else R.string.plugin_manager_install)
                    val install = { onAction(PluginAction.Install, item) }
                    if (iconOnly) {
                        InfinityIconButton(
                            icon = if (update) Icons.Rounded.Update else Icons.Rounded.Download,
                            contentDescription = "$label ${item.label}",
                            onClick = install, enabled = !busy && target == action,
                            variant = InfinityIconButtonVariant.Surface,
                        )
                    } else {
                        InfinityButton(
                            text = label, onClick = install, enabled = !busy && target == action,
                            modifier = Modifier.width(slot), size = InfinityButtonSize.Compact,
                            variant = InfinityButtonVariant.AccentSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginFilters(filter: PluginFilter, onFilter: (PluginFilter) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minWidth = if (rememberPlatformSystemLocale().language == "zh") 222.dp else 288.dp
        if (maxWidth < minWidth * LocalDensity.current.fontScale) {
            var open by remember { mutableStateOf(false) }
            Box {
                InfinityButton(
                    stringResource(filter.title), { open = true },
                    icon = Icons.Rounded.FilterList, trailingIcon = Icons.Rounded.ExpandMore,
                )
                InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    PluginFilter.entries.forEach { option ->
                        InfinityMenuItem(
                            text = { Text(stringResource(option.title)) },
                            selected = option == filter,
                            onClick = { open = false; onFilter(option) },
                        )
                    }
                }
            }
        } else {
            InfinitySegmentedControl(
                segments = PluginFilter.entries.map { InfinitySegment(it, stringResource(it.title)) },
                selected = filter, onSelect = onFilter, fillWidth = true,
            )
        }
    }
}

@Composable
private fun PluginEmpty(state: PluginViewState, filter: PluginFilter, query: String) {
    val empty = state.items.isEmpty()
    val kind = when {
        !empty -> PageStateKind.NoResults
        state.busy -> PageStateKind.Loading
        state.configured && state.message != null -> PageStateKind.Error
        else -> PageStateKind.Empty
    }
    val title = when {
        kind == PageStateKind.Loading -> R.string.plugin_manager_loading
        kind == PageStateKind.Error -> R.string.plugin_manager_error
        empty && (!state.configured || state.unpublished) -> R.string.plugin_manager_unconfigured
        empty -> R.string.plugin_manager_empty
        query.isNotBlank() -> R.string.plugin_manager_no_results
        filter == PluginFilter.Installed -> R.string.plugin_manager_not_installed
        else -> R.string.plugin_manager_none_available
    }
    InfinityPageState(
        scene = PageStateScene.Skills, kind = kind, title = stringResource(title),
        detail = if (empty) state.message?.let { stringResource(it) }.orEmpty() else "", modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun PluginMark(item: PluginItem, size: Dp) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (item.entry.id == "runtime") scheme.tertiary else scheme.primary
    val icon = when (item.entry.id) {
        "office" -> Icons.Rounded.TableChart
        "runtime" -> Icons.Rounded.Code
        else -> Icons.Rounded.Extension
    }
    val shape = if (size < 40.dp) InfinityShapeTokens.Chip else InfinityShapeTokens.Field
    Box(
        Modifier.requiredSize(size)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = .2f), tint.copy(alpha = .045f))), shape)
            .border(.7.dp, tint.copy(alpha = .16f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * .55f), tint)
    }
}

@Composable
private fun PluginStatus(item: PluginItem, showLabel: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val (icon, title, color) = when {
        !item.trusted -> Triple(Icons.Rounded.Warning, R.string.plugin_manager_untrusted, scheme.error)
        !item.compatible -> Triple(Icons.Rounded.Block, R.string.plugin_manager_incompatible, scheme.error)
        item.update -> Triple(Icons.Rounded.Update, R.string.plugin_manager_updatable, scheme.primary)
        item.enabled -> Triple(Icons.Rounded.CheckCircle, R.string.plugin_manager_enabled, scheme.primary)
        item.installedVersion != null -> Triple(Icons.Rounded.PauseCircle, R.string.plugin_manager_disabled, scheme.onSurfaceVariant)
        else -> Triple(Icons.Rounded.AddCircleOutline, R.string.plugin_manager_available, scheme.onSurfaceVariant)
    }
    if (showLabel) {
        Text(stringResource(title), color = color, style = MaterialTheme.typography.labelLarge)
    } else {
        Icon(icon, stringResource(title), Modifier.size(18.dp), tint = color)
    }
}

@Composable
private fun PluginDetails(
    item: PluginItem,
    state: PluginViewState,
    onAction: (PluginAction, PluginItem?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val installed = item.installedVersion != null
    val canInstall = state.rowAction(item).installs
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                PluginMark(item, 50.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        item.label, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, color = scheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        InfinityHeaderTitle(
                            item.installedVersion ?: item.entry.versionName,
                            Modifier.weight(1f, fill = false), MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant, heading = false,
                        )
                        PluginStatus(item, showLabel = true)
                    }
                }
            }
            Spacer(Modifier.height(InfinitySpacing.Medium))
            item.entry.summary?.let { summary ->
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(InfinitySpacing.Large))
            }
            InfinitySettingsSection(title = stringResource(R.string.plugin_manager_scope), ordinal = 1) {
                if (installed && item.trusted) {
                    SettingsToggle(
                        title = stringResource(R.string.plugin_manager_enable),
                        checked = item.enabled,
                        enabled = !state.busy && (item.enabled || item.compatible && !item.update),
                        onCheckedChange = { enabled ->
                            onAction(if (enabled) PluginAction.Enable else PluginAction.Disable, item)
                        },
                        icon = Icons.Rounded.Devices,
                    )
                } else {
                    InfinitySettingsRowLayout(
                        title = stringResource(R.string.plugin_manager_global),
                        icon = Icons.Rounded.Devices,
                    )
                }
            }
            InfinitySettingsSection(
                title = stringResource(R.string.plugin_manager_source),
                ordinal = 2,
                trailingHeader = formatPlatformShortFileSize(item.entry.sizeBytes),
            ) {
                InfinitySettingsRowLayout(
                    title = stringResource(R.string.plugin_manager_official),
                    subtitle = item.entry.versionName,
                    icon = Icons.Rounded.Inventory2,
                )
            }
            if (!item.trusted) {
                InfinityStatusStrip(InfinityStatusKind.Warning, stringResource(R.string.plugin_manager_trust_warning))
            }
        }
        val motion = rememberAnimationsEnabled()
        AnimatedContent(
            targetState = (installed to canInstall).takeUnless { state.busy && state.activeId != null },
            transitionSpec = { if (motion) InfinityMotion.fadeThrough() else EnterTransition.None togetherWith ExitTransition.None },
            label = "插件操作",
        ) { actions ->
            if (actions == null || (!actions.first && !actions.second)) return@AnimatedContent
            val (showManage, showInstall) = actions
            Column {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = .6f))
                InfinityPillRow(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Small)) {
                    if (showManage) {
                        InfinityPillButton(
                            text = stringResource(R.string.plugin_manager_manage),
                            onClick = { onAction(PluginAction.Manage, item) },
                            icon = Icons.Rounded.Settings, enabled = installed && !state.busy,
                        )
                    }
                    if (showInstall) {
                        InfinityPillButton(
                            text = stringResource(if (showManage) R.string.plugin_manager_update else R.string.plugin_manager_install),
                            onClick = { onAction(PluginAction.Install, item) },
                            tone = InfinityPillTone.PRIMARY, icon = Icons.Rounded.Download, enabled = canInstall && !state.busy,
                        )
                    }
                }
            }
        }
    }
}

/** 跨目录和详情保留同一下载入口。未收到可信总量时不绘制百分比和刻度。 */
@Composable
private fun PluginDownload(name: String, progress: Float?, onCancel: () -> Unit) {
    val value = progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
    val ink = MaterialTheme.colorScheme.primary
    val locale = rememberPlatformSystemLocale()
    val percent = remember(locale) { java.text.NumberFormat.getPercentInstance(locale) }
    Column(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Small)) {
        if (value == null) {
            InfinityLinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            Canvas(Modifier.fillMaxWidth().height(18.dp).progressSemantics(value)) {
                val steps = (size.width / 5.dp.toPx()).toInt().coerceAtLeast(1)
                repeat(steps) { i ->
                    val x = (i + .5f) * size.width / steps
                    val height = if (i % 5 == 0) 0f else size.height * .23f
                    drawLine(
                        ink.copy(alpha = if (i.toFloat() / steps < value) .95f else .16f),
                        Offset(x, height), Offset(x, size.height), 2.2.dp.toPx(), StrokeCap.Round,
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            InfinityHeaderTitle(
                name.ifBlank { stringResource(R.string.plugin_manager_download) },
                Modifier.weight(1f), MaterialTheme.typography.labelLarge, color = ink, heading = false,
            )
            if (value != null) {
                Text(
                    text = percent.format((value * 100).toInt() / 100.0),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = ink,
                )
            }
            InfinityButton(stringResource(R.string.common_cancel), onCancel, size = InfinityButtonSize.Compact)
        }
    }
}
