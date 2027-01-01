package com.promenar.infinity.ui.skills.store

import com.promenar.infinity.ui.common.SettingsObjectLayout
import com.promenar.infinity.ui.common.LocalSettingsObjectId
import com.promenar.infinity.ui.common.settingsObjectMark
import com.promenar.infinity.ui.theme.InfinityMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.CompositionLocalProvider
import com.promenar.infinity.ui.common.FilterActionDivider
import com.promenar.infinity.ui.common.sequenceFilterSurface
import androidx.compose.foundation.layout.PaddingValues
import com.promenar.infinity.ui.common.InfinityPageState
import com.promenar.infinity.ui.common.PageStateKind
import com.promenar.infinity.ui.common.PageStateScene
import com.promenar.infinity.data.skills.store.StoreFailure
import com.promenar.infinity.resources.common_search_no_results
import com.promenar.infinity.resources.skill_store_failure_network
import com.promenar.infinity.resources.skill_store_source_loading
import com.promenar.infinity.resources.token_filter_clear
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.skills.store.ConfirmReason
import com.promenar.infinity.data.skills.store.SkillChannel
import com.promenar.infinity.data.skills.store.SkillStoreSource
import com.promenar.infinity.data.skills.store.SourceStatus
import com.promenar.infinity.data.skills.store.StoreFilter
import com.promenar.infinity.data.skills.store.StoreInstallState
import com.promenar.infinity.data.skills.store.StoreOperation
import com.promenar.infinity.data.skills.store.StoreSkillItem
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.skill_store_category_all
import com.promenar.infinity.resources.skill_store_confirm_modified_message
import com.promenar.infinity.resources.skill_store_confirm_modified_title
import com.promenar.infinity.resources.skill_store_confirm_overwrite
import com.promenar.infinity.resources.skill_store_confirm_overwrite_message
import com.promenar.infinity.resources.skill_store_confirm_overwrite_title
import com.promenar.infinity.resources.skill_store_empty
import com.promenar.infinity.resources.skill_store_empty_updates
import com.promenar.infinity.resources.skill_store_event_installed
import com.promenar.infinity.resources.skill_store_event_installed_disabled
import com.promenar.infinity.resources.skill_store_event_source_added
import com.promenar.infinity.resources.skill_store_event_uninstalled
import com.promenar.infinity.resources.skill_store_event_updated
import com.promenar.infinity.resources.skill_store_filter_all
import com.promenar.infinity.resources.skill_store_filter_installed
import com.promenar.infinity.resources.skill_store_filter_updates
import com.promenar.infinity.resources.skill_store_install
import com.promenar.infinity.resources.skill_store_installed
import com.promenar.infinity.resources.skill_store_official
import com.promenar.infinity.resources.skill_store_official_catalog
import com.promenar.infinity.resources.skill_store_refresh
import com.promenar.infinity.resources.skill_store_search
import com.promenar.infinity.resources.skill_store_source_failed
import com.promenar.infinity.resources.skill_store_sources
import com.promenar.infinity.resources.skill_store_tag_modified
import com.promenar.infinity.resources.skill_store_tag_name_taken
import com.promenar.infinity.resources.skill_store_tag_needs_app_update
import com.promenar.infinity.resources.skill_store_tag_scripts
import com.promenar.infinity.resources.skill_store_tag_sideload_only
import com.promenar.infinity.resources.skill_store_tag_third_party
import com.promenar.infinity.resources.skill_store_title
import com.promenar.infinity.resources.skill_store_update
import com.promenar.infinity.resources.skill_store_update_count
import com.promenar.infinity.ui.common.InfinityChip
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.bettboxListGroupItem
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.workspace.WorkspaceTagChip
import com.promenar.infinity.ui.workspace.WorkspaceTagTone
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 技能商店跨端入口：列表与单个技能的详情在同一页内切换（详情打开时返回键回到列表）。
 * 安装确认、卸载确认与操作结果提示都在这一层处理；内容函数无状态，供预览与截图测试使用。
 */
