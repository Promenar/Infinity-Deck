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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 剧场三层状态面板与老房迁移高保真原型（theater-state-board-v2）：
 * 1) 三层清晰归属：世界公开（仅时间/地点/天气等客观环境）、主角面板（固定卡级硬锁仅主角与主持人可见）、NPC 角色卡（新建字段默认仅该角色与主持人，外在状态显式公开）；戏外主持人空卡不再展示；
 * 2) 玩家视角原生可见「主角面板」，无需解锁导演视角即可把旧房「世界公开」中本属主角私有的字段批量移入「主角面板」（只收窄不扩大，跨分支回溯持续生效）；
 * 3) 导演视角分级呈现「外在公开 / 仅角色与主持人 / 仅主持人」，支持点击字段调整归属与可见域（扩大至公开时带明确风险提示）。
 */
private sealed interface ProtoFieldValue {
    data class Text(val text: String) : ProtoFieldValue
    data class Meter(val current: Int, val max: Int, val unit: String = "") : ProtoFieldValue
    data class Chips(val items: List<String>) : ProtoFieldValue
}

private data class ProtoStateField(
    val label: String,
    val value: ProtoFieldValue,
    val summary: String,
)

private data class ProtoMigrateRow(
    val label: String,
    val summary: String,
    val selected: Boolean,
)

@Composable
private fun ProtoStateBoardTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            content = content,
        )
    }
}

