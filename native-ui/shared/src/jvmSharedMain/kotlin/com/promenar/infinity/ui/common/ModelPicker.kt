package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_model_picker_title
import com.promenar.infinity.resources.shared_btn_close
import com.promenar.infinity.ui.common.network.NetworkLightsRow
import com.promenar.infinity.ui.common.network.NetworkLightsUiState
import com.promenar.infinity.ui.common.network.rememberPlatformNetworkLightsUiState
import com.promenar.infinity.ui.common.network.rememberPlatformTailscaleRetry
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPicker(
    show: Boolean,
    onDismiss: () -> Unit,
    onSelect: (modelId: String, modelName: String) -> Unit,
    currentModelId: String = "",
    models: List<ModelSelectionUiModel> = emptyList(),
    title: String? = null,
    filterTag: String? = null,
    /** 所在页面能跳转 Tailscale 设置时传入；为 null 时 Tailscale 灯只在失败时可点（重试）。 */
    onOpenTailscaleSettings: (() -> Unit)? = null,
    /** 跨端网络灯状态；为 null 时读取当前平台网络与内置 Tailscale 的实时状态。 */
    networkLightsUi: NetworkLightsUiState? = null,
    onRetryTailscale: (() -> Unit)? = null,
) {
    if (!show) return
    val lights = networkLightsUi ?: rememberPlatformNetworkLightsUiState()

    var searchQuery by remember(filterTag) { mutableStateOf("") }
    val candidates = remember(models, filterTag) {
        if (filterTag == null) models else models.filter { it.matchesModelPickerFilter(filterTag) }
    }
    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Large,
        contentDragsSheet = false,
    ) {
        ModelPickerSheetContent(
            title = title ?: stringResource(Res.string.common_model_picker_title),
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            models = candidates,
            currentModelId = currentModelId,
            onSelect = onSelect,
            networkLightsUi = lights,
            onOpenTailscaleSettings = onOpenTailscaleSettings,
            onRetryTailscale = onRetryTailscale,
            modifier = Modifier.fillMaxWidth().weight(1f),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun ModelPickerSheetContent(
    title: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    models: List<ModelSelectionUiModel>,
    currentModelId: String,
    onSelect: (modelId: String, modelName: String) -> Unit,
    modifier: Modifier = Modifier,
    networkLightsUi: NetworkLightsUiState? = null,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    onRetryTailscale: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier.testTag("model_picker_sheet")) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val gutter = spectrumGutter(maxWidth, fontScale)
        val titleStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
        val titlePixels = rememberTextMeasurer().measure(title, titleStyle, softWrap = false, maxLines = 1).size.width
        val titleWidth = with(LocalDensity.current) { titlePixels.toDp() }
        // 为网络状态和关闭按钮留位，标题过长时网络灯整体换行。
        val stacked = maxWidth < titleWidth + 278.dp * fontScale
        val lights: @Composable () -> Unit = {
            if (networkLightsUi != null) {
                NetworkLightsRow(
                    state = networkLightsUi,
                    onOpenTailscaleSettings = onOpenTailscaleSettings,
                    onRetryTailscale = onRetryTailscale ?: rememberPlatformTailscaleRetry(),
                )
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(start = gutter, end = 8.dp).heightIn(min = 58.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityHeaderTitle(
                    title, Modifier.weight(1f), style = titleStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!stacked) lights()
                if (onDismiss != null) {
                    InfinityIconButton(Icons.Rounded.Close, stringResource(Res.string.shared_btn_close), onDismiss)
                }
            }
            if (stacked && networkLightsUi != null) {
                InfinityScrollingLine(Modifier.fillMaxWidth().padding(horizontal = gutter)) { lights() }
            }
            SpectrumModelList(
                models = models,
                selectedModelId = currentModelId,
                onSelect = { onSelect(it.selectionId, it.displayName) },
                modifier = Modifier.weight(1f),
                networkLights = networkLightsUi,
                session = false,
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
            )
        }
    }
}

internal fun ModelSelectionUiModel.matchesModelPickerFilter(filterTag: String): Boolean = when (filterTag) {
    "chat" -> isChatSelectionCandidate()
    "multimodal" -> capabilityStates[ModelCapability.VISION_INPUT] == SupportState.SUPPORTED
    "reasoning" -> capabilityStates[ModelCapability.REASONING] == SupportState.SUPPORTED
    "image", "cloud_image" -> workload == ModelWorkload.IMAGE_GENERATION
    "embedding" -> workload == ModelWorkload.EMBEDDING
    "rerank" -> workload == ModelWorkload.RERANK
    "cloud_speech", "speech" -> workload == ModelWorkload.SPEECH
    "cloud_music", "music" -> workload == ModelWorkload.MUSIC
    "cloud_audio" -> workload == ModelWorkload.SPEECH || workload == ModelWorkload.MUSIC
    "audio" -> workload == ModelWorkload.SPEECH || workload == ModelWorkload.MUSIC ||
        capabilityStates[ModelCapability.AUDIO_INPUT] == SupportState.SUPPORTED ||
        capabilityStates[ModelCapability.AUDIO_OUTPUT] == SupportState.SUPPORTED
    "cloud_video" -> workload == ModelWorkload.VIDEO
    "video" -> workload == ModelWorkload.VIDEO ||
        capabilityStates[ModelCapability.VIDEO_INPUT] == SupportState.SUPPORTED
    "vision" -> capabilityStates[ModelCapability.VISION_INPUT] == SupportState.SUPPORTED
    else -> true
}
