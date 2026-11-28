package com.promenar.infinity.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityInspectorTopBar
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离视觉原型（v1）：供用户对照确认以下 UI 收敛方案：
 * 1. 检视器页头 + 页签改名「执行」+ Todo 去掉半圆角 MD3 蓝底 + 运行中收起禁用底栏按钮对照；
 * 2. 运行中工具「实时输出」与「命令执行卡」二合一 + 9 处聊天/检视器原子卡片统一熏黑（Obsidian）主题；
 * 3. 保密输入回执内联进步骤流（展示可读任务标题）+ 交互卡即时提交乐观反馈与浅色回退验证。
 */

@Composable
private fun PrototypeDarkTheme(content: @Composable () -> Unit) {
    InfinityTheme(
        darkTheme = true,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true),
        content = content,
    )
}

@Composable
private fun PrototypeLightTheme(content: @Composable () -> Unit) {
    InfinityTheme(
        darkTheme = false,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.LIGHT, pureBlack = false),
        content = content,
    )
}

/** 拟统一的聊天与检视器原子卡片熏黑表面令牌（深色走黑曜石，浅色回退 MD3）。 */
private data class ObsidianCardTokens(
    val cardContainer: Color,
    val wellContainer: Color,
    val chipContainer: Color,
    val borderColor: Color,
)

@Composable
private fun rememberObsidianCardTokens(): ObsidianCardTokens {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    return if (dark) {
        ObsidianCardTokens(
            cardContainer = InfinityObsidianDialogContainer,
            wellContainer = InfinityObsidianSolidContainer,
            chipContainer = InfinityObsidianDialogChip,
            borderColor = scheme.outlineVariant.copy(alpha = 0.55f),
        )
    } else {
        ObsidianCardTokens(
            cardContainer = scheme.surfaceContainerLow,
            wellContainer = scheme.surfaceContainerLowest,
            chipContainer = scheme.surfaceContainer,
            borderColor = scheme.outlineVariant.copy(alpha = 0.65f),
        )
    }
}

@Composable
private fun PrototypeBanner(label: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

// ─────────────────────────────────────────────────────────────────
//  原型 1：检视器页头 + 页签改名「执行」+ Todo 去 MD3 蓝底 + 运行中底部按钮对比
// ─────────────────────────────────────────────────────────────────

@Preview(
    name = "1. 检视器页头 / Todo 去底纹 / 运行中底栏对比（纯黑深色）",
    widthDp = 796,
    heightDp = 740,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
internal fun InspectorPlanHeaderAndFooterComparisonPreview() {
    PrototypeDarkTheme {
        CompositionLocalProvider(LocalInfinityPanePresentation provides InfinityPanePresentation.Inspector) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 左栏：现状对照
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrototypeBanner("现状对照（图 1/2 复现：MD3 蓝底 + 灰态底栏占位）", MaterialTheme.colorScheme.onSurfaceVariant)
                    InspectorPanelFrame(
                        obsidian = false,
                        metaText = "进行中 · 第 1/6 步 · 1 个后台任务运行中 · 112 个已结束",
                        secondTabLabel = "后台",
                        secondTabCount = "113",
                        planCount = "0/6",
                        activeStepIndex = 0,
                        showActiveMd3Fill = true,
                        showDisabledRunningFooter = true,
                        footerNote = null,
                    )
                }

                // 右栏：收敛方案
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrototypeBanner("方案版（去 MD3 底纹 + 改名「执行」+ 运行中收起灰态底栏）", MaterialTheme.colorScheme.primary)
                    InspectorPanelFrame(
                        obsidian = true,
                        metaText = "进行中 · 第 2/6 步 · 1 个运行中 · 119 个已结束",
                        secondTabLabel = "执行",
                        secondTabCount = "120",
                        planCount = "1/6",
                        activeStepIndex = 1,
                        showActiveMd3Fill = false,
                        showDisabledRunningFooter = false,
                        footerNote = "运行中自动收起不可点底栏，多出 76dp 计划阅读区；暂停/空闲时平滑展开「标记已完成 / 继续处理」",
                    )
                }
            }
        }
    }
}

