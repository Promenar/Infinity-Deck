package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.promenar.infinity.ui.common.InfinityChoiceOptionCard
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 独立录音 App 批次 1 · P0 四组高保真视觉原型（隔离无状态 Compose Preview，不改生产代码）。
 * 全部产品名称收口于单源常量 [VOICE_BRAND_NAME]，严格遵循 `DESIGN_SYSTEM.md` v1.7 宪法红线。
 */
private const val VOICE_BRAND_NAME = "Infinity Voice"

private val DesktopSidebarWidth = 296.dp
private val DesktopTitleBarHeight = 44.dp

@Composable
private fun VoicePrototypeTheme(
    darkTheme: Boolean,
    isDesktop: Boolean = false,
    content: @Composable () -> Unit,
) {
    val prefs = if (darkTheme) {
        InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)
    } else {
        InfinityThemePreferences(mode = InfinityThemeMode.LIGHT, pureBlack = false)
    }
    InfinityTheme(darkTheme = darkTheme, preferences = prefs) {
        if (isDesktop) {
            CompositionLocalProvider(
                LocalPlatformCapabilities provides PlatformCapabilities(
                    isDesktop = true,
                    supportsNativeMacWindowChrome = true,
                ),
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

/** 单源品牌光学声波标志：纯矢量绘制，零 Emoji、零外部位图依赖。 */
@Composable
private fun VoiceBrandGlyph(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val container = if (dark) scheme.surfaceContainerHigh else scheme.primaryContainer.copy(alpha = 0.72f)
    val borderColor = if (dark) scheme.primary.copy(alpha = 0.28f) else scheme.primary.copy(alpha = 0.20f)
    val accent = scheme.primary
    val secondaryAccent = scheme.onPrimaryContainer

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = container,
        border = BorderStroke(0.75.dp, borderColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.2f)) {
            val heights = listOf(0.36f, 0.72f, 1.0f, 0.62f, 0.34f)
            val count = heights.size
            val barWidth = (this.size.width / (count * 2f - 1f)).coerceAtLeast(2.dp.toPx())
            val gap = barWidth
            val totalW = count * barWidth + (count - 1) * gap
            val startX = (this.size.width - totalW) / 2f
            val centerY = this.size.height / 2f
            heights.forEachIndexed { idx, ratio ->
                val barH = this.size.height * ratio
                val x = startX + idx * (barWidth + gap) + barWidth / 2f
                drawLine(
                    color = if (idx == 2) accent else secondaryAccent.copy(alpha = if (dark) 0.78f else 0.70f),
                    start = Offset(x, centerY - barH / 2f),
                    end = Offset(x, centerY + barH / 2f),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** macOS 融合标题栏示意：使用领域信号灯语义色（零硬编码颜色），避让左上角红绿灯热区。 */
@Composable
private fun VoiceDesktopTitleBar(
    title: String,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(modifier = Modifier.fillMaxWidth().background(scheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DesktopTitleBarHeight)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(domain.signalDown.copy(alpha = 0.88f)))
                Box(Modifier.size(12.dp).clip(CircleShape).background(domain.signalPending.copy(alpha = 0.88f)))
                Box(Modifier.size(12.dp).clip(CircleShape).background(domain.signalOn.copy(alpha = 0.88f)))
            }
            if (leadingContent != null) {
                Spacer(Modifier.width(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    leadingContent()
                }
            }
            Box(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingContent != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    trailingContent()
                }
            } else {
                Spacer(Modifier.width(52.dp))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun VoiceStepPill(stepText: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Capsule,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Text(
            text = stepText,
            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun VoiceStatusBadge(
    label: String,
    tone: VoiceStatusTone,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val bg: Color
    val fg: Color
    when (tone) {
        VoiceStatusTone.READY -> {
            bg = domain.successContainer.copy(alpha = 0.55f)
            fg = domain.success
        }
        VoiceStatusTone.ACTIVE -> {
            bg = scheme.primaryContainer.copy(alpha = 0.65f)
            fg = scheme.primary
        }
        VoiceStatusTone.NEUTRAL -> {
            bg = scheme.surfaceContainerHighest.copy(alpha = 0.72f)
            fg = scheme.onSurfaceVariant
        }
    }
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Small,
        color = bg,
    ) {
        Text(
            text = label,
            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

private enum class VoiceStatusTone { READY, ACTIVE, NEUTRAL }

// =====================================================================
// P0-1 · 零门槛首次引导（手机 Step 1 / Step 2 + macOS 居中引导卡）
// =====================================================================

@Composable
private fun VoiceOnboardingStep1Cards() {
    val scheme = MaterialTheme.colorScheme
    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
        // 卡片 1：麦克风权限授权行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(InfinityShapeTokens.Medium)
                    .background(scheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "麦克风权限",
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "用于本地录音与实时转写",
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            InfinityButton(
                text = "允许",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
            )
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
        )

        // 卡片 2：基础离线语音包下载进度态（强制 tnum）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(InfinityShapeTokens.Medium)
                        .background(scheme.primaryContainer.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "基础离线语音包",
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                        InfinityMetaLine(
                            segments = listOf("64%", "85.4 / 133.9 MB"),
                            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                InfinityIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDescription = "暂停下载",
                    onClick = {},
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Compact,
                )
            }
            InfinityLinearProgressIndicator(
                progress = { 0.64f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OnboardingStep1MobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                VoiceStepPill("1 / 2")
            }

            Spacer(Modifier.height(20.dp))

            VoiceBrandGlyph(size = 56.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = VOICE_BRAND_NAME,
                style = InfinityTypography.headlineLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "离线实时转写，跨端自动整理",
                style = InfinityTypography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(28.dp))

            VoiceOnboardingStep1Cards()

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = "下载完成后继续",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityButton(
                    text = "先仅录音，稍后下载",
                    onClick = {},
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun OnboardingStep2MobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                )
                VoiceStepPill("2 / 2")
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "可选智能整理",
                style = InfinityTypography.headlineLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "随时可在设置中调整，不阻断录音",
                style = InfinityTypography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(24.dp))

            // 3 张严格等高单选卡：复用官方 InfinityChoiceOptionCard 原语
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityChoiceOptionCard(
                    selected = true,
                    title = "纯离线转写",
                    subtitle = "仅生成逐字稿，零流量即刻开录",
                    icon = Icons.Rounded.GraphicEq,
                    onClick = {},
                )
                InfinityChoiceOptionCard(
                    selected = false,
                    title = "离线智能整理",
                    subtitle = "下载本机整理模型，断网可摘要",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {},
                )
                InfinityChoiceOptionCard(
                    selected = false,
                    title = "连接云端 AI",
                    subtitle = "填写自有密钥，生成深度会议纪要",
                    icon = Icons.Rounded.Cloud,
                    onClick = {},
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = "跳过，立即开始录音",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.Mic,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityButton(
                    text = "前往配置云端 AI",
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun OnboardingDesktopCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        Column(modifier = Modifier.fillMaxSize().background(scheme.background)) {
            VoiceDesktopTitleBar(title = VOICE_BRAND_NAME)
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            VoiceBrandGlyph(size = 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = VOICE_BRAND_NAME,
                                    style = InfinityTypography.headlineMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "离线实时转写，跨端自动整理",
                                    style = InfinityTypography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            VoiceStepPill("1 / 2")
                        }

                        VoiceOnboardingStep1Cards()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InfinityButton(
                                text = "先仅录音，稍后下载",
                                onClick = {},
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Standard,
                            )
                            Spacer(Modifier.weight(1f))
                            InfinityButton(
                                text = "继续",
                                onClick = {},
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Standard,
                                enabled = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// P0-2 · 主舞台（移动端列表/原地搜索 + macOS 两栏 Master-Detail/空态）
// =====================================================================

private data class VoiceHistorySample(
    val title: String,
    val meta: List<String>,
    val statusLabel: String,
    val statusTone: VoiceStatusTone,
    val selected: Boolean = false,
)

@Composable
private fun VoiceFilterChipRow(
    chips: List<String>,
    selectedIndex: Int,
    horizontalPadding: Dp = InfinitySpacing.ScreenHorizontal,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEachIndexed { idx, label ->
            InfinityFilterChip(
                selected = idx == selectedIndex,
                onClick = {},
                modifier = Modifier.focusProperties { canFocus = false },
                showSelectedCheck = false,
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

/** 严格等高历史录音行：双行锁定单行 T2 渐隐，避免窄屏或 1.3× 大字号时高度参差或裁切。 */
@Composable
private fun VoiceHistoryListRow(
    item: VoiceHistorySample,
    compactDesktop: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val rowBg = if (item.selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (compactDesktop) {
                    Modifier
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                } else {
                    Modifier
                        .heightIn(min = 68.dp)
                        .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = item.title,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = item.meta,
                    style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        VoiceStatusBadge(
            label = item.statusLabel,
            tone = item.statusTone,
        )
    }
}

@Composable
private fun VoiceActiveHeroCard(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = scheme.primary
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                clipRect(left = size.width * 0.54f) {
                    val center = Offset(size.width * 0.84f, size.height * 0.55f)
                    rotate(-32f, center) {
                        repeat(12) { index ->
                            val w = (28 + index * 11).dp.toPx()
                            val h = w * 0.64f
                            drawOval(
                                color = accent.copy(alpha = (0.28f - index * 0.018f).coerceAtLeast(0.05f)),
                                topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                                size = Size(w, h),
                                style = Stroke(0.8.dp.toPx()),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(domain.signalDown))
                    Text(
                        text = "正在录音",
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "08:42",
                        style = InfinityTypography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.weight(1f))
                    VoiceMiniLiveBars()
                }
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth(0.82f)) {
                    Text(
                        text = "Q4 架构与端侧推理评审",
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = "返回录音",
                        onClick = {},
                        modifier = Modifier.focusProperties { canFocus = false },
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Mic,
                    )
                    InfinityButton(
                        text = "暂停",
                        onClick = {},
                        modifier = Modifier.focusProperties { canFocus = false },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Pause,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceMiniLiveBars() {
    val primary = MaterialTheme.colorScheme.primary
    val heights = listOf(0.35f, 0.80f, 0.55f, 1.0f, 0.45f, 0.72f, 0.30f)
    Canvas(modifier = Modifier.width(42.dp).height(18.dp)) {
        val barW = 2.6.dp.toPx()
        val gap = (size.width - heights.size * barW) / (heights.size - 1).coerceAtLeast(1)
        val midY = size.height / 2f
        heights.forEachIndexed { idx, ratio ->
            val h = size.height * ratio
            val x = idx * (barW + gap) + barW / 2f
            drawLine(
                color = primary.copy(alpha = 0.85f),
                start = Offset(x, midY - h / 2f),
                end = Offset(x, midY + h / 2f),
                strokeWidth = barW,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MainStageMobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        MainStageMobileBody()
    }
}

@Composable
private fun MainStageMobileBody() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 64dp 顶栏：无返回箭头、无底栏，右侧 3 枚 Ghost 图标（总宽 <= 128dp）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = InfinitySpacing.ScreenHorizontal, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VoiceBrandGlyph(size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = VOICE_BRAND_NAME,
                    style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "搜索录音",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.UploadFile,
                    contentDescription = "导入音视频",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                )
                Box {
                    InfinityIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "设置",
                        onClick = {},
                        modifier = Modifier.focusProperties { canFocus = false },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(domain.signalOn),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                VoiceActiveHeroCard(
                    modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal),
                )

                Spacer(Modifier.height(14.dp))

                VoiceFilterChipRow(
                    chips = listOf("全部", "已整理", "待转写", "多说话人", "导入文件"),
                    selectedIndex = 0,
                )

                Spacer(Modifier.height(16.dp))

                ProvideUniformRowHeight(twoLine = true) {
                    InfinitySettingsSection(
                        title = "今天",
                        headerStartPadding = InfinitySpacing.ScreenHorizontal,
                        bottomSpacing = 18.dp,
                    ) {
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "Q4 架构与端侧推理评审",
                                meta = listOf("14:20", "32:15", "3 位说话人"),
                                statusLabel = "已整理",
                                statusTone = VoiceStatusTone.READY,
                            ),
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = scheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                        )
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "客户访谈：移动端离线需求",
                                meta = listOf("10:05", "18:40", "2 位说话人"),
                                statusLabel = "待整理",
                                statusTone = VoiceStatusTone.NEUTRAL,
                            ),
                        )
                    }

                    InfinitySettingsSection(
                        title = "昨天",
                        headerStartPadding = InfinitySpacing.ScreenHorizontal,
                        bottomSpacing = 20.dp,
                    ) {
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "产品周会纪要",
                                meta = listOf("16:30", "45:12", "4 位说话人"),
                                statusLabel = "已整理",
                                statusTone = VoiceStatusTone.READY,
                            ),
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = scheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                        )
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "设计系统评审录屏.m4a",
                                meta = listOf("09:15", "24:08", "导入"),
                                statusLabel = "已整理",
                                statusTone = VoiceStatusTone.READY,
                            ),
                        )
                    }
                }
            }
        }
}

@Composable
private fun MainStageSearchMobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 与默认顶栏完全等高（64dp，+0px 零撑高），左右严格对齐 16dp 基准线
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                InfinitySearchBar(
                    value = "架构评审",
                    onValueChange = {},
                    placeholder = "搜索标题、转写或整理稿",
                    borderless = true,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "取消",
                    onClick = {},
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                )
            }

            VoiceFilterChipRow(
                chips = listOf("全部", "已整理", "待转写", "多说话人", "导入文件"),
                selectedIndex = 0,
            )

            Spacer(Modifier.height(16.dp))

            ProvideUniformRowHeight(twoLine = true) {
                InfinitySettingsSection(
                    title = "匹配结果",
                    trailingHeader = "3 条",
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                    bottomSpacing = 16.dp,
                ) {
                    VoiceHistoryListRow(
                        VoiceHistorySample(
                            title = "Q4 架构与端侧推理评审",
                            meta = listOf("今天 14:20", "32:15", "命中标题与摘要"),
                            statusLabel = "已整理",
                            statusTone = VoiceStatusTone.READY,
                        ),
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    VoiceHistoryListRow(
                        VoiceHistorySample(
                            title = "跨端同步架构评审记录",
                            meta = listOf("12/18", "27:04", "命中转写正文"),
                            statusLabel = "已整理",
                            statusTone = VoiceStatusTone.READY,
                        ),
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    VoiceHistoryListRow(
                        VoiceHistorySample(
                            title = "Q3 架构评审复盘.m4a",
                            meta = listOf("12/14", "41:30", "导入"),
                            statusLabel = "已整理",
                            statusTone = VoiceStatusTone.READY,
                        ),
                    )
                }
            }
        }
    }
}

/** 多说话人着色波形 + 底部色带 + 播放指针（100% 使用主题语义色，零硬编码颜色）。 */
@Composable
private fun VoiceMultiSpeakerWaveform(
    progressFraction: Float = 0.34f,
    height: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val speakerColors = listOf(scheme.primary, domain.success, domain.warning)
    val amplitudes = listOf(
        0.25f, 0.48f, 0.72f, 0.60f, 0.88f, 0.52f, 0.34f, 0.64f,
        0.78f, 0.92f, 0.46f, 0.32f, 0.58f, 0.84f, 0.66f, 0.40f,
        0.74f, 0.96f, 0.68f, 0.50f, 0.38f, 0.62f, 0.82f, 0.56f,
        0.44f, 0.76f, 0.90f, 0.64f, 0.36f, 0.54f, 0.70f, 0.42f,
        0.66f, 0.86f, 0.58f, 0.30f, 0.48f, 0.74f, 0.52f, 0.28f,
    )
    // 说话人区段索引映射（0..13 说话人1，14..26 说话人2，27..39 说话人3）
    fun speakerFor(i: Int): Int = when {
        i < 14 -> 0
        i < 27 -> 1
        else -> 2
    }

    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val bandHeight = 4.dp.toPx()
        val bandGap = 6.dp.toPx()
        val waveH = (size.height - bandHeight - bandGap).coerceAtLeast(16.dp.toPx())
        val waveCenterY = waveH / 2f
        val count = amplitudes.size
        val step = size.width / count
        val barW = (step * 0.54f).coerceAtLeast(2.dp.toPx())
        val playheadX = size.width * progressFraction

        // 绘制多说话人着色波形柱
        amplitudes.forEachIndexed { idx, amp ->
            val sp = speakerFor(idx)
            val baseColor = speakerColors[sp]
            val x = idx * step + step / 2f
            val played = x <= playheadX
            val barH = (waveH * amp).coerceAtLeast(4.dp.toPx())
            drawLine(
                color = baseColor.copy(alpha = if (played) 0.92f else 0.34f),
                start = Offset(x, waveCenterY - barH / 2f),
                end = Offset(x, waveCenterY + barH / 2f),
                strokeWidth = barW,
                cap = StrokeCap.Round,
            )
        }

        // 绘制底部说话人色带
        val bandTop = waveH + bandGap
        val ranges = listOf(0 to 14, 14 to 27, 27 to count)
        ranges.forEachIndexed { spIdx, (startIdx, endIdx) ->
            val left = startIdx * step + 1.dp.toPx()
            val right = endIdx * step - 2.dp.toPx()
            if (right > left) {
                drawRoundRect(
                    color = speakerColors[spIdx].copy(alpha = 0.72f),
                    topLeft = Offset(left, bandTop),
                    size = Size(right - left, bandHeight),
                    cornerRadius = CornerRadius(bandHeight / 2f, bandHeight / 2f),
                )
            }
        }

        // 绘制播放游标线与圆点
        drawLine(
            color = scheme.onSurface,
            start = Offset(playheadX, 0f),
            end = Offset(playheadX, waveH),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = scheme.onSurface,
            radius = 3.5.dp.toPx(),
            center = Offset(playheadX, 3.5.dp.toPx()),
        )
    }
}

@Composable
private fun VoiceTranscriptParagraphBlock(
    speakerName: String,
    speakerIndex: Int,
    timestamp: String,
    body: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dotColor = when (speakerIndex % 3) {
        0 -> scheme.primary
        1 -> domain.success
        else -> domain.warning
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Text(
                text = speakerName,
                style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = InfinityShapeTokens.Capsule,
                color = scheme.surfaceContainerHigh,
            ) {
                Text(
                    text = timestamp,
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = body,
            style = InfinityTypography.bodyMedium.forReading(),
            color = scheme.onSurface,
        )
    }
}

@Composable
private fun VoiceSummaryBulletRow(
    text: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(scheme.primary),
        )
        Text(
            text = text,
            style = InfinityTypography.bodyMedium.forReading(),
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun VoiceDesktopSidebar(
    selectedIndex: Int?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val items = listOf(
        VoiceHistorySample("Q4 架构与端侧推理评审", listOf("今天 14:20", "32:15", "3 人"), "已整理", VoiceStatusTone.READY, selected = selectedIndex == 0),
        VoiceHistorySample("客户访谈：移动端离线需求", listOf("今天 10:05", "18:40", "2 人"), "待整理", VoiceStatusTone.NEUTRAL, selected = selectedIndex == 1),
        VoiceHistorySample("产品周会纪要", listOf("昨天 16:30", "45:12", "4 人"), "已整理", VoiceStatusTone.READY, selected = selectedIndex == 2),
        VoiceHistorySample("设计系统评审录屏.m4a", listOf("昨天 09:15", "24:08", "导入"), "已整理", VoiceStatusTone.READY, selected = selectedIndex == 3),
        VoiceHistorySample("声纹与热词体验复盘", listOf("12/18", "15:22", "2 人"), "已整理", VoiceStatusTone.READY, selected = selectedIndex == 4),
    )

    Column(
        modifier = Modifier
            .width(DesktopSidebarWidth)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityButton(
                text = "新建录音",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Mic,
                modifier = Modifier.weight(1f),
            )
            InfinityIconButton(
                icon = Icons.Rounded.UploadFile,
                contentDescription = "导入音视频",
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
                size = InfinityIconButtonSize.Compact,
            )
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            InfinitySearchBar(
                value = "",
                onValueChange = {},
                placeholder = "搜索录音",
                borderless = true,
            )
        }

        Spacer(Modifier.height(10.dp))

        VoiceFilterChipRow(
            chips = listOf("全部", "已整理", "待转写", "导入"),
            selectedIndex = 0,
            horizontalPadding = 12.dp,
        )

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "最近录音",
                style = InfinityTypography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 14.dp, bottom = 4.dp),
            )
            items.forEach { sample ->
                VoiceHistoryListRow(item = sample, compactDesktop = true)
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(domain.signalOn))
            InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                InfinityMetaLine(
                    segments = listOf("局域网已同步", "2 台设备"),
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            InfinityIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "设置与模型",
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
            )
        }
    }
}

@Composable
private fun MainStageDesktopCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        Column(modifier = Modifier.fillMaxSize().background(scheme.background)) {
            VoiceDesktopTitleBar(
                title = "Q4 架构与端侧推理评审",
                leadingContent = {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.MenuOpen,
                        contentDescription = "收起侧边栏",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                },
                trailingContent = {
                    InfinityButton(
                        text = "导出",
                        onClick = {},
                        variant = InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.IosShare,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "更多操作",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                },
            )

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                VoiceDesktopSidebar(selectedIndex = 0)
                VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

                // 右栏主舞台：紧凑波形回放条 + 双列并排「原始转写 | 智能整理」
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Field,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            VoiceMultiSpeakerWaveform(progressFraction = 0.36f, height = 46.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InfinityIconButton(
                                    icon = Icons.Rounded.PlayArrow,
                                    contentDescription = "播放",
                                    onClick = {},
                                    variant = InfinityIconButtonVariant.Primary,
                                    size = InfinityIconButtonSize.Compact,
                                )
                                Text(
                                    text = "11:36 / 32:15",
                                    style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                InfinityButton(
                                    onClick = {},
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                ) {
                                    Text(
                                        text = "1.25×",
                                        style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                InfinityMetaLine(
                                    segments = listOf("3 位说话人", "本机离线转写"),
                                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        // 左列：原始转写
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "原始转写",
                                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                InfinityButton(
                                    text = "声纹",
                                    onClick = {},
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.RecordVoiceOver,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                VoiceTranscriptParagraphBlock(
                                    speakerName = "张明",
                                    speakerIndex = 0,
                                    timestamp = "00:12",
                                    body = "今天我们重点对齐独立录音应用的首发范围，先把安卓和苹果桌面端的基础录制、离线转写和跨端同步完整打通。",
                                )
                                VoiceTranscriptParagraphBlock(
                                    speakerName = "李悦",
                                    speakerIndex = 1,
                                    timestamp = "01:08",
                                    body = "引导页建议压缩成两步，首次打开就能一键下载基础语音包，不强制配置云端密钥，零门槛直接开始第一条录音。",
                                )
                                VoiceTranscriptParagraphBlock(
                                    speakerName = "说话人 3",
                                    speakerIndex = 2,
                                    timestamp = "02:35",
                                    body = "外部音视频导入这块需求很高频，拖进窗口或者手机分享过来就能自动解码转写并按人分段，导出继续保持双端一致。",
                                )
                            }
                        }

                        VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

                        // 右列：智能整理
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "智能整理",
                                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                InfinityButton(
                                    text = "中文",
                                    onClick = {},
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Language,
                                    trailingIcon = Icons.Rounded.ExpandMore,
                                )
                                InfinityIconButton(
                                    icon = Icons.Rounded.Edit,
                                    contentDescription = "编辑整理稿",
                                    onClick = {},
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "核心结论",
                                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.primary,
                                )
                                VoiceSummaryBulletRow(
                                    text = "首发优先完成安卓与桌面双端闭环，共享同一套设计系统与离线转写能力。",
                                )
                                VoiceSummaryBulletRow(
                                    text = "首次引导精简为授权加下载语音包两步，云端整理支持随时跳过。",
                                )
                                VoiceSummaryBulletRow(
                                    text = "新增本地音视频导入转写，桌面端支持直接拖放文件启动任务。",
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "后续行动",
                                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.primary,
                                )
                                VoiceSummaryBulletRow(
                                    text = "本周内完成核心四组高保真界面评审，确认后进入多模块拆解。",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainStageEmptyDesktopCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        Column(modifier = Modifier.fillMaxSize().background(scheme.background)) {
            VoiceDesktopTitleBar(
                title = VOICE_BRAND_NAME,
                leadingContent = {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.MenuOpen,
                        contentDescription = "收起侧边栏",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                },
            )
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                VoiceDesktopSidebar(selectedIndex = null)
                VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val dashColor = scheme.outlineVariant.copy(alpha = 0.85f)
                    Box(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surfaceContainerLowest),
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(
                                color = dashColor,
                                style = Stroke(
                                    width = 1.25.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                                ),
                                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = "开始录音，或拖拽音视频文件至此导入",
                                style = InfinityTypography.headlineMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            InfinityMetaLine(
                                segments = listOf("MP3", "M4A", "WAV", "MP4", "MOV"),
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityButton(
                                    text = "开始录音",
                                    onClick = {},
                                    variant = InfinityButtonVariant.Primary,
                                    size = InfinityButtonSize.Standard,
                                    icon = Icons.Rounded.Mic,
                                )
                                InfinityButton(
                                    text = "导入文件",
                                    onClick = {},
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Standard,
                                    icon = Icons.Rounded.UploadFile,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// P0-3 · 详情页重构（顶栏贴合 L1 菜单 + 底部 L2 双端对称导出面板）
// =====================================================================

@Composable
private fun VoiceDetailMobileBody(
    menuActive: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // 64dp 详情顶栏：按钮高度 40dp 垂直居中，底缘位于 52dp，下方 4dp 即 56dp 紧贴展开菜单
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Standard,
            )
            Text(
                text = "Q4 架构与端侧推理评审",
                style = InfinityTypography.titleLarge.copy(fontSize = 18.sp),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            InfinityIconButton(
                icon = Icons.Rounded.IosShare,
                contentDescription = "导出",
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Standard,
            )
            InfinityIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "更多操作",
                onClick = {},
                variant = if (menuActive) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Standard,
                modifier = Modifier.infinityMenuHost(active = menuActive),
            )
        }

        // 多说话人着色波形回放卡
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.ScreenHorizontal),
            shape = InfinityShapeTokens.Large,
            color = scheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VoiceMultiSpeakerWaveform(progressFraction = 0.34f, height = 52.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Pause,
                        contentDescription = "暂停播放",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Primary,
                        size = InfinityIconButtonSize.Compact,
                    )
                    Text(
                        text = "08:14 / 32:15",
                        style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.weight(1f))
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    ) {
                        Text(
                            text = "1.25×",
                            style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(value = "raw", label = "原始转写"),
                InfinitySegment(value = "organized", label = "智能整理"),
            ),
            selected = "raw",
            onSelect = {},
            fillWidth = true,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = InfinitySpacing.ScreenHorizontal),
        )

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = InfinitySpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            VoiceTranscriptParagraphBlock(
                speakerName = "张明",
                speakerIndex = 0,
                timestamp = "00:12",
                body = "今天我们重点对齐独立录音应用的首发范围，先把安卓和桌面端的基础录制、离线转写和跨端同步完整打通。",
            )
            VoiceTranscriptParagraphBlock(
                speakerName = "李悦",
                speakerIndex = 1,
                timestamp = "01:08",
                body = "引导页建议压缩成两步，首次打开就能一键下载基础语音包，不强制配置云端密钥，零门槛直接开始第一条录音。",
            )
            VoiceTranscriptParagraphBlock(
                speakerName = "说话人 3",
                speakerIndex = 2,
                timestamp = "02:35",
                body = "外部音视频导入这块需求很高频，手机分享过来就能自动解码转写并按人分段，导出继续保持双端一致。",
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DetailAnchoredMenuMobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        val dark = scheme.surface.luminance() < 0.5f
        val menuBg = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest
        val menuEdge = scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.10f)

        Box(modifier = Modifier.fillMaxSize()) {
            VoiceDetailMobileBody(menuActive = true)

            // 紧贴顶栏右上角触发按钮下方精确 4dp（按钮底缘 52dp + 4dp = 56dp）
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp, end = 8.dp)
                    .widthIn(min = 204.dp, max = 248.dp),
                shape = InfinityShapeTokens.Field,
                color = menuBg,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.5.dp, menuEdge),
                shadowElevation = if (dark) 10.dp else 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .widthIn(min = 204.dp, max = 248.dp)
                        .padding(6.dp),
                ) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                        text = { Text("重命名", maxLines = 1, softWrap = false) },
                        onClick = {},
                    )
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(18.dp)) },
                        text = { Text("输出语言", maxLines = 1, softWrap = false) },
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "中文",
                                    style = InfinityTypography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        onClick = {},
                    )
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Description, null, Modifier.size(18.dp)) },
                        text = { Text("本场热词", maxLines = 1, softWrap = false) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {},
                    )
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                        text = { Text("重新整理", maxLines = 1, softWrap = false) },
                        onClick = {},
                    )
                    InfinityMenuDivider()
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)) },
                        text = { Text("删除录音", maxLines = 1, softWrap = false) },
                        destructive = true,
                        onClick = {},
                    )
                }
            }
        }
    }
}

