package com.promenar.infinity.ui.rag.components

import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMarqueeLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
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
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val errorAccent = if (dark) domain.ragError else colors.error

    // 无副文案的错误态直接复用全站统一低饱和状态条，同时保留单一无障碍播报语义。
    if (isError && subStatusText.isNullOrBlank()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Assertive
                    stateDescription = statusText
                },
        ) {
            InfinityStatusStrip(
                kind = InfinityStatusKind.Error,
                message = statusText,
            )
        }
        return
    }

    val accentColor = if (isError) errorAccent else colors.primary
    val containerColor = if (isError) errorAccent.copy(alpha = if (dark) 0.11f else 0.07f) else colors.surfaceContainerLow
    val borderStroke = if (isError) BorderStroke(0.75.dp, errorAccent.copy(alpha = if (dark) 0.28f else 0.24f)) else null
    val contentColor = colors.onSurface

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
        shape = InfinityShapeTokens.Medium,
        color = containerColor,
        contentColor = contentColor,
        border = borderStroke,
    ) {
        Column(
            modifier = Modifier.padding(if (isError) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isError) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween,
                verticalAlignment = if (isError) Alignment.Top else Alignment.CenterVertically,
            ) {
                if (isError) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(17.dp)
                            .clearAndSetSemantics { },
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isError) {
                        Text(
                            text = statusText,
                            modifier = Modifier.clearAndSetSemantics { },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface,
                        )
                        if (!subStatusText.isNullOrBlank()) {
                            Text(
                                text = subStatusText,
                                modifier = Modifier.clearAndSetSemantics { },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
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
