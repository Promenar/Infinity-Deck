package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 剧场状态面板「导演模式 + 一键分区拖拽编辑」系统级原型（theater-state-director-edit-v4）：
 * 1) 统一更名「导演模式」，切换按钮迁入状态面板页签顶栏（不再放在房间设置内）；
 * 2) 非导演模式极致纯粹：无「新增」、无「整理归属」、无编辑噪声，仅保留清爽筛选栏与阅读卡片；
 * 3) 导演模式顶栏提供「编辑」一键进入一纵列分区编辑列表：所有字段类型（文本/数值/进度条/列表）收束为统一 56dp 双行紧凑行（进度条含微型进度条、其余含类型微标与值预览 + 右侧可见域胶囊与删除钮），支持长按/拖手柄上下重排及跨分区拖放归类，各分区头带独立「+」快增钮，空分区提供显式拖放区，轻点条目拉起统一字段编辑抽屉。
 */
private enum class DirProtoVis(val shortLabel: String) {
    PUBLIC("全员"),
    PLAYER_PRIVATE("仅主角"),
    ACTOR_SECRET("仅角色"),
    GM_ONLY("仅主持"),
}

private sealed interface DirProtoPreviewValue {
    data class Text(val text: String) : DirProtoPreviewValue
    data class Num(val text: String) : DirProtoPreviewValue
    data class Meter(val current: Int, val max: Int, val unit: String = "") : DirProtoPreviewValue
    data class Chips(val items: List<String>) : DirProtoPreviewValue
}

private data class DirProtoItem(
    val id: String,
    val label: String,
    val value: DirProtoPreviewValue,
    val vis: DirProtoVis,
    val actorShortLabel: String? = null,
)

@Composable
private fun DirProtoTheme(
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
private fun DirHeaderPillButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    filled: Boolean = false,
    onClick: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (filled) accent else accent.copy(alpha = 0.13f)
    val content = if (filled) scheme.onPrimary else accent
    val stroke = if (filled) Color.Transparent else accent.copy(alpha = 0.36f)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = if (filled) null else BorderStroke(0.75.dp, stroke),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DirModeSwitchPill(
    active: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (active) scheme.primary.copy(alpha = 0.18f) else palette.chip
    val stroke = if (active) scheme.primary.copy(alpha = 0.50f) else palette.hairline
    val content = if (active) scheme.primary else scheme.onSurfaceVariant
    Surface(
        onClick = {},
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.75.dp, stroke),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "导演模式",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = content,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DirBrowseHeader(
    isDirectorMode: Boolean,
    selectedFilter: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isDirectorMode) {
                    DirHeaderPillButton(
                        label = "编辑",
                        icon = Icons.Rounded.Edit,
                        accent = scheme.primary,
                    )
                }
                DirModeSwitchPill(active = isDirectorMode, palette = palette)
            }
        }
        val filterScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(filterScroll)
                .horizontalScroll(filterScroll)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("ALL" to "全部", "SCENE" to "世界公开", "PLAYER" to "主角", "suwan" to "苏晚", "laozhao" to "老赵").forEach { (id, label) ->
                InfinityFilterChip(
                    selected = selectedFilter == id,
                    onClick = {},
                    label = { Text(label, maxLines = 1, softWrap = false) },
                )
            }
        }
    }
}

@Composable
private fun DirEditModeHeader(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "编辑状态面板",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DirHeaderPillButton(
                    label = "新增",
                    icon = Icons.Rounded.Add,
                    accent = scheme.primary,
                    filled = false,
                )
                DirHeaderPillButton(
                    label = "完成",
                    icon = Icons.Rounded.Check,
                    accent = scheme.primary,
                    filled = true,
                )
            }
        }
        Text(
            text = "按住左侧手柄拖动排序或跨区归类，轻点条目修改内容",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
        )
        HorizontalDivider(color = palette.hairline.copy(alpha = 0.8f))
    }
}

