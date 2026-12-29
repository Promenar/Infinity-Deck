package com.promenar.infinity.ui.settings

import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.platform.platformConfirmDialogProperties
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.usageColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal const val TOKEN_USAGE_CACHE_CARD_TAG = "TOKEN_USAGE_CACHE_CARD"

private val usageScroll = tween<Float>(420, easing = CubicBezierEasing(.37f, 0f, .63f, 1f))
internal val usageFadeOut = tween<Float>(90)
internal val usageFadeIn = tween<Float>(140, delayMillis = usageFadeOut.durationMillis + 15)

@Composable
internal fun LazyItemScope.usageItem(): Modifier =
    if (LocalDesktopReduceMotion.current) Modifier
    else Modifier.animateItem(fadeInSpec = usageFadeIn, fadeOutSpec = usageFadeOut)

private enum class UsageSection { Models, Sessions, Categories, Cache, Media }

/** 跨端用量监控主入口：直接绑定 [TokenUsageViewModel]，供桌面端与 Android 薄壳共用。 */
@Composable
fun TokenUsageScreen(
    viewModel: TokenUsageViewModel,
    onNavigateBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    if (state.showClearConfirm) {
        TokenUsageClearConfirmation(viewModel::clearStats, viewModel::dismissClearConfirm)
    }

    TokenUsageScreenContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRetry = {
            when (state.error) {
                TokenStatsErrorCode.LOAD_FAILED -> viewModel.loadStats()
                TokenStatsErrorCode.CLEAR_FAILED -> viewModel.showClearConfirm()
                null -> Unit
            }
        },
        onClear = viewModel::showClearConfirm,
        onRetryMediaUsage = viewModel::retryMediaUsage,
        onSelectProvider = viewModel::selectProviderFilter,
        onSaveCustomPricing = viewModel::saveCustomModelPricing,
    )
}

@Composable
internal fun TokenUsageClearConfirmation(confirm: () -> Unit, dismiss: () -> Unit) {
    // 让窗口管理遮罩和内容的成对过渡，减少动态时沿用即时关闭。
    InfinityConfirmDialog(
        title = stringResource(Res.string.token_clear_confirm_title),
        message = stringResource(Res.string.token_clear_confirm_desc),
        confirmText = stringResource(Res.string.token_clear_history),
        onConfirm = confirm,
        onCancel = dismiss,
        onDismissRequest = dismiss,
        isDestructive = true,
        properties = if (LocalDesktopReduceMotion.current) platformConfirmDialogProperties(usePlatformDefaultWidth = false)
            else DialogProperties(usePlatformDefaultWidth = false),
    )
}

@Composable
internal fun TokenUsageScreenContent(
    state: TokenStatsState,
    onNavigateBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onClear: () -> Unit = {},
    onRetryMediaUsage: () -> Unit = {},
    onSelectProvider: (String?) -> Unit = {},
    onSaveCustomPricing: ((String, ModelPricing?) -> Unit)? = null,
) {
    var updated by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(updated) {
        if (updated != null) {
            delay(2200)
            updated = null
        }
    }
    var editingPricingModelId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingModel = editingPricingModelId?.let { id ->
        state.modelBreakdown.firstOrNull { it.modelId == id }
    }
    if (editingModel != null && onSaveCustomPricing != null) {
        val providerLabel = localizedModelProviderLabel(editingModel)
        ModelPricingEditorSheet(
            modelName = editingModel.name,
            brandModelId = editingModel.remoteModelId,
            providerLabel = providerLabel,
            currentPricing = editingModel.pricing,
            pricingSource = editingModel.pricingSource,
            hasCustomOverride = editingModel.hasCustomPricing,
            onDismiss = { editingPricingModelId = null },
            onSave = { pricing ->
                onSaveCustomPricing(editingModel.modelId, pricing)
                updated = editingModel.modelId to (pricing != null)
                editingPricingModelId = null
            },
        )
    }

    val hasData = state.hasTokenRecords
    val ready = state.operation == TokenStatsOperation.READY
    val reduced = LocalDesktopReduceMotion.current
    val openEditor: ((String) -> Unit)? = if (onSaveCustomPricing != null) {
        { id -> editingPricingModelId = id }
    } else null
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.token_title),
        onBack = onNavigateBack,
        horizontalContentPadding = 0.dp,
        topContentPadding = 0.dp,
        maxContentWidth = 1160.dp,
        actions = {
            AnimatedVisibility(
                visible = hasData,
                enter = if (reduced) EnterTransition.None else fadeIn(),
                exit = if (reduced) ExitTransition.None else fadeOut(),
            ) {
                var expanded by remember { mutableStateOf(false) }
                Box(Modifier.infinityMenuHost(active = expanded)) {
                    InfinityIconButton(
                        onClick = { expanded = true }, enabled = ready,
                        contentDescription = stringResource(Res.string.usage_actions),
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, null)
                    }
                    InfinityDropdownMenu(expanded, { expanded = false }, alignToAnchorEnd = true) {
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.token_clear_history)) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                            destructive = true, enabled = ready,
                            onClick = { expanded = false; onClear() },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val direction = LocalLayoutDirection.current
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(
                start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction),
            ),
        ) {
            val wide = maxWidth >= 660.dp && LocalDensity.current.fontScale <= 1.35f
            val margin = when {
                maxWidth >= 900.dp -> 36.dp
                wide -> 26.dp
                maxWidth < 360.dp -> 16.dp
                else -> 20.dp
            }
            val gap = if (wide) 24.dp else 18.dp
            val insets = PaddingValues(
                start = margin, end = margin, top = padding.calculateTopPadding() + gap,
                bottom = padding.calculateBottomPadding() + 10.dp,
            )
            // 清空与首次载入以整页快照交替，旧明细退场后再显示空态，滚动位置互相独立。
            AnimatedContent(
                targetState = state,
                contentKey = { it.hasTokenRecords },
                transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(150, delayMillis = 100)) togetherWith fadeOut(tween(95))
                },
                label = "用量记录切换",
            ) { snapshot ->
                UsageList(snapshot, insets, gap, wide, maxWidth >= 900.dp, updated, openEditor,
                    onClear, onRetry, onRetryMediaUsage, onSelectProvider)
            }
        }
    }
}

