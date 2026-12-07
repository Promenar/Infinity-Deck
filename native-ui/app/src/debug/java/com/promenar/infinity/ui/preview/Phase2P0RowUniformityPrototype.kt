package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityChoiceOptionCard
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.ModelCapabilityBadge
import com.promenar.infinity.ui.common.ModelCapabilityBadges
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 阶段 2 高保真原型（覆盖剩余 29 处 P0 的核心视觉改造范式）：
 * - Frame 01（Wave 2A 对话与剧场）：AskUserCard 等高单选卡、TheaterRoomConfigSwitchRow 64dp 等高四开关、
 *   TheaterPickerOptionRow 56dp 等高+固定勾位、ReasoningMenuItem 52dp 等高菜单项；
 * - Frame 02（Wave 2B 资源/工作区/技能/Git）：FileTile/FileUpTile 3 列严格等高网格、ReachRow/SkillRow/WorktreeRow 64dp 等高单行；
 * - Frame 03（Wave 2C 设置/Linux/引导/提供商）：ProviderPresetSelector 单行无 FlowRow 折行、
 *   ProviderModelsModelRow 无别名与有别名等高对齐（零重复文本）、LinuxPackageRow 64dp 等高、外观页全局光效浸润 64dp 拉齐；
 * - Frame 04（351dp × 1.3x 浅色大字号压力复核）：验证四类改造在窄屏大字号下仍 100% 兄弟等高、零折行。
 *
 * 原型版本：phase2-p0-row-uniformity-v1
 */
@Preview(name = "01 Wave2A 对话与剧场 351dp 深中", widthDp = 351, heightDp = 960, locale = "zh-rCN")
@Composable
fun Phase2P0Proto_01_Wave2A_ChatTheaterDark() {
    Phase2ProtoFrame(InfinityThemeMode.DARK) {
        ProtoGroupCaption("AskUserCard（统一等高选项卡 · 零折行）")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityChoiceOptionCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "直接沿用现有项目结构",
                subtitleSegments = listOf("复用既有模块", "零迁移成本"),
                selected = true,
                onClick = {},
            )
            InfinityChoiceOptionCard(
                icon = Icons.Rounded.AccountTree,
                title = "拆分为独立插件包并建立兼容层",
                subtitleSegments = listOf("便于复用", "改动面较大"),
                selected = false,
                onClick = {},
            )
        }

        ProtoGroupCaption("剧场房间开关（64dp 等高 · 短副标 T2 单行）")
        BettboxListGroup {
            ProtoUniformSwitchRow("长期记忆（RAG）", "自动检索历史剧情与世界设定", checked = true)
            InfinityGroupDivider()
            ProtoUniformSwitchRow("自动剧情图谱", "按回合抽取人物关系与事件脉络", checked = false)
            InfinityGroupDivider()
            ProtoUniformSwitchRow("快捷行动建议", "回复末提供 2–3 个即时行动选项", checked = true)
            InfinityGroupDivider()
            ProtoUniformSwitchRow("角色离场隔离", "离场角色无法获悉在场私密对话", checked = true)
        }

        ProtoGroupCaption("剧场选择器 & 推理档位菜单（有/无副标统一等高）")
        BettboxListGroup {
            ProtoTheaterPickerRow(
                icon = Icons.Rounded.PhotoLibrary,
                label = "卡片映影",
                subtitle = "立绘融于气泡背景",
                selected = true,
            )
            InfinityGroupDivider()
            ProtoTheaterPickerRow(
                icon = Icons.Rounded.PhotoLibrary,
                label = "流内立绘卡",
                subtitle = null,
                selected = false,
            )
            InfinityGroupDivider()
            ProtoTheaterPickerRow(
                icon = Icons.Rounded.PhotoLibrary,
                label = "隐藏立绘",
                subtitle = "纯文字沉浸阅读",
                selected = false,
            )
        }
        BettboxListGroup {
            ProtoReasoningMenuItem(title = "低", detail = "最快响应", checked = false)
            InfinityGroupDivider()
            ProtoReasoningMenuItem(title = "中", detail = null, checked = true)
            InfinityGroupDivider()
            ProtoReasoningMenuItem(title = "高", detail = "深度推理", checked = false)
        }
    }
}