private data class ProtoStep(val title: String, val done: Boolean)

private val ProtoPlanSteps = listOf(
    ProtoStep("读凭据库说明，用主密码解密 ID.md.age 到临时文件", done = false),
    ProtoStep("解析各主机连接信息（host/port/user/密码）到临时 JSON", done = false),
    ProtoStep("准备本机自管 ed25519 密钥与应用层主机别名（ssh_host_save）", done = false),
    ProtoStep("paramiko 批量安装公钥（自管+应用）到各设备", done = false),
    ProtoStep("双层验证：shell ssh 批量连通 + ssh_exec 抽查", done = false),
    ProtoStep("清理临时凭据，汇总成功/失败清单", done = false),
)

@Composable
private fun InspectorPanelFrame(
    obsidian: Boolean,
    metaText: String,
    secondTabLabel: String,
    secondTabCount: String,
    planCount: String,
    activeStepIndex: Int,
    showActiveMd3Fill: Boolean,
    showDisabledRunningFooter: Boolean,
    footerNote: String?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val tokens = rememberObsidianCardTokens()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (obsidian) InfinityObsidianSolidContainer else Color(0xFF0A0A0C),
        contentColor = scheme.onSurface,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().height(672.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            InfinityInspectorTopBar(
                title = "恢复本机到全部现役设备的 SSH 访问：全部 14+ 台",
                meta = {
                    Box(Modifier.size(7.dp).background(domain.signalOn, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(metaText, maxLines = 1, softWrap = false)
                    Text(" $InfinityMetaSeparator ", maxLines = 1, softWrap = false)
                    Text(
                        "04:03",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                actions = {
                    IconButton(onClick = {}, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "更多")
                    }
                },
            )
            InfinityPanelTabs(
                tabs = listOf(
                    InfinityPanelTab("plan", "计划", count = planCount),
                    InfinityPanelTab("runs", secondTabLabel, count = secondTabCount),
                ),
                selected = "plan",
                onSelect = {},
                contentInset = InfinitySpacing.ScreenHorizontal,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (obsidian) tokens.cardContainer else scheme.surfaceContainerLow,
                    border = if (obsidian) BorderStroke(0.5.dp, tokens.borderColor) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        ProtoPlanSteps.forEachIndexed { idx, step ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = scheme.outlineVariant.copy(alpha = 0.32f),
                                    modifier = Modifier.padding(start = 42.dp, end = 14.dp),
                                )
                            }
                            val current = idx == activeStepIndex
                            val isDone = idx < activeStepIndex
                            ProtoPlanStepRow(
                                title = step.title,
                                current = current,
                                done = isDone,
                                showMd3Fill = showActiveMd3Fill && current,
                            )
                        }
                    }
                }
                if (footerNote != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.chipContainer.copy(alpha = 0.72f),
                        border = BorderStroke(0.5.dp, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = footerNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                            Text(
                                text = "空闲 / 暂停态下底栏样式：",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.primary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {},
                                    enabled = true,
                                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) { Text("标记已完成", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
                                Button(
                                    onClick = {},
                                    enabled = true,
                                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) { Text("继续处理", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
                            }
                        }
                    }
                }
            }
            if (showDisabledRunningFooter) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(start = InfinitySpacing.ScreenHorizontal, end = InfinitySpacing.ScreenHorizontal, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) { Text("标记已完成", textAlign = TextAlign.Center) }
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) { Text("继续处理", textAlign = TextAlign.Center) }
                }
            }
        }
    }
}

