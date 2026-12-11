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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ComposerIslandStyle
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.LocalComposerIslandStyle
import com.promenar.infinity.ui.chat.components.RunDockLabel
import com.promenar.infinity.ui.chat.components.RunDockRow
import com.promenar.infinity.ui.chat.components.RunDockTone
import com.promenar.infinity.ui.chat.components.RunDockUiState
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
 * 隔离高保真原型：`theater-composer-concentric-v1`
 *
 * 复用真实 `ChatComposerIslandShell`、`LocalComposerIslandStyle` 与 `GenerationStatusButton` 对比方案 A 软方同心几何：
 * - A-20（已确认，与全站 20dp 卡片 / ComposerIslandVariant.LAYERED 同系）：
 *   外框 20dp · 顶槽留白 horizontal 10dp / vertical 9dp · 顶槽芯片与「2 在场」统一 30dp 高 + 10dp 圆角 ·
 *   底栏左侧工具键 10dp 圆角 · 右下同步队列钮与发送键保持圆形（与智能体会话一致）。
 * - A-22（备选，略圆润）：
 *   外框 22dp · 顶槽芯片与「2 在场」12dp 圆角 · 底栏工具键与同步队列钮 12dp 圆角 · 发送键 14dp 圆角（14 + 8 = 22dp）。
 * - 现行基线对照（28dp 外框 + 10dp/8dp 内键 + 圆形发送键），直观呈现四角同心收敛效果。
 */

private val StyleCurrent28 = ComposerIslandStyle()

private val StyleConcentricA20 = ComposerIslandStyle(
    corner = 20.dp,
    sendCorner = null,
    chipCorner = 10.dp,
)

private val StyleConcentricA22 = ComposerIslandStyle(
    corner = 22.dp,
    sendCorner = 14.dp,
    chipCorner = 12.dp,
)

@Composable
private fun ConcentricPrototypeTheme(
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
    name = "1. 深色 384dp 展开舞台：A-20 推荐 vs A-22 备选 vs 现行 28dp",
    widthDp = 384,
    heightDp = 760,
    showBackground = true,
)
@Composable
internal fun TheaterComposerConcentricCompareDarkPreview() {
    ConcentricPrototypeTheme(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ProtoSectionLabel(
                title = "方案 A-20（已确认 · 20dp 软方同心 + 圆形发送/队列）",
                subtitle = "外角 20dp · 顶/底工具键 10dp · 右下发送与队列键保持圆形",
                highlight = true,
            )
            ProtoRealComposerSample(
                islandStyle = StyleConcentricA20,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 9.dp,
                chipCorner = 10.dp,
                badgeHeight = 30.dp,
                badgeCorner = 10.dp,
                queueShape = CircleShape,
                compactToolbar = true,
                isPrivate = false,
                isGenerating = false,
                hasDraft = false,
                queuedCount = 0,
                showActionTiles = true,
            )

            ProtoSectionLabel(
                title = "方案 A-22（备选 · 稍圆润软方）",
                subtitle = "外角 22dp · 顶/底键 12dp · 发送键 14dp",
                highlight = false,
            )
            ProtoRealComposerSample(
                islandStyle = StyleConcentricA22,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 9.dp,
                chipCorner = 12.dp,
                badgeHeight = 30.dp,
                badgeCorner = 12.dp,
                queueShape = InfinityShapeTokens.Medium,
                compactToolbar = true,
                isPrivate = false,
                isGenerating = false,
                hasDraft = true,
                queuedCount = 0,
                showActionTiles = false,
            )

            ProtoSectionLabel(
                title = "现行对照（28dp 外角 · 顶槽 10dp/8dp 顶角）",
                subtitle = "仅作对比：45° 对角线斜距被压窄至 ~4.7dp",
                highlight = false,
            )
            ProtoRealComposerSample(
                islandStyle = StyleCurrent28,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 7.dp,
                chipCorner = 10.dp,
                badgeHeight = 28.dp,
                badgeCorner = 8.dp,
                queueShape = CircleShape,
                compactToolbar = true,
                isPrivate = false,
                isGenerating = false,
                hasDraft = false,
                queuedCount = 0,
                showActionTiles = false,
            )
        }
    }
}

