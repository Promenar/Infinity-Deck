package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 剧场氛围与视觉画室升级原型 · theater-atmosphere-and-studio-v1
// 覆盖 7 个双端核心场景（严格遵循视觉与交互宪法：零冗余散落灰字、菜单紧贴触发控件、零弹层套弹层）：
// P1. 桌面端全画幅场景立绘舞台（居中阅读雾幕 + 顶部场景微标 + 光学左渐隐新景建议条）
// P2. 手机端双层场景舞台（全屏场景底图 + 透明底角色立绘合景 + 清屏赏景入口）
// P3. 浅色绘制舞台插画弹层（一键新建「剧场助手」画室 + 按智能体手风琴折叠选已有会话 + 替换场景开关）
// P4. 手机端角色「灵魂档案」编辑页（分裂按钮微调菜单 + 外貌/语风/核心动机独立字段 + 折叠高阶设定）
// P5. 桌面端双栏场景资产编辑页（分裂按钮触发原地单行微调意见条 + 视角槽延展）
// P6. 手机端剧场舞台呈现设置（场景立绘贴合三项下拉 + 遮罩浓度 + 实底同屏策略 + 视觉画室）
// P7. 删除房间可选保留画室弹窗 + 对话首页「剧场助手」有会话/清空自动隐藏双态对照
// =================================================================================================

@Composable
private fun AtmosphereProtoTheme(
    dark: Boolean = true,
    isDesktop: Boolean = false,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    val caps = PlatformCapabilities(isDesktop = isDesktop)
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalPlatformCapabilities provides caps,
            content = content,
        )
    }
}

// -------------------------------------------------------------------------------------------------
// 程序化场景与角色立绘占位画幅（仅模拟真实插画内容，UI 骨架全部采用设计系统令牌）
// -------------------------------------------------------------------------------------------------

private data class ProtoSceneArtPalette(
    val skyTop: Color,
    val skyBottom: Color,
    val horizonGlow: Color,
    val architecture: Color,
    val windowLight: Color,
    val floor: Color,
)

private val MarsStudyNightPalette = ProtoSceneArtPalette(
    skyTop = Color(0xFF0A1424),
    skyBottom = Color(0xFF281A22),
    horizonGlow = Color(0xFFD9724B),
    architecture = Color(0xFF121822),
    windowLight = Color(0xFFF2B86B),
    floor = Color(0xFF0C1017),
)

private val MarsStudyAlertPalette = ProtoSceneArtPalette(
    skyTop = Color(0xFF1D0B10),
    skyBottom = Color(0xFF3E1418),
    horizonGlow = Color(0xFFE04848),
    architecture = Color(0xFF150D11),
    windowLight = Color(0xFFFF6D5A),
    floor = Color(0xFF0E090B),
)

private val ColdVaultPalette = ProtoSceneArtPalette(
    skyTop = Color(0xFF0A1822),
    skyBottom = Color(0xFF153447),
    horizonGlow = Color(0xFF6BD2E8),
    architecture = Color(0xFF0E1B24),
    windowLight = Color(0xFF9DE7F5),
    floor = Color(0xFF081016),
)

private val FogLighthousePalette = ProtoSceneArtPalette(
    skyTop = Color(0xFF0D1326),
    skyBottom = Color(0xFF1F2B47),
    horizonGlow = Color(0xFFF2CF7E),
    architecture = Color(0xFF111728),
    windowLight = Color(0xFFFFDE92),
    floor = Color(0xFF090D18),
)

@Composable
private fun ProtoSceneArtworkCanvas(
    art: ProtoSceneArtPalette,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // 深空与火星地平线渐变
        drawRect(
            brush = Brush.verticalGradient(
                0f to art.skyTop,
                0.52f to art.skyBottom,
                1f to art.floor,
            ),
        )
        // 火星地平线大气辉光
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(art.horizonGlow.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.68f, h * 0.44f),
                radius = maxOf(w, h) * 0.52f,
            ),
            radius = maxOf(w, h) * 0.52f,
            center = Offset(w * 0.68f, h * 0.44f),
        )
        // 远景火星山脊轮廓
        val ridge = Path().apply {
            moveTo(0f, h * 0.54f)
            lineTo(w * 0.22f, h * 0.46f)
            lineTo(w * 0.45f, h * 0.51f)
            lineTo(w * 0.72f, h * 0.43f)
            lineTo(w, h * 0.49f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(ridge, color = art.architecture.copy(alpha = 0.72f))
        // 穹顶落地窗肋骨框架（全程纵向渐隐融入底暗，消除底端截断痕）
        val pillarWidth = w * 0.022f
        val pillarBrush = Brush.verticalGradient(
            0.00f to art.architecture.copy(alpha = 0.84f),
            0.62f to art.architecture.copy(alpha = 0.72f),
            0.88f to art.floor.copy(alpha = 0.90f),
            1.00f to art.floor,
        )
        listOf(0.16f, 0.38f, 0.62f, 0.84f).forEach { rx ->
            drawRect(
                brush = pillarBrush,
                topLeft = Offset(w * rx, 0f),
                size = Size(pillarWidth, h),
            )
        }
        // 全高无接缝地面暗化渐变（完全消除 66% 处水平硬裁切线）
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.52f to Color.Transparent,
                0.70f to art.floor.copy(alpha = 0.72f),
                0.86f to art.floor.copy(alpha = 0.95f),
                1.00f to art.floor,
            ),
        )
        // 柔和的控制台微光反光带
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, art.windowLight.copy(alpha = 0.16f), Color.Transparent),
            ),
            topLeft = Offset(w * 0.20f, h * 0.68f),
            size = Size(w * 0.60f, 2.dp.toPx()),
            cornerRadius = CornerRadius(4f, 4f),
        )
        // 左侧与右侧暖光灯柱
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(art.windowLight.copy(alpha = 0.36f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.36f),
                radius = w * 0.22f,
            ),
            radius = w * 0.22f,
            center = Offset(w * 0.12f, h * 0.36f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(art.windowLight.copy(alpha = 0.32f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.30f),
                radius = w * 0.24f,
            ),
            radius = w * 0.24f,
            center = Offset(w * 0.88f, h * 0.30f),
        )
    }
}

