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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离高保真原型：`theater-npc-actor-player-v1`
 * 验收范围：
 * 1. 玩家模式（非导演态）NPC 状态卡双区展示：「主角与苏晚」可视化面板 + 「全员可见（外在）」存量区含「一键收窄」按钮 + 隐藏字段计数栏；
 * 2. 导演模式一纵列编辑列表：NPC 分区 4 档权限胶囊（主角与苏晚 / 仅苏晚 / 全员 / 仅主持）颜色、图标与短文案区分；
 * 3. 新增/编辑状态字段抽屉（窄屏 360dp + 1.15x 大字号）：NPC「可见范围」4 档单选芯片与当前选中项受众说明行。
 */

private enum class ProtoNpcVis { ACTOR_PLAYER, ACTOR_SECRET, PUBLIC, GM_ONLY }

private data class ProtoField(
    val label: String,
    val type: String,
    val summary: String,
    val meterRatio: Float? = null,
    val vis: ProtoNpcVis,
    val items: List<String> = emptyList(),
)

@Composable
private fun ProtoHost(darkTheme: Boolean, content: @Composable (TheaterObsidianPalette) -> Unit) {
    InfinityTheme(
        darkTheme = darkTheme,
        preferences = InfinityThemePreferences(
            mode = if (darkTheme) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        ),
    ) {
        val palette = rememberTheaterObsidianPalette()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.canvas)
                .padding(12.dp),
        ) {
            content(palette)
        }
    }
}

@Composable
private fun protoVisMeta(vis: ProtoNpcVis, actorName: String): Triple<Color, ImageVector, String> {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    return when (vis) {
        ProtoNpcVis.ACTOR_PLAYER -> Triple(scheme.primary, Icons.Rounded.Group, "主角与$actorName")
        ProtoNpcVis.ACTOR_SECRET -> Triple(domain.warning, Icons.Rounded.Lock, "仅$actorName")
        ProtoNpcVis.PUBLIC -> Triple(scheme.onSurfaceVariant, Icons.Rounded.Public, "全员")
        ProtoNpcVis.GM_ONLY -> Triple(scheme.error, Icons.Rounded.Shield, "仅主持")
    }
}

@Composable
private fun ProtoTierHeader(
    label: String,
    icon: ImageVector,
    accent: Color,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailingAction?.invoke()
    }
}

