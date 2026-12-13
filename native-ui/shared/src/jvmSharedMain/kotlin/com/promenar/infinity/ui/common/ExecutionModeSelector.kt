package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

expect enum class ExecutionMode {
    WORKSPACE,
    FULL_ACCESS,
    ;

    val labelResource: StringResource
    val descriptionResource: StringResource
}

/** 执行模式是保存下来的互斥取值，用等分整行的分段滑块。 */
@Composable
fun ExecutionModeSelector(
    selected: ExecutionMode,
    onSelect: (ExecutionMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    InfinitySegmentedControl(
        segments = ExecutionMode.entries.map { InfinitySegment(it, stringResource(it.labelResource)) },
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
        fillWidth = true,
    )
}
