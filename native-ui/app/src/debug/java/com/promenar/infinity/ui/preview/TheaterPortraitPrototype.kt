package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

private fun portraitProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

// =================================================================================================
// 剧场角色立绘高保真原型 · theater-portrait-proto-v2
// 设计核心：彻底移除生硬分栏框与横幅盒，提供两套轻盈优雅的会话立绘呈现：
//   1. 无界融景沉浸画布（Ambient Feathered Canvas）：通顶/侧翼无边框羽化融边 + 黑曜石毛玻璃对话流 + 清屏赏绘
//   2. 流内竖版立绘卡（Inline Portrait Cards）：SillyTavern 经典竖版人像流，零空间切割，多 NPC 群像阅读最自然
// 同时支持静态图（PNG/WebP/JPG）、动态图（GIF/动态 WebP）与静音循环短视频（MP4/WebM），保留角色编辑器 7 组表情差分、房内临时换装与高清灯箱。
// =================================================================================================

// ── Frame 1: 内屏暗色 · 无界融景沉浸画布（无硬分割线 / 无面板顶栏 / 侧翼羽化融边） ────────

@Preview(name = "PortraitV2-01 内屏：无界融景沉浸画布（暗色）", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun PortraitProto_01_InnerAmbientDark() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            Row(modifier = Modifier.fillMaxSize().background(InfinityPureBlack)) {
                PortraitProtoRail()
                // Single unified full-bleed Obsidian canvas — NO 1dp split line, NO utility box
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(InfinityPureBlack),
                ) {
                    // Right-anchored full-bleed atmospheric portrait bleeding seamlessly into dark canvas
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.56f)
                            .fillMaxHeight(),
                    ) {
                        EditorialCharacterCanvasArt(
                            skyTop = Color(0xFF16253A),
                            skyMid = Color(0xFF233750),
                            skyBottom = Color(0xFF0A0F18),
                            glowColor = Color(0xFFE6B56A),
                            hairColor = Color(0xFF211C1B),
                            coatColor = Color(0xFF1B2B3D),
                            accentColor = Color(0xFFE5B567),
                            centerBiasX = 0.62f,
                            headYFraction = 0.27f,
                            scaleFactor = 1.04f,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Silky wide horizontal feathering dissolve into pure Obsidian black on the left
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.00f to InfinityPureBlack,
                                        0.20f to InfinityPureBlack.copy(alpha = 0.96f),
                                        0.42f to InfinityPureBlack.copy(alpha = 0.62f),
                                        0.64f to InfinityPureBlack.copy(alpha = 0.14f),
                                        1.00f to Color.Transparent,
                                    ),
                                ),
                        )
                        // Gentle top & bottom vignette so floating glass chrome feels anchored
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(InfinityPureBlack.copy(alpha = 0.62f), Color.Transparent),
                                    ),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, InfinityPureBlack.copy(alpha = 0.78f)),
                                    ),
                                ),
                        )
                    }

                    // Left-weighted Chat Reading Stream (generous width, zero wall clipping)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth(0.57f)
                            .fillMaxHeight()
                            .padding(top = 66.dp),
                    ) {
                        AmbientFloatingChatStream(
                            modifier = Modifier.weight(1f),
                            darkObsidian = true,
                            frostedReadable = true,
                        )
                        AmbientFrostedComposerBar(
                            darkObsidian = true,
                            modifier = Modifier.padding(start = 16.dp, end = 12.dp, bottom = 14.dp, top = 6.dp),
                        )
                    }

                    // Whisper-quiet Floating Frosted Top Bar spanning full room (64dp)
                    AmbientFrostedTopBar(
                        title = "雾港第七夜",
                        modeLabel = "融景",
                        modeIcon = Icons.Rounded.Wallpaper,
                        showBack = false,
                        showClearViewButton = true,
                        darkObsidian = true,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    // Minimal Floating Glass Nameplate tucked softly at bottom-right (no heavy dock)
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 18.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF0A0C12).copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.16f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TheaterActorAvatar(name = "艾琳", seed = "irene", size = 26.dp, highlighted = true)
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "艾琳",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InfinityPureWhite,
                                    )
                                    Text(
                                        text = "· 严肃",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE5B567),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.MotionPhotosOn,
                                        contentDescription = "动态立绘",
                                        tint = scheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                // Subtle actor switch indicator (present actors)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(Modifier.size(width = 12.dp, height = 4.dp).clip(CircleShape).background(scheme.primary))
                                    Box(Modifier.size(4.dp).clip(CircleShape).background(InfinityPureWhite.copy(alpha = 0.34f)))
                                    Text(
                                        text = "在场 2 位 · 轻点切人",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InfinityPureWhite.copy(alpha = 0.62f),
                                    )
                                }
                            }
                            InfinityIconButton(
                                onClick = {},
                                variant = InfinityIconButtonVariant.Surface,
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "高清赏图",
                            ) {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Frame 2: 外屏暗色 · 无界融景通顶画布（零横线 / 丝滑渐变溶入纯黑 / 清屏赏绘） ────────

@Preview(name = "PortraitV2-02 外屏：无界融景通顶画布（暗色）", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PortraitProto_02_OuterAmbientDark() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InfinityPureBlack),
            ) {
                // Full-bleed edge-to-edge portrait running behind top bar & melting seamlessly downwards
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(424.dp)
                        .align(Alignment.TopCenter),
                ) {
                    EditorialCharacterCanvasArt(
                        skyTop = Color(0xFF152438),
                        skyMid = Color(0xFF243B56),
                        skyBottom = Color(0xFF0A0E16),
                        glowColor = Color(0xFFE6B56A),
                        hairColor = Color(0xFF211C1B),
                        coatColor = Color(0xFF1B2B3D),
                        accentColor = Color(0xFFE5B567),
                        centerBiasX = 0.50f,
                        headYFraction = 0.39f,
                        scaleFactor = 0.88f,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Top legibility protection under translucent top bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        InfinityPureBlack.copy(alpha = 0.68f),
                                        InfinityPureBlack.copy(alpha = 0.24f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    // Silky zero-seam bottom dissolve into pure OLED black (NO divider!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.32f to InfinityPureBlack.copy(alpha = 0.34f),
                                    0.66f to InfinityPureBlack.copy(alpha = 0.84f),
                                    0.88f to InfinityPureBlack.copy(alpha = 0.98f),
                                    1.00f to InfinityPureBlack,
                                ),
                            ),
                    )
                    // Whisper-quiet floating actor badge & one-tap clear-view赏绘 cleanly above chat stream
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF0A0C12).copy(alpha = 0.66f),
                            border = BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.16f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "艾琳",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InfinityPureWhite,
                                )
                                Text(
                                    text = "惊讶",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.primary,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.MotionPhotosOn,
                                    contentDescription = "动态循环",
                                    tint = scheme.primary.copy(alpha = 0.9f),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "· 在场 2",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InfinityPureWhite.copy(alpha = 0.64f),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Surface,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "清屏赏绘",
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Seamless conversation flow gliding up below the floating actor pill (zero overlap)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 426.dp),
                ) {
                    AmbientFloatingChatStream(
                        modifier = Modifier.weight(1f),
                        darkObsidian = true,
                        frostedReadable = false,
                        compact = true,
                    )
                    AmbientFrostedComposerBar(
                        darkObsidian = true,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                }

                // Edge-to-edge translucent top bar floating effortlessly over artwork
                AmbientFrostedTopBar(
                    title = "雾港第七夜",
                    modeLabel = "融景",
                    modeIcon = Icons.Rounded.Wallpaper,
                    showBack = true,
                    showClearViewButton = false,
                    darkObsidian = true,
                    compactModeButton = true,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}

// ── Frame 3: 内屏浅色 · 流内竖版立绘卡（酒馆经典竖版人像流，零切屏，多 NPC 群像最优雅） ───

@Preview(name = "PortraitV2-03 内屏：流内竖版立绘卡（浅色 · 多角色群像）", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun PortraitProto_03_InnerInlineCardsLight() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            val scheme = MaterialTheme.colorScheme
            Row(modifier = Modifier.fillMaxSize().background(scheme.background)) {
                PortraitProtoRail()
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AmbientFrostedTopBar(
                        title = "雾港第七夜",
                        modeLabel = "立绘卡",
                        modeIcon = Icons.Rounded.Portrait,
                        showBack = false,
                        showClearViewButton = false,
                        darkObsidian = false,
                    )
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    // Serene centered reading column on unfolded foldable screen (zero boxy sidebar!)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 656.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            // Ambient narration beat
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.surfaceContainerLow,
                                border = BorderStroke(0.8.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = "浓雾在午夜涨潮时吞没了灯塔栈桥，老陈已离场前往港城采购煤油。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                            // Player message bubble
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = scheme.primaryContainer.copy(alpha = 0.72f),
                                    border = BorderStroke(0.8.dp, scheme.primary.copy(alpha = 0.25f)),
                                ) {
                                    Text(
                                        text = "艾琳，你听见栈桥下面传来的铜钟声了吗？",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                    )
                                }
                            }
                            // Turn 1: Irene with refined 60×88dp vertical portrait card (opaque PNG card framing)
                            InlinePortraitMessageRow(
                                name = "艾琳",
                                mood = "严肃",
                                moodAccent = scheme.primary,
                                isDynamicLoop = true,
                                body = "艾琳猛地顿住脚步，将黄铜提灯举过眉梢，灯影在翻涌的海雾里剧烈晃动：“那不是浮标铃……三声间隔完全相同，有什么东西正贴着礁石往上爬。”",
                                cardWidth = 62.dp,
                                cardHeight = 90.dp,
                                skyTop = Color(0xFF28415C),
                                skyMid = Color(0xFF3E5E7A),
                                skyBottom = Color(0xFF162230),
                                glowColor = Color(0xFFE5B567),
                                hairColor = Color(0xFF241E1C),
                                coatColor = Color(0xFF1D2D40),
                                accentColor = Color(0xFFE5B567),
                            )
                            // Turn 2: Second NPC showing effortless multi-character gallery rhythm!
                            InlinePortraitMessageRow(
                                name = "雾港主持",
                                mood = "平静",
                                moodAccent = Color(0xFF6B5CE7),
                                isDynamicLoop = false,
                                body = "潮水退去的刹那，铁链拖曳过湿滑木桩的摩擦声从桥墩下方漫了上来。雾层深处亮起两团微弱的幽青磷火，恰好停在你们脚前七步之遥。",
                                cardWidth = 62.dp,
                                cardHeight = 90.dp,
                                skyTop = Color(0xFF2D2748),
                                skyMid = Color(0xFF423A69),
                                skyBottom = Color(0xFF191628),
                                glowColor = Color(0xFFA994F5),
                                hairColor = Color(0xFF383052),
                                coatColor = Color(0xFF25203A),
                                accentColor = Color(0xFFB39FF8),
                            )
                        }
                    }
                    // Centered floating composer matching reading width
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AmbientFrostedComposerBar(
                            darkObsidian = false,
                            modifier = Modifier.widthIn(max = 656.dp),
                        )
                    }
                }
            }
        }
    }
}

