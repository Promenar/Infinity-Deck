package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 阶段 3 + 提问卡双项精修高保真原型：
 * - Frame 01（351dp 深色）：提问卡上方改为纯静态「等待回答」（取消每秒跳动秒表）+ 多问题单选「其他（自定义回答）」展开内联输入框；
 * - Frame 02（351dp 深色）：多选题「预设选项 + 其他补充说明」共存态 + 已答摘要卡 `AskUserAnsweredCard` 混合回显；
 * - Frame 03（351dp 深色）：阶段 3 核心页面精修——剧场外部资料单行短副标开关、后台运行保活四项 64dp 等高、影视制片双列资产卡严格单行渐隐横滑等高；
 * - Frame 04（351dp × 1.3x 浅色）：大字号浅色压力复核——提问卡自定义输入、对话首页智能体大字号单行等高、剧场外部资料开关。
 *
 * 原型版本：phase3-askuser-polish-v2
 */
@Preview(name = "01 提问卡静默等待+单选逐题手写 深中351dp", widthDp = 351, heightDp = 760, locale = "zh-rCN")
@Composable
fun Phase3AskUserProto_01_SingleSelectCustomDark() {
    Phase3ProtoFrame(InfinityThemeMode.DARK) {
        ProtoSectionHint("提问卡静默等待提示（取消秒表，挂机零溢出）")
        ProtoStaticWaitBadge("等待回答")
        ProtoAskCardShell(
            activeTab = 1,
            doneIndices = setOf(0, 1),
            questionText = "这次改动需要覆盖哪些业务模块？",
            hintText = "单选（可选择“其他”手写具体意见）",
            primaryLabel = "下一题",
        ) {
            ProtoAskOptionCard(
                label = "全部业务模块统一改造（推荐）",
                description = "结构最彻底，回归范围覆盖全站",
                selected = false,
                multiSelect = false,
            )
            ProtoAskOptionCard(
                label = "仅调整高频核心流程",
                description = "改动面可控，其余模块延后处理",
                selected = false,
                multiSelect = false,
            )
            ProtoAskCustomOptionCard(
                label = "其他（自定义回答）",
                description = "手写本题要求，不影响其他题目",
                selected = true,
                multiSelect = false,
                customText = "只改支付和结算模块，先不动对账",
                placeholder = "输入本题的具体想法…",
            )
        }
    }
}

@Preview(name = "02 提问卡多选预设+补充与已答回显 深中351dp", widthDp = 351, heightDp = 820, locale = "zh-rCN")
@Composable
fun Phase3AskUserProto_02_MultiSelectAndSummaryDark() {
    Phase3ProtoFrame(InfinityThemeMode.DARK) {
        ProtoSectionHint("多选题支持「预设选项 + 其他补充」同题共存")
        ProtoAskCardShell(
            activeTab = 2,
            doneIndices = setOf(0, 1, 2),
            questionText = "交付前还需要额外准备哪些项？",
            hintText = "多选（可同时补充自定义说明）",
            primaryLabel = "提交回答",
        ) {
            ProtoAskOptionCard(
                label = "保留向后兼容层",
                description = "老会话与加密备份无缝读取",
                selected = true,
                multiSelect = true,
            )
            ProtoAskOptionCard(
                label = "补充自动化单元测试",
                description = "覆盖单选互斥、多选共存与超长校验",
                selected = true,
                multiSelect = true,
            )
            ProtoAskCustomOptionCard(
                label = "其他（补充说明）",
                description = "可与上方勾选的预设项一并提交",
                selected = true,
                multiSelect = true,
                customText = "上线前先在测试环境核对旧记录还原",
                placeholder = "补充额外说明…",
            )
        }

        ProtoSectionHint("提交后已答摘要卡（逐题结构化回显，无整轮覆盖丢失）")
        ProtoAskAnsweredSummaryCard(
            rows = listOf(
                "测试框架" to "JUnit 5（推荐）",
                "处理范围" to "只改支付和结算模块，先不动对账",
                "附加要求" to "保留向后兼容层、补充自动化单元测试；补充：上线前先在测试环境核对旧记录还原",
            ),
        )
    }
}

@Preview(name = "03 阶段3精修 剧场外挂+后台保活+制片网格 深中351dp", widthDp = 351, heightDp = 860, locale = "zh-rCN")
@Composable
fun Phase3AskUserProto_03_Stage3PolishDark() {
    Phase3ProtoFrame(InfinityThemeMode.DARK) {
        ProtoSectionHint("剧场外部资料开关（64dp 单行 · 精简短副标一眼看完）")
        BettboxListGroup {
            ProtoStage3SwitchRow("启用外部资料只读参考", "按切入点检索挂载合集与文档", checked = true)
            InfinityGroupDivider()
            ProtoStage3SwitchRow("外部知识图谱参考", "同步查询原著人物与关系时间线", checked = false)
        }

        ProtoSectionHint("后台运行与保活（四项状态行严格 64dp 等高）")
        BettboxListGroup {
            ProvideUniformRowHeight(twoLine = true) {
                InfinitySettingsItem(
                    icon = Icons.Rounded.Shield,
                    title = "后台保活服务",
                    subtitle = "已开启，切换应用不中断任务",
                    onClick = {},
                    showChevron = true,
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    icon = Icons.Rounded.Alarm,
                    title = "精确闹钟权限",
                    subtitle = "未授权，定时任务可能延迟触发",
                    onClick = {},
                    showChevron = true,
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    icon = Icons.Rounded.BatterySaver,
                    title = "电池优化白名单",
                    subtitle = "已设为不受限制",
                    onClick = {},
                    showChevron = true,
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "通知提醒权限",
                    subtitle = "已允许显示后台状态与待答提醒",
                    onClick = {},
                    showChevron = true,
                )
            }
        }

        ProtoSectionHint("影视制片双列资产卡（单行渐隐横滑 · 零折行）")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProtoProductionAssetTile(
                modifier = Modifier.weight(1f),
                title = "林雾（雨夜栈桥侦探装束）",
                meta = "角色 · 3 张设定图",
            )
            ProtoProductionAssetTile(
                modifier = Modifier.weight(1f),
                title = "黄铜提灯",
                meta = "道具 · 1 张设定图",
            )
        }
    }
}

