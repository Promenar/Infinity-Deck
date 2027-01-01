package com.promenar.infinity.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.semantics.selected
import com.promenar.infinity.resources.settings_tab_provider
import com.promenar.infinity.ui.common.FloatingList
import com.promenar.infinity.ui.common.floatingSelection
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.local.ProviderConnectionOutcome
import com.promenar.infinity.data.local.ProviderStatus
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.UnsupportedProviderListItem
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_edit
import com.promenar.infinity.resources.common_search_no_results
import com.promenar.infinity.resources.provider_cloud_section_title
import com.promenar.infinity.resources.provider_list_add_short
import com.promenar.infinity.resources.provider_list_empty_title
import com.promenar.infinity.resources.provider_list_enabled_models_count
import com.promenar.infinity.resources.provider_list_missing_key_tag
import com.promenar.infinity.resources.provider_list_providers_count
import com.promenar.infinity.resources.provider_list_proxy_tag
import com.promenar.infinity.resources.provider_list_short_count
import com.promenar.infinity.resources.provider_list_short_enabled
import com.promenar.infinity.resources.provider_list_tailnet_tag
import com.promenar.infinity.resources.provider_list_unsupported_hint
import com.promenar.infinity.resources.provider_local_enabled_count
import com.promenar.infinity.resources.provider_local_entry_title
import com.promenar.infinity.resources.provider_local_installed_count
import com.promenar.infinity.resources.provider_local_section_title
import com.promenar.infinity.resources.settings_add_provider
import com.promenar.infinity.resources.settings_btn_delete
import com.promenar.infinity.resources.settings_delete_provider_message
import com.promenar.infinity.resources.settings_delete_provider_title
import com.promenar.infinity.resources.settings_manage_models
import com.promenar.infinity.resources.settings_provider_api_key_configured
import com.promenar.infinity.resources.settings_provider_api_key_not_configured
import com.promenar.infinity.resources.settings_provider_credentials_not_required
import com.promenar.infinity.resources.settings_provider_management
import com.promenar.infinity.resources.settings_provider_protocol_unsupported
import com.promenar.infinity.resources.settings_provider_state_disabled
import com.promenar.infinity.resources.settings_provider_state_enabled
import com.promenar.infinity.resources.settings_provider_status_summary
import com.promenar.infinity.resources.settings_provider_vertex_credentials_configured
import com.promenar.infinity.resources.settings_provider_vertex_credentials_not_configured
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.resources.shared_btn_edit
import com.promenar.infinity.ui.common.InfinityPageState
import com.promenar.infinity.ui.common.PageStateKind
import com.promenar.infinity.ui.common.PageStateScene
import com.promenar.infinity.resources.fm_search_clear
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPageSearch
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySequenceBody
import com.promenar.infinity.ui.common.InfinitySequenceHeader
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalCompactSequence
import com.promenar.infinity.ui.common.LocalSettingsSectionAnchor
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.ModelBrandResolver
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.brandAccentColor
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.providerDisplayName
import com.promenar.infinity.ui.common.sequenceRailWidth
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

/** 跨端提供商列表主入口：直接绑定 [ProviderSettingsViewModel]，供桌面端与独立宿主复用。 */
@Composable
fun ProviderListScreen(
    viewModel: ProviderSettingsViewModel,
    onNavigateBack: () -> Unit,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit,
    onProviderModels: (String) -> Unit,
    tailnetProviderIds: Set<String> = emptySet(),
    localEntry: ProviderLocalEntryState? = null,
    onOpenLocalModels: () -> Unit = {},
) {
    val providers by viewModel.providers.collectAsState()
    val unsupportedProviders by viewModel.unsupportedProviders.collectAsState()
    val models by viewModel.providerModels.collectAsState()
    val statuses by viewModel.providerStatuses.collectAsState()

    ProviderListScreenHost(
        providers = providers,
        unsupportedProviders = unsupportedProviders,
        models = models,
        statuses = statuses,
        tailnetProviderIds = tailnetProviderIds,
        onNavigateBack = onNavigateBack,
        onAddProvider = onAddProvider,
        onEditProvider = onEditProvider,
        onProviderModels = onProviderModels,
        onDeleteProvider = viewModel::deleteProvider,
        localEntry = localEntry,
        onOpenLocalModels = onOpenLocalModels,
    )
}

