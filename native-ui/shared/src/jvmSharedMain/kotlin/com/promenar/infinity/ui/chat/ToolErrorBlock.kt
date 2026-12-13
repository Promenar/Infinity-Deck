package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_step_collapse_all
import com.promenar.infinity.resources.chat_step_expand_all
import com.promenar.infinity.resources.chat_tool_agent_guidance_header
import com.promenar.infinity.resources.chat_tool_agent_guidance_toggle
import com.promenar.infinity.resources.chat_tool_error_title
import com.promenar.infinity.resources.run_mode_user_missing_command_package
import com.promenar.infinity.resources.run_mode_user_missing_command_search
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import org.jetbrains.compose.resources.stringResource

private const val MESSAGE_COLLAPSED_LINES = 4
private const val DETAILS_COLLAPSED_LINES = 6

/**
 * 工具失败详情：与参数块同形、以错误色低透明度着色的底板，深浅主题都不压过正文。标题行表达失败并列出错误码类标签，
 * 主正文展示面向用户的故障原因，命令输出用等宽小字，面向模型的纠偏提示默认折叠收纳在独立胶囊控件内按需展开。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ToolErrorBlock(
    content: String,
    initialGuidanceExpanded: Boolean = false,
) {
    val error = remember(content) { toolErrorPresentation(content) }
    val displayMessage = when (val missing = error.missingCommand) {
        null -> error.message
        else -> {
            val pkg = error.suggestedPackage
            if (pkg != null) {
                stringResource(Res.string.run_mode_user_missing_command_package, missing, pkg)
            } else {
                stringResource(Res.string.run_mode_user_missing_command_search, missing)
            }
        }
    }
    var expanded by rememberSaveable(content) { mutableStateOf(false) }
    var guidanceExpanded by rememberSaveable(content, initialGuidanceExpanded) { mutableStateOf(initialGuidanceExpanded) }
    var messageOverflows by remember(content) { mutableStateOf(false) }
    var detailsOverflow by remember(content) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val animationsEnabled = rememberAnimationsEnabled()
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(colors.error.copy(alpha = 0.08f), InfinityShapeTokens.Small)
            .padding(10.dp)
            .testTag("CHAT_TOOL_ERROR"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfinityTagScrollRow(spacing = 6.dp) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(16.dp))
            Text(
                stringResource(Res.string.chat_tool_error_title),
                style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.error,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            for (tag in error.tags) {
                Text(
                    tag,
                    style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace, fontSize = 11.sp),
                    color = colors.error,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.background(colors.error.copy(alpha = 0.14f), InfinityShapeTokens.XSmall)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        if (displayMessage.isNotBlank()) {
            Text(
                displayMessage,
                style = InfinityTypography.bodySmall.forReading(),
                color = colors.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else MESSAGE_COLLAPSED_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) messageOverflows = it.hasVisualOverflow },
                modifier = Modifier.testTag("CHAT_TOOL_ERROR_MESSAGE"),
            )
        }
        val details = error.details
        if (details != null) {
            Text(
                details,
                style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                color = colors.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else DETAILS_COLLAPSED_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) detailsOverflow = it.hasVisualOverflow },
                modifier = Modifier.fillMaxWidth()
                    .background(colors.surfaceContainerLow, RoundedCornerShape(6.dp))
                    .padding(8.dp)
                    .testTag("CHAT_TOOL_ERROR_DETAILS"),
            )
        }
        if (messageOverflows || detailsOverflow || expanded) {
            ChatExpandLink(
                text = stringResource(if (expanded) Res.string.chat_step_collapse_all else Res.string.chat_step_expand_all),
                expanded = expanded,
                onClick = { expanded = !expanded },
                modifier = Modifier.testTag("CHAT_TOOL_EXPAND_ALL"),
            )
        }
        val guidance = error.agentGuidance?.takeIf(String::isNotBlank)
        if (guidance != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = {
                        val next = !guidanceExpanded
                        haptics.toggle(next)
                        guidanceExpanded = next
                    },
                    shape = CircleShape,
                    color = colors.surfaceContainerHigh.copy(alpha = 0.65f),
                    border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.8f)),
                    modifier = Modifier.heightIn(min = 32.dp).testTag("CHAT_TOOL_AGENT_GUIDANCE_TOGGLE"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(Res.string.chat_tool_agent_guidance_toggle),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            if (guidanceExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = guidanceExpanded,
                    enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                    exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainerLow.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("CHAT_TOOL_AGENT_GUIDANCE"),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.chat_tool_agent_guidance_header),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = guidance,
                            style = InfinityTypography.bodySmall.forReading(),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
