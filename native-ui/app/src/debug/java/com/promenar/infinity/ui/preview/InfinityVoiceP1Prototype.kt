package com.promenar.infinity.ui.preview

import android.os.LocaleList
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopMac
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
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
import com.promenar.infinity.ui.common.InfinityCollapsibleSection
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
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
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SecretField
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale

/**
 * 独立录音 App 批次 2 (P1) 三组生态界面高保真视觉原型（隔离无状态 Compose Preview，不改生产代码）。
 *
 * 覆盖范围：
 * - P1-1 统一离线模型中心（手机深色 + 360dp 1.3x 窄屏大字号浅色）
 * - P1-2 极简 BYOK AI 服务配置（手机深色闭合折叠态 + macOS 780dp 浅色展开态与连接确认）
 * - P1-3 单域跨端同步、加密备份、L2 二维码配对面板与 macOS 菜单栏常驻托盘
 */
private const val VOICE_BRAND_NAME = "Infinity Voice"

private val DesktopSidebarWidth = 284.dp
private val DesktopWindowTitleBarHeight = 42.dp
private val MacSystemMenuBarHeight = 28.dp

private enum class VoiceP1BadgeTone { READY, ACTIVE, NEUTRAL }

private enum class VoiceOrganizeMode { AUTO, OFFLINE_ONLY, RAW_ONLY }

private data class VoiceDropdownOption(
    val label: String,
    val trailingMeta: String? = null,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val dividerBefore: Boolean = false,
)

@Composable
private fun VoiceP1PrototypeTheme(
    darkTheme: Boolean,
    isDesktop: Boolean = false,
    content: @Composable () -> Unit,
) {
    // 同步覆盖 JVM 与 Android LocaleList 默认语言为简体中文，确保 CMP composeResources（如 SecretField「已保存」）在 Sidecar 零英文回退
    runCatching {
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
        LocaleList.setDefault(LocaleList(Locale.SIMPLIFIED_CHINESE))
    }
    val prefs = if (darkTheme) {
        InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)
    } else {
        InfinityThemePreferences(mode = InfinityThemeMode.LIGHT, pureBlack = false)
    }
    InfinityTheme(darkTheme = darkTheme, preferences = prefs) {
        val wrappedContent: @Composable () -> Unit = {
            Box(modifier = Modifier.fillMaxSize()) {
                // 0dp 隐形焦点汇：吸收 Layoutlib 非触控初始焦点，杜绝搜索框、菜单首项或按钮出现意外焦点框
                Box(modifier = Modifier.size(0.dp).focusable())
                content()
            }
        }
        if (isDesktop) {
            CompositionLocalProvider(
                LocalPlatformCapabilities provides PlatformCapabilities(
                    isDesktop = true,
                    supportsNativeMacWindowChrome = true,
                ),
            ) {
                wrappedContent()
            }
        } else {
            wrappedContent()
        }
    }
}

/** 单源品牌光学声波标志：纯矢量绘制，零 Emoji、零外部位图依赖。 */
@Composable
private fun VoiceP1BrandGlyph(
    size: Dp = 28.dp,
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
            val heights = listOf(0.36f, 0.74f, 1.0f, 0.64f, 0.34f)
            val count = heights.size
            val barWidth = (this.size.width / (count * 2f - 1f)).coerceAtLeast(1.6.dp.toPx())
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

/** 移动端标准二级页顶栏：首个返回图标按钮显式禁初始焦点，规避 Layoutlib 灰底圆环。 */
@Composable
private fun VoiceP1MobileTopBar(
    title: String,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 4.dp, end = InfinitySpacing.ScreenHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "返回",
            onClick = {},
            modifier = Modifier.focusProperties { canFocus = false },
            variant = InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Standard,
        )
        Spacer(Modifier.width(4.dp))
        InfinityScrollingLine(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = InfinityTypography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        }
    }
}

