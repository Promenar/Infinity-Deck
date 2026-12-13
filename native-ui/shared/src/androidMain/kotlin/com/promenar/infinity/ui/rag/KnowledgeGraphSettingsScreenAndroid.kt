package com.promenar.infinity.ui.rag

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.ui.settings.SettingsViewModel

/** Android NavGraph 兼容入口：装配 [RagViewModel] 与 [SettingsViewModel] 后委托跨端实现。 */
@Composable
fun KnowledgeGraphSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGraph: () -> Unit = {},
    onNavigateToDebug: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: RagViewModel = viewModel(factory = RagViewModel.factory(context.applicationContext as Application))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(context.applicationContext as Application))
    val models by settingsViewModel.providerModels.collectAsState()
    KnowledgeGraphSettingsScreen(
        viewModel = viewModel,
        models = models,
        onNavigateBack = onNavigateBack,
        onNavigateToGraph = onNavigateToGraph,
        onNavigateToDebug = onNavigateToDebug,
    )
}
