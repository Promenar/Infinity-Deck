package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ComposerIslandLights
import com.promenar.infinity.ui.chat.ComposerIslandSurface
import com.promenar.infinity.ui.chat.LocalComposerGlow
import com.promenar.infinity.ui.chat.composerIslandGlow
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.chat.rememberComposerGlowState
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 原型版本：theater-phase-a-proto-v1
 * 涵盖剧场 Phase A 全量新增与重构界面：
 * 1) 回合内极简检索微可视化（运行中 / 正常收起 / 正常展开 / 裁剪降级 / 失败态，严格区分玩家防剧透与导演视角）；
 * 2) 浮岛上方可选「快捷行动选项芯片」（一键发送，不挡自由输入）；
 * 3) 检视器「图谱」页签顶部同步微状态（同步中 / 已同步 / 未配置 / 失败一键重试）与「前情摘要」折叠卡；
 * 4) 检视器「设置」页签：动态上下文预算三档（精简 4K / 自适应 16K / 深度 40K）、三项记忆与玩法开关、世界书语义索引微状态、剧本/模组入口；
 * 5) 房间「剧本 / 模组设定」双区编辑器（公开前提与当前幕次 + 琥珀锁框 GM 幕后真相与世界时间轴/原著惯性）；
 * 6) 世界书词条「可见权限」可视化三选一勾选（全员公开 / 仅 GM / 指定角色）及外屏窄屏实测布局。
 */
private enum class ProtoTraceStatus { RUNNING, OK, DEGRADED, FAILED, UNCONFIGURED }

private data class ProtoTraceDetailLine(
    val icon: ImageVector,
    val source: String,
    val summary: String,
    val status: ProtoTraceStatus = ProtoTraceStatus.OK,
)

private val PhaseACanvas = Color(0xFF050608)
private val PhaseAChrome = Color(0xFF0A0C10)
private val PhaseACard = Color(0xFF101319)
private val PhaseAChip = Color(0xFF171B23)
private val PhaseAHairline = Color(0xFF232936)