@Composable
private fun ProtoTransparentPortraitSilhouette(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.54f
        // 柔和背光轮廓晕
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF9AC2F5).copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, h * 0.36f),
                radius = w * 0.44f,
            ),
            radius = w * 0.44f,
            center = Offset(cx, h * 0.36f),
        )
        // 高领军大衣肩背轮廓（透明底半身）
        val coat = Path().apply {
            moveTo(cx - w * 0.30f, h)
            cubicTo(cx - w * 0.27f, h * 0.62f, cx - w * 0.18f, h * 0.50f, cx - w * 0.08f, h * 0.46f)
            lineTo(cx + w * 0.08f, h * 0.46f)
            cubicTo(cx + w * 0.18f, h * 0.50f, cx + w * 0.28f, h * 0.62f, cx + w * 0.31f, h)
            close()
        }
        drawPath(
            path = coat,
            brush = Brush.verticalGradient(
                0f to Color(0xFF283244),
                0.5f to Color(0xFF19202D),
                1f to Color(0xFF10151F),
            ),
        )
        // 翻领与徽章金属高光（位于角色自身右胸 = 画面左侧，与外貌文案一致）
        val lapel = Path().apply {
            moveTo(cx - w * 0.09f, h * 0.46f)
            lineTo(cx, h * 0.66f)
            lineTo(cx + w * 0.09f, h * 0.46f)
            close()
        }
        drawPath(lapel, color = Color(0xFF3E4B63).copy(alpha = 0.72f))
        drawRoundRect(
            color = Color(0xFFE6B97A).copy(alpha = 0.88f),
            topLeft = Offset(cx - w * 0.14f, h * 0.60f),
            size = Size(w * 0.05f, h * 0.02f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        // 颈部与头部
        drawRoundRect(
            color = Color(0xFFD8C2B3),
            topLeft = Offset(cx - w * 0.045f, h * 0.38f),
            size = Size(w * 0.09f, h * 0.10f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawOval(
            color = Color(0xFFE3CFC0),
            topLeft = Offset(cx - w * 0.105f, h * 0.19f),
            size = Size(w * 0.21f, h * 0.23f),
        )
        // 银灰短发剪影
        val hair = Path().apply {
            moveTo(cx - w * 0.12f, h * 0.29f)
            cubicTo(cx - w * 0.13f, h * 0.14f, cx + w * 0.13f, h * 0.13f, cx + w * 0.12f, h * 0.29f)
            cubicTo(cx + w * 0.07f, h * 0.22f, cx - w * 0.06f, h * 0.22f, cx - w * 0.12f, h * 0.29f)
            close()
        }
        drawPath(
            path = hair,
            brush = Brush.linearGradient(
                listOf(Color(0xFFC5CDD8), Color(0xFF8390A3)),
                start = Offset(cx - w * 0.1f, h * 0.15f),
                end = Offset(cx + w * 0.1f, h * 0.30f),
            ),
        )
    }
}

// -------------------------------------------------------------------------------------------------
// 共享原型 UI 原子件（与正式设计系统完全对齐：分裂按钮、紧贴菜单容器、微徽章）
// -------------------------------------------------------------------------------------------------

@Composable
private fun ProtoSplitActionButton(
    primaryLabel: String,
    primaryIcon: ImageVector,
    menuExpanded: Boolean = false,
    variant: InfinityButtonVariant = InfinityButtonVariant.Primary,
    active: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val container = when {
        active -> scheme.primary.copy(alpha = if (dark) 0.20f else 0.14f)
        variant == InfinityButtonVariant.Primary -> scheme.primary
        else -> if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow
    }
    val content = when {
        active -> scheme.primary
        variant == InfinityButtonVariant.Primary -> scheme.onPrimary
        else -> scheme.onSurface
    }
    val dividerColor = when {
        active -> scheme.primary.copy(alpha = 0.36f)
        variant == InfinityButtonVariant.Primary -> scheme.onPrimary.copy(alpha = 0.26f)
        else -> scheme.outlineVariant.copy(alpha = 0.55f)
    }
    val border = when {
        active -> BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f))
        variant == InfinityButtonVariant.Primary -> null
        else -> BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.45f else 0.70f))
    }

    Surface(
        modifier = modifier.height(38.dp),
        shape = InfinityShapeTokens.Medium,
        color = container,
        border = border,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .padding(start = 12.dp, end = 10.dp)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(primaryIcon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
                Text(
                    text = primaryLabel,
                    style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = content,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(18.dp)
                    .background(dividerColor),
            )
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (menuExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** 静态展开态的高保真悬浮菜单容器（严格还原 InfinityDropdownMenu 外圆角 14dp / 内衬 6dp / 0.5dp 描边）。 */
@Composable
private fun ProtoAttachedMenuCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val container = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest
    val border = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        modifier = modifier.shadow(
            elevation = if (dark) 12.dp else 8.dp,
            shape = RoundedCornerShape(14.dp),
            ambientColor = InfinityPureBlack.copy(alpha = if (dark) 0.50f else 0.16f),
            spotColor = InfinityPureBlack.copy(alpha = if (dark) 0.50f else 0.16f),
        ),
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = BorderStroke(0.5.dp, border),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            content = content,
        )
    }
}