@Composable
private fun ProtoPlanStepRow(
    title: String,
    current: Boolean,
    done: Boolean,
    showMd3Fill: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .then(if (showMd3Fill) Modifier.background(scheme.primaryContainer.copy(alpha = 0.36f)) else Modifier),
    ) {
        if (current) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp)
                    .width(3.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(scheme.primary),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.padding(top = 2.dp).size(18.dp), contentAlignment = Alignment.Center) {
                when {
                    done -> Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = scheme.primary.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    current -> Box(Modifier.size(8.dp).background(scheme.primary, CircleShape))
                    else -> Icon(Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = scheme.outline, modifier = Modifier.size(16.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.forReading(),
                    fontWeight = if (current) FontWeight.Medium else null,
                    color = when {
                        done -> scheme.onSurfaceVariant.copy(alpha = 0.78f)
                        current -> scheme.onSurface
                        else -> scheme.onSurface.copy(alpha = 0.9f)
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (current) {
                    Text(
                        text = "进行中",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.primary,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
//  原型 2：图 3 双卡合一 + 熏黑统一 + 内联保密回执（可读标题）
// ─────────────────────────────────────────────────────────────────

@Preview(
    name = "2. 运行中工具单卡合一 + 熏黑主题 + 内联回执对比",
    widthDp = 820,
    heightDp = 760,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
internal fun UnifiedToolCardAndInlineSecretPrototypePreview() {
    PrototypeDarkTheme {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        val tokens = rememberObsidianCardTokens()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 左栏：现状（复现图 3）
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrototypeBanner("现状（图 3：双卡割裂 + 漏熏黑 MD3 灰蓝 + 回执黏底露 UUID）", scheme.onSurfaceVariant)
                Text(
                    "正在运行：连通测试海外VPS第一批  4:03",
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                // 旧版独立「实时输出」盒（无边框）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(scheme.surfaceContainerLowest, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("实时输出", style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        InfinityPillButton(text = "转入后台", onClick = {}, compact = true)
                        IconButton(onClick = {}, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Stop, contentDescription = "停止", tint = scheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        "quick-drum-4.localdomain Linux\nC2026021311113947 Linux\nC",
                        style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                        color = scheme.onSurface,
                    )
                }
                // 旧版下方 MD3 工具卡
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(scheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                        .border(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        Text("连通测试海外VPS第一批", style = InfinityTypography.bodySmall, color = scheme.onSurface, modifier = Modifier.weight(1f))
                        Box(Modifier.size(6.dp).background(scheme.primary, CircleShape))
                        Text("运行中", style = InfinityTypography.labelSmall, color = scheme.primary)
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(scheme.surfaceContainerLowest, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            "for h in Bandwagon-US Zorocloud-US\nZorocloud-2T Chiyu-JP Racknerd1-US\nVirmach-US; do r=$(ssh -o BatchMode=yes …",
                            style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinityPillButton(text = "完整结果", icon = Icons.AutoMirrored.Rounded.OpenInNew, onClick = {}, compact = true)
                }
                Spacer(Modifier.height(10.dp))
                // 旧版黏底回执（原始 MD3 + 裸 UUID）
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = domain.success, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "已保存到 后台任务 job-fd242666-395b-4afb-9a0a-1e3ea043d76c 的终端",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text("值未进入对话", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 右栏：收敛方案（单卡合一 + 熏黑统一 + 内联回执）
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrototypeBanner("方案版（内联回执 + 去双耗时 + 单卡合一熏黑工具卡）", scheme.primary)
                // 1) 保密回执留在发生步骤原位 + 熏黑表面 + 可读任务标题
                Text("解密任务已启动，主密码写入后自动继续：", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.cardContainer,
                    border = BorderStroke(0.5.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = domain.success, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "已写入「后台解密 ID 文档」终端",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurface,
                            )
                            Text("保密值未进入对话记录", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
                // 2) 去双耗时的单行摘要
                Text(
                    "等待后台任务 · 后台解密 ID 文档 · 已完成 0:31",
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    "正在运行：连通测试海外VPS第一批  4:03",
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurface,
                )
                // 3) 单卡合一的熏黑运行中工具卡
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.cardContainer,
                    border = BorderStroke(0.5.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 统一标题行
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                            Text(
                                "连通测试海外VPS第一批",
                                style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = CircleShape,
                                color = scheme.primary.copy(alpha = 0.14f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(Modifier.size(6.dp).background(scheme.primary, CircleShape))
                                    Text("运行中", style = InfinityTypography.labelSmall, color = scheme.primary)
                                }
                            }
                        }
                        // 命令紧凑折叠条（点击可展开完整命令）
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.wellContainer,
                            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "for h in Bandwagon-US Zorocloud-US Zorocloud-2T Chiyu-JP …",
                                    style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Rounded.ExpandMore, contentDescription = "展开命令", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                        // 内嵌实时输出终端区（同一张卡内，无割裂双框）
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.wellContainer,
                            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "实时终端输出",
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                                )
                                Text(
                                    "quick-drum-4.localdomain Linux\nC2026021311113947 Linux\nChiyu-JP ok (182ms)",
                                    style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                                    color = scheme.onSurface,
                                )
                            }
                        }
                        // 统一操作底栏（全部为明确边界按钮，零裸文字）
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityPillButton(
                                text = "完整结果",
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = {},
                                compact = true,
                            )
                            Spacer(Modifier.weight(1f))
                            InfinityPillButton(
                                text = "转入后台",
                                onClick = {},
                                compact = true,
                            )
                            InfinityPillButton(
                                text = "停止",
                                icon = Icons.Rounded.Stop,
                                onClick = {},
                                tone = InfinityPillTone.DANGER,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
//  原型 3：交互卡即时提交乐观态 + 熏黑视觉 + 浅色模式回退核验
// ─────────────────────────────────────────────────────────────────

@Preview(
    name = "3. 交互卡即时提交乐观态 + 深浅色熏黑令牌核验",
    widthDp = 820,
    heightDp = 560,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
internal fun InteractiveSubmitAndObsidianCardsPrototypePreview() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 左栏：纯黑深色（熏黑交互卡 + 即时乐观提交态）
        Box(Modifier.weight(1f)) {
            PrototypeDarkTheme {
                InteractiveCardsColumn("深色纯黑：熏黑交互卡 + 0ms 即时提交过渡态")
            }
        }
        // 右栏：浅色模式回退验证
        Box(Modifier.weight(1f)) {
            PrototypeLightTheme {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(Modifier.padding(10.dp)) {
                        InteractiveCardsColumn("浅色模式核验（同套令牌自动回退浅色阶）")
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveCardsColumn(banner: String) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val tokens = rememberObsidianCardTokens()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PrototypeBanner(banner, scheme.primary)
        // 1) 点击提交瞬间（0ms）：卡片立即收束为紧凑提交过渡条，不再干等数秒假死
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.cardContainer,
            border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "已提交回答 · 正在恢复生成",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                    )
                    Text(
                        "配置范围：全部 14+ 台含公网 VPS · MAIN：跳过",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 2) 异步非阻塞待办状态条（Agent 已继续推进其它步骤，同时挂起待用户补充）
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.cardContainer,
            border = BorderStroke(0.5.dp, domain.warning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = domain.warning, modifier = Modifier.size(17.dp))
                    Text("需要你的确认", style = MaterialTheme.typography.labelLarge, color = domain.warning, modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = tokens.chipContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                            Text("异步待填 · Agent 继续运行中", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
                Text("MAIN 上线后是否自动补装本机公钥？", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = scheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = true, onClick = null)
                    Spacer(Modifier.width(4.dp))
                    Text("跳过，在线后再配（推荐）", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                }
                InfinityPillRow(modifier = Modifier.fillMaxWidth(), spacing = 8.dp) {
                    InfinityPillButton(text = "跳过", onClick = {})
                    InfinityPillButton(text = "提交", onClick = {}, tone = InfinityPillTone.PRIMARY)
                }
            }
        }

        // 3) 熏黑保密输入卡（写入中明确过渡态）
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.cardContainer,
            border = BorderStroke(0.5.dp, domain.warning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = domain.warning, modifier = Modifier.size(17.dp))
                    Text("保密输入", style = MaterialTheme.typography.labelLarge, color = domain.warning, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Text("值不进对话", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                }
                Text("去向：「后台解密 ID 文档」终端（一次性写入）", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                InfinityPillRow(modifier = Modifier.fillMaxWidth(), spacing = 8.dp) {
                    InfinityPillButton(text = "取消", onClick = {}, enabled = false)
                    InfinityPillButton(text = "正在写入终端…", onClick = {}, enabled = false, tone = InfinityPillTone.PRIMARY)
                }
            }
        }
    }
}