@Preview(name = "02 Wave2B 资源网格与工作区Git 351dp 深中", widthDp = 351, heightDp = 780, locale = "zh-rCN")
@Composable
fun Phase2P0Proto_02_Wave2B_ResourceGitDark() {
    Phase2ProtoFrame(InfinityThemeMode.DARK) {
        ProtoGroupCaption("FileTile / FileUpTile（3 列等高 · 固定双行名与底槽）")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProtoFileGridTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Folder,
                name = "..",
                monoName = true,
                badgeLabel = null,
                badgeTint = null,
            )
            ProtoFileGridTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Description,
                name = "帝国暗面_第04章_最终修订版.md",
                monoName = false,
                badgeLabel = "作品集",
                badgeTint = MaterialTheme.colorScheme.primary,
            )
            ProtoFileGridTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Description,
                name = "notes.txt",
                monoName = false,
                badgeLabel = "已索引",
                badgeTint = MaterialTheme.infinityDomainColors.success,
            )
        }

        ProtoGroupCaption("AgentReach / Skill / Worktree（64dp 单行横滑）")
        BettboxListGroup {
            ProtoReachRow(
                icon = Icons.Rounded.FolderOpen,
                title = "会话私有空间",
                subtitleSegments = listOf("自动隔离", "可读写"),
                path = "/home/session/workspace",
            )
            InfinityGroupDivider()
            ProtoReachRow(
                icon = Icons.Rounded.Language,
                title = "联网与内置代理",
                subtitleSegments = listOf("允许访问公网与 Tailscale 内网节点"),
                path = "hk-cn2gia.node",
            )
        }

        BettboxListGroup {
            ProtoUniformTwoLineRow(
                icon = Icons.Rounded.Extension,
                title = "android-compose-visual-audit",
                subtitle = "自动化核验 Jetpack Compose 组件树像素级等高与单行溢出规则",
            )
            InfinityGroupDivider()
            ProtoUniformTwoLineRow(
                icon = Icons.Rounded.AccountTree,
                title = "feat/row-height-hard-gate-phase2-wave2b",
                subtitle = "/Users/promenar/Codex/Nexara-wt/phase2-wave2b",
                alignSubtitleEnd = true,
            )
            InfinityGroupDivider()
            ProtoUniformTwoLineRow(
                icon = Icons.Rounded.AccountTree,
                title = "main",
                subtitle = "/Users/promenar/Codex/Nexara",
                alignSubtitleEnd = true,
            )
        }
    }
}