/** macOS 融合窗口标题栏：红黄绿信号灯复用领域语义色，零硬编码色值。 */
@Composable
private fun VoiceP1DesktopWindowTitleBar(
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
                .height(DesktopWindowTitleBarHeight)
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
private fun VoiceP1StatusBadge(
    label: String,
    tone: VoiceP1BadgeTone,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val bg: Color
    val fg: Color
    when (tone) {
        VoiceP1BadgeTone.READY -> {
            bg = domain.successContainer.copy(alpha = 0.55f)
            fg = domain.success
        }
        VoiceP1BadgeTone.ACTIVE -> {
            bg = scheme.primaryContainer.copy(alpha = 0.65f)
            fg = scheme.primary
        }
        VoiceP1BadgeTone.NEUTRAL -> {
            bg = scheme.surfaceContainerHighest.copy(alpha = 0.75f)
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
            style = InfinityTypography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** 行尾闭合单选下拉触发值（配 `ExpandMore` 指示原地展开下拉选单）。 */
@Composable
private fun VoiceP1DropdownValueTrigger(label: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = InfinityTypography.bodyMedium.copy(fontFeatureSettings = "tnum"),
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

/**
 * 复用 `InfinityDropdownMenu` 同心圆角（14dp 外壳 = 6dp 内衬 + 8dp 菜单项）与 `InfinityMenuItem` 的静态预览壳体，
 * 在无 Popup 宿主的 Layoutlib 环境中精确呈现紧贴入口下方 `4dp` 展开的下拉选单。
 */
@Composable
private fun StaticVoiceDropdownMenu(
    options: List<VoiceDropdownOption>,
    modifier: Modifier = Modifier,
    minWidth: Dp = 196.dp,
    maxWidth: Dp = 252.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val container = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest
    val edge = scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.10f)
    Surface(
        modifier = modifier.widthIn(min = minWidth, max = maxWidth),
        shape = InfinityShapeTokens.Field,
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.5.dp, edge),
        shadowElevation = if (dark) 10.dp else 6.dp,
    ) {
        Column(
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .widthIn(min = minWidth, max = maxWidth)
                .padding(6.dp),
        ) {
            options.forEach { opt ->
                if (opt.dividerBefore) {
                    InfinityMenuDivider()
                }
                InfinityMenuItem(
                    modifier = Modifier.focusProperties { canFocus = false },
                    leadingIcon = opt.icon?.let { iconVec ->
                        {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    text = {
                        if (opt.trailingMeta != null) {
                            InfinityMetaLine(
                                segments = listOf(opt.label, opt.trailingMeta),
                                style = InfinityTypography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                            )
                        } else {
                            Text(
                                text = opt.label,
                                style = InfinityTypography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    },
                    selected = opt.selected,
                    onClick = {},
                )
            }
        }
    }
}

// =====================================================================
// P1-1 · 统一离线模型中心（4 张严格等高能力卡 + 底部轻量手动导入入口）
// =====================================================================

/**
 * 严格定高离线能力卡：4 张兄弟卡片共享完全一致的高度槽位（误差 0px），
 * 在标准屏与 360dp + 1.3x 大字号下均保持单行渐隐零硬截断、数字与按钮互不挤压。
 */
@Composable
private fun VoiceOfflineCapabilityCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusLabel: String,
    statusTone: VoiceP1BadgeTone,
    cardHeight: Dp,
    bottomSlot: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight),
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(
            width = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = if (dark) 0.32f else 0.52f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(36.dp)
                        .clip(InfinityShapeTokens.Medium)
                        .background(scheme.primaryContainer.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        VoiceP1StatusBadge(
                            label = statusLabel,
                            tone = statusTone,
                        )
                    }
                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = subtitle,
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            bottomSlot()
        }
    }
}

@Composable
private fun ModelCenterMobileCanvas(
    darkTheme: Boolean,
    showTierDropdown: Boolean,
) {
    VoiceP1PrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        val fontScale = LocalDensity.current.fontScale
        val cardHeight = if (fontScale > 1.15f) 128.dp else 110.dp
        val cardGap = 10.dp
        // 第 4 张卡片底部触发按钮下缘坐标：顶栏 56dp + 顶距 8dp + 3*(cardHeight + 10dp) + cardHeight - 底内距 12dp + 4dp 贴合间距
        val dropdownTopOffset = 56.dp + 8.dp + (cardHeight + cardGap) * 3 + cardHeight - 12.dp + InfinitySpacing.XSmall

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                VoiceP1MobileTopBar(
                    title = "离线模型中心",
                    trailingContent = {
                        Surface(
                            shape = InfinityShapeTokens.Capsule,
                            color = scheme.surfaceContainerHigh,
                            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "已用 1.5 GB",
                                style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    },
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal)
                        .padding(top = 8.dp, bottom = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(cardGap),
                    ) {
                        // 能力卡 1：实时语音转写（已就绪 · 169 MB）
                        VoiceOfflineCapabilityCard(
                            icon = Icons.Rounded.GraphicEq,
                            title = "实时语音转写",
                            subtitle = "边录边出字，离线可用",
                            statusLabel = "已就绪",
                            statusTone = VoiceP1BadgeTone.READY,
                            cardHeight = cardHeight,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                                    InfinityMetaLine(
                                        segments = listOf("169 MB", "本机常驻"),
                                        style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                InfinityButton(
                                    text = "校验",
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                )
                            }
                        }

                        // 能力卡 2：高精度精修（下载中 · 62% · 147 / 237 MB tnum）
                        VoiceOfflineCapabilityCard(
                            icon = Icons.Rounded.AutoFixHigh,
                            title = "高精度精修",
                            subtitle = "录后修正字词与标点",
                            statusLabel = "下载中",
                            statusTone = VoiceP1BadgeTone.ACTIVE,
                            cardHeight = cardHeight,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                        InfinityMetaLine(
                                            segments = listOf("62%", "147 / 237 MB"),
                                            style = InfinityTypography.labelMedium.copy(
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = scheme.primary,
                                            maxLines = 1,
                                        )
                                    }
                                    InfinityLinearProgressIndicator(
                                        progress = { 0.62f },
                                        modifier = Modifier.fillMaxWidth().height(5.dp),
                                    )
                                }
                                InfinityIconButton(
                                    icon = Icons.Rounded.Pause,
                                    contentDescription = "暂停下载",
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityIconButtonVariant.Surface,
                                    size = InfinityIconButtonSize.Compact,
                                )
                            }
                        }

                        // 能力卡 3：说话人区分（未下载 · 30 MB）
                        VoiceOfflineCapabilityCard(
                            icon = Icons.Rounded.RecordVoiceOver,
                            title = "说话人区分",
                            subtitle = "自动区分多人发言",
                            statusLabel = "未下载",
                            statusTone = VoiceP1BadgeTone.NEUTRAL,
                            cardHeight = cardHeight,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                                    InfinityMetaLine(
                                        segments = listOf("30 MB", "支持声纹记忆"),
                                        style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                InfinityButton(
                                    text = "下载",
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityButtonVariant.AccentSurface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Download,
                                )
                            }
                        }

                        // 能力卡 4：离线智能整理（已就绪 · 支持紧贴下拉切换「轻量 0.5 GB / 均衡 1.3 GB」）
                        VoiceOfflineCapabilityCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "离线智能整理",
                            subtitle = "本机生成纪要与待办",
                            statusLabel = "已就绪",
                            statusTone = VoiceP1BadgeTone.READY,
                            cardHeight = cardHeight,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(34.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "1.3 GB",
                                        style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                InfinityButton(
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = if (showTierDropdown) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    InfinityMetaLine(
                                        segments = listOf("均衡", "1.3 GB"),
                                        style = InfinityTypography.labelMedium.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // 底部轻量入口：手动导入本地模型
                    InfinityButton(
                        text = "手动导入本地模型",
                        onClick = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties { canFocus = false },
                        variant = InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.FolderOpen,
                    )
                }
            }

            if (showTierDropdown) {
                StaticVoiceDropdownMenu(
                    options = listOf(
                        VoiceDropdownOption(
                            label = "轻量",
                            trailingMeta = "0.5 GB",
                            icon = Icons.Rounded.Speed,
                            selected = false,
                        ),
                        VoiceDropdownOption(
                            label = "均衡",
                            trailingMeta = "1.3 GB",
                            icon = Icons.Rounded.AutoAwesome,
                            selected = true,
                        ),
                    ),
                    minWidth = 184.dp,
                    maxWidth = 224.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = dropdownTopOffset, end = 30.dp),
                )
            }
        }
    }
}

// =====================================================================
// P1-2 · 极简 BYOK AI 服务配置（手机深色闭合态 + macOS 780dp 浅色展开确认态）
// =====================================================================

private val ByokProviderPresets = listOf(
    "DeepSeek",
    "通义千问",
    "智谱",
    "Kimi",
    "MiniMax",
    "OpenAI",
    "Claude",
    "Gemini",
    "自定义",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceProviderQuickChips(
    selectedProvider: String,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ByokProviderPresets.forEach { provider ->
            val isSelected = provider == selectedProvider
            InfinityFilterChip(
                selected = isSelected,
                onClick = {},
                modifier = Modifier.focusProperties { canFocus = false },
                showSelectedCheck = true,
                label = {
                    Text(
                        text = provider,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun VoiceOrganizeModeControl() {
    InfinitySegmentedControl(
        segments = listOf(
            InfinitySegment(
                value = VoiceOrganizeMode.AUTO,
                label = "自动",
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            ),
            InfinitySegment(
                value = VoiceOrganizeMode.OFFLINE_ONLY,
                label = "仅离线",
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            ),
            InfinitySegment(
                value = VoiceOrganizeMode.RAW_ONLY,
                label = "仅原文",
                leading = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ShortText,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            ),
        ),
        selected = VoiceOrganizeMode.AUTO,
        onSelect = {},
        fillWidth = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun VoiceByokCoreCredentialsGroup(
    modelMenuActive: Boolean,
) {
    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
        SecretField(
            value = "",
            onValueChange = {},
            hasStoredSecret = true,
            onRevealRequest = { null },
            onClear = {},
            modifier = Modifier.focusProperties { canFocus = false },
            label = "API 密钥",
            placeholder = "粘贴或输入 API 密钥",
            frameless = true,
        )
        InfinityGroupDivider()
        InfinitySettingsItem(
            icon = Icons.Rounded.AutoAwesome,
            title = "整理模型",
            subtitle = "生成摘要与待办",
            onClick = {},
            modifier = Modifier
                .focusProperties { canFocus = false }
                .infinityMenuHost(active = modelMenuActive),
            trailingContent = {
                VoiceP1DropdownValueTrigger(label = "deepseek-chat")
            },
        )
    }
}

@Composable
private fun VoiceByokAdvancedCollapsible(
    initiallyExpanded: Boolean,
) {
    InfinityCollapsibleSection(
        title = "高级选项",
        initiallyExpanded = initiallyExpanded,
    ) {
        BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
            InfinityFieldRow(
                label = "服务地址 (Base URL)",
                value = "https://api.deepseek.com/v1",
                onValueChange = {},
                monospace = true,
                singleLine = true,
                fieldModifier = Modifier.focusProperties { canFocus = false },
            )
            InfinityGroupDivider()
            InfinitySettingsItem(
                icon = Icons.Rounded.Language,
                title = "默认整理语言",
                subtitle = "单条录音可独立切换语言",
                onClick = {},
                modifier = Modifier.focusProperties { canFocus = false },
                trailingContent = {
                    VoiceP1DropdownValueTrigger(label = "跟随录音语言")
                },
            )
        }
    }
}

@Composable
private fun ByokAiConfigMobileCanvas(darkTheme: Boolean) {
    VoiceP1PrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            VoiceP1MobileTopBar(title = "智能整理与云端 AI")

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal)
                    .padding(top = 8.dp, bottom = 20.dp),
            ) {
                Text(
                    text = "整理方式",
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(
                        start = InfinitySpacing.RowHorizontal,
                        bottom = InfinitySpacing.SectionHeaderBottom,
                    ),
                )
                VoiceOrganizeModeControl()

                Spacer(Modifier.height(InfinitySpacing.SectionGap))

                Text(
                    text = "云端 AI",
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(
                        start = InfinitySpacing.RowHorizontal,
                        bottom = InfinitySpacing.SectionHeaderBottom,
                    ),
                )
                VoiceProviderQuickChips(selectedProvider = "DeepSeek")

                Spacer(Modifier.height(14.dp))

                // 核心表单组 + 紧贴模型选择行下方 4dp 的下拉选单与左侧闭合态高级选项并置展示
                VoiceByokCoreCredentialsGroup(modelMenuActive = true)

                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                        VoiceByokAdvancedCollapsible(initiallyExpanded = false)
                    }
                    StaticVoiceDropdownMenu(
                        options = listOf(
                            VoiceDropdownOption(
                                label = "deepseek-chat",
                                icon = Icons.Rounded.AutoAwesome,
                                selected = true,
                            ),
                            VoiceDropdownOption(
                                label = "deepseek-reasoner",
                                icon = Icons.Rounded.Tune,
                                selected = false,
                            ),
                        ),
                        minWidth = 244.dp,
                        maxWidth = 276.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = InfinitySpacing.XSmall, end = 4.dp),
                    )
                }

                Spacer(Modifier.weight(1f))

                InfinityButton(
                    text = "测试并保存",
                    onClick = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusProperties { canFocus = false },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.Check,
                )
            }
        }
    }
}

@Composable
private fun ByokAiConfigDesktopCanvas(darkTheme: Boolean) {
    VoiceP1PrototypeTheme(darkTheme = darkTheme, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            VoiceP1DesktopWindowTitleBar(
                title = VOICE_BRAND_NAME,
                leadingContent = {
                    InfinityButton(
                        text = "返回录音",
                        onClick = {},
                        modifier = Modifier.focusProperties { canFocus = false },
                        variant = InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    )
                },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 22.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                // 严格遵循桌面设置页 780dp 最大居中阅读列宽契约
                Column(
                    modifier = Modifier
                        .widthIn(max = InfinitySpacing.SettingsMaxWidth)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "智能整理与云端 AI",
                            style = InfinityTypography.headlineMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // 绿色连接确认胶囊：「连接正常 · 380 ms」tnum
                        Surface(
                            shape = InfinityShapeTokens.Capsule,
                            color = domain.successContainer.copy(alpha = 0.62f),
                            border = BorderStroke(0.75.dp, domain.success.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = domain.success,
                                    modifier = Modifier.size(16.dp),
                                )
                                InfinityMetaLine(
                                    segments = listOf("连接正常", "380 ms"),
                                    style = InfinityTypography.labelLarge.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = domain.success,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "整理方式",
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        VoiceOrganizeModeControl()
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "云端 AI",
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        VoiceProviderQuickChips(selectedProvider = "DeepSeek")
                        VoiceByokCoreCredentialsGroup(modelMenuActive = false)
                    }

                    // 桌面端展示高级选项展开态（Base URL + 默认整理语言）
                    VoiceByokAdvancedCollapsible(initiallyExpanded = true)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        InfinityButton(
                            text = "重新测速",
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.Refresh,
                        )
                        Spacer(Modifier.width(10.dp))
                        InfinityButton(
                            text = "测试并保存",
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.Check,
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================
// P1-3 · 单域跨端同步、加密备份、L2 二维码配对面板与 macOS 菜单栏常驻托盘
// =====================================================================

@Composable
private fun VoicePairedDeviceSubtitle(
    online: Boolean,
    statusLabel: String,
    lastSyncLabel: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dotColor = if (online) domain.signalOn else scheme.outline
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        InfinityScrollingLine(modifier = Modifier.weight(1f)) {
            InfinityMetaLine(
                segments = listOf(statusLabel, lastSyncLabel),
                style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SyncAndBackupMobileBody() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        VoiceP1MobileTopBar(title = "同步与备份")

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = InfinitySpacing.ScreenHorizontal)
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            // 分组 1：局域网实时同步（总开关 + 音频策略贴合下拉 + 已配对设备在线绿灯与最近同步时间 tnum）
            ProvideUniformRowHeight(twoLine = true) {
                InfinitySettingsSection(
                    title = "局域网实时同步",
                    trailingHeader = "已配对 2 台",
                    bottomSpacing = 12.dp,
                ) {
                    SettingsToggle(
                        icon = Icons.Rounded.Sync,
                        title = "局域网实时同步",
                        description = "同局域网设备自动增量同步",
                        checked = true,
                        onCheckedChange = {},
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.AudioFile,
                        title = "同步范围",
                        subtitle = "录音结束后后台自动传输",
                        onClick = {},
                        trailingContent = {
                            VoiceP1DropdownValueTrigger(label = "文本与音频")
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.LaptopMac,
                        title = "MacBook Pro",
                        onClick = {},
                        subtitleContent = {
                            VoicePairedDeviceSubtitle(
                                online = true,
                                statusLabel = "在线",
                                lastSyncLabel = "14:28 同步",
                            )
                        },
                        trailingContent = {
                            VoiceP1StatusBadge(
                                label = "已连接",
                                tone = VoiceP1BadgeTone.READY,
                            )
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.TabletAndroid,
                        title = "Xiaomi Pad 7 Pro",
                        onClick = {},
                        subtitleContent = {
                            VoicePairedDeviceSubtitle(
                                online = false,
                                statusLabel = "离线",
                                lastSyncLabel = "昨天 21:05 同步",
                            )
                        },
                        showChevron = true,
                    )
                }
            }

            // 配对双操作行：扫码配对 / 显示二维码
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = "扫码配对",
                    onClick = {},
                    modifier = Modifier
                        .weight(1f)
                        .focusProperties { canFocus = false },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.QrCodeScanner,
                )
                InfinityButton(
                    text = "显示二维码",
                    onClick = {},
                    modifier = Modifier
                        .weight(1f)
                        .focusProperties { canFocus = false },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.QrCode2,
                )
            }

            Spacer(Modifier.height(InfinitySpacing.SectionGap))

            // 分组 2：加密备份与恢复（本地加密导出/恢复，覆盖录音、热词与声纹）
            ProvideUniformRowHeight(twoLine = true) {
                InfinitySettingsSection(
                    title = "加密备份与恢复",
                    bottomSpacing = 0.dp,
                ) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Lock,
                        title = "导出加密备份",
                        subtitle = "加密打包录音、热词与声纹",
                        showChevron = true,
                        onClick = {},
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Restore,
                        title = "从备份文件恢复",
                        subtitle = "验证备份口令后恢复至本机",
                        showChevron = true,
                        onClick = {},
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.History,
                        title = "最近本地备份",
                        onClick = {},
                        subtitleContent = {
                            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                InfinityMetaLine(
                                    segments = listOf("2026-12-19 09:30", "184 MB"),
                                    style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        },
                        trailingContent = {
                            VoiceP1StatusBadge(
                                label = "已加密",
                                tone = VoiceP1BadgeTone.NEUTRAL,
                            )
                        },
                    )
                }
            }
        }
    }
}

/** 确定性 21x21 高对比静态矢量二维码占位图（纯白静区 + 纯黑模块，零硬编码十六进制颜色）。 */
@Composable
private fun VoicePairingQrCodeGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cells = 21
        val cellSize = size.width / cells
        fun isFinder(r: Int, c: Int, top: Int, left: Int): Boolean? {
            val dr = r - top
            val dc = c - left
            if (dr !in 0..6 || dc !in 0..6) return null
            if (dr == 0 || dr == 6 || dc == 0 || dc == 6) return true
            if (dr in 2..4 && dc in 2..4) return true
            return false
        }
        for (r in 0 until cells) {
            for (c in 0 until cells) {
                val finder = isFinder(r, c, 0, 0)
                    ?: isFinder(r, c, 0, cells - 7)
                    ?: isFinder(r, c, cells - 7, 0)
                val isDarkModule = when {
                    finder != null -> finder
                    (r == 7 && c <= 7) || (c == 7 && r <= 7) -> false
                    (r == 7 && c >= cells - 8) || (c == cells - 8 && r <= 7) -> false
                    (r == cells - 8 && c <= 7) || (c == 7 && r >= cells - 8) -> false
                    r == 6 -> c % 2 == 0
                    c == 6 -> r % 2 == 0
                    else -> ((r * 29 + c * 19 + (r xor c) * 11) % 5) in setOf(0, 2, 3)
                }
                if (isDarkModule) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(c * cellSize, r * cellSize),
                        size = Size(cellSize + 0.5f, cellSize + 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncQrPairingMobileCanvas(darkTheme: Boolean) {
    VoiceP1PrototypeTheme(darkTheme = darkTheme) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        Box(modifier = Modifier.fillMaxSize()) {
            SyncAndBackupMobileBody()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.scrim.copy(alpha = 0.42f)),
            )

            // L2 局域网配对底部面板
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                shape = InfinityShapeTokens.SheetTop,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                shadowElevation = 14.dp,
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "局域网设备配对",
                                style = InfinityTypography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "在另一台设备打开扫码配对即可连接",
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "关闭配对面板",
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                        )
                    }

                    // 二维码与 6 位数字配对码主体卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = InfinityShapeTokens.Small,
                                    color = domain.successContainer.copy(alpha = 0.55f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Wifi,
                                            contentDescription = null,
                                            tint = domain.success,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "同一局域网",
                                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = domain.success,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }

                                Surface(
                                    shape = InfinityShapeTokens.Small,
                                    color = scheme.surfaceContainerHigh,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        InfinityMetaLine(
                                            segments = listOf("120s 有效", "剩余 114s"),
                                            style = InfinityTypography.labelSmall.copy(
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(196.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .border(
                                        width = 0.75.dp,
                                        color = scheme.outlineVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                VoicePairingQrCodeGraphic(modifier = Modifier.fillMaxSize())
                            }

                            // 6 位数字配对码（tnum + 等宽）
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = InfinityShapeTokens.Medium,
                                color = scheme.surfaceContainer,
                                border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.24f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "6 位数字配对码",
                                        style = InfinityTypography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Text(
                                        text = "582 941",
                                        style = InfinityTypography.headlineMedium.copy(
                                            fontFamily = InfinityMonospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 28.sp,
                                            letterSpacing = 2.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfinityButton(
                            text = "切换扫码配对",
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Large,
                            icon = Icons.Rounded.QrCodeScanner,
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "刷新配对码",
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityIconButtonVariant.Surface,
                            size = InfinityIconButtonSize.Large,
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================
// P1-3 (Desktop) · macOS 独立桌面壳层与系统菜单栏常驻托盘交互示意
// =====================================================================

@Composable
private fun VoiceLiveWaveformBar(
    height: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val amplitudes = listOf(
        0.24f, 0.42f, 0.68f, 0.56f, 0.86f, 0.50f, 0.34f, 0.62f,
        0.80f, 0.94f, 0.52f, 0.36f, 0.60f, 0.84f, 0.70f, 0.42f,
        0.74f, 0.96f, 0.66f, 0.48f, 0.36f, 0.64f, 0.86f, 0.58f,
        0.46f, 0.78f, 0.90f, 0.62f, 0.40f, 0.56f, 0.72f, 0.48f,
        0.68f, 0.88f, 0.64f, 0.44f,
    )
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val count = amplitudes.size
        val step = size.width / count
        val barW = (step * 0.52f).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f
        amplitudes.forEachIndexed { idx, amp ->
            val barH = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val x = idx * step + step / 2f
            val isRecentTail = idx >= count - 6
            drawLine(
                color = if (isRecentTail) domain.signalDown.copy(alpha = 0.90f) else scheme.primary.copy(alpha = 0.78f),
                start = Offset(x, centerY - barH / 2f),
                end = Offset(x, centerY + barH / 2f),
                strokeWidth = barW,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MacNativeSystemMenuBar() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val menuItems = listOf("文件", "录音", "视图", "窗口")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MacSystemMenuBarHeight)
                .background(scheme.surfaceContainerLowest)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧：macOS 原生应用菜单序列（Infinity Voice / 文件 / 录音 / 视图 / 窗口）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                VoiceP1BrandGlyph(size = 16.dp)
                Text(
                    text = VOICE_BRAND_NAME,
                    style = InfinityTypography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                menuItems.forEach { item ->
                    Text(
                        text = item,
                        style = InfinityTypography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = scheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // 右侧：常驻声波托盘胶囊（激活高亮态：红点 + 声波图标 + 录中时长 08:42 tnum）+ 系统状态栏项
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = scheme.primaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .height(22.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(domain.signalDown),
                        )
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "正在录音托盘图标",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "08:42",
                            style = InfinityTypography.labelMedium.copy(
                                fontFamily = InfinityMonospace,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "周六 14:42",
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.42f))
    }
}

@Composable
private fun DesktopIndependentWindowShell(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val sidebarRecords = listOf(
        Triple("产品周会：跨端同步方案评审", listOf("正在录音", "08:42"), true),
        Triple("秋季架构与端侧推理评审", listOf("今天 14:20", "32:15"), false),
        Triple("客户访谈：移动端离线需求", listOf("今天 10:05", "18:40"), false),
        Triple("设计系统双端一致性走查", listOf("昨天 16:30", "26:12"), false),
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = InfinityShapeTokens.Field,
        color = scheme.background,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.48f)),
        shadowElevation = 12.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            VoiceP1DesktopWindowTitleBar(
                title = "产品周会：跨端同步方案评审",
                leadingContent = {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.MenuOpen,
                        contentDescription = "切换侧栏",
                        onClick = {},
                        modifier = Modifier.focusProperties { canFocus = false },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                },
                trailingContent = {
                    InfinityIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "更多操作",
                        onClick = {},
                        modifier = Modifier.focusProperties { canFocus = false },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                },
            )

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // 左栏：独立桌面壳层录音列表与底部同步状态条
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
                            modifier = Modifier
                                .weight(1f)
                                .focusProperties { canFocus = false },
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Mic,
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.UploadFile,
                            contentDescription = "导入音视频",
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityIconButtonVariant.Surface,
                            size = InfinityIconButtonSize.Compact,
                        )
                    }

                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        InfinitySearchBar(
                            value = "",
                            onValueChange = {},
                            placeholder = "搜索录音或发言内容",
                            borderless = true,
                            fieldModifier = Modifier.focusProperties { canFocus = false },
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        sidebarRecords.forEach { (title, meta, active) ->
                            val rowBg = if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(rowBg)
                                    .height(58.dp)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = title,
                                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                        InfinityMetaLine(
                                            segments = meta,
                                            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (active) domain.signalDown else scheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                VoiceP1StatusBadge(
                                    label = if (active) "录制中" else "已整理",
                                    tone = if (active) VoiceP1BadgeTone.ACTIVE else VoiceP1BadgeTone.READY,
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(domain.signalOn),
                        )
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
                            contentDescription = "设置",
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                        )
                    }
                }

                VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

                // 右栏：当前实时录音与流式转写舞台
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Field,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.42f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(domain.signalDown),
                                )
                                Text(
                                    text = "正在实时录音与离线转写",
                                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "08:42",
                                    style = InfinityTypography.titleMedium.copy(
                                        fontFamily = InfinityMonospace,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = domain.signalDown,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(Modifier.weight(1f))
                                InfinityButton(
                                    text = "暂停",
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Pause,
                                )
                                InfinityButton(
                                    text = "结束并整理",
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityButtonVariant.Primary,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.StopCircle,
                                )
                            }
                            VoiceLiveWaveformBar(height = 42.dp)
                        }
                    }

                    Text(
                        text = "实时逐字转写",
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    DesktopLiveTranscriptItem(
                        speaker = "张明",
                        timestamp = "01:18",
                        text = "桌面端常驻菜单栏托盘非常关键，开会切去投屏或看文档时，一眼能从右上角确认录音红点和当前时长。",
                    )
                    DesktopLiveTranscriptItem(
                        speaker = "李悦",
                        timestamp = "04:52",
                        text = "同步保持单域零门槛配对，手机和桌面在同一局域网内自动同步文本与音频，无需注册任何云端账号。",
                    )
                    DesktopLiveTranscriptItem(
                        speaker = "张明",
                        timestamp = "08:36",
                        text = "点击菜单栏声波图标直接弹出轻量控制单，一键暂停或者结束并触发智能整理，不用来回切主窗口。",
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopLiveTranscriptItem(
    speaker: String,
    timestamp: String,
    text: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = speaker,
                style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = timestamp,
                style = InfinityTypography.labelSmall.copy(
                    fontFamily = InfinityMonospace,
                    fontFeatureSettings = "tnum",
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            text = text,
            style = InfinityTypography.bodyMedium.forReading(),
            color = scheme.onSurface.copy(alpha = 0.90f),
        )
    }
}

/** 右上角紧贴菜单栏下方 4dp 展开的常驻托盘弹出菜单。 */
@Composable
private fun MacTrayAnchoredPopover(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Surface(
        modifier = modifier.width(268.dp),
        shape = InfinityShapeTokens.Field,
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.5.dp, scheme.onSurface.copy(alpha = 0.12f)),
        shadowElevation = 16.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
        ) {
            // 顶部当前录音状态摘要卡（当前录音标题 + 实时录中时长 08:42 tnum）
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                shape = InfinityShapeTokens.Small,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(domain.signalDown),
                        )
                        Text(
                            text = "正在录音",
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = domain.signalDown,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "08:42",
                            style = InfinityTypography.labelMedium.copy(
                                fontFamily = InfinityMonospace,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = "产品周会：跨端同步方案评审",
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            InfinityMenuDivider()

            InfinityMenuItem(
                modifier = Modifier.focusProperties { canFocus = false },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                },
                text = { Text("暂停", maxLines = 1, softWrap = false) },
                shortcut = "⌥⌘P",
                onClick = {},
            )
            InfinityMenuItem(
                modifier = Modifier.focusProperties { canFocus = false },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.StopCircle,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                },
                text = {
                    Text(
                        text = "结束并整理",
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                shortcut = "⌥⌘S",
                onClick = {},
            )

            InfinityMenuDivider()

            InfinityMenuItem(
                modifier = Modifier.focusProperties { canFocus = false },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DesktopMac,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                },
                text = { Text("打开主窗口", maxLines = 1, softWrap = false) },
                shortcut = "⌘0",
                onClick = {},
            )
            InfinityMenuItem(
                modifier = Modifier.focusProperties { canFocus = false },
                leadingIcon = {
                    Box(
                        modifier = Modifier.size(17.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(domain.signalOn),
                        )
                    }
                },
                text = { Text("局域网已同步", maxLines = 1, softWrap = false) },
                trailingIcon = {
                    Text(
                        text = "2 台设备",
                        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                onClick = {},
            )

            InfinityMenuDivider()

            InfinityMenuItem(
                modifier = Modifier.focusProperties { canFocus = false },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                },
                text = { Text("退出", maxLines = 1, softWrap = false) },
                shortcut = "⌘Q",
                onClick = {},
            )
        }
    }
}

@Composable
private fun DesktopMenuBarAndTrayCanvas(darkTheme: Boolean) {
    VoiceP1PrototypeTheme(darkTheme = darkTheme, isDesktop = true) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surfaceContainerLowest),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                MacNativeSystemMenuBar()

                // 桌面工作区承载独立录音主窗口
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(scheme.surfaceDim)
                        .padding(horizontal = 36.dp, vertical = 22.dp),
                ) {
                    DesktopIndependentWindowShell()
                }
            }

            // 紧贴顶部 28dp 系统菜单栏常驻声波胶囊正下方精确 4dp（28 + 4 = 32dp）展开托盘菜单
            MacTrayAnchoredPopover(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = MacSystemMenuBarHeight + InfinitySpacing.XSmall,
                        end = 104.dp,
                    ),
            )
        }
    }
}

// =====================================================================
// 7 个顶层 @Preview 函数（严格按批次 2 · P1 清单命名与尺寸规格）
// =====================================================================

@Preview(
    name = "1 - P1-1 统一离线模型中心（手机深色）",
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_1_ModelCenter_MobileDark() {
    ModelCenterMobileCanvas(darkTheme = true, showTierDropdown = true)
}

@Preview(
    name = "2 - P1-1 统一离线模型中心（360dp 1.3x 窄屏大字号浅色）",
    widthDp = 360,
    heightDp = 780,
    fontScale = 1.3f,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_1_ModelCenter_MobileFont130_Light() {
    ModelCenterMobileCanvas(darkTheme = false, showTierDropdown = false)
}

@Preview(
    name = "3 - P1-2 极简 BYOK AI 服务配置（手机深色）",
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_2_ByokAiConfig_MobileDark() {
    ByokAiConfigMobileCanvas(darkTheme = true)
}

@Preview(
    name = "4 - P1-2 极简 BYOK AI 服务配置（macOS 780dp 浅色）",
    widthDp = 1280,
    heightDp = 800,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_2_ByokAiConfig_DesktopLight() {
    ByokAiConfigDesktopCanvas(darkTheme = false)
}

@Preview(
    name = "5 - P1-3 跨端同步与加密备份（手机深色）",
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_3_SyncAndBackup_MobileDark() {
    VoiceP1PrototypeTheme(darkTheme = true) {
        SyncAndBackupMobileBody()
    }
}

@Preview(
    name = "6 - P1-3 局域网二维码配对面板（手机浅色）",
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_3_SyncQrPairing_MobileLight() {
    SyncQrPairingMobileCanvas(darkTheme = false)
}

@Preview(
    name = "7 - P1-3 macOS 独立壳层与系统菜单栏常驻托盘（桌面深色）",
    widthDp = 1280,
    heightDp = 800,
    locale = "zh-rCN",
    showBackground = true,
)
@Composable
fun InfinityVoiceP1_3_DesktopMenuBarAndTray_Dark() {
    DesktopMenuBarAndTrayCanvas(darkTheme = true)
}
