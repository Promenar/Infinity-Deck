package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.chat.chatCardChipColor
import com.promenar.infinity.ui.chat.chatCardContainerColor
import com.promenar.infinity.ui.chat.components.RunDockLabel
import com.promenar.infinity.ui.chat.components.RunDockRow
import com.promenar.infinity.ui.chat.components.RunDockTone
import com.promenar.infinity.ui.chat.components.RunDockUiState
import com.promenar.infinity.ui.common.InfinityConfirmDialogCard
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.breakableIdentifier
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离视觉原型（v2，P1/P2 UI 修复确认）：
 * 1. 异步提问（wait=false）运行中与空闲态状态同步：RunDock 运行态不误报“等待你的回答”、
 *    AskUserCard 标题行使用 FlowRow 避免窄屏大字号挤压换行、徽章按运行/空闲切换、
 *    隐藏运行中误导性的底部输入提示、0ms 提交过渡卡区分送达时机并支持两行自然折行；
 * 2. 远程 SFTP 挂载编辑页底部新增“移出列表”危险操作区，移出确认弹窗明确区分远程服务器文案。
 */

@Composable
private fun PostQaTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        darkTheme = dark,
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
        ),
        content = content,
    )
}

@Composable
private fun SectionTag(text: String, accent: Color = MaterialTheme.colorScheme.primary) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ProtoAsyncBadge(agentRunning: Boolean) {
    Surface(
        shape = CircleShape,
        color = chatCardChipColor(),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                text = if (agentRunning) "Agent 继续运行中" else "提交后自动继续",
                style = InfinityTypography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoSubmittingCard(title: String, summary: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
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
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtoAsyncAskCard(
    agentRunning: Boolean,
    question: String,
    options: List<String>,
    selectedIndex: Int?,
) {
    val warning = MaterialTheme.infinityDomainColors.warning
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, warning.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "需要你回答",
                        style = MaterialTheme.typography.labelLarge,
                        color = warning,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                ProtoAsyncBadge(agentRunning = agentRunning)
            }
            Column(Modifier.padding(top = 12.dp)) {
                Text(question, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium))
                Text(
                    text = "单选",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Column(Modifier.padding(top = 6.dp)) {
                    options.forEachIndexed { idx, label ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                RadioButton(selected = selectedIndex == idx, onClick = null)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            if (!agentRunning) {
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "都不合适？在下方输入框写下你的回答",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            InfinityPillRow(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), spacing = 8.dp) {
                InfinityPillButton(text = "跳过提问", onClick = {})
                InfinityPillButton(
                    text = "提交回答",
                    onClick = {},
                    tone = InfinityPillTone.PRIMARY,
                    enabled = selectedIndex != null,
                )
            }
        }
    }
}

@Composable
private fun AsyncInteractionPolishContent() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionTag("1. 异步提问并发运行中：RunDock 保持运行态、卡片隐藏自由输入提示")
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = chatCardContainerColor(),
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            RunDockRow(
                state = RunDockUiState(
                    tone = RunDockTone.RUNNING,
                    label = RunDockLabel.Running,
                    planDone = 1,
                    planTotal = 2,
                    runningJobs = 1,
                ),
                onOpen = {},
            )
        }
        ProtoAsyncAskCard(
            agentRunning = true,
            question = "命令运行期间，后续输出配色偏好哪种？",
            options = listOf("Red", "Blue"),
            selectedIndex = 0,
        )

        SectionTag("2. 运行中提交异步回答（0ms 过渡条）：明确提示本步后送达")
        ProtoSubmittingCard(
            title = "已提交回答 · 本步后送达",
            summary = "Red",
        )

        SectionTag("3. Agent 转为空闲后仍待填：徽章切为自动继续，恢复底部自由回答提示")
        ProtoAsyncAskCard(
            agentRunning = false,
            question = "本轮检查已完成，下一阶段要优先执行哪一项？",
            options = listOf("Fast", "Thorough"),
            selectedIndex = null,
        )
    }
}