@Composable
private fun ProtoDropdownValueSlot(
    value: String,
    accent: Boolean = false,
    expanded: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = InfinityTypography.bodySmall,
            color = if (accent) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = if (accent) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ProtoScenePill(
    label: String,
    showExpand: Boolean = true,
    showClearView: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val bg = if (dark) InfinityObsidianDialogContainer.copy(alpha = 0.78f) else scheme.surfaceContainerLowest.copy(alpha = 0.88f)
    val ink = if (dark) InfinityPureWhite else scheme.onSurface
    val border = if (dark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        shape = InfinityShapeTokens.Capsule,
        color = bg,
        border = BorderStroke(0.75.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = if (showClearView) 6.dp else 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Landscape, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = ink,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (showExpand) {
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
            }
            if (showClearView) {
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(12.dp)
                        .background(border),
                )
                Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = ink.copy(alpha = 0.82f), modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun ProtoStoryMessageBlock(
    speaker: String?,
    body: String,
    accent: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (speaker != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .border(0.75.dp, accent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = speaker.take(1),
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                    )
                }
                Text(
                    text = speaker,
                    style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
            }
        }
        Text(
            text = body,
            style = InfinityTypography.bodyMedium.copy(lineHeight = 23.sp),
            color = scheme.onSurface.copy(alpha = if (speaker == null) 0.88f else 0.94f),
        )
    }
}

@Composable
private fun ProtoHostSceneSuggestionVeil(
    sceneTitle: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    InfinityOpticalVeilContainer(
        accent = scheme.primary,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Landscape, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
            Text(
                text = "新场景 · $sceneTitle",
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "深冷金属通道，霜雾弥漫的应急低温闸门",
            style = InfinityTypography.bodySmall,
            color = scheme.onSurface.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityStripActionButton(
                text = "绘制并换景",
                icon = Icons.Rounded.AutoAwesome,
                tone = InfinityStripActionTone.Primary,
                onClick = {},
            )
            InfinityStripActionButton(
                text = "微调",
                tone = InfinityStripActionTone.Secondary,
                onClick = {},
            )
            InfinityStripActionButton(
                text = "暂不",
                tone = InfinityStripActionTone.QuietDismiss,
                onClick = {},
            )
        }
    }
}

@Composable
private fun ProtoStageComposerIsland(
    modeLabel: String,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (dark) InfinityObsidianDialogContainer.copy(alpha = 0.88f) else scheme.surfaceContainerLowest.copy(alpha = 0.94f),
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.35f else 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = InfinityShapeTokens.Capsule,
                color = scheme.primary.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = modeLabel,
                        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = scheme.primary,
                    )
                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                }
            }
            Text(
                text = placeholder,
                style = InfinityTypography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(15.dp))
            }
        }
    }
}

// =================================================================================================
// P1. 桌面端全画幅场景立绘舞台（居中阅读雾幕 + 两侧自然透出高景深环境 + 顶部场景微标）
// =================================================================================================

