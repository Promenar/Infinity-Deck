package com.promenar.infinity.ui.rag.components

import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMarqueeLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal data class IndexingProgressAccessibility(
    val progress: Float,
    val assertive: Boolean,
    val showProgress: Boolean,
)

internal fun resolveIndexingProgressAccessibility(
    progress: Float,
    isError: Boolean,
): IndexingProgressAccessibility = IndexingProgressAccessibility(
    progress = progress.coerceIn(0f, 1f),
    assertive = isError,
    showProgress = !isError,
)

@Composable
fun IndexingProgressBar(
    progress: Float,
    statusText: String,
    subStatusText: String? = null,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val accessibility = resolveIndexingProgressAccessibility(progress, isError)
    val colors = MaterialTheme.colorScheme
    val accentColor = if (isError) colors.error else colors.primary
    val containerColor = if (isError) colors.errorContainer else colors.surfaceContainerLow
    val contentColor = if (isError) colors.onErrorContainer else colors.onSurface

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                liveRegion = if (accessibility.assertive) {
                    LiveRegionMode.Assertive
                } else {
                    LiveRegionMode.Polite
                }
                stateDescription = statusText
                if (accessibility.showProgress) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = accessibility.progress,
                        range = 0f..1f,
                    )
                }
            },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isError) {
                        Text(
                            text = statusText,
                            modifier = Modifier.clearAndSetSemantics { },
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (!subStatusText.isNullOrBlank()) {
                            Text(
                                text = subStatusText,
                                modifier = Modifier.clearAndSetSemantics { },
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor,
                            )
                        }
                    } else {
                        InfinityMarqueeLine(Modifier.fillMaxWidth()) {
                            Text(
                                text = statusText,
                                modifier = Modifier.clearAndSetSemantics { },
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (!subStatusText.isNullOrBlank()) {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    text = subStatusText,
                                    modifier = Modifier.clearAndSetSemantics { },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                if (accessibility.showProgress) {
                    Text(
                        text = "${(accessibility.progress * 100).toInt()}%",
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .clearAndSetSemantics { },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = InfinityMonospace,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (accessibility.showProgress) {
                InfinityLinearProgressIndicator(
                    progress = { accessibility.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clearAndSetSemantics { },
                    color = accentColor,
                    trackColor = colors.surfaceContainerHighest,
                )
            }
        }
    }
}
