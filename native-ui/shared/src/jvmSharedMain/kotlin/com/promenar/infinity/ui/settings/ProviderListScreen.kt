package com.promenar.infinity.ui.settings

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.local.ProviderStatus
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.UnsupportedProviderListItem
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_edit
import com.promenar.infinity.resources.provider_cloud_section_title
import com.promenar.infinity.resources.provider_list_add_short
import com.promenar.infinity.resources.provider_local_enabled_count
import com.promenar.infinity.resources.provider_local_entry_title
import com.promenar.infinity.resources.provider_local_installed_count
import com.promenar.infinity.resources.provider_local_section_footer
import com.promenar.infinity.resources.provider_local_section_title
import com.promenar.infinity.resources.provider_list_empty_title
import com.promenar.infinity.resources.provider_list_enabled_models_count
import com.promenar.infinity.resources.provider_list_missing_key_tag
import com.promenar.infinity.resources.provider_list_providers_count
import com.promenar.infinity.resources.provider_list_proxy_tag
import com.promenar.infinity.resources.provider_list_tailnet_tag
import com.promenar.infinity.resources.provider_list_unsupported_hint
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
import com.promenar.infinity.ui.common.BettboxListGroup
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
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.ModelBrandResolver
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.brandAccentColor
import com.promenar.infinity.ui.common.providerDisplayName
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
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_provider_management),
        onBack = actions.onNavigateBack,
        horizontalContentPadding = 0.dp,
        modifier = Modifier.testTag(UiTags.SETTINGS_PROVIDER_LIST),
        actions = {
            val addProviderDesc = stringResource(Res.string.settings_add_provider)
            InfinityButton(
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
            val compactHeightEmptyState = maxHeight < 480.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                state.localEntry?.let { local ->
                    item("provider-local-section") {
                        Column(
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp),
                        ) {
                            SettingsSectionHeader(
                                title = stringResource(Res.string.provider_local_section_title),
                                modifier = Modifier.padding(bottom = InfinitySpacing.SectionHeaderBottom),
                            )
                            InfinitySettingsGroup(
                                footer = stringResource(Res.string.provider_local_section_footer),
                                typographicFooter = true,
                            ) {
                                LocalInferenceProviderCard(
                                    entry = local,
                                    onClick = actions.onOpenLocalModels,
                                )
                            }
                        }
                    }
                }
                if (state.providers.isEmpty() && state.unsupportedProviders.isEmpty()) {
                    item("provider-empty") {
                        Box(Modifier.animateItem()) {
                            ProviderEmptyState(compactHeight = compactHeightEmptyState, onAdd = actions.onAddProvider)
                        }
                    }
                } else {
                    item("provider-summary") {
                        val summary = providerListSummary(state.providers, state.unsupportedProviders.size)
                        val enabledModelTotal = remember(state.modelCounts) {
                            state.modelCounts.values.sumOf { it.enabled }
                        }
                        if (state.localEntry != null) {
                            Row(
                                modifier = Modifier
                                    .animateItem()
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .padding(bottom = InfinitySpacing.SectionHeaderBottom),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                            ) {
                                SettingsSectionHeader(
                                    title = stringResource(Res.string.provider_cloud_section_title),
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityMetaLine(
                                    segments = listOf(
                                        stringResource(Res.string.provider_list_providers_count, summary.total),
                                        stringResource(Res.string.provider_list_enabled_models_count, enabledModelTotal),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.testTag(UiTags.PROVIDER_LIST_SUMMARY),
                                )
                            }
                        } else {
                            InfinityMetaLine(
                                segments = listOf(
                                    stringResource(Res.string.provider_list_providers_count, summary.total),
                                    stringResource(Res.string.provider_list_enabled_models_count, enabledModelTotal),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .animateItem()
                                    .padding(horizontal = 20.dp)
                                    .padding(bottom = InfinitySpacing.SectionHeaderBottom)
                                    .testTag(UiTags.PROVIDER_LIST_SUMMARY),
                            )
                        }
                    }
                    if (state.providers.isNotEmpty() || state.unsupportedProviders.isNotEmpty()) item("provider-group") {
                        // 全部提供商在一张连续分组卡片里；新增或删除时卡片高度平滑过渡，空态与分组之间淡入淡出。
                        BettboxListGroup(
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp)
                                .animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)),
                        ) {
                            val rowCount = state.providers.size + state.unsupportedProviders.size
                            state.providers.forEachIndexed { index, provider ->
                                key(provider.id) {
                                    ProviderCard(
                                        provider = provider,
                                        counts = state.modelCounts[provider.id] ?: ProviderModelCount(0, 0),
                                        onTailnet = provider.id in state.tailnetProviderIds,
                                        onClick = { actions.onProviderModels(provider.id) },
                                        onEdit = { actions.onEditProvider(provider.id) },
                                        onDelete = { actions.onRequestDeleteProvider(provider.id) },
                                    )
                                    if (index < rowCount - 1) InfinityGroupDivider(startInset = ProviderDividerInset)
                                }
                            }
                            state.unsupportedProviders.forEachIndexed { index, provider ->
                                key(provider.id) {
                                    UnsupportedProviderCard(
                                        provider = provider,
                                        onEdit = { actions.onEditProvider(provider.id) },
                                        onDelete = { actions.onRequestDeleteProvider(provider.id) },
                                    )
                                    if (state.providers.size + index < rowCount - 1) {
                                        InfinityGroupDivider(startInset = ProviderDividerInset)
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
        modifier = Modifier.testTag("settings_provider_local_entry"),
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
                Icon(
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                providerName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            ProviderStateChip(unsupportedDescription, warning = true)
        }
        Text(
            provider.rawProtocolId,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(Res.string.provider_list_unsupported_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProviderEmptyState(compactHeight: Boolean, onAdd: () -> Unit) {
    val title = stringResource(Res.string.provider_list_empty_title)
    val addButton: @Composable () -> Unit = {
        InfinityButton(
            text = stringResource(Res.string.settings_add_provider),
            onClick = onAdd,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Standard,
            icon = Icons.Rounded.Add,
            modifier = Modifier
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .testTag(UiTags.PROVIDER_LIST_EMPTY_ADD),
        )
    }
    if (compactHeight) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.XLarge, vertical = InfinitySpacing.Small)
                .testTag(UiTags.PROVIDER_LIST_EMPTY),
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderEmptyIcon(size = InfinitySpacing.MinimumTouchTarget)
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            addButton()
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.XLarge, vertical = InfinitySpacing.XXLarge)
                .testTag(UiTags.PROVIDER_LIST_EMPTY),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            ProviderEmptyIcon(size = 64.dp)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(4.dp))
            addButton()
        }
    }
}

@Composable
private fun ProviderEmptyIcon(size: Dp) {
    Surface(
        modifier = Modifier.size(size),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(InfinitySpacing.XXLarge),
            )
        }
    }
}

/**
 * 提供商精炼两行卡片：名称与语义微标（内网/代理/缺密钥/停用，常态密钥静默） / 协议短标与主机名；
 * 右侧展示等宽已启用/总模型数胶囊、右箭头与 ⋮ 动作菜单。
 */
@Composable
private fun ProviderCard(
    provider: ProviderListItem,
    counts: ProviderModelCount,
    onTailnet: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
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
    val providerStateDescription = stringResource(
        Res.string.settings_provider_status_summary,
        enabledStatus,
        credentialStatus,
    )
    val protocolShort = remember(provider.protocolType) { providerShortProtocolTag(provider.protocolType) }
    val host = remember(provider.baseUrl) { providerHostLabel(provider.baseUrl) }
    val missingCredential = providerCredentialMissing(provider)
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    ProviderRowFrame(
        modifier = Modifier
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
                            fontSize = 11.5.sp,
                        ),
                        color = if (countActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Icon(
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                providerName,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (provider.enabled) scheme.onSurface else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onTailnet) {
                ProviderMicroBadge(
                    label = stringResource(Res.string.provider_list_tailnet_tag),
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    icon = Icons.Rounded.Lan,
                )
            } else if (com.promenar.infinity.platform.LocalPlatformCapabilities.current.supportsBuiltInProxy && provider.useBuiltInProxy) {
                ProviderMicroBadge(
                    label = stringResource(Res.string.provider_list_proxy_tag),
                    containerColor = scheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = scheme.onPrimaryContainer,
                    icon = Icons.Rounded.Shield,
                )
            }
            if (!provider.enabled) {
                ProviderMicroBadge(
                    label = enabledStatus,
                    containerColor = scheme.surfaceContainerHighest,
                    contentColor = scheme.onSurfaceVariant,
                )
            } else if (missingCredential) {
                ProviderMicroBadge(
                    label = stringResource(Res.string.provider_list_missing_key_tag),
                    containerColor = domain.warningContainer,
                    contentColor = domain.warning,
                    icon = Icons.Rounded.WarningAmber,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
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
                Text(
                    text = host,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
            .padding(horizontal = 6.dp, vertical = 2.dp),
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
