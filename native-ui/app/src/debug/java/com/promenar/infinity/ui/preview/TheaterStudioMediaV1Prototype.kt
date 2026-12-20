package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 剧场视觉画室与场景资产高保真原型 · theater-studio-media-v1
// 覆盖 5 个核心视觉界面（深浅双色、移动窄屏 + 桌面宽屏）：
// 1. 剧场大厅 4 分段「房间 / 角色 / 场景 / 设置」中的场景资产库 + 对话列表「剧场画室」微标
// 2. 剧场舞台内嵌电影画框（完成态 + 多候选切换、生成中骨架、待确认提示条、视频片段、主持人可选建议条）
// 3. 轻量「绘制画面 / 生成片段」创作弹层（参考资产勾选条 + 贴合下拉比例/时长 + 派发按钮）
// 4. 检视器「画室」页签（顶部画室连接条 + 场景/图集双分段 + 一键送入影视制作）
// 5. 房间设置「视觉画室」配置区（贴合下拉触发模式选单，严格零冗余散落灰字）
// =================================================================================================

private fun studioProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

private data class SceneArtworkPalette(
    val skyTop: Color,
    val skyMid: Color,
    val ground: Color,
    val glow: Color,
    val accent: Color,
    val silhouette: Color,
)

private val ArtSnowTrainCar = SceneArtworkPalette(
    skyTop = Color(0xFF0E1D30),
    skyMid = Color(0xFF1F3C5C),
    ground = Color(0xFF161317),
    glow = Color(0xFFFFC978),
    accent = Color(0xFF84D4FF),
    silhouette = Color(0xFF0B111C),
)

private val ArtFrostPlatform = SceneArtworkPalette(
    skyTop = Color(0xFF111C2D),
    skyMid = Color(0xFF284768),
    ground = Color(0xFF192231),
    glow = Color(0xFF9CD8FF),
    accent = Color(0xFFFFB26B),
    silhouette = Color(0xFF0C1320),
)

private val ArtRustTavern = SceneArtworkPalette(
    skyTop = Color(0xFF2A1612),
    skyMid = Color(0xFF5A2E1B),
    ground = Color(0xFF1A100D),
    glow = Color(0xFFFFB454),
    accent = Color(0xFFFFDE9E),
    silhouette = Color(0xFF160B08),
)

private val ArtObservatory = SceneArtworkPalette(
    skyTop = Color(0xFF11142B),
    skyMid = Color(0xFF262D59),
    ground = Color(0xFF11131F),
    glow = Color(0xFFA7B8FF),
    accent = Color(0xFF6BE8D6),
    silhouette = Color(0xFF090B16),
)

@Composable
private fun StylizedSceneArtCanvas(
    palette: SceneArtworkPalette,
    modifier: Modifier = Modifier,
    withCharacters: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                0f to palette.skyTop,
                0.62f to palette.skyMid,
                1f to palette.ground,
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.glow.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.68f, h * 0.36f),
                radius = w * 0.44f,
            ),
            radius = w * 0.44f,
            center = Offset(w * 0.68f, h * 0.36f),
        )
        val ridge = Path().apply {
            moveTo(0f, h * 0.72f)
            lineTo(w * 0.24f, h * 0.56f)
            lineTo(w * 0.48f, h * 0.68f)
            lineTo(w * 0.76f, h * 0.49f)
            lineTo(w, h * 0.64f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(ridge, color = palette.silhouette.copy(alpha = 0.78f))
        // 车窗/建筑温暖光源条带
        for (i in 0..3) {
            val left = w * (0.12f + i * 0.17f)
            drawRoundRect(
                color = palette.glow.copy(alpha = 0.26f),
                topLeft = Offset(left, h * 0.42f),
                size = Size(w * 0.11f, h * 0.16f),
            )
        }
        if (withCharacters) {
            // 两位对峙剪影，营造电影镜头构图感
            drawCircle(
                color = palette.silhouette,
                radius = h * 0.095f,
                center = Offset(w * 0.34f, h * 0.50f),
            )
            drawOval(
                color = palette.silhouette,
                topLeft = Offset(w * 0.23f, h * 0.58f),
                size = Size(w * 0.22f, h * 0.48f),
            )
            drawCircle(
                color = palette.silhouette.copy(alpha = 0.92f),
                radius = h * 0.088f,
                center = Offset(w * 0.67f, h * 0.47f),
            )
            drawOval(
                color = palette.silhouette.copy(alpha = 0.92f),
                topLeft = Offset(w * 0.57f, h * 0.55f),
                size = Size(w * 0.21f, h * 0.50f),
            )
            drawLine(
                color = palette.accent.copy(alpha = 0.52f),
                start = Offset(w * 0.34f, h * 0.50f),
                end = Offset(w * 0.67f, h * 0.47f),
                strokeWidth = 1.6f,
            )
        }
        // 雪尘/光粒
        for (i in 0..10) {
            val px = ((i * 73 + 19) % 100) / 100f * w
            val py = ((i * 41 + 11) % 72) / 100f * h
            drawCircle(
                color = palette.accent.copy(alpha = 0.35f),
                radius = (1.5f + (i % 3)),
                center = Offset(px, py),
            )
        }
    }
}

