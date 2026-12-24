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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

@Composable
private fun RecordingLayoutProtoTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (darkTheme) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = darkTheme,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides if (darkTheme) InfinitySurfaceMood.Obsidian else InfinitySurfaceMood.Standard,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (darkTheme) InfinityPureBlack else MaterialTheme.colorScheme.background,
                content = content,
            )
        }
    }
}

/** 严格对齐视觉栅格的紧凑图标按钮（固定 32dp 视觉槽位，消除默认 48dp 外框引发的左右基准线漂移）。 */
@Composable
private fun ProtoAlignedIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = 32.dp,
    iconSize: Dp = 20.dp,
    containerColor: Color = Color.Transparent,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun ProtoRecordingTopBar(
    title: String,
    edgePadding: Dp,
    showWideContinueButton: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = edgePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProtoAlignedIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "返回",
            tint = scheme.onSurface,
            size = 36.dp,
            iconSize = 20.dp,
            containerColor = scheme.surfaceContainerHigh,
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = InfinityTypography.titleLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "重命名录音",
                tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(15.dp),
            )
        }
        if (showWideContinueButton) {
            InfinityPillButton(
                text = "继续录音",
                onClick = {},
                tone = InfinityPillTone.NEUTRAL,
                icon = Icons.Rounded.Mic,
                compact = true,
            )
        }
        ProtoAlignedIconButton(
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = "录音操作",
            tint = scheme.onSurface,
            size = 24.dp,
            iconSize = 21.dp,
        )
    }
}

private data class ProtoSpeakerStat(
    val label: String,
    val percentText: String,
    val fraction: Float,
    val color: Color,
)

@Composable
private fun protoSpeakerStats(): List<ProtoSpeakerStat> {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    return listOf(
        ProtoSpeakerStat("说话人 1", "1%", 0.04f, scheme.primary),
        ProtoSpeakerStat("说话人 2", "40%", 0.39f, domain.warning),
        ProtoSpeakerStat("说话人 3", "15%", 0.15f, domain.success),
        ProtoSpeakerStat("说话人 4", "44%", 0.42f, scheme.tertiary),
    )
}

