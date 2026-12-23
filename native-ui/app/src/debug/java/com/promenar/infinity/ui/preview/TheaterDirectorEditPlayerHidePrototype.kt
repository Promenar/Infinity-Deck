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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * 导演模式状态板编辑态与字段编辑抽屉隐藏「主角状态」局部对照原型（theater-director-edit-hide-player-v1）：
 * 1) 导演模式编辑态：移除空的「主角状态」分区，公共状态下方直接承接角色分区，顶栏「添加」默认指向公共状态；
 * 2) 导演模式字段编辑抽屉：归属行仅保留「公共状态」与全部角色，隐藏「主角状态」芯片；
 * 3) 扮演模式编辑态（对照）：完整保留「主角状态」分区与归属选项。
 */
@Composable
private fun DirectorHidePlayerProtoTheme(
    dark: Boolean = true,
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
private fun ProtoStateHeaderPill(
    label: String,
    filled: Boolean,
    isAdd: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (filled) scheme.primary else scheme.primary.copy(alpha = 0.14f)
    val content = if (filled) scheme.onPrimary else scheme.primary
    Surface(
        shape = InfinityShapeTokens.Capsule,
        color = container,
        border = if (filled) null else BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.36f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isAdd) Icons.Rounded.Add else Icons.Rounded.Check,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(13.dp),
            )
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
private fun ProtoEditSectionHeader(
    title: String,
    count: Int,
    isShared: Boolean,
    isPlayer: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            val tint = when {
                isShared -> scheme.primary
                isPlayer -> scheme.tertiary
                else -> scheme.secondary
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isShared) Icons.Rounded.Public else Icons.Rounded.Person,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(palette.card)
                .border(0.7.dp, palette.hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun ProtoEditFieldRow(
    label: String,
    valueText: String,
    visBadge: String,
    visTint: Color,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = palette.card,
        border = BorderStroke(0.7.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = InfinityShapeTokens.Capsule,
                color = visTint.copy(alpha = 0.14f),
                border = BorderStroke(0.6.dp, visTint.copy(alpha = 0.35f)),
            ) {
                Text(
                    text = visBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = visTint,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ProtoEmptyDropZone(
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.card.copy(alpha = 0.45f))
            .border(0.7.dp, palette.hairline, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "拖拽字段到此处，或点右侧 + 新增",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProtoStateBoardEditScreen(
    isDirectorParticipation: Boolean,
    dark: Boolean = true,
) {
    DirectorHidePlayerProtoTheme(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        val palette = rememberTheaterObsidianPalette()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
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
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "编辑状态板",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProtoStateHeaderPill(label = "添加", filled = false, isAdd = true)
                    ProtoStateHeaderPill(label = "完成", filled = true, isAdd = false)
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProtoEditSectionHeader(
                    title = "公共状态",
                    count = 2,
                    isShared = true,
                    isPlayer = false,
                    palette = palette,
                )
                ProtoEditFieldRow("当前章", "第 26 章 · 风暴前夜", "全员", scheme.primary, palette)
                ProtoEditFieldRow("外部压力指数", "62 / 100", "全员", scheme.primary, palette)

                if (!isDirectorParticipation) {
                    ProtoEditSectionHeader(
                        title = "主角状态",
                        count = 1,
                        isShared = false,
                        isPlayer = true,
                        palette = palette,
                    )
                    ProtoEditFieldRow("随身空间余量", "820 / 1000 m³", "仅主角", scheme.tertiary, palette)
                }

                ProtoEditSectionHeader(
                    title = "何瑞斯·梵",
                    count = 1,
                    isShared = false,
                    isPlayer = false,
                    palette = palette,
                )
                ProtoEditFieldRow("火星议会监视强度", "高（贴身监控）", "仅角色", scheme.secondary, palette)

                ProtoEditSectionHeader(
                    title = "凯拉斯·索恩",
                    count = 0,
                    isShared = false,
                    isPlayer = false,
                    palette = palette,
                )
                ProtoEmptyDropZone(palette = palette)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtoFieldEditorOwnerPicker(
    isDirectorParticipation: Boolean,
    dark: Boolean = true,
) {
    DirectorHidePlayerProtoTheme(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        val palette = rememberTheaterObsidianPalette()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.XLarge,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "添加状态字段",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "归属分区",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            InfinityFilterChip(
                                selected = isDirectorParticipation,
                                onClick = {},
                                label = { Text("公共状态", maxLines = 1, softWrap = false) },
                            )
                            if (!isDirectorParticipation) {
                                InfinityFilterChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text("主角状态", maxLines = 1, softWrap = false) },
                                )
                            }
                            InfinityFilterChip(
                                selected = false,
                                onClick = {},
                                label = { Text("何瑞斯·梵", maxLines = 1, softWrap = false) },
                            )
                            InfinityFilterChip(
                                selected = false,
                                onClick = {},
                                label = { Text("凯拉斯·索恩", maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "可见范围",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            InfinityFilterChip(
                                selected = true,
                                onClick = {},
                                label = {
                                    Text(
                                        if (isDirectorParticipation) "全员可见" else "仅主角与主持",
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                        ) { Text("取消") }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                        ) { Text("保存") }
                    }
                }
            }
        }
    }
}

@Preview(name = "1_导演模式编辑态_深色", widthDp = 390, heightDp = 560)
@Composable
fun DirectorModeEditBoardDarkPreview() {
    ProtoStateBoardEditScreen(isDirectorParticipation = true, dark = true)
}

@Preview(name = "2_导演模式添加字段_深色", widthDp = 390, heightDp = 360)
@Composable
fun DirectorModeFieldEditorDarkPreview() {
    ProtoFieldEditorOwnerPicker(isDirectorParticipation = true, dark = true)
}

@Preview(name = "3_扮演模式编辑态对照_深色", widthDp = 390, heightDp = 560)
@Composable
fun RoleplayModeEditBoardDarkPreview() {
    ProtoStateBoardEditScreen(isDirectorParticipation = false, dark = true)
}

@Preview(name = "4_导演模式编辑态_浅色", widthDp = 390, heightDp = 560)
@Composable
fun DirectorModeEditBoardLightPreview() {
    ProtoStateBoardEditScreen(isDirectorParticipation = true, dark = false)
}
