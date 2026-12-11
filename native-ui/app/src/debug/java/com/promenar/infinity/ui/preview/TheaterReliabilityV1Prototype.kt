package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离高保真原型：`theater-reliability-v1`
 *
 * 验收范围（3 项）：
 * 1. 剧场输入浮岛三排左缘严格对齐：顶槽「旁白」、输入光标/文字、底栏「公开」统一对齐 `10dp` 左基准，
 *    同步对齐生成态状态条左侧，消除原 21.6dp 输入文字缩进落差（零影响智能体会话）。
 * 2. 后台持续生成与自动重试态：剧场列表房间卡呈现紧凑实底「生成中」微标与当前阶段副文；
 *    房内传输波动时极简纯文字运行条实时展示琥珀微点与「请求波动，正在自动重试 (1/2)…」+ 等宽计时。
 * 3. 回合中途失败断点恢复：自动重试耗尽后已提交玩家消息与角色回复原样保留（绝不弹回输入框）；
 *    顶部弹单行错误胶囊附右置「重试」按钮，时间线末尾同步呈现可随消息滚动、可一键「重试」或「忽略」的断点恢复行。
 */

@Composable
private fun ReliabilityProtoTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(color = MaterialTheme.colorScheme.background) {
                content()
            }
        }
    }
}

@Preview(
    name = "1. 深色 390dp：三排左缘 10dp 对齐（含参考线与实效）+ 自动重试运行条",
    widthDp = 390,
    heightDp = 820,
    showBackground = true,
)
@Composable
internal fun TheaterReliabilityAlignmentAndRetryDarkPreview() {
    ReliabilityProtoTheme(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoBlockHeading(
                title = "1. 输入浮岛三排左缘对齐校验（10dp 基准线）",
                subtitle = "顶槽「旁白」= 输入光标 = 底栏「公开」外框左缘严格共线",
            )
            ProtoAlignedTheaterComposer(
                showGuideLine = true,
                showCursor = true,
                runStatusTitle = null,
                runStatusRetry = false,
            )

            ProtoBlockHeading(
                title = "2. 实效呈现（无参考线）",
                subtitle = "20dp 软方外角与 10dp 顶/底软方按钮四角同心",
            )
            ProtoAlignedTheaterComposer(
                showGuideLine = false,
                showCursor = true,
                runStatusTitle = null,
                runStatusRetry = false,
            )

            ProtoBlockHeading(
                title = "3. 上游瞬时波动自动重试态（无点阵纯文字条）",
                subtitle = "对 5xx/网络/限流自动指数退避重试，保留停止控制",
            )
            ProtoAlignedTheaterComposer(
                showGuideLine = false,
                showCursor = false,
                runStatusTitle = "请求波动，正在自动重试 (1/2)…",
                runStatusRetry = true,
            )
        }
    }
}

@Preview(
    name = "2. 深色 390dp：回合中途失败（动作胶囊 Toast + 时间线断点续跑行）",
    widthDp = 390,
    heightDp = 820,
    showBackground = true,
)
@Composable
internal fun TheaterReliabilityFailureRecoveryDarkPreview() {
    ReliabilityProtoTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProtoBlockHeading(
                title = "顶部悬浮错误胶囊（单行 + 右置重试按钮）",
                subtitle = "自动重试耗尽即刻提示，点击直接从断点续跑",
            )
            ProtoErrorActionNoticeCapsule(
                message = "主持人结算失败 · 服务端暂不可用",
                actionLabel = "重试",
            )

            Spacer(Modifier.height(2.dp))
            ProtoBlockHeading(
                title = "时间线末尾断点恢复行（随消息滚动，不钉死底栏）",
                subtitle = "已完成的角色回复保留，已发玩家内容不再弹回输入框",
            )

            // 已提交的玩家气泡
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surfaceContainerHigh,
                    border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.08f)),
                ) {
                    Text(
                        text = "“明天老赵那趟我一个人去，你留在 602 把干粮再盘一遍。”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // 已成功落盘的角色回复（苏晚）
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
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF426A54)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "苏",
                            style = InfinityTypography.labelSmall,
                            color = InfinityPureWhite,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "苏晚",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF81C79B),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "“欸？你一个人去？老赵那仓库多大啊，搬得过来吗？”她把笔往本子上一拍，又瞥了眼他发青的眼圈，“行行行，我留家里守着，清单全给你记好了。”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    lineHeight = 22.sp,
                )
            }

            // 时间线末尾：轻量断点恢复行
            ProtoTimelineBreakpointRecoveryRow(
                title = "主持人结算未完成",
                detail = "服务端暂不可用，已完成回复已保留",
            )

            Spacer(Modifier.weight(1f))

            // 底部空闲输入浮岛（输入框保持清空，绝不回弹已提交消息）
            ProtoAlignedTheaterComposer(
                showGuideLine = false,
                showCursor = false,
                runStatusTitle = null,
                runStatusRetry = false,
            )
        }
    }
}

