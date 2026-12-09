package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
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
 * 剧场导演模式「零闪跳切换 + 保留立绘气泡色彩边框 + 去导演模式私聊橙框 + 稳态顶栏」高保真原型（theater-director-seamless-v2）：
 * 1) 顶栏副行移除「导演模式」前缀文字，副行永不横跳；仅在面板收起态（窄屏顶栏图标 / 宽屏右侧收起边缘条）以主色图标 + 6dp 微点轻提示；
 * 2) 导演模式下私聊消息完全去除橙色外框卡片，保持统一无框编辑式排版，仅以栏头锁图标 + 受众元信息区隔；
 * 3) 卡片映影（CARD_BACKDROP）正常保留圆角卡片底色与角色色彩边框（accent 0.25f），且在导演模式下不再变色为橙框（玩家/导演态一致零跳变）；
 * 4) 房内切换导演模式原位热替换快照并保持当前滚动位置，状态面板顶栏「编辑」按钮平滑展开/收起。
 */
@Composable
private fun TheaterSeamlessThemeWrapper(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
            colorSource = InfinityColorSource.INFINITY,
            primaryColor = InfinityDefaultPrimaryColor,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            content()
        }
    }
}

@Composable
private fun SeamlessTopBarPreview(
    wide: Boolean,
    directorActive: Boolean,
    inspectorCollapsed: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.canvas)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (wide) Icons.Rounded.Menu else Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "末世前七天：我把整座城搬进了随身空间",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // 副行恒定稳态：绝不插入「导演模式」文字，切换零横跳
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "主持人控场",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.outline,
                )
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "寒潮纪设定集",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!wide) {
            // 窄屏面板入口：导演模式开启且面板收起时，图标主色着色 + 6dp 微点提示
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Box {
                    Icon(
                        imageVector = Icons.Rounded.SpaceDashboard,
                        contentDescription = null,
                        tint = if (directorActive && inspectorCollapsed) scheme.primary else scheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                    if (directorActive && inspectorCollapsed) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-2).dp)
                                .size(6.dp)
                                .background(scheme.primary, CircleShape),
                        )
                    }
                }
            }
        }
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * 纯无边框「浮光映影」背景层预览：四边离屏 DstIn Alpha 羽化直接融入舞台背景，零硬边框、零矩形底色盒。
 */