@Composable
private fun PhaseAPrototypeShell(content: @Composable () -> Unit) {
    InfinityTheme(darkTheme = true) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = PhaseACanvas,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun PhaseAStatusDot(status: ProtoTraceStatus, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val color = when (status) {
        ProtoTraceStatus.RUNNING -> scheme.primary
        ProtoTraceStatus.OK -> domain.success
        ProtoTraceStatus.DEGRADED -> domain.warning
        ProtoTraceStatus.FAILED -> scheme.error
        ProtoTraceStatus.UNCONFIGURED -> scheme.onSurfaceVariant.copy(alpha = 0.65f)
    }
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun PhaseAMicroBadge(
    text: String,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    icon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.65.dp, accent.copy(alpha = 0.34f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontFeatureSettings = "tnum"),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 极简回合检索微条（不弹窗、不抢戏）：收起仅 24dp 单行微胶囊，点击就地展开 3-4 行紧凑明细。
 */
@Composable
private fun PhaseARetrievalTraceInline(
    status: ProtoTraceStatus,
    summaryText: String,
    expanded: Boolean,
    details: List<ProtoTraceDetailLine> = emptyList(),
    retryLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val borderColor = when (status) {
        ProtoTraceStatus.FAILED -> scheme.error.copy(alpha = 0.42f)
        ProtoTraceStatus.DEGRADED -> domain.warning.copy(alpha = 0.42f)
        ProtoTraceStatus.RUNNING -> scheme.primary.copy(alpha = 0.42f)
        else -> PhaseAHairline
    }
    val pillBg = when (status) {
        ProtoTraceStatus.FAILED -> scheme.error.copy(alpha = 0.08f)
        ProtoTraceStatus.DEGRADED -> domain.warning.copy(alpha = 0.07f)
        ProtoTraceStatus.RUNNING -> scheme.primary.copy(alpha = 0.08f)
        else -> PhaseAChip.copy(alpha = 0.78f)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = pillBg,
                border = BorderStroke(0.65.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PhaseAStatusDot(status)
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                        color = if (status == ProtoTraceStatus.FAILED) scheme.error else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (details.isNotEmpty()) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            if (retryLabel != null) {
                InfinityButton(
                    text = retryLabel,
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Refresh,
                )
            }
        }

        if (expanded && details.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = PhaseAChrome.copy(alpha = 0.88f),
                border = BorderStroke(0.65.dp, PhaseAHairline),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    details.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = line.icon,
                                contentDescription = null,
                                tint = when (line.status) {
                                    ProtoTraceStatus.FAILED -> scheme.error
                                    ProtoTraceStatus.DEGRADED -> domain.warning
                                    ProtoTraceStatus.UNCONFIGURED -> scheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    else -> scheme.primary.copy(alpha = 0.85f)
                                },
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = line.source,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                modifier = Modifier.widthIn(min = 52.dp),
                            )
                            Text(
                                text = line.summary,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = when (line.status) {
                                    ProtoTraceStatus.FAILED -> scheme.error
                                    ProtoTraceStatus.DEGRADED -> domain.warning
                                    ProtoTraceStatus.UNCONFIGURED -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    else -> scheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 浮岛上方的快捷行动选项胶囊条（文字冒险一键分支 + 保留下方自由输入）。
 */
@Composable
private fun PhaseAQuickChoicesStrip(
    choices: List<String>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choices.forEach { choice ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PhaseAChip.copy(alpha = 0.92f),
                border = BorderStroke(0.8.dp, scheme.primary.copy(alpha = 0.36f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = choice,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhaseAFloatingComposer(
    isDirectorView: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val glow = rememberComposerGlowState(generating = false, error = false)
    val material = composerIslandMaterial()
    val motionStyle = LocalInfinityMotionStyles.current.composer

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .composerIslandGlow(glow, material.topHighlight),
        shape = RoundedCornerShape(24.dp),
        color = material.container,
        border = material.border,
        tonalElevation = 0.dp,
    ) {
        CompositionLocalProvider(LocalComposerGlow provides glow) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ComposerIslandSurface(glow, Modifier.matchParentSize())
                ComposerIslandLights(glow, motionStyle, Modifier.matchParentSize())
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("点名：", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        PhaseAMicroBadge("GM", Color(0xFFB39DDB))
                        PhaseAMicroBadge("林雾", scheme.primary)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "2 位在场",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "向全场发言，或点击上方行动选项…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.68f),
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = PhaseAChip,
                            border = BorderStroke(0.75.dp, PhaseAHairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Forum, null, tint = scheme.onSurface, modifier = Modifier.size(14.dp))
                                Text("公开", style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
                                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isDirectorView) scheme.primary.copy(alpha = 0.16f) else PhaseAChip,
                            border = BorderStroke(0.75.dp, if (isDirectorView) scheme.primary.copy(alpha = 0.55f) else PhaseAHairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    if (isDirectorView) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    null,
                                    tint = if (isDirectorView) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    if (isDirectorView) "导演" else "玩家",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isDirectorView) scheme.primary else scheme.onSurface,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = scheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                                Text("映影", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        InfinityIconButton(
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "发送",
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseAInspectorSyncStrip(
    status: ProtoTraceStatus,
    title: String,
    subtitle: String,
    showRetry: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val border = when (status) {
        ProtoTraceStatus.FAILED -> scheme.error.copy(alpha = 0.45f)
        ProtoTraceStatus.RUNNING -> scheme.primary.copy(alpha = 0.45f)
        ProtoTraceStatus.DEGRADED -> domain.warning.copy(alpha = 0.45f)
        else -> PhaseAHairline
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = PhaseACard,
        border = BorderStroke(0.75.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhaseAStatusDot(status)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (status == ProtoTraceStatus.FAILED) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showRetry) {
                InfinityButton(
                    text = "重试",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Refresh,
                )
            } else {
                InfinityIconButton(
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "刷新",
                ) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

// =========================================================================================
// Frame 1: 展开内屏宽屏 · 剧场房内最小可视化 + 快捷行动选项 + 检视器图谱与前情摘要
// =========================================================================================
@Preview(
    name = "Frame1_WideRoom_Observability_Choices_Graph",
    widthDp = 960,
    heightDp = 760,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun PhaseAFrame1_RoomMinimalObservabilityAndChoices() {
    PhaseAPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Row(modifier = Modifier.fillMaxSize()) {
            // 主舞台列
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(PhaseACanvas),
            ) {
                // 顶栏（统一无边框 Ghost）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .background(PhaseAChrome)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, contentDescription = "展开列表") {
                        Icon(Icons.AutoMirrored.Rounded.MenuOpen, null, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("雾港第七夜", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            PhaseAMicroBadge("第二幕 · 沉没木栈桥", scheme.primary, Icons.Rounded.AutoStories)
                            PhaseAMicroBadge("雾港秘闻", domain.success, Icons.AutoMirrored.Rounded.MenuBook)
                            Text("GM 控场", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                    // 后台异步微态指示点（仅同步中/失败时出现，绝不抖动高度）
                    Surface(
                        shape = CircleShape,
                        color = PhaseAChip,
                        border = BorderStroke(0.65.dp, PhaseAHairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            PhaseAStatusDot(ProtoTraceStatus.OK)
                            Text("图谱已同步", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = scheme.onSurfaceVariant)
                        }
                    }
                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, contentDescription = "状态与图谱面板") {
                        Icon(Icons.AutoMirrored.Rounded.ViewSidebar, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                    }
                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, contentDescription = "更多") {
                        Icon(Icons.Rounded.MoreVert, null, modifier = Modifier.size(20.dp))
                    }
                }
                HorizontalDivider(color = PhaseAHairline)

                // 时间线正文区
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // GM 回复：带「展开态」极简检索追踪微条
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(0xFFB39DDB).copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFB39DDB), modifier = Modifier.size(14.dp))
                            }
                            Text("雾之主", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(0xFFB39DDB))
                            PhaseAMicroBadge("GM", Color(0xFFB39DDB))
                        }

                        PhaseARetrievalTraceInline(
                            status = ProtoTraceStatus.OK,
                            summaryText = "世界书 3 · 记忆 4 · 图谱 2",
                            expanded = true,
                            details = listOf(
                                ProtoTraceDetailLine(Icons.AutoMirrored.Rounded.MenuBook, "世界书", "命中 3 条（关键词 2 + 语义 1 · 1,420 / 16,000）"),
                                ProtoTraceDetailLine(Icons.Rounded.Memory, "剧场记忆", "召回 4 条关联回合（已按当前分支与在场视角过滤）"),
                                ProtoTraceDetailLine(Icons.Rounded.Hub, "关系图谱", "命中 2 条 2 跳路径（林雾 → 守护 → 黄铜灯）"),
                                ProtoTraceDetailLine(Icons.Rounded.AutoStories, "外部资料", "未挂载资料库（绑定资料库后自动呈现）", ProtoTraceStatus.UNCONFIGURED),
                            ),
                        )

                        MarkdownText(
                            markdown = "灯塔的淡金光柱横扫而过，潮水已漫过脚踝。黄铜灯的灯油正加速下降，水下传出指甲刮擦木桩的声响。",
                            fontSize = 15,
                            compactSpacing = false,
                        )
                    }

                    // 角色卡（卡片映影）+ 「收起态 + 轻量降级点」检索微条
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = PhaseACard,
                        border = BorderStroke(0.75.dp, PhaseAHairline),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to PhaseACard,
                                        0.62f to PhaseACard,
                                        1.0f to Color(0xFF1A2A3A).copy(alpha = 0.72f),
                                    ),
                                )
                                .padding(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier.size(26.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("林", style = MaterialTheme.typography.labelSmall, color = scheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    Text("林雾", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                                    PhaseAMicroBadge("警觉", scheme.primary)
                                }

                                PhaseARetrievalTraceInline(
                                    status = ProtoTraceStatus.DEGRADED,
                                    summaryText = "世界书 2（截断 1）· 记忆 3 · 图谱 1",
                                    expanded = false,
                                    details = listOf(ProtoTraceDetailLine(Icons.AutoMirrored.Rounded.MenuBook, "世界书", "已按优先级保留 2 条")),
                                )

                                MarkdownText(
                                    markdown = "“油不够了。”她反手扣住你的手腕，目光紧锁浓雾中的灯塔石阶，“它在用你的名字换路——你答应过它什么吗？”",
                                    fontSize = 15,
                                    compactSpacing = false,
                                    modifier = Modifier.padding(end = 24.dp),
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "朗读") {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, modifier = Modifier.size(15.dp))
                                    }
                                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "重说") {
                                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    // 进行中检索阶段极简微态示范
                    PhaseARetrievalTraceInline(
                        status = ProtoTraceStatus.RUNNING,
                        summaryText = "正在检索世界书、角色记忆与关系图谱…",
                        expanded = false,
                    )
                }

                // 快捷行动选项胶囊条 + 原生黑曜石浮岛输入框
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhaseAQuickChoicesStrip(
                        choices = listOf(
                            "扶住林雾，追问灯油与名字的秘密",
                            "俯身借光探查栈桥木缝下的刮擦声",
                            "掏出潮汐怀表核对第七夜钟声时间",
                        ),
                    )
                    PhaseAFloatingComposer(isDirectorView = true)
                }
            }

            // 右侧停靠检视器（图谱 + 前情摘要）
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(PhaseAHairline))
            Column(
                modifier = Modifier
                    .width(310.dp)
                    .fillMaxHeight()
                    .background(PhaseAChrome),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("状态") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("演员") })
                    InfinityFilterChip(
                        selected = true,
                        onClick = {},
                        leadingIcon = { Icon(Icons.Rounded.Hub, null, modifier = Modifier.size(12.dp)) },
                        label = { Text("图谱") },
                    )
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("设置") })
                }
                HorizontalDivider(color = PhaseAHairline)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PhaseAInspectorSyncStrip(
                        status = ProtoTraceStatus.OK,
                        title = "自动图谱与记忆 · 已同步",
                        subtitle = "6 节点 · 8 关系 · 向量 18/18",
                    )

                    // 滚动前情摘要折叠卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = PhaseACard,
                        border = BorderStroke(0.75.dp, PhaseAHairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Summarize, null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                                Text("滚动前情摘要", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                Spacer(Modifier.weight(1f))
                                PhaseAMicroBadge("覆盖 1–16 轮", scheme.primary)
                            }
                            Text(
                                text = "沈砚与守塔人林雾在雾港第七夜汇合。灯塔潮汐钟尚未鸣响，两人踏上浸水栈桥后海水化作铅灰油液，水下传出唤名低语且黄铜灯燃料骤降至 45%。",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text("已提取实体", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PhaseAMicroBadge("林雾", scheme.primary)
                        PhaseAMicroBadge("沈砚", domain.success)
                        PhaseAMicroBadge("黄铜灯", domain.warning)
                        PhaseAMicroBadge("潮汐钟", Color(0xFFB39DDB))
                        PhaseAMicroBadge("沉没木栈桥", scheme.onSurfaceVariant)
                    }

                    Text("关系脉络（按时间演进）", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                    BettboxListGroup {
                        listOf(
                            "林雾 → 护持 → 沈砚" to "第 14 轮 · 公开",
                            "黄铜灯 → 燃料告急 → 45%" to "第 16 轮 · 公开",
                            "水下低语 → 唤名试探 → 沈砚" to "第 16 轮 · 公开",
                            "老船长 → 隐瞒账簿 → 雾港暗礁" to "第 11 轮 · 仅 GM",
                        ).forEachIndexed { idx, (rel, meta) ->
                            if (idx > 0) InfinityGroupDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(rel, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = if ("仅 GM" in meta) domain.warning else scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================================
// Frame 2: 玩家防剧透视角 vs 导演诊断/失败重试态 对照
// =========================================================================================
@Preview(
    name = "Frame2_PlayerPrivacy_vs_DirectorFailures",
    widthDp = 860,
    heightDp = 640,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun PhaseAFrame2_PlayerVsDirectorPrivacyAndFailures() {
    PhaseAPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 左列：玩家硬核锁定视角（严格不泄露隐藏条目/私密失败）
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = InfinityShapeTokens.XLarge,
                color = PhaseAChrome,
                border = BorderStroke(0.85.dp, PhaseAHairline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Shield, null, tint = domain.info, modifier = Modifier.size(16.dp))
                        Text("玩家视角 · 硬核防剧透锁定", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                    Text(
                        "仅显示玩家有权获知的公开命中计数，绝不暴露 GM 幕后真相、隐藏词条标题或暂离期间未知事件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = PhaseAHairline)

                    // 同回合消息在玩家视角下的追踪展开态
                    PhaseARetrievalTraceInline(
                        status = ProtoTraceStatus.OK,
                        summaryText = "世界书 2 · 记忆 3 · 图谱 2",
                        expanded = true,
                        details = listOf(
                            ProtoTraceDetailLine(Icons.AutoMirrored.Rounded.MenuBook, "世界书", "命中 2 条公开设定（已自动屏蔽非公开条目）"),
                            ProtoTraceDetailLine(Icons.Rounded.Memory, "剧场记忆", "召回 3 条可见回合（当前分支 · 已过滤私密段）"),
                            ProtoTraceDetailLine(Icons.Rounded.Hub, "关系图谱", "命中 2 条公开关系"),
                        ),
                    )

                    PhaseAInspectorSyncStrip(
                        status = ProtoTraceStatus.OK,
                        title = "公开关系图谱 · 已同步",
                        subtitle = "5 节点 · 6 条公开关系（仅展示已获知脉络）",
                    )

                    // 暂离角色感知隔离效果说明卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = PhaseACard,
                        border = BorderStroke(0.75.dp, domain.info.copy(alpha = 0.35f)),
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PhaseAMicroBadge("暂离认知隔离已生效", domain.info)
                            }
                            Text(
                                "角色「老船长」在第 12–16 轮暂离前往库房，其虚拟记忆视角已自动屏蔽这期间的栈桥对话，归队后不会未卜先知。",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 右列：导演视角 · 全状态微可视化（运行中 / 未配置 / 降级 / 失败一键重试，绝无大弹窗）
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = InfinityShapeTokens.XLarge,
                color = PhaseAChrome,
                border = BorderStroke(0.85.dp, PhaseAHairline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Visibility, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text("导演视角 · 运行与异常极简微态", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                    Text(
                        "任何生成或检索触发、降级或失败都在原地以微条反馈并提供原地重试，不弹出阻断阅读的大弹窗。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = PhaseAHairline)

                    PhaseAInspectorSyncStrip(
                        status = ProtoTraceStatus.RUNNING,
                        title = "正在同步关系图谱与前情摘要…",
                        subtitle = "已向量化 18/19 · 图谱抽取进行中",
                    )

                    PhaseAInspectorSyncStrip(
                        status = ProtoTraceStatus.FAILED,
                        title = "图谱抽取失败",
                        subtitle = "摘要模型请求超时（408）· 不影响继续跑团",
                        showRetry = true,
                    )

                    PhaseAInspectorSyncStrip(
                        status = ProtoTraceStatus.UNCONFIGURED,
                        title = "世界书语义索引未启用",
                        subtitle = "当前未配置嵌入模型，已自动降级为关键词匹配",
                    )

                    PhaseARetrievalTraceInline(
                        status = ProtoTraceStatus.FAILED,
                        summaryText = "向量检索失败 · 已降级关键词",
                        expanded = true,
                        retryLabel = "重试索引",
                        details = listOf(
                            ProtoTraceDetailLine(Icons.AutoMirrored.Rounded.MenuBook, "世界书", "关键词命中 2 条（语义检索因嵌入超时跳过）", ProtoTraceStatus.DEGRADED),
                            ProtoTraceDetailLine(Icons.Rounded.Memory, "剧场记忆", "嵌入服务不可达（已回退词法召回 2 条）", ProtoTraceStatus.FAILED),
                            ProtoTraceDetailLine(Icons.Rounded.Hub, "关系图谱", "命中 1 条本地缓存路径", ProtoTraceStatus.OK),
                        ),
                    )
                }
            }
        }
    }
}

// =========================================================================================
// Frame 3: 检视器「设置」页签 · 动态上下文预算 + 开关 + 世界书语义微状态 + 模组入口
// =========================================================================================
@Preview(
    name = "Frame3_RoomSettings_Budget_LoreSemantic_Scenario",
    widthDp = 420,
    heightDp = 880,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun PhaseAFrame3_RoomSettingsScenarioAndBudget() {
    PhaseAPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PhaseAChrome)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 剧本 / 模组设定入口卡
            Text("剧本与模组大纲", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = PhaseACard,
                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.42f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.AutoStories, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text("第二幕 · 沉没的木栈桥", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, modifier = Modifier.weight(1f))
                        PhaseAMicroBadge("含 GM 幕后真相", domain.warning, Icons.Rounded.Lock)
                    }
                    Text(
                        "公开目标：在黄铜灯油熄灭前穿过栈桥登上灯塔石阶，查清第七夜钟声未响的缘由。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InfinityButton(
                        text = "编辑剧本大纲与幕后时间轴",
                        onClick = {},
                        modifier = Modifier.fillMaxWidth().focusProperties { canFocus = false },
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Edit,
                    )
                }
            }

            // 2. 动态上下文与记忆引擎
            Text("上下文预算与记忆引擎", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment("COMPACT", "精简 4K"),
                    InfinitySegment("AUTO", "自适应 16K"),
                    InfinitySegment("DEEP", "深度 40K"),
                ),
                selected = "AUTO",
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
            Text(
                "当前发言模型窗口 1M · 动态分配世界书上限 16,000（语义 4,000）；切换至端侧小模型时自动按比例收紧，超预算按优先级裁剪不丢包。",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
            )

            BettboxListGroup {
                PhaseASettingSwitchRow(
                    title = "回合快捷行动选项",
                    subtitle = "GM 每回合末附带 2–4 个可点选行动胶囊，仍可随时自由输入",
                    checked = true,
                )
                InfinityGroupDivider()
                PhaseASettingSwitchRow(
                    title = "自动提取图谱与前情摘要",
                    subtitle = "后台增量维护关系图谱与滚动摘要，支撑百轮长线跑团",
                    checked = true,
                )
                InfinityGroupDivider()
                PhaseASettingSwitchRow(
                    title = "角色暂离认知隔离",
                    subtitle = "暂离角色无法检索离场期间发生的公开对话与图谱边",
                    checked = true,
                )
            }

            // 3. 已绑定世界书（带极简语义索引状态）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("已绑定世界书（3）", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                InfinityButton(
                    text = "绑定世界书",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Add,
                )
            }
            BettboxListGroup {
                PhaseABoundLoreRow("雾港秘闻", "14 条 · 修订 #2", ProtoTraceStatus.OK, "语义索引 14/14")
                InfinityGroupDivider()
                PhaseABoundLoreRow("旧港势力录", "8 条 · 修订 #1", ProtoTraceStatus.RUNNING, "正在索引 5/8…")
                InfinityGroupDivider()
                PhaseABoundLoreRow("异闻补遗", "6 条 · 修订 #1", ProtoTraceStatus.FAILED, "索引失败 · 点右侧刷新重试")
            }

            // 4. 模型与立绘既有区保持一致
            Text("房间模型与立绘", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            BettboxListGroup {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.SmartToy, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("房间默认模型", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                        Text("DeepSeek V4.1 Flash 1017 · 1M", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseASettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

@Composable
private fun PhaseABoundLoreRow(
    title: String,
    meta: String,
    indexStatus: ProtoTraceStatus,
    indexLabel: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            InfinityMetaLine(
                segments = listOf(meta),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PhaseAStatusDot(indexStatus)
                Text(
                    text = indexLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                    color = if (indexStatus == ProtoTraceStatus.FAILED) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, size = InfinityIconButtonSize.Compact, contentDescription = "刷新或重试索引") {
            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
        }
        InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, size = InfinityIconButtonSize.Compact, contentDescription = "解绑") {
            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
        }
    }
}

// =========================================================================================
// Frame 4: 房间「剧本 / 模组设定」双区编辑器（宽屏 560dp 居中浮层）
// =========================================================================================
@Preview(
    name = "Frame4_ScenarioModuleEditor",
    widthDp = 640,
    heightDp = 760,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun PhaseAFrame4_ScenarioModuleEditor() {
    PhaseAPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .obsidianTopGlint(color = Color.White.copy(alpha = 0.14f), cornerRadius = 24.dp),
                shape = RoundedCornerShape(24.dp),
                color = PhaseAChrome,
                border = BorderStroke(0.9.dp, PhaseAHairline),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("剧本与模组设定", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                            Text("沙盒玩法可留空；模组跑团、文字冒险与小说穿书共用此骨架", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "关闭") {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = PhaseAHairline)

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("公开前提与当前幕次（全员可见）", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                        InfinityTextField(
                            value = "第二幕 · 沉没的木栈桥",
                            onValueChange = {},
                            label = { Text("当前幕次") },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = "在黄铜灯燃料耗尽前穿过木栈桥，登上灯塔石阶查明第七夜潮汐钟停摆的真相。",
                            onValueChange = {},
                            label = { Text("当前阶段目标") },
                            minLines = 2,
                            maxLines = 3,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // GM 私有幕后区（琥珀锁框）
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = InfinityShapeTokens.Large,
                            color = domain.warning.copy(alpha = 0.06f),
                            border = BorderStroke(0.8.dp, domain.warning.copy(alpha = 0.42f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Lock, null, tint = domain.warning, modifier = Modifier.size(14.dp))
                                    Text("GM 幕后真相与世界时间轴（仅 GM 与导演可见）", style = MaterialTheme.typography.labelMedium, color = domain.warning, fontWeight = FontWeight.SemiBold)
                                }
                                InfinityTextField(
                                    value = "老灯塔长十年前用潮汐钟镇压海底旧契；黄铜灯燃烧的不是灯油，而是守塔人尚未兑现的承诺。",
                                    onValueChange = {},
                                    label = { Text("核心真相与线索树") },
                                    minLines = 2,
                                    maxLines = 4,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                InfinityTextField(
                                    value = "22:00 潮水没过栈桥；22:30 若无人敲响潮汐钟，浓雾封锁全港；23:00 海底旧影登岸。若玩家介入改变关键事件，一律按新分支演变，禁止强行拉回原定路线。",
                                    onValueChange = {},
                                    label = { Text("世界时间轴 / 原著惯性") },
                                    minLines = 3,
                                    maxLines = 5,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = PhaseAHairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityButton(
                            text = "取消",
                            onClick = {},
                            modifier = Modifier.weight(1f).focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                        )
                        InfinityButton(
                            text = "保存剧本",
                            onClick = {},
                            modifier = Modifier.weight(1f).focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.Check,
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================================
// Frame 5: 世界书词条「可见权限」可视化勾选（告别手输英文 visibleRoles）
// =========================================================================================
@OptIn(ExperimentalLayoutApi::class)
@Preview(
    name = "Frame5_LoreEntry_VisualVisibility",
    widthDp = 640,
    heightDp = 760,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun PhaseAFrame5_LoreEntryVisibilityAndSemantic() {
    PhaseAPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .obsidianTopGlint(color = Color.White.copy(alpha = 0.14f), cornerRadius = 24.dp),
                shape = RoundedCornerShape(24.dp),
                color = PhaseAChrome,
                border = BorderStroke(0.9.dp, PhaseAHairline),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("编辑世界书词条", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, modifier = Modifier.weight(1f))
                        PhaseAMicroBadge("保存后自动更新语义索引", domain.success)
                    }
                    HorizontalDivider(color = PhaseAHairline)

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InfinityTextField(
                            value = "潮汐钟的真实代价",
                            onValueChange = {},
                            label = { Text("词条名称") },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = "潮汐钟, 钟声, 旧契, 守塔人",
                            onValueChange = {},
                            label = { Text("触发关键词（逗号分隔）") },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = "每逢第七夜敲响潮汐钟可逼退黑雾，但敲钟人会失去一段最珍视的记忆。",
                            onValueChange = {},
                            label = { Text("设定正文") },
                            minLines = 2,
                            maxLines = 4,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // 可视化可见权限选择器
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("谁能检索并读取此词条", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                            InfinitySegmentedControl(
                                segments = listOf(
                                    InfinitySegment("PUBLIC", "全员公开"),
                                    InfinitySegment("GM_ONLY", "仅 GM"),
                                    InfinitySegment("SELECTED", "指定角色"),
                                ),
                                selected = "SELECTED",
                                onSelect = {},
                                fillWidth = true,
                                compact = true,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinityFilterChip(
                                    selected = true,
                                    onClick = {},
                                    leadingIcon = { Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(12.dp)) },
                                    label = { Text("GM（主持人）") },
                                )
                                InfinityFilterChip(
                                    selected = true,
                                    onClick = {},
                                    leadingIcon = { Icon(Icons.Rounded.Person, null, modifier = Modifier.size(12.dp)) },
                                    label = { Text("林雾") },
                                )
                                InfinityFilterChip(
                                    selected = false,
                                    onClick = {},
                                    label = { Text("老船长") },
                                )
                                InfinityFilterChip(
                                    selected = false,
                                    onClick = {},
                                    label = { Text("玩家本人") },
                                )
                            }
                            Text(
                                "勾选角色自动绑定其稳定身份（无需手写英文键名）；未选中的角色及玩家视角均无法触发或看到本条目。",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }

                        BettboxListGroup {
                            PhaseASettingSwitchRow(
                                title = "常驻词条",
                                subtitle = "开启后无需命中关键词，每回合按优先级自动纳入上下文",
                                checked = false,
                            )
                        }
                    }

                    HorizontalDivider(color = PhaseAHairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityButton(
                            text = "取消",
                            onClick = {},
                            modifier = Modifier.weight(1f).focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                        )
                        InfinityButton(
                            text = "保存词条",
                            onClick = {},
                            modifier = Modifier.weight(1f).focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.Check,
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================================
// Frame 6: 外屏窄屏（411×891dp）剧场房内：极简检索微条 + 横滑快捷行动选项 + 浮岛
// =========================================================================================
@Preview(
    name = "Frame6_NarrowPhone_RoomObservability_And_Choices",
    widthDp = 411,
    heightDp = 891,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun PhaseAFrame6_NarrowPhoneFullFlow() {
    PhaseAPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(modifier = Modifier.fillMaxSize().background(PhaseACanvas)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .background(PhaseAChrome)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, contentDescription = "返回") {
                    Icon(Icons.AutoMirrored.Rounded.MenuOpen, null, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("雾港第七夜", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        PhaseAMicroBadge("第二幕", scheme.primary)
                        PhaseAMicroBadge("雾港秘闻", domain.success)
                    }
                }
                InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, contentDescription = "状态面板") {
                    Icon(Icons.AutoMirrored.Rounded.ViewSidebar, null, modifier = Modifier.size(20.dp))
                }
                InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, contentDescription = "更多") {
                    Icon(Icons.Rounded.MoreVert, null, modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(color = PhaseAHairline)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("雾之主", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(0xFFB39DDB))
                        PhaseAMicroBadge("GM", Color(0xFFB39DDB))
                    }
                    PhaseARetrievalTraceInline(
                        status = ProtoTraceStatus.OK,
                        summaryText = "世界书 2 · 记忆 3 · 图谱 2",
                        expanded = true,
                        details = listOf(
                            ProtoTraceDetailLine(Icons.AutoMirrored.Rounded.MenuBook, "世界书", "命中 2 条（关键词 1 + 语义 1）"),
                            ProtoTraceDetailLine(Icons.Rounded.Memory, "剧场记忆", "召回 3 条可见回合"),
                            ProtoTraceDetailLine(Icons.Rounded.Hub, "关系图谱", "命中 2 条关联路径"),
                        ),
                    )
                    MarkdownText(
                        markdown = "海水已经漫过脚踝，粘稠如油。灯罩内侧的油位肉眼可见地下沉，前方灯塔石阶在白雾中若隐若现。",
                        fontSize = 15,
                        compactSpacing = false,
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = PhaseACard,
                    border = BorderStroke(0.75.dp, PhaseAHairline),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("林雾", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                            PhaseAMicroBadge("警觉", scheme.primary)
                        }
                        PhaseARetrievalTraceInline(
                            status = ProtoTraceStatus.OK,
                            summaryText = "世界书 1 · 记忆 3",
                            expanded = false,
                            details = listOf(ProtoTraceDetailLine(Icons.AutoMirrored.Rounded.MenuBook, "世界书", "命中 1 条")),
                        )
                        MarkdownText(
                            markdown = "“别回头看。”她将黄铜灯压向水面半寸，“抓紧我，趁灯焰还没散。”",
                            fontSize = 15,
                            compactSpacing = false,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                PhaseAQuickChoicesStrip(
                    choices = listOf(
                        "握住林雾的手冲向石阶",
                        "俯身探查水下刮擦声",
                        "追问黄铜灯燃料的来历",
                    ),
                )
                PhaseAFloatingComposer(isDirectorView = false)
            }
        }
    }
}