private data class ExportFormatChoice(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailExportSheetMobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        val formats = listOf(
            ExportFormatChoice("长图 PNG", Icons.Rounded.Image, selected = true),
            ExportFormatChoice("PDF", Icons.Rounded.PictureAsPdf),
            ExportFormatChoice("Markdown", Icons.Rounded.Description),
            ExportFormatChoice("HTML", Icons.Rounded.Language),
            ExportFormatChoice("纯文本", Icons.Rounded.ShortText),
        )

        Box(modifier = Modifier.fillMaxSize()) {
            VoiceDetailMobileBody(menuActive = false)
            Box(Modifier.fillMaxSize().background(scheme.scrim.copy(alpha = 0.42f)))

            // 底部 L2 导出面板（双端对称：5 种文档格式 + WAV / M4A 音频）
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                shape = InfinityShapeTokens.SheetTop,
                color = scheme.surfaceContainerLow,
                shadowElevation = 12.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal)
                        .padding(top = 10.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(InfinityShapeTokens.Capsule)
                            .background(scheme.outlineVariant),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "导出录音",
                                style = InfinityTypography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            InfinityMetaLine(
                                segments = listOf("Q4 架构与端侧推理评审", "32:15"),
                                style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        InfinityIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            onClick = {},
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                        )
                    }

                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("organized", "智能整理"),
                            InfinitySegment("raw", "原始转写"),
                            InfinitySegment("both", "两者合并"),
                        ),
                        selected = "organized",
                        onSelect = {},
                        fillWidth = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "文档格式",
                            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            formats.forEach { fmt ->
                                InfinityFilterChip(
                                    selected = fmt.selected,
                                    onClick = {},
                                    showSelectedCheck = false,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (fmt.selected) Icons.Rounded.Check else fmt.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    label = { Text(fmt.label, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                        InfinityMetaLine(
                            segments = listOf("预计 3 页", "约 1.8 MB"),
                            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityButton(
                            text = "保存文档",
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.FileDownload,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityButton(
                            text = "分享",
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.Share,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "原始音频",
                            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InfinityButton(
                                text = "导出 WAV",
                                onClick = {},
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Standard,
                                icon = Icons.Rounded.AudioFile,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = "导出 M4A",
                                onClick = {},
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Standard,
                                icon = Icons.Rounded.AudioFile,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// P0-4 · 外部音视频导入转写（窄屏 360dp 导入确认面板 + 1.3× 大字号进度列表）
// =====================================================================

@Composable
private fun AudioImportSheetMobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        Box(modifier = Modifier.fillMaxSize()) {
            MainStageMobileBody()
            Box(Modifier.fillMaxSize().background(scheme.scrim.copy(alpha = 0.56f)))

            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                shape = InfinityShapeTokens.SheetTop,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                shadowElevation = 14.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal)
                        .padding(top = 10.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(InfinityShapeTokens.Capsule)
                            .background(scheme.outlineVariant),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "导入音视频转写",
                            style = InfinityTypography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            onClick = {},
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                        )
                    }

                    // 选中文件信息摘要卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Field,
                        color = scheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(InfinityShapeTokens.Medium)
                                    .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "2026-Q4产品评审会.m4a",
                                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                    InfinityMetaLine(
                                        segments = listOf("42:18", "38.6 MB"),
                                        style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // 转写选项：严格复用 BettboxListGroup + SettingsToggle，零散落脚注
                    ProvideUniformRowHeight(twoLine = true) {
                        BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                            SettingsToggle(
                                title = "区分说话人",
                                description = "自动标注不同发言人段落",
                                icon = Icons.Rounded.RecordVoiceOver,
                                checked = true,
                                onCheckedChange = {},
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = scheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                            )
                            SettingsToggle(
                                title = "转写后自动整理",
                                description = "完成后自动生成摘要纪要",
                                icon = Icons.Rounded.AutoAwesome,
                                checked = true,
                                onCheckedChange = {},
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityButton(
                            text = "取消",
                            onClick = {},
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Standard,
                        )
                        InfinityButton(
                            text = "开始导入并转写",
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.GraphicEq,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioImportProgressMobileCanvas(darkTheme: Boolean) {
    VoicePrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 360dp 窄屏 + 1.3f 大字号顶栏：左侧渐隐标题 + 右侧 3 枚 Compact Ghost 图标，零拥挤
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = InfinitySpacing.ScreenHorizontal, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VoiceBrandGlyph(size = 24.dp)
                Spacer(Modifier.width(8.dp))
                InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                    Text(
                        text = VOICE_BRAND_NAME,
                        style = InfinityTypography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.UploadFile,
                    contentDescription = "导入",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    onClick = {},
                    modifier = Modifier.focusProperties { canFocus = false },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                VoiceFilterChipRow(
                    chips = listOf("全部", "导入文件", "已整理", "待转写"),
                    selectedIndex = 0,
                )

                Spacer(Modifier.height(14.dp))

                // 外部导入离线转写实时进度卡
                InfinitySettingsSection(
                    title = "正在转写",
                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                    bottomSpacing = 18.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(InfinityShapeTokens.Medium)
                                    .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "2026-Q4产品评审会.m4a",
                                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            InfinityIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "取消转写",
                                onClick = {},
                                modifier = Modifier.focusProperties { canFocus = false },
                                variant = InfinityIconButtonVariant.Ghost,
                                size = InfinityIconButtonSize.Compact,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityMetaLine(
                                segments = listOf("离线转写中", "剩 1 分"),
                                style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "48%",
                                style = InfinityTypography.labelLarge.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        InfinityLinearProgressIndicator(
                            progress = { 0.48f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 常规列表项：1.3× 大字号下严格等高、零截断、零换行溢出
                ProvideUniformRowHeight(twoLine = true) {
                    InfinitySettingsSection(
                        title = "今天",
                        headerStartPadding = InfinitySpacing.ScreenHorizontal,
                        bottomSpacing = 20.dp,
                    ) {
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "Q4 架构与端侧推理评审",
                                meta = listOf("14:20", "32:15", "3 人"),
                                statusLabel = "已整理",
                                statusTone = VoiceStatusTone.READY,
                            ),
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = scheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                        )
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "客户访谈：移动端离线需求",
                                meta = listOf("10:05", "18:40", "2 人"),
                                statusLabel = "待整理",
                                statusTone = VoiceStatusTone.NEUTRAL,
                            ),
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = scheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                        )
                        VoiceHistoryListRow(
                            VoiceHistorySample(
                                title = "产品需求同步会.mp4",
                                meta = listOf("09:10", "26:50", "导入"),
                                statusLabel = "已整理",
                                statusTone = VoiceStatusTone.READY,
                            ),
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================
// 11 个顶层 @Preview 入口（严格按批次 1 · P0 清单命名与规格）
// =====================================================================

@Preview(
    name = "1 · P0-1 引导 Step 1 权限与语音包（手机深色）",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_1_OnboardingStep1_MobileDark() {
    OnboardingStep1MobileCanvas(darkTheme = true)
}

@Preview(
    name = "2 · P0-1 引导 Step 2 智能整理选择（手机浅色）",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_1_OnboardingStep2_MobileLight() {
    OnboardingStep2MobileCanvas(darkTheme = false)
}

@Preview(
    name = "3 · P0-1 引导工作卡（macOS 深色）",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_1_Onboarding_DesktopDark() {
    OnboardingDesktopCanvas(darkTheme = true)
}

@Preview(
    name = "4 · P0-2 主舞台列表（手机深色）",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_2_MainStage_MobileDark() {
    MainStageMobileCanvas(darkTheme = true)
}

@Preview(
    name = "5 · P0-2 主舞台顶栏原地搜索（手机浅色 · +0px）",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_2_MainStageSearch_MobileLight() {
    MainStageSearchMobileCanvas(darkTheme = false)
}

@Preview(
    name = "6 · P0-2 两栏主舞台（macOS 深色）",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_2_MainStage_DesktopDark() {
    MainStageDesktopCanvas(darkTheme = true)
}

@Preview(
    name = "7 · P0-2 两栏未选中空态（macOS 浅色）",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_2_MainStageEmpty_DesktopLight() {
    MainStageEmptyDesktopCanvas(darkTheme = false)
}

@Preview(
    name = "8 · P0-3 详情页与顶栏贴合菜单（手机深色）",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_3_DetailAnchoredMenu_MobileDark() {
    DetailAnchoredMenuMobileCanvas(darkTheme = true)
}

@Preview(
    name = "9 · P0-3 详情页底部导出面板（手机浅色）",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_3_DetailExportSheet_MobileLight() {
    DetailExportSheetMobileCanvas(darkTheme = false)
}

@Preview(
    name = "10 · P0-4 外部音视频导入确认（360dp 深色）",
    widthDp = 360,
    heightDp = 780,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_4_AudioImportSheet_MobileDark() {
    AudioImportSheetMobileCanvas(darkTheme = true)
}

@Preview(
    name = "11 · P0-4 导入转写进度与大字号（360dp · 1.3× 浅色）",
    widthDp = 360,
    heightDp = 780,
    fontScale = 1.3f,
    showBackground = true,
)
@Composable
fun InfinityVoiceP0_4_AudioImportProgress_MobileFont130_Light() {
    AudioImportProgressMobileCanvas(darkTheme = false)
}
