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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 剧场消息操作行底纹重叠、间距统一与去 MD3 胶囊化高保真原型 · theater-action-row-fix-v1
// =================================================================================================

private fun actionRowFixPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

@Composable
private fun ActionRowFixPreviewFrame(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(preferences = actionRowFixPrefs(dark)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val bg = MaterialTheme.colorScheme.background
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoSectionLabel(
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
            shape = InfinityShapeTokens.Small,
            color = accent.copy(alpha = if (dark) 0.16f else 0.11f),
            border = BorderStroke(0.5.dp, accent.copy(alpha = if (dark) 0.30f else 0.24f)),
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
private fun ProtoGhostActionIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    simulateHoverBackdrop: Boolean = false,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    val hoverBg = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (simulateHoverBackdrop) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(hoverBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
            }
        } else {
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Standard,
                contentDescription = contentDescription,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** 方案 A：统一无底纹 Ghost 图标行（将「绘制画面」内联收归 AssistantActionRow 统一 48dp 等距栅格）。 */
@Composable
private fun ProtoOptionAActionRow(
    showHoverDemo: Boolean,
    timestamp: String = "18:46",
) {
    val scheme = MaterialTheme.colorScheme
    val metaStyle = InfinityTypography.labelSmall.copy(
        color = scheme.onSurfaceVariant,
        fontFeatureSettings = "tnum",
    )
    Box(modifier = Modifier.fillMaxWidth().height(36.dp)) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .layout { measurable, constraints ->
                    // 48dp 槽内 18dp 图标左内缩 15dp；负出血使首枚图标光学左对齐正文
                    val bleed = 15.dp.roundToPx()
                    val row = measurable.measure(
                        constraints.copy(
                            minWidth = constraints.maxWidth + bleed,
                            maxWidth = constraints.maxWidth + bleed,
                        ),
                    )
                    layout(constraints.maxWidth, row.height) { row.placeRelative(-bleed, 0) }
                }
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProtoGhostActionIcon(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = "绘制画面",
                tint = scheme.primary,
                simulateHoverBackdrop = showHoverDemo,
            )
            ProtoGhostActionIcon(
                icon = Icons.Rounded.ContentCopy,
                contentDescription = "复制",
                simulateHoverBackdrop = showHoverDemo,
            )
            ProtoGhostActionIcon(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "朗读",
            )
            ProtoGhostActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = "重新生成",
            )
            ProtoGhostActionIcon(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "更多",
            )
            Spacer(Modifier.weight(1f))
            Text(text = timestamp, style = metaStyle, maxLines = 1, softWrap = false)
        }
    }
}

/** 方案 B：保留文字标签的微圆角主题按钮（InfinityStripActionButton 8dp）+ 禁用负出血 + 统一 8dp 视觉空气缝。 */
@Composable
private fun ProtoOptionBActionRow(
    showHoverDemo: Boolean,
    timestamp: String = "18:46",
) {
    val scheme = MaterialTheme.colorScheme
    val metaStyle = InfinityTypography.labelSmall.copy(
        color = scheme.onSurfaceVariant,
        fontFeatureSettings = "tnum",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityStripActionButton(
            text = "绘制画面",
            icon = Icons.Rounded.AutoAwesome,
            emphasized = true,
            onClick = {},
        )
        // 48dp 槽内 40dp 圆底左侧留白 4dp + 4dp 间距 = 8dp 视觉空气缝，与相邻图标圆底间 8dp 空气缝严格一致
        Spacer(Modifier.width(4.dp))
        ProtoGhostActionIcon(
            icon = Icons.Rounded.ContentCopy,
            contentDescription = "复制",
            simulateHoverBackdrop = showHoverDemo,
        )
        ProtoGhostActionIcon(
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "朗读",
        )
        ProtoGhostActionIcon(
            icon = Icons.Rounded.Refresh,
            contentDescription = "重新生成",
        )
        ProtoGhostActionIcon(
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = "更多",
        )
        Spacer(Modifier.weight(1f))
        Text(text = timestamp, style = metaStyle, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ProtoSampleActorTurn(
    speaker: String,
    initial: String,
    accent: Color,
    body: String,
    actionRow: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                )
            }
            Text(
                text = speaker,
                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
        }
        Text(
            text = body,
            style = InfinityTypography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = scheme.onSurface,
        )
        actionRow()
    }
}

