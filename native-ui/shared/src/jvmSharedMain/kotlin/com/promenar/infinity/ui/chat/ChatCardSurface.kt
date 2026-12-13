package com.promenar.infinity.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.interactive_async_badge
import com.promenar.infinity.resources.interactive_async_badge_idle
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.stringResource

/**
 * 会话与检视器原子卡片共用的熏黑表面令牌：
 * 深色模式下统一落到黑曜石纵深容器、内嵌凹槽与芯片令牌，与全站浮岛和审批卡一致；
 * 浅色模式自动回退到 Material 3 浅色容器色阶。
 */
@Composable
internal fun isChatDarkSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
internal fun chatCardContainerColor(): Color =
    if (isChatDarkSurface()) InfinityObsidianDialogContainer else MaterialTheme.colorScheme.surfaceContainerLow

@Composable
internal fun chatCardWellColor(): Color =
    if (isChatDarkSurface()) InfinityObsidianSolidContainer else MaterialTheme.colorScheme.surfaceContainerLowest

@Composable
internal fun chatCardChipColor(): Color =
    if (isChatDarkSurface()) InfinityObsidianDialogChip else MaterialTheme.colorScheme.surfaceContainerHigh

@Composable
internal fun chatCardBorderColor(darkAlpha: Float = 0.55f, lightAlpha: Float = 0.6f): Color =
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isChatDarkSurface()) darkAlpha else lightAlpha)

/** 异步非阻塞交互卡的状态徽章：按 Agent 运行中/空闲态分别提示继续运行或提交后自动继续。 */
@Composable
internal fun InteractiveAsyncBadge(
    agentRunning: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = chatCardChipColor(),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.testTag("CHAT_INTERACTIVE_ASYNC_BADGE"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = stringResource(
                    if (agentRunning) Res.string.interactive_async_badge else Res.string.interactive_async_badge_idle,
                ),
                style = InfinityTypography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 点击提交交互卡后 0ms 呈现的紧凑过渡条，消除落盘与模型续跑之间的假死体感。 */
@Composable
internal fun InteractiveSubmissionProgressCard(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfinityShapeTokens.Field,
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("CHAT_INTERACTIVE_SUBMITTING_CARD"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfinityCircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                summary?.takeIf(String::isNotBlank)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