@Composable
private fun ProtoMicroBadge(
    text: String,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        shape = InfinityShapeTokens.XSmall,
        color = accent.copy(alpha = if (dark) 0.16f else 0.10f),
        border = BorderStroke(0.5.dp, accent.copy(alpha = if (dark) 0.32f else 0.24f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = InfinityTypography.labelSmall,
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoAttachedDropdownShell(
    options: List<Triple<String, ImageVector, Boolean>>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val container = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest
    val edge = scheme.onSurface.copy(alpha = if (dark) 0.09f else 0.11f)
    Surface(
        modifier = modifier.widthIn(min = 192.dp, max = 250.dp),
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.5.dp, edge),
        shadowElevation = if (dark) 10.dp else 6.dp,
    ) {
        Column(
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .widthIn(min = 192.dp, max = 250.dp)
                .padding(6.dp),
        ) {
            options.forEach { (label, icon, selected) ->
                InfinityMenuItem(
                    leadingIcon = {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    text = { Text(label, maxLines = 1, softWrap = false) },
                    selected = selected,
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun ProtoDropdownValueSlot(label: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

// =================================================================================================
// 1. 剧场大厅「场景」资产库页签 + 对话列表「剧场画室」微标
// =================================================================================================

private data class ProtoSceneItem(
    val title: String,
    val atmosphere: String,
    val viewCount: Int,
    val lorebookTitle: String?,
    val boundRooms: Int,
    val palette: SceneArtworkPalette,
)

private val sampleScenes = listOf(
    ProtoSceneItem("雪国列车 · 三号餐车", "暴雪深夜、暖黄吊灯与霜窗", 3, "极寒纪元", 2, ArtSnowTrainCar),
    ProtoSceneItem("冰原站台", "零下四十度、雾气探照灯", 2, "极寒纪元", 1, ArtFrostPlatform),
    ProtoSceneItem("锈铁酒馆 · 地下室", "煤油炉火光与铜管蒸汽", 1, "雾都手记", 1, ArtRustTavern),
    ProtoSceneItem("星环观测塔", "穹顶极光与青铜浑天仪", 2, null, 0, ArtObservatory),
)

@Composable
private fun TheaterHubScenesContent(dark: Boolean) {
    InfinityTheme(preferences = studioProtoPrefs(dark)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .verticalScroll(rememberScrollState()),
        ) {
            InfinityTabHeader(
                title = "剧场",
                actions = {
                    InfinityTabHeaderCircleAction(
                        icon = Icons.Rounded.Add,
                        contentDescription = "新建",
                        onClick = {},
                    )
                },
            )
            // 4 个并列顶层子页签：房间 / 角色 / 场景 / 设置
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment("rooms", "房间", count = 6),
                    InfinitySegment("chars", "角色", count = 8),
                    InfinitySegment("scenes", "场景", count = 4),
                    InfinitySegment("settings", "设置"),
                ),
                selected = "scenes",
                onSelect = {},
                fillWidth = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 6.dp),
            )
            // 世界书推荐筛选芯片行
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("极寒纪元") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("雾都手记") })
            }
            Spacer(Modifier.height(4.dp))
            // 场景资产等高列表卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                sampleScenes.forEach { scene ->
                    SceneAssetListCard(scene)
                }
            }
            Spacer(Modifier.height(20.dp))
            // 附：主「对话」列表中的绑定画室会话行展示（Q4 方案 A）
            InfinitySettingsSection(
                title = "对话列表中的画室会话形态",
                footer = null,
            ) {
                BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                    ChatStudioSessionRowPreview(
                        title = "剧场画室 · 极寒纪元",
                        subtitle = "已生成雪夜餐车插画与 5 秒片段",
                        time = "13:42",
                        running = false,
                    )
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                    ChatStudioSessionRowPreview(
                        title = "剧场画室 · 雾都谜案",
                        subtitle = "正在绘制锈铁酒馆对峙场景",
                        time = "刚刚",
                        running = true,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SceneAssetListCard(scene: ProtoSceneItem) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp),
        shape = InfinityShapeTokens.Large,
        color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.24f else 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .fillMaxHeight()
                    .clip(InfinityShapeTokens.Medium),
            ) {
                StylizedSceneArtCanvas(palette = scene.palette, modifier = Modifier.fillMaxSize())
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp),
                    shape = InfinityShapeTokens.XSmall,
                    color = InfinityPureBlack.copy(alpha = 0.62f),
                ) {
                    Text(
                        text = "${scene.viewCount} 视角",
                        style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                        color = InfinityPureWhite,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        maxLines = 1,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = scene.title,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    text = scene.atmosphere,
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (scene.lorebookTitle != null) {
                        ProtoMicroBadge(
                            text = scene.lorebookTitle,
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            accent = scheme.secondary,
                        )
                    }
                    InfinityMetaLine(
                        segments = listOf(
                            if (scene.boundRooms > 0) "已绑 ${scene.boundRooms} 房间" else "未绑定房间",
                        ),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ChatStudioSessionRowPreview(
    title: String,
    subtitle: String,
    time: String,
    running: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SmartToy,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    ProtoMicroBadge(
                        text = "剧场画室",
                        icon = Icons.Rounded.Palette,
                        accent = if (running) domain.info else scheme.primary,
                    )
                }
                Text(
                    text = time,
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = subtitle,
                style = InfinityTypography.bodySmall,
                color = if (running) domain.info else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(name = "1A. Hub Scenes Dark", widthDp = 390, heightDp = 844)
@Composable
fun TheaterHubScenesTabDarkPreview() {
    TheaterHubScenesContent(dark = true)
}

@Preview(name = "1B. Hub Scenes Light", widthDp = 390, heightDp = 844)
@Composable
fun TheaterHubScenesTabLightPreview() {
    TheaterHubScenesContent(dark = false)
}

// =================================================================================================
// 2. 剧场舞台：活跃场景氛围背景 + 内嵌电影画框（完成态 / 生成中 / 待确认 / 视频 / 主持人建议）
// =================================================================================================

@Composable
private fun TheaterStageMediaTimelineContent(dark: Boolean) {
    InfinityTheme(preferences = studioProtoPrefs(dark)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            val domain = MaterialTheme.infinityDomainColors
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background),
            ) {
                // Layer 1：当前活跃场景低饱和氛围底图 + 阅读护航渐变遮罩
                StylizedSceneArtCanvas(
                    palette = ArtSnowTrainCar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to scheme.background.copy(alpha = if (dark) 0.56f else 0.72f),
                                0.55f to scheme.background.copy(alpha = if (dark) 0.84f else 0.90f),
                                1f to scheme.background,
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    // 舞台顶栏（含当前活跃场景轻量标签）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "极寒纪元：零下四十度",
                                style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Landscape,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "雪国列车 · 三号餐车",
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        InfinityIconButton(
                            icon = Icons.Rounded.PhotoLibrary,
                            contentDescription = "打开画室",
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            onClick = {},
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.Dashboard,
                            contentDescription = "打开检视器",
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            onClick = {},
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // 回合 1：旁白正文 + 已完成电影感插画画框 + 多候选切换 + 右下角轻浮动作条
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "三号餐车的铜制壁灯随车轨轻晃，暴雪把舷窗刮出细密白雾。顾清寒指尖压在牛皮档案袋边缘，抬眼望向车厢尽头推门而入的陌生旅人。",
                                style = InfinityTypography.bodyMedium,
                                color = scheme.onSurface,
                            )
                            // 无繁琐外框的电影分镜画框
                            StageCinemaMediaFrame(
                                palette = ArtSnowTrainCar,
                                withCharacters = true,
                                candidateIndex = 1,
                                candidateTotal = 2,
                                isVideo = false,
                                durationBadge = null,
                            )
                            // 消息底栏操作条（包含「绘制画面」入口）
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                InfinityButton(
                                    text = "绘制画面",
                                    icon = Icons.Rounded.AutoAwesome,
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                    onClick = {},
                                )
                                InfinityIconButton(
                                    icon = Icons.Rounded.Refresh,
                                    contentDescription = "重说",
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    onClick = {},
                                )
                                InfinityIconButton(
                                    icon = Icons.Rounded.MoreHoriz,
                                    contentDescription = "更多",
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    onClick = {},
                                )
                            }
                        }

                        // 回合 2：生成中骨架（同比例占位零高度跳动）+ 偶发审批待确认状态条
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "车厢连接处的气密门发出尖锐嘶鸣，寒气卷着铁锈味扑进走廊。",
                                style = InfinityTypography.bodyMedium,
                                color = scheme.onSurface,
                            )
                            StageGeneratingSkeletonFrame(elapsed = "0:12")
                            // 非阻塞待确认提示条（遵循全站低饱和微染发丝边规范）
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = InfinityShapeTokens.Medium,
                                color = domain.warning.copy(alpha = if (dark) 0.11f else 0.08f),
                                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = if (dark) 0.30f else 0.25f)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = domain.warning,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "画室等待确认后继续生成",
                                        style = InfinityTypography.bodySmall,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    InfinityButton(
                                        text = "前往处理",
                                        variant = InfinityButtonVariant.AccentSurface,
                                        size = InfinityButtonSize.Compact,
                                        accentOverride = domain.warning,
                                        onClick = {},
                                    )
                                }
                            }
                        }

                        // 回合 3：视频片段成片 + 主持人可选建议确认条（绝不自动扣费）
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StageCinemaMediaFrame(
                                palette = ArtFrostPlatform,
                                withCharacters = true,
                                candidateIndex = 1,
                                candidateTotal = 1,
                                isVideo = true,
                                durationBadge = "0:05 · Seedance",
                            )
                            // 主持人可选建议条（仅开启「主持人建议」时出现）
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = InfinityShapeTokens.Medium,
                                color = scheme.primary.copy(alpha = if (dark) 0.10f else 0.07f),
                                border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = if (dark) 0.28f else 0.22f)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "主持人建议绘制插画",
                                            style = InfinityTypography.labelSmall,
                                            color = scheme.primary,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = "冰原站台风雪对峙特写",
                                            style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    InfinityButton(
                                        text = "微调",
                                        variant = InfinityButtonVariant.Surface,
                                        size = InfinityButtonSize.Compact,
                                        onClick = {},
                                    )
                                    InfinityButton(
                                        text = "生成",
                                        variant = InfinityButtonVariant.Primary,
                                        size = InfinityButtonSize.Compact,
                                        onClick = {},
                                    )
                                    InfinityIconButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "忽略建议",
                                        variant = InfinityIconButtonVariant.Ghost,
                                        size = InfinityIconButtonSize.Compact,
                                        onClick = {},
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StageCinemaMediaFrame(
    palette: SceneArtworkPalette,
    withCharacters: Boolean,
    candidateIndex: Int,
    candidateTotal: Int,
    isVideo: Boolean,
    durationBadge: String?,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(InfinityShapeTokens.Large)
            .border(0.75.dp, InfinityPureWhite.copy(alpha = 0.14f), InfinityShapeTokens.Large),
    ) {
        StylizedSceneArtCanvas(
            palette = palette,
            withCharacters = withCharacters,
            modifier = Modifier.fillMaxSize(),
        )
        // 顶部柔和微暗压边，保证角标清晰
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to InfinityPureBlack.copy(alpha = 0.28f),
                        0.32f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to InfinityPureBlack.copy(alpha = 0.56f),
                    ),
                ),
        )
        if (isVideo) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp),
                shape = CircleShape,
                color = InfinityPureBlack.copy(alpha = 0.58f),
                border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.28f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "播放片段",
                        tint = InfinityPureWhite,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
        // 左上角：视频时长角标 或 多候选切换角标
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (durationBadge != null) {
                Surface(
                    shape = InfinityShapeTokens.Small,
                    color = InfinityPureBlack.copy(alpha = 0.62f),
                    border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.18f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = InfinityPureWhite,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = durationBadge,
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = InfinityPureWhite,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (candidateTotal > 1) {
                Surface(
                    shape = InfinityShapeTokens.Small,
                    color = InfinityPureBlack.copy(alpha = 0.62f),
                    border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.18f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一版本", tint = InfinityPureWhite, modifier = Modifier.size(14.dp))
                        Text(
                            text = "$candidateIndex/$candidateTotal",
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = InfinityPureWhite,
                        )
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "下一版本", tint = InfinityPureWhite, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        // 右下角：克制半透明 4 图标轻浮条
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
            shape = InfinityShapeTokens.Small,
            color = InfinityPureBlack.copy(alpha = 0.62f),
            border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.16f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MediaFrameOverlayIcon(Icons.Rounded.Wallpaper, "设为场景背景")
                if (!isVideo) {
                    MediaFrameOverlayIcon(Icons.Rounded.Animation, "生成动态视频")
                }
                MediaFrameOverlayIcon(Icons.Rounded.Refresh, "重新生成")
                MediaFrameOverlayIcon(Icons.Rounded.MoreHoriz, "更多操作")
            }
        }
    }
}

