package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.promenar.infinity.ui.common.network.ModelNetworkBadge
import com.promenar.infinity.ui.common.network.toLight

/** Android 尚未迁移页面传入 `networkBadge: ModelNetworkBadge?` 时的薄兼容重载。 */
@Composable
fun ModelSelectionListItem(
    model: ModelSelectionUiModel,
    selected: Boolean,
    onClick: () -> Unit,
    networkBadge: ModelNetworkBadge?,
    modifier: Modifier = Modifier,
    groupIndex: Int? = null,
    groupSize: Int = 1,
) {
    ModelSelectionListItem(
        model = model,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        networkLight = networkBadge?.toLight(),
        groupIndex = groupIndex,
        groupSize = groupSize,
    )
}
