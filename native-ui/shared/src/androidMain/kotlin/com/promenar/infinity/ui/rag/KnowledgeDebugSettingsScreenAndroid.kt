package com.promenar.infinity.ui.rag

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.manager.ProviderManager

/** Android NavGraph 兼容入口：装配 [RagViewModel] 后委托跨端调试与高级设置页。 */
@Composable
fun KnowledgeDebugSettingsScreen(
    onNavigateBack: () -> Unit,
    onOpenVectorStats: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: RagViewModel = viewModel(factory = RagViewModel.factory(context.applicationContext as Application))
    val rerankModelId by ProviderManager.getInstance().rerankModelId.collectAsState()
    KnowledgeDebugSettingsScreen(
        viewModel = viewModel,
        rerankAvailable = rerankModelId.isNotBlank(),
        onNavigateBack = onNavigateBack,
        onOpenVectorStats = onOpenVectorStats,
    )
}