@Composable
private fun ProtoGmPrivateReplyCleanRow() {
    val scheme = MaterialTheme.colorScheme
    val metaStyle = InfinityTypography.labelSmall.copy(
        color = scheme.onSurfaceVariant,
        fontFeatureSettings = "tnum",
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(scheme.tertiary.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.tertiary, modifier = Modifier.size(13.dp))
            }
            Text(
                text = "主持人",
                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.tertiary,
            )
            Icon(Icons.Rounded.Lock, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
            Text(
                text = "戏外主持 · 私聊回复",
                style = InfinityTypography.labelMedium,
                color = scheme.primary,
            )
        }
        Text(
            text = "现在想让我做什么？查状态、掷骰、还是先问一件只有我知道的事。",
            style = InfinityTypography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = scheme.onSurface,
        )
        Box(modifier = Modifier.fillMaxWidth().height(36.dp)) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .layout { measurable, constraints ->
                        val bleed = 15.dp.roundToPx()
                        val row = measurable.measure(
                            constraints.copy(
                                minWidth = constraints.maxWidth + bleed,
                                maxWidth = constraints.maxWidth + bleed,
                            ),
                        )
                        layout(constraints.maxWidth, row.height) { row.placeRelative(-bleed, 0) }
                    }
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProtoGhostActionIcon(Icons.Rounded.ContentCopy, "复制", simulateHoverBackdrop = true)
                ProtoGhostActionIcon(Icons.AutoMirrored.Rounded.VolumeUp, "朗读")
                ProtoGhostActionIcon(Icons.Rounded.Refresh, "重新生成")
                ProtoGhostActionIcon(Icons.Rounded.MoreHoriz, "更多")
                Spacer(Modifier.weight(1f))
                Text(text = "20:28", style = metaStyle, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun ProtoUnifiedStudioInlineStrips() {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 主持人绘制建议条（由 MD3 全胶囊收敛为 8dp InfinityStripActionButton）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Medium,
            color = scheme.primary.copy(alpha = if (dark) 0.10f else 0.07f),
            border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = if (dark) 0.28f else 0.22f)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("建议绘制插画", style = InfinityTypography.labelSmall, color = scheme.primary, maxLines = 1)
                    Text(
                        "雨夜老楼道停电瞬间",
                        style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                InfinityStripActionButton(text = "微调", emphasized = false, onClick = {})
                InfinityStripActionButton(text = "生成", emphasized = true, onClick = {})
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    onClick = {},
                )
            }
        }
        // 舞台媒体失败条（同步收敛为 8dp InfinityStripActionButton）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Medium,
            color = scheme.error.copy(alpha = if (dark) 0.11f else 0.07f),
            border = BorderStroke(0.75.dp, scheme.error.copy(alpha = if (dark) 0.30f else 0.24f)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = scheme.error, modifier = Modifier.size(16.dp))
                Text(
                    text = "绘制失败：上游连接超时",
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityStripActionButton(
                    text = "重试",
                    emphasized = true,
                    accentOverride = scheme.error,
                    onClick = {},
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "删除",
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun TheaterActionRowFixShowcase() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    ProtoSectionLabel(
        title = "方案 A · 统一 Ghost 图标操作行",
        badge = "推荐 · 零胶囊 · 48dp 等距",
        accent = scheme.primary,
    )
    ProtoSampleActorTurn(
        speaker = "老赵",
        initial = "老",
        accent = domain.warning,
        body = "黄铜门牌磕得烦人，老赵伸手一按，把那片铁捏稳，指腹蹭下满手水锈。",
    ) {
        ProtoOptionAActionRow(showHoverDemo = false)
        ProtoOptionAActionRow(showHoverDemo = true, timestamp = "悬停底纹校验")
    }

    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.24f))

    ProtoSectionLabel(
        title = "方案 B · 主题化微圆角按钮",
        badge = "8dp 扁平 · 等距",
        accent = scheme.secondary,
    )
    ProtoSampleActorTurn(
        speaker = "温瑜",
        initial = "温",
        accent = scheme.primary,
        body = "温瑜靠在墙边，白大褂下摆被潮气贴住小腿，垂眼看着漫过来的水线。",
    ) {
        ProtoOptionBActionRow(showHoverDemo = false)
        ProtoOptionBActionRow(showHoverDemo = true, timestamp = "悬停底纹校验")
    }

    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.24f))

    ProtoSectionLabel(
        title = "戏外私聊 + 舞台内联条去胶囊化",
        badge = "同步收敛",
        accent = scheme.tertiary,
    )
    ProtoGmPrivateReplyCleanRow()
    ProtoUnifiedStudioInlineStrips()
}

@Preview(name = "ActionRowFix Dark", widthDp = 411, heightDp = 880, showBackground = true)
@Composable
internal fun TheaterActionRowFixDarkPreview() {
    ActionRowFixPreviewFrame(dark = true) {
        TheaterActionRowFixShowcase()
    }
}

@Preview(name = "ActionRowFix Light", widthDp = 411, heightDp = 880, showBackground = true)
@Composable
internal fun TheaterActionRowFixLightPreview() {
    ActionRowFixPreviewFrame(dark = false) {
        TheaterActionRowFixShowcase()
    }
}