@Composable
private fun CardBackdropPortraitLayerPreview(
    accent: Color,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val isDark = palette.isDark
    val scrimBase = if (isDark) palette.card else MaterialTheme.colorScheme.surfaceContainerLowest
    Box(modifier = modifier.background(scrimBase)) {
        // 角色主题微氛围光晕
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (isDark) 0.20f else 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.36f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }
        // 右侧受控高度的贴顶立绘区 + 左/底柔和羽化融入卡片底色
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.60f)
                .widthIn(max = 260.dp)
                .heightIn(max = 300.dp)
                .fillMaxHeight(),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.40f else 0.28f),
                            Color(0xFF2B3A55).copy(alpha = if (isDark) 0.78f else 0.38f),
                            Color(0xFF141B29).copy(alpha = if (isDark) 0.88f else 0.26f),
                        ),
                        start = Offset(w * 0.2f, 0f),
                        end = Offset(w, h),
                    ),
                )
                val hairColor = if (isDark) Color(0xFF1E2638) else Color(0xFF3E4C66)
                val skinColor = if (isDark) Color(0xFFD8B8A4) else Color(0xFFE6C8B4)
                val coatColor = if (isDark) Color(0xFF2E3C54) else Color(0xFF5A6D8A)
                drawOval(
                    color = hairColor,
                    topLeft = Offset(w * 0.44f, h * 0.08f),
                    size = Size(w * 0.38f, h * 0.48f),
                )
                drawOval(
                    color = skinColor.copy(alpha = 0.82f),
                    topLeft = Offset(w * 0.50f, h * 0.14f),
                    size = Size(w * 0.25f, h * 0.30f),
                )
                val coatPath = Path().apply {
                    moveTo(w * 0.30f, h * 0.96f)
                    quadraticTo(w * 0.36f, h * 0.54f, w * 0.62f, h * 0.50f)
                    quadraticTo(w * 0.88f, h * 0.54f, w * 0.96f, h * 0.96f)
                    close()
                }
                drawPath(coatPath, color = coatColor.copy(alpha = 0.85f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.44f), Color.Transparent),
                        center = Offset(w * 0.72f, h * 0.26f),
                        radius = w * 0.36f,
                    ),
                    radius = w * 0.36f,
                    center = Offset(w * 0.72f, h * 0.26f),
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to scrimBase,
                        0.32f to scrimBase.copy(alpha = if (isDark) 0.72f else 0.78f),
                        0.68f to scrimBase.copy(alpha = if (isDark) 0.24f else 0.34f),
                        1.0f to Color.Transparent,
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.58f to scrimBase.copy(alpha = if (isDark) 0.14f else 0.18f),
                        0.86f to scrimBase.copy(alpha = if (isDark) 0.78f else 0.84f),
                        1.0f to scrimBase,
                    ),
                )
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to scrimBase.copy(alpha = if (isDark) 0.94f else 0.96f),
                    0.44f to scrimBase.copy(alpha = if (isDark) 0.84f else 0.88f),
                    0.74f to scrimBase.copy(alpha = if (isDark) 0.42f else 0.50f),
                    1.0f to scrimBase.copy(alpha = if (isDark) 0.16f else 0.24f),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to scrimBase.copy(alpha = if (isDark) 0.14f else 0.18f),
                    0.70f to Color.Transparent,
                    1.0f to scrimBase.copy(alpha = if (isDark) 0.56f else 0.62f),
                ),
            )
        }
    }
}

@Composable
private fun EditorialMessageBlockPreview(
    speakerName: String,
    seed: String,
    accent: Color,
    isPrivate: Boolean,
    privateMeta: String?,
    retrievalSummary: String,
    body: String,
    timestamp: String,
    withFloatingPortrait: Boolean,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TheaterActorAvatar(
                    name = speakerName,
                    avatarPath = null,
                    avatarColor = null,
                    seed = seed,
                    isGm = false,
                    size = 26.dp,
                )
                Text(
                    text = speakerName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                )
                if (isPrivate && privateMeta != null) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (isDirectorView) domain.warning else scheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = privateMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDirectorView) domain.warning else scheme.primary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // 检索条
            Surface(
                shape = CircleShape,
                color = palette.chip,
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(Color(0xFF4ADE80), CircleShape),
                    )
                    Text(
                        text = retrievalSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
                color = scheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
            // 底部精简操作行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Icon(Icons.Rounded.VolumeUp, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Icon(Icons.Rounded.Refresh, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Icon(Icons.Rounded.MoreHoriz, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }

    if (withFloatingPortrait) {
        // 卡片映影正常保留圆角卡片与角色色彩边框（即使在导演模式下也恒定 accent，不变橙）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = palette.card,
            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.25f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                CardBackdropPortraitLayerPreview(
                    accent = accent,
                    palette = palette,
                    modifier = Modifier.matchParentSize(),
                )
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    content()
                }
            }
        }
    } else {
        // 导演模式下私聊回复完全保持无框编辑式排版（去除橙色卡片外框）
        content()
    }
}