@Composable
private fun ProtoInspectorHeader(
    isDirectorView: Boolean,
    selectedFilter: String,
    filters: List<Pair<String, String>>,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "状态面板",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            TheaterTagBadge(
                text = if (isDirectorView) "导演视角" else "玩家视角",
                accent = if (isDirectorView) scheme.primary else domain.warning,
                icon = if (isDirectorView) Icons.Rounded.Shield else Icons.Rounded.Lock,
            )
        }
        val scroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            filters.forEach { (key, label) ->
                InfinityFilterChip(
                    selected = selectedFilter == key,
                    onClick = {},
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

@Composable
private fun ProtoCardHeaderActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    palette: TheaterObsidianPalette,
) {
    Surface(
        onClick = {},
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.34f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ProtoPartitionShell(
    title: String,
    subtitleBadge: String,
    badgeIcon: ImageVector?,
    accent: Color,
    leadingIcon: ImageVector? = null,
    avatarName: String? = null,
    avatarSeed: String? = null,
    borderAccent: Color? = null,
    headerActionLabel: String? = null,
    headerActionIcon: ImageVector? = null,
    palette: TheaterObsidianPalette,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.85.dp, borderAccent ?: palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (avatarName != null && avatarSeed != null) {
                    TheaterActorAvatar(
                        name = avatarName,
                        avatarPath = null,
                        seed = avatarSeed,
                        isGm = false,
                        size = 26.dp,
                    )
                } else if (leadingIcon != null) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.15f))
                            .border(0.75.dp, accent.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(leadingIcon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (badgeIcon != null) {
                            Icon(badgeIcon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
                        }
                        Text(
                            text = subtitleBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (headerActionLabel != null && headerActionIcon != null) {
                    ProtoCardHeaderActionPill(
                        label = headerActionLabel,
                        icon = headerActionIcon,
                        accent = scheme.primary,
                        palette = palette,
                    )
                }
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtoStateFieldRow(
    field: ProtoStateField,
    accent: Color,
    trailingHint: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    when (val v = field.value) {
        is ProtoFieldValue.Meter -> {
            val ratio = (v.current.toFloat() / v.max.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${v.current} / ${v.max}${v.unit}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityLinearProgressIndicator(
                    progress = { ratio },
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
            }
        }
        is ProtoFieldValue.Chips -> {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    v.items.forEach { item ->
                        TheaterTagBadge(text = item, accent = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        is ProtoFieldValue.Text -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 112.dp)
                        .padding(end = 8.dp),
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = v.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                    if (trailingHint != null) {
                        Text(
                            text = trailingHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoVisibilityGroupBox(
    label: String,
    icon: ImageVector,
    accent: Color,
    fields: List<ProtoStateField>,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(accent.copy(alpha = 0.09f))
            .border(0.75.dp, accent.copy(alpha = 0.28f), InfinityShapeTokens.Medium)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        fields.forEach { field ->
            ProtoStateFieldRow(field = field, accent = accent)
        }
    }
}

@Composable
private fun ProtoHiddenCountRow(
    text: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(palette.chip)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProtoPlayerStateBoardContent(
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chrome),
    ) {
        ProtoInspectorHeader(
            isDirectorView = false,
            selectedFilter = "ALL",
            filters = listOf(
                "ALL" to "全部",
                "SCENE" to "世界公开",
                "PLAYER" to "主角",
                "suwan" to "苏晚",
            ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProtoPartitionShell(
                title = "世界公开",
                subtitleBadge = "全员可见 · 客观环境",
                badgeIcon = Icons.Rounded.Public,
                accent = scheme.onSurfaceVariant,
                leadingIcon = Icons.Rounded.Public,
                headerActionLabel = "整理归属",
                headerActionIcon = Icons.Rounded.SwapHoriz,
                palette = palette,
            ) {
                ProtoStateFieldRow(
                    field = ProtoStateField("当前时间", ProtoFieldValue.Text("寒潮前第 7 天 · 周三 08:15"), ""),
                    accent = scheme.primary,
                )
                ProtoStateFieldRow(
                    field = ProtoStateField("当前地点", ProtoFieldValue.Text("城北老小区 402 室"), ""),
                    accent = scheme.primary,
                )
                ProtoStateFieldRow(
                    field = ProtoStateField("室外气温", ProtoFieldValue.Text("-7 °C · 强寒潮预警"), ""),
                    accent = scheme.primary,
                )
            }

            ProtoPartitionShell(
                title = "主角面板 · 陈默",
                subtitleBadge = "仅主角与主持人可见",
                badgeIcon = Icons.Rounded.Lock,
                accent = scheme.primary,
                leadingIcon = Icons.Rounded.Person,
                borderAccent = scheme.primary.copy(alpha = 0.36f),
                palette = palette,
            ) {
                ProtoStateFieldRow(
                    field = ProtoStateField("生命状态", ProtoFieldValue.Meter(94, 100), ""),
                    accent = scheme.primary,
                )
                ProtoStateFieldRow(
                    field = ProtoStateField("随身空间", ProtoFieldValue.Meter(128, 1000, " m³"), ""),
                    accent = scheme.primary,
                )
                ProtoStateFieldRow(
                    field = ProtoStateField(
                        "空间物资库存",
                        ProtoFieldValue.Chips(listOf("压缩饼干 ×40", "净水片 ×120", "便携发电机")),
                        "",
                    ),
                    accent = scheme.primary,
                )
                ProtoStateFieldRow(
                    field = ProtoStateField("当前阶段目标", ProtoFieldValue.Text("72 小时内完成冷链仓库采购"), ""),
                    accent = scheme.primary,
                )
                ProtoHiddenCountRow(
                    text = "另有 1 项仅主持人可见字段（切换导演视角可查看）",
                    palette = palette,
                )
            }

            ProtoPartitionShell(
                title = "苏晚",
                subtitleBadge = "角色外在公开",
                badgeIcon = Icons.Rounded.Visibility,
                accent = scheme.secondary,
                avatarName = "苏晚",
                avatarSeed = "suwan-seat",
                palette = palette,
            ) {
                ProtoStateFieldRow(
                    field = ProtoStateField("外在表现", ProtoFieldValue.Text("微寒，拎着两袋热关东煮"), ""),
                    accent = scheme.secondary,
                )
                ProtoHiddenCountRow(
                    text = "另有 3 项非公开字段，切换导演视角可查看",
                    palette = palette,
                )
            }
        }
    }
}

@Composable
private fun ProtoBatchMigrateSheetOverlay(
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val rows = listOf(
        ProtoMigrateRow("随身空间", "128 / 1000 m³", selected = true),
        ProtoMigrateRow("物资库存", "压缩饼干 ×40、净水片 ×120、发电机", selected = true),
        ProtoMigrateRow("体力与体温", "94 / 100", selected = true),
        ProtoMigrateRow("当前时间", "寒潮前第 7 天 · 周三 08:15", selected = false),
        ProtoMigrateRow("当前地点", "城北老小区 402 室", selected = false),
        ProtoMigrateRow("室外气温", "-7 °C · 强寒潮预警", selected = false),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        ProtoPlayerStateBoardContent(palette = palette)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.scrim.copy(alpha = 0.56f)),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = palette.chrome,
            border = BorderStroke(0.75.dp, palette.hairline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(scheme.onSurfaceVariant.copy(alpha = 0.35f)),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "整理世界公开字段",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "勾选仅主角知晓的属性或库存，移入「主角面板」后所有角色与旁白均不可见。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        val rowBg = if (row.selected) scheme.primary.copy(alpha = 0.11f) else palette.card
                        val rowBorder = if (row.selected) scheme.primary.copy(alpha = 0.45f) else palette.hairline
                        Surface(
                            onClick = {},
                            shape = InfinityShapeTokens.Medium,
                            color = rowBg,
                            border = BorderStroke(0.85.dp, rowBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (row.selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (row.selected) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = row.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = row.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TheaterTagBadge(
                                    text = if (row.selected) "→ 主角面板" else "保留公开",
                                    accent = if (row.selected) scheme.primary else scheme.onSurfaceVariant,
                                    icon = if (row.selected) Icons.Rounded.Lock else Icons.Rounded.Public,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(domain.info.copy(alpha = 0.10f))
                        .border(0.75.dp, domain.info.copy(alpha = 0.25f), InfinityShapeTokens.Medium)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = domain.info, modifier = Modifier.size(14.dp))
                    Text(
                        text = "权限收窄后跨分支回溯持续生效，历史公开快照不会重新暴露已移入字段。",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityButton(
                        text = "取消",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = "移入主角面板 (3)",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.Lock,
                        modifier = Modifier.weight(1.45f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoDirectorStateBoardContent(
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chrome),
    ) {
        ProtoInspectorHeader(
            isDirectorView = true,
            selectedFilter = "ALL",
            filters = listOf(
                "ALL" to "全部",
                "SCENE" to "世界公开",
                "PLAYER" to "主角",
                "suwan" to "苏晚",
            ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProtoPartitionShell(
                title = "世界公开",
                subtitleBadge = "全员可见 · 客观环境",
                badgeIcon = Icons.Rounded.Public,
                accent = scheme.onSurfaceVariant,
                leadingIcon = Icons.Rounded.Public,
                headerActionLabel = "整理归属",
                headerActionIcon = Icons.Rounded.SwapHoriz,
                palette = palette,
            ) {
                ProtoStateFieldRow(
                    field = ProtoStateField("当前时间", ProtoFieldValue.Text("寒潮前第 7 天 · 周三 08:15"), ""),
                    accent = scheme.primary,
                )
                ProtoStateFieldRow(
                    field = ProtoStateField("室外气温", ProtoFieldValue.Text("-7 °C · 强寒潮预警"), ""),
                    accent = scheme.primary,
                )
            }

            ProtoPartitionShell(
                title = "主角面板 · 陈默",
                subtitleBadge = "仅主角与主持人可见",
                badgeIcon = Icons.Rounded.Lock,
                accent = scheme.primary,
                leadingIcon = Icons.Rounded.Person,
                borderAccent = scheme.primary.copy(alpha = 0.36f),
                headerActionLabel = "调整权限",
                headerActionIcon = Icons.Rounded.Tune,
                palette = palette,
            ) {
                ProtoStateFieldRow(
                    field = ProtoStateField("随身空间", ProtoFieldValue.Meter(128, 1000, " m³"), ""),
                    accent = scheme.primary,
                )
                ProtoVisibilityGroupBox(
                    label = "仅主持人可见",
                    icon = Icons.Rounded.Shield,
                    accent = domain.warning,
                    fields = listOf(
                        ProtoStateField("空间暴露风险", ProtoFieldValue.Meter(4, 100), ""),
                    ),
                )
            }

            ProtoPartitionShell(
                title = "苏晚",
                subtitleBadge = "分级可见 · 默认仅本人与主持人",
                badgeIcon = Icons.Rounded.Lock,
                accent = scheme.secondary,
                avatarName = "苏晚",
                avatarSeed = "suwan-seat",
                headerActionLabel = "调整权限",
                headerActionIcon = Icons.Rounded.Tune,
                palette = palette,
            ) {
                ProtoStateFieldRow(
                    field = ProtoStateField("外在表现", ProtoFieldValue.Text("微寒，拎着两袋热关东煮"), ""),
                    accent = scheme.secondary,
                )
                ProtoVisibilityGroupBox(
                    label = "仅苏晚与主持人可见",
                    icon = Icons.Rounded.Lock,
                    accent = domain.info,
                    fields = listOf(
                        ProtoStateField("随身物品", ProtoFieldValue.Chips(listOf("旧钥匙串", "手写备忘录")), ""),
                        ProtoStateField("内心判断", ProtoFieldValue.Text("察觉陈默状态反常，暂且按兵不动"), ""),
                    ),
                )
                ProtoVisibilityGroupBox(
                    label = "仅主持人可见",
                    icon = Icons.Rounded.Shield,
                    accent = domain.warning,
                    fields = listOf(
                        ProtoStateField("信任度", ProtoFieldValue.Meter(62, 100), ""),
                    ),
                )
            }

            // 导演视角字段可见性切换预览卡片（含扩大可见范围警示）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.85.dp, domain.warning.copy(alpha = 0.38f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "字段权限示例 · 信任度",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        TheaterTagBadge(text = "导演可改", accent = scheme.primary, icon = Icons.Rounded.Tune)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfinityFilterChip(selected = true, onClick = {}, label = { Text("世界公开") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("仅主角与主持") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("仅苏晚与主持") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("仅主持人") })
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .background(domain.warning.copy(alpha = 0.12f))
                            .border(0.75.dp, domain.warning.copy(alpha = 0.35f), InfinityShapeTokens.Medium)
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                        Text(
                            text = "扩大为「世界公开」后，当前与后续在场角色均可读取此字段，请确认。",
                            style = MaterialTheme.typography.labelSmall,
                            color = domain.warning,
                        )
                    }
                }
            }

            InfinityButton(
                text = "新增状态字段",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(name = "01 玩家视角三层状态板(暗)", widthDp = 412, heightDp = 892, showBackground = true)
@Composable
fun TheaterStateV2_01_PlayerPerspectiveDark() {
    ProtoStateBoardTheme(dark = true) {
        ProtoPlayerStateBoardContent(palette = rememberTheaterObsidianPalette())
    }
}

@Preview(name = "02 玩家整理旧房字段弹层(暗)", widthDp = 412, heightDp = 892, showBackground = true)
@Composable
fun TheaterStateV2_02_PlayerBatchMigrateSheetDark() {
    ProtoStateBoardTheme(dark = true) {
        ProtoBatchMigrateSheetOverlay(palette = rememberTheaterObsidianPalette())
    }
}

@Preview(name = "03 导演视角分级与权限调节(暗)", widthDp = 412, heightDp = 960, showBackground = true)
@Composable
fun TheaterStateV2_03_DirectorPerspectiveDark() {
    ProtoStateBoardTheme(dark = true) {
        ProtoDirectorStateBoardContent(palette = rememberTheaterObsidianPalette())
    }
}

@Preview(name = "04 浅色窄屏大字号校验", widthDp = 360, heightDp = 800, fontScale = 1.15f, showBackground = true)
@Composable
fun TheaterStateV2_04_NarrowLargeFontLight() {
    ProtoStateBoardTheme(dark = false) {
        ProtoPlayerStateBoardContent(palette = rememberTheaterObsidianPalette())
    }
}
