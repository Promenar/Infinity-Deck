package com.promenar.infinity.ui.rag

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_jit_fallback_title
import com.promenar.infinity.resources.kg_jit_seed_threshold
import com.promenar.infinity.resources.kg_node_limit
import com.promenar.infinity.resources.kg_path_limit
import com.promenar.infinity.resources.kg_retrieval_hops
import com.promenar.infinity.resources.kg_seed_limit
import com.promenar.infinity.resources.settings_retrieval_jit_short
import com.promenar.infinity.resources.settings_retrieval_kg_calls_title
import com.promenar.infinity.resources.settings_retrieval_kg_concurrency_title
import com.promenar.infinity.resources.settings_retrieval_kg_confirm_title
import com.promenar.infinity.resources.settings_retrieval_kg_context_title
import com.promenar.infinity.resources.settings_retrieval_kg_duration_title
import com.promenar.infinity.resources.settings_retrieval_kg_gleaning_title
import com.promenar.infinity.resources.settings_retrieval_kg_output_title
import com.promenar.infinity.resources.settings_retrieval_kg_request_output_title
import com.promenar.infinity.resources.settings_retrieval_kg_window_title
import com.promenar.infinity.ui.common.InfinityNumericSetting
import com.promenar.infinity.ui.common.SettingsToggle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 图谱检索参数行，放在“调试与高级 › 高级参数 › 图谱检索”下。 */
@Composable
internal fun ColumnScope.KgRetrievalRows(
    config: RagConfiguration,
    onChanged: (RagConfiguration.() -> RagConfiguration) -> Unit,
) {
    SettingsToggle(
        title = stringResource(Res.string.kg_jit_fallback_title),
        description = stringResource(Res.string.settings_retrieval_jit_short),
        checked = config.kgJitFallbackEnabled,
        onCheckedChange = { value -> onChanged { copy(kgJitFallbackEnabled = value) } },
        modifier = Modifier.testTag("kg_jit_fallback_toggle"),
        switchModifier = Modifier.testTag("kg_jit_fallback_switch"),
    )
    RetrievalStepperSetting(
        title = stringResource(Res.string.kg_retrieval_hops),
        value = config.kgRetrievalHops,
        range = 1..2,
        onValueChange = { value -> onChanged { copy(kgRetrievalHops = value) } },
    )
    KgIntegerSetting(Res.string.kg_seed_limit, config.kgMaxSeeds, 1, 32, 12, listOf(1, 8, 12, 16, 32)) { value ->
        onChanged { copy(kgMaxSeeds = value) }
    }
    KgIntegerSetting(Res.string.kg_node_limit, config.kgMaxNodes, 2, 256, 64, listOf(2, 32, 64, 128, 256)) { value ->
        onChanged { copy(kgMaxNodes = value) }
    }
    KgIntegerSetting(Res.string.kg_path_limit, config.kgMaxEdges, 1, 32, 24, listOf(1, 8, 16, 24, 32)) { value ->
        onChanged { copy(kgMaxEdges = value) }
    }
    KgIntegerSetting(Res.string.settings_retrieval_kg_context_title, config.kgContextMaxTokens, 128, 16384, 2048, listOf(128, 1024, 2048, 8192, 16384)) { value ->
        onChanged { copy(kgContextMaxTokens = value) }
    }
    KgIntegerSetting(Res.string.kg_jit_seed_threshold, config.kgJitMinSeeds, 1, 32, 2, listOf(1, 2, 8, 16, 32)) { value ->
        onChanged { copy(kgJitMinSeeds = value) }
    }
}

/** 图谱抽取的窗口切分、并发与补抽轮数；窗口长度会按图谱模型的上下文与输出上限自动收窄。 */
@Composable
internal fun ColumnScope.KgWindowRows(
    config: RagConfiguration,
    onChanged: (RagConfiguration.() -> RagConfiguration) -> Unit,
) {
    KgIntegerSetting(Res.string.settings_retrieval_kg_window_title, config.kgWindowChars, 2000, 128000, 16000, listOf(4000, 8000, 16000, 32000, 64000, 128000)) { value ->
        onChanged { copy(kgWindowChars = value) }
    }
    RetrievalStepperSetting(
        title = stringResource(Res.string.settings_retrieval_kg_concurrency_title),
        value = config.kgConcurrency,
        range = 1..8,
        onValueChange = { value -> onChanged { copy(kgConcurrency = value) } },
    )
    RetrievalStepperSetting(
        title = stringResource(Res.string.settings_retrieval_kg_gleaning_title),
        value = config.kgGleaningPasses,
        range = 0..2,
        onValueChange = { value -> onChanged { copy(kgGleaningPasses = value) } },
    )
}

/** 单个文档的图谱抽取预算，显示的是配置中的当前值（默认值即代码默认值）。 */
@Composable
internal fun ColumnScope.KgBudgetRows(
    config: RagConfiguration,
    onChanged: (RagConfiguration.() -> RagConfiguration) -> Unit,
) {
    KgIntegerSetting(Res.string.settings_retrieval_kg_calls_title, config.kgMaxCalls, 1, 1024, 64, listOf(1, 16, 64, 256, 1024)) { value ->
        onChanged { copy(kgMaxCalls = value) }
    }
    KgIntegerSetting(Res.string.settings_retrieval_kg_output_title, config.kgMaxOutputTokens, 256, 1048576, 262144, listOf(8192, 65536, 262144, 524288, 1048576)) { value ->
        onChanged { copy(kgMaxOutputTokens = value) }
    }
    KgIntegerSetting(Res.string.settings_retrieval_kg_request_output_title, config.kgRequestMaxOutputTokens, 128, 65536, 16384, listOf(2048, 4096, 8192, 16384, 32768, 65536)) { value ->
        onChanged { copy(kgRequestMaxOutputTokens = value) }
    }
    KgIntegerSetting(Res.string.settings_retrieval_kg_duration_title, config.kgMaxDurationSeconds, 5, 3600, 600, listOf(60, 180, 600, 1800, 3600)) { value ->
        onChanged { copy(kgMaxDurationSeconds = value) }
    }
    KgIntegerSetting(Res.string.settings_retrieval_kg_confirm_title, config.kgLargeDocumentConfirmCalls, 1, 128, 16, listOf(1, 8, 16, 32, 128)) { value ->
        onChanged { copy(kgLargeDocumentConfirmCalls = value) }
    }
}

@Composable
private fun KgIntegerSetting(
    label: StringResource,
    value: Int,
    min: Int,
    max: Int,
    defaultValue: Int,
    presets: List<Int>,
    onChanged: (Int) -> Unit,
) {
    InfinityNumericSetting(
        title = stringResource(label),
        value = value,
        spec = retrievalIntegerSpec(min, max, defaultValue, presets),
        onValueChange = { onChanged(it.toInt()) },
    )
}
