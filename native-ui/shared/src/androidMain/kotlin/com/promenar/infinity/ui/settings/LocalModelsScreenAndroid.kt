package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.local.inference.StoredModel

@Composable
fun LocalModelsScreen(
    onNavigateBack: () -> Unit,
    viewModel: LocalModelsViewModel = viewModel(
        // 折叠时设置页会在两个导航宿主之间迁移，下载与导入交给 Activity 持有。
        viewModelStoreOwner = LocalActivity.current as ViewModelStoreOwner,
        factory = LocalModelsViewModel.factory(LocalContext.current.applicationContext as Application),
    ),
) {
    val availableModels by viewModel.availableModels.collectAsState()
    val modelsLoaded by viewModel.modelsLoaded.collectAsState()
    val engineEnabled by viewModel.isEngineEnabled.collectAsState()
    val autoLoadOnStartup by viewModel.autoLoadOnStartup.collectAsState()
    val idleUnloadTimeout by viewModel.idleUnloadTimeout.collectAsState()
    val mainSlot by viewModel.mainSlot.collectAsState()
    val embeddingSlot by viewModel.embeddingSlot.collectAsState()
    val rerankSlot by viewModel.rerankSlot.collectAsState()
    val isImporting by viewModel.isImporting.collectAsState()
    val pinned by viewModel.pinnedRevision.collectAsState()
    val savedSlotPaths by viewModel.savedSlotPaths.collectAsState()
    val modelError by viewModel.modelError.collectAsState()
    val download by viewModel.downloadState.collectAsState()
    val overrides by viewModel.overrides.collectAsState()
    val preferredRecordingModel by viewModel.preferredRecordingModel.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val downloadsState by viewModel.downloadsState.collectAsState()
    val projectorDownloadsState by viewModel.projectorDownloadsState.collectAsState()
    val isRefreshingCatalog by viewModel.isRefreshingCatalog.collectAsState()
    val testState by viewModel.testState.collectAsState()
    var pendingProjectorTarget by remember { mutableStateOf<StoredModel?>(null) }

    val ggufPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importModel(uri)
    }
    val projectorPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val target = pendingProjectorTarget
        pendingProjectorTarget = null
        if (uri != null && target != null) viewModel.importProjectorForModel(target, uri)
    }

    LocalModelsScreenContent(
        availableModels = availableModels,
        engineEnabled = engineEnabled,
        autoLoadOnStartup = autoLoadOnStartup,
        mainSlot = mainSlot,
        embeddingSlot = embeddingSlot,
        rerankSlot = rerankSlot,
        isImporting = isImporting,
        gpuAvailable = viewModel.gpuAvailable,
        onNavigateBack = onNavigateBack,
        onImport = { ggufPickerLauncher.launch(arrayOf("*/*")) },
        onInstall = viewModel::installRecordingModel,
        onCancelInstall = viewModel::cancelDownload,
        onTogglePin = viewModel::toggleRevision,
        pinned = pinned,
        modelErrorMessage = modelError?.let { stringResource(it) },
        downloadProgress = download?.takeIf { it.isDownloading && it.totalBytes > 0 }
            ?.let { (it.downloadedBytes * 100 / it.totalBytes).toInt() },
        onEngineEnabledChange = viewModel::setEngineEnabled,
        onAutoLoadOnStartupChange = viewModel::setAutoLoadOnStartup,
        onLoadModel = viewModel::loadModel,
        onUnloadModel = viewModel::unloadModel,
        onDeleteModel = viewModel::deleteModel,
        formatFileSize = viewModel::formatFileSize,
        savedSlotPaths = savedSlotPaths,
        modelsLoaded = modelsLoaded,
        overrides = overrides,
        preferredRecordingModel = preferredRecordingModel,
        recommendations = recommendations,
        downloadsState = downloadsState,
        isRefreshingCatalog = isRefreshingCatalog,
        testState = testState,
        onDownloadRecommendation = viewModel::downloadRecommendation,
        onCancelRecommendation = viewModel::cancelRecommendationDownload,
        onRefreshCatalog = viewModel::refreshCatalog,
        onSetModelEnabled = viewModel::setModelEnabled,
        onUpdateOverride = viewModel::updateModelOverride,
        onSetPreferredRecordingModel = viewModel::setPreferredRecordingModel,
        onTestModel = viewModel::testLocalModel,
        onCancelTestModel = viewModel::cancelTestLocalModel,
        onClearTestState = viewModel::clearTestState,
        projectorDownloadsState = projectorDownloadsState,
        onDownloadProjector = viewModel::downloadProjector,
        onCancelProjector = viewModel::cancelProjectorDownload,
        onImportProjector = { targetModel ->
            pendingProjectorTarget = targetModel
            projectorPickerLauncher.launch(arrayOf("*/*"))
        },
        onRemoveProjector = viewModel::removeProjectorForModel,
        idleUnloadTimeout = idleUnloadTimeout,
        onIdleUnloadTimeoutChange = viewModel::setIdleUnloadTimeout,
    )
}