@Composable
fun SkillStoreScreen(
    viewModel: SkillStoreViewModel,
    onBack: () -> Unit,
    onOpenSources: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val event by viewModel.event.collectAsState()
    var openedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<Pair<String, ConfirmReason>?>(null) }
    val noticeController = LocalInfinityNoticeController.current
    val snackbarHost = remember { SnackbarHostState() }
    var snackbarType by remember { mutableStateOf(SnackbarType.SUCCESS) }

    // 事件消费后键变为 null 会取消本次效果，提示条因此放在独立作用域里显示。
    val snackbarScope = rememberCoroutineScope()
    LaunchedEffect(event, noticeController) {
        val current = event ?: return@LaunchedEffect
        viewModel.consumeEvent()
        val message = when (current) {
            is SkillStoreEvent.NeedsConfirm -> {
                pendingConfirm = current.key to current.reason
                null
            }
            is SkillStoreEvent.Installed -> getString(
                if (current.enabled) Res.string.skill_store_event_installed else Res.string.skill_store_event_installed_disabled,
                current.name,
            )
            is SkillStoreEvent.Updated -> getString(Res.string.skill_store_event_updated, current.name)
            is SkillStoreEvent.Uninstalled -> getString(Res.string.skill_store_event_uninstalled, current.name)
            is SkillStoreEvent.SourceAdded -> getString(Res.string.skill_store_event_source_added)
            is SkillStoreEvent.Failed -> storeFailureMessage(current.failure, current.httpStatus)
        }
        if (message != null) {
            val isError = current is SkillStoreEvent.Failed
            if (noticeController != null) {
                noticeController.show(
                    severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                    message = message,
                    source = InfinityNoticeSource.SKILLS,
                )
            } else {
                snackbarType = if (isError) SnackbarType.ERROR else SnackbarType.SUCCESS
                snackbarScope.launch { snackbarHost.showSnackbar(message) }
            }
        }
    }

    // 列表滚动位置放在页面栈外，进出详情时列表页重新组合也保持原位。
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        val directory: @Composable () -> Unit = {
            SkillStoreListContent(
                state = state,
                listState = listState,
                actions = SkillStoreListActions(
                    onBack = onBack,
                    onRefresh = viewModel::refresh,
                    onOpenSources = onOpenSources,
                    onQueryChange = viewModel::setQuery,
                    onFilterChange = viewModel::setFilter,
                    onCategoryChange = viewModel::setCategory,
                    onOpen = { openedKey = it },
                    onInstall = { viewModel.install(it) },
                    onCancel = viewModel::cancel,
                ),
            )
        }
        val detail: @Composable (String) -> Unit = { opened ->
            val item by remember(opened) { viewModel.item(opened) }.collectAsState()
            val current = item
            if (current == null) {
                // 条目已从全部来源中消失（例如目录被移除）：回到列表。
                LaunchedEffect(opened) { if (openedKey == opened) openedKey = null }
            } else {
                SkillStoreDetailScreen(
                    item = current,
                    operation = state.operations[current.key],
                    onBack = { openedKey = null },
                    onInstall = { viewModel.install(current.key) },
                    onCancel = { viewModel.cancel(current.key) },
                    onUninstall = { viewModel.uninstall(current.key) },
                    loadSkillMarkdown = { viewModel.loadSkillMarkdown(current.key) },
                )
            }
        }
        if (LocalPlatformCapabilities.current.isDesktop) {
            // 只在用户选取后请求说明文件。退出期间保留上一项，避免正文提前清空。
            var last by remember { mutableStateOf(openedKey) }
            androidx.compose.runtime.SideEffect { if (openedKey != null) last = openedKey }
            SettingsObjectLayout(
                detailVisible = openedKey != null,
                allowSplit = openedKey != null,
                directory = { wide ->
                    CompositionLocalProvider(LocalSettingsObjectId provides openedKey.takeIf { wide }) { directory() }
                },
                detail = {
                    AnimatedContent(openedKey ?: last, transitionSpec = { InfinityMotion.fadeThrough() },
                        label = "商店详情") { key -> if (key != null) detail(key) }
                },
            )
        } else {
            InfinityPageStack(
                pages = listOfNotNull(openedKey),
                popped = openedKey?.let { emptyList() },
                onPop = { openedKey = null },
                modifier = Modifier.fillMaxSize(),
            ) { pages ->
                val opened = pages.lastOrNull()
                if (opened == null) directory() else detail(opened)
            }
        }
        if (noticeController == null) {
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            ) { data -> InfinitySnackbar(InfinitySnackbarData(data.visuals.message, snackbarType)) }
        }
    }

    val confirmTarget = pendingConfirm
    if (confirmTarget != null) {
        val (key, reason) = confirmTarget
        // 条目键形如“目录地址#技能名”；筛选可能把条目藏起，名称直接从键取。
        val name = key.substringAfterLast('#')
        val (title, message, confirm) = when (reason) {
            ConfirmReason.NAME_TAKEN -> Triple(
                stringResource(Res.string.skill_store_confirm_overwrite_title, name),
                stringResource(Res.string.skill_store_confirm_overwrite_message, name),
                stringResource(Res.string.skill_store_confirm_overwrite),
            )
            ConfirmReason.LOCAL_MODIFIED -> Triple(
                stringResource(Res.string.skill_store_confirm_modified_title, name),
                stringResource(Res.string.skill_store_confirm_modified_message, name),
                stringResource(Res.string.skill_store_update),
            )
        }
        InfinityConfirmDialog(
            title = title,
            message = message,
            confirmText = confirm,
            onConfirm = {
                pendingConfirm = null
                viewModel.install(key, confirmed = true)
            },
            onCancel = { pendingConfirm = null },
            isDestructive = true,
            confirmButtonModifier = Modifier.testTag("skill_store_confirm"),
        )
    }
}