@Preview(
    name = "3. 浅色 390dp：剧场列表后台生成态 + 浅色对齐与恢复行复验",
    widthDp = 390,
    heightDp = 820,
    showBackground = true,
)
@Composable
internal fun TheaterReliabilityHubAndLightPreview() {
    ReliabilityProtoTheme(dark = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProtoBlockHeading(
                title = "1. 剧场列表房间卡：退出房间后台持续生成态",
                subtitle = "切回列表或后台不中断回合，卡片实时呈现当前推进阶段",
            )
            ProtoHubRoomCardSample(
                title = "极寒纪元（测试房）",
                isGenerating = true,
                liveStageLabel = "主持人结算中…",
                timeText = "刚刚",
                previewText = "“行行行，我留家里守着，清单全给你记好了。”",
            )
            ProtoHubRoomCardSample(
                title = "极寒纪元：零下四十度",
                isGenerating = false,
                liveStageLabel = null,
                timeText = "14:58",
                previewText = "苏晚被冷风激得一哆嗦，抱着冲锋衣缩了缩脖子……",
            )

            ProtoBlockHeading(
                title = "2. 浅色断点恢复行与三排 10dp 对齐浮岛",
                subtitle = "核验浅色对比度、单行说明与按钮有界轮廓",
            )
            ProtoTimelineBreakpointRecoveryRow(
                title = "旁白推进未完成",
                detail = "网络连接中断，点击重试从当前步继续",
            )
            ProtoAlignedTheaterComposer(
                showGuideLine = false,
                showCursor = true,
                runStatusTitle = null,
                runStatusRetry = false,
            )
        }
    }
}