// ── Frame 4: 外屏浅色 · 流内竖版立绘卡（零顶栏横幅占用，紧凑精致 2:3 竖卡伴随阅读） ───────

@Preview(name = "PortraitV2-04 外屏：流内竖版立绘卡（浅色）", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PortraitProto_04_OuterInlineCardsLight() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            val scheme = MaterialTheme.colorScheme
            Column(modifier = Modifier.fillMaxSize().background(scheme.background)) {
                AmbientFrostedTopBar(
                    title = "雾港第七夜",
                    modeLabel = "立绘卡",
                    modeIcon = Icons.Rounded.Portrait,
                    showBack = true,
                    showClearViewButton = false,
                    darkObsidian = false,
                    compactModeButton = true,
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.8.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "浓雾在午夜涨潮时吞没了灯塔栈桥，老陈已离场前往港城采购煤油。",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = scheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(0.8.dp, scheme.primary.copy(alpha = 0.25f)),
                        ) {
                            Text(
                                text = "艾琳，你听见栈桥下面传来的铜钟声了吗？",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                    InlinePortraitMessageRow(
                        name = "艾琳",
                        mood = "严肃",
                        moodAccent = scheme.primary,
                        isDynamicLoop = true,
                        body = "艾琳猛地顿住脚步，将黄铜提灯举过眉梢，灯影在翻涌的海雾里剧烈晃动：“那不是浮标铃……三声间隔完全相同，有什么东西正贴着礁石往上爬。”",
                        cardWidth = 50.dp,
                        cardHeight = 74.dp,
                        skyTop = Color(0xFF28415C),
                        skyMid = Color(0xFF3E5E7A),
                        skyBottom = Color(0xFF162230),
                        glowColor = Color(0xFFE5B567),
                        hairColor = Color(0xFF241E1C),
                        coatColor = Color(0xFF1D2D40),
                        accentColor = Color(0xFFE5B567),
                    )
                    InlinePortraitMessageRow(
                        name = "雾港主持",
                        mood = "平静",
                        moodAccent = Color(0xFF6B5CE7),
                        isDynamicLoop = false,
                        body = "潮水退去的刹那，铁链拖曳过湿滑木桩的摩擦声从桥墩下方漫了上来。雾层深处亮起两团微弱的幽青磷火。",
                        cardWidth = 50.dp,
                        cardHeight = 74.dp,
                        skyTop = Color(0xFF2D2748),
                        skyMid = Color(0xFF423A69),
                        skyBottom = Color(0xFF191628),
                        glowColor = Color(0xFFA994F5),
                        hairColor = Color(0xFF383052),
                        coatColor = Color(0xFF25203A),
                        accentColor = Color(0xFFB39FF8),
                    )
                }
                AmbientFrostedComposerBar(
                    darkObsidian = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }
    }
}

// ── Frame 5: 内屏右栏角色编辑器 · 头像/立绘解耦 + 静态/动态/循环素材 + 7 组表情差分 ───────

@Preview(name = "PortraitV2-05 内屏：角色编辑器（动静立绘 + 表情差分）", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun PortraitProto_05_InnerCharEditorPortraits() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            val scheme = MaterialTheme.colorScheme
            val domain = MaterialTheme.infinityDomainColors
            Row(modifier = Modifier.fillMaxSize().background(scheme.background)) {
                PortraitProtoRail()
                // Left master list (compact)
                Column(
                    modifier = Modifier
                        .width(304.dp)
                        .fillMaxHeight()
                        .background(scheme.surfaceContainerLowest),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("剧场", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                        Spacer(Modifier.weight(1f))
                        InfinityIconButton(onClick = {}, variant = InfinityIconButtonVariant.Surface, size = InfinityIconButtonSize.Standard, contentDescription = "搜索") {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        InfinityTabHeaderCircleAction(icon = Icons.Rounded.Add, contentDescription = "新建", onClick = {})
                    }
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("rooms", "房间 2"),
                            InfinitySegment("chars", "角色 3"),
                            InfinitySegment("settings", "设定"),
                        ),
                        selected = "chars",
                        onSelect = {},
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.primaryContainer.copy(alpha = 0.55f),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TheaterActorAvatar(name = "艾琳", seed = "irene", size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("艾琳", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                InfinityMetaLine(
                                    segments = listOf("动态主立绘", "4 组表情差分"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(scheme.outlineVariant.copy(alpha = 0.45f)))
                // Right Detail Pane: Character Editor with Portrait + Dynamic Loop + 7 Expression Slots
                Column(modifier = Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("编辑角色", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                            InfinityMetaLine(segments = listOf("艾琳", "头像与立绘"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        InfinityIconButton(onClick = {}, contentDescription = "关闭") {
                            Icon(Icons.Rounded.Close, contentDescription = null)
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Top Card: Decoupled Main Portrait + Circular Avatar
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = scheme.surfaceContainerLow,
                            border = BorderStroke(0.8.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .height(142.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                                ) {
                                    EditorialCharacterCanvasArt(
                                        skyTop = Color(0xFF28415C),
                                        skyMid = Color(0xFF3E5E7A),
                                        skyBottom = Color(0xFF162230),
                                        glowColor = Color(0xFFE5B567),
                                        hairColor = Color(0xFF241E1C),
                                        coatColor = Color(0xFF1D2D40),
                                        accentColor = Color(0xFFE5B567),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Surface(
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF0A0C12).copy(alpha = 0.72f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(Icons.Rounded.MotionPhotosOn, contentDescription = null, tint = InfinityPureWhite, modifier = Modifier.size(11.dp))
                                            Text("循环", style = MaterialTheme.typography.labelSmall, color = InfinityPureWhite)
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("主立绘（默认）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                        TheaterTagBadge(text = "动态循环", accent = domain.success)
                                    }
                                    Text(
                                        text = "支持静态图（PNG/WebP）、动态图（GIF/动态 WebP）及静音循环短视频；导入酒馆 PNG 卡自动复用原图。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        InfinityButton(
                                            onClick = {},
                                            variant = InfinityButtonVariant.AccentSurface,
                                            size = InfinityButtonSize.Compact,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("更换立绘", maxLines = 1)
                                        }
                                        InfinityButton(
                                            onClick = {},
                                            variant = InfinityButtonVariant.Surface,
                                            size = InfinityButtonSize.Compact,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("裁切头像", maxLines = 1)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TheaterActorAvatar(name = "艾琳", seed = "irene", size = 28.dp)
                                        Text("圆形小头像已独立配置", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        // Expression Sprites Pack (7 Standard Moods)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("表情差分套装（4 / 7）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                                    Text("配置后随剧情情绪自动切换，支持混用静态与动态立绘", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                                InfinityButton(onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("批量导入")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressionSlotCard(label = "平静", filled = true, isDynamic = true, skyTop = Color(0xFF28415C), glow = Color(0xFFE5B567), modifier = Modifier.weight(1f))
                                ExpressionSlotCard(label = "开心", filled = true, isDynamic = false, skyTop = Color(0xFF2E5448), glow = Color(0xFFE6C56B), modifier = Modifier.weight(1f))
                                ExpressionSlotCard(label = "惊讶", filled = true, isDynamic = true, skyTop = Color(0xFF2B3E69), glow = Color(0xFF7CB4FF), modifier = Modifier.weight(1f))
                                ExpressionSlotCard(label = "严肃", filled = true, isDynamic = false, skyTop = Color(0xFF3E314A), glow = Color(0xFFD9956A), modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressionSlotCard(label = "难过", filled = false, isDynamic = false, skyTop = Color.Transparent, glow = Color.Transparent, modifier = Modifier.weight(1f))
                                ExpressionSlotCard(label = "愤怒", filled = false, isDynamic = false, skyTop = Color.Transparent, glow = Color.Transparent, modifier = Modifier.weight(1f))
                                ExpressionSlotCard(label = "紧张", filled = false, isDynamic = false, skyTop = Color.Transparent, glow = Color.Transparent, modifier = Modifier.weight(1f))
                                Spacer(Modifier.weight(1f))
                            }
                        }

                        // Basic Identity Field continuation
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("角色名称", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                            InfinityTextField(value = "艾琳", onValueChange = {}, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("保存角色")
                        }
                    }
                }
            }
        }
    }
}

// ── Frame 6: 内屏暗色 · 房内「← 编辑席位」临时换装 / 替换立绘 ───────────────────────────────

@Preview(name = "PortraitV2-06 内屏：房内编辑席位（本房临时换装）", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun PortraitProto_06_InnerInRoomSeatWardrobe() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            val domain = MaterialTheme.infinityDomainColors
            Row(modifier = Modifier.fillMaxSize().background(InfinityPureBlack)) {
                PortraitProtoRail()
                // Left active chat pane
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AmbientFrostedTopBar(
                        title = "雾港第七夜",
                        modeLabel = "立绘卡",
                        modeIcon = Icons.Rounded.Portrait,
                        showBack = false,
                        showClearViewButton = false,
                        darkObsidian = true,
                        compactModeButton = true,
                    )
                    HorizontalDivider(color = InfinityPureWhite.copy(alpha = 0.11f))
                    AmbientFloatingChatStream(modifier = Modifier.weight(1f), darkObsidian = true, frostedReadable = false)
                    AmbientFrostedComposerBar(
                        darkObsidian = true,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(InfinityPureWhite.copy(alpha = 0.12f)))
                // Right Docked Inspector in "← 编辑席位" mode
                Column(
                    modifier = Modifier
                        .width(316.dp)
                        .fillMaxHeight()
                        .background(InfinityObsidianSolidContainer),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "返回席位列表") {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("编辑席位", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = InfinityPureWhite)
                            InfinityMetaLine(segments = listOf("艾琳", "NPC"), style = MaterialTheme.typography.labelSmall, color = InfinityPureWhite.copy(alpha = 0.62f))
                        }
                    }
                    HorizontalDivider(color = InfinityPureWhite.copy(alpha = 0.11f))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Presence switch
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("出场状态", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                            InfinitySegmentedControl(
                                segments = listOf(InfinitySegment("present", "在场"), InfinitySegment("absent", "暂离")),
                                selected = "present",
                                onSelect = {},
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        // In-room Temporary Portrait / Wardrobe Override Card
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("本房立绘与换装", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = InfinityObsidianDialogContainer,
                                border = BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.13f)),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .height(82.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, InfinityPureWhite.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                                        ) {
                                            EditorialCharacterCanvasArt(
                                                skyTop = Color(0xFF3A2438),
                                                skyMid = Color(0xFF4F324D),
                                                skyBottom = Color(0xFF19111B),
                                                glowColor = Color(0xFFE58C7A),
                                                hairColor = Color(0xFF241E1C),
                                                coatColor = Color(0xFF2B2130),
                                                accentColor = Color(0xFFE58C7A),
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TheaterTagBadge(text = "本房临时换装 · 动态", accent = domain.warning)
                                            Text("雨夜风衣（已覆盖角色库）", style = MaterialTheme.typography.bodySmall, color = InfinityPureWhite)
                                            Text("表情差分：继承库内 4 组", style = MaterialTheme.typography.labelSmall, color = InfinityPureWhite.copy(alpha = 0.62f))
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        InfinityButton(
                                            onClick = {},
                                            variant = InfinityButtonVariant.AccentSurface,
                                            size = InfinityButtonSize.Compact,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("换本房立绘", maxLines = 1)
                                        }
                                        InfinityButton(
                                            onClick = {},
                                            variant = InfinityButtonVariant.Surface,
                                            size = InfinityButtonSize.Compact,
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("恢复默认", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        // Persona fields
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("本房动态人设", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                            InfinityTextField(value = "艾琳", onValueChange = {}, label = { Text("展示名称") }, modifier = Modifier.fillMaxWidth())
                            InfinityTextField(value = "刚从暴风雨中的栈桥赶回，风衣浸透海水。", onValueChange = {}, label = { Text("近期状态变化") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        }
                        // Writeback toggle (OFF by default)
                        BettboxListGroup {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("同时写回角色库", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = InfinityPureWhite)
                                    Text("默认关闭，仅对当前房间生效", style = MaterialTheme.typography.labelSmall, color = InfinityPureWhite.copy(alpha = 0.62f))
                                }
                                Switch(checked = false, onCheckedChange = {})
                            }
                        }
                    }
                    HorizontalDivider(color = InfinityPureWhite.copy(alpha = 0.11f))
                    Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("保存本房改动")
                        }
                    }
                }
            }
        }
    }
}

// ── Frame 7: 高清立绘灯箱（支持动态循环播放控制 + 情绪差分预览切换） ────────────────────────

@Preview(name = "PortraitV2-07 内屏：高清立绘灯箱（含动态循环与差分切换）", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun PortraitProto_07_InnerPortraitLightbox() {
    InfinityTheme(preferences = portraitProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF06080C)),
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TheaterActorAvatar(name = "艾琳", seed = "irene", size = 34.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("艾琳", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = InfinityPureWhite)
                        InfinityMetaLine(
                            segments = listOf("主立绘", "当前情绪：严肃", "静音动态循环"),
                            style = MaterialTheme.typography.labelSmall,
                            color = InfinityPureWhite.copy(alpha = 0.68f),
                        )
                    }
                    InfinityIconButton(
                        onClick = {},
                        variant = InfinityIconButtonVariant.Surface,
                        contentDescription = "暂停循环动效",
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null)
                    }
                    InfinityIconButton(
                        onClick = {},
                        variant = InfinityIconButtonVariant.Surface,
                        contentDescription = "关闭灯箱",
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }
                // Centered high-res editorial portrait
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(420.dp)
                        .height(620.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, InfinityPureWhite.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                ) {
                    EditorialCharacterCanvasArt(
                        skyTop = Color(0xFF1D3148),
                        skyMid = Color(0xFF324F6E),
                        skyBottom = Color(0xFF0E1621),
                        glowColor = Color(0xFFE5B567),
                        hairColor = Color(0xFF211C1B),
                        coatColor = Color(0xFF1B2B3D),
                        accentColor = Color(0xFFE5B567),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(128.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("艾琳", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = InfinityPureWhite)
                            TheaterTagBadge(text = "严肃", accent = Color(0xFFE5B567))
                        }
                        Text("档案员 · 雾港第七夜", style = MaterialTheme.typography.bodySmall, color = InfinityPureWhite.copy(alpha = 0.72f))
                    }
                }
                // Bottom mood thumbnail switcher
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("平静" to false, "开心" to false, "惊讶" to false, "严肃" to true).forEach { (mood, selected) ->
                        InfinityFilterChip(
                            selected = selected,
                            onClick = {},
                            label = { Text(mood) },
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// Shared Prototype Subcomponents (Pure Compose + Real Infinity Deck Tokens, Zero Emojis)
// =================================================================================================

@Composable
private fun PortraitProtoRail() {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(if (dark) Color(0xFF050608) else scheme.surfaceContainerLow)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProtoRailItem(Icons.Rounded.ChatBubble, "对话", selected = false)
        ProtoRailItem(Icons.Rounded.TheaterComedy, "剧场", selected = true)
        ProtoRailItem(Icons.Rounded.LocalLibrary, "资料", selected = false)
        ProtoRailItem(Icons.Rounded.Settings, "设置", selected = false)
    }
}

@Composable
private fun ProtoRailItem(icon: ImageVector, label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) scheme.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun AmbientFrostedTopBar(
    title: String,
    modeLabel: String,
    modeIcon: ImageVector,
    showBack: Boolean,
    showClearViewButton: Boolean,
    darkObsidian: Boolean,
    compactModeButton: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val barBg = if (darkObsidian) Color(0xFF06070B).copy(alpha = 0.56f) else scheme.background
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(barBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showBack) {
            InfinityIconButton(
                onClick = {},
                variant = if (darkObsidian) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "返回",
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
        } else {
            InfinityIconButton(
                onClick = {},
                variant = if (darkObsidian) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "展开房间列表",
            ) {
                Icon(Icons.Rounded.Menu, contentDescription = null)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (darkObsidian) InfinityPureWhite else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                TheaterTagBadge(text = "导演视角", accent = scheme.primary, icon = Icons.Rounded.Visibility)
                TheaterTagBadge(text = "雾港克苏鲁", accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
            }
        }
        if (compactModeButton) {
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "立绘模式：$modeLabel",
            ) {
                Icon(modeIcon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            }
        } else {
            InfinityButton(
                onClick = {},
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
            ) {
                Icon(modeIcon, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(modeLabel, maxLines = 1)
            }
        }
        if (showClearViewButton) {
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "清屏赏绘",
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        InfinityIconButton(
            onClick = {},
            variant = if (darkObsidian) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Compact,
            contentDescription = "打开检视器",
        ) {
            Icon(Icons.AutoMirrored.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        InfinityIconButton(
            onClick = {},
            variant = if (darkObsidian) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Compact,
            contentDescription = "更多",
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AmbientFloatingChatStream(
    modifier: Modifier = Modifier,
    darkObsidian: Boolean,
    frostedReadable: Boolean,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (darkObsidian) Color(0xFF0C0F16).copy(alpha = 0.72f) else scheme.surfaceContainerLow,
            border = BorderStroke(0.8.dp, if (darkObsidian) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Text(
                text = "浓雾在午夜涨潮时吞没了灯塔栈桥，老陈已离场前往港城采购煤油。",
                style = MaterialTheme.typography.bodySmall,
                color = if (darkObsidian) InfinityPureWhite.copy(alpha = 0.72f) else scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (darkObsidian) scheme.primary.copy(alpha = 0.24f) else scheme.primaryContainer.copy(alpha = 0.75f),
                border = BorderStroke(0.8.dp, if (darkObsidian) scheme.primary.copy(alpha = 0.36f) else scheme.primary.copy(alpha = 0.24f)),
            ) {
                Text(
                    text = "艾琳，你听见栈桥下面传来的铜钟声了吗？",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (darkObsidian) InfinityPureWhite else scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        // Character reply with subtle frosted obsidian reading veil when floating over ambient light
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = when {
                frostedReadable && darkObsidian -> Color(0xFF0A0D14).copy(alpha = 0.70f)
                darkObsidian -> Color.Transparent
                else -> Color.Transparent
            },
            border = if (frostedReadable && darkObsidian) {
                BorderStroke(0.8.dp, InfinityPureWhite.copy(alpha = 0.10f))
            } else {
                null
            },
        ) {
            Row(
                modifier = Modifier.padding(if (frostedReadable) 12.dp else 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                TheaterActorAvatar(name = "艾琳", seed = "irene", size = 30.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "艾琳",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE5B567),
                        )
                        TheaterTagBadge(text = if (compact) "惊讶" else "严肃", accent = scheme.primary)
                    }
                    Text(
                        text = "艾琳猛地顿住脚步，将黄铜提灯举过眉梢，灯影在翻涌的海雾里剧烈晃动：“那不是浮标铃……三声间隔完全相同，有什么东西正贴着礁石往上爬。”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (darkObsidian) InfinityPureWhite.copy(alpha = 0.94f) else scheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun InlinePortraitMessageRow(
    name: String,
    mood: String,
    moodAccent: Color,
    isDynamicLoop: Boolean,
    body: String,
    cardWidth: Dp,
    cardHeight: Dp,
    skyTop: Color,
    skyMid: Color,
    skyBottom: Color,
    glowColor: Color,
    hairColor: Color,
    coatColor: Color,
    accentColor: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Refined vertical 2:3 inline portrait card (tappable for high-res Lightbox)
        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .clip(RoundedCornerShape(13.dp))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
        ) {
            EditorialCharacterCanvasArt(
                skyTop = skyTop,
                skyMid = skyMid,
                skyBottom = skyBottom,
                glowColor = glowColor,
                hairColor = hairColor,
                coatColor = coatColor,
                accentColor = accentColor,
                headYFraction = 0.36f,
                scaleFactor = 1.05f,
                modifier = Modifier.fillMaxSize(),
            )
            if (isDynamicLoop) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0C12).copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MotionPhotosOn,
                        contentDescription = "动态立绘",
                        tint = InfinityPureWhite,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                TheaterTagBadge(text = mood, accent = moodAccent)
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface.copy(alpha = 0.90f),
            )
        }
    }
}

@Composable
private fun AmbientFrostedComposerBar(
    darkObsidian: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (darkObsidian) Color(0xFF0B0D14).copy(alpha = 0.80f) else scheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, if (darkObsidian) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "向全场发言...",
                style = MaterialTheme.typography.bodyMedium,
                color = if (darkObsidian) InfinityPureWhite.copy(alpha = 0.45f) else scheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfinityFilterChip(selected = true, onClick = {}, label = { Text("公开") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("私聊") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("旁白") })
                Spacer(Modifier.weight(1f))
                InfinityIconButton(
                    onClick = {},
                    variant = if (darkObsidian) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "发送",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ExpressionSlotCard(
    label: String,
    filled: Boolean,
    isDynamic: Boolean,
    skyTop: Color,
    glow: Color,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (filled) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (filled) 1.dp else 0.8.dp,
            color = if (filled) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.55f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (filled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    EditorialCharacterCanvasArt(
                        skyTop = skyTop,
                        skyMid = skyTop.copy(alpha = 0.82f),
                        skyBottom = Color(0xFF151924),
                        glowColor = glow,
                        hairColor = Color(0xFF241E1C),
                        coatColor = Color(0xFF1D2C3D),
                        accentColor = glow,
                        headYFraction = 0.36f,
                        scaleFactor = 1.05f,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isDynamic) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0A0C12).copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MotionPhotosOn, contentDescription = "动态", tint = InfinityPureWhite, modifier = Modifier.size(10.dp))
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.surfaceContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "添加$label", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, color = scheme.onSurface)
        }
    }
}

/**
 * Refined editorial vector character art for preview frames: soft layered lighting, atmospheric bokeh,
 * delicate shoulder/collar draping, hair silhouette & rim light — zero Emojis, zero external assets.
 */
@Composable
private fun EditorialCharacterCanvasArt(
    skyTop: Color,
    skyMid: Color,
    skyBottom: Color,
    glowColor: Color,
    hairColor: Color,
    coatColor: Color,
    accentColor: Color,
    centerBiasX: Float = 0.50f,
    headYFraction: Float = 0.34f,
    scaleFactor: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * centerBiasX
        val minDim = minOf(w, h) * scaleFactor

        // Atmospheric backdrop gradient
        drawRect(
            brush = Brush.verticalGradient(listOf(skyTop, skyMid, skyBottom)),
        )
        // Warm key rim-light halo behind character
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = 0.38f), glowColor.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(cx + minDim * 0.14f, h * headYFraction - minDim * 0.04f),
                radius = minDim * 0.72f,
            ),
            radius = minDim * 0.72f,
            center = Offset(cx + minDim * 0.14f, h * headYFraction - minDim * 0.04f),
        )
        // Subtle floating mist bokeh orbs
        drawCircle(
            color = glowColor.copy(alpha = 0.12f),
            radius = minDim * 0.055f,
            center = Offset(cx - minDim * 0.32f, h * (headYFraction - 0.12f)),
        )
        drawCircle(
            color = InfinityPureWhite.copy(alpha = 0.08f),
            radius = minDim * 0.032f,
            center = Offset(cx + minDim * 0.34f, h * (headYFraction + 0.18f)),
        )

        val headRadius = minDim * 0.145f
        val headCy = h * headYFraction
        val neckBottomY = headCy + headRadius * 1.48f

        // Flowing back hair volume
        val backHair = Path().apply {
            moveTo(cx - headRadius * 1.38f, headCy + headRadius * 0.1f)
            cubicTo(
                cx - headRadius * 1.55f, headCy + headRadius * 2.2f,
                cx - headRadius * 1.15f, headCy + headRadius * 3.1f,
                cx - headRadius * 0.75f, headCy + headRadius * 3.4f,
            )
            lineTo(cx + headRadius * 0.92f, headCy + headRadius * 3.4f)
            cubicTo(
                cx + headRadius * 1.35f, headCy + headRadius * 2.9f,
                cx + headRadius * 1.58f, headCy + headRadius * 1.8f,
                cx + headRadius * 1.32f, headCy + headRadius * 0.05f,
            )
            close()
        }
        drawPath(backHair, color = hairColor)

        // Tailored coat & graceful shoulders
        val coatPath = Path().apply {
            moveTo(cx - headRadius * 0.55f, neckBottomY)
            cubicTo(
                cx - headRadius * 1.85f, neckBottomY + headRadius * 0.32f,
                cx - headRadius * 2.45f, neckBottomY + headRadius * 1.45f,
                cx - headRadius * 2.75f, h * 1.04f,
            )
            lineTo(cx + headRadius * 2.75f, h * 1.04f)
            cubicTo(
                cx + headRadius * 2.45f, neckBottomY + headRadius * 1.45f,
                cx + headRadius * 1.85f, neckBottomY + headRadius * 0.32f,
                cx + headRadius * 0.55f, neckBottomY,
            )
            close()
        }
        drawPath(
            path = coatPath,
            brush = Brush.verticalGradient(
                colors = listOf(coatColor, coatColor.copy(alpha = 0.92f), Color(0xFF0A0E16)),
                startY = neckBottomY,
                endY = h,
            ),
        )

        // Subtle rim light along right shoulder & lapel
        drawLine(
            brush = Brush.verticalGradient(
                listOf(glowColor.copy(alpha = 0.55f), Color.Transparent),
                startY = neckBottomY,
                endY = neckBottomY + headRadius * 2.8f,
            ),
            start = Offset(cx + headRadius * 1.42f, neckBottomY + headRadius * 0.38f),
            end = Offset(cx + headRadius * 2.10f, neckBottomY + headRadius * 2.6f),
            strokeWidth = (minDim * 0.012f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
        )

        // Neck & refined inner shirt V-collar
        drawRect(
            color = Color(0xFFF0D8C4),
            topLeft = Offset(cx - headRadius * 0.32f, headCy + headRadius * 0.72f),
            size = Size(headRadius * 0.64f, headRadius * 0.92f),
        )
        val lapelPath = Path().apply {
            moveTo(cx - headRadius * 0.72f, neckBottomY + headRadius * 0.08f)
            lineTo(cx, neckBottomY + headRadius * 1.25f)
            lineTo(cx + headRadius * 0.72f, neckBottomY + headRadius * 0.08f)
        }
        drawPath(
            path = lapelPath,
            color = accentColor.copy(alpha = 0.90f),
            style = Stroke(width = (minDim * 0.018f).coerceAtLeast(2.2f), cap = StrokeCap.Round),
        )
        // Delicate scarf/brooch gem at collar
        drawCircle(
            color = accentColor,
            radius = headRadius * 0.14f,
            center = Offset(cx, neckBottomY + headRadius * 0.76f),
        )

        // Head & face contour
        drawCircle(
            color = hairColor,
            radius = headRadius * 1.24f,
            center = Offset(cx, headCy - headRadius * 0.06f),
        )
        drawOval(
            color = Color(0xFFF3DDD0),
            topLeft = Offset(cx - headRadius * 0.86f, headCy - headRadius * 0.82f),
            size = Size(headRadius * 1.72f, headRadius * 1.88f),
        )
        // Soft sculpted bangs framing face
        val bangs = Path().apply {
            moveTo(cx - headRadius * 1.05f, headCy - headRadius * 0.25f)
            cubicTo(
                cx - headRadius * 0.65f, headCy - headRadius * 1.22f,
                cx + headRadius * 0.75f, headCy - headRadius * 1.22f,
                cx + headRadius * 1.05f, headCy - headRadius * 0.20f,
            )
            cubicTo(
                cx + headRadius * 0.45f, headCy - headRadius * 0.32f,
                cx + headRadius * 0.10f, headCy - headRadius * 0.06f,
                cx - headRadius * 0.12f, headCy - headRadius * 0.28f,
            )
            cubicTo(
                cx - headRadius * 0.48f, headCy - headRadius * 0.10f,
                cx - headRadius * 0.82f, headCy - headRadius * 0.22f,
                cx - headRadius * 1.05f, headCy - headRadius * 0.25f,
            )
            close()
        }
        drawPath(bangs, color = hairColor)

        // Warm lantern glow accent near lower right
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = 0.85f), glowColor.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(cx + headRadius * 1.45f, neckBottomY + headRadius * 1.95f),
                radius = headRadius * 0.95f,
            ),
            radius = headRadius * 0.95f,
            center = Offset(cx + headRadius * 1.45f, neckBottomY + headRadius * 1.95f),
        )
        drawCircle(
            color = glowColor,
            radius = headRadius * 0.22f,
            center = Offset(cx + headRadius * 1.45f, neckBottomY + headRadius * 1.95f),
        )
    }
}