/** 商店列表的全部回调，集中传给无状态内容函数。 */
class SkillStoreListActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onOpenSources: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onFilterChange: (StoreFilter) -> Unit,
    val onCategoryChange: (String?) -> Unit,
    val onOpen: (String) -> Unit,
    val onInstall: (String) -> Unit,
    val onCancel: (String) -> Unit,
)

/**
 * 商店列表：搜索框、单行筛选（“全部 / 已安装 / 可更新”分段加“分类”下拉）、读取失败的来源提示与技能列表。
 * 分类再多也只在下拉菜单里增长，筛选区始终一行。
 */
@Composable
fun SkillStoreListContent(state: SkillStoreUiState, actions: SkillStoreListActions, listState: LazyListState = rememberLazyListState()) {
    val animate = rememberAnimationsEnabled()
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.skill_store_title),
        onBack = actions.onBack,
        actions = {
            InfinityIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(Res.string.skill_store_refresh),
                onClick = actions.onRefresh,
                enabled = !state.refreshing,
                modifier = Modifier.testTag("skill_store_refresh"),
            )
            InfinityIconButton(
                icon = Icons.Rounded.Dns,
                contentDescription = stringResource(Res.string.skill_store_sources),
                onClick = actions.onOpenSources,
                modifier = Modifier.testTag("skill_store_sources"),
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("skill_store_list"),
            state = listState,
            contentPadding = contentPadding,
        ) {
            item(key = "search") {
                InfinitySearchBar(
                    value = state.query,
                    onValueChange = actions.onQueryChange,
                    placeholder = stringResource(Res.string.skill_store_search),
                    modifier = Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Small),
                )
            }
            item(key = "filters") {
                StoreFilterRow(
                    state = state,
                    onFilterChange = actions.onFilterChange,
                    onCategoryChange = actions.onCategoryChange,
                    modifier = Modifier.padding(bottom = InfinitySpacing.Medium),
                )
            }
            val failed = state.sources.filter { it.status is SourceStatus.Failed }
            itemsIndexed(failed, key = { _, source -> "failed:${source.url}" }) { _, source ->
                val status = source.status as SourceStatus.Failed
                InfinityStatusStrip(
                    kind = InfinityStatusKind.Warning,
                    message = stringResource(Res.string.skill_store_source_failed, sourceName(source)) +
                        " · " + storeFailureText(status.failure, status.httpStatus), // wrap-check: allow 单条警告句包含原因并由同一状态区播报
                    modifier = (if (animate) Modifier.animateItem() else Modifier)
                        .fillMaxWidth().padding(bottom = InfinitySpacing.Small),
                )
            }
            if (state.items.isEmpty()) {
                val kind = state.emptyPageKind()
                item(key = kind) {
                    SkillStorePageState(
                        kind = kind,
                        filter = state.filter,
                        actions = actions,
                        modifier = if (animate) Modifier.animateItem() else Modifier,
                    )
                }
            } else {
                itemsIndexed(state.items, key = { _, item -> item.key }) { index, item ->
                    StoreSkillRow(
                        item = item,
                        operation = state.operations[item.key],
                        onOpen = { actions.onOpen(item.key) },
                        onInstall = { actions.onInstall(item.key) },
                        onCancel = { actions.onCancel(item.key) },
                        modifier = (if (animate) Modifier.animateItem() else Modifier)
                            .bettboxListGroupItem(index, state.items.size),
                    )
                }
            }
            item(key = "bottom") { Box(Modifier.padding(bottom = InfinitySpacing.XXLarge)) }
        }
    }
}

/** 仅在没有可见条目时使用。保留每个来源的实际错误，缓存可用时仍按筛选条件反馈。 */
internal fun SkillStoreUiState.emptyPageKind(): PageStateKind {
    if (refreshing) return PageStateKind.Loading
    if (sources.isNotEmpty() && sources.all { it.status is SourceStatus.Failed && it.skillCount == 0 }) {
        val network = sources.all { (it.status as? SourceStatus.Failed)?.failure == StoreFailure.NETWORK }
        return if (network) PageStateKind.Offline else PageStateKind.Error
    }
    val filtered = query.isNotBlank() || categoryId != null || filter == StoreFilter.INSTALLED
    return if (filtered) PageStateKind.NoResults else PageStateKind.Empty
}

