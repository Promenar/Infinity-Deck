package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterAvatarSpec
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 剧场房间列表高保真原型 · theater-hub-backdrop-v1
// 1. 固定宽度 48dp 左侧头像列（1 人居中 40dp，2+ 人按 2 列×最多 3 行向下排布 + 超额计数圆徽），
//    彻底消除不同房间人数导致的右侧标题左缘错位。
// 2. 卡片映影底图：单图采用右置柔和羽化映影；2–4 图采用斜角平行四边形电影拼图 + 发丝分割线
//    + 暗/浅双主题阅读护航渐变遮罩；0 图优雅回退纯净微光底面。
// =================================================================================================

private fun hubBackdropProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

private data class ProtoCharacterArtSpec(
    val name: String,
    val skyTop: Color,
    val skyMid: Color,
    val skyBottom: Color,
    val glow: Color,
    val hair: Color,
    val coat: Color,
    val accent: Color,
    val isScene: Boolean = false,
)

private data class ProtoTheaterRoomSpec(
    val id: String,
    val title: String,
    val updatedLabel: String,
    val perspectiveMode: String,
    val spoilerLocked: Boolean = false,
    val lorebookTitle: String? = null,
    val schedulingText: String,
    val presentCount: Int,
    val absentCount: Int = 0,
    val preview: String,
    val avatars: List<TheaterAvatarSpec>,
    val backdropArts: List<ProtoCharacterArtSpec>,
    val selected: Boolean = false,
)

private val ArtTangTang = ProtoCharacterArtSpec(
    name = "唐棠",
    skyTop = Color(0xFF47251A),
    skyMid = Color(0xFF914A27),
    skyBottom = Color(0xFF231312),
    glow = Color(0xFFFFB76B),
    hair = Color(0xFF3E2218),
    coat = Color(0xFFD97236),
    accent = Color(0xFFFFD369),
)

private val ArtGuQinghan = ProtoCharacterArtSpec(
    name = "顾清寒",
    skyTop = Color(0xFF10253A),
    skyMid = Color(0xFF1E4C73),
    skyBottom = Color(0xFF0B1420),
    glow = Color(0xFF7AD7FF),
    hair = Color(0xFF182235),
    coat = Color(0xFF223650),
    accent = Color(0xFF66D9FF),
)

private val ArtChuZhao = ProtoCharacterArtSpec(
    name = "楚昭",
    skyTop = Color(0xFF361224),
    skyMid = Color(0xFF7B2142),
    skyBottom = Color(0xFF190B14),
    glow = Color(0xFFFF7AA2),
    hair = Color(0xFF241320),
    coat = Color(0xFF44192C),
    accent = Color(0xFFFF5E8E),
)

private val ArtYeZhiqiu = ProtoCharacterArtSpec(
    name = "叶知秋",
    skyTop = Color(0xFF153129),
    skyMid = Color(0xFF25614F),
    skyBottom = Color(0xFF0C1A16),
    glow = Color(0xFF7DF0C4),
    hair = Color(0xFF1C2926),
    coat = Color(0xFF1D4037),
    accent = Color(0xFF63E6BE),
)

private val ArtLinWu = ProtoCharacterArtSpec(
    name = "林雾",
    skyTop = Color(0xFF132030),
    skyMid = Color(0xFF234157),
    skyBottom = Color(0xFF0B111A),
    glow = Color(0xFF72C2E6),
    hair = Color(0xFF141B26),
    coat = Color(0xFF1E2D3D),
    accent = Color(0xFF5FB4E5),
)

private val ArtStarBridge = ProtoCharacterArtSpec(
    name = "星海舰桥",
    skyTop = Color(0xFF1B1640),
    skyMid = Color(0xFF3C2D82),
    skyBottom = Color(0xFF0E0C22),
    glow = Color(0xFFA98CFF),
    hair = Color(0xFF261E4A),
    coat = Color(0xFF342C66),
    accent = Color(0xFFBCA8FF),
    isScene = true,
)