@Preview(
    name = "2. 浅色 390dp 外屏：A-20 公开态 + 私聊态 + 同步排队态",
    widthDp = 390,
    heightDp = 760,
    showBackground = true,
)
@Composable
internal fun TheaterComposerConcentricStatesLightPreview() {
    ConcentricPrototypeTheme(dark = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ProtoSectionLabel(
                title = "A-20 · 公开指令态（含待选指令砖）",
                subtitle = "云白浅色体系 · 顶槽 30dp/10dp · 底左 34dp/10dp · 发送/队列圆形",
                highlight = true,
            )
            ProtoRealComposerSample(
                islandStyle = StyleConcentricA20,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 9.dp,
                chipCorner = 10.dp,
                badgeHeight = 30.dp,
                badgeCorner = 10.dp,
                queueShape = CircleShape,
                compactToolbar = false,
                isPrivate = false,
                isGenerating = false,
                hasDraft = false,
                queuedCount = 0,
                showActionTiles = true,
            )

            ProtoSectionLabel(
                title = "A-20 · 私聊态（主持人/苏晚/老赵 + 世界结算）",
                subtitle = "右侧「世界结算」同为 30dp/10dp，与右上 20dp 弧线严格同心",
                highlight = false,
            )
            ProtoRealComposerSample(
                islandStyle = StyleConcentricA20,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 9.dp,
                chipCorner = 10.dp,
                badgeHeight = 30.dp,
                badgeCorner = 10.dp,
                queueShape = CircleShape,
                compactToolbar = false,
                isPrivate = true,
                isGenerating = false,
                hasDraft = true,
                queuedCount = 2,
                showActionTiles = false,
            )
        }
    }
}

@Preview(
    name = "3. 深色 360dp × 1.15x 窄屏大字号：A-20 待机与生成态",
    widthDp = 360,
    heightDp = 560,
    fontScale = 1.15f,
    showBackground = true,
)
@Composable
internal fun TheaterComposerConcentricNarrowLargeFontPreview() {
    ConcentricPrototypeTheme(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ProtoSectionLabel(
                title = "A-20 · 360dp × 1.15x 紧凑底栏",
                subtitle = "融景自动收拢为 34dp/10dp 图标钮 · 6 控件零挤压",
                highlight = true,
            )
            ProtoRealComposerSample(
                islandStyle = StyleConcentricA20,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 9.dp,
                chipCorner = 10.dp,
                badgeHeight = 30.dp,
                badgeCorner = 10.dp,
                queueShape = CircleShape,
                compactToolbar = true,
                isPrivate = false,
                isGenerating = false,
                hasDraft = true,
                queuedCount = 1,
                showActionTiles = false,
            )

            ProtoSectionLabel(
                title = "A-20 · 生成中运行坞 + 圆形停止键",
                subtitle = "顶槽平滑退场，运行坞自然贴合 20dp 外框",
                highlight = false,
            )
            ProtoRealComposerSample(
                islandStyle = StyleConcentricA20,
                deckHorizontalInset = 10.dp,
                deckVerticalInset = 9.dp,
                chipCorner = 10.dp,
                badgeHeight = 30.dp,
                badgeCorner = 10.dp,
                queueShape = CircleShape,
                compactToolbar = true,
                isPrivate = false,
                isGenerating = true,
                hasDraft = false,
                queuedCount = 0,
                showActionTiles = false,
            )
        }
    }
}