@Preview(
    name = "P1 桌面端全画幅场景立绘舞台（深色）",
    showBackground = true,
    widthDp = 1080,
    heightDp = 680,
)
@Composable
fun P1_DesktopFullStageBackdropDarkPreview() {
    AtmosphereProtoTheme(dark = true, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 左侧剧场房间目录栏
            Column(
                modifier = Modifier
                    .width(236.dp)
                    .fillMaxHeight()
                    .background(scheme.surfaceContainerLowest)
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "剧场",
                        style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "新建房间",
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        onClick = {},
                    )
                }
                listOf(
                    Triple("帝国暗面：南天门的火种", "导演模式 · 火星研究静室", true),
                    Triple("雾港第七夜", "扮演模式 · 雾港老灯塔", false),
                    Triple("极寒纪元：零下四十度", "扮演模式 · 雪原列车", false),
                ).forEach { (title, meta, selected) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Medium,
                        color = if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = title,
                                style = InfinityTypography.bodyMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (selected) scheme.onSurface else scheme.onSurface.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = meta,
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(scheme.outlineVariant.copy(alpha = 0.35f)),
            )

            // 右侧主舞台：严格 clipToBounds 防止光晕越界渗入左侧栏
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clipToBounds(),
            ) {
                ProtoSceneArtworkCanvas(
                    art = MarsStudyNightPalette,
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                )
                // 居中阅读护航渐变：中间稳固暗幕保护文字，左右两侧柔和透出场景建筑与火星地平线
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.00f to scheme.background.copy(alpha = 0.24f),
                                0.18f to scheme.background.copy(alpha = 0.72f),
                                0.50f to scheme.background.copy(alpha = 0.84f),
                                0.82f to scheme.background.copy(alpha = 0.72f),
                                1.00f to scheme.background.copy(alpha = 0.24f),
                            ),
                        ),
                )
                // 顶部与底部柔和过渡
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(scheme.background.copy(alpha = 0.78f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                0.45f to scheme.background.copy(alpha = 0.62f),
                                0.80f to scheme.background.copy(alpha = 0.94f),
                                1.00f to scheme.background,
                            ),
                        ),
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    // 舞台顶栏（直接集成轻量场景切换胶囊 + 清屏赏景图标）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "帝国暗面：南天门的火种",
                                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "导演模式 · 主持人控场",
                                style = InfinityTypography.labelSmall,
                                color = scheme.primary,
                            )
                        }
                        ProtoScenePill(label = "火星研究静室 · 沙尘黄昏")
                        InfinityIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "检视器",
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            onClick = {},
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "更多",
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            onClick = {},
                        )
                    }

                    // 居中阅读列（最大 600dp，左右两侧自然留给全屏场景呼吸）
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            ProtoStoryMessageBlock(
                                speaker = null,
                                body = "穹顶外的火星沙尘正沿着拱形玻璃缓缓沉降，夕阳把静室的金属书架拉出修长的暗影。终端屏幕上的加密进度停在 98%，呼吸灯每隔三秒轻闪一下。",
                                accent = scheme.primary,
                            )
                            ProtoStoryMessageBlock(
                                speaker = "何瑞斯·梵",
                                body = "“索恩的人比预估早到了四十分钟。把冷库备用链路切至离线节点，这里留不住了。”",
                                accent = Color(0xFF7DA9F5),
                            )
                            ProtoStoryMessageBlock(
                                speaker = "凯拉斯·索恩",
                                body = "门禁终端发出一声短促的低鸣。门外脚步稳健停驻，隔着单向观察窗传来平缓的问候：“沙尘落幕前还亮着灯，梵院长是在准备远行吗？”",
                                accent = Color(0xFFE3A45B),
                            )
                            Spacer(Modifier.height(4.dp))
                            ProtoHostSceneSuggestionVeil(sceneTitle = "南天门地下冷库")
                        }
                    }

                    // 居中底部悬浮输入岛
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProtoStageComposerIsland(
                            modeLabel = "导演指令",
                            placeholder = "下达戏外导演指令或切入旁白...",
                            modifier = Modifier.widthIn(max = 600.dp),
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// P2. 手机端双层场景舞台（全屏场景立绘 + 透明底角色立绘合景 + 清屏赏景）
// =================================================================================================

@Preview(
    name = "P2 手机端双层场景与角色合景舞台（深色）",
    showBackground = true,
    widthDp = 390,
    heightDp = 820,
)
@Composable
fun P2_MobileDualLayerStageDarkPreview() {
    AtmosphereProtoTheme(dark = true, isDesktop = false) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 底层：全屏场景立绘（MarsStudyAlertPalette 应急红灯）
            ProtoSceneArtworkCanvas(
                art = MarsStudyAlertPalette,
                modifier = Modifier.fillMaxSize(),
            )
            // 前景：上部透明底角色立绘自然合景在场景前方
            ProtoTransparentPortraitSilhouette(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(370.dp),
            )
            // 顶部护航渐变
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(scheme.background.copy(alpha = 0.72f), Color.Transparent),
                        ),
                    ),
            )
            // 中下部阅读渐隐护航：320dp 往上完整展示「场景 + 透明人物」合景，往下无痕溶入深黑曜石正文区
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.30f to Color.Transparent,
                            0.44f to scheme.background.copy(alpha = 0.80f),
                            0.56f to scheme.background.copy(alpha = 0.92f),
                            1.00f to scheme.background.copy(alpha = 0.96f),
                        ),
                    ),
            )

            Column(modifier = Modifier.fillMaxSize()) {
                // 顶栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        onClick = {},
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "帝国暗面：南天门的火种",
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "火星研究静室 · 应急红灯",
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurface.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinityIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "检视器",
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        onClick = {},
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "更多",
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        onClick = {},
                    )
                }

                // 场景+人物合景展示呼吸区
                Spacer(Modifier.height(216.dp))

                // 轻声合景铭牌行：左侧当前前景角色名签，右侧场景切景/清屏赏景微胶囊
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = InfinityShapeTokens.Capsule,
                        color = InfinityObsidianDialogContainer.copy(alpha = 0.78f),
                        border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.14f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF7DA9F5)),
                            )
                            Text(
                                text = "何瑞斯·梵 · 警惕",
                                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = InfinityPureWhite,
                            )
                        }
                    }
                    ProtoScenePill(label = "应急红灯", showExpand = true, showClearView = true)
                }

                Spacer(Modifier.height(14.dp))

                // 故事时间线 + 新场景绘制并换景建议条
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ProtoStoryMessageBlock(
                        speaker = "何瑞斯·梵",
                        body = "警报灯把整间静室染成暗红。他反手扣上加密匣卡扣，目光落向通风井下方的冷库密道：“走这边，趁断电重启前的三十秒。”",
                        accent = Color(0xFF7DA9F5),
                    )
                    ProtoHostSceneSuggestionVeil(sceneTitle = "南天门地下冷库")
                }

                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    ProtoStageComposerIsland(
                        modeLabel = "行动",
                        placeholder = "输入你的行动或台词...",
                    )
                }
            }
        }
    }
}

// =================================================================================================
// P3. 浅色绘制舞台插画弹层（直接对照用户截图升级：新建剧场助手画室 + 手风琴分组选已有会话 + 替换场景开关）
// =================================================================================================

