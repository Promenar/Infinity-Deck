package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.tailnet.TailnetEndpoints
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.ui.common.providerDisplayName

/** Android NavGraph 入口薄壳：装配 [InfinityApplication]/[SettingsViewModel] 与 Tailnet/Nav 路由。 */
@Composable
fun ProviderModelsScreen(
    providerName: String = "",
    providerId: String = "",
    onNavigateBack: () -> Unit,
    onNavigateToSecondary: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(app))
    val models by viewModel.providerModels.collectAsState()
    val modelTestStates by viewModel.modelTestStates.collectAsState()
    val providers by viewModel.providers.collectAsState()
    val isFetching by viewModel.isFetchingModels.collectAsState()
    val syncNotice by viewModel.modelSyncNotice.collectAsState()
    val catalogStatus by viewModel.modelCatalogStatus.collectAsState()
    val providerStatuses by viewModel.providerStatuses.collectAsState()
    val tailnetState by app.tailnetManager.state.collectAsStateWithLifecycle()

    val provider = remember(providers, providerId) {
        providers.find { it.id == providerId }
    }
    // 提供商在别处（编辑页的“删除提供商”）被删掉后，模型页不再有归属，自动返回。
    var providerSeen by remember(providerId) { mutableStateOf(false) }
    LaunchedEffect(provider != null) {
        if (provider != null) {
            providerSeen = true
        } else if (providerSeen) {
            onNavigateBack()
        }
    }
    val effectiveTitle = provider?.let { providerDisplayName(it.name, it.protocolType) }
        ?: providerDisplayName(providerName, protocol = null)
    val isTailnetProvider = remember(provider?.baseUrl, tailnetState) {
        provider != null && TailnetEndpoints.isTailnetEndpoint(provider.baseUrl, tailnetState)
    }

    // 归属只依据稳定 providerId，禁止用可重名的展示名称猜测。
    val scopedModels = remember(models, providerId) {
        models.filter { it.providerId == providerId }
    }

    val lastSyncAtMillis = providerStatuses[providerId]?.lastModelSyncAtMillis
    val providerBaseUrl = provider?.baseUrl
    val state = remember(
        effectiveTitle,
        providerId,
        isFetching,
        syncNotice,
        scopedModels,
        modelTestStates,
        catalogStatus,
        lastSyncAtMillis,
        providerBaseUrl,
        isTailnetProvider,
    ) {
        ProviderModelsScreenState(
            providerName = effectiveTitle,
            providerId = providerId,
            isFetching = isFetching,
            syncNotice = syncNotice,
            models = scopedModels,
            modelTestStates = modelTestStates,
            catalogStatus = catalogStatus,
            lastSyncAtMillis = lastSyncAtMillis,
            providerBaseUrl = providerBaseUrl,
            isTailnetProvider = isTailnetProvider,
        )
    }

    val actions = remember(viewModel, providerId, onNavigateToSecondary) {
        ProviderModelsScreenActions(
            onRefresh = { viewModel.refreshProviderModels(providerId) },
            onAdd = { id, name -> viewModel.addCustomModel(providerId, id, name) },
            onDisableAll = { viewModel.disableAllModels(providerId) },
            onDeleteAll = { viewModel.deleteAllModels(providerId) },
            onUpdate = { viewModel.updateUserModel(it) },
            onToggle = { modelId -> viewModel.toggleModel(modelId) },
            onTest = { modelId -> viewModel.testModel(modelId) },
            onCancelTest = { modelId -> viewModel.cancelModelTest(modelId) },
            onDelete = { modelId -> viewModel.deleteModel(modelId) },
            onClearNotice = { viewModel.clearSyncNotice() },
            onRefreshCatalog = { viewModel.refreshModelCatalog() },
            onEditProvider = { onNavigateToSecondary(NavDestinations.providerForm(providerId)) },
            onOpenMediaModel = { onNavigateToSecondary(MediaSettingsRoutes.model(it)) },
            onSetMediaSettings = { modelId, settings -> viewModel.setMediaModelSettings(modelId, settings) },
            onSetCustomPricing = { modelId, pricing -> viewModel.setCustomModelPricing(modelId, pricing) },
            onPreviewCatalogMatch = { remoteId -> viewModel.previewModelCatalogMatch(providerId, remoteId) },
        )
    }

    ProviderModelsScreenContent(
        state = state,
        actions = actions,
        onNavigateBack = onNavigateBack,
    )
}