@Composable
private fun ProtoSectionLabel(
    title: String,
    subtitle: String,
    highlight: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = InfinityTypography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) scheme.primary else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = InfinityTypography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoRealComposerSample(
    islandStyle: ComposerIslandStyle,
    deckHorizontalInset: Dp,
    deckVerticalInset: Dp,
    chipCorner: Dp,
    badgeHeight: Dp,
    badgeCorner: Dp,
    queueShape: Shape,
    compactToolbar: Boolean,
    isPrivate: Boolean,
    isGenerating: Boolean,
    hasDraft: Boolean,
    queuedCount: Int,
    showActionTiles: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val chipShape = RoundedCornerShape(chipCorner)
    val badgeShape = RoundedCornerShape(badgeCorner)
    val deckHeaderBg = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.surfaceContainerLow.copy(alpha = 0.72f)
    val deckDivider = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f)
    val neutralFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val neutralBorder = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.50f)
    val borderOverride = when {
        isPrivate -> BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.50f))
        else -> BorderStroke(0.95.dp, scheme.primary.copy(alpha = 0.34f))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showActionTiles) {
            val tileShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("先喝汤暖身", "去仓库盘货", "找陆蔓谈柴油").forEach { label ->
                    Surface(
                        shape = tileShape,
                        color = neutralFill,
                        border = BorderStroke(0.75.dp, neutralBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .padding(start = 6.dp, end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(scheme.primary.copy(alpha = 0.85f)),
                            )
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = label,
                                style = InfinityTypography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalComposerIslandStyle provides islandStyle) {
            ChatComposerIslandShell(
                text = if (hasDraft) "先让老赵把柴油单留着，等下顺路去东仓看一眼" else "",
                placeholder = if (isPrivate) "向苏晚发私聊意图…" else "输入简短行动意图，或发「继续」顺延…",
                onTextChange = {},
                canSubmit = hasDraft || queuedCount > 0,
                onSubmit = {},
                isGenerating = isGenerating,
                borderOverride = borderOverride,
                runDockVisible = isGenerating,
                runDockSessionKey = "proto_${islandStyle.corner}_${isGenerating}",
                placeholderSingleLine = true,
                runDock = {
                    RunDockRow(
                        state = RunDockUiState(
                            tone = RunDockTone.RUNNING,
                            label = RunDockLabel.Step("老赵 正在回应…"),
                        ),
                        onOpen = {},
                        startedAt = null,
                    )
                },
                topContent = {
                    if (!isGenerating) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(deckHeaderBg)
                                    .padding(horizontal = deckHorizontalInset, vertical = deckVerticalInset),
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
                                    if (!isPrivate) {
                                        Row(
                                            modifier = Modifier
                                                .height(30.dp)
                                                .clip(chipShape)
                                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                                .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), chipShape)
                                                .padding(horizontal = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Campaign,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "旁白",
                                                style = InfinityTypography.labelMedium,
                                                color = scheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    } else {
                                        ProtoDeckActorChip(
                                            initial = "主",
                                            name = "主持人",
                                            accent = scheme.primary,
                                            selected = false,
                                            isPrivate = true,
                                            shape = chipShape,
                                            neutralFill = neutralFill,
                                            neutralBorder = neutralBorder,
                                        )
                                    }
                                    ProtoDeckActorChip(
                                        initial = "苏",
                                        name = "苏晚",
                                        accent = domain.success,
                                        selected = isPrivate,
                                        isPrivate = isPrivate,
                                        shape = chipShape,
                                        neutralFill = neutralFill,
                                        neutralBorder = neutralBorder,
                                    )
                                    ProtoDeckActorChip(
                                        initial = "老",
                                        name = "老赵",
                                        accent = domain.info,
                                        selected = false,
                                        isPrivate = isPrivate,
                                        shape = chipShape,
                                        neutralFill = neutralFill,
                                        neutralBorder = neutralBorder,
                                    )
                                }

                                if (isPrivate) {
                                    Row(
                                        modifier = Modifier
                                            .height(30.dp)
                                            .clip(chipShape)
                                            .background(scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f))
                                            .border(0.75.dp, scheme.primary.copy(alpha = 0.48f), chipShape)
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "世界结算",
                                            style = InfinityTypography.labelMedium,
                                            color = scheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .height(badgeHeight)
                                            .clip(badgeShape)
                                            .background(
                                                if (dark) scheme.surfaceContainerHighest.copy(alpha = 0.75f)
                                                else scheme.surfaceContainerHigh,
                                            )
                                            .padding(horizontal = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "2 在场",
                                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
                        }
                    }
                },
            ) { islandMaterial ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProtoToolbarControl(
                        icon = if (isPrivate) Icons.Rounded.Lock else Icons.Rounded.Forum,
                        label = if (isPrivate) "私聊" else "公开",
                        active = isPrivate,
                        trailingChevron = true,
                        shape = chipShape,
                    )
                    ProtoToolbarControl(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "指令",
                        active = true,
                        trailingChevron = false,
                        shape = chipShape,
                    )
                    if (compactToolbar) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(chipShape)
                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), chipShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        ProtoToolbarControl(
                            icon = Icons.Rounded.PhotoLibrary,
                            label = "融景",
                            active = true,
                            trailingChevron = true,
                            shape = chipShape,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContextCircularIndicator(
                        progress = 0.24f,
                        color = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(Modifier.width(4.dp))

                val canQueue = hasDraft && !isGenerating
                val queueFill = when {
                    canQueue -> scheme.primary.copy(alpha = if (dark) 0.18f else 0.11f)
                    dark -> scheme.surfaceContainerHigh
                    else -> islandMaterial.chip
                }
                val queueBorder = when {
                    canQueue -> scheme.primary.copy(alpha = 0.48f)
                    dark -> InfinityPureWhite.copy(alpha = 0.10f)
                    else -> scheme.outlineVariant.copy(alpha = 0.50f)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(queueShape)
                        .background(queueFill)
                        .border(0.65.dp, queueBorder, queueShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = if (canQueue) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.50f),
                        modifier = Modifier.size(17.dp),
                    )
                }

                Spacer(Modifier.width(6.dp))

                val totalSyncCount = queuedCount + if (hasDraft) 1 else 0
                Box {
                    GenerationStatusButton(
                        status = if (isGenerating) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                        onSend = {},
                        onStop = {},
                        onDismissError = {},
                        enabled = totalSyncCount > 0,
                        isModelSelected = true,
                    )
                    if (queuedCount > 0 && !isGenerating) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(scheme.inverseSurface)
                                .border(1.2.dp, scheme.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = totalSyncCount.toString(),
                                style = InfinityTypography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 10.sp),
                                color = scheme.inverseOnSurface,
                                fontWeight = FontWeight.Bold,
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

@Composable
private fun ProtoDeckActorChip(
    initial: String,
    name: String,
    accent: Color,
    selected: Boolean,
    isPrivate: Boolean,
    shape: Shape,
    neutralFill: Color,
    neutralBorder: Color,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val fill = when {
        selected && isPrivate -> scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f)
        selected -> accent.copy(alpha = if (dark) 0.20f else 0.12f)
        else -> neutralFill
    }
    val border = when {
        selected && isPrivate -> scheme.primary.copy(alpha = 0.48f)
        selected -> accent.copy(alpha = 0.48f)
        else -> neutralBorder
    }
    val fg = if (selected) (if (isPrivate) scheme.primary else accent) else scheme.onSurface
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(fill)
            .border(if (selected) 0.75.dp else 0.55.dp, border, shape)
            .padding(start = 5.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (dark) 0.34f else 0.20f))
                .border(0.5.dp, accent.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, lineHeight = 10.sp),
                color = if (dark) InfinityPureWhite else accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (selected && isPrivate) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = name,
            style = InfinityTypography.labelMedium,
            color = fg,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProtoToolbarControl(
    icon: ImageVector,
    label: String,
    active: Boolean,
    trailingChevron: Boolean,
    shape: Shape,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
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
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
        if (trailingChevron) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = fg.copy(alpha = 0.75f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