@Composable
private fun SkillStorePageState(
    kind: PageStateKind,
    filter: StoreFilter,
    actions: SkillStoreListActions,
    modifier: Modifier,
) {
    val label = when (kind) {
        PageStateKind.Loading -> stringResource(Res.string.skill_store_source_loading)
        PageStateKind.Offline -> stringResource(Res.string.skill_store_failure_network)
        PageStateKind.Error -> stringResource(Res.string.skill_store_source_failed, stringResource(Res.string.skill_store_sources))
        PageStateKind.NoResults -> stringResource(Res.string.common_search_no_results)
        PageStateKind.Empty -> stringResource(
            if (filter == StoreFilter.UPDATES) Res.string.skill_store_empty_updates else Res.string.skill_store_empty,
        )
    }
    val refresh: @Composable () -> Unit = {
        InfinityButton(
            text = stringResource(Res.string.skill_store_refresh),
            onClick = actions.onRefresh,
            icon = Icons.Rounded.Refresh,
            variant = InfinityButtonVariant.AccentSurface,
        )
    }
    val clear: @Composable () -> Unit = {
        InfinityButton(
            text = stringResource(Res.string.token_filter_clear),
            onClick = {
                actions.onQueryChange("")
                actions.onCategoryChange(null)
                actions.onFilterChange(StoreFilter.ALL)
            },
            variant = InfinityButtonVariant.AccentSurface,
        )
    }
    InfinityPageState(
        scene = PageStateScene.Skills,
        kind = kind,
        title = label,
        modifier = modifier,
        action = when (kind) {
            PageStateKind.Error, PageStateKind.Offline -> refresh
            PageStateKind.NoResults -> clear
            else -> null
        },
    )
}

/** 两行筛选：首行满宽分段滑块（全部 / 已安装 / 可更新），次行横向可滚分类芯片，避免 360dp 大字号下挤压截断。 */
@Composable
private fun StoreFilterRow(
    state: SkillStoreUiState,
    onFilterChange: (StoreFilter) -> Unit,
    onCategoryChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(StoreFilter.ALL, stringResource(Res.string.skill_store_filter_all), tag = "skill_store_filter_all"),
                InfinitySegment(
                    StoreFilter.INSTALLED,
                    stringResource(Res.string.skill_store_filter_installed),
                    tag = "skill_store_filter_installed",
                    count = state.installedCount.takeIf { it > 0 },
                ),
                InfinitySegment(
                    StoreFilter.UPDATES,
                    stringResource(Res.string.skill_store_filter_updates),
                    tag = "skill_store_filter_updates",
                    count = state.updateCount.takeIf { it > 0 },
                ),
            ),
            selected = state.filter,
            onSelect = onFilterChange,
            fillWidth = true,
            compact = true,
        )
        if (state.categories.isNotEmpty()) {
            InfinityTagScrollRow(
                modifier = Modifier.sequenceFilterSurface(),
                contentPadding = PaddingValues(horizontal = InfinitySpacing.Small),
            ) {
                InfinityChip(
                    label = stringResource(Res.string.skill_store_category_all),
                    onClick = { onCategoryChange(null) },
                    selected = state.categoryId == null,
                    modifier = Modifier.testTag("skill_store_category"),
                )
                FilterActionDivider()
                state.categories.forEach { category ->
                    InfinityChip(
                        label = category.title,
                        onClick = { onCategoryChange(if (state.categoryId == category.id) null else category.id) },
                        selected = state.categoryId == category.id,
                        modifier = Modifier.testTag("skill_store_category:${category.id}"),
                    )
                }
            }
        }
    }
}

/**
 * 一个技能：标题、一行简介、一行来源与标签（单行，放不下横向滚动），行尾是安装、更新、进度或“已安装”。
 */
@Composable
private fun StoreSkillRow(
    item: StoreSkillItem,
    operation: StoreOperation?,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entry = item.entry
    InfinitySettingsItem(
        title = entry.title,
        onClick = onOpen,
        modifier = modifier.settingsObjectMark(item.key).testTag("skill_store_row:${entry.name}"),
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (entry.summary.isNotBlank()) {
                    Text(
                        entry.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StoreMetaRow(item)
            }
        },
        trailingContent = { StoreRowAction(item, operation, onInstall, onCancel) },
    )
}

