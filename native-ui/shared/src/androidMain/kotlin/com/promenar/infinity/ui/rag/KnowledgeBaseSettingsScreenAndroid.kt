package com.promenar.infinity.ui.rag

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.rag.RetrievalDepth
import com.promenar.infinity.ui.settings.SettingsViewModel

/** Android NavGraph 兼容入口：装配 [RagViewModel] 与 [SettingsViewModel] 后委托跨端实现。 */
@Composable
fun KnowledgeBaseSettingsScreen(
    viewModel: RagViewModel = viewModel(factory = RagViewModel.factory(LocalContext.current.applicationContext as Application)),
    onNavigateBack: () -> Unit,
    onOpenDefaultModels: () -> Unit = {},
) {
    val context = LocalContext.current
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(context.applicationContext as Application),
    )
    val models by settingsViewModel.providerModels.collectAsState()
    val providerManager = ProviderManager.getInstance()
    val embeddingModelId by providerManager.embeddingModelId.collectAsState()
    val rerankModelId by providerManager.rerankModelId.collectAsState()
    KnowledgeBaseSettingsScreen(
        viewModel = viewModel,
        models = models,
        embeddingModelId = embeddingModelId,
        rerankModelId = rerankModelId,
        onNavigateBack = onNavigateBack,
        onOpenDefaultModels = onOpenDefaultModels,
    )
}

/** Android 兼容资源 ID 映射；跨端代码请改用 [RetrievalDepth.labelResource]。 */
@get:StringRes
internal val RetrievalDepth.labelRes: Int
    get() = when (this) {
        RetrievalDepth.LEAN -> R.string.settings_ia_depth_lean
        RetrievalDepth.BALANCED -> R.string.settings_ia_depth_balanced
        RetrievalDepth.COMPREHENSIVE -> R.string.settings_ia_depth_comprehensive
    }