@Preview(name = "04 浅色1.3x大字号压力复核 351dp", widthDp = 351, heightDp = 920, fontScale = 1.3f, locale = "zh-rCN")
@Composable
fun Phase3AskUserProto_04_LightLargeFont130() {
    Phase3ProtoFrame(InfinityThemeMode.LIGHT) {
        ProtoSectionHint("1.3× 浅色复核：静默等待与逐题输入")
        ProtoStaticWaitBadge("等待回答")
        ProtoAskCustomOptionCard(
            label = "其他（自定义回答）",
            description = "手写本题要求，不影响其他题目",
            selected = true,
            multiSelect = false,
            customText = "仅改动核心结算模块",
            placeholder = "输入本题的具体想法…",
        )
        ProtoSectionHint("对话首页智能体列表（1.3× 等高单行）")
        BettboxListGroup {
            ProtoHubAgentUniformRow("Chronicle", "2 个会话 · 故事设定与长线笔记整理助手")
            InfinityGroupDivider()
            ProtoHubAgentUniformRow("Infinity-Code", "10 个会话")
        }
        ProtoSectionHint("剧场外部资料开关（1.3× 仍等高单行）")
        BettboxListGroup {
            ProtoStage3SwitchRow("启用外部资料只读参考", "按切入点检索挂载合集与文档", checked = true)
            InfinityGroupDivider()
            ProtoStage3SwitchRow("外部知识图谱参考", "同步查询原著人物与关系时间线", checked = false)
        }
    }
}

@Composable
private fun Phase3ProtoFrame(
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
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
private fun ProtoSectionHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun ProtoStaticWaitBadge(label: String) {
    val warning = MaterialTheme.infinityDomainColors.warning
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(InfinityShapeTokens.Capsule)
                .background(warning),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoAskCardShell(
    activeTab: Int,
    doneIndices: Set<Int>,
    questionText: String,
    hintText: String,
    primaryLabel: String,
    optionsContent: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val warning = MaterialTheme.infinityDomainColors.warning
    val headers = listOf("测试框架", "处理范围", "附加要求")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, warning.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = warning, modifier = Modifier.size(18.dp))
                Text(
                    text = "需要你回答 · 3 个问题",
                    style = MaterialTheme.typography.labelLarge,
                    color = warning,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinitySegmentedControl(
                segments = headers.mapIndexed { idx, h ->
                    InfinitySegment(
                        value = idx,
                        label = "${idx + 1} $h",
                        leading = if (idx in doneIndices) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp)) }
                        } else null,
                    )
                },
                selected = activeTab,
                onSelect = {},
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = questionText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                )
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                optionsContent()
            }
            InfinityPillRow(modifier = Modifier.fillMaxWidth(), spacing = 8.dp) {
                InfinityPillButton(text = "跳过提问", onClick = {})
                InfinityPillButton(text = primaryLabel, onClick = {}, tone = InfinityPillTone.PRIMARY)
            }
        }
    }
}

@Composable
private fun ProtoAskOptionCard(
    label: String,
    description: String,
    selected: Boolean,
    multiSelect: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val minHeight = maxOf(
        InfinitySpacing.RowTwoLineHeight,
        with(density) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() + MaterialTheme.typography.bodySmall.lineHeight.toDp() } + 23.dp,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = if (selected) scheme.primary.copy(alpha = 0.12f) else scheme.surfaceContainer,
        border = BorderStroke(if (selected) 1.dp else 0.5.dp, if (selected) scheme.primary else scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
                }
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (multiSelect) Checkbox(checked = selected, onCheckedChange = null)
                else RadioButton(selected = selected, onClick = null)
            }
        }
    }
}

@Composable
private fun ProtoAskCustomOptionCard(
    label: String,
    description: String,
    selected: Boolean,
    multiSelect: Boolean,
    customText: String,
    placeholder: String,
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val minHeight = maxOf(
        InfinitySpacing.RowTwoLineHeight,
        with(density) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() + MaterialTheme.typography.bodySmall.lineHeight.toDp() } + 23.dp,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = if (selected) scheme.primary.copy(alpha = 0.12f) else scheme.surfaceContainer,
        border = BorderStroke(if (selected) 1.dp else 0.5.dp, if (selected) scheme.primary else scheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        InfinityScrollingLine(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
                        }
                    }
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        Text(description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    }
                }
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (multiSelect) Checkbox(checked = selected, onCheckedChange = null)
                    else RadioButton(selected = selected, onClick = null)
                }
            }
            if (selected) {
                InfinityTextField(
                    value = customText,
                    onValueChange = {},
                    placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoAskAnsweredSummaryCard(rows: List<Pair<String, String>>) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, scheme.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "已提交回答",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            rows.forEach { (head, value) ->
                Row {
                    Text(
                        text = head,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(84.dp),
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoStage3SwitchRow(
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
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

@Composable
private fun ProtoProductionAssetTile(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(InfinityShapeTokens.Medium)
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ProtoHubAgentUniformRow(title: String, subtitle: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(InfinityShapeTokens.Capsule)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    }
}