@Composable
private fun DockedStateBoardMiniPreview(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.chrome,
        border = BorderStroke(0.5.dp, palette.hairline),
        modifier = Modifier
            .width(340.dp)
            .fillMaxHeight()
            .padding(top = 8.dp, end = 10.dp, bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // 平滑展开后的「编辑」胶囊
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.42f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                            Text("编辑", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary.copy(alpha = 0.18f),
                        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Shield, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                            Text("导演模式", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("世界公开") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("主角") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("苏晚") })
            }
            Surface(
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.5.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Public, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text("末世倒计时", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("地点", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        Text("城东老小区·602", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                    }
                }
            }
            Surface(
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.5.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Person, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text("主角面板 (陈默)", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("体力", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        Text("100 / 100", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                    }
                    InfinityLinearProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxWidth(),
                        color = scheme.primary,
                        trackColor = palette.hairline,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("饮水", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        Text("0 / 100", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                    }
                    InfinityLinearProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = scheme.primary,
                        trackColor = palette.hairline,
                    )
                }
            }
        }
    }
}

@Composable
private fun TheaterSeamlessStageFrame(
    dark: Boolean,
    wide: Boolean,
) {
    TheaterSeamlessThemeWrapper(dark = dark) {
        val palette = rememberTheaterObsidianPalette()
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
            SeamlessTopBarPreview(
                wide = wide,
                directorActive = true,
                inspectorCollapsed = !wide,
                palette = palette,
            )
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 1) 带立绘角色：纯无边框「浮光映影」，四边柔和羽化融入底色
                    EditorialMessageBlockPreview(
                        speakerName = "唐棠",
                        seed = "tangtang",
                        accent = Color(0xFF7FA6E8),
                        isPrivate = false,
                        privateMeta = null,
                        retrievalSummary = "世界书 4 · 记忆 2",
                        body = "（她顺着他的视线看向门缝，泡面热气糊了眼，吸吸鼻子。）\n\n「哥，你刚才是不是偷用了什么外挂技能？别不承认，我镜头录到你眼皮跳了！」\n\n（她把镜头从门缝切回他脸上，手却悄悄把手机亮度调低，又往他身后缩半步。）",
                        timestamp = "19:34",
                        withFloatingPortrait = true,
                        isDirectorView = true,
                        palette = palette,
                    )

                    // 2) 玩家私聊气泡
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                            Text("私聊 → 苏晚", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = scheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = "这些是给我带的吗？小晚，你后面一周什么安排啊？都要上班吗？",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    // 3) 导演模式下私聊回复：彻底去除橙色卡片外框，仅靠栏头锁图标 + 「仅 陈默、苏晚」表达，零宽度跳变
                    EditorialMessageBlockPreview(
                        speakerName = "苏晚",
                        seed = "suwan",
                        accent = Color(0xFFD5A96E),
                        isPrivate = true,
                        privateMeta = "仅 陈默、苏晚",
                        retrievalSummary = "世界书 3 · 记忆 4",
                        body = "“欸，给你带的呀，我也顺手给自己买一份！后面一周啊……周三夜班，周四跟带教查房，周五又夜班，周末还得替人顶班。你问这个干嘛？不是吧陈默，你要请假跑路啊？”",
                        timestamp = "19:37",
                        withFloatingPortrait = false,
                        isDirectorView = true,
                        palette = palette,
                    )
                }
                if (wide) {
                    DockedStateBoardMiniPreview(palette = palette)
                }
            }
        }
    }
}

@Preview(name = "01 展开内屏·深色·导演模式无闪无缝与浮光映影", widthDp = 840, heightDp = 860, showBackground = true)
@Composable
internal fun TheaterSeamless_01_WideDirectorDark() {
    TheaterSeamlessStageFrame(dark = true, wide = true)
}

@Preview(name = "02 窄屏外屏·深色·导演模式稳态顶栏微点提示", widthDp = 412, heightDp = 860, showBackground = true)
@Composable
internal fun TheaterSeamless_02_NarrowDirectorDark() {
    TheaterSeamlessStageFrame(dark = true, wide = false)
}

@Preview(name = "03 展开内屏·浅色·浮光映影与无框私聊校验", widthDp = 840, heightDp = 860, showBackground = true)
@Composable
internal fun TheaterSeamless_03_WideDirectorLight() {
    TheaterSeamlessStageFrame(dark = false, wide = true)
}