@Composable
private fun SftpEditSheetContent() {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTag("编辑远程挂载：滚动区底部新增「移出列表」入口（固定底栏保留测试与保存）")
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (dark) Color(0xFF0E1115) else scheme.surface,
            border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {}) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = scheme.onSurface)
                    }
                    Text(
                        text = "编辑远程挂载",
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                InfinitySettingsSection(title = "SSH 主机") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("fnos", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                                ProductionStatusChip(text = "指纹已固定", tone = ProductionTone.INFO)
                            }
                            Text(
                                text = "promenar@100.88.12.10:22",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        RadioButton(selected = true, onClick = null)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        SettingsSectionHeader(
                            title = "远端目录与别名",
                            titleStyle = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityPillButton(
                            text = "浏览远端目录",
                            icon = Icons.Rounded.FolderOpen,
                            onClick = {},
                            tone = InfinityPillTone.NEUTRAL,
                            compact = true,
                        )
                    }
                    OutlinedTextField(
                        value = "/vol2/1000/FRAGMENTS/Codex-Assets",
                        onValueChange = {},
                        label = { Text("远端根目录") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace).forInput(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = "codex-assets",
                        onValueChange = {},
                        label = { Text("资料库别名") },
                        textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                InfinitySettingsSection(title = "访问权限") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text("只读挂载", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                            Text("仅允许浏览、读取和按需下载", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        RadioButton(selected = false, onClick = null)
                    }
                    InfinityGroupDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text("可写与归档", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                            Text("允许逐次审批的归档、建目录、重命名和删除", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        RadioButton(selected = true, onClick = null)
                    }
                }

                // 新增：编辑态移出列表危险操作区
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.errorContainer.copy(alpha = 0.42f),
                        border = BorderStroke(0.5.dp, scheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = scheme.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "移出列表",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = scheme.error,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Text(
                        text = "仅从资料库位置列表移除，不会删除远程服务器中的原文件夹和文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
                InfinityPillRow {
                    InfinityPillButton(text = "测试连接", icon = Icons.Rounded.Refresh, onClick = {}, tone = InfinityPillTone.NEUTRAL)
                    InfinityPillButton(text = "保存", icon = Icons.Rounded.CloudDone, onClick = {}, tone = InfinityPillTone.PRIMARY)
                }
            }
        }
    }
}

@Composable
private fun SftpUnlinkDialogContent() {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTag("远程 SFTP 挂载移出确认弹窗（修正为「远程服务器」文案）", accent = scheme.error)
        InfinityConfirmDialogCard(
            title = "移出位置列表？",
            message = "仅将「codex-assets」从位置列表中移除，不会删除远程服务器中的原文件夹和文件。",
            confirmText = "移出",
            cancelText = "取消",
            isDestructive = true,
            icon = Icons.Rounded.LinkOff,
            onConfirm = {},
            onCancel = {},
            content = {
                Surface(
                    color = if (dark) InfinityObsidianDialogChip else scheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "fnos:/vol2/1000/FRAGMENTS/Codex-Assets".breakableIdentifier(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            },
        )
    }
}

@Preview(name = "Async 深色 420dp", widthDp = 420, heightDp = 960, locale = "zh-rCN", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun AsyncInteractionPolishDarkPreview() {
    PostQaTheme(dark = true) { AsyncInteractionPolishContent() }
}

@Preview(name = "Async 浅色 360dp 1.3x", widthDp = 360, heightDp = 1220, locale = "zh-rCN", fontScale = 1.3f, showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun AsyncInteractionPolishLightLargeFontPreview() {
    PostQaTheme(dark = false) { AsyncInteractionPolishContent() }
}

@Preview(name = "SFTP 编辑 深色 420dp", widthDp = 420, heightDp = 1040, locale = "zh-rCN", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun SftpEditSheetDarkPreview() {
    PostQaTheme(dark = true) { SftpEditSheetContent() }
}

@Preview(name = "SFTP 编辑 浅色 360dp 1.3x", widthDp = 360, heightDp = 1260, locale = "zh-rCN", fontScale = 1.3f, showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun SftpEditSheetLightLargeFontPreview() {
    PostQaTheme(dark = false) { SftpEditSheetContent() }
}

@Preview(name = "SFTP 移出确认弹窗 深浅色", widthDp = 400, heightDp = 760, locale = "zh-rCN", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun SftpUnlinkDialogPreview() {
    Column {
        PostQaTheme(dark = true) { SftpUnlinkDialogContent() }
        PostQaTheme(dark = false) { SftpUnlinkDialogContent() }
    }
}