@Preview(
    name = "P3 绘制舞台插画弹层（浅色 · 卡内原地手风琴选会话与换景开关）",
    showBackground = true,
    widthDp = 390,
    heightDp = 990,
)
@Composable
fun P3_GenerateMediaAccordionLightPreview() {
    AtmosphereProtoTheme(dark = false, isDesktop = false) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack.copy(alpha = 0.42f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = scheme.surfaceContainerLowest,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 顶部拖拽柄 + 标题
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(scheme.outlineVariant.copy(alpha = 0.65f)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "绘制舞台插画",
                            style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            onClick = {},
                        )
                    }

                    // 未绑定画室快捷卡：左键一键新建「剧场助手」画室，右键卡内原地手风琴展开（不压盖表单、支持滚动）
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "绑定画室会话",
                                    style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityButton(
                                    text = "新建剧场画室",
                                    icon = Icons.Rounded.Add,
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Standard,
                                    modifier = Modifier.weight(1f),
                                    onClick = {},
                                )
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    shape = InfinityShapeTokens.Capsule,
                                    color = scheme.primary.copy(alpha = 0.14f),
                                    border = BorderStroke(1.2.dp, scheme.primary),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = "选择已有会话",
                                            style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = scheme.primary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandLess,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            // 原地内联展开的手风琴分组选择器（无浮空遮挡、清晰区隔分组头与选中会话行）
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = scheme.surfaceContainerLowest,
                                border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    // 分组 1：剧场助手（2 条，完整对应）
                                    ProtoAccordionAgentGroupHeader(
                                        name = "剧场助手",
                                        count = 2,
                                        icon = Icons.Rounded.Theaters,
                                        accent = scheme.primary,
                                        expanded = true,
                                    )
                                    ProtoAccordionSessionRow("剧场画室 · 帝国暗面", selected = true)
                                    ProtoAccordionSessionRow("剧场助手 · 资产工坊", selected = false)

                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                                    )

                                    // 分组 2：通用助手（2 条，计数与条目严格一致）
                                    ProtoAccordionAgentGroupHeader(
                                        name = "通用助手",
                                        count = 2,
                                        icon = Icons.Rounded.SmartToy,
                                        accent = Color(0xFF4F6EF7),
                                        expanded = true,
                                    )
                                    ProtoAccordionSessionRow("你好", selected = false)
                                    ProtoAccordionSessionRow("雾港第七夜跑团搭建", selected = false)

                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                                    )

                                    // 分组 3：Coding Expert（折叠态）
                                    ProtoAccordionAgentGroupHeader(
                                        name = "Coding Expert",
                                        count = 4,
                                        icon = Icons.Rounded.Terminal,
                                        accent = Color(0xFF2F855A),
                                        expanded = false,
                                    )

                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                                    )

                                    InfinityMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("用其他智能体新建", maxLines = 1, softWrap = false) },
                                        onClick = {},
                                    )
                                }
                            }
                        }
                    }

                    // 插画 / 视频两段切换（完全无遮挡可见）
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("image", "插画"),
                            InfinitySegment("video", "视频"),
                        ),
                        selected = "image",
                        onSelect = {},
                        fillWidth = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 画面意图
                    InfinityTextField(
                        value = "",
                        onValueChange = {},
                        label = { Text("画面意图") },
                        placeholder = { Text("留空将按本回合剧情自动提炼") },
                        maxLines = 2,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 参考资产横向条（全部完整可见）
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "参考资产",
                            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                Triple("火星研究静室", "场景主图", true),
                                Triple("何瑞斯·梵", "角色立绘", false),
                                Triple("凯拉斯·索恩", "角色立绘", false),
                            ).forEach { (title, kindLabel, selected) ->
                                Surface(
                                    modifier = Modifier.widthIn(min = 108.dp),
                                    shape = InfinityShapeTokens.Medium,
                                    color = if (selected) scheme.primary.copy(alpha = 0.10f) else scheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        if (selected) 1.dp else 0.6.dp,
                                        if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (kindLabel.contains("场景")) Icons.Rounded.Landscape else Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Column {
                                            Text(
                                                text = title,
                                                style = InfinityTypography.labelMedium,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Text(
                                                text = kindLabel,
                                                style = InfinityTypography.labelSmall,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 换景开关 + 画幅比例（同一分组卡，零遮挡）
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        InfinitySettingsItem(
                            title = "生成后替换场景立绘",
                            subtitle = null,
                            icon = Icons.Rounded.Landscape,
                            trailingContent = {
                                InfinitySwitch(checked = true, onCheckedChange = {})
                            },
                            onClick = {},
                        )
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            title = "画幅比例",
                            subtitle = null,
                            icon = Icons.Rounded.Image,
                            trailingContent = { ProtoDropdownValueSlot("16:9") },
                            onClick = {},
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(top = 2.dp),
                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    InfinityButton(
                        text = "派发给画室绘制",
                        icon = Icons.Rounded.AutoAwesome,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoAccordionAgentGroupHeader(
    name: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    expanded: Boolean,
    badge: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        }
        Text(
            text = name,
            style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badge != null) {
            Surface(
                shape = InfinityShapeTokens.XSmall,
                color = accent.copy(alpha = 0.14f),
            ) {
                Text(
                    text = badge,
                    style = InfinityTypography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        Text(
            text = "$count",
            style = InfinityTypography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ProtoAccordionSessionRow(
    title: String,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) scheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .padding(start = 34.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = InfinityTypography.bodySmall.copy(fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
            color = if (selected) scheme.primary else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
        }
    }
}

// =================================================================================================
// P4. 手机端角色「灵魂档案」编辑页（分裂按钮微调菜单 + 外貌/语风结构化字段 + 折叠高阶设定）
// =================================================================================================

@Composable
private fun ProtoCharacterSoulEditorPage(
    menuExpanded: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Box(
        modifier = modifier
            .background(scheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Standard,
                    onClick = {},
                )
                Text(
                    text = "编辑角色",
                    style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "保存",
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    onClick = {},
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 立绘与头像卡（右半配分裂按钮 [微调意见 | ▾]）
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(126.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(scheme.surfaceContainer)
                                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.50f), RoundedCornerShape(12.dp)),
                            ) {
                                ProtoSceneArtworkCanvas(art = MarsStudyNightPalette, modifier = Modifier.fillMaxSize())
                                ProtoTransparentPortraitSilhouette(modifier = Modifier.fillMaxSize())
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF7DA9F5).copy(alpha = 0.20f))
                                            .border(1.dp, Color(0xFF7DA9F5).copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "何",
                                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color(0xFF7DA9F5),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "主立绘与头像",
                                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                        )
                                        Text(
                                            text = "剧场助手 · 资产工坊",
                                            style = InfinityTypography.labelSmall,
                                            color = scheme.primary,
                                        )
                                    }
                                }
                                ProtoSplitActionButton(
                                    primaryLabel = "微调意见",
                                    primaryIcon = Icons.Rounded.AutoAwesome,
                                    menuExpanded = menuExpanded,
                                )
                            }
                        }

                        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.28f))

                        // 表情差分槽位条 + 一键智能体补全
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "表情立绘",
                                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = "智能体补全",
                                icon = Icons.Rounded.AutoAwesome,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                onClick = {},
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("开心" to true, "愤怒" to true, "警惕" to false, "失落" to false).forEach { (mood, filled) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    shape = InfinityShapeTokens.Small,
                                    color = if (filled) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainer,
                                    border = BorderStroke(
                                        0.6.dp,
                                        if (filled) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.35f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (filled) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = if (filled) scheme.primary else scheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = mood,
                                            style = InfinityTypography.labelSmall,
                                            color = if (filled) scheme.primary else scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 核心结构化灵魂档案字段
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityTextField(
                        value = "何瑞斯·梵",
                        onValueChange = {},
                        label = { Text("角色名称") },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityTextField(
                        value = "火星研究院院长",
                        onValueChange = {},
                        label = { Text("身份定位") },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                InfinityTextField(
                    value = "银灰短发、左眉淡疤、深灰高领军用风衣，右胸别铜质观测徽章。",
                    onValueChange = {},
                    label = { Text("外貌形象") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                InfinityTextField(
                    value = "理性克制、锋芒内敛。核心动机：保全火种计划数据；弱点：习惯独自扛责。",
                    onValueChange = {},
                    label = { Text("性格与内核") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                InfinityTextField(
                    value = "短句收尾、少形容词，习惯以平静反问压迫对手；不煽情、不说教。",
                    onValueChange = {},
                    label = { Text("语言风格与口癖") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                InfinityTextField(
                    value = "「你算过推迟三小时的代价吗？把终端给我。」",
                    onValueChange = {},
                    label = { Text("对话示例") },
                    minLines = 1,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                InfinityTextField(
                    value = "前帝国工程院首席，六年前自请调任火星分部，暗中主持南天门协议备份。",
                    onValueChange = {},
                    label = { Text("背景履历") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 角色秘密（琥珀锁标 + 真实可编辑输入域）
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = domain.warning.copy(alpha = 0.08f),
                    border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                            Text(
                                text = "角色秘密",
                                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = domain.warning,
                            )
                        }
                        InfinityTextField(
                            value = "已将最终密钥拆分为三段，其中一段藏在索恩随身译码器旧固件中。",
                            onValueChange = {},
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 折叠高阶设定分组
                BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                    InfinitySettingsItem(
                        title = "高阶设定",
                        subtitle = "习惯动作 · 底线原则 · 开场白 · 高级指令",
                        icon = Icons.Rounded.Tune,
                        trailingContent = {
                            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        },
                        onClick = {},
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        if (menuExpanded) {
            // 紧贴分裂按钮 [微调意见 | ⌃] 正下方的 3 项差异化次级动作菜单（4dp 贴合）
            ProtoAttachedMenuCard(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 188.dp, start = 130.dp)
                    .width(196.dp),
            ) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp)) },
                    text = { Text("跳转画室会话", maxLines = 1, softWrap = false) },
                    onClick = {},
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp)) },
                    text = { Text("重新绘制主立绘", maxLines = 1, softWrap = false) },
                    onClick = {},
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp)) },
                    text = { Text("本地替换立绘", maxLines = 1, softWrap = false) },
                    onClick = {},
                )
            }
        }
    }
}

@Preview(
    name = "P4 手机端角色灵魂档案与分裂微调按钮（常态 + 展开双态对照）",
    showBackground = true,
    widthDp = 820,
    heightDp = 1150,
)
@Composable
fun P4_CharacterSoulEditorMobileDarkPreview() {
    AtmosphereProtoTheme(dark = true, isDesktop = false) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surfaceContainerLowest)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoCharacterSoulEditorPage(
                menuExpanded = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
            )
            ProtoCharacterSoulEditorPage(
                menuExpanded = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
            )
        }
    }
}