private fun sampleRooms(wideSelected: Boolean = false): List<ProtoTheaterRoomSpec> = listOf(
    ProtoTheaterRoomSpec(
        id = "room-gm",
        title = "全球游戏化：我的职业是唯一隐藏",
        updatedLabel = "刚刚",
        perspectiveMode = "PLAYER",
        lorebookTitle = "降临日设定集",
        schedulingText = "GM 控场",
        presentCount = 3,
        absentCount = 4,
        preview = "早上八点整，你被一道直接在脑海响起的全球公告惊醒。",
        avatars = listOf(
            TheaterAvatarSpec("gm-1", "系统GM", avatarColor = "#7E57C2", isGm = true),
            TheaterAvatarSpec("tt", "唐棠", avatarColor = "#B88B36"),
            TheaterAvatarSpec("zy", "周野", avatarColor = "#A85E54"),
        ),
        backdropArts = listOf(ArtTangTang, ArtGuQinghan, ArtChuZhao, ArtYeZhiqiu),
        selected = wideSelected,
    ),
    ProtoTheaterRoomSpec(
        id = "room-fog",
        title = "雾港第七夜",
        updatedLabel = "18 分钟前",
        perspectiveMode = "PLAYER",
        spoilerLocked = true,
        lorebookTitle = "雾港秘闻",
        schedulingText = "GM 控场",
        presentCount = 2,
        preview = "你强行将视线从脚下黏腻的潮水移开，提灯照向浓雾深处。",
        avatars = listOf(
            TheaterAvatarSpec("gm-2", "雾之主", avatarColor = "#7E57C2", isGm = true),
            TheaterAvatarSpec("lw", "林雾", avatarColor = "#3B7A9E"),
        ),
        backdropArts = listOf(ArtLinWu),
    ),
    ProtoTheaterRoomSpec(
        id = "room-star",
        title = "星海编年史：七舰同航",
        updatedLabel = "昨天",
        perspectiveMode = "DIRECTOR",
        lorebookTitle = "星盟舰队档案 +2",
        schedulingText = "轮流接力",
        presentCount = 7,
        preview = "跃迁警报解除，六艘护卫舰的通讯频道同时接入旗舰主屏。",
        avatars = listOf(
            TheaterAvatarSpec("gm-3", "主神", avatarColor = "#7E57C2", isGm = true),
            TheaterAvatarSpec("c1", "林澈", avatarColor = "#4C8BF5"),
            TheaterAvatarSpec("c2", "沈砚", avatarColor = "#2E9E76"),
            TheaterAvatarSpec("c3", "苏岚", avatarColor = "#C96A4B"),
            TheaterAvatarSpec("c4", "陆离", avatarColor = "#8E63CC"),
            TheaterAvatarSpec("c5", "秦霜", avatarColor = "#C48A2C"),
            TheaterAvatarSpec("c6", "江照", avatarColor = "#3B8EA5"),
        ),
        backdropArts = listOf(ArtGuQinghan, ArtStarBridge, ArtYeZhiqiu),
    ),
    ProtoTheaterRoomSpec(
        id = "room-plain",
        title = "午夜茶话会：无立绘纯文本房间",
        updatedLabel = "3 天前",
        perspectiveMode = "PLAYER",
        schedulingText = "手动点名",
        presentCount = 1,
        preview = "窗外细雨敲打着旧书店的木格窗，桌上的红茶还冒着热气。",
        avatars = listOf(
            TheaterAvatarSpec("gm-4", "店主", avatarColor = "#5C6BC0", isGm = true),
        ),
        backdropArts = emptyList(),
    ),
)

/**
 * 固定宽度（48dp）左侧头像列：
 * - 1 人：单颗 40dp 居中，避免显得单薄；
 * - 2+ 人：2 列紧凑网格（22dp 头像，4dp 间距），向下最多 3 行（6 槽位），超额末槽显示 +N；
 * - 无论人数多少，槽位宽度永远严格 48dp，彻底锁定右侧标题左缘对齐。
 */