@Preview(name = "03 Wave2C 设置与提供商与引导 351dp 深中", widthDp = 351, heightDp = 1040, locale = "zh-rCN")
@Composable
fun Phase2P0Proto_03_Wave2C_SettingsProvidersDark() {
    Phase2ProtoFrame(InfinityThemeMode.DARK) {
        ProtoGroupCaption("ProviderPresetSelector（单行徽标 · 固定勾位）")
        BettboxListGroup {
            ProtoProviderPresetRow(
                name = "OpenRouter",
                badges = listOf("OAuth", "聚合"),
                subtitle = "openrouter.ai · 2 个端点",
                selected = true,
            )
            InfinityGroupDivider(startInset = 60.dp)
            ProtoProviderPresetRow(
                name = "Google Gemini",
                badges = listOf("官方"),
                subtitle = "generativelanguage.googleapis.com",
                selected = false,
            )
            InfinityGroupDivider(startInset = 60.dp)
            ProtoProviderPresetRow(
                name = "DeepSeek",
                badges = emptyList(),
                subtitle = "api.deepseek.com",
                selected = false,
            )
        }

        ProtoGroupCaption("ProviderModelsModelRow（有/无别名等高 · 零重复）")
        BettboxListGroup {
            ProtoProviderModelRow(
                displayName = "Gemini 3.8 Flash",
                remoteId = "gemini-3.8-flash",
                showRemoteId = true,
                typeLabel = "推理",
                contextLabel = "1M",
                checked = true,
            )
            InfinityGroupDivider(startInset = 64.dp)
            ProtoProviderModelRow(
                displayName = "MiniMax-M3",
                remoteId = "MiniMax-M3",
                showRemoteId = false,
                typeLabel = "对话",
                contextLabel = "256K",
                checked = true,
            )
        }

        ProtoGroupCaption("引导 Linux 附加包 & 外观页开关（全部 64dp 零差值齐平）")
        BettboxListGroup {
            ProtoLinuxPkgRow("Alpine Linux 3.24.3", "基础系统 · 约 18 MB", checked = true, enabled = false)
            InfinityGroupDivider()
            ProtoLinuxPkgRow("常用命令行工具", "file / jq / sqlite / GNU 工具集 · 约 21 MB", checked = true, enabled = true)
            InfinityGroupDivider()
            ProtoLinuxPkgRow("Git", "版本控制 · 约 14 MB", checked = false, enabled = true)
        }
        InfinitySettingsSection(title = "界面特效（全局光效浸润拉齐 64dp）") {
            SettingsToggle(
                title = "全局光效浸润",
                description = "让光效自然浸润相邻毛玻璃边缘",
                checked = true,
                onCheckedChange = {},
            )
            InfinityGroupDivider()
            SettingsToggle(
                title = "运行坞点阵屏",
                description = "显示输出波形与审批提醒",
                checked = true,
                onCheckedChange = {},
            )
            InfinityGroupDivider()
            SettingsToggle(
                title = "显示数字",
                description = "显示首字耗时、速率与轮次",
                checked = true,
                onCheckedChange = {},
            )
        }
    }
}

@Preview(name = "04 N5外屏351dp 1.3x大字号浅色压力复核", widthDp = 351, heightDp = 900, fontScale = 1.3f, locale = "zh-rCN")
@Composable
fun Phase2P0Proto_04_LightLargeFont130() {
    Phase2ProtoFrame(InfinityThemeMode.LIGHT) {
        ProtoGroupCaption("351dp × 1.3× 浅色压力测试：全组严格等高")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityChoiceOptionCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "直接沿用现有项目结构",
                subtitleSegments = listOf("复用既有模块", "零迁移成本"),
                selected = true,
                onClick = {},
            )
            InfinityChoiceOptionCard(
                icon = Icons.Rounded.AccountTree,
                title = "拆分为独立插件包并建立兼容层",
                subtitleSegments = listOf("便于复用", "改动面较大"),
                selected = false,
                onClick = {},
            )
        }
        BettboxListGroup {
            ProtoUniformSwitchRow("长期记忆（RAG）", "自动检索历史剧情与世界设定", checked = true)
            InfinityGroupDivider()
            ProtoUniformSwitchRow("自动剧情图谱", "按回合抽取人物关系与事件脉络", checked = false)
        }
        BettboxListGroup {
            ProtoProviderPresetRow(
                name = "OpenRouter",
                badges = listOf("OAuth", "聚合"),
                subtitle = "openrouter.ai · 2 个端点",
                selected = true,
            )
            InfinityGroupDivider(startInset = 60.dp)
            ProtoProviderPresetRow(
                name = "Google Gemini",
                badges = listOf("官方"),
                subtitle = "generativelanguage.googleapis.com",
                selected = false,
            )
        }
        BettboxListGroup {
            ProtoProviderModelRow(
                displayName = "Gemini 3.8 Flash",
                remoteId = "gemini-3.8-flash",
                showRemoteId = true,
                typeLabel = "推理",
                contextLabel = "1M",
                checked = true,
            )
            InfinityGroupDivider(startInset = 64.dp)
            ProtoProviderModelRow(
                displayName = "MiniMax-M3",
                remoteId = "MiniMax-M3",
                showRemoteId = false,
                typeLabel = "对话",
                contextLabel = "256K",
                checked = true,
            )
        }
    }
}

