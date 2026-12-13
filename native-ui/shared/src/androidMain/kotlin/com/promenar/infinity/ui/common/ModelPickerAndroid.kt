package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.promenar.infinity.ui.common.network.NetworkLightsState
import com.promenar.infinity.ui.common.network.toUiState

/** Android 尚未迁移页面传入 `networkLights: NetworkLightsState?` 时的薄兼容重载。 */
@Composable
fun ModelPicker(
    show: Boolean,
    onDismiss: () -> Unit,
    onSelect: (modelId: String, modelName: String) -> Unit,
    networkLights: NetworkLightsState?,
    currentModelId: String = "",
    models: List<ModelSelectionUiModel> = emptyList(),
    title: String? = null,
    filterTag: String? = null,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    onRetryTailscale: (() -> Unit)? = null,
) {
    ModelPicker(
        show = show,
        onDismiss = onDismiss,
        onSelect = onSelect,
        currentModelId = currentModelId,
        models = models,
        title = title,
        filterTag = filterTag,
        onOpenTailscaleSettings = onOpenTailscaleSettings,
        networkLightsUi = networkLights?.toUiState(),
        onRetryTailscale = onRetryTailscale,
    )
}

/** Android 截图与实验室传入 `networkLights: NetworkLightsState?` 时的薄兼容重载。 */
@Composable
internal fun ModelPickerSheetContent(
    title: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    models: List<ModelSelectionUiModel>,
    currentModelId: String,
    onSelect: (modelId: String, modelName: String) -> Unit,
    networkLights: NetworkLightsState?,
    modifier: Modifier = Modifier,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    onRetryTailscale: (() -> Unit)? = null,
) {
    ModelPickerSheetContent(
        title = title,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        models = models,
        currentModelId = currentModelId,
        onSelect = onSelect,
        modifier = modifier,
        networkLightsUi = networkLights?.toUiState(),
        onOpenTailscaleSettings = onOpenTailscaleSettings,
        onRetryTailscale = onRetryTailscale,
    )
}