@Composable
private fun ProtoFixedWidthAvatarColumn(
    items: List<TheaterAvatarSpec>,
    ringColor: Color,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    Box(
        modifier = modifier.width(48.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (items.size <= 1) {
            val single = items.firstOrNull()
            if (single != null) {
                TheaterActorAvatar(
                    name = single.name,
                    avatarPath = single.avatarPath,
                    avatarColor = single.avatarColor,
                    seed = single.seed,
                    isGm = single.isGm,
                    size = 40.dp,
                    cutoutRingColor = ringColor,
                )
            }
        } else {
            val maxSlots = 6
            val hasOverflow = items.size > maxSlots
            val visibleActors = if (hasOverflow) items.take(maxSlots - 1) else items
            val overflowCount = items.size - visibleActors.size
            val rows = buildList<List<TheaterAvatarSpec?>> {
                val slots = visibleActors.map<TheaterAvatarSpec, TheaterAvatarSpec?> { it } +
                    if (hasOverflow) listOf(null) else emptyList()
                slots.chunked(2).forEach { add(it) }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.Start,
                modifier = Modifier.fillMaxWidth(),
            ) {
                rows.forEach { rowSlots ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowSlots.forEach { actor ->
                            if (actor != null) {
                                TheaterActorAvatar(
                                    name = actor.name,
                                    avatarPath = actor.avatarPath,
                                    avatarColor = actor.avatarColor,
                                    seed = actor.seed,
                                    isGm = actor.isGm,
                                    size = 22.dp,
                                    cutoutRingColor = ringColor,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isDark) Color(0xFF23293A) else scheme.surfaceContainerHigh,
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (isDark) InfinityPureWhite.copy(alpha = 0.20f) else scheme.outlineVariant,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "+$overflowCount",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            lineHeight = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 剧场房间卡片映影底图层：
 * - 0 张图：纯净卡片基底 + 极柔主角氛围光晕；
 * - 1 张图：右置 68% 宽幅电影映影 + 平滑羽化与阅读护航渐变；
 * - 2–4 张图：斜角平行四边形电影式角色拼图（~13.5° 斜切）+ 暗/亮发丝分割线 + 左侧高可读渐变遮罩。
 */
@Composable
private fun ProtoRoomCinemaBackdrop(
    arts: List<ProtoCharacterArtSpec>,
    accentFallback: Color,
    isDark: Boolean,
    cardBase: Color,
    modifier: Modifier = Modifier,
) {
    val shown = arts.take(4)
    Box(modifier = modifier.background(cardBase)) {
        if (shown.isEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentFallback.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.35f),
                        radius = size.maxDimension * 0.60f,
                    ),
                )
            }
            return@Box
        }

        if (shown.size == 1) {
            val art = shown.first()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.70f),
            ) {
                ProtoMiniPortraitArt(art = art, centerBiasX = 0.62f, modifier = Modifier.fillMaxSize())
                // 单图左缘平滑羽化进卡片底色
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to cardBase,
                            0.28f to cardBase.copy(alpha = if (isDark) 0.78f else 0.84f),
                            0.62f to cardBase.copy(alpha = if (isDark) 0.24f else 0.36f),
                            1.00f to Color.Transparent,
                        ),
                    )
                }
            }
        } else {
            // 多角色斜角平行四边形电影式拼图：占据卡片右侧 72% 区域，最左侧斜边顺同角度自然切出并柔和羽化
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.72f),
            ) {
                val count = shown.size
                val slantRatio = 0.24f
                shown.forEachIndexed { index, art ->
                    val sliceShape = remember(index, count) {
                        GenericShape { size, _ ->
                            val w = size.width
                            val h = size.height
                            val slant = h * slantRatio
                            val halfSlant = slant * 0.5f
                            val startX = w * index / count.toFloat()
                            val endX = w * (index + 1) / count.toFloat()
                            val topLeft = (startX + halfSlant).coerceIn(0f, w)
                            val bottomLeft = (startX - halfSlant).coerceIn(0f, w)
                            val topRight = if (index == count - 1) w else (endX + halfSlant + 1f).coerceIn(0f, w)
                            val bottomRight = if (index == count - 1) w else (endX - halfSlant + 1f).coerceIn(0f, w)
                            moveTo(topLeft, 0f)
                            lineTo(topRight, 0f)
                            lineTo(bottomRight, h)
                            lineTo(bottomLeft, h)
                            close()
                        }
                    }
                    // 每张立绘的水平中心对齐到自身平行四边形的几何中心，保人脸完整落在槽内
                    val sliceCenterFraction = (index + 0.5f) / count.toFloat()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(sliceShape),
                    ) {
                        ProtoMiniPortraitArt(
                            art = art,
                            centerBiasX = sliceCenterFraction,
                            scaleFactor = when (count) {
                                2 -> 1.06f
                                3 -> 0.94f
                                else -> 0.84f
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                // 斜角平行四边形之间的电影发丝分割缝 + 左缘无缝羽化
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val halfSlant = h * slantRatio * 0.5f
                    val seamCore = if (isDark) Color(0xFF080B12).copy(alpha = 0.88f) else cardBase.copy(alpha = 0.94f)
                    val seamHighlight = if (isDark) InfinityPureWhite.copy(alpha = 0.18f) else InfinityPureBlack.copy(alpha = 0.08f)
                    for (i in 1 until count) {
                        val boundaryX = w * i / count.toFloat()
                        val top = Offset(boundaryX + halfSlant, 0f)
                        val bottom = Offset(boundaryX - halfSlant, h)
                        drawLine(
                            color = seamCore,
                            start = top,
                            end = bottom,
                            strokeWidth = 2.0.dp.toPx(),
                        )
                        drawLine(
                            color = seamHighlight,
                            start = Offset(top.x + 1.0.dp.toPx(), 0f),
                            end = Offset(bottom.x + 1.0.dp.toPx(), h),
                            strokeWidth = 0.6.dp.toPx(),
                        )
                    }
                    // 拼图左缘柔雾羽化，杜绝生硬直切边界
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to cardBase,
                            0.18f to cardBase.copy(alpha = if (isDark) 0.78f else 0.84f),
                            0.42f to cardBase.copy(alpha = if (isDark) 0.24f else 0.34f),
                            0.64f to Color.Transparent,
                        ),
                    )
                }
            }
        }

        // 全卡左深右透阅读护航渐变 + 上下柔和压边，保障任何立绘配色下文字、徽章与时间戳都清晰锐利
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.00f to cardBase.copy(alpha = if (isDark) 0.98f else 0.98f),
                    0.38f to cardBase.copy(alpha = if (isDark) 0.90f else 0.92f),
                    0.60f to cardBase.copy(alpha = if (isDark) 0.62f else 0.70f),
                    0.82f to cardBase.copy(alpha = if (isDark) 0.28f else 0.38f),
                    1.00f to cardBase.copy(alpha = if (isDark) 0.18f else 0.28f),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to cardBase.copy(alpha = if (isDark) 0.20f else 0.24f),
                    0.45f to Color.Transparent,
                    1.00f to cardBase.copy(alpha = if (isDark) 0.52f else 0.60f),
                ),
            )
        }
    }
}