@Composable
private fun ProtoBrowseFieldItem(
    field: ProtoField,
    palette: TheaterObsidianPalette,
    accentColor: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (field.type) {
            "meter" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = field.summary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(palette.hairline),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((field.meterRatio ?: 0.5f).coerceIn(0.04f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }
            "list" -> {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    field.items.forEach { item ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.chip)
                                .border(0.5.dp, palette.hairline, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 96.dp),
                    )
                    Text(
                        text = field.summary,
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
private fun ProtoNpcPlayerBrowseFrame(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    val actorPlayerFields = listOf(
        ProtoField("好感度", "meter", "68 / 100", 0.68f, ProtoNpcVis.ACTOR_PLAYER),
        ProtoField("心理状态", "text", "表面冷静，已开始信任陈默的异常直觉与判断力", null, ProtoNpcVis.ACTOR_PLAYER),
        ProtoField("随身物品", "list", "", null, ProtoNpcVis.ACTOR_PLAYER, listOf("军用急救包", "公寓备用钥匙", "手摇电筒")),
    )
    val publicFields = listOf(
        ProtoField("体表状态", "text", "袖口微湿，左腕有轻微擦伤", null, ProtoNpcVis.PUBLIC),
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 顶栏（玩家模式）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "状态面板",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Surface(
                onClick = {},
                shape = CircleShape,
                color = palette.chip,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("导演模式", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }

        // NPC 角色卡（玩家模式可见 ACTOR_PLAYER + PUBLIC，隐藏 ACTOR_SECRET / GM_ONLY）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = palette.card,
            border = BorderStroke(0.75.dp, palette.hairline),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TheaterActorAvatar(name = "苏晚", avatarPath = null, isGm = false, size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "苏晚",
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
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                            Text(
                                text = "对其他角色隔离 · 含外在公开项",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 分区 1：主角与苏晚（ACTOR_PLAYER）
                ProtoTierHeader(
                    label = "主角与苏晚可见（其他角色不可见）",
                    icon = Icons.Rounded.Group,
                    accent = scheme.primary,
                )
                actorPlayerFields.forEach { field ->
                    ProtoBrowseFieldItem(field = field, palette = palette, accentColor = scheme.primary)
                }

                HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)

                // 分区 2：全员可见（存量外在字段）+ 玩家一键无损收窄入口
                ProtoTierHeader(
                    label = "全员可见（外在）",
                    icon = Icons.Rounded.Public,
                    accent = scheme.onSurfaceVariant,
                    trailingAction = {
                        Surface(
                            onClick = {},
                            shape = CircleShape,
                            color = scheme.primary.copy(alpha = 0.12f),
                            border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = 0.34f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                                Text(
                                    text = "收窄权限",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    },
                )
                publicFields.forEach { field ->
                    ProtoBrowseFieldItem(field = field, palette = palette, accentColor = scheme.onSurfaceVariant)
                }

                // 仍受防剧透保护的隐藏计数条（ACTOR_SECRET + GM_ONLY）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.chip)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text(
                        text = "另有 2 项非公开字段，开启导演模式可查看",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoDirectorEditFrame(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    val rows = listOf(
        ProtoField("好感度", "meter", "68/100", 0.68f, ProtoNpcVis.ACTOR_PLAYER),
        ProtoField("真实动机", "text", "怀疑城东仓库藏有封锁真相", null, ProtoNpcVis.ACTOR_SECRET),
        ProtoField("体表状态", "text", "左腕轻微擦伤", null, ProtoNpcVis.PUBLIC),
        ProtoField("潜伏期计数", "number", "2 天", null, ProtoNpcVis.GM_ONLY),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 导演编辑顶栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
            Text(
                text = "编辑状态面板",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = {},
                shape = CircleShape,
                color = scheme.primary,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(13.dp))
                    Text("完成", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.onPrimary, maxLines = 1, softWrap = false)
                }
            }
        }

        // NPC 分区头
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            TheaterActorAvatar(name = "苏晚", avatarPath = null, isGm = false, size = 22.dp)
            Text(
                text = "苏晚",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.chip)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text("4", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            InfinityIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "新增字段",
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
                size = InfinityIconButtonSize.Compact,
            )
        }

        // 4 档权限字段紧凑行
        rows.forEach { row ->
            val (accent, icon, visLabel) = protoVisMeta(row.vis, "苏晚")
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.card)
                    .border(0.75.dp, palette.hairline, shape)
                    .padding(start = 4.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(width = 24.dp, height = 34.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.DragIndicator, contentDescription = null, tint = scheme.onSurfaceVariant.copy(alpha = 0.58f), modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (row.meterRatio != null) {
                            Box(
                                modifier = Modifier
                                    .size(width = 30.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(palette.hairline),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(row.meterRatio)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(palette.chip)
                                    .border(0.5.dp, palette.hairline, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = if (row.type == "number") "数值" else "文本",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Text(
                            text = row.summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    onClick = {},
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(0.6.dp, accent.copy(alpha = 0.32f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
                        Text(
                            text = visLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                InfinityIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "删除字段",
                    onClick = {},
                    variant = InfinityIconButtonVariant.DestructiveSurface,
                    size = InfinityIconButtonSize.Compact,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtoFieldEditorSheetFrame(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.chrome,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "新增状态字段",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            InfinityTextField(
                value = "好感度",
                onValueChange = {},
                label = { Text("字段名称") },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("归属卡片", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("世界公开", maxLines = 1, softWrap = false) })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("主角面板 (陈默)", maxLines = 1, softWrap = false) })
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("苏晚", maxLines = 1, softWrap = false) })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("老赵", maxLines = 1, softWrap = false) })
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("可见范围", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("主角、苏晚与主持", maxLines = 1, softWrap = false) })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("仅苏晚与主持", maxLines = 1, softWrap = false) })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("全员可见", maxLines = 1, softWrap = false) })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("仅主持人", maxLines = 1, softWrap = false) })
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.primary.copy(alpha = 0.08f))
                        .border(0.5.dp, scheme.primary.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, tint = scheme.primary, modifier = Modifier.padding(top = 1.dp).size(13.dp))
                    Text(
                        text = "默认档位：主持人结算、苏晚发言与你的状态面板可见；其他角色与公开旁白不可见。",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Spacer(Modifier.weight(1f))
                InfinityButton(
                    text = "取消",
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                )
                InfinityButton(
                    text = "保存",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                )
            }
        }
    }
}

@Preview(name = "1. 玩家态 NPC 双区与一键收窄（深色）", widthDp = 380, showBackground = true, backgroundColor = 0xFF0A0B0E)
@Composable
fun TheaterNpcActorPlayerBrowseDarkPreview() {
    ProtoHost(darkTheme = true) { ProtoNpcPlayerBrowseFrame(it) }
}

@Preview(name = "2. 导演编辑态 NPC 四档权限（深色）", widthDp = 380, showBackground = true, backgroundColor = 0xFF0A0B0E)
@Composable
fun TheaterNpcActorPlayerDirectorEditDarkPreview() {
    ProtoHost(darkTheme = true) { ProtoDirectorEditFrame(it) }
}

@Preview(name = "3. 字段编辑器四档可见范围（1.15x 窄屏）", widthDp = 360, fontScale = 1.15f, showBackground = true, backgroundColor = 0xFF0A0B0E)
@Composable
fun TheaterNpcActorPlayerEditorSheetLargePreview() {
    ProtoHost(darkTheme = true) { ProtoFieldEditorSheetFrame(it) }
}

@Preview(name = "4. 玩家态 NPC 双区（浅色）", widthDp = 380, showBackground = true, backgroundColor = 0xFFF7F8FA)
@Composable
fun TheaterNpcActorPlayerBrowseLightPreview() {
    ProtoHost(darkTheme = false) { ProtoNpcPlayerBrowseFrame(it) }
}
