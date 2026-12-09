package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Portrait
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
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
 * 剧场角色头像设置高保真原型（theater-avatar-settings-v1）：
 * 1) 房内席位编辑器（TheaterInPaneSeatEditor）新增「角色头像」独立卡片：支持从立绘取景、选图 1:1 裁切、清除头像，并随底部「同步写回角色库」回写角色库；
 * 2) 角色库编辑器（TheaterEditorsScreens）圆形头像区升级为双行结构（头像+徽章+单行提示 / 从立绘取景+更换头像+清除头像），彻底消除窄屏拥挤并补齐清除按钮；
 * 3) 玩家身份编辑（Persona）同步补齐清除头像按钮。
 */
@Composable
private fun ProtoAvatarTheme(
    dark: Boolean,
    content: @Composable (TheaterObsidianPalette) -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val palette = rememberTheaterObsidianPalette()
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = palette.chrome,
            ) {
                content(palette)
            }
        }
    }
}

/** 预览占位人像头像：纯矢量渐变剪影，呈现已配置照片头像时的真实圆框效果。 */
@Composable
private fun ProtoCustomPhotoAvatar(
    size: Dp,
    topTint: Color = Color(0xFF4F6B88),
    bottomTint: Color = Color(0xFF233243),
    highlightTint: Color = Color(0xFFE7BA8C),
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(topTint, bottomTint)))
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            // 柔和环境光斑
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(highlightTint.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * 0.68f, h * 0.26f),
                    radius = w * 0.55f,
                ),
            )
            // 肩部与头部柔和剪影
            drawCircle(
                color = Color(0xFF1A222D).copy(alpha = 0.86f),
                radius = w * 0.36f,
                center = Offset(w * 0.50f, h * 0.96f),
            )
            drawCircle(
                color = highlightTint.copy(alpha = 0.85f),
                radius = w * 0.19f,
                center = Offset(w * 0.50f, h * 0.41f),
            )
        }
    }
}

/** 预览占位立绘缩略图：柔和人物构图渐变，替代外部文件路径依赖。 */
@Composable
private fun ProtoPortraitThumb(
    width: Dp,
    height: Dp,
    palette: TheaterObsidianPalette,
    topTint: Color = Color(0xFF42586E),
    bottomTint: Color = Color(0xFF1A232E),
    accentTint: Color = Color(0xFFDDA877),
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topTint, bottomTint)))
            .border(0.85.dp, palette.hairline, shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentTint.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(w * 0.65f, h * 0.22f),
                    radius = w * 0.72f,
                ),
            )
            drawCircle(
                color = accentTint.copy(alpha = 0.82f),
                radius = w * 0.21f,
                center = Offset(w * 0.50f, h * 0.30f),
            )
            drawCircle(
                color = Color(0xFF161D27).copy(alpha = 0.88f),
                radius = w * 0.42f,
                center = Offset(w * 0.50f, h * 0.84f),
            )
        }
    }
}

