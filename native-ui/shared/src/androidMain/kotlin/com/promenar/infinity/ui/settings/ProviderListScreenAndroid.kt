package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.ModelStorageManager
import com.promenar.infinity.data.tailnet.TailnetEndpoints
import com.promenar.infinity.navigation.NavDestinations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android NavGraph 入口薄壳：装配 [InfinityApplication]/[SettingsViewModel] 与 Tailnet / 本地推理状态后委托跨端列表。 */
@Composable
fun ProviderListScreen(
    onNavigateToSecondary: (String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(app))
    val providers by viewModel.providers.collectAsState()
    val unsupportedProviders by viewModel.unsupportedProviders.collectAsState()
    val models by viewModel.providerModels.collectAsState()
    val statuses by viewModel.providerStatuses.collectAsState()
    val tailnetState by app.tailnetManager.state.collectAsStateWithLifecycle()

    val tailnetProviderIds = remember(providers, tailnetState) {
        providers.filter { TailnetEndpoints.isTailnetEndpoint(it.baseUrl, tailnetState) }.mapTo(mutableSetOf()) { it.id }
    }

    val overrides by app.localModelOverrideStore.overrides.collectAsStateWithLifecycle()
    val localEngineEnabled = LocalSessionModelBridge.rememberLocalInferenceEnabled()
    // 首帧同步占位端侧入口，避免异步磁盘枚举完成后在索引 0 上方插项导致 LazyColumn 向下跳位。
    val initialLocalEntry = remember(localEngineEnabled) {
        if (BuildConfig.LOCAL_INFERENCE_AVAILABLE && localEngineEnabled) ProviderLocalEntryState() else null
    }
    val localEntry by produceState(initialValue = initialLocalEntry, app, localEngineEnabled, overrides) {
        if (!BuildConfig.LOCAL_INFERENCE_AVAILABLE || !localEngineEnabled) {
            value = null
            return@produceState
        }
        val stored = withContext(Dispatchers.IO) {
            runCatching { ModelStorageManager(app).listModelsSnapshot() }.getOrDefault(emptyList())
        }
        val enabledCount = stored.count { (overrides[it.fileName]?.enabled ?: true) }
        value = ProviderLocalEntryState(installedCount = stored.size, enabledCount = enabledCount)
    }

    ProviderListScreenHost(
        providers = providers,
        unsupportedProviders = unsupportedProviders,
        models = models,
        statuses = statuses,
        tailnetProviderIds = tailnetProviderIds,
        onNavigateBack = onNavigateBack,
        onAddProvider = { onNavigateToSecondary(NavDestinations.providerForm()) },
        onEditProvider = { id -> onNavigateToSecondary(NavDestinations.providerForm(id)) },
        onProviderModels = { id -> onNavigateToSecondary(NavDestinations.providerModels(id)) },
        onDeleteProvider = viewModel::deleteProvider,
        localEntry = localEntry,
        onOpenLocalModels = { onNavigateToSecondary(NavDestinations.LOCAL_MODELS) },
    )
}
