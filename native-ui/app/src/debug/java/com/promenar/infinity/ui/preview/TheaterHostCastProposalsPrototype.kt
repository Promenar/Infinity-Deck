package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionRow
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 剧场主持人动态角色管理提案与分支级归档高保真原型 · theater-host-cast-proposals-v1
//
// 确认范围：
// 1. 舞台流内 3 类光学左渐隐雾带提案条（新增角色·拉库/本房新建、退场归档、本房人设修订），
//    零封闭方盒、零右侧孤立「×」，全部复用正式 InfinityOpticalVeilContainer + InfinityStripActionButton；
// 2. 本房人设修订单层对比确认面板（仅落本房快照，绝不改全局角色库）；
// 3. 检视器「演员」页签：活跃名额计数（N/12）、仅本房角标与「存入角色库」入口、可折叠「已退场」归档区及一键请回；
// 4. 房间设置单行开关「主持人提议角色变动」（全房间默认开启、零冗余脚注）。
// =================================================================================================

private fun castProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

@Composable
private fun CastProtoFrame(
    dark: Boolean,
    mood: InfinitySurfaceMood = InfinitySurfaceMood.Obsidian,
    content: @Composable () -> Unit,
) {
    InfinityTheme(preferences = castProtoPrefs(dark)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides mood) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun CastProtoSectionHeader(
    title: String,
    badge: String,
    accent: Color,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = accent.copy(alpha = if (dark) 0.14f else 0.10f),
        ) {
            Text(
                text = badge,
                style = InfinityTypography.labelSmall,
                color = accent,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ProtoStageCastProposalStrip(
    icon: ImageVector,
    accent: Color,
    eyebrow: String,
    title: String,
    detail: String,
    actions: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    InfinityOpticalVeilContainer(accent = accent) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = eyebrow,
                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = accent.copy(alpha = if (dark) 0.92f else 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail,
                    style = InfinityTypography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            actions()
        }
    }
}

@Composable
private fun StageProposalsAndDiffContent() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark

    // 1. 舞台语境正文 + 三类光学左渐隐雾带提案条
    CastProtoSectionHeader(
        title = "舞台流内 · 主持人角色变动提案条",
        badge = "光学左渐隐雾带 · 左滑可忽略",
        accent = scheme.primary,
    )
    Text(
        text = "铁门外传来两下缓慢的敲击。来人掀开风雪斗篷，亮出一枚冷灰色的东区督察徽章：“霍林，负责核查第三供暖站的柴油去向。老赵的车队已经过关，今晚我接手这里。”",
        style = InfinityTypography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
        color = scheme.onSurface,
    )

    // 提案 A1：新出场 NPC 升格为仅本房席位
    ProtoStageCastProposalStrip(
        icon = Icons.Rounded.PersonAddAlt1,
        accent = scheme.primary,
        eyebrow = "主持人建议新增角色 · 仅本房席位",
        title = "监察官霍林",
        detail = "正式介入供暖站调查，需独立对话与记忆",
    ) {
        InfinityStripActionButton(
            text = "加入房间",
            onClick = {},
            tone = InfinityStripActionTone.Primary,
        )
        InfinityStripActionButton(
            text = "微调",
            onClick = {},
            tone = InfinityStripActionTone.Secondary,
        )
        InfinityStripActionButton(
            text = "暂不",
            onClick = {},
            tone = InfinityStripActionTone.QuietDismiss,
        )
    }

    // 提案 A2：拉入全局角色库已有角色
    ProtoStageCastProposalStrip(
        icon = Icons.Rounded.Group,
        accent = domain.info,
        eyebrow = "主持人建议拉入角色库角色",
        title = "医疗站长林序",
        detail = "已匹配角色库档案，拉入后直接沿用既有立绘与音色",
    ) {
        InfinityStripActionButton(
            text = "加入房间",
            onClick = {},
            tone = InfinityStripActionTone.Primary,
        )
        InfinityStripActionButton(
            text = "查看人设",
            onClick = {},
            tone = InfinityStripActionTone.Secondary,
        )
        InfinityStripActionButton(
            text = "暂不",
            onClick = {},
            tone = InfinityStripActionTone.QuietDismiss,
        )
    }

    // 提案 B：分支级杀青归档（替代删除）
    ProtoStageCastProposalStrip(
        icon = Icons.Rounded.Inventory2,
        accent = domain.warning,
        eyebrow = "主持人建议退场归档",
        title = "将「老赵」移出活跃卡司",
        detail = "已押运车队离开北城；切回旧分支可自动恢复",
    ) {
        InfinityStripActionButton(
            text = "确认归档",
            onClick = {},
            tone = InfinityStripActionTone.Primary,
        )
        InfinityStripActionButton(
            text = "仅设暂离",
            onClick = {},
            tone = InfinityStripActionTone.Secondary,
        )
        InfinityStripActionButton(
            text = "暂不",
            onClick = {},
            tone = InfinityStripActionTone.QuietDismiss,
        )
    }

    // 提案 C：本房人设修订提案
    ProtoStageCastProposalStrip(
        icon = Icons.Rounded.EditNote,
        accent = scheme.tertiary,
        eyebrow = "主持人建议修订本房人设",
        title = "更新「苏晚」人物设定 · 仅当前房间",
        detail = "身份揭露为前医疗站数据审计员，补充冷峻谨慎的处事倾向",
    ) {
        InfinityStripActionButton(
            text = "对比确认",
            onClick = {},
            tone = InfinityStripActionTone.Primary,
        )
        InfinityStripActionButton(
            text = "暂不",
            onClick = {},
            tone = InfinityStripActionTone.QuietDismiss,
        )
    }

    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))

    // 2. 本房人设修订单层对比确认卡（模拟 L2 弹层正文）
    CastProtoSectionHeader(
        title = "本房人设修订 · 对比确认弹层",
        badge = "单层直达 · 不改全局库",
        accent = scheme.tertiary,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest,
        border = BorderStroke(0.75.dp, if (dark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "修订本房人设 · 苏晚",
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = scheme.tertiary.copy(alpha = if (dark) 0.16f else 0.11f),
                ) {
                    Text(
                        text = "仅当前房间",
                        style = InfinityTypography.labelSmall,
                        color = scheme.tertiary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "修订理由：身份揭露为前医疗站数据审计员，补充冷峻谨慎的处事倾向",
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            // 变更字段 1：简介（追加模式：保留原设定 + 高亮新增条目）
            ProfileDiffFieldBlock(
                fieldLabel = "角色简介 · 追加",
                oldText = "第三供暖站值班药剂师，嘴硬心软，随身带着冷链记录本。",
                newText = "+ 真实背景为前医疗站数据审计员，擅长从单据缺口追踪物资流向。",
                accent = scheme.primary,
                isAppend = true,
            )

            // 变更字段 2：性格特征（改写模式：划除旧文 + 高亮新文）
            ProfileDiffFieldBlock(
                fieldLabel = "性格特征 · 替换",
                oldText = "外冷内热、习惯吐槽、容易对熟人心软",
                newText = "表面冷静克制、对陌生权力机构高度戒备，仅在私下向信任伙伴卸下防备",
                accent = scheme.tertiary,
                isAppend = false,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = "暂不修改",
                    onClick = {},
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "应用到本房",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProfileDiffFieldBlock(
    fieldLabel: String,
    oldText: String,
    newText: String,
    accent: Color,
    isAppend: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(if (dark) InfinityPureWhite.copy(alpha = 0.04f) else scheme.surfaceContainerLow)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = fieldLabel,
            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
        )
        Text(
            text = oldText,
            style = if (isAppend) InfinityTypography.bodySmall else InfinityTypography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
            color = scheme.onSurfaceVariant.copy(alpha = if (isAppend) 0.85f else 0.72f),
        )
        Text(
            text = newText,
            style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = if (isAppend) accent else scheme.onSurface,
        )
    }
}

@Composable
private fun InspectorCastArchiveAndSettingsContent() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val cardBg = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest
    val hairline = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.45f)

    // 1. 检视器「演员」页签：活跃计数 + 仅本房角标 + 已退场折叠区
    CastProtoSectionHeader(
        title = "检视器 · 演员页签与退场归档",
        badge = "活跃 2/12 · 释放名额",
        accent = scheme.primary,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfinityButton(
            text = "从角色库添加",
            onClick = {},
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Group,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = "客串智能体",
            onClick = {},
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.SmartToy,
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "在场 · 2",
            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.primary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "活跃 2 / 12",
            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
        )
    }

    // 活跃角色 1：角色库来源（与现有 TheaterCastActorCard 结构一致）
    ProtoActorRowCard(
        initial = "苏",
        name = "苏晚",
        subtitle = "跟随房间 · DeepSeek V4.1 Flash",
        badge = "在场",
        badgeAccent = scheme.primary,
        cardBg = cardBg,
        border = hairline,
        trailingAction = {
            InfinityIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "编辑席位",
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                onClick = {},
            )
        },
        footerActions = {
            InfinityButton(
                text = "设为暂离",
                onClick = {},
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Compact,
                icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "编辑席位",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "归档",
                onClick = {},
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Compact,
            )
        },
    )

    // 活跃角色 2：仅本房新建，支持一键存入角色库
    ProtoActorRowCard(
        initial = "霍",
        name = "监察官霍林",
        subtitle = "跟随房间 · DeepSeek V4.1 Flash",
        badge = "仅本房",
        badgeAccent = scheme.primary,
        cardBg = cardBg,
        border = hairline,
        trailingAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                InfinityStripActionButton(
                    text = "存角色库",
                    icon = Icons.Rounded.BookmarkAdd,
                    tone = InfinityStripActionTone.Secondary,
                    onClick = {},
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "编辑席位",
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    onClick = {},
                )
            }
        },
        footerActions = {
            InfinityButton(
                text = "设为暂离",
                onClick = {},
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Compact,
                icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "编辑席位",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "归档",
                onClick = {},
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Compact,
            )
        },
    )

    // 折叠「已退场」区
    Spacer(Modifier.height(2.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Small)
            .clickable {}
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Inventory2,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "已退场 · 1",
            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.ExpandLess,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }

    // 已退场角色卡：低对比 + 退场原因 + 一键请回卡司
    ProtoActorRowCard(
        initial = "赵",
        name = "老赵",
        subtitle = "押运柴油车队离开北城",
        badge = "已退场",
        badgeAccent = domain.warning,
        cardBg = cardBg,
        border = hairline,
        muted = true,
        trailingAction = {
            InfinityStripActionButton(
                text = "请回卡司",
                icon = Icons.Rounded.Restore,
                tone = InfinityStripActionTone.Primary,
                accentOverride = scheme.primary,
                onClick = {},
            )
        },
    )

    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))

    // 2. 房间设置新增单行开关（严格遵守零冗余脚注 + 单行 <=16 汉字）
    CastProtoSectionHeader(
        title = "房间设置 · 主持人角色变动开关",
        badge = "全房间默认开启",
        accent = scheme.primary,
    )
    BettboxListGroup {
        SettingsToggle(
            title = "在场隔离",
            description = "暂离角色无法看到缺席期间对话",
            checked = true,
            onCheckedChange = {},
        )
        InfinityGroupDivider()
        SettingsToggle(
            title = "主持人提议角色变动",
            description = "允许提议增减或修订角色，需确认",
            checked = true,
            onCheckedChange = {},
        )
    }
}