@Composable
internal fun ProviderListScreenHost(
    providers: List<ProviderListItem>,
    unsupportedProviders: List<UnsupportedProviderListItem>,
    models: List<ModelInfo>,
    statuses: Map<String, ProviderStatus>,
    tailnetProviderIds: Set<String>,
    onNavigateBack: () -> Unit,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit,
    onProviderModels: (String) -> Unit,
    onDeleteProvider: (String) -> Unit,
    localEntry: ProviderLocalEntryState? = null,
    onOpenLocalModels: () -> Unit = {},
) {
    var showDeleteDialog by remember { mutableStateOf<String?>(null) }

    val modelCounts = remember(models) { providerModelCounts(models) }
    val state = remember(providers, unsupportedProviders, modelCounts, statuses, tailnetProviderIds, localEntry) {
        ProviderListScreenState(
            providers = providers,
            unsupportedProviders = unsupportedProviders,
            modelCounts = modelCounts,
            statuses = statuses,
            tailnetProviderIds = tailnetProviderIds,
            localEntry = localEntry,
        )
    }

    val actions = remember(onNavigateBack, onAddProvider, onEditProvider, onProviderModels, onOpenLocalModels) {
        ProviderListScreenActions(
            onNavigateBack = onNavigateBack,
            onAddProvider = onAddProvider,
            onEditProvider = onEditProvider,
            onProviderModels = onProviderModels,
            onRequestDeleteProvider = { id -> showDeleteDialog = id },
            onOpenLocalModels = onOpenLocalModels,
        )
    }

    ProviderListScreenContent(
        state = state,
        actions = actions,
    )

    if (showDeleteDialog != null) {
        InfinityConfirmDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = stringResource(Res.string.settings_delete_provider_title),
            message = stringResource(Res.string.settings_delete_provider_message),
            confirmText = stringResource(Res.string.settings_btn_delete),
            isDestructive = true,
            onConfirm = {
                showDeleteDialog?.let(onDeleteProvider)
                showDeleteDialog = null
            },
            onCancel = { showDeleteDialog = null },
        )
    }
}

data class ProviderLocalEntryState(
    val installedCount: Int = 0,
    val enabledCount: Int = 0,
    val engineLabel: String = "llama.cpp",
)

/** 仅同屏目录提供选择上下文，窄窗和独立目录保留逐级进入的语义。 */
internal data class ProviderDirectorySelection(val providerId: String? = null, val local: Boolean = false)

internal val LocalProviderDirectorySelection = compositionLocalOf<ProviderDirectorySelection?> { null }

@Composable
private fun Modifier.providerSelection(id: String? = null): Modifier {
    val active = LocalProviderDirectorySelection.current ?: return this
    val chosen = if (id == null) active.local else id == active.providerId
    return floatingSelection(chosen).semantics { selected = chosen }
}

internal data class ProviderListScreenState(
    val providers: List<ProviderListItem> = emptyList(),
    val unsupportedProviders: List<UnsupportedProviderListItem> = emptyList(),
    /** 按 providerId 统计的模型数；缺省视为 0 / 0。 */
    val modelCounts: Map<String, ProviderModelCount> = emptyMap(),
    /** 最近一次连接测试与模型同步记录。 */
    val statuses: Map<String, ProviderStatus> = emptyMap(),
    /** 地址指向 Tailscale 内网的提供商。 */
    val tailnetProviderIds: Set<String> = emptySet(),
    /** 本机支持并开启端侧推理时展示的内置不可删除入口；关闭或不支持时为 null。 */
    val localEntry: ProviderLocalEntryState? = null,
)

internal data class ProviderListScreenActions(
    val onNavigateBack: () -> Unit = {},
    val onAddProvider: () -> Unit = {},
    val onEditProvider: (String) -> Unit = {},
    val onProviderModels: (String) -> Unit = {},
    val onRequestDeleteProvider: (String) -> Unit = {},
    val onOpenLocalModels: () -> Unit = {},
)

