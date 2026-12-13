package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.tailnet.TailnetEndpoints
import com.promenar.infinity.navigation.NavDestinations

/** Android NavGraph 入口薄壳：装配 [InfinityApplication]/[SettingsViewModel] 与 Tailnet 状态后委托跨端列表。 */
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
    )
}
