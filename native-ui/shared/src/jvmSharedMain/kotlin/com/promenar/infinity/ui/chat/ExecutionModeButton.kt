package com.promenar.infinity.ui.chat

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_execution_mode_cd
import com.promenar.infinity.resources.chat_execution_mode_full_access_hint
import com.promenar.infinity.resources.chat_execution_mode_jump_label
import com.promenar.infinity.resources.chat_execution_mode_menu_label
import com.promenar.infinity.resources.chat_execution_mode_pending_cd
import com.promenar.infinity.resources.chat_execution_mode_timed_cd
import com.promenar.infinity.resources.chat_execution_mode_workspace_hint
import com.promenar.infinity.resources.chat_timed_grant_active
import com.promenar.infinity.resources.chat_timed_grant_command
import com.promenar.infinity.resources.chat_timed_grant_delete
import com.promenar.infinity.resources.chat_timed_grant_linux_rootfs
import com.promenar.infinity.resources.chat_timed_grant_outside_workspace
import com.promenar.infinity.resources.chat_timed_grant_revoke
import com.promenar.infinity.resources.chat_timed_grant_skills
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.promenar.infinity.ui.renderer.infinityMarkdownPlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.ExecutionMode
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.motion.slowBlink
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay

/** 输入栏上显示的一项限时免审批：类别名称与到期时间（epoch 毫秒）。 */
data class TimedGrantDisplay(val label: String, val expiresAtMillis: Long)

/**
 * 浮岛工具行上的执行模式切换：只显示盾牌图标，完全访问时换成警示图标与第三色，点按或长按弹出两种模式。
 * 有限时免审批时图标右上角加主色圆点，菜单底部列出各类别剩余分钟并可恢复逐次审批。
 * 有 [pendingApprovals] 项待批准时盾牌整块填成警示色、与运行坞点阵屏的“!”同步慢闪，中间显示数量；
 * 此时点按跳到最早的审批卡（[onJumpToApproval]），长按才弹出模式菜单。
 */
