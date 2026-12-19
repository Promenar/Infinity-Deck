package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.local_models_pick_gguf_title
import com.promenar.infinity.resources.local_models_projector_pick_title
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** macOS 桌面端「设置 → 本地模型」入口：接入原生多选 GGUF 导入对话框（支持单文件与多分片）及 Metal GPU 硬件画像。 */
@Composable
internal fun LocalModelsDesktopEntry(
    graph: DesktopAppGraph,
    onNavigateBack: () -> Unit,
) {
    val graphKey = graph.paths.dataDir.path
    val viewModel: DesktopLocalModelsViewModel = viewModel(
        key = "desktop-local-models-$graphKey",
        factory = remember(graph) { DesktopLocalModelsViewModel.factory(graph) },
    )
    val availableModels by viewModel.availableModels.collectAsState()
    val modelsLoaded by viewModel.modelsLoaded.collectAsState()
    val engineEnabled by viewModel.isEngineEnabled.collectAsState()
    val autoLoadOnStartup by viewModel.autoLoadOnStartup.collectAsState()
    val idleUnloadTimeout by viewModel.idleUnloadTimeout.collectAsState()
    val mainSlot by viewModel.mainSlot.collectAsState()
    val embeddingSlot by viewModel.embeddingSlot.collectAsState()
    val rerankSlot by viewModel.rerankSlot.collectAsState()
    val isImporting by viewModel.isImporting.collectAsState()
    val gpuAvailable by viewModel.gpuAvailable.collectAsState()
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

    val scope = rememberCoroutineScope()
    val pickerTitle = stringResource(Res.string.local_models_pick_gguf_title)
    val projectorPickerTitle = stringResource(Res.string.local_models_projector_pick_title)

    LocalModelsScreenContent(
        availableModels = availableModels,
        engineEnabled = engineEnabled,
        autoLoadOnStartup = autoLoadOnStartup,
        mainSlot = mainSlot,
        embeddingSlot = embeddingSlot,
        rerankSlot = rerankSlot,
        isImporting = isImporting,
        gpuAvailable = gpuAvailable,
        onNavigateBack = onNavigateBack,
        onImport = {
            scope.launch {
                val picked = withContext(Dispatchers.IO) { pickDesktopGgufFiles(pickerTitle) }
                if (picked.isNotEmpty()) viewModel.importModels(picked)
            }
        },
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
        hardwareProfile = viewModel.hardwareProfile,
        isDesktopSurface = true,
        projectorDownloadsState = projectorDownloadsState,
        onDownloadProjector = viewModel::downloadProjector,
        onCancelProjector = viewModel::cancelProjectorDownload,
        onImportProjector = { targetModel ->
            scope.launch {
                val picked = withContext(Dispatchers.IO) { pickDesktopGgufFiles(projectorPickerTitle, multiple = false) }
                picked.firstOrNull()?.let { file -> viewModel.importProjectorForModel(targetModel, file) }
            }
        },
        onRemoveProjector = viewModel::removeProjectorForModel,
        idleUnloadTimeout = idleUnloadTimeout,
        onIdleUnloadTimeoutChange = viewModel::setIdleUnloadTimeout,
    )
}

/** 打开 macOS 原生文件对话框以导入单文件、多分片 GGUF 或视觉编码器文件。 */
private fun pickDesktopGgufFiles(title: String, multiple: Boolean = true): List<File> {
    if (GraphicsEnvironment.isHeadless()) return emptyList()
    var result: Result<List<File>>? = null
    val open = {
        result = runCatching {
            val picker = FileDialog(null as Frame?, title, FileDialog.LOAD)
            try {
                picker.isMultipleMode = multiple
                picker.setFilenameFilter { _, name -> name.endsWith(".gguf", ignoreCase = true) }
                picker.isVisible = true
                picker.files.filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) }
            } finally {
                picker.dispose()
            }
        }
    }
    if (EventQueue.isDispatchThread()) open() else EventQueue.invokeAndWait(open)
    return result?.getOrNull().orEmpty()
}