@Composable
private fun ProtoWaveformCard(wide: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val speakers = protoSpeakerStats()
    val barHeights = listOf(
        0.28f, 0.72f, 0.54f, 0.86f, 0.61f, 0.34f, 0.48f, 0.32f, 0.78f, 0.92f,
        0.66f, 0.44f, 0.56f, 0.80f, 0.42f, 0.62f, 0.88f, 0.74f, 0.94f, 0.68f,
        0.52f, 0.79f, 0.90f, 0.64f, 0.71f, 0.45f, 0.82f, 0.60f, 0.76f, 0.40f,
    )
    // 严格按说话人真实占比切分时间轴，确保波形柱着色与底部说话人色段 100% 映射一致
    val cumulative = buildList {
        var acc = 0f
        speakers.forEach { stat ->
            val start = acc
            acc = (acc + stat.fraction).coerceAtMost(1f)
            add(Triple(start, acc, stat.color))
        }
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.75.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (wide) 18.dp else 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "06:31",
                    style = InfinityTypography.titleLarge.copy(
                        fontFamily = InfinityMonospace,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = scheme.onSurface,
                )
                Text(
                    text = "原录音",
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
            ) {
                val count = if (wide) barHeights.size * 2 else barHeights.size
                val step = size.width / count
                val barW = (step * 0.46f).coerceIn(2.dp.toPx(), 3.2.dp.toPx())
                val midY = size.height * 0.42f
                val maxH = size.height * 0.74f
                for (i in 0 until count) {
                    val pos = (i + 0.5f) / count
                    val segColor = cumulative.firstOrNull { pos >= it.first && pos <= it.second }?.third
                        ?: speakers.last().color
                    val frac = barHeights[i % barHeights.size]
                    val h = (maxH * frac).coerceAtLeast(4.dp.toPx())
                    val x = i * step + (step - barW) / 2f
                    drawRoundRect(
                        color = segColor.copy(alpha = 0.86f),
                        topLeft = Offset(x, midY - h / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
                val trackY = size.height - 3.dp.toPx()
                val gap = 2.dp.toPx()
                cumulative.forEach { (startFrac, endFrac, segColor) ->
                    val segLeft = startFrac * size.width + gap / 2f
                    val segWidth = ((endFrac - startFrac) * size.width - gap).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = segColor.copy(alpha = 0.88f),
                        topLeft = Offset(segLeft, trackY),
                        size = Size(segWidth, 2.5.dp.toPx()),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.75f)),
            ) {
                Text(
                    text = "1×",
                    style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "播放",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

/** 统一轻胶囊下拉触发器（严格遵守视觉宪法：2–7 项原地展开下拉选单配 ⌄ 箭头）。 */
@Composable
private fun ProtoDropdownPill(
    label: String,
    leadingIcon: ImageVector,
    active: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (active) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
        border = BorderStroke(
            0.75.dp,
            if (active) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.65f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (active) scheme.primary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/**
 * 窄屏合并页签栏：将逐字稿 / 整理稿专属动作直接融进 48dp 页签行右侧，彻底消灭下方幽灵工具行；
 * 360dp + 130% 大字号下完整保留全部 3 个整理稿动作（语言 + 编辑文稿 + 导出），绝不溢出消失。
 */
@Composable
private fun ProtoNarrowMergedTabBar(
    organized: Boolean,
    compactLanguageLabel: String = "简体中文",
    compactSpacing: Boolean = false,
    highlightDropdown: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(if (compactSpacing) 14.dp else 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProtoPanelTabItem(label = "逐字稿", selected = !organized)
                ProtoPanelTabItem(label = "整理稿", selected = organized)
            }
            Spacer(Modifier.weight(1f))
            if (!organized) {
                ProtoDropdownPill(
                    label = "转写",
                    leadingIcon = Icons.Rounded.GraphicEq,
                    active = highlightDropdown,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProtoDropdownPill(
                        label = compactLanguageLabel,
                        leadingIcon = Icons.Rounded.Language,
                        active = highlightDropdown,
                    )
                    ProtoAlignedIconButton(
                        icon = Icons.Rounded.EditNote,
                        contentDescription = "编辑整理稿",
                        size = 30.dp,
                        iconSize = 20.dp,
                    )
                    ProtoAlignedIconButton(
                        icon = Icons.Rounded.IosShare,
                        contentDescription = "导出",
                        size = 24.dp,
                        iconSize = 19.dp,
                    )
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
    }
}

@Composable
private fun ProtoPanelTabItem(label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = InfinityTypography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(34.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                    .background(scheme.primary),
            )
        }
    }
}

/** 模拟 InfinityDropdownMenu 真实抬升表面（深色使用 elevated surfaceContainerHigh + 0.75dp 描边，与纯黑画布拉开清晰层级）。 */
@Composable
private fun ProtoDropdownPreviewCard(
    darkTheme: Boolean,
    widthDp: Int,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (darkTheme) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest,
        border = BorderStroke(
            0.75.dp,
            if (darkTheme) scheme.outline.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.75f),
        ),
        modifier = Modifier
            .width(widthDp.dp)
            .shadow(if (darkTheme) 12.dp else 8.dp, shape),
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            content()
        }
    }
}

/** 静态预览菜单项（同心圆角 8dp，匹配真实 InfinityMenuItem 尺寸与选中态，避免 Layoutlib 自动给首个可点节点画焦点框）。 */
@Composable
private fun ProtoMenuOptionRow(
    label: String,
    leadingIcon: ImageVector? = null,
    selected: Boolean? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected == true) scheme.primary.copy(alpha = 0.14f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = InfinityTypography.bodyMedium.copy(
                fontWeight = if (selected == true) FontWeight.Medium else FontWeight.Normal,
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f),
        )
        if (selected == true) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ProtoSpeakerStrip(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val speakers = protoSpeakerStats()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        speakers.forEach { stat ->
            Surface(shape = CircleShape, color = stat.color.copy(alpha = 0.14f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(6.dp).background(stat.color, CircleShape))
                    Text(
                        text = stat.label,
                        style = InfinityTypography.labelMedium.copy(fontSize = 11.5.sp),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = stat.percentText,
                        style = InfinityTypography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontFamily = InfinityMonospace,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoTranscriptUtterance(
    time: String,
    speaker: String,
    speakerColor: Color,
    body: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityPillButton(
                text = time,
                onClick = {},
                tone = InfinityPillTone.NEUTRAL,
                icon = Icons.Rounded.PlayArrow,
                compact = true,
            )
            Surface(shape = CircleShape, color = speakerColor.copy(alpha = 0.14f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(7.dp).background(speakerColor, CircleShape))
                    Text(
                        text = speaker,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurface,
                    )
                }
            }
        }
        Text(
            text = body,
            style = InfinityTypography.bodyLarge.forReading(),
            color = scheme.onSurface,
        )
    }
}

@Composable
private fun ProtoProvenanceRow() {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(15.dp),
        )
        InfinityMetaLine(
            segments = listOf("云端", "Gemini 3.5 Flash", "今天 20:51"),
            style = InfinityTypography.labelMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 修复后的 Mermaid 流程图示意：所有连线严格贴合节点边框、一二层父子连线完整、叶节点等高居中、底部紧凑无多余留白。 */
@Composable
private fun ProtoHealthyMermaidCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProtoDiagramNode("技术与工具选型", emphasized = true)
                // 顶层 → 一层三支连线（零间隙直连边框）
                Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                    val colW = (size.width - 16.dp.toPx()) / 3f
                    val leftX = colW / 2f
                    val midX = size.width / 2f
                    val rightX = size.width - colW / 2f
                    val midY = size.height * 0.48f
                    val stroke = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val path = Path().apply {
                        moveTo(midX, 0f); lineTo(midX, midY)
                        moveTo(leftX, midY); lineTo(rightX, midY)
                        moveTo(leftX, midY); lineTo(leftX, size.height)
                        moveTo(midX, midY); lineTo(midX, size.height)
                        moveTo(rightX, midY); lineTo(rightX, size.height)
                    }
                    drawPath(path, scheme.outline, style = stroke)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoDiagramNode("PI / MINIMIX", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDiagramNode("小米设备部署", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDiagramNode("智能体封装", modifier = Modifier.weight(1f).fillMaxHeight())
                }
                // 一层 → 二层叶节点三路直连箭头（零间隙直连）
                Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                    val colW = (size.width - 16.dp.toPx()) / 3f
                    val centers = listOf(colW / 2f, size.width / 2f, size.width - colW / 2f)
                    val stroke = Stroke(1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val arrow = 3.5.dp.toPx()
                    centers.forEach { cx ->
                        val p = Path().apply {
                            moveTo(cx, 0f); lineTo(cx, size.height)
                            moveTo(cx - arrow, size.height - arrow); lineTo(cx, size.height); lineTo(cx + arrow, size.height - arrow)
                        }
                        drawPath(p, scheme.outline.copy(alpha = 0.85f), style = stroke)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoDiagramSubNode("评估：不建议选用\n仅纯音频单一功能", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDiagramSubNode("成本可控\n按需部署上线", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDiagramSubNode("DSH / DI 路线\n非当前首选习惯", modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ProtoAlignedIconButton(
                            icon = Icons.Rounded.ZoomIn,
                            contentDescription = "全屏查看",
                            size = 28.dp,
                            iconSize = 16.dp,
                        )
                        ProtoAlignedIconButton(
                            icon = Icons.Rounded.Download,
                            contentDescription = "导出图片",
                            size = 28.dp,
                            iconSize = 16.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoDiagramNode(
    text: String,
    emphasized: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (emphasized) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, if (emphasized) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoDiagramSubNode(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoStripCompactChip(
    text: String,
    icon: ImageVector,
    secondary: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val bg = if (secondary) {
        if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.065f)
    } else {
        if (dark) InfinityPureWhite.copy(alpha = 0.045f) else scheme.onSurface.copy(alpha = 0.04f)
    }
    val fg = if (secondary) scheme.onSurface.copy(alpha = 0.90f) else scheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = text,
            style = InfinityTypography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 无法自动修复的坏 Mermaid 块零炸弹降级条：
 * 严格遵循全站统一 [InfinityOpticalVeilContainer] + [InfinityInlineFailureStrip] 范式——
 * 标题与微动作按钮统一左对齐收于左侧光学雾带光晕内，消除右端悬空感与多余垂直空白，同时隐藏无效的放大/导出按钮。
 */
@Composable
private fun ProtoMermaidFallbackStrip() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    InfinityOpticalVeilContainer(
        accent = domain.warning,
        contentPadding = PaddingValues(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountTree,
                contentDescription = null,
                tint = domain.warning,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "图表语法有误，暂无法渲染",
                style = InfinityTypography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.padding(start = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProtoStripCompactChip(text = "源码", icon = Icons.Rounded.Code, secondary = true)
            ProtoStripCompactChip(text = "复制", icon = Icons.Rounded.ContentCopy, secondary = false)
        }
    }
}

@Composable
private fun ProtoBottomContinueBar(edgePadding: Dp = 16.dp) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = edgePadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityPillButton(
                text = "继续录音",
                onClick = {},
                tone = InfinityPillTone.NEUTRAL,
                icon = Icons.Rounded.Mic,
                compact = true,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// P1: 手机窄屏深色 · 逐字稿（页签行合并右侧「转写 ⌄」胶囊 + 精准右对齐下拉，零幽灵空行）
// ---------------------------------------------------------------------------
@Preview(name = "P1 Narrow Dark Transcript", widthDp = 411, heightDp = 880, showBackground = true)
@Composable
fun P1_RecordingNarrowDarkTranscriptPreview() {
    RecordingLayoutProtoTheme(darkTheme = true) {
        Column(modifier = Modifier.fillMaxSize()) {
            ProtoRecordingTopBar("录音 2026-12-24 20:40", edgePadding = 16.dp)
            ProtoWaveformCard(wide = false, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    ProtoNarrowMergedTabBar(organized = false, highlightDropdown = true)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProtoSpeakerStrip()
                        ProtoTranscriptUtterance(
                            time = "00:08",
                            speaker = "说话人 2",
                            speakerColor = MaterialTheme.infinityDomainColors.warning,
                            body = "最多输出结果因为以前什么全量化什么标准化你是不懂的，我自己用我的工具不就行，那我后面给他布个小米的没几个钱。老套餐拿一档的 PLUS PRO，国内审查比较松，国外大厂反代查得狠。",
                        )
                        ProtoTranscriptUtterance(
                            time = "02:42",
                            speaker = "说话人 3",
                            speakerColor = MaterialTheme.infinityDomainColors.success,
                            body = "国内本来量没那么大，而且得看你带出来以后有多少人在用、并发多少。如果一个账号平时一两台电脑，突然每天并发变成二十三十四十，那一下就是给他做测试。",
                        )
                    }
                }
                // 紧贴「转写 ⌄」胶囊底边 4dp 直接弹出（自然压盖 1px 底线，零 16dp 断层），右缘与胶囊及全页 16dp 基准线齐平
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 41.dp, end = 16.dp),
                ) {
                    ProtoDropdownPreviewCard(darkTheme = true, widthDp = 168) {
                        ProtoMenuOptionRow(label = "重新识别", leadingIcon = Icons.Rounded.Refresh)
                        ProtoMenuOptionRow(label = "本次热词", leadingIcon = Icons.Rounded.Description)
                        ProtoMenuOptionRow(label = "导出逐字稿", leadingIcon = Icons.Rounded.IosShare)
                    }
                }
            }
            ProtoBottomContinueBar(edgePadding = 16.dp)
        }
    }
}

// ---------------------------------------------------------------------------
// P2: 手机窄屏深色 · 整理稿（同排紧凑工具 + 去重平衡主标题 + 修复后 Mermaid + 左锚光学雾带降级）
// ---------------------------------------------------------------------------
@Preview(name = "P2 Narrow Dark Organized", widthDp = 411, heightDp = 940, showBackground = true)
@Composable
fun P2_RecordingNarrowDarkOrganizedPreview() {
    RecordingLayoutProtoTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        Column(modifier = Modifier.fillMaxSize()) {
            ProtoRecordingTopBar("录音 2026-12-24 20:40", edgePadding = 16.dp)
            ProtoWaveformCard(wide = false, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(6.dp))
            ProtoNarrowMergedTabBar(organized = true)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProtoProvenanceRow()
                Text(
                    text = "综合业务规划与生态布局结构化综述",
                    style = InfinityTypography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineBreak = LineBreak.Heading,
                    ),
                    color = scheme.onSurface,
                )
                Text(
                    text = "本综述整合了关于技术工具选型、套餐与风控、业务体量与测试、商业化逻辑以及角色定位的多方要点，旨在厘清当前技术路径与推进计划。",
                    style = InfinityTypography.bodyMedium.forReading(),
                    color = scheme.onSurfaceVariant,
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                Text(
                    text = "一、技术与工具选型",
                    style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
                ProtoHealthyMermaidCard()
                ProtoMermaidFallbackStrip()
            }
            ProtoBottomContinueBar(edgePadding = 16.dp)
        }
    }
}

// ---------------------------------------------------------------------------
// P3: 手机 360dp 浅色 130% 大字号 · 整理稿（完整保留 3 个整理稿动作 + 语言下拉右缘零误差贴合）
// ---------------------------------------------------------------------------
@Preview(name = "P3 Narrow 360 Light LargeFont", widthDp = 360, heightDp = 820, fontScale = 1.3f, showBackground = true)
@Composable
fun P3_RecordingNarrow360LightLargeFontPreview() {
    RecordingLayoutProtoTheme(darkTheme = false) {
        val scheme = MaterialTheme.colorScheme
        Column(modifier = Modifier.fillMaxSize()) {
            ProtoRecordingTopBar("录音 2026-12-24 20:40", edgePadding = 16.dp)
            ProtoWaveformCard(wide = false, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    ProtoNarrowMergedTabBar(
                        organized = true,
                        compactLanguageLabel = "中文",
                        compactSpacing = true,
                        highlightDropdown = true,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProtoProvenanceRow()
                        Text(
                            text = "综合业务规划与生态布局结构化综述",
                            style = InfinityTypography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineBreak = LineBreak.Heading,
                            ),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "本综述整合了技术工具选型、套餐与风控、业务体量与测试以及商业化逻辑。",
                            style = InfinityTypography.bodyMedium.forReading(),
                            color = scheme.onSurfaceVariant,
                        )
                        ProtoMermaidFallbackStrip()
                    }
                }
                // 紧贴「🌐 中文 ⌄」胶囊底边 4dp 弹出（左缘与胶囊左缘对齐、右缘不超出 16dp 内容边界，绝不飘到「整理稿」Tab 下方）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 43.dp, end = 16.dp),
                ) {
                    ProtoDropdownPreviewCard(darkTheme = false, widthDp = 148) {
                        ProtoMenuOptionRow(label = "简体中文", selected = true)
                        ProtoMenuOptionRow(label = "English", selected = false)
                        ProtoMenuOptionRow(label = "日本語", selected = false)
                    }
                }
            }
            ProtoBottomContinueBar(edgePadding = 16.dp)
        }
    }
}

// ---------------------------------------------------------------------------
// P4 & P5: 折叠屏内屏 / macOS 宽屏双栏对照（统一 20dp 栅格、空闲态继续录音上移顶栏释放阅读区、补齐完整 4 说话人）
// ---------------------------------------------------------------------------
@Composable
private fun ProtoWideDualPane(darkTheme: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        ProtoRecordingTopBar(
            title = "录音 2026-12-24 20:40",
            edgePadding = 20.dp,
            showWideContinueButton = true,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
        ) {
            ProtoWaveformCard(wide = true)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // 左栏：逐字稿（补齐完整说话人占比条 +「转写 ⌄」轻胶囊下拉防撞顶栏三点）
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(end = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "逐字稿",
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        ProtoDropdownPill(
                            label = "转写",
                            leadingIcon = Icons.Rounded.GraphicEq,
                        )
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    Spacer(Modifier.height(10.dp))
                    ProtoSpeakerStrip()
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ProtoTranscriptUtterance(
                            time = "00:08",
                            speaker = "说话人 2",
                            speakerColor = MaterialTheme.infinityDomainColors.warning,
                            body = "最多输出结果因为以前什么全量化什么标准化你是不懂的，我自己用我的工具不就行，那我后面给他布个小米的没几个钱。老套餐拿一档的 PLUS PRO，国内审查比较松。",
                        )
                        ProtoTranscriptUtterance(
                            time = "02:42",
                            speaker = "说话人 3",
                            speakerColor = MaterialTheme.infinityDomainColors.success,
                            body = "国内本来量没那么大，而且得看你带出来以后有多少人在用、并发多少。突然每天并发变成二十三十四十，那一下就是给他做测试。",
                        )
                    }
                }
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.50f))
                // 右栏：整理稿（栏头对称 46dp，语言胶囊带 ⌄ + 区分化编辑文稿图标 + 导出）
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "整理稿",
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        ProtoDropdownPill(
                            label = "简体中文",
                            leadingIcon = Icons.Rounded.Language,
                        )
                        ProtoAlignedIconButton(
                            icon = Icons.Rounded.EditNote,
                            contentDescription = "编辑整理稿",
                            size = 30.dp,
                            iconSize = 20.dp,
                        )
                        ProtoAlignedIconButton(
                            icon = Icons.Rounded.IosShare,
                            contentDescription = "导出",
                            size = 24.dp,
                            iconSize = 19.dp,
                        )
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProtoProvenanceRow()
                        Text(
                            text = "综合业务规划与生态布局结构化综述",
                            style = InfinityTypography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineBreak = LineBreak.Heading,
                            ),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "本综述整合了技术工具选型、套餐与风控、业务体量与测试以及商业化逻辑多方要点。",
                            style = InfinityTypography.bodyMedium.forReading(),
                            color = scheme.onSurfaceVariant,
                        )
                        if (darkTheme) {
                            ProtoHealthyMermaidCard()
                        } else {
                            ProtoMermaidFallbackStrip()
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "P4 Foldable Wide Dark", widthDp = 840, heightDp = 760, showBackground = true)
@Composable
fun P4_RecordingFoldableWideDarkPreview() {
    RecordingLayoutProtoTheme(darkTheme = true) {
        ProtoWideDualPane(darkTheme = true)
    }
}

@Preview(name = "P5 Foldable Wide Light", widthDp = 840, heightDp = 720, showBackground = true)
@Composable
fun P5_RecordingFoldableWideLightPreview() {
    RecordingLayoutProtoTheme(darkTheme = false) {
        ProtoWideDualPane(darkTheme = false)
    }
}