/** 来源、版本与大小，后接需要用户留意的标签；整行单行，放不下时横向滚动。 */
@Composable
private fun StoreMetaRow(item: StoreSkillItem) {
    val entry = item.entry
    val source = if (item.source.official) stringResource(Res.string.skill_store_official) else item.source.host
    InfinityTagScrollRow {
        Text(
            listOf(source, entry.version, storeSizeText(entry.size)).joinToString(" · "), // wrap-check: allow 技能来源标签固定单行横滑
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        storeTags(item).forEach { (label, tone) -> WorkspaceTagChip(label = label, tone = tone) }
    }
}

/** 列表与详情共用的标签：含脚本与需更新应用为提醒色，其余为中性色。 */
@Composable
internal fun storeTags(item: StoreSkillItem): List<Pair<String, WorkspaceTagTone>> = buildList {
    if (item.entry.hasScripts) add(stringResource(Res.string.skill_store_tag_scripts) to WorkspaceTagTone.CAUTION)
    if (!LocalPlatformCapabilities.current.isDesktop && SkillChannel.PLAY !in item.entry.channels) {
        add(stringResource(Res.string.skill_store_tag_sideload_only) to WorkspaceTagTone.NEUTRAL)
    }
    if (!item.source.official) add(stringResource(Res.string.skill_store_tag_third_party) to WorkspaceTagTone.NEUTRAL)
    if (item.installState == StoreInstallState.NameTaken) add(stringResource(Res.string.skill_store_tag_name_taken) to WorkspaceTagTone.NEUTRAL)
    if (item.localModified) add(stringResource(Res.string.skill_store_tag_modified) to WorkspaceTagTone.NEUTRAL)
    if (item.requiresAppUpdate) add(stringResource(Res.string.skill_store_tag_needs_app_update) to WorkspaceTagTone.CAUTION)
}

@Composable
private fun StoreRowAction(item: StoreSkillItem, operation: StoreOperation?, onInstall: () -> Unit, onCancel: () -> Unit) {
    when {
        operation != null -> StoreProgress(operation, onCancel)
        item.requiresAppUpdate -> Unit
        else -> when (item.installState) {
            is StoreInstallState.UpdateAvailable -> InfinityPillButton(
                text = stringResource(Res.string.skill_store_update),
                onClick = onInstall,
                tone = InfinityPillTone.PRIMARY,
                compact = true,
                modifier = Modifier.testTag("skill_store_update:${item.entry.name}"),
            )
            is StoreInstallState.Installed -> Text(
                stringResource(Res.string.skill_store_installed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            StoreInstallState.NotInstalled, StoreInstallState.NameTaken -> InfinityPillButton(
                text = stringResource(Res.string.skill_store_install),
                onClick = onInstall,
                compact = true,
                modifier = Modifier.testTag("skill_store_install:${item.entry.name}"),
            )
        }
    }
}

/** 下载显示确定进度，安装显示不定进度；点按圆环取消下载。 */
@Composable
internal fun StoreProgress(operation: StoreOperation, onCancel: () -> Unit) {
    val cancel = stringResource(Res.string.common_btn_cancel)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(InfinitySpacing.MinimumTouchTarget)
            .clickable(enabled = operation is StoreOperation.Downloading, onClick = onCancel)
            .semantics { contentDescription = cancel },
    ) {
        when (operation) {
            is StoreOperation.Downloading -> {
                val progress = if (operation.totalBytes > 0) {
                    (operation.downloadedBytes.toFloat() / operation.totalBytes).coerceIn(0f, 1f)
                } else 0f
                InfinityCircularProgressIndicator(progress = { progress }, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            StoreOperation.Installing -> InfinityCircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
        }
    }
}

@Composable
internal fun sourceName(source: SkillStoreSource): String =
    if (source.official) stringResource(Res.string.skill_store_official_catalog) else source.title ?: source.host

/** 设置“技能包”页顶部的商店入口；有可更新技能时行尾显示数量。 */
@Composable
fun SkillStoreEntryRow(updateCount: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    InfinitySettingsItem(
        icon = Icons.Rounded.Storefront,
        title = stringResource(Res.string.skill_store_title),
        onClick = onOpen,
        showChevron = updateCount == 0,
        modifier = modifier.testTag("skill_store_entry"),
        trailingContent = if (updateCount > 0) {
            {
                WorkspaceTagChip(
                    label = pluralStringResource(Res.plurals.skill_store_update_count, updateCount, updateCount),
                    tone = WorkspaceTagTone.NEUTRAL,
                )
            }
        } else null,
    )
}