@Composable
private fun ProtoActorRowCard(
    initial: String,
    name: String,
    subtitle: String,
    badge: String?,
    badgeAccent: Color,
    cardBg: Color,
    border: Color,
    muted: Boolean = false,
    trailingAction: @Composable () -> Unit,
    footerActions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (muted) 0.78f else 1f),
        shape = InfinityShapeTokens.Large,
        color = cardBg,
        border = BorderStroke(0.75.dp, border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(badgeAccent.copy(alpha = if (dark) 0.18f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeAccent,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = name,
                            style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (badge != null) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = badgeAccent.copy(alpha = if (dark) 0.16f else 0.11f),
                            ) {
                                Text(
                                    text = badge,
                                    style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = badgeAccent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = InfinityTypography.bodySmall.copy(fontSize = 12.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                trailingAction()
            }
            if (footerActions != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    footerActions()
                }
            }
        }
    }
}

@Preview(name = "Cast Proposals & Diff Dark", widthDp = 411, heightDp = 1080, showBackground = true)
@Composable
internal fun CastProposalsAndDiffDarkPreview() {
    CastProtoFrame(dark = true) { StageProposalsAndDiffContent() }
}

@Preview(name = "Cast Proposals & Diff Light", widthDp = 411, heightDp = 1080, showBackground = true)
@Composable
internal fun CastProposalsAndDiffLightPreview() {
    CastProtoFrame(dark = false) { StageProposalsAndDiffContent() }
}

@Preview(name = "Inspector Cast Archive Dark", widthDp = 411, heightDp = 860, showBackground = true)
@Composable
internal fun InspectorCastArchiveDarkPreview() {
    CastProtoFrame(dark = true, mood = InfinitySurfaceMood.Standard) { InspectorCastArchiveAndSettingsContent() }
}

@Preview(name = "Inspector Cast Archive Light", widthDp = 411, heightDp = 860, showBackground = true)
@Composable
internal fun InspectorCastArchiveLightPreview() {
    CastProtoFrame(dark = false, mood = InfinitySurfaceMood.Standard) { InspectorCastArchiveAndSettingsContent() }
}
