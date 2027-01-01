package com.promenar.infinity.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_settings_default
import com.promenar.infinity.resources.media_settings_empty
import com.promenar.infinity.resources.media_settings_providers_and_hosts
import com.promenar.infinity.resources.media_settings_title
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MediaModelsScreenContent(
    state: MediaSettingsUiState,
    onBack: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onMoveUp: (MediaGroup, String) -> Unit = { _, _ -> },
    onOpen: (MediaChannelRow) -> Unit = {},
    onProviders: () -> Unit = {},
    onRetry: () -> Unit = {},
    selectedModelId: String? = null,
) {
    MediaSettingsPage(stringResource(Res.string.media_settings_title), onBack) {
        MediaOperationState(state, onRetry)
        val groups = state.groups
        MediaGroup.entries.forEach { group ->
            InfinitySettingsSection(title = mediaGroupLabel(group)) {
                val rows = groups[group].orEmpty()
                if (state.loaded && rows.isEmpty()) MediaNotice(stringResource(Res.string.media_settings_empty))
                rows.forEachIndexed { index, row ->
                    if (index > 0) InfinityGroupDivider()
                    val canOpen = row.modelId != null ||
                        row.templateId != null ||
                        (row.workflowHostId != null && row.workflowId != null)
                    InfinitySettingsItem(
                        title = row.name,
                        subtitleSegments = channelDescriptionSegments(row),
                        singleLineTitle = true,
                        subtitleMaxLines = 1,
                        modifier = Modifier.mediaObjectSelection(selectedModelId?.let { it == row.modelId }),
                        showChevron = canOpen && (selectedModelId == null || row.modelId == null),
                        enabled = canOpen,
                        onClick = { onOpen(row) },
                        trailingContent = if (row.isDefault) ({
                            ProductionStatusChip(
                                stringResource(Res.string.media_settings_default),
                                ProductionTone.INFO,
                            )
                        }) else null,
                    )
                }
            }
        }
        InfinitySettingsSection(title = stringResource(Res.string.media_settings_providers_and_hosts)) {
            InfinitySettingsItem(
                icon = Icons.Rounded.Hub,
                title = stringResource(Res.string.media_settings_providers_and_hosts),
                onClick = onProviders,
                showChevron = true,
            )
        }
    }
}