@Composable
internal fun ExecutionModeButton(
    mode: ExecutionMode,
    onSelect: (ExecutionMode) -> Unit,
    modifier: Modifier = Modifier,
    timedGrants: List<TimedGrantDisplay> = emptyList(),
    onRevokeTimedGrants: () -> Unit = {},
    pendingApprovals: Int = 0,
    onJumpToApproval: () -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    val modeDescription = stringResource(Res.string.chat_execution_mode_cd, stringResource(mode.labelResource))
    val pending = pendingApprovals > 0
    val description = when {
        pending -> stringResource(Res.string.chat_execution_mode_pending_cd, pendingApprovals)
        timedGrants.isEmpty() -> modeDescription
        else -> stringResource(Res.string.chat_execution_mode_timed_cd, modeDescription)
    }
    // 只在菜单打开时每 10 秒刷新剩余分钟；到期项由上游流移除。
    val now by produceState(System.currentTimeMillis(), expanded, timedGrants) {
        value = System.currentTimeMillis()
        while (expanded && timedGrants.isNotEmpty()) {
            delay(10_000)
            value = System.currentTimeMillis()
        }
    }
    val haptics = LocalInfinityHaptics.current
    val openMenu = { haptics.perform(InfinityHapticEvent.SELECTION); expanded = true }
    Box(modifier) {
        ChatCompactIconButton(
            onClick = if (pending) ({ haptics.perform(InfinityHapticEvent.SELECTION); onJumpToApproval() }) else openMenu,
            onLongClick = openMenu,
            onClickLabel = stringResource(if (pending) Res.string.chat_execution_mode_jump_label else Res.string.chat_execution_mode_menu_label),
            onLongClickLabel = stringResource(Res.string.chat_execution_mode_menu_label),
            modifier = Modifier
                .semantics { contentDescription = description }
                .testTag(UiTags.CHAT_EXECUTION_MODE),
        ) {
            if (pending) {
                PendingApprovalShield(pendingApprovals)
            } else {
                Icon(
                    imageVector = mode.icon(),
                    contentDescription = null,
                    tint = mode.tint(),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (timedGrants.isNotEmpty() && !pending) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-8).dp, y = 8.dp)
                        .size(7.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
        InfinityDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ExecutionMode.entries.forEach { option ->
                InfinityMenuItem(
                    text = {
                        // 浮层只放标题和一行短说明，完整解释在“Agent 可达范围”面板；说明须短到菜单宽度内放得下一行。
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(option.labelResource),
                                style = InfinityTypography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(option.hintRes()),
                                style = InfinityTypography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    leadingIcon = { Icon(option.icon(), contentDescription = null, tint = option.tint()) },
                    trailingIcon = if (option == mode) ({ Icon(Icons.Rounded.Check, contentDescription = null) }) else null,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    haptic = InfinityHapticEvent.SELECTION.takeIf { option != mode },
                    onClick = {
                        expanded = false
                        if (option != mode) onSelect(option)
                    },
                    modifier = Modifier.testTag("${UiTags.CHAT_EXECUTION_MODE}_${option.name.lowercase()}"),
                )
            }
            if (timedGrants.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                timedGrants.forEach { grant ->
                    val minutes = ((grant.expiresAtMillis - now + 59_999) / 60_000).coerceIn(1, 10).toInt()
                    // 状态行不可点，不用菜单项，避免禁用态把文字压暗。
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 图标尺寸与间距同菜单项（24dp + 14dp），文字与上下菜单项左对齐。
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Text(
                            stringResource(Res.string.chat_timed_grant_active, grant.label, minutes),
                            style = InfinityTypography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                }
                InfinityMenuItem(
                    text = {
                        Text(
                            stringResource(Res.string.chat_timed_grant_revoke),
                            style = InfinityTypography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.TimerOff, contentDescription = null) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    haptic = InfinityHapticEvent.SELECTION,
                    onClick = {
                        expanded = false
                        onRevokeTimedGrants()
                    },
                    modifier = Modifier.testTag(UiTags.CHAT_TIMED_GRANT_REVOKE),
                )
            }
        }
    }
}

/**
 * 待批准时的盾牌：整块填成警示色，透明度随浮岛时钟按审批慢闪（[slowBlink]）变化，与运行坞点阵屏的“!”同拍；
 * 中间是数量，两位数时字号由 10 缩到 7.5 并收紧字距，超过 99 显示“99”。字号按 dp 换算，不随系统字号放大，数字不会溢出盾牌。
 */
@Composable
private fun PendingApprovalShield(count: Int) {
    val glow = LocalComposerGlow.current
    val density = LocalDensity.current
    val shown = count.coerceAtMost(99).toString()
    val twoDigits = shown.length > 1
    val fill = MaterialTheme.infinityDomainColors.warning
    val onFill = MaterialTheme.infinityDomainColors.onWarning
    val textStyle = with(density) {
        InfinityTypography.labelSmall.copy(
            fontSize = (if (twoDigits) 7.5.dp else 10.dp).toSp(),
            letterSpacing = (if (twoDigits) (-0.4).dp else 0.dp).toSp(),
            lineHeight = 10.dp.toSp(),
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
            platformStyle = infinityMarkdownPlatformTextStyle(),
        )
    }
    Box(
        Modifier
            .size(24.dp)
            .graphicsLayer { alpha = glow?.let { 0.4f + 0.6f * slowBlink(it.timeSeconds) } ?: 1f }
            .testTag(UiTags.CHAT_EXECUTION_MODE_PENDING),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = fill, modifier = Modifier.size(24.dp))
        // 盾牌下半收窄，数字略向上放在盾面最宽处。
        Text(shown, style = textStyle, color = onFill, maxLines = 1, softWrap = false, modifier = Modifier.offset(y = (-1).dp))
    }
}

private fun ExecutionMode.hintRes(): StringResource = when (this) {
    ExecutionMode.WORKSPACE -> Res.string.chat_execution_mode_workspace_hint
    ExecutionMode.FULL_ACCESS -> Res.string.chat_execution_mode_full_access_hint
    else -> Res.string.chat_execution_mode_workspace_hint
}

private fun ExecutionMode.icon(): ImageVector = when (this) {
    ExecutionMode.WORKSPACE -> Icons.Outlined.GppGood
    ExecutionMode.FULL_ACCESS -> Icons.Rounded.GppMaybe
    else -> Icons.Outlined.GppGood
}

@Composable
private fun ExecutionMode.tint() = when (this) {
    ExecutionMode.WORKSPACE -> MaterialTheme.colorScheme.onSurfaceVariant
    ExecutionMode.FULL_ACCESS -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** 限时免审批类别在界面上的名称，审批卡按钮与盾牌菜单共用。 */
@Composable
internal fun timedGrantLabel(category: com.promenar.infinity.domain.tool.ApprovalGrantCategory): String = stringResource(
    when (category) {
        com.promenar.infinity.domain.tool.ApprovalGrantCategory.SKILLS -> Res.string.chat_timed_grant_skills
        com.promenar.infinity.domain.tool.ApprovalGrantCategory.COMMAND -> Res.string.chat_timed_grant_command
        com.promenar.infinity.domain.tool.ApprovalGrantCategory.LINUX_ROOTFS -> Res.string.chat_timed_grant_linux_rootfs
        com.promenar.infinity.domain.tool.ApprovalGrantCategory.OUTSIDE_WORKSPACE -> Res.string.chat_timed_grant_outside_workspace
        com.promenar.infinity.domain.tool.ApprovalGrantCategory.DELETE -> Res.string.chat_timed_grant_delete
    },
)