@Composable
private fun Phase2ProtoFrame(
    mode: InfinityThemeMode,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = mode,
            colorSource = InfinityColorSource.INFINITY,
            pureBlack = mode == InfinityThemeMode.DARK,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoGroupCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp, start = 4.dp),
    )
}

@Composable
private fun ProtoUniformSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

@Composable
private fun ProtoTheaterPickerRow(
    icon: ImageVector,
    label: String,
    subtitle: String?,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor = if (selected) scheme.primary else scheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (selected) scheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoReasoningMenuItem(
    title: String,
    detail: String?,
    checked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (checked) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (checked) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ProtoFileGridTile(
    icon: ImageVector,
    name: String,
    monoName: Boolean,
    badgeLabel: String?,
    badgeTint: Color?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(InfinityShapeTokens.Large)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = InfinitySpacing.Small, vertical = InfinitySpacing.Medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(InfinityShapeTokens.Medium)
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(24.dp))
        }
        Text(
            text = name,
            style = if (monoName) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeLabel != null && badgeTint != null) {
                Box(
                    modifier = Modifier
                        .clip(InfinityShapeTokens.XSmall)
                        .background(badgeTint.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoReachRow(
    icon: ImageVector,
    title: String,
    subtitleSegments: List<String>,
    path: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.RowTwoLineVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap),
            contentAlignment = Alignment.CenterStart,
        ) {
            Icon(icon, null, Modifier.size(InfinitySpacing.RowIconSize), scheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
            InfinityMetaLine(
                segments = subtitleSegments,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(InfinitySpacing.Medium))
        Box(
            modifier = Modifier
                .widthIn(max = 136.dp)
                .clip(InfinityShapeTokens.Small)
                .background(scheme.surfaceContainerHigh)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            InfinityScrollingLine(alignEnd = true) {
                Text(
                    text = path,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ProtoUniformTwoLineRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    alignSubtitleEnd: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), scheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
            }
            InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = alignSubtitleEnd) {
                Text(
                    text = subtitle,
                    style = if (alignSubtitleEnd) {
                        MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace)
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), scheme.onSurfaceVariant)
    }
}

@Composable
private fun ProtoProviderPresetRow(
    name: String,
    badges: List<String>,
    subtitle: String,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Hub,
                contentDescription = null,
                tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityScrollingLine(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                badges.forEach { badge ->
                    Box(
                        modifier = Modifier
                            .clip(InfinityShapeTokens.XSmall)
                            .background(scheme.primaryContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ProtoProviderModelRow(
    displayName: String,
    remoteId: String,
    showRemoteId: Boolean,
    typeLabel: String,
    contextLabel: String,
    checked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // 按当前字体缩放实算 3 行模型管理行高度，确保无别名 2 行项垂直居中并保持零差值等高、无重复文本。
    val threeLineMinHeight = 22.dp + with(density) { 20.sp.toDp() + 18.sp.toDp() } + 26.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = threeLineMinHeight)
            .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelBrandTile(
            modelId = remoteId,
            size = 38.dp,
            shape = RoundedCornerShape(11.dp),
            fallbackIcon = Icons.Rounded.Psychology,
            withHairlineBorder = true,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showRemoteId) {
                Text(
                    text = remoteId,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ModelCapabilityBadges(
                typeLabel = typeLabel,
                capabilities = listOf(
                    ModelCapabilityBadge(Icons.Rounded.AutoAwesome, "工具"),
                    ModelCapabilityBadge(Icons.Rounded.Psychology, "推理"),
                ),
                contextLabel = contextLabel,
                capabilitiesDescription = "",
                contextDescription = null,
                typeContainerColor = scheme.primaryContainer.copy(alpha = 0.65f),
                typeContentColor = scheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(6.dp))
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

@Composable
private fun ProtoLinuxPkgRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.Terminal, null, Modifier.size(20.dp), scheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