@Composable
private fun MediaFrameOverlayIcon(icon: ImageVector, label: String) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(InfinityShapeTokens.XSmall),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = InfinityPureWhite.copy(alpha = 0.92f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun StageGeneratingSkeletonFrame(elapsed: String) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        shape = InfinityShapeTokens.Large,
        color = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.24f)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 柔和径向氛围微光骨架
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(scheme.primary.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.width * 0.46f,
                    ),
                    radius = size.width * 0.46f,
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "画室正在绘制场景",
                    style = InfinityTypography.labelLarge,
                    color = scheme.onSurface,
                )
            }
            // 底缘单行进度操作条
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(scheme.surface.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "画室绘制中 · $elapsed",
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.primary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "查看画室",
                    icon = Icons.Rounded.OpenInNew,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    onClick = {},
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "取消生成",
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    onClick = {},
                )
            }
        }
    }
}

@Preview(name = "2A. Stage Media Dark", widthDp = 412, heightDp = 1160)
@Composable
fun TheaterStageMediaTimelineDarkPreview() {
    TheaterStageMediaTimelineContent(dark = true)
}

@Preview(name = "2B. Stage Media Light", widthDp = 412, heightDp = 1160)
@Composable
fun TheaterStageMediaTimelineLightPreview() {
    TheaterStageMediaTimelineContent(dark = false)
}