@Composable
internal fun ProviderListScreenContent(
    state: ProviderListScreenState,
    actions: ProviderListScreenActions,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val inDirectory = LocalProviderDirectorySelection.current != null
    val keyword = query.trim()
    val list = rememberLazyListState()
    val animate = rememberAnimationsEnabled()
    val localTitle = stringResource(Res.string.provider_local_entry_title)
    val local = state.localEntry?.takeIf { entry ->
        localTitle.contains(keyword, true) || entry.engineLabel.contains(keyword, true)
    }
    val providers = if (keyword.isEmpty()) state.providers else state.providers.filter { provider ->
        provider.matchesProviderQuery(keyword, providerDisplayName(provider.name, provider.protocolType))
    }
    val unsupported = if (keyword.isEmpty()) state.unsupportedProviders else state.unsupportedProviders.filter { provider ->
        providerDisplayName(provider.name, null).contains(keyword, ignoreCase = true) ||
            provider.rawProtocolId.contains(keyword, ignoreCase = true)
    }
    val total = providerListSummary(providers, unsupported.size).total
    val enabled = providers.sumOf { state.modelCounts[it.id]?.enabled ?: 0 }
    InfinitySettingsPageLayout(
        title = stringResource(if (inDirectory) Res.string.settings_tab_provider else Res.string.settings_provider_management),
        onBack = actions.onNavigateBack,
        modifier = Modifier.testTag(UiTags.SETTINGS_PROVIDER_LIST),
        search = InfinityPageSearch(
            query = query,
            active = searching,
            onQueryChange = {
                if (it != query) list.requestScrollToItem(0)
                query = it
            },
            onActiveChange = { searching = it },
            fieldTag = "settings-provider-search",
        ),
        actions = {
            val addProviderDesc = stringResource(Res.string.settings_add_provider)
            if (LocalDensity.current.fontScale > 1.12f) {
                InfinityIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = addProviderDesc,
                    onClick = actions.onAddProvider,
                    modifier = Modifier.padding(end = 8.dp).testTag(UiTags.SETTINGS_ADD_PROVIDER),
                    variant = InfinityIconButtonVariant.Surface,
                )
            } else InfinityButton(
                text = stringResource(Res.string.provider_list_add_short),
                onClick = actions.onAddProvider,
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .semantics { contentDescription = addProviderDesc }
                    .testTag(UiTags.SETTINGS_ADD_PROVIDER),
            )
        },
    ) { contentPadding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val scale = LocalDensity.current.fontScale
            val layoutDirection = LocalLayoutDirection.current
            val anchor = LocalSettingsSectionAnchor.current
            val compact = maxWidth < 480.dp || scale > 1.1f
            val compactHeightEmptyState = maxHeight < 480.dp
            val bodyWidth = (
                maxWidth -
                    contentPadding.calculateStartPadding(layoutDirection) -
                    contentPadding.calculateEndPadding(layoutDirection)
                ).coerceAtLeast(0.dp)
            val density = LocalDensity.current
            val rail = sequenceRailWidth(bodyWidth, scale, desktopDetail = anchor != null)
            val railPx = with(density) { rail.roundToPx() }
            val compactSeq = bodyWidth - rail < 440.dp * scale.coerceAtLeast(1f)
            val firstCloudKey = remember(providers, unsupported) {
                providers.firstOrNull()?.let { "provider:${it.id}" }
                    ?: unsupported.firstOrNull()?.let { "unsupported:${it.id}" }
            }
            // 窄屏与宽屏均采用条目级惰性虚拟化：宽屏以等宽左侧轨与顶部细线保持侧栏视觉排布并支持任意数量提供商按需挂载。
            val directory: @Composable () -> Unit = {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = list,
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                    ) {
                        if (local != null) item("provider-local-section") {
                            InfinitySettingsSection(
                                ordinal = 1,
                                title = stringResource(Res.string.provider_local_section_title),
                                modifier = if (animate) Modifier.animateItem() else Modifier,
                            ) {
                                LocalInferenceProviderCard(local, actions.onOpenLocalModels)
                            }
                        }
                        if (total > 0) {
                            if (rail > 0.dp) {
                                item(key = "provider-group-rule", contentType = "section_rule") {
                                    val colors = MaterialTheme.colorScheme
                                    val opacity = if (colors.surface.luminance() < .43f) .82f else .88f
                                    HorizontalDivider(
                                        thickness = .8.dp,
                                        color = colors.outlineVariant.copy(alpha = opacity),
                                    )
                                }
                            } else {
                                item(key = "provider-group-header", contentType = "section_header") {
                                    InfinitySequenceHeader(
                                        ordinal = if (local == null) 1 else 2,
                                        title = stringResource(Res.string.provider_cloud_section_title),
                                        headerActions = {
                                            InfinityMetaLine(
                                                segments = listOf(
                                                    stringResource(
                                                        if (compact) Res.string.provider_list_short_count else Res.string.provider_list_providers_count,
                                                        total,
                                                    ),
                                                    stringResource(
                                                        if (compact) Res.string.provider_list_short_enabled else Res.string.provider_list_enabled_models_count,
                                                        enabled,
                                                    ),
                                                ),
                                                modifier = Modifier.widthIn(max = 184.dp).padding(top = 2.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        modifier = Modifier.testTag(UiTags.PROVIDER_LIST_SUMMARY).then(
                                            if (animate) Modifier.animateItem().animateContentSize(
                                                tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                                            ) else Modifier,
                                        ),
                                    )
                                }
                            }
                            itemsIndexed(
                                items = providers,
                                key = { _, provider -> "provider:${provider.id}" },
                                contentType = { _, _ -> "provider" },
                            ) { index, provider ->
                                CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                    InfinitySequenceBody(
                                        modifier = Modifier
                                            .then(if (rail > 0.dp) Modifier.padding(start = rail) else Modifier)
                                            .then(if (animate) Modifier.animateItem() else Modifier),
                                    ) {
                                        if (index > 0) InfinityGroupDivider(startInset = ProviderDividerInset)
                                        ProviderCard(
                                            provider = provider,
                                            counts = state.modelCounts[provider.id] ?: ProviderModelCount(0, 0),
                                            status = state.statuses[provider.id],
                                            onTailnet = provider.id in state.tailnetProviderIds,
                                            onClick = { actions.onProviderModels(provider.id) },
                                            onEdit = { actions.onEditProvider(provider.id) },
                                            onDelete = { actions.onRequestDeleteProvider(provider.id) },
                                        )
                                    }
                                }
                            }
                            itemsIndexed(
                                items = unsupported,
                                key = { _, provider -> "unsupported:${provider.id}" },
                                contentType = { _, _ -> "unsupported_provider" },
                            ) { index, provider ->
                                CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                    InfinitySequenceBody(
                                        modifier = Modifier
                                            .then(if (rail > 0.dp) Modifier.padding(start = rail) else Modifier)
                                            .then(if (animate) Modifier.animateItem() else Modifier),
                                    ) {
                                        if (providers.isNotEmpty() || index > 0) {
                                            InfinityGroupDivider(startInset = ProviderDividerInset)
                                        }
                                        UnsupportedProviderCard(
                                            provider = provider,
                                            onEdit = { actions.onEditProvider(provider.id) },
                                            onDelete = { actions.onRequestDeleteProvider(provider.id) },
                                        )
                                    }
                                }
                            }
                            item(key = "provider-group-gap", contentType = "section_gap") {
                                Spacer(Modifier.height(InfinitySpacing.SequenceGap))
                            }
                        } else if (keyword.isEmpty()) item("provider-empty") {
                            Box(if (animate) Modifier.animateItem() else Modifier) {
                                ProviderEmptyState(compactHeightEmptyState, actions.onAddProvider)
                            }
                        } else if (local == null) item("provider-no-results") {
                            InfinityPageState(
                                scene = PageStateScene.Providers,
                                kind = PageStateKind.NoResults,
                                title = stringResource(Res.string.common_search_no_results),
                                compact = compactHeightEmptyState,
                                modifier = if (animate) Modifier.animateItem() else Modifier,
                            ) {
                                InfinityButton(
                                    text = stringResource(Res.string.fm_search_clear),
                                    onClick = { query = "" },
                                    variant = InfinityButtonVariant.AccentSurface,
                                )
                            }
                        }
                    }
                    if (rail > 0.dp && total > 0) {
                        val scheme = MaterialTheme.colorScheme
                        val cloudOrdinal = if (local == null) 1 else 2
                        val cloudTitle = stringResource(Res.string.provider_cloud_section_title)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = contentPadding.calculateStartPadding(layoutDirection),
                                    end = contentPadding.calculateEndPadding(layoutDirection),
                                )
                                .clipToBounds(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .layout { measurable, constraints ->
                                        val railWidth = railPx.coerceAtMost(constraints.maxWidth)
                                        val railPlaceable = measurable.measure(
                                            constraints.copy(minWidth = railWidth, maxWidth = railWidth, minHeight = 0),
                                        )
                                        layout(constraints.maxWidth, constraints.maxHeight) {
                                            val layoutInfo = list.layoutInfo
                                            val visible = layoutInfo.visibleItemsInfo
                                            val topPad = layoutInfo.beforeContentPadding
                                            val ruleItem = visible.firstOrNull { it.key == "provider-group-rule" }
                                            val firstCloudItem = firstCloudKey?.let { key -> visible.firstOrNull { it.key == key } }
                                            val lastCloudItem = visible.lastOrNull {
                                                val key = it.key as? String
                                                key != null && (key.startsWith("provider:") || key.startsWith("unsupported:"))
                                            }
                                            if (ruleItem == null && lastCloudItem == null) return@layout
                                            val naturalTopY = when {
                                                ruleItem != null -> topPad + ruleItem.offset + ruleItem.size
                                                firstCloudItem != null -> topPad + firstCloudItem.offset
                                                else -> null
                                            }
                                            val y = if (anchor != null) {
                                                val pinned = if (naturalTopY != null) maxOf(naturalTopY, topPad) else topPad
                                                val maxY = lastCloudItem?.let { topPad + it.offset + it.size - railPlaceable.height }
                                                if (maxY != null && (naturalTopY == null || maxY >= naturalTopY)) {
                                                    minOf(pinned, maxY)
                                                } else {
                                                    pinned
                                                }
                                            } else {
                                                naturalTopY ?: return@layout
                                            }
                                            railPlaceable.placeRelative(0, y)
                                        }
                                    }
                                    .padding(top = 15.dp, end = 6.dp)
                                    .testTag(UiTags.PROVIDER_LIST_SUMMARY),
                            ) {
                                Text(
                                    text = cloudOrdinal.toString().padStart(2, '0'),
                                    color = scheme.primary,
                                    fontFamily = InfinityMonospace,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = cloudTitle,
                                    modifier = Modifier.semantics { heading() },
                                    color = scheme.onSurface,
                                    fontSize = 16.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                InfinityMetaLine(
                                    segments = listOf(
                                        stringResource(
                                            if (compact) Res.string.provider_list_short_count else Res.string.provider_list_providers_count,
                                            total,
                                        ),
                                        stringResource(
                                            if (compact) Res.string.provider_list_short_enabled else Res.string.provider_list_enabled_models_count,
                                            enabled,
                                        ),
                                    ),
                                    modifier = Modifier.widthIn(max = 184.dp).padding(top = 2.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (inDirectory) FloatingList(content = directory) else directory()
        }
    }
}

private val ProviderAvatarSize = 42.dp
private val ProviderDividerInset = 14.dp + ProviderAvatarSize + 12.dp

/** 内置端侧本地推理入口（不可删除），点击直达本地模型库。 */
@Composable
private fun LocalInferenceProviderCard(
    entry: ProviderLocalEntryState,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(Res.string.provider_local_entry_title)
    ProviderRowFrame(
        modifier = Modifier.providerSelection().testTag("settings_provider_local_entry"),
        onClick = onClick,
        onClickLabel = title,
        leading = {
            ModelBrandTile(
                modelId = "local",
                brandOverride = "local",
                size = ProviderAvatarSize,
                shape = RoundedCornerShape(12.dp),
                withHairlineBorder = true,
            )
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (entry.enabledCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = scheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = entry.enabledCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                if (LocalProviderDirectorySelection.current == null) Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        InfinityMetaLine(
            segments = listOf(
                entry.engineLabel,
                stringResource(Res.string.provider_local_installed_count, entry.installedCount),
                stringResource(Res.string.provider_local_enabled_count, entry.enabledCount),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 协议不受支持：整行减淡，标签提示，点按进入编辑选择受支持的协议；⋮ 只有删除。 */
@Composable
private fun UnsupportedProviderCard(
    provider: UnsupportedProviderListItem,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var menuExpanded by remember(provider.id) { mutableStateOf(false) }
    val unsupportedDescription = stringResource(Res.string.settings_provider_protocol_unsupported)
    val providerName = providerDisplayName(provider.name, protocol = null)
    val deleteDescription = stringResource(Res.string.shared_btn_delete)
    ProviderRowFrame(
        modifier = Modifier
            .infinityMenuHost(menuExpanded)
            .providerSelection(provider.id)
            .testTag(UiTags.settingsProviderCard(provider.id))
            .semantics { stateDescription = unsupportedDescription },
        onClick = onEdit,
        onClickLabel = stringResource(Res.string.common_cd_edit),
        leading = { Box(Modifier.alpha(0.55f)) { ProviderAvatar(providerName, baseUrl = null) } },
        trailing = {
            if (onDelete == null) {
                InfinityIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(Res.string.common_cd_edit),
                    onClick = onEdit,
                    variant = InfinityIconButtonVariant.Ghost,
                    modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                )
            } else Box {
                InfinityIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "$providerName: $deleteDescription",
                    onClick = { menuExpanded = true },
                    variant = InfinityIconButtonVariant.Ghost,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .testTag(UiTags.settingsProviderActions(provider.id))
                        .size(InfinitySpacing.MinimumTouchTarget),
                )
                InfinityDropdownMenu(
                    expanded = menuExpanded,
                    alignToAnchorEnd = true,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        text = { Text(deleteDescription) },
                        destructive = true,
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        modifier = Modifier
                            .testTag("${UiTags.settingsProviderActions(provider.id)}:delete")
                            .semantics { role = Role.Button },
                    )
                }
            }
        },
    ) {
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            Text(
                providerName,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            ProviderStateChip(unsupportedDescription, warning = true)
            Spacer(Modifier.width(6.dp))
            InfinityMetaLine(
                segments = listOf(provider.rawProtocolId, stringResource(Res.string.provider_list_unsupported_hint)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProviderEmptyState(compactHeight: Boolean, onAdd: () -> Unit) {
    InfinityPageState(
        scene = PageStateScene.Providers,
        kind = PageStateKind.Empty,
        title = stringResource(Res.string.provider_list_empty_title),
        compact = compactHeight,
        modifier = Modifier.testTag(UiTags.PROVIDER_LIST_EMPTY),
    ) {
        InfinityButton(
            text = stringResource(Res.string.settings_add_provider),
            onClick = onAdd,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Standard,
            icon = Icons.Rounded.Add,
            modifier = Modifier
                .padding(horizontal = InfinitySpacing.XLarge)
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .testTag(UiTags.PROVIDER_LIST_EMPTY_ADD),
        )
    }
}

/**
 * 名称行保留内网和代理标记。异常信息排在协议和主机名前，窄屏可横滑查看完整内容。
 * 右侧展示等宽已启用/总模型数胶囊、右箭头与动作菜单。
 */
@Composable
private fun ProviderCard(
    provider: ProviderListItem,
    counts: ProviderModelCount,
    status: ProviderStatus?,
    onTailnet: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val crowded = LocalCompactSequence.current
    val enlarged = crowded && LocalDensity.current.fontScale > 1.1f
    val providerName = providerDisplayName(provider.name, provider.protocolType)
    var menuExpanded by remember(provider.id) { mutableStateOf(false) }
    val manageDescription = stringResource(Res.string.settings_manage_models)
    val editDescription = stringResource(Res.string.shared_btn_edit)
    val deleteDescription = stringResource(Res.string.shared_btn_delete)
    val actionsDescription = if (onDelete == null) {
        "$providerName: $editDescription"
    } else {
        "$providerName: $editDescription / $deleteDescription"
    }
    val enabledStatus = stringResource(
        if (provider.enabled) Res.string.settings_provider_state_enabled else Res.string.settings_provider_state_disabled,
    )
    val credentialStatus = providerCredentialStatus(provider)
    val connection = status?.lastConnection
    val probeLabel = connection?.outcomeLabel()
    val providerStateDescription = stringResource(
        Res.string.settings_provider_status_summary,
        enabledStatus,
        credentialStatus,
    ) + probeLabel?.let { ", $it" }.orEmpty()
    val protocolShort = remember(provider.protocolType) { providerShortProtocolTag(provider.protocolType) }
    val host = remember(provider.baseUrl) { providerHostLabel(provider.baseUrl) }
    val missingCredential = providerCredentialMissing(provider)
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val viaProxy = com.promenar.infinity.platform.LocalPlatformCapabilities.current.supportsBuiltInProxy && provider.useBuiltInProxy
    val routeBadge: @Composable () -> Unit = {
        ProviderMicroBadge(
            label = stringResource(if (onTailnet) Res.string.provider_list_tailnet_tag else Res.string.provider_list_proxy_tag),
            containerColor = if (onTailnet) scheme.secondaryContainer else scheme.primaryContainer.copy(alpha = .7f),
            contentColor = if (onTailnet) scheme.onSecondaryContainer else scheme.onPrimaryContainer,
            icon = if (onTailnet) Icons.Rounded.Lan else Icons.Rounded.Shield,
        )
    }
    ProviderRowFrame(
        modifier = Modifier
            .infinityMenuHost(menuExpanded)
            .providerSelection(provider.id)
            .testTag(UiTags.settingsProviderCard(provider.id))
            .semantics { stateDescription = providerStateDescription },
        onClick = onClick,
        onClickLabel = manageDescription,
        leading = {
            Box(Modifier.alpha(if (provider.enabled) 1f else 0.55f)) {
                ProviderAvatar(
                    name = providerName,
                    baseUrl = provider.baseUrl,
                    onTailnet = onTailnet,
                )
            }
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val countActive = counts.enabled > 0
                Surface(
                    shape = CircleShape,
                    color = if (countActive) {
                        scheme.primaryContainer.copy(alpha = 0.72f)
                    } else {
                        scheme.surfaceContainerHighest.copy(alpha = 0.75f)
                    },
                ) {
                    Text(
                        text = "${counts.enabled}/${counts.total}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InfinityMonospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (enlarged) 10.5.sp else 11.5.sp,
                        ),
                        color = if (countActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = if(enlarged) 4.dp else 8.dp, vertical = 3.dp),
                    )
                }
                if (!crowded && LocalProviderDirectorySelection.current == null) Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp),
                )
                Box {
                    InfinityIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = actionsDescription,
                        onClick = { menuExpanded = true },
                        variant = InfinityIconButtonVariant.Ghost,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier
                            .testTag(UiTags.settingsProviderActions(provider.id))
                            .size(InfinitySpacing.MinimumTouchTarget),
                    )
                    InfinityDropdownMenu(
                        expanded = menuExpanded,
                        alignToAnchorEnd = true,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            text = { Text(editDescription) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                            modifier = Modifier
                                .testTag("${UiTags.settingsProviderActions(provider.id)}:edit")
                                .semantics { role = Role.Button },
                        )
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ListAlt, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            text = { Text(manageDescription) },
                            onClick = {
                                menuExpanded = false
                                onClick()
                            },
                            modifier = Modifier
                                .testTag("${UiTags.settingsProviderActions(provider.id)}:models")
                                .semantics { role = Role.Button },
                        )
                        if (onDelete != null) {
                            InfinityMenuDivider()
                            InfinityMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text(deleteDescription) },
                                destructive = true,
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                                modifier = Modifier
                                    .testTag("${UiTags.settingsProviderActions(provider.id)}:delete")
                                    .semantics { role = Role.Button },
                            )
                        }
                    }
                }
            }
        },
    ) {
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            Text(
                providerName,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = if (enlarged) 14.sp else 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (provider.enabled) scheme.onSurface else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            if (!enlarged && (onTailnet || viaProxy)) {
                Spacer(Modifier.width(6.dp))
                routeBadge()
            }
        }
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            val issue = when {
                !provider.enabled -> enabledStatus
                missingCredential -> stringResource(Res.string.provider_list_missing_key_tag)
                connection?.outcome != ProviderConnectionOutcome.SUCCESS -> probeLabel
                else -> null
            }
            if (issue != null) {
                val warning = provider.enabled &&
                    (missingCredential || connection?.outcome == ProviderConnectionOutcome.FAILED)
                ProviderMicroBadge(
                    label = issue,
                    containerColor = if (warning) domain.warningContainer else scheme.surfaceContainerHighest,
                    contentColor = if (warning) domain.onWarningContainer else scheme.onSurfaceVariant,
                    icon = if (warning) Icons.Rounded.WarningAmber else null,
                )
                Spacer(Modifier.width(5.dp))
            }
            if (enlarged && (onTailnet || viaProxy)) {
                routeBadge()
                Spacer(Modifier.width(5.dp))
            }
            if (!crowded || host.isEmpty()) Text(
                text = protocolShort,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(InfinityShapeTokens.XSmall)
                    .background(scheme.surfaceContainerHighest.copy(alpha = 0.75f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
            if (host.isNotEmpty()) {
                if (!crowded) Spacer(Modifier.width(5.dp))
                Text(
                    text = host,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 提供商行骨架：42dp 品牌底托、精炼两行正文、尾部模型数胶囊与动作菜单。 */
@Composable
private fun ProviderRowFrame(
    modifier: Modifier,
    onClick: () -> Unit,
    onClickLabel: String,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .then(modifier)
            .padding(start = 14.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { content() }
        Spacer(Modifier.width(6.dp))
        trailing()
    }
}

@Composable
private fun ProviderMicroBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(11.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProviderStateChip(text: String, warning: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (warning) domain.onWarningContainer else scheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(if (warning) domain.warningContainer else scheme.surfaceContainerHighest, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** 提供商头像：42dp 圆角方块，按名称与主机精准解析品牌（不被 URL 路径 `/anthropic` 误判），未命中时显示网关/内网矢量图标。 */
@Composable
private fun ProviderAvatar(
    name: String,
    baseUrl: String?,
    onTailnet: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val brand = remember(name, baseUrl) { ModelBrandResolver.brandKey(name, baseUrl) }
    val accent = brandAccentColor(brand)
    val bg = accent?.copy(alpha = 0.12f) ?: scheme.surfaceContainerHighest.copy(alpha = 0.85f)
    val rim = accent?.copy(alpha = 0.20f) ?: scheme.outlineVariant.copy(alpha = 0.35f)
    Box(
        modifier = Modifier
            .size(ProviderAvatarSize)
            .clip(InfinityShapeTokens.Medium)
            .background(bg)
            .border(0.5.dp, rim, InfinityShapeTokens.Medium),
        contentAlignment = Alignment.Center,
    ) {
        if (brand != null) {
            ModelBrandIcon(
                modelId = name.ifBlank { baseUrl },
                modifier = Modifier.size(22.dp),
                contentDescription = null,
                fallbackTint = accent ?: scheme.onSurfaceVariant,
                brandOverride = brand,
            )
        } else {
            Icon(
                imageVector = if (onTailnet) Icons.Rounded.Lan else Icons.Rounded.Hub,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun providerCredentialMissing(provider: ProviderListItem): Boolean = when (provider.protocolType) {
    ProtocolType.Google_VertexAI -> !provider.hasVertexCredentials
    ProtocolType.Local -> false
    else -> !provider.hasApiKey
}

@Composable
private fun providerCredentialStatus(provider: ProviderListItem): String = when (provider.protocolType) {
    ProtocolType.Google_VertexAI -> stringResource(
        if (provider.hasVertexCredentials) Res.string.settings_provider_vertex_credentials_configured
        else Res.string.settings_provider_vertex_credentials_not_configured,
    )
    ProtocolType.Local -> stringResource(Res.string.settings_provider_credentials_not_required)
    else -> stringResource(
        if (provider.hasApiKey) Res.string.settings_provider_api_key_configured
        else Res.string.settings_provider_api_key_not_configured,
    )
}
