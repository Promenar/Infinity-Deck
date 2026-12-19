package com.promenar.infinity.ui.rag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_retrieval_strategy_expansion
import com.promenar.infinity.resources.agent_retrieval_strategy_hyde
import com.promenar.infinity.resources.agent_retrieval_strategy_label
import com.promenar.infinity.resources.agent_retrieval_strategy_multi
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinityStepperSetting
import com.promenar.infinity.ui.common.NumericSettingKind
import com.promenar.infinity.ui.common.NumericSettingSpec
import com.promenar.infinity.ui.common.infinityMenuHost
import org.jetbrains.compose.resources.stringResource

/** 检索设置页共用的步进、策略选择与数值规格，全局“调试与高级”与智能体检索页都在用。 */
@Composable
internal fun RetrievalStepperSetting(
    title: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
) {
    InfinityStepperSetting(
        title = title,
        description = description,
        value = value.toString(),
        onDecrease = { onValueChange((value - 1).coerceIn(range)) },
        onIncrease = { onValueChange((value + 1).coerceIn(range)) },
        modifier = modifier,
        canDecrease = value > range.first,
        canIncrease = value < range.last,
        enabled = enabled,
    )
}

@Composable
internal fun RetrievalStrategySetting(
    strategy: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean = true,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val options = listOf(
        "hyde" to stringResource(Res.string.agent_retrieval_strategy_hyde),
        "multi-query" to stringResource(Res.string.agent_retrieval_strategy_multi),
        "expansion" to stringResource(Res.string.agent_retrieval_strategy_expansion),
    )
    val currentLabel = options.firstOrNull { it.first == strategy }?.second ?: strategy
    val effectiveExpanded = menuOpen && enabled
    // 3 项闭合检索增强策略采用行尾贴合下拉选单，点选即生效关闭。
    InfinitySettingsItem(
        title = stringResource(Res.string.agent_retrieval_strategy_label),
        onClick = { menuOpen = true },
        enabled = enabled,
        modifier = Modifier
            .infinityMenuHost(active = effectiveExpanded)
            .semantics { stateDescription = currentLabel },
        trailingContent = {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                        Text(
                            text = currentLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityDropdownMenu(
                    expanded = effectiveExpanded,
                    onDismissRequest = { menuOpen = false },
                    alignToAnchorEnd = true,
                ) {
                    options.forEach { (id, label) ->
                        val icon = when (id) {
                            "hyde" -> Icons.Rounded.Psychology
                            "multi-query" -> Icons.Rounded.Hub
                            else -> Icons.Rounded.AutoAwesome
                        }
                        InfinityMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                            selected = strategy == id,
                            onClick = {
                                onValueChange(id)
                                menuOpen = false
                            },
                        )
                    }
                }
            }
        },
    )
}

/** 各页保留自身的数值范围和档位；连续参数的 0 步长表示原始无档位滑块。 */
internal object RetrievalSettingSpecs {
    val globalChunkSize = retrievalIntegerSpec(100, 2000, 800, listOf(100, 400, 800, 1200, 1600, 2000), step = 100)
    val globalChunkOverlap = retrievalIntegerSpec(0, 500, 100, listOf(0, 50, 100, 200, 300, 500), step = 50)
    val globalMemoryChunkSize = retrievalIntegerSpec(500, 3000, 1000, listOf(500, 1000, 1500, 2000, 3000), step = 100)
    val extractionTimeout = retrievalIntegerSpec(5, 120, 120, listOf(5, 30, 60, 90, 120))
    val globalMemoryLimit = retrievalIntegerSpec(1, 50, 5, listOf(1, 5, 10, 20, 30, 50))
    val globalDocLimit = retrievalIntegerSpec(1, 50, 8, listOf(1, 5, 8, 10, 20, 50))
    val globalRerankTopK = retrievalIntegerSpec(5, 100, 30, listOf(5, 10, 30, 50, 100))
    val rerankMaxPerCall = retrievalIntegerSpec(8, 200, 100, listOf(8, 32, 64, 100, 200))
    val globalMemoryThreshold = continuousSpec(0.0, 1.0, 0.7, listOf(0.0, 0.5, 0.7, 0.9, 1.0))
    val globalDocThreshold = continuousSpec(0.0, 1.0, 0.45, listOf(0.0, 0.3, 0.45, 0.7, 1.0))
    val globalVectorWeight = continuousSpec(0.0, 100.0, 60.0, listOf(0.0, 25.0, 50.0, 60.0, 100.0), unit = "%", decimalPlaces = 0)
    val globalBm25Boost = continuousSpec(0.5, 2.0, 1.0, listOf(0.5, 1.0, 1.5, 2.0), unit = "×", decimalPlaces = 1)
    val agentChunkSize = retrievalIntegerSpec(100, 2000, 800, listOf(100, 400, 800, 1200, 1600, 2000), step = 50)
    val agentChunkOverlap = retrievalIntegerSpec(0, 500, 100, listOf(0, 50, 100, 200, 300, 500), step = 10)
    val agentMemoryChunk = retrievalIntegerSpec(500, 3000, 1000, listOf(500, 1000, 1500, 2000, 3000), step = 100)
    val agentMemoryThreshold = continuousSpec(50.0, 95.0, 70.0, listOf(50.0, 60.0, 70.0, 80.0, 95.0), step = 5.0, unit = "%", decimalPlaces = 0)
    val agentDocThreshold = continuousSpec(30.0, 80.0, 45.0, listOf(30.0, 45.0, 60.0, 70.0, 80.0), step = 5.0, unit = "%", decimalPlaces = 0)
    val agentRerankTopK = retrievalIntegerSpec(10, 100, 30, listOf(10, 20, 30, 50, 100), step = 5)
    val agentVectorWeight = continuousSpec(0.0, 100.0, 60.0, listOf(0.0, 25.0, 50.0, 60.0, 100.0), step = 5.0, unit = "%", decimalPlaces = 0)
    val agentBm25Boost = continuousSpec(0.5, 2.0, 1.0, listOf(0.5, 1.0, 1.5, 2.0), step = 0.1, unit = "×", decimalPlaces = 1)
}

internal fun retrievalIntegerSpec(
    min: Int,
    max: Int,
    defaultValue: Int,
    presets: List<Int>,
    step: Int = 1,
): NumericSettingSpec = NumericSettingSpec(
    min = min.toDouble(),
    max = max.toDouble(),
    step = step.toDouble(),
    defaultValue = defaultValue.toDouble(),
    presets = presets.map { NumericSettingSpec.Preset(it.toDouble()) },
)

private fun continuousSpec(
    min: Double,
    max: Double,
    defaultValue: Double,
    presets: List<Double>,
    step: Double = 0.0,
    unit: String = "",
    decimalPlaces: Int = 2,
): NumericSettingSpec = NumericSettingSpec(
    min = min,
    max = max,
    step = step,
    defaultValue = defaultValue,
    presets = presets.map { NumericSettingSpec.Preset(it) },
    kind = NumericSettingKind.Continuous,
    unit = unit,
    decimalPlaces = decimalPlaces,
)
