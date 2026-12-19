package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.ui.chat.rememberMergedProviderModels

/** Android NavGraph 入口薄壳：装配 [SettingsViewModel] 后委托跨端 [DefaultModelsScreenHost]。 */
@Composable
fun DefaultModelsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToMediaModels: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(context.applicationContext as Application),
    )

    val persistedModels by viewModel.providerModels.collectAsState()
    val allModels = rememberMergedProviderModels(persistedModels)
    val summaryModelId by viewModel.summaryModelId.collectAsState()
    val embeddingModelId by viewModel.embeddingModelId.collectAsState()
    val rerankModelId by viewModel.rerankModelId.collectAsState()
    val imageModelId by viewModel.imageModelId.collectAsState()
    val videoModelId by viewModel.videoModelId.collectAsState()
    val speechModelId by viewModel.speechModelId.collectAsState()
    val musicModelId by viewModel.musicModelId.collectAsState()
    val timeouts by viewModel.modelTimeouts.collectAsState()

    DefaultModelsScreenHost(
        allModels = allModels,
        summaryModelId = summaryModelId,
        embeddingModelId = embeddingModelId,
        rerankModelId = rerankModelId,
        imageModelId = imageModelId,
        videoModelId = videoModelId,
        speechModelId = speechModelId,
        musicModelId = musicModelId,
        timeouts = timeouts,
        onNavigateBack = onNavigateBack,
        onSetPresetModel = viewModel::setPresetModel,
        onSetModelTimeout = viewModel::setModelTimeout,
        onNavigateToMediaModels = onNavigateToMediaModels,
    )
}