@Composable
private fun UsageList(
    state: TokenStatsState,
    insets: PaddingValues,
    gap: Dp,
    wide: Boolean,
    expanded: Boolean,
    updated: Pair<String, Boolean>?,
    openEditor: ((String) -> Unit)?,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    onRetryMediaUsage: () -> Unit,
    onSelectProvider: (String?) -> Unit,
) {
    val hasData = state.hasTokenRecords
    val ready = state.operation == TokenStatsOperation.READY
    val reduced = LocalDesktopReduceMotion.current
    var tab by rememberSaveable { mutableStateOf(UsageSection.Models) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun moveBy(distance: Int) {
        if (distance <= 0) return
        scope.launch {
            if (reduced) list.scrollBy(distance.toFloat())
            else list.animateScrollBy(distance.toFloat(), usageScroll)
        }
    }
    fun reveal(section: UsageSection) {
        tab = section
        val tabs = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "sections" }
        if (tabs != null) {
            moveBy(tabs.offset)
        } else {
            scope.launch {
                if (reduced) list.scrollToItem(1) else list.animateScrollToItem(1)
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = insets) {
        if (state.operation == TokenStatsOperation.LOADING && !hasData) {
            item("loading") {
                Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    InfinityCircularProgressIndicator()
                }
            }
            return@LazyColumn
        }
        item("overview") {
            Column(usageItem().fillMaxWidth().padding(bottom = gap)) {
                if (state.error == TokenStatsErrorCode.LOAD_FAILED) {
                    TokenUsageErrorBanner(
                        stringResource(Res.string.token_load_failed), onRetry, Modifier.padding(bottom = 12.dp),
                    )
                }
                if (hasData) {
                    TokenUsageOverview(state, wide) { reveal(UsageSection.Cache) }
                } else if (state.error == null) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 46.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.BarChart, null, Modifier.size(36.dp), tint = MaterialTheme.usageColors.input)
                        Spacer(Modifier.height(12.dp))
                        UsageText(stringResource(Res.string.token_no_data), 18, weight = FontWeight.Medium)
                    }
                }
            }
        }
        if (hasData) {
            item("sections") {
                UsageSections(tab, state.mediaUsageUnavailable, expanded, usageItem()) {
                    if (wide) tab = it else reveal(it)
                }
            }
        }
        when (if (hasData) tab else UsageSection.Media) {
            UsageSection.Models -> usageModels(state, wide, updated, openEditor) { id ->
                // 筛选会改变列表长度。先量取触发点，避免根据屏外明细的估算高度跳转。
                if (!wide && id != null && id != state.selectedProviderFilterId) {
                    val layout = list.layoutInfo
                    val row = layout.visibleItemsInfo.firstOrNull { it.key == usageProviderKey(id) }
                    if (row != null) {
                        moveBy(usageProviderScrollPx(row.offset, layout.viewportEndOffset - layout.afterContentPadding))
                    }
                }
                onSelectProvider(id)
            }
            UsageSection.Sessions -> usageSessions(state.topSessions)
            UsageSection.Categories -> usageCategories(state.categoryBreakdown, state.globalInput + state.globalOutput)
            UsageSection.Cache -> item("cache") {
                Column(usageItem()) { UsageCacheDetails(state.globalCache) }
            }
            UsageSection.Media -> if (hasData || state.mediaUsageUnavailable || state.mediaUsage.isNotEmpty()) {
                usageMedia(state) {
                    TokenUsageErrorBanner(stringResource(Res.string.media_usage_load_failed), onRetryMediaUsage)
                }
            }
        }
        if (hasData) {
            item("manage") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.usage_data),
                    ordinal = 1,
                    modifier = usageItem().padding(top = 26.dp),
                    bottomSpacing = 0.dp,
                ) {
                    if (state.error == TokenStatsErrorCode.CLEAR_FAILED) {
                        TokenUsageErrorBanner(stringResource(Res.string.token_clear_failed), onClear)
                    } else {
                        InfinitySettingsItem(
                            icon = Icons.Rounded.DeleteOutline,
                            title = stringResource(if (ready) Res.string.token_clear_history else Res.string.usage_clearing),
                            titleColor = MaterialTheme.colorScheme.error,
                            onClick = onClear, enabled = ready,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageSections(
    current: UsageSection, mediaFailed: Boolean, expanded: Boolean, modifier: Modifier, select: (UsageSection) -> Unit,
) {
    val colors = MaterialTheme.usageColors
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().padding(bottom = 12.dp).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (tab in UsageSection.entries) {
            val selected = current == tab
            val label = stringResource(when (tab) {
                UsageSection.Models -> Res.string.usage_models
                UsageSection.Sessions -> Res.string.usage_sessions
                UsageSection.Categories -> Res.string.usage_groups
                UsageSection.Cache -> Res.string.usage_cache
                UsageSection.Media -> Res.string.usage_media
            })
            val target = if (selected) colors.input.copy(.11f) else Color.Transparent
            val background = if (LocalDesktopReduceMotion.current) target else animateColorAsState(target, label = "用量分栏").value
            Box(
                Modifier.then(if (expanded) Modifier.width(94.dp) else Modifier.weight(1f))
                    .heightIn(min = 48.dp).selectable(selected, role = Role.Tab) { select(tab) }
                    .padding(horizontal = 1.dp, vertical = 5.dp).background(background, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                UsageText(
                    label, 14, if (selected) colors.input else muted,
                    if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 2.dp), fit = true,
                )
                if (tab == UsageSection.Media && mediaFailed) {
                    Box(Modifier.align(Alignment.TopEnd).size(6.dp).background(MaterialTheme.colorScheme.error, RoundedCornerShape(3.dp)))
                }
            }
        }
        if (expanded) {
            Spacer(Modifier.weight(1f))
            UsageText(stringResource(if (current == UsageSection.Media) Res.string.usage_currencies else Res.string.usage_all_time), 12, muted)
        }
    }
}

@Composable
private fun TokenUsageErrorBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = if (domain.isDark) domain.ragError else scheme.error
    InfinityOpticalVeilContainer(
        accent = accent,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            InfinityStripActionButton(
                text = stringResource(Res.string.shared_btn_retry),
                onClick = onRetry,
                tone = InfinityStripActionTone.Primary,
                icon = Icons.Rounded.Refresh,
            )
        }
    }
}

