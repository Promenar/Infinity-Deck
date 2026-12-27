package com.promenar.infinity.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.promenar.infinity.resources.*
import org.jetbrains.compose.resources.stringResource

/** 保留各币种和未知费用分组，不折算、不并入 Token 费用。 */
internal fun LazyListScope.usageMedia(state: TokenStatsState, onFailure: @Composable () -> Unit) {
    item("media") {
        Column(usageItem()) {
            UsageHeading(stringResource(Res.string.media_usage_title), stringResource(Res.string.usage_currencies))
            if (state.mediaUsageUnavailable) {
                onFailure()
            } else if (state.mediaUsage.isEmpty()) {
                UsageText(stringResource(Res.string.usage_empty_media), 13, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    items(state.mediaUsage.size, key = { "media-$it" }) { index ->
        val row = state.mediaUsage[index]
        Column(usageItem()) {
            UsageListRow(
                name = row.modelId,
                info = listOf(row.providerId, stringResource(Res.string.media_usage_tasks, row.tasks)),
                value = row.knownCost?.let { "${it.amount.stripTrailingZeros().toPlainString()} ${it.currency}" }
                    ?: stringResource(Res.string.media_usage_unknown),
                brand = row.modelId,
            )
        }
    }
}