@Composable
private fun ProtoSeatEditorScreen(
    characterName: String,
    hasCustomAvatar: Boolean,
    isRoomAvatarOverride: Boolean,
    hasPortrait: Boolean,
    writeBackToLibrary: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Column(modifier = Modifier.fillMaxSize()) {
        // 席位编辑顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InfinityIconButton(
                onClick = {},
                size = InfinityIconButtonSize.Compact,
                contentDescription = "返回演员列表",
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "席位编辑",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityMetaLine(
                    segments = listOf(characterName, "角色"),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(color = palette.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. 在场状态
            Text(
                text = "在场状态",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(true, "在场"),
                    InfinitySegment(false, "暂离"),
                ),
                selected = true,
                onSelect = {},
                fillWidth = true,
                compact = true,
            )

            // 2. 新增：角色头像
            Text(
                text = "角色头像",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasCustomAvatar) {
                            ProtoCustomPhotoAvatar(size = 48.dp)
                        } else {
                            TheaterActorAvatar(
                                name = characterName,
                                avatarPath = null,
                                seed = characterName,
                                size = 48.dp,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            when {
                                hasCustomAvatar && isRoomAvatarOverride -> {
                                    TheaterTagBadge(
                                        text = "房内自定义头像",
                                        accent = domain.warning,
                                    )
                                }
                                hasCustomAvatar -> {
                                    TheaterTagBadge(
                                        text = "已设自定义头像",
                                        accent = scheme.primary,
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "未设置自定义头像",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = "显示于消息流、点名条与房间列",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasPortrait) {
                            InfinityButton(
                                text = "从立绘取景",
                                onClick = {},
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Crop,
                            )
                        }
                        InfinityButton(
                            text = if (hasCustomAvatar) "更换头像" else "选择头像",
                            onClick = {},
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Image,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasCustomAvatar) {
                            InfinityIconButton(
                                onClick = {},
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "清除头像",
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. 房内临时立绘（既有结构，用于核对视觉语言与节奏统一性）
            Text(
                text = "房内临时立绘",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasPortrait) {
                            ProtoPortraitThumb(width = 56.dp, height = 82.dp, palette = palette)
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(82.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.chip)
                                    .border(0.85.dp, palette.hairline, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Portrait,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TheaterTagBadge(
                                text = "默认角色立绘",
                                accent = scheme.primary,
                            )
                            Text(
                                text = "已继承 4 种情绪表情",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfinityButton(
                            text = "更换房内立绘",
                            onClick = {},
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Image,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 4. 底部同步写回角色库卡片
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "同步写回角色库",
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "保存时同步更新角色库资料与头像",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinitySwitch(checked = writeBackToLibrary, onCheckedChange = {})
                }
            }
        }

        // 底部保存操作栏
        HorizontalDivider(color = palette.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityButton(
                text = "取消",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "保存更改",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(name = "01 房内席位编辑-已设头像(暗色)", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
fun AvatarSettings_01_SeatEditorDark() {
    ProtoAvatarTheme(dark = true) { palette ->
        ProtoSeatEditorScreen(
            characterName = "唐棠",
            hasCustomAvatar = true,
            isRoomAvatarOverride = false,
            hasPortrait = true,
            writeBackToLibrary = true,
            palette = palette,
        )
    }
}

@Preview(name = "02 房内席位编辑-未设头像(浅色)", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
fun AvatarSettings_02_SeatEditorEmptyLight() {
    ProtoAvatarTheme(dark = false) { palette ->
        ProtoSeatEditorScreen(
            characterName = "系统",
            hasCustomAvatar = false,
            isRoomAvatarOverride = false,
            hasPortrait = true,
            writeBackToLibrary = false,
            palette = palette,
        )
    }
}

@Preview(name = "03 角色库与玩家身份头像设置(暗色)", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
fun AvatarSettings_03_LibraryAndPersonaDark() {
    ProtoAvatarTheme(dark = true) { palette ->
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InfinityIconButton(
                    onClick = {},
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "返回",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "编辑角色 · 唐棠",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = palette.hairline)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 角色库：立绘与圆形头像合并卡片（双行头像区 + 清除按钮）
                Text(
                    text = "角色库编辑器 · 立绘与圆形头像",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            ProtoPortraitThumb(width = 84.dp, height = 118.dp, palette = palette)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "角色立绘",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    TheaterTagBadge(text = "静态图", accent = domain.success)
                                }
                                Text(
                                    text = "用于房间映影背景与角色表情展示",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    InfinityButton(
                                        text = "替换",
                                        onClick = {},
                                        variant = InfinityButtonVariant.AccentSurface,
                                        size = InfinityButtonSize.Compact,
                                        icon = Icons.Rounded.Image,
                                        modifier = Modifier.weight(1f),
                                    )
                                    InfinityIconButton(
                                        onClick = {},
                                        size = InfinityIconButtonSize.Compact,
                                        contentDescription = "全屏预览立绘",
                                    ) {
                                        Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    InfinityIconButton(
                                        onClick = {},
                                        size = InfinityIconButtonSize.Compact,
                                        contentDescription = "清除立绘",
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))

                        // 升级后的双行圆形头像区：信息舒展不挤压 + 补齐清除头像按钮
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ProtoCustomPhotoAvatar(size = 44.dp)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "圆形头像",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TheaterTagBadge(text = "已配置", accent = scheme.primary)
                                    }
                                    Text(
                                        text = "选图后自动 1:1 裁切，同步未自定义房间",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityButton(
                                    text = "从立绘取景",
                                    onClick = {},
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Crop,
                                )
                                InfinityButton(
                                    text = "更换头像",
                                    onClick = {},
                                    variant = InfinityButtonVariant.AccentSurface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Image,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityIconButton(
                                    onClick = {},
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = "清除圆形头像",
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // 玩家身份编辑（Persona）同步补齐清除头像按钮
                Text(
                    text = "玩家身份编辑 · 同步补齐清除按钮",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ProtoCustomPhotoAvatar(
                                size = 50.dp,
                                topTint = Color(0xFF476359),
                                bottomTint = Color(0xFF1F2E29),
                                highlightTint = Color(0xFFD9C3A3),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "江澈",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    TheaterTagBadge(text = "玩家身份", accent = scheme.primary)
                                }
                                Text(
                                    text = "已设自定义头像，清除后恢复首字头像",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfinityButton(
                                text = "更换头像",
                                onClick = {},
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Image,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityIconButton(
                                onClick = {},
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "清除玩家头像",
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