@Composable
private fun DirBrowseCard(
    palette: TheaterObsidianPalette,
    borderAccent: Color? = null,
    content: @Composable () -> Unit,
) {
    val shape = InfinityShapeTokens.Large
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.card)
            .border(0.75.dp, borderAccent ?: palette.hairline, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun DirBrowseFieldRow(
    item: DirProtoItem,
    accent: Color,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    when (val v = item.value) {
        is DirProtoPreviewValue.Text -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(item.label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            Spacer(Modifier.width(12.dp))
            Text(v.text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        is DirProtoPreviewValue.Num -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(item.label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            Text(v.text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = scheme.onSurface, maxLines = 1, softWrap = false)
        }
        is DirProtoPreviewValue.Meter -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(item.label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("${v.current} / ${v.max}${v.unit}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = accent, maxLines = 1, softWrap = false)
            }
            InfinityLinearProgressIndicator(
                progress = { (v.current.toFloat() / v.max.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = palette.hairline.copy(alpha = 0.65f),
            )
        }
        is DirProtoPreviewValue.Chips -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(item.label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            val scroll = rememberScrollState()
            Row(
                modifier = Modifier.fillMaxWidth().horizontalFadingEdges(scroll).horizontalScroll(scroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                v.items.forEach { chip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.chip)
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(chip, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun DirBrowseBody(
    isDirectorMode: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 世界公开（非导演与导演浏览态均无「整理归属」杂乱按钮）
        DirBrowseCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.08f)).border(0.75.dp, palette.hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("世界公开", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(11.dp))
                        Text("全员可见的客观环境", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            DirBrowseFieldRow(DirProtoItem("p1", "地点", DirProtoPreviewValue.Text("城东老小区·602"), DirProtoVis.PUBLIC), scheme.primary, palette)
            DirBrowseFieldRow(DirProtoItem("p2", "天气", DirProtoPreviewValue.Text("阴，零下 7℃"), DirProtoVis.PUBLIC), scheme.primary, palette)
        }

        // 主角面板
        DirBrowseCard(palette = palette, borderAccent = scheme.primary.copy(alpha = 0.34f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.14f)).border(0.75.dp, scheme.primary.copy(alpha = 0.42f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("主角面板 (陈默)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                        Text("仅主角与主持人可见", style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1)
                    }
                }
            }
            DirBrowseFieldRow(DirProtoItem("m1", "倒计时", DirProtoPreviewValue.Text("T-7 天 06:42"), DirProtoVis.PLAYER_PRIVATE), scheme.primary, palette)
            DirBrowseFieldRow(DirProtoItem("m2", "空间容量", DirProtoPreviewValue.Num("1000 m³"), DirProtoVis.PLAYER_PRIVATE), scheme.primary, palette)
            DirBrowseFieldRow(DirProtoItem("m3", "体力", DirProtoPreviewValue.Meter(100, 100, " 点"), DirProtoVis.PLAYER_PRIVATE), scheme.primary, palette)
            DirBrowseFieldRow(DirProtoItem("m4", "已知", DirProtoPreviewValue.Chips(listOf("第 7 天双灾降临", "第 3 天江雪上门")), DirProtoVis.PLAYER_PRIVATE), scheme.primary, palette)
            if (isDirectorMode) {
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.7f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = scheme.error, modifier = Modifier.size(13.dp))
                    Text("仅主持人可见", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.error)
                }
                DirBrowseFieldRow(DirProtoItem("m5", "关注度", DirProtoPreviewValue.Meter(1, 100), DirProtoVis.GM_ONLY), scheme.error, palette)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.chip).padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Text("已隐藏 1 项非公开数值", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }

        // 苏晚
        DirBrowseCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TheaterActorAvatar(name = "苏晚", avatarPath = null, isGm = false, size = 28.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("苏晚", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(11.dp))
                        Text(if (isDirectorMode) "分级可见" else "角色外在公开", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            if (isDirectorMode) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("外在公开", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                }
            }
            DirBrowseFieldRow(DirProtoItem("s1", "状态", DirProtoPreviewValue.Text("刚进门，端着关东煮"), DirProtoVis.PUBLIC), domain.warning, palette)
            if (isDirectorMode) {
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.7f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(13.dp))
                    Text("仅苏晚与主持人", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = domain.warning)
                }
                DirBrowseFieldRow(DirProtoItem("s2", "好感", DirProtoPreviewValue.Meter(42, 100), DirProtoVis.ACTOR_SECRET, "仅苏晚"), domain.warning, palette)
                DirBrowseFieldRow(DirProtoItem("s3", "信任", DirProtoPreviewValue.Meter(68, 100), DirProtoVis.ACTOR_SECRET, "仅苏晚"), domain.warning, palette)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.chip).padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Text("已隐藏 2 项非公开数值", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DirEditSectionHeader(
    title: String,
    count: Int,
    leading: @Composable () -> Unit,
    dropTargetLabel: String? = null,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val highlighted = dropTargetLabel != null
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (highlighted) {
                    Modifier
                        .clip(shape)
                        .background(scheme.primary.copy(alpha = 0.12f))
                        .border(0.75.dp, scheme.primary.copy(alpha = 0.45f), shape)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                } else {
                    Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 2.dp)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        leading()
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) scheme.primary else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (dropTargetLabel != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = dropTargetLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.chip)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        InfinityIconButton(
            icon = Icons.Rounded.Add,
            contentDescription = "向该分区新增字段",
            onClick = {},
            variant = InfinityIconButtonVariant.Surface,
            size = InfinityIconButtonSize.Compact,
        )
    }
}

@Composable
private fun DirEditVisibilityPill(
    vis: DirProtoVis,
    customLabel: String?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (accent, icon) = when (vis) {
        DirProtoVis.PUBLIC -> scheme.onSurfaceVariant to Icons.Rounded.Public
        DirProtoVis.PLAYER_PRIVATE -> scheme.primary to Icons.Rounded.Lock
        DirProtoVis.ACTOR_SECRET -> domain.warning to Icons.Rounded.Lock
        DirProtoVis.GM_ONLY -> scheme.error to Icons.Rounded.Shield
    }
    Surface(
        onClick = {},
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            Text(
                text = customLabel ?: vis.shortLabel,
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
private fun DirEditCompactFieldRow(
    item: DirProtoItem,
    palette: TheaterObsidianPalette,
    dragging: Boolean = false,
    ghosted: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = RoundedCornerShape(12.dp)
    val accent = when (item.vis) {
        DirProtoVis.PUBLIC -> scheme.primary
        DirProtoVis.PLAYER_PRIVATE -> scheme.primary
        DirProtoVis.ACTOR_SECRET -> domain.warning
        DirProtoVis.GM_ONLY -> scheme.error
    }
    val rowBg = when {
        dragging -> if (palette.isDark) palette.chrome else scheme.surfaceContainerHigh
        ghosted -> palette.card.copy(alpha = 0.42f)
        else -> palette.card
    }
    val borderColor = when {
        dragging -> scheme.primary
        ghosted -> palette.hairline.copy(alpha = 0.45f)
        else -> palette.hairline
    }
    val borderWidth = if (dragging) 1.5.dp else 0.75.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (dragging) Modifier.shadow(10.dp, shape) else Modifier)
            .clip(shape)
            .background(rowBg)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = {})
            .padding(start = 6.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 1. 左侧拖拽手柄
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 34.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "拖动排序或跨区归类",
                tint = if (dragging) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.58f),
                modifier = Modifier.size(18.dp),
            )
        }

        // 2. 中间双行统一紧凑内容区（适配全部 4 种字段类型）
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (ghosted) scheme.onSurface.copy(alpha = 0.42f) else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (val v = item.value) {
                    is DirProtoPreviewValue.Meter -> {
                        val ratio = (v.current.toFloat() / v.max.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .size(width = 30.dp, height = 5.dp)
                                .clip(CircleShape)
                                .background(palette.hairline.copy(alpha = 0.75f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceAtLeast(0.08f))
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                        }
                        Text(
                            text = "${v.current}/${v.max}${v.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    is DirProtoPreviewValue.Num -> {
                        DirMicroTypeTag("数值", palette)
                        Text(
                            text = v.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    is DirProtoPreviewValue.Text -> {
                        DirMicroTypeTag("文本", palette)
                        Text(
                            text = v.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    is DirProtoPreviewValue.Chips -> {
                        DirMicroTypeTag("列表 ${v.items.size}", palette)
                        Text(
                            text = v.items.joinToString("、"),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 3. 右侧可见域胶囊 + 单键删除按钮
        DirEditVisibilityPill(vis = item.vis, customLabel = item.actorShortLabel)
        InfinityIconButton(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = "删除字段",
            onClick = {},
            variant = InfinityIconButtonVariant.DestructiveSurface,
            size = InfinityIconButtonSize.Compact,
        )
    }
}

@Composable
private fun DirMicroTypeTag(
    label: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(palette.chip)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DirDropInsertionLine() {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(scheme.primary),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(scheme.primary),
        )
    }
}

@Composable
private fun DirEmptyPartitionDropZone(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(palette.card.copy(alpha = 0.55f))
            .border(0.75.dp, palette.hairline, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "拖入字段至此分区，或点右侧 + 新增",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DirEditListBody(
    palette: TheaterObsidianPalette,
    showCrossDragDemo: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 分区 1：世界公开
        DirEditSectionHeader(
            title = "世界公开",
            count = if (showCrossDragDemo) 2 else 2,
            leading = {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.08f)).border(0.75.dp, palette.hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                }
            },
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("w1", "地点", DirProtoPreviewValue.Text("城东老小区·602"), DirProtoVis.PUBLIC),
            palette = palette,
        )
        if (showCrossDragDemo) {
            DirEditCompactFieldRow(
                item = DirProtoItem("w2", "空间容量", DirProtoPreviewValue.Num("1000 m³"), DirProtoVis.PUBLIC),
                palette = palette,
                ghosted = true,
            )
        } else {
            DirEditCompactFieldRow(
                item = DirProtoItem("w2", "天气", DirProtoPreviewValue.Text("阴，零下 7℃"), DirProtoVis.PUBLIC),
                palette = palette,
            )
        }

        // 分区 2：主角面板
        DirEditSectionHeader(
            title = "主角面板 (陈默)",
            count = 4,
            leading = {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.14f)).border(0.75.dp, scheme.primary.copy(alpha = 0.42f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                }
            },
            dropTargetLabel = if (showCrossDragDemo) "松手移入 · 仅主角" else null,
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("p1", "倒计时", DirProtoPreviewValue.Text("T-7 天 06:42"), DirProtoVis.PLAYER_PRIVATE),
            palette = palette,
        )
        if (showCrossDragDemo) {
            DirDropInsertionLine()
            DirEditCompactFieldRow(
                item = DirProtoItem("drag", "空间容量", DirProtoPreviewValue.Num("1000 m³"), DirProtoVis.PLAYER_PRIVATE),
                palette = palette,
                dragging = true,
            )
        } else {
            DirEditCompactFieldRow(
                item = DirProtoItem("p2", "空间容量", DirProtoPreviewValue.Num("1000 m³"), DirProtoVis.PLAYER_PRIVATE),
                palette = palette,
            )
        }
        DirEditCompactFieldRow(
            item = DirProtoItem("p3", "体力", DirProtoPreviewValue.Meter(100, 100, " 点"), DirProtoVis.PLAYER_PRIVATE),
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("p4", "已知", DirProtoPreviewValue.Chips(listOf("第 7 天双灾降临", "第 3 天江雪上门")), DirProtoVis.PLAYER_PRIVATE),
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("p5", "关注度", DirProtoPreviewValue.Meter(1, 100), DirProtoVis.GM_ONLY),
            palette = palette,
        )

        // 分区 3：苏晚
        DirEditSectionHeader(
            title = "苏晚",
            count = 3,
            leading = { TheaterActorAvatar(name = "苏晚", avatarPath = null, isGm = false, size = 22.dp) },
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("s1", "状态", DirProtoPreviewValue.Text("刚进门，端着关东煮"), DirProtoVis.PUBLIC),
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("s2", "好感", DirProtoPreviewValue.Meter(42, 100), DirProtoVis.ACTOR_SECRET, "仅苏晚"),
            palette = palette,
        )
        DirEditCompactFieldRow(
            item = DirProtoItem("s3", "信任", DirProtoPreviewValue.Meter(68, 100), DirProtoVis.ACTOR_SECRET, "仅苏晚"),
            palette = palette,
        )

        // 分区 4：老赵（空分区投放槽演示）
        DirEditSectionHeader(
            title = "老赵",
            count = 0,
            leading = { TheaterActorAvatar(name = "老赵", avatarPath = null, isGm = false, size = 22.dp) },
            palette = palette,
        )
        DirEmptyPartitionDropZone(palette = palette)
    }
}

@Preview(name = "01 非导演模式-极简阅读与顶栏导演模式开关(暗色)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterDirEdit_01_PlayerCleanDark() {
    DirProtoTheme(dark = true) {
        val palette = rememberTheaterObsidianPalette()
        Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
            DirBrowseHeader(isDirectorMode = false, selectedFilter = "ALL", palette = palette)
            DirBrowseBody(isDirectorMode = false, palette = palette)
        }
    }
}

@Preview(name = "02 导演模式-浏览态与一键编辑入口(暗色)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterDirEdit_02_DirectorBrowseDark() {
    DirProtoTheme(dark = true) {
        val palette = rememberTheaterObsidianPalette()
        Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
            DirBrowseHeader(isDirectorMode = true, selectedFilter = "ALL", palette = palette)
            DirBrowseBody(isDirectorMode = true, palette = palette)
        }
    }
}

@Preview(name = "03 导演模式-一纵列分区拖拽编辑列表(暗色)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterDirEdit_03_DirectorEditListDark() {
    DirProtoTheme(dark = true) {
        val palette = rememberTheaterObsidianPalette()
        Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
            DirEditModeHeader(palette = palette)
            DirEditListBody(palette = palette, showCrossDragDemo = false)
        }
    }
}

@Preview(name = "04 导演编辑态-跨分区拖入归类实时反馈(暗色)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterDirEdit_04_CrossPartitionDragDark() {
    DirProtoTheme(dark = true) {
        val palette = rememberTheaterObsidianPalette()
        Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
            DirEditModeHeader(palette = palette)
            DirEditListBody(palette = palette, showCrossDragDemo = true)
        }
    }
}

@Preview(name = "05 导演编辑列表-窄屏大字压力校验(浅色)", widthDp = 360, heightDp = 820, fontScale = 1.15f, showBackground = true)
@Composable
fun TheaterDirEdit_05_EditListNarrowLight() {
    DirProtoTheme(dark = false) {
        val palette = rememberTheaterObsidianPalette()
        Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
            DirEditModeHeader(palette = palette)
            DirEditListBody(palette = palette, showCrossDragDemo = false)
        }
    }
}