@Composable
internal fun localizedProviderDisplayName(provider: ProviderUsageInfo): String = when {
    provider.isUnattributed -> stringResource(Res.string.token_provider_unattributed)
    provider.isDeletedProvider -> stringResource(Res.string.token_provider_deleted)
    else -> provider.providerName
}

@Composable
internal fun localizedModelProviderLabel(model: ModelCostInfo): String? = when {
    model.providerId == null || model.providerId == UNATTRIBUTED_PROVIDER_ID -> null
    model.isDeletedProvider -> stringResource(Res.string.token_provider_deleted)
    else -> model.providerName?.takeIf { it.isNotBlank() }
}

internal fun providerBrandHint(provider: ProviderUsageInfo): String? {
    if (provider.isUnattributed) return null
    if (!provider.isDeletedProvider && ModelBrandResolver.brandKey(provider.providerName) != null) {
        return provider.providerName
    }
    return when (provider.protocolType) {
        ProtocolType.Google_Gemini, ProtocolType.Google_VertexAI -> "gemini"
        ProtocolType.Anthropic_Messages -> "claude"
        ProtocolType.OpenAI_Responses, ProtocolType.OpenAI_ChatCompletions -> "gpt"
        ProtocolType.DeepSeek -> "deepseek"
        ProtocolType.Zhipu_GLM -> "glm"
        ProtocolType.Qwen_DashScope -> "qwen"
        ProtocolType.Moonshot_Kimi -> "kimi"
        ProtocolType.Doubao_ByteDance -> "doubao"
        ProtocolType.Mistral_Chat -> "mistral"
        ProtocolType.Cohere_Chat -> "cohere"
        ProtocolType.Yi_ZeroOne -> "yi"
        ProtocolType.Baichuan -> "baichuan"
        else -> provider.providerName
    }
}