// =================================================================================================
// 3. 轻量「绘制画面 / 生成片段」创作弹层（L2 富表单，内部枚举严格用贴合下拉选单，绝不套第二层弹层）
// =================================================================================================

private data class ProtoRefChipSpec(
    val title: String,
    val roleTag: String,
    val selected: Boolean,
    val palette: SceneArtworkPalette,
)

@Composable
private fun TheaterGenerateMediaSheetContent(dark: Boolean, videoMode: Boolean) {
    InfinityTheme(preferences = studioProtoPrefs(dark)) {
        val scheme = MaterialTheme.colorScheme
        val sheetBg = if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLowest
        val refs = if (videoMode) {
            listOf(
                ProtoRefChipSpec("餐车对峙图", "首帧", true, ArtSnowTrainCar),
                ProtoRefChipSpec("顾清寒", "角色", true, ArtObservatory),
                ProtoRefChipSpec("三号餐车", "场景", true, ArtFrostPlatform),
                ProtoRefChipSpec("唐棠", "角色", false, ArtRustTavern),
            )
        } else {
            listOf(
                ProtoRefChipSpec("顾清寒", "房间换装", true, ArtObservatory),
                ProtoRefChipSpec("唐棠", "角色立绘", true, ArtRustTavern),
                ProtoRefChipSpec("三号餐车", "当前场景", true, ArtSnowTrainCar),
                ProtoRefChipSpec("上镜插画", "风格参考", false, ArtFrostPlatform),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background.copy(alpha = 0.92f))
                .padding(top = 24.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = sheetBg,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.28f else 0.45f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 顶把 + 标题行
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(scheme.onSurfaceVariant.copy(alpha = 0.28f)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (videoMode) "生成舞台片段" else "绘制舞台插画",
                            style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        ProtoMicroBadge(
                            text = "剧场画室 · 极寒纪元",
                            icon = Icons.Rounded.Palette,
                        )
                    }
                    // L0 顶部两段切换：插画 / 视频
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("image", "插画"),
                            InfinitySegment("video", "视频"),
                        ),
                        selected = if (videoMode) "video" else "image",
                        onSelect = {},
                        fillWidth = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // 画面意图输入框
                    InfinityTextField(
                        value = if (videoMode) {
                            "镜头缓慢推进，车窗外暴雪呼啸，暖黄壁灯摇曳，顾清寒缓缓抬眼看向门口"
                        } else {
                            "三号餐车暖黄壁灯下，顾清寒手按牛皮档案袋与门口风雪中的陌生旅人对视"
                        },
                        onValueChange = {},
                        label = { Text("画面意图") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // 参考资产勾选条
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "参考资产",
                                style = InfinityTypography.titleSmall,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "已选 ${refs.count { it.selected }} 项",
                                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.primary,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            refs.forEach { ref ->
                                RefAssetSelectableTile(ref)
                            }
                            // 添加更多参考槽
                            Surface(
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(98.dp),
                                shape = InfinityShapeTokens.Medium,
                                color = scheme.surfaceContainerHigh.copy(alpha = 0.55f),
                                border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "添加参考", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text("添加", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    // 参数组（L1 贴合下拉选单，零冗余灰字、绝不弹第二层 BottomSheet）
                    Column(modifier = Modifier.fillMaxWidth()) {
                        BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                            InfinitySettingsItem(
                                title = "画幅比例",
                                icon = Icons.Rounded.Image,
                                trailingContent = { ProtoDropdownValueSlot("16:9") },
                                onClick = {},
                            )
                            if (videoMode) {
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                                InfinitySettingsItem(
                                    title = "片段时长",
                                    icon = Icons.Rounded.Movie,
                                    trailingContent = { ProtoDropdownValueSlot("5 秒") },
                                    onClick = {},
                                )
                            }
                        }
                        if (!videoMode) {
                            // 展示画幅比例下拉选单紧贴触发行展开的物理贴合关系（仅隔 4dp）
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                contentAlignment = Alignment.TopEnd,
                            ) {
                                ProtoAttachedDropdownShell(
                                    options = listOf(
                                        Triple("16:9 宽银幕", Icons.Rounded.Image, true),
                                        Triple("3:2 胶片画幅", Icons.Rounded.Image, false),
                                        Triple("1:1 方形构图", Icons.Rounded.Image, false),
                                        Triple("9:16 竖屏特写", Icons.Rounded.Image, false),
                                    ),
                                )
                            }
                        }
                    }
                    // 底部唯一主按钮
                    InfinityButton(
                        text = if (videoMode) "派发给画室生成片段" else "派发给画室绘制",
                        icon = if (videoMode) Icons.Rounded.Movie else Icons.Rounded.AutoAwesome,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Large,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun RefAssetSelectableTile(ref: ProtoRefChipSpec) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = if (ref.selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.35f)
    Surface(
        modifier = Modifier
            .width(86.dp)
            .height(98.dp),
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(if (ref.selected) 1.5.dp else 0.6.dp, borderColor),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                StylizedSceneArtCanvas(palette = ref.palette, modifier = Modifier.fillMaxSize())
                if (ref.selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "已选中",
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = ref.title,
                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = ref.roleTag,
                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                    color = if (ref.selected) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(name = "3A. Generate Sheet Image Dark", widthDp = 412, heightDp = 780)
@Composable
fun TheaterGenerateImageSheetDarkPreview() {
    TheaterGenerateMediaSheetContent(dark = true, videoMode = false)
}

@Preview(name = "3B. Generate Sheet Video Light", widthDp = 412, heightDp = 640)
@Composable
fun TheaterGenerateVideoSheetLightPreview() {
    TheaterGenerateMediaSheetContent(dark = false, videoMode = true)
}

// =================================================================================================
// 4 & 5. 检视器 5 页签「状态 / 演员 / 画室 / 图谱 / 设置」+ 桌面双栏（画室面板 & 房间视觉画室设置）
// =================================================================================================

@Composable
private fun InspectorStudioPane(
    activeSubTab: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    Column(
        modifier = modifier
            .background(if (dark) InfinityObsidianSolidContainer else scheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 顶部 5 项单轨分段：验证 360dp 窄屏无截断
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment("state", "状态"),
                InfinitySegment("cast", "演员"),
                InfinitySegment("studio", "画室"),
                InfinitySegment("graph", "图谱"),
                InfinitySegment("settings", "设置"),
            ),
            selected = "studio",
            onSelect = {},
            fillWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // 画室连接状态条
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Medium,
            color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
            border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.25f else 0.45f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(domain.signalOn),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "剧场画室 · 极寒纪元",
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "就绪 · 已积累 5 件舞台资产",
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                InfinityButton(
                    text = "打开画室",
                    icon = Icons.Rounded.OpenInNew,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    onClick = {},
                )
            }
        }
        // 二级分段：场景 / 图集
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment("scenes", "场景", count = 3),
                InfinitySegment("gallery", "图集", count = 5),
            ),
            selected = activeSubTab,
            onSelect = {},
            fillWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (activeSubTab == "scenes") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InspectorRoomSceneRow("雪国列车 · 三号餐车", "暴雪深夜、暖黄吊灯", active = true, palette = ArtSnowTrainCar)
                InspectorRoomSceneRow("冰原站台", "零下四十度、雾气探照灯", active = false, palette = ArtFrostPlatform)
                InspectorRoomSceneRow("锈铁酒馆 · 地下室", "煤油炉火光与铜管蒸汽", active = false, palette = ArtRustTavern)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = "绑定场景",
                    icon = Icons.Rounded.Add,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                    onClick = {},
                )
                InfinityButton(
                    text = "绘制新场景",
                    icon = Icons.Rounded.AutoAwesome,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                    onClick = {},
                )
            }
        } else {
            // 图集筛选 + 双列电影缩略墙 + 一键送入影视制作
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部 5") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("插画 3") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("视频 2") })
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GalleryThumbCard("餐车对峙", false, ArtSnowTrainCar, Modifier.weight(1f))
                    GalleryThumbCard("风雪站台 · 5s", true, ArtFrostPlatform, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GalleryThumbCard("酒馆密谈", false, ArtRustTavern, Modifier.weight(1f))
                    GalleryThumbCard("穹顶极光 · 5s", true, ArtObservatory, Modifier.weight(1f))
                }
            }
            InfinityButton(
                text = "送入影视制作面板",
                icon = Icons.Rounded.Theaters,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
                onClick = {},
            )
        }
    }
}

@Composable
private fun InspectorRoomSceneRow(
    title: String,
    subtitle: String,
    active: Boolean,
    palette: SceneArtworkPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp),
        shape = InfinityShapeTokens.Medium,
        color = if (active) scheme.primary.copy(alpha = if (dark) 0.12f else 0.08f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (active) 1.dp else 0.6.dp,
            color = if (active) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StylizedSceneArtCanvas(
                palette = palette,
                modifier = Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .clip(InfinityShapeTokens.Small),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (active) {
                        ProtoMicroBadge(text = "当前舞台")
                    }
                }
                Text(
                    text = subtitle,
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (active) {
                Icon(Icons.Rounded.Check, contentDescription = "当前活跃场景", tint = scheme.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun GalleryThumbCard(
    caption: String,
    isVideo: Boolean,
    palette: SceneArtworkPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .aspectRatio(16f / 10f)
            .clip(InfinityShapeTokens.Medium)
            .border(0.6.dp, scheme.outlineVariant.copy(alpha = 0.30f), InfinityShapeTokens.Medium),
    ) {
        StylizedSceneArtCanvas(palette = palette, withCharacters = !isVideo, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to InfinityPureBlack.copy(alpha = 0.68f),
                    ),
                ),
        )
        if (isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(InfinityPureBlack.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = InfinityPureWhite, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = caption,
            style = InfinityTypography.labelSmall,
            color = InfinityPureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun RoomSettingsStudioSectionPane(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = modifier
            .background(if (dark) InfinityObsidianSolidContainer else scheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "视觉画室",
            style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        // 无任何冗余 footer 解释文本；下拉选单紧贴触发行展开
        Column(modifier = Modifier.fillMaxWidth()) {
            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                InfinitySettingsItem(
                    title = "绑定画室会话",
                    subtitle = "剧场画室 · 极寒纪元",
                    icon = Icons.Rounded.Palette,
                    trailingContent = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                InfinitySettingsItem(
                    title = "默认画幅比例",
                    subtitle = "用于新建插画与视频片段",
                    icon = Icons.Rounded.Image,
                    trailingContent = { ProtoDropdownValueSlot("16:9") },
                    onClick = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                InfinitySettingsItem(
                    title = "全局画风锚点",
                    subtitle = "低饱和胶片厚涂、冷峻雪光",
                    icon = Icons.Rounded.AutoStories,
                    trailingContent = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                InfinitySettingsItem(
                    title = "触发方式",
                    subtitle = "默认仅手动触发，绝不自动消耗",
                    icon = Icons.Rounded.Tune,
                    trailingContent = { ProtoDropdownValueSlot("仅手动触发") },
                    onClick = {},
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                ProtoAttachedDropdownShell(
                    options = listOf(
                        Triple("仅手动触发", Icons.Rounded.Tune, true),
                        Triple("主持人建议（需确认）", Icons.Rounded.AutoAwesome, false),
                    ),
                )
            }
        }
    }
}

@Preview(name = "4A. Inspector Narrow 360dp Dark", widthDp = 360, heightDp = 760)
@Composable
fun TheaterInspectorStudioNarrowDarkPreview() {
    InfinityTheme(preferences = studioProtoPrefs(dark = true)) {
        InspectorStudioPane(
            activeSubTab = "gallery",
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        )
    }
}

@Preview(name = "4B. Desktop Inspector & Settings Dark", widthDp = 960, heightDp = 640)
@Composable
fun TheaterStudioDesktopInspectorAndSettingsDarkPreview() {
    val desktopCaps = PlatformCapabilities(isDesktop = true)
    CompositionLocalProvider(LocalPlatformCapabilities provides desktopCaps) {
        InfinityTheme(preferences = studioProtoPrefs(dark = true)) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                ) {
                    InspectorStudioPane(
                        activeSubTab = "scenes",
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    )
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                ) {
                    RoomSettingsStudioSectionPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}