// =================================================================================================
// P5. 桌面端双栏场景资产编辑页（分裂按钮触发原地单行微调意见条 + 多视角延展）
// =================================================================================================

@Preview(
    name = "P5 桌面端场景资产编辑与原地微调流（深色）",
    showBackground = true,
    widthDp = 1080,
    heightDp = 720,
)
@Composable
fun P5_DesktopSceneEditorSplitRefineDarkPreview() {
    AtmosphereProtoTheme(dark = true, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 左侧剧场场景资产列表栏
            Column(
                modifier = Modifier
                    .width(280.dp)
                    .fillMaxHeight()
                    .background(scheme.surfaceContainerLowest)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "场景库",
                        style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "新建场景",
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        onClick = {},
                    )
                }
                listOf(
                    Triple("火星研究静室", "2 个视角 · 帝国暗面", MarsStudyNightPalette),
                    Triple("南天门地下冷库", "1 个视角 · 帝国暗面", ColdVaultPalette),
                    Triple("雾港老灯塔", "3 个视角 · 雾港世界书", FogLighthousePalette),
                ).forEachIndexed { idx, (title, sub, thumbArt) ->
                    val selected = idx == 0
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Medium,
                        color = if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 34.dp)
                                    .clip(InfinityShapeTokens.XSmall),
                            ) {
                                ProtoSceneArtworkCanvas(
                                    art = thumbArt,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = InfinityTypography.bodyMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = sub,
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                // 底部当前公共资产画室入口条
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.40f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Theaters, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "剧场助手 · 资产工坊",
                                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "默认资产画室",
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(scheme.outlineVariant.copy(alpha = 0.35f)),
            )

            // 右侧居中场景编辑页（max 640dp）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 660.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "编辑场景",
                            style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "删除场景",
                            variant = InfinityIconButtonVariant.DestructiveSurface,
                            size = InfinityIconButtonSize.Compact,
                            onClick = {},
                        )
                        InfinityButton(
                            text = "保存",
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                            onClick = {},
                        )
                    }

                    // 16:9 场景主图卡 + 顶部操作栏分裂按钮 + 原地轻展开单行微调意见条（零重型弹窗）
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(196.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                ProtoSceneArtworkCanvas(art = MarsStudyNightPalette, modifier = Modifier.fillMaxSize())
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ProtoSplitActionButton(
                                        primaryLabel = "微调中",
                                        primaryIcon = Icons.Rounded.AutoAwesome,
                                        menuExpanded = false,
                                        active = true,
                                    )
                                }
                            }

                            // 点击分裂按钮主操作后原地展开的单行微调输入条（圆底收起键严丝合缝齐右缘）
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityTextField(
                                    value = "窗外沙尘再浓一点，室内偏冷青调、保留桌面暖光",
                                    onValueChange = {},
                                    singleLine = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityButton(
                                    text = "转送画室",
                                    icon = Icons.AutoMirrored.Rounded.Send,
                                    variant = InfinityButtonVariant.Primary,
                                    size = InfinityButtonSize.Compact,
                                    onClick = {},
                                )
                                InfinityIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "收起微调",
                                    variant = InfinityIconButtonVariant.Surface,
                                    size = InfinityIconButtonSize.Compact,
                                    onClick = {},
                                )
                            }

                            // 多视角时段槽位（4 槽等宽均衡，文字留足底部呼吸间距）
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf("主视角 · 黄昏" to MarsStudyNightPalette, "应急红灯" to MarsStudyAlertPalette).forEachIndexed { idx, (label, pal) ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(82.dp),
                                        shape = InfinityShapeTokens.Small,
                                        color = scheme.surfaceContainer,
                                        border = BorderStroke(
                                            if (idx == 0) 1.dp else 0.6.dp,
                                            if (idx == 0) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f),
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 7.dp),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .clip(InfinityShapeTokens.XSmall),
                                            ) {
                                                ProtoSceneArtworkCanvas(art = pal, modifier = Modifier.fillMaxSize())
                                            }
                                            Text(
                                                text = label,
                                                style = InfinityTypography.labelSmall,
                                                color = if (idx == 0) scheme.primary else scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(82.dp),
                                    shape = InfinityShapeTokens.Small,
                                    color = scheme.primary.copy(alpha = 0.08f),
                                    border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.30f)),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "智能体延展",
                                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.primary,
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(82.dp),
                                    shape = InfinityShapeTokens.Small,
                                    color = scheme.surfaceContainer,
                                    border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "本地导入",
                                            style = InfinityTypography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 场景文本设定字段
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityTextField(
                            value = "火星研究静室",
                            onValueChange = {},
                            label = { Text("场景名称") },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityTextField(
                            value = "冷峻科幻 · 沙尘黄昏 · 低噪静谧",
                            onValueChange = {},
                            label = { Text("氛围标签") },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.weight(1.2f),
                        )
                    }
                    InfinityTextField(
                        value = "穹顶落地窗面朝赤红沙原，室内陈列全息终端与金属档案柜，可直通地下冷库密道。",
                        onValueChange = {},
                        label = { Text("环境描写") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        InfinitySettingsItem(
                            title = "关联世界书",
                            subtitle = null,
                            icon = Icons.Rounded.AutoStories,
                            trailingContent = { ProtoDropdownValueSlot("帝国暗面") },
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// P6. 手机端剧场舞台呈现设置（场景立绘三档可切换 + 遮罩浓度 + 实底同屏策略，零冗余说明）
// =================================================================================================

@Composable
private fun ProtoTheaterBackdropSettingsPage(
    menuExpanded: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .background(scheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Standard,
                    onClick = {},
                )
                Text(
                    text = "房间设置",
                    style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
            }

            // 分组 1：舞台呈现（4 行严格等高，图标语义互不重复）
            Text(
                text = "舞台呈现",
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.primary,
            )
            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                InfinitySettingsItem(
                    title = "角色立绘",
                    subtitle = null,
                    icon = Icons.Rounded.Portrait,
                    trailingContent = { ProtoDropdownValueSlot("融景立绘") },
                    onClick = {},
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = "场景立绘",
                    subtitle = null,
                    icon = Icons.Rounded.Landscape,
                    trailingContent = {
                        ProtoDropdownValueSlot(
                            value = "全屏沉浸",
                            accent = menuExpanded,
                            expanded = menuExpanded,
                        )
                    },
                    onClick = {},
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = "场景遮罩浓度",
                    subtitle = null,
                    icon = Icons.Rounded.Contrast,
                    trailingContent = { ProtoDropdownValueSlot("平衡") },
                    onClick = {},
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = "实底立绘同屏",
                    subtitle = null,
                    icon = Icons.Rounded.Layers,
                    trailingContent = { ProtoDropdownValueSlot("场景优先") },
                    onClick = {},
                )
            }

            // 分组 2：视觉画室（全部统一单行标题 + 右侧当前值，严格等高）
            Spacer(Modifier.height(6.dp))
            Text(
                text = "视觉画室",
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.primary,
            )
            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                InfinitySettingsItem(
                    title = "当前画室",
                    subtitle = null,
                    icon = Icons.Rounded.Palette,
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "剧场画室 · 帝国暗面",
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = {},
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = "默认画幅比例",
                    subtitle = null,
                    icon = Icons.Rounded.Image,
                    trailingContent = { ProtoDropdownValueSlot("16:9") },
                    onClick = {},
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = "画风锚点",
                    subtitle = null,
                    icon = Icons.Rounded.Brush,
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "写实科幻电影感",
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = {},
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = "触发模式",
                    subtitle = null,
                    icon = Icons.Rounded.Tune,
                    trailingContent = { ProtoDropdownValueSlot("主持人建议") },
                    onClick = {},
                )
            }
        }

        if (menuExpanded) {
            // 紧贴「场景立绘」行尾展开的三项下拉选单（零脱节空隙、禁用语义使用 HideImage）
            ProtoAttachedMenuCard(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 194.dp, end = 16.dp)
                    .width(184.dp),
            ) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(17.dp)) },
                    text = { Text("全屏沉浸", maxLines = 1, softWrap = false) },
                    selected = true,
                    onClick = {},
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Landscape, contentDescription = null, modifier = Modifier.size(17.dp)) },
                    text = { Text("顶部氛围", maxLines = 1, softWrap = false) },
                    selected = false,
                    onClick = {},
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.HideImage, contentDescription = null, modifier = Modifier.size(17.dp)) },
                    text = { Text("关闭", maxLines = 1, softWrap = false) },
                    selected = false,
                    onClick = {},
                )
            }
        }
    }
}