@Composable
private fun ProtoBlockHeading(
    title: String,
    subtitle: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = InfinityTypography.labelLarge,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = InfinityTypography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoAlignedTheaterComposer(
    showGuideLine: Boolean,
    showCursor: Boolean,
    runStatusTitle: String?,
    runStatusRetry: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val containerBg = if (dark) Color(0xFF14161A) else scheme.surfaceContainerLowest
    val deckHeaderBg = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.surfaceContainerLow.copy(alpha = 0.72f)
    val deckDivider = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.48f)
    val shellBorder = when {
        runStatusRetry -> domain.warning.copy(alpha = 0.45f)
        runStatusTitle != null -> scheme.primary.copy(alpha = 0.35f)
        dark -> InfinityPureWhite.copy(alpha = 0.12f)
        else -> scheme.outlineVariant.copy(alpha = 0.65f)
    }
    val guideColor = Color(0xFF38BDF8)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerBg,
        border = BorderStroke(if (runStatusTitle != null) 0.9.dp else 0.75.dp, shellBorder),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (showGuideLine) {
                        Modifier.drawWithContent {
                            drawContent()
                            val x = 10.dp.toPx()
                            drawLine(
                                color = guideColor.copy(alpha = 0.75f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f),
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (runStatusTitle != null) {
                    val dotColor = if (runStatusRetry) domain.warning else scheme.primary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(deckHeaderBg)
                            .heightIn(min = 38.dp)
                            .padding(start = 10.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = runStatusTitle,
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurface,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "0:04",
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
                } else {
                    // 顶槽：10dp 左边距
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(deckHeaderBg)
                            .padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ProtoDeckChip(
                                label = "旁白",
                                icon = Icons.Rounded.Campaign,
                                avatarInitial = null,
                                avatarColor = null,
                                accent = true,
                            )
                            ProtoDeckChip(
                                label = "苏晚",
                                icon = null,
                                avatarInitial = "苏",
                                avatarColor = Color(0xFF426A54),
                                accent = false,
                            )
                            ProtoDeckChip(
                                label = "老赵",
                                icon = null,
                                avatarInitial = "老",
                                avatarColor = Color(0xFF2E6673),
                                accent = false,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
                                .border(
                                    0.55.dp,
                                    if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.50f),
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "2 在场",
                                style = InfinityTypography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
                }

                // 输入文字与底栏区：统一 10dp 水平内边距，光标与上下按钮左缘严格共线
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .padding(top = 10.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showCursor) {
                            Box(
                                modifier = Modifier
                                    .width(1.8.dp)
                                    .height(20.dp)
                                    .background(scheme.primary),
                            )
                            Spacer(Modifier.width(1.dp))
                        }
                        Text(
                            text = "输入简短行动意图，或发「继续」顺延剧情…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ProtoBottomToolChip(
                                icon = Icons.Rounded.Forum,
                                label = "公开",
                                active = false,
                                chevron = true,
                            )
                            ProtoBottomToolChip(
                                icon = Icons.Rounded.AutoAwesome,
                                label = "指令",
                                active = true,
                                chevron = false,
                            )
                            ProtoBottomToolChip(
                                icon = Icons.Rounded.PhotoLibrary,
                                label = "映影",
                                active = false,
                                chevron = true,
                            )
                        }
                        ContextCircularIndicator(
                            progress = 0.14f,
                            color = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
                                .border(
                                    0.65.dp,
                                    if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.50f),
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant.copy(alpha = 0.50f),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        GenerationStatusButton(
                            status = if (runStatusTitle != null) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                            onSend = {},
                            onStop = {},
                            onDismissError = {},
                            enabled = false,
                            isModelSelected = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoDeckChip(
    label: String,
    icon: ImageVector?,
    avatarInitial: String?,
    avatarColor: Color?,
    accent: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = RoundedCornerShape(10.dp)
    val fill = when {
        accent -> scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f)
        dark -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLowest
    }
    val border = when {
        accent -> scheme.primary.copy(alpha = 0.42f)
        dark -> InfinityPureWhite.copy(alpha = 0.10f)
        else -> scheme.outlineVariant.copy(alpha = 0.50f)
    }
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(fill)
            .border(if (accent) 0.75.dp else 0.55.dp, border, shape)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
        } else if (avatarInitial != null && avatarColor != null) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = avatarInitial,
                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, lineHeight = 10.sp),
                    color = InfinityPureWhite,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(
            text = label,
            style = InfinityTypography.labelMedium,
            color = if (accent) scheme.primary else scheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProtoBottomToolChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    chevron: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        active -> scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f)
        dark -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLow
    }
    val border = when {
        active -> scheme.primary.copy(alpha = 0.42f)
        dark -> InfinityPureWhite.copy(alpha = 0.10f)
        else -> scheme.outlineVariant.copy(alpha = 0.50f)
    }
    val fg = if (active) scheme.primary else scheme.onSurface
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .border(if (active) 0.75.dp else 0.55.dp, border, shape)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            style = InfinityTypography.labelMedium,
            color = fg,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
        if (chevron) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = fg.copy(alpha = 0.75f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun ProtoErrorActionNoticeCapsule(
    message: String,
    actionLabel: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = domain.ragError
    val container = if (dark) Color(0xFF1A181B) else InfinityPureWhite
    val border = if (dark) accent.copy(alpha = 0.34f) else accent.copy(alpha = 0.30f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.XLarge,
        color = container,
        border = BorderStroke(0.85.dp, border),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = InfinityShapeTokens.Capsule,
                color = accent.copy(alpha = if (dark) 0.18f else 0.10f),
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.40f)),
            ) {
                Text(
                    text = actionLabel,
                    style = InfinityTypography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoTimelineBreakpointRecoveryRow(
    title: String,
    detail: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = domain.ragError
    val cardFill = if (dark) Color(0xFF17161A) else scheme.surfaceContainerLowest
    val cardBorder = accent.copy(alpha = if (dark) 0.30f else 0.28f)
    val shape = RoundedCornerShape(12.dp)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = cardFill,
        border = BorderStroke(0.75.dp, cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧强调竖条（延续黑曜石指令砖语言）
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(54.dp)
                    .background(accent.copy(alpha = 0.85f)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = InfinityTypography.labelLarge,
                        color = scheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = detail,
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 有界主操作「重试」按钮
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = scheme.primary.copy(alpha = if (dark) 0.18f else 0.11f),
                    border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.44f)),
                ) {
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "重试",
                            style = InfinityTypography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                // 有界次操作「忽略」图标按钮
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
                    border = BorderStroke(
                        0.65.dp,
                        if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.55f),
                    ),
                ) {
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "忽略失败提示",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoHubRoomCardSample(
    title: String,
    isGenerating: Boolean,
    liveStageLabel: String?,
    timeText: String,
    previewText: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val cardBase = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest
    val borderColor = when {
        isGenerating -> scheme.primary.copy(alpha = if (dark) 0.55f else 0.50f)
        else -> scheme.outlineVariant.copy(alpha = if (dark) 0.36f else 0.55f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = cardBase,
        border = BorderStroke(if (isGenerating) 1.dp else 0.75.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 头像列示意
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF426A54)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "苏",
                            style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                            color = InfinityPureWhite,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2E6673)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "老",
                        style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                        color = InfinityPureWhite,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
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
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isGenerating) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.11f))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                            )
                            Text(
                                text = "生成中",
                                style = InfinityTypography.labelSmall,
                                color = scheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = domain.info,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "玩家视角",
                            style = InfinityTypography.labelSmall,
                            color = domain.info,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "寒潮纪设定集",
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Text(
                    text = if (isGenerating && liveStageLabel != null) liveStageLabel else previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isGenerating) scheme.primary else scheme.onSurfaceVariant,
                    fontWeight = if (isGenerating) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