@Composable
private fun ProtoTheaterRoomCard(
    room: ProtoTheaterRoomSpec,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isDark = scheme.background.luminance() < 0.5f
    val isDirector = room.perspectiveMode == "DIRECTOR"
    val modeBadge = when {
        isDirector -> "导演视角"
        room.spoilerLocked -> "防剧透锁定"
        else -> "玩家视角"
    }
    val modeIcon = when {
        isDirector -> Icons.Rounded.Visibility
        room.spoilerLocked -> Icons.Rounded.Lock
        else -> Icons.Rounded.VisibilityOff
    }
    val modeAccent = when {
        isDirector -> scheme.primary
        room.spoilerLocked -> domain.warning
        else -> domain.info
    }
    val castStatusText = if (room.absentCount > 0) {
        "${room.presentCount} 在场 / ${room.absentCount} 缺席"
    } else {
        "${room.presentCount} 在场"
    }
    val cardBase = when {
        room.selected && isDark -> Color(0xFF1A2233)
        room.selected -> scheme.primaryContainer.copy(alpha = 0.28f)
        isDark -> Color(0xFF151923)
        else -> scheme.surfaceContainerLowest
    }
    val borderColor = when {
        room.selected -> scheme.primary.copy(alpha = if (isDark) 0.75f else 0.65f)
        room.backdropArts.isNotEmpty() -> if (isDark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.65f)
        else -> scheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.55f)
    }
    val shape = RoundedCornerShape(16.dp)
    val timePillBg = if (isDark) Color(0xFF0E121B).copy(alpha = 0.66f) else scheme.surfaceContainerLowest.copy(alpha = 0.80f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { testTag = "proto_theater_room_card_${room.id}" },
        shape = shape,
        color = cardBase,
        border = BorderStroke(if (room.selected) 1.25.dp else 0.75.dp, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp),
        ) {
            ProtoRoomCinemaBackdrop(
                arts = room.backdropArts,
                accentFallback = modeAccent,
                isDark = isDark,
                cardBase = cardBase,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ProtoFixedWidthAvatarColumn(
                    items = room.avatars,
                    ringColor = if (isDark) Color(0xFF151923) else scheme.surfaceContainerLowest,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = room.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { testTag = "proto_room_title_${room.id}" },
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (room.backdropArts.isNotEmpty()) timePillBg else Color.Transparent)
                                .padding(horizontal = if (room.backdropArts.isNotEmpty()) 6.dp else 0.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = room.updatedLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (room.backdropArts.isNotEmpty()) scheme.onSurface.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    val badgesScroll = rememberScrollState()
                    val badgeBacking = if (room.backdropArts.isNotEmpty()) {
                        cardBase.copy(alpha = if (isDark) 0.72f else 0.82f)
                    } else {
                        Color.Transparent
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(badgesScroll)
                            .horizontalScroll(badgesScroll),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(badgeBacking)) {
                            TheaterTagBadge(text = modeBadge, accent = modeAccent, icon = modeIcon)
                        }
                        room.lorebookTitle?.let { bookLabel ->
                            Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(badgeBacking)) {
                                TheaterTagBadge(
                                    text = bookLabel,
                                    accent = domain.success,
                                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                                )
                            }
                        }
                    }
                    InfinityMetaLine(
                        segments = listOf(room.schedulingText, castStatusText),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = room.preview,
                        style = MaterialTheme.typography.bodySmall,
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
private fun ProtoMiniPortraitArt(
    art: ProtoCharacterArtSpec,
    centerBiasX: Float,
    scaleFactor: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * centerBiasX
        val minDim = h * scaleFactor

        drawRect(brush = Brush.verticalGradient(listOf(art.skyTop, art.skyMid, art.skyBottom)))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(art.glow.copy(alpha = 0.52f), art.glow.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(cx + minDim * 0.08f, h * 0.34f),
                radius = minDim * 0.78f,
            ),
            radius = minDim * 0.78f,
            center = Offset(cx + minDim * 0.08f, h * 0.34f),
        )

        if (art.isScene) {
            // 电影感场景插图：星环窗棱与光束
            drawCircle(
                color = art.accent.copy(alpha = 0.36f),
                radius = minDim * 0.34f,
                center = Offset(cx, h * 0.42f),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawLine(
                brush = Brush.linearGradient(listOf(art.glow.copy(alpha = 0.45f), Color.Transparent)),
                start = Offset(cx - minDim * 0.55f, h * 0.15f),
                end = Offset(cx + minDim * 0.55f, h * 0.85f),
                strokeWidth = 10.dp.toPx(),
            )
            repeat(5) { idx ->
                drawCircle(
                    color = InfinityPureWhite.copy(alpha = 0.45f - idx * 0.06f),
                    radius = (2.2f - idx * 0.25f).dp.toPx(),
                    center = Offset(cx + (idx - 2) * minDim * 0.16f, h * (0.22f + (idx % 3) * 0.16f)),
                )
            }
            return@Canvas
        }

        val headR = minDim * 0.17f
        val headY = h * 0.36f
        val neckY = headY + headR * 1.28f

        // 背后长发轮廓
        val backHair = Path().apply {
            moveTo(cx - headR * 1.45f, headY + headR * 0.1f)
            cubicTo(
                cx - headR * 1.65f, headY + headR * 2.2f,
                cx - headR * 1.20f, h * 0.95f,
                cx - headR * 0.75f, h * 1.05f,
            )
            lineTo(cx + headR * 0.90f, h * 1.05f)
            cubicTo(
                cx + headR * 1.35f, h * 0.92f,
                cx + headR * 1.60f, headY + headR * 1.9f,
                cx + headR * 1.38f, headY + headR * 0.05f,
            )
            close()
        }
        drawPath(backHair, color = art.hair)

        // 肩颈大衣剪影
        val coat = Path().apply {
            moveTo(cx - headR * 0.60f, neckY)
            cubicTo(
                cx - headR * 1.95f, neckY + headR * 0.35f,
                cx - headR * 2.55f, neckY + headR * 1.35f,
                cx - headR * 2.75f, h * 1.05f,
            )
            lineTo(cx + headR * 2.75f, h * 1.05f)
            cubicTo(
                cx + headR * 2.55f, neckY + headR * 1.35f,
                cx + headR * 1.95f, neckY + headR * 0.35f,
                cx + headR * 0.60f, neckY,
            )
            close()
        }
        drawPath(coat, color = art.coat)

        // 领口强调色线条
        val lapel = Path().apply {
            moveTo(cx - headR * 0.68f, neckY + headR * 0.08f)
            lineTo(cx, neckY + headR * 1.15f)
            lineTo(cx + headR * 0.68f, neckY + headR * 0.08f)
        }
        drawPath(lapel, color = art.accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        // 头部轮廓与面庞
        drawCircle(color = art.hair, radius = headR * 1.24f, center = Offset(cx, headY - headR * 0.05f))
        drawOval(
            color = Color(0xFFF3DDD0),
            topLeft = Offset(cx - headR * 0.85f, headY - headR * 0.80f),
            size = Size(headR * 1.70f, headR * 1.82f),
        )
        // 刘海层次
        val bangs = Path().apply {
            moveTo(cx - headR * 1.08f, headY - headR * 0.22f)
            cubicTo(
                cx - headR * 0.65f, headY - headR * 1.18f,
                cx + headR * 0.72f, headY - headR * 1.18f,
                cx + headR * 1.08f, headY - headR * 0.20f,
            )
            lineTo(cx + headR * 0.42f, headY - headR * 0.36f)
            lineTo(cx, headY - headR * 0.16f)
            lineTo(cx - headR * 0.46f, headY - headR * 0.38f)
            close()
        }
        drawPath(bangs, color = art.hair)
        // 眼神高光
        drawCircle(color = art.accent.copy(alpha = 0.88f), radius = headR * 0.12f, center = Offset(cx - headR * 0.34f, headY + headR * 0.06f))
        drawCircle(color = art.accent.copy(alpha = 0.88f), radius = headR * 0.12f, center = Offset(cx + headR * 0.34f, headY + headR * 0.06f))
        // 侧边轮廓光
        drawLine(
            brush = Brush.verticalGradient(listOf(art.glow.copy(alpha = 0.75f), Color.Transparent)),
            start = Offset(cx + headR * 1.40f, neckY + headR * 0.28f),
            end = Offset(cx + headR * 2.05f, h * 0.96f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ProtoTheaterHubShell(
    dark: Boolean,
    widePane: Boolean = false,
) {
    InfinityTheme(preferences = hubBackdropProtoPrefs(dark)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            InfinityTabHeader(title = "剧场") {
                InfinityTabHeaderCircleAction(
                    icon = Icons.Rounded.Add,
                    contentDescription = "新建",
                    onClick = {},
                )
            }
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment("rooms", "房间", count = 4),
                        InfinitySegment("chars", "角色", count = 9),
                        InfinitySegment("settings", "设置"),
                    ),
                    selected = "rooms",
                    onSelect = {},
                    fillWidth = true,
                    compact = true,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val filterScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(filterScroll)
                        .horizontalScroll(filterScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部故事") })
                    InfinityFilterChip(
                        selected = false,
                        onClick = {},
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(13.dp)) },
                        label = { Text("降临日设定集") },
                    )
                    InfinityFilterChip(
                        selected = false,
                        onClick = {},
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(13.dp)) },
                        label = { Text("雾港秘闻") },
                    )
                }
                Text(
                    text = "全部剧场",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                )
                sampleRooms(wideSelected = widePane).forEach { room ->
                    ProtoTheaterRoomCard(room = room)
                }
                Text(
                    text = "点击右上角 + 可随时新建房间、角色、世界书或导入素材",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Preview(name = "01 外屏深色 · 固定头像列与斜角拼图", widthDp = 351, heightDp = 760, showBackground = true)
@Composable
fun TheaterHubProto_01_OuterDark() {
    ProtoTheaterHubShell(dark = true)
}

@Preview(name = "02 外屏浅色 · 云白护航渐变对照", widthDp = 351, heightDp = 760, showBackground = true)
@Composable
fun TheaterHubProto_02_OuterLight() {
    ProtoTheaterHubShell(dark = false)
}

@Preview(name = "03 宽屏侧栏 304dp · 深色选中态", widthDp = 304, heightDp = 790, showBackground = true)
@Composable
fun TheaterHubProto_03_WideDarkPane() {
    ProtoTheaterHubShell(dark = true, widePane = true)
}

@Preview(name = "04 2/3/4 联斜切拼图与大字号 1.15x", widthDp = 390, heightDp = 760, fontScale = 1.15f, showBackground = true)
@Composable
fun TheaterHubProto_04_CollageMatrixShowcase() {
    InfinityTheme(preferences = hubBackdropProtoPrefs(dark = true)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "斜角平行四边形拼图规格对照（2 / 3 / 4 图 · 大字号 1.15×）",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
            )
            ProtoTheaterRoomCard(
                room = ProtoTheaterRoomSpec(
                    id = "c2",
                    title = "双主角对峙 · 2 联斜切拼图",
                    updatedLabel = "2 分钟前",
                    perspectiveMode = "PLAYER",
                    lorebookTitle = "降临日设定集",
                    schedulingText = "GM 控场",
                    presentCount = 2,
                    preview = "两人隔着雨水打湿的玻璃窗对视，谁也没有先开口。",
                    avatars = listOf(
                        TheaterAvatarSpec("a1", "唐棠", avatarColor = "#B88B36"),
                        TheaterAvatarSpec("a2", "顾清寒", avatarColor = "#3B7A9E"),
                    ),
                    backdropArts = listOf(ArtTangTang, ArtGuQinghan),
                ),
            )
            ProtoTheaterRoomCard(
                room = ProtoTheaterRoomSpec(
                    id = "c3",
                    title = "三人调查组 · 3 联斜切拼图（含场景插图）",
                    updatedLabel = "15 分钟前",
                    perspectiveMode = "DIRECTOR",
                    lorebookTitle = "星盟舰队档案",
                    schedulingText = "轮流接力",
                    presentCount = 4,
                    preview = "舰桥星图闪过一道陌生频率，三人的终端同时震动。",
                    avatars = listOf(
                        TheaterAvatarSpec("b1", "主神", avatarColor = "#7E57C2", isGm = true),
                        TheaterAvatarSpec("b2", "顾清寒", avatarColor = "#3B7A9E"),
                        TheaterAvatarSpec("b3", "楚昭", avatarColor = "#B34B6A"),
                        TheaterAvatarSpec("b4", "叶知秋", avatarColor = "#2E9E76"),
                    ),
                    backdropArts = listOf(ArtGuQinghan, ArtStarBridge, ArtChuZhao),
                ),
            )
            ProtoTheaterRoomCard(
                room = ProtoTheaterRoomSpec(
                    id = "c4",
                    title = "全员集结 · 4 联斜切拼图 + 8 人超额头像",
                    updatedLabel = "1 小时前",
                    perspectiveMode = "PLAYER",
                    spoilerLocked = true,
                    lorebookTitle = "降临日设定集",
                    schedulingText = "GM 控场",
                    presentCount = 8,
                    preview = "四位关键角色齐聚江城区裂缝入口，系统倒计时归零。",
                    avatars = listOf(
                        TheaterAvatarSpec("d1", "GM", avatarColor = "#7E57C2", isGm = true),
                        TheaterAvatarSpec("d2", "唐棠", avatarColor = "#B88B36"),
                        TheaterAvatarSpec("d3", "顾清寒", avatarColor = "#3B7A9E"),
                        TheaterAvatarSpec("d4", "楚昭", avatarColor = "#B34B6A"),
                        TheaterAvatarSpec("d5", "叶知秋", avatarColor = "#2E9E76"),
                        TheaterAvatarSpec("d6", "周野", avatarColor = "#A85E54"),
                        TheaterAvatarSpec("d7", "秦霄", avatarColor = "#C96A4B"),
                        TheaterAvatarSpec("d8", "林雾", avatarColor = "#4C8BF5"),
                    ),
                    backdropArts = listOf(ArtTangTang, ArtGuQinghan, ArtChuZhao, ArtYeZhiqiu),
                ),
            )
        }
    }
}