@Preview(
    name = "P6 手机端舞台呈现与视觉画室设置（常态 + 下拉展开双态对照）",
    showBackground = true,
    widthDp = 820,
    heightDp = 680,
)
@Composable
fun P6_TheaterBackdropSettingsMobileDarkPreview() {
    AtmosphereProtoTheme(dark = true, isDesktop = false) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surfaceContainerLowest)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoTheaterBackdropSettingsPage(
                menuExpanded = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
            )
            ProtoTheaterBackdropSettingsPage(
                menuExpanded = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
            )
        }
    }
}

// =================================================================================================
// P7. 删除房间可选保留画室确认弹窗 + 对话首页「剧场助手」按需显隐双态对照
// =================================================================================================

@Preview(
    name = "P7 删除房间保留画室弹窗与剧场助手按需显隐（深色）",
    showBackground = true,
    widthDp = 1040,
    heightDp = 580,
)
@Composable
fun P7_DeleteRoomAndTheaterAssistantLifecyclePreview() {
    AtmosphereProtoTheme(dark = true, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左半：删除剧场房间确认对话框（内嵌「同时删除绑定的画室会话」可选开关，默认关）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(InfinityPureBlack.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = InfinityObsidianDialogContainer,
                    border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.12f)),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(scheme.error.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = scheme.error, modifier = Modifier.size(22.dp))
                        }
                        Text(
                            text = "删除剧场房间",
                            style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "确定删除「帝国暗面：南天门的火种」及其剧情记录？此操作不可撤销。",
                            style = InfinityTypography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        // 可选联动开关（默认关闭：保留画室会话方便同世界书重开复用资产）
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = InfinityShapeTokens.Medium,
                            color = scheme.surfaceContainerLow,
                            border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "同时删除绑定的画室会话",
                                        style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "关闭时保留画室与资产",
                                        style = InfinityTypography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                InfinitySwitch(checked = false, onCheckedChange = {})
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InfinityButton(
                                text = "取消",
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Standard,
                                modifier = Modifier.weight(1f),
                                onClick = {},
                            )
                            InfinityButton(
                                text = "删除房间",
                                variant = InfinityButtonVariant.Destructive,
                                size = InfinityButtonSize.Standard,
                                modifier = Modifier.weight(1f),
                                onClick = {},
                            )
                        }
                    }
                }
            }

            // 右半：对话目录「剧场助手」按需显隐双态对照（严格相同目录基线，零底部空洞）
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                // 状态 A：已激活（存在画室会话）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "对话目录 · 存在画室会话时自动激活",
                        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLowest,
                        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.40f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ProtoAccordionAgentGroupHeader(
                                name = "剧场助手",
                                count = 2,
                                icon = Icons.Rounded.Theaters,
                                accent = scheme.primary,
                                expanded = true,
                                badge = "内置",
                            )
                            ProtoAccordionSessionRow("剧场画室 · 帝国暗面", selected = true)
                            ProtoAccordionSessionRow("剧场助手 · 资产工坊", selected = false)

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = scheme.outlineVariant.copy(alpha = 0.30f),
                            )
                            ProtoAccordionAgentGroupHeader("通用助手", 2, Icons.Rounded.SmartToy, Color(0xFF4F6EF7), expanded = false)
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = scheme.outlineVariant.copy(alpha = 0.30f),
                            )
                            ProtoAccordionAgentGroupHeader("Coding Expert", 4, Icons.Rounded.Terminal, Color(0xFF2F855A), expanded = false)
                        }
                    }
                }

                // 状态 B：会话清空后自动隐藏（相同基线目录，仅隐藏剧场助手并保留配置）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "对话目录 · 画室会话清空后自动隐藏（保留配置）",
                        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = domain.signalOn,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLowest,
                        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.40f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ProtoAccordionAgentGroupHeader("通用助手", 2, Icons.Rounded.SmartToy, Color(0xFF4F6EF7), expanded = true)
                            ProtoAccordionSessionRow("你好", selected = false)
                            ProtoAccordionSessionRow("雾港第七夜跑团搭建", selected = false)
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = scheme.outlineVariant.copy(alpha = 0.30f),
                            )
                            ProtoAccordionAgentGroupHeader("Coding Expert", 4, Icons.Rounded.Terminal, Color(0xFF2F855A), expanded = false)
                        }
                    }
                }
            }
        }
    }
}
