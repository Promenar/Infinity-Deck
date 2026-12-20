package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
// 全站内联状态/提示/失败/建议条 · 沉浸式统一视觉方案原型 · immersive-inline-strip-v1
//
// 核心目标：
// 1. 盘点拉齐全站 5 大高频卡片条（剧场建议绘制、剧场/对话失败条、通用 InfinityStatusStrip、
//    草稿超预算条、顶部启动/同步警示横幅）；
// 2. 去除重边框色块盒与胶囊按钮割裂感，彻底取消右侧突兀孤立的「×」图标；
// 3. 完整保留取消/忽略能力：统一采用「极轻低权次动作（暂不 / 忽略 / 收起）」+「左滑忽略」双路径，
//    符合视觉宪法“无裸文字（保留极微 6dp 触控轻面）、零重框、零 Emoji、深浅双色统一”。
// =================================================================================================

private fun stripProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

@Composable
private fun StripProtoFrame(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(preferences = stripProtoPrefs(dark)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun StripProtoHeading(
    title: String,
    tag: String,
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
            shape = RoundedCornerShape(6.dp),
            color = accent.copy(alpha = if (dark) 0.14f else 0.10f),
        ) {
            Text(
                text = tag,
                style = InfinityTypography.labelSmall,
                color = accent,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * 沉浸式微动作标签钮（6dp 柔角、26dp 视觉高，告别全胶囊与厚边框）：
 * - primaryTone: 语义主题淡染底（无重外框），锚定唯一主动作（生成 / 重试 / 存入工作区）；
 * - secondaryTone: 极微中性底面（深 5% 白 / 浅 5% 墨），承接次动作（微调 / 换模型）；
 * - quietDismiss: 极低存在感收口底面（深 3.5% 白 / 浅 3.5% 墨 + 柔和次级字色），替代右侧孤立「×」，
 *   有边界不违反“禁止裸文字”，且绝不抢主视线。
 */
private enum class ImmersiveActionTone { Primary, Secondary, QuietDismiss }

@Composable
private fun ImmersiveInlineAction(
    label: String,
    tone: ImmersiveActionTone,
    accent: Color,
    icon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = RoundedCornerShape(6.dp)
    val bg = when (tone) {
        ImmersiveActionTone.Primary -> accent.copy(alpha = if (dark) 0.16f else 0.12f)
        ImmersiveActionTone.Secondary -> if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.onSurface.copy(alpha = 0.055f)
        ImmersiveActionTone.QuietDismiss -> if (dark) InfinityPureWhite.copy(alpha = 0.035f) else scheme.onSurface.copy(alpha = 0.035f)
    }
    val fg = when (tone) {
        ImmersiveActionTone.Primary -> accent
        ImmersiveActionTone.Secondary -> scheme.onSurface.copy(alpha = 0.88f)
        ImmersiveActionTone.QuietDismiss -> scheme.onSurfaceVariant.copy(alpha = 0.78f)
    }
    val border = when (tone) {
        ImmersiveActionTone.Primary -> accent.copy(alpha = if (dark) 0.24f else 0.20f)
        ImmersiveActionTone.Secondary -> Color.Transparent
        ImmersiveActionTone.QuietDismiss -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .then(if (border.alpha > 0f) Modifier.border(0.5.dp, border, shape) else Modifier)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
        }
        Text(
            text = label,
            style = InfinityTypography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (tone == ImmersiveActionTone.Primary) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// -------------------------------------------------------------------------------------------------
// 方向一（推荐）：光学左渐隐雾带（Obsidian Optical Veil）
// - 零封闭外框、零圆角方盒；
// - 左侧 2dp 语义光学竖标 + 向右 7% → 0% 水平渐隐微光雾带，右侧直接消融进背景画布；
// - 动作全部自然左对齐落在正文下方（主动作 + 次动作 + 极轻「暂不/忽略/收起」），告别右侧孤立「×」，
//   并辅以触屏左滑忽略。
// -------------------------------------------------------------------------------------------------
@Composable
private fun OpticalVeilStrip(
    icon: ImageVector,
    accent: Color,
    eyebrow: String?,
    title: String,
    detail: String? = null,
    actions: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val veilBrush = Brush.horizontalGradient(
        0.0f to accent.copy(alpha = if (dark) 0.11f else 0.08f),
        0.55f to accent.copy(alpha = if (dark) 0.035f else 0.025f),
        1.0f to Color.Transparent,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 8.dp, bottomEnd = 8.dp))
            .background(veilBrush)
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        0.0f to accent.copy(alpha = 0.25f),
                        0.2f to accent.copy(alpha = if (dark) 0.90f else 0.82f),
                        0.8f to accent.copy(alpha = if (dark) 0.90f else 0.82f),
                        1.0f to accent.copy(alpha = 0.25f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(top = 2.dp).size(15.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (eyebrow != null) {
                        Text(
                            text = eyebrow,
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = accent.copy(alpha = if (dark) 0.92f else 0.88f),
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = title,
                        style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (detail != null) {
                        Text(
                            text = detail,
                            style = InfinityTypography.bodySmall.copy(fontSize = 12.sp),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(start = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                actions()
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// 方向二：极简书页边注（Editorial Rail · 纯净零底色）
// - 彻底零底色、零外框；仅保留左侧 2dp 静谧竖线 + 紧凑排版；
// - 读起来完全像小说/文档中的边注或场记提示，零色块割裂感。
// -------------------------------------------------------------------------------------------------
@Composable
private fun EditorialRailStrip(
    icon: ImageVector,
    accent: Color,
    eyebrow: String?,
    title: String,
    actions: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = 3.dp)
                .width(2.dp)
                .fillMaxHeight()
                .background(accent.copy(alpha = if (dark) 0.72f else 0.65f), CircleShape),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                if (eyebrow != null) {
                    Text(
                        text = eyebrow,
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = accent,
                        maxLines = 1,
                    )
                }
                Text(
                    text = title,
                    style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.padding(start = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                actions()
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// 方向三：上下发丝线静谧书摘带（Hairline Divider Band）
// - 无左右硬边框与圆角卡片盒，用极细 0.5dp 语义渐变发丝线夹出单带；
// - 单行空间更紧凑，适合密集设置页与状态反馈，无右侧孤立「×」。
// -------------------------------------------------------------------------------------------------
@Composable
private fun HairlineBandStrip(
    icon: ImageVector,
    accent: Color,
    title: String,
    actions: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val lineBrush = Brush.horizontalGradient(
        0.0f to accent.copy(alpha = if (dark) 0.34f else 0.26f),
        0.7f to scheme.outlineVariant.copy(alpha = if (dark) 0.22f else 0.32f),
        1.0f to Color.Transparent,
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(lineBrush))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            Text(
                text = title,
                style = InfinityTypography.bodySmall.copy(fontSize = 13.sp),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(lineBrush))
    }
}

@Composable
private fun ImmersiveStripCompareContent() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val errColor = if (domain.isDark) domain.ragError else scheme.error

    // 上下文锚定：模拟一段真实的剧场正文，让用户一眼感知“沉浸感”
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "温瑜靠在墙边，白大褂下摆被潮气贴住小腿。她垂眼看着漫过来的水线：“这雨要下三天，我建议先把低三层的门封了。”",
            style = InfinityTypography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 22.sp),
            color = scheme.onSurface,
        )
    }

    // =========================================================================
    // 方向 1（推荐）：光学左渐隐雾带（Obsidian Optical Veil）
    // =========================================================================
    StripProtoHeading(
        title = "方向 1 · 光学左渐隐雾带",
        tag = "推荐 · 零方盒 · 零孤立 ×",
        accent = scheme.primary,
    )
    OpticalVeilStrip(
        icon = Icons.Rounded.AutoAwesome,
        accent = scheme.primary,
        eyebrow = "建议绘制插画",
        title = "雨夜老楼道停电瞬间",
    ) {
        ImmersiveInlineAction("生成", ImmersiveActionTone.Primary, scheme.primary)
        ImmersiveInlineAction("微调", ImmersiveActionTone.Secondary, scheme.primary)
        ImmersiveInlineAction("暂不", ImmersiveActionTone.QuietDismiss, scheme.primary)
    }
    OpticalVeilStrip(
        icon = Icons.Rounded.ErrorOutline,
        accent = errColor,
        eyebrow = null,
        title = "绘制失败：上游连接超时",
    ) {
        ImmersiveInlineAction("重试", ImmersiveActionTone.Primary, errColor, Icons.Rounded.Refresh)
        ImmersiveInlineAction("忽略", ImmersiveActionTone.QuietDismiss, errColor)
    }

    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.22f))

    // =========================================================================
    // 方向 2：极简书页边注（Editorial Rail）
    // =========================================================================
    StripProtoHeading(
        title = "方向 2 · 极简书页边注",
        tag = "零底色 · 最静谧",
        accent = scheme.secondary,
    )
    EditorialRailStrip(
        icon = Icons.Rounded.AutoAwesome,
        accent = scheme.primary,
        eyebrow = "建议绘制",
        title = "雨夜老楼道停电瞬间",
    ) {
        ImmersiveInlineAction("生成", ImmersiveActionTone.Primary, scheme.primary)
        ImmersiveInlineAction("微调", ImmersiveActionTone.Secondary, scheme.primary)
        ImmersiveInlineAction("暂不", ImmersiveActionTone.QuietDismiss, scheme.primary)
    }
    EditorialRailStrip(
        icon = Icons.Rounded.ErrorOutline,
        accent = errColor,
        eyebrow = null,
        title = "绘制失败：上游连接超时",
    ) {
        ImmersiveInlineAction("重试", ImmersiveActionTone.Primary, errColor, Icons.Rounded.Refresh)
        ImmersiveInlineAction("忽略", ImmersiveActionTone.QuietDismiss, errColor)
    }

    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.22f))

    // =========================================================================
    // 方向 3：上下发丝线静谧书摘带（Hairline Band）
    // =========================================================================
    StripProtoHeading(
        title = "方向 3 · 发丝线书摘带",
        tag = "无侧框 · 紧凑单带",
        accent = scheme.tertiary,
    )
    HairlineBandStrip(
        icon = Icons.Rounded.AutoAwesome,
        accent = scheme.primary,
        title = "建议绘制 · 雨夜老楼道停电瞬间",
    ) {
        ImmersiveInlineAction("生成", ImmersiveActionTone.Primary, scheme.primary)
        ImmersiveInlineAction("暂不", ImmersiveActionTone.QuietDismiss, scheme.primary)
    }
    HairlineBandStrip(
        icon = Icons.Rounded.ErrorOutline,
        accent = errColor,
        title = "绘制失败：上游连接超时",
    ) {
        ImmersiveInlineAction("重试", ImmersiveActionTone.Primary, errColor)
        ImmersiveInlineAction("忽略", ImmersiveActionTone.QuietDismiss, errColor)
    }
}

@Composable
private fun FullSiteStripCatalogContent() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val errColor = if (domain.isDark) domain.ragError else scheme.error

    // 以「方向 1 · 光学左渐隐雾带」统一承载全站全部 5 大类现役内联卡片条
    StripProtoHeading(
        title = "全站 5 类现役条带统一效果预览",
        tag = "方向 1 统一落位",
        accent = scheme.primary,
    )

    // 1. 对话/剧场生成失败条（InfinityInlineFailureStrip — PipelineBubble / TheaterStageChrome）
    Text("1 · 对话 / 剧场回复失败（原全边框红底卡 + ×）", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
    OpticalVeilStrip(
        icon = Icons.Rounded.ErrorOutline,
        accent = errColor,
        eyebrow = "模型连接中断",
        title = "上游服务响应超时，未扣除本轮上下文",
        detail = "HTTP 504 · deepseek-v4.1-flash",
    ) {
        ImmersiveInlineAction("重试", ImmersiveActionTone.Primary, errColor, Icons.Rounded.Refresh)
        ImmersiveInlineAction("换模型", ImmersiveActionTone.Secondary, errColor)
        ImmersiveInlineAction("详情", ImmersiveActionTone.Secondary, errColor)
        ImmersiveInlineAction("忽略", ImmersiveActionTone.QuietDismiss, errColor)
    }

    // 2. 剧场画室待审批 & 建议绘制（TheaterStudioStageUi 4 处）
    Text("2 · 剧场画室建议绘制 / 待审批（原 4 处手绘框条 + ×）", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
    OpticalVeilStrip(
        icon = Icons.Rounded.WarningAmber,
        accent = domain.warning,
        eyebrow = "画室待确认",
        title = "生图工具正在等待审批确认",
    ) {
        ImmersiveInlineAction("去处理", ImmersiveActionTone.Primary, domain.warning)
        ImmersiveInlineAction("刷新状态", ImmersiveActionTone.Secondary, domain.warning)
    }

    // 3. 输入区草稿超预算（DraftBudgetNoticeBar — ChatScreen）
    Text("3 · 输入区附件超预算条（原琥珀框条）", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
    OpticalVeilStrip(
        icon = Icons.Rounded.WarningAmber,
        accent = domain.warning,
        eyebrow = null,
        title = "当前草稿约 42K，超出模型 32K 上下文上限",
    ) {
        ImmersiveInlineAction("存入工作区", ImmersiveActionTone.Primary, domain.warning)
        ImmersiveInlineAction("换模型", ImmersiveActionTone.Secondary, domain.warning)
    }

    // 4. 全站通用状态条（InfinityStatusStrip — 35 处：设置测速/制作/SSH/资料库/钥匙串/同步）
    Text("4 · 通用状态条（全站 35 处：设置 / 制作 / SSH / 资料库）", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
    OpticalVeilStrip(
        icon = Icons.Rounded.CheckCircle,
        accent = domain.success,
        eyebrow = null,
        title = "连接成功 · 延迟 186 ms",
    ) {
        ImmersiveInlineAction("收起", ImmersiveActionTone.QuietDismiss, domain.success)
    }
    OpticalVeilStrip(
        icon = Icons.Rounded.Info,
        accent = domain.info,
        eyebrow = null,
        title = "SSH 终端连接已断开，历史日志仍可查看",
    ) {
        ImmersiveInlineAction("重新连接", ImmersiveActionTone.Primary, domain.info)
        ImmersiveInlineAction("收起", ImmersiveActionTone.QuietDismiss, domain.info)
    }

    // 5. 顶部启动 / 写入暂停 / 冲突警示横幅（StartupIssuesUi / AgentEditConflictViews）
    Text("5 · 顶部异常 / 冲突横幅（首页 / 会话顶栏 / 编辑器）", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
    OpticalVeilStrip(
        icon = Icons.Rounded.Lock,
        accent = domain.warning,
        eyebrow = "工作区保护",
        title = "当前会话绑定的目录不可用，已暂停写入",
    ) {
        ImmersiveInlineAction("查看处理", ImmersiveActionTone.Primary, domain.warning, Icons.Rounded.ChevronRight)
    }
}

@Preview(name = "Immersive Compare Dark", widthDp = 411, heightDp = 920, showBackground = true)
@Composable
internal fun ImmersiveStripCompareDarkPreview() {
    StripProtoFrame(dark = true) { ImmersiveStripCompareContent() }
}

@Preview(name = "Immersive Compare Light", widthDp = 411, heightDp = 920, showBackground = true)
@Composable
internal fun ImmersiveStripCompareLightPreview() {
    StripProtoFrame(dark = false) { ImmersiveStripCompareContent() }
}

@Preview(name = "FullSite Strips Dark", widthDp = 411, heightDp = 960, showBackground = true)
@Composable
internal fun ImmersiveStripFullSiteDarkPreview() {
    StripProtoFrame(dark = true) { FullSiteStripCatalogContent() }
}

@Preview(name = "FullSite Strips Light", widthDp = 411, heightDp = 960, showBackground = true)
@Composable
internal fun ImmersiveStripFullSiteLightPreview() {
    StripProtoFrame(dark = false) { FullSiteStripCatalogContent() }
}
