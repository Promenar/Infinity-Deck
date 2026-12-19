package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading

/**
 * 录音整理稿去时间戳、自然段合并与波形交互式逐字稿预览高保真原型（v1）：
 * 1. 整理稿：彻底去除底部时间戳徽章墙（含旧稿渲染自动净化），回归纯粹高密度结构化文档；
 * 2. 顶部波形条：绝不堆砌无语义时间戳关键帧；
 *    - 单人录音常态保持纯净单色波形；
 *    - 多人录音（≥2 说话人）通过波形柱着色 + 底部 2.5dp 说话人色带一眼区分发言时段（ΔH = 0dp）；
 *    - 单/多人拖动（移动端）或悬停划过（桌面端）时，波形下方零高度跳动浮出「逐字稿悬浮预览卡」，
 *      实时展示目标时间、说话人（仅多人）与该时刻正在讲述的 1–2 行原文，松手/点击即跳播；
 * 3. 逐字稿：合并 2–3 秒过碎微切段为舒适自然段落，保留精准句段点播与高亮联动。
 */

private val ProtoSpeakerLightColors = listOf(0xFF3B5BD9, 0xFF9A6200, 0xFF00796B, 0xFFB0306A, 0xFF4A7C1A, 0xFF7046C8)
private val ProtoSpeakerDarkColors = listOf(0xFF9DB7FF, 0xFFF5C26B, 0xFF6FD6C2, 0xFFF2A0C4, 0xFFB9D98A, 0xFFC9A8FF)

@Composable
private fun protoSpeakerTint(id: Int): Color {
    val bg = MaterialTheme.colorScheme.background
    val dark = bg.red + bg.green + bg.blue < 1.5f
    val palette = if (dark) ProtoSpeakerDarkColors else ProtoSpeakerLightColors
    return Color(palette[Math.floorMod(id, palette.size)])
}

private data class ProtoSpeakerSpan(
    val startFraction: Float,
    val endFraction: Float,
    val speakerId: Int,
)

private data class ProtoScrubPreview(
    val fraction: Float,
    val timeLabel: String,
    val totalLabel: String,
    val speakerId: Int?,
    val speakerName: String?,
    val snippet: String,
    val actionHint: String,
)

private data class ProtoTranscriptParagraph(
    val timeLabel: String,
    val speakerId: Int?,
    val speakerName: String?,
    val text: String,
    val playing: Boolean = false,
)

private val ProtoWaveEnvelope = listOf(
    0.18f, 0.42f, 0.65f, 0.54f, 0.80f, 0.36f, 0.22f, 0.58f, 0.90f, 0.72f,
    0.46f, 0.14f, 0.10f, 0.52f, 0.84f, 0.96f, 0.68f, 0.76f, 0.44f, 0.30f,
    0.64f, 0.88f, 0.74f, 0.50f, 0.20f, 0.34f, 0.70f, 0.92f, 0.82f, 0.60f,
    0.48f, 0.24f, 0.16f, 0.56f, 0.78f, 0.86f, 0.62f, 0.40f, 0.72f, 0.66f,
    0.38f, 0.26f, 0.60f, 0.84f, 0.76f, 0.52f, 0.30f, 0.20f,
)

private val ProtoMultiSpeakerSpans = listOf(
    ProtoSpeakerSpan(0.00f, 0.24f, 0),
    ProtoSpeakerSpan(0.26f, 0.52f, 1),
    ProtoSpeakerSpan(0.54f, 0.71f, 0),
    ProtoSpeakerSpan(0.73f, 0.89f, 2),
    ProtoSpeakerSpan(0.90f, 1.00f, 1),
)

private val ProtoSingleOrganizedBullets = listOf(
    null to "男主角耗时 2~3 年，专门研究用于操控各类无线电磁能力的特殊军用 AI 系统。",
    null to "太阳系行进至宇宙能量异常区域，引发类似电磁风暴的现象，导致全球现代电子设备全部失效。",
    null to "男主角研发的 AI 在变异过程中，通过脑机接口融入其神经系统，致使其产生变异。",
    "变异能力：" to "获得激活全球失效的高科技设备并与之协同运行的能力。",
)

private val ProtoMultiTranscriptParagraphs = listOf(
    ProtoTranscriptParagraph(
        timeLabel = "00:08",
        speakerId = 0,
        speakerName = "陈默",
        text = "我们先对齐一下离线录音二期拆分前的核心体验问题。之前切句阈值不到一秒，稍微换气就会断成一堆两三秒的碎片，回看逐字稿和做二遍精修都太零碎了。",
    ),
    ProtoTranscriptParagraph(
        timeLabel = "06:12",
        speakerId = 1,
        speakerName = "苏晓",
        text = "我补充一下整理稿这边的问题：底部那几十个时间戳胶囊其实根本对应不到上面具体哪条结论，而且把整页都占满了。真正想按时间定位原声，直接在顶部波形上划过看文字预览效率高得多。",
        playing = true,
    ),
    ProtoTranscriptParagraph(
        timeLabel = "13:24",
        speakerId = 2,
        speakerName = "老赵",
        text = "同意，多人会议时波形带上说话人色段一眼就能看出轮次切换；单人独白靠拖动悬浮预览逐字稿，不用堆一堆没意义的时间刻度点，画面清爽很多。",
    ),
)

private val ProtoSingleTranscriptParagraphs = listOf(
    ProtoTranscriptParagraph(
        timeLabel = "00:05",
        speakerId = null,
        speakerName = null,
        text = "男主角在灾变前花了大概两到三年时间，一直在做一套用于统筹和操控无线电磁设备的特种军用 AI 系统，最初只是为了解决复杂战场下的抗干扰协同问题。",
    ),
    ProtoTranscriptParagraph(
        timeLabel = "01:42",
        speakerId = null,
        speakerName = null,
        text = "后来太阳系进入一片宇宙能量异常区，引发持续性的全局电磁风暴，全球现代电子设备瞬间全部停摆。就在这时他正在做脑机接口联调，那套军用 AI 在异常能量冲击下反向融入了他的神经系统。",
        playing = true,
    ),
    ProtoTranscriptParagraph(
        timeLabel = "02:51",
        speakerId = null,
        speakerName = null,
        text = "醒过来之后他发现自己产生了变异，只要集中注意力就能局部激活周围失效的高科技设备，甚至和它们建立低延迟的意识级直连。",
    ),
)

@Composable
private fun ProtoRecordingTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Composable
private fun ProtoTopBar(title: String, wide: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (wide) 12.dp else 6.dp, vertical = 6.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        InfinityBackButton(onClick = {})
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
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        InfinityIconButton(
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = "更多操作",
            onClick = {},
        )
    }
}

@Composable
private fun ProtoPlaybackWaveformCard(
    elapsedLabel: String,
    statusLabel: String,
    progressFraction: Float,
    playing: Boolean,
    wide: Boolean,
    speakerSpans: List<ProtoSpeakerSpan>,
    scrubPreview: ProtoScrubPreview?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val elapsedColor = scheme.primary
    val pendingColor = scheme.outline
    val activeFraction = scrubPreview?.fraction ?: progressFraction
    val displayTime = scrubPreview?.timeLabel ?: elapsedLabel
    val hasMultiSpeakers = speakerSpans.map { it.speakerId }.distinct().size >= 2
    val speakerColors = (0..5).map { protoSpeakerTint(it) }

    Surface(
        shape = RoundedCornerShape(19.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.75.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = if (wide) 14.dp else 12.dp, vertical = 10.dp)
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 8.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(min = if (wide) 73.dp else 54.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = displayTime,
                    style = (if (wide) InfinityTypography.headlineSmall else InfinityTypography.titleLarge).copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (scrubPreview != null) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = if (scrubPreview != null) "预览定位" else statusLabel,
                    style = InfinityTypography.labelSmall,
                    color = if (scrubPreview != null) scheme.primary.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 64.dp)
                    .height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasMultiSpeakers) 38.dp else 32.dp),
                ) {
                    val ribbonHeight = if (hasMultiSpeakers) 2.5.dp.toPx() else 0f
                    val ribbonGap = if (hasMultiSpeakers) 4.dp.toPx() else 0f
                    val waveHeight = size.height - ribbonHeight - ribbonGap
                    val waveCenterY = waveHeight / 2f
                    val columns = (size.width / 5.dp.toPx()).toInt().coerceIn(1, 96)
                    val step = size.width / columns
                    val strokeW = 2.dp.toPx()

                    repeat(columns) { index ->
                        val x = (index + 0.5f) * step
                        val frac = index.toFloat() / columns
                        val level = ProtoWaveEnvelope.getOrNull((frac * ProtoWaveEnvelope.size).toInt()) ?: 0.1f
                        val half = 1.dp.toPx() + level * waveHeight * 0.43f
                        val played = frac <= activeFraction
                        val barColor = if (hasMultiSpeakers) {
                            val sp = speakerSpans.firstOrNull { frac >= it.startFraction && frac <= it.endFraction }
                            if (sp != null) {
                                val tint = speakerColors[Math.floorMod(sp.speakerId, speakerColors.size)]
                                if (played) tint else tint.copy(alpha = 0.36f)
                            } else {
                                if (played) elapsedColor.copy(alpha = 0.55f) else pendingColor.copy(alpha = 0.55f)
                            }
                        } else {
                            if (played) elapsedColor else pendingColor
                        }
                        drawLine(
                            color = barColor,
                            start = Offset(x, waveCenterY - half),
                            end = Offset(x, waveCenterY + half),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                        )
                    }

                    // 多人发言人时间色带：嵌于同一 48dp 容器底缘，ΔH = 0dp，零额外占位。
                    if (hasMultiSpeakers) {
                        val ribbonY = waveHeight + ribbonGap
                        val gapPx = 1.5.dp.toPx()
                        val radius = CornerRadius(ribbonHeight / 2f, ribbonHeight / 2f)
                        speakerSpans.forEach { span ->
                            val left = (span.startFraction * size.width + gapPx * 0.5f).coerceIn(0f, size.width)
                            val right = (span.endFraction * size.width - gapPx * 0.5f).coerceIn(left, size.width)
                            if (right - left >= 2f) {
                                val tint = speakerColors[Math.floorMod(span.speakerId, speakerColors.size)]
                                val active = span.startFraction <= activeFraction
                                drawRoundRect(
                                    color = if (active) tint else tint.copy(alpha = 0.42f),
                                    topLeft = Offset(left, ribbonY),
                                    size = Size(right - left, ribbonHeight),
                                    cornerRadius = radius,
                                )
                            }
                        }
                    }

                    // 拖动/悬停预览或播放中的精准游标竖线
                    if (scrubPreview != null || playing) {
                        val headX = (activeFraction * size.width).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
                        val headColor = if (scrubPreview?.speakerId != null && hasMultiSpeakers) {
                            speakerColors[Math.floorMod(scrubPreview.speakerId, speakerColors.size)]
                        } else {
                            elapsedColor
                        }
                        drawLine(
                            color = headColor,
                            start = Offset(headX, 1.dp.toPx()),
                            end = Offset(headX, waveHeight - 1.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        if (scrubPreview != null) {
                            drawCircle(
                                color = headColor,
                                radius = 3.5.dp.toPx(),
                                center = Offset(headX, 2.dp.toPx()),
                            )
                        }
                    }
                }
            }

            // 1× 倍速胶囊（复用现有正式视觉令牌）
            Box(
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .height(36.dp)
                    .clip(InfinityShapeTokens.Capsule)
                    .background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.outlineVariant, InfinityShapeTokens.Capsule)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "1×",
                    style = InfinityTypography.labelMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            InfinityIconButton(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "暂停" else "播放",
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
            )
        }
    }
}

/**
 * 波形交互式逐字稿悬浮预览卡：
 * 以浮层形式覆在波形条正下方（ΔH = 0dp，绝不挤压正文与页签高度），
 * 实时呈现当前拖动/悬停时间点、说话人（仅多人录音）与该时刻正在讲述的 1–2 行逐字稿。
 */
@Composable
private fun ProtoWaveformScrubPreviewCard(
    preview: ProtoScrubPreview,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val speakerTint = preview.speakerId?.let { protoSpeakerTint(it) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = preview.timeLabel,
                            style = InfinityTypography.labelMedium.copy(
                                fontFamily = InfinityMonospace,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = speakerTint ?: scheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "/ ${preview.totalLabel}",
                            style = InfinityTypography.labelSmall.copy(
                                fontFamily = InfinityMonospace,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    if (preview.speakerName != null && speakerTint != null) {
                        Surface(
                            shape = CircleShape,
                            color = speakerTint.copy(alpha = 0.16f),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(Modifier.size(6.dp).background(speakerTint, CircleShape))
                                Text(
                                    text = preview.speakerName,
                                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = preview.actionHint,
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Text(
                text = preview.snippet,
                style = InfinityTypography.bodyMedium.copy(lineHeight = 20.sp),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoPanelTabStrip(organizedSelected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            listOf(false to "逐字稿", true to "整理稿").forEach { (isOrg, label) ->
                val selected = isOrg == organizedSelected
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    Text(
                        text = label,
                        style = InfinityTypography.titleSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (selected) scheme.primary else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
    }
}

@Composable
private fun ProtoOrganizedPaneBody(
    showHeaderTitle: Boolean,
    bullets: List<Pair<String?, String>>,
    summaryText: String,
    actions: List<String> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showHeaderTitle) {
                Text(
                    text = "整理稿",
                    style = InfinityTypography.titleSmall,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            InfinityPillButton(
                text = "简体中文",
                onClick = {},
                tone = InfinityPillTone.NEUTRAL,
                icon = Icons.Rounded.Language,
                compact = true,
            )
            InfinityIconButton(icon = Icons.Rounded.Edit, contentDescription = "编辑", onClick = {})
            InfinityIconButton(icon = Icons.Rounded.IosShare, contentDescription = "导出", onClick = {})
        }
        if (showHeaderTitle) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
        }

        Text(
            text = "摘要",
            style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
        )
        Text(
            text = summaryText,
            style = InfinityTypography.bodyMedium.copy(lineHeight = 22.sp),
            color = scheme.onSurface,
        )

        Spacer(Modifier.height(2.dp))

        Text(
            text = "讨论要点",
            style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            bullets.forEach { (prefix, content) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "•",
                        style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (prefix != null) "$prefix$content" else content,
                        style = InfinityTypography.bodyMedium.copy(lineHeight = 22.sp),
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (actions.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "待办",
                style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { act ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("•", style = InfinityTypography.bodyMedium, color = scheme.primary)
                        Text(
                            text = act,
                            style = InfinityTypography.bodyMedium.copy(lineHeight = 22.sp),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProtoTranscriptPaneBody(
    showHeaderTitle: Boolean,
    paragraphs: List<ProtoTranscriptParagraph>,
    showSpeakerLegend: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeaderTitle) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "逐字稿",
                    style = InfinityTypography.titleSmall,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                InfinityIconButton(icon = Icons.Rounded.MoreHoriz, contentDescription = "逐字稿操作", onClick = {})
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
        }

        if (showSpeakerLegend) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(Triple(0, "陈默", "41%"), Triple(1, "苏晓", "38%"), Triple(2, "老赵", "21%")).forEach { (id, name, pct) ->
                    val tint = protoSpeakerTint(id)
                    Surface(shape = CircleShape, color = tint.copy(alpha = 0.16f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(8.dp).background(tint, CircleShape))
                            Text(
                                text = "$name  $pct",
                                style = InfinityTypography.labelMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        paragraphs.forEach { para ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityPillButton(
                        text = para.timeLabel,
                        onClick = {},
                        tone = if (para.playing) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
                        icon = Icons.Rounded.PlayArrow,
                        compact = true,
                    )
                    if (para.speakerId != null && para.speakerName != null) {
                        val tint = protoSpeakerTint(para.speakerId)
                        Surface(shape = CircleShape, color = tint.copy(alpha = 0.16f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(Modifier.size(8.dp).background(tint, CircleShape))
                                Text(
                                    text = para.speakerName,
                                    style = InfinityTypography.labelMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = para.text,
                    style = InfinityTypography.bodyLarge.forReading(),
                    color = scheme.onSurface,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ProtoNarrowRecordingScreen(
    title: String,
    elapsedLabel: String,
    statusLabel: String,
    progressFraction: Float,
    playing: Boolean,
    organizedSelected: Boolean,
    speakerSpans: List<ProtoSpeakerSpan>,
    scrubPreview: ProtoScrubPreview?,
    paragraphs: List<ProtoTranscriptParagraph>,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ProtoTopBar(title = title, wide = false)

            val density = LocalDensity.current
            var recorderHeightPx by remember { mutableIntStateOf(with(density) { 74.dp.roundToPx() }) }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .onSizeChanged { recorderHeightPx = it.height },
                    ) {
                        ProtoPlaybackWaveformCard(
                            elapsedLabel = elapsedLabel,
                            statusLabel = statusLabel,
                            progressFraction = progressFraction,
                            playing = playing,
                            wide = false,
                            speakerSpans = speakerSpans,
                            scrubPreview = scrubPreview,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ProtoPanelTabStrip(organizedSelected = organizedSelected)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (organizedSelected) {
                            ProtoOrganizedPaneBody(
                                showHeaderTitle = false,
                                bullets = ProtoSingleOrganizedBullets,
                                summaryText = "构思了一部以全球电磁失效为背景的科幻故事设定：男主角历时两三年研发的军用 AI 在宇宙能量异常冲击中经脑机接口融入其神经系统，赋予其重新激活并协同操控失效高科技设备的能力。",
                            )
                        } else {
                            ProtoTranscriptPaneBody(
                                showHeaderTitle = false,
                                paragraphs = paragraphs,
                                showSpeakerLegend = speakerSpans.map { it.speakerId }.distinct().size >= 2,
                            )
                        }
                    }
                }

                // 悬浮预览覆盖层：动态贴合波形卡实测高度 + 8dp 呼吸距，零高度跳动（ΔH = 0dp）。
                if (scrubPreview != null) {
                    val gapPx = with(density) { 8.dp.roundToPx() }
                    ProtoWaveformScrubPreviewCard(
                        preview = scrubPreview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset { IntOffset(0, recorderHeightPx + gapPx) },
                    )
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp),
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
}

@Composable
private fun ProtoDesktopWideRecordingScreen(
    title: String,
    elapsedLabel: String,
    statusLabel: String,
    progressFraction: Float,
    speakerSpans: List<ProtoSpeakerSpan>,
    scrubPreview: ProtoScrubPreview?,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ProtoTopBar(title = title, wide = true)

            val density = LocalDensity.current
            var recorderHeightPx by remember { mutableIntStateOf(with(density) { 74.dp.roundToPx() }) }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                val containerWidth = maxWidth
                Column(Modifier.fillMaxSize()) {
                    ProtoPlaybackWaveformCard(
                        elapsedLabel = elapsedLabel,
                        statusLabel = statusLabel,
                        progressFraction = progressFraction,
                        playing = false,
                        wide = true,
                        speakerSpans = speakerSpans,
                        scrubPreview = scrubPreview,
                        modifier = Modifier.onSizeChanged { recorderHeightPx = it.height },
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(end = 16.dp),
                        ) {
                            ProtoTranscriptPaneBody(
                                showHeaderTitle = true,
                                paragraphs = ProtoMultiTranscriptParagraphs,
                                showSpeakerLegend = true,
                            )
                        }
                        VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(start = 16.dp),
                        ) {
                            ProtoOrganizedPaneBody(
                                showHeaderTitle = true,
                                bullets = listOf(
                                    "切句与段落治理：" to "将 VAD 静默切段阈值由 0.9s 提升至自适应 1.4s（超短段 2.0s 保护），并对相邻同说话人短句按自然段归并。",
                                    "整理稿去噪：" to "彻底移除整理稿尾部无语义时间戳胶囊墙，并对历史已生成文档在渲染与导出层自动净化。",
                                    "波形语义交互：" to "多人录音以发言人色段着色波形与底缘细轨；单人及多人均支持拖动/悬停浮出逐字稿实时预览卡，松手或点击直达原声。",
                                ),
                                summaryText = "会议围绕离线录音转写与整理体验的三项痛点达成一致：收紧碎片切句、净化整理稿时间戳并把时间导航聚焦到具备语义预览的顶部波形条。",
                                actions = listOf(
                                    "更新 RecordingSpeechBoundary 自适应静默阈值与展示自然段合并逻辑。",
                                    "双端上线顶部波形发言人色段与悬浮逐字稿预览卡。",
                                ),
                            )
                        }
                    }
                }

                // 桌面端悬停/拖动浮卡：按指针位置水平跟随并限宽 340dp，防左右越界，零高度跳动。
                if (scrubPreview != null) {
                    val cardWidth = 340.dp
                    val waveStartX = 104.dp
                    val waveWidth = (containerWidth - 220.dp).coerceAtLeast(160.dp)
                    val targetX = (waveStartX + waveWidth * scrubPreview.fraction - cardWidth / 2f)
                        .coerceIn(0.dp, (containerWidth - cardWidth).coerceAtLeast(0.dp))
                    val targetXPx = with(density) { targetX.roundToPx() }
                    val gapPx = with(density) { 8.dp.roundToPx() }
                    ProtoWaveformScrubPreviewCard(
                        preview = scrubPreview,
                        modifier = Modifier
                            .width(cardWidth)
                            .offset { IntOffset(targetXPx, recorderHeightPx + gapPx) },
                    )
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.End,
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
}

@Preview(name = "1. 单人整理稿·浅色（彻底去除时间戳墙）", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun RecordingCleanOrganizedLightPreview() {
    ProtoRecordingTheme(dark = false) {
        ProtoNarrowRecordingScreen(
            title = "录音 2026-12-19 05:26",
            elapsedLabel = "03:35",
            statusLabel = "原录音",
            progressFraction = 0f,
            playing = false,
            organizedSelected = true,
            speakerSpans = emptyList(),
            scrubPreview = null,
            paragraphs = ProtoSingleTranscriptParagraphs,
        )
    }
}

@Preview(name = "2. 单人波形拖动预览逐字稿·深色", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun RecordingSingleSpeakerScrubDarkPreview() {
    ProtoRecordingTheme(dark = true) {
        ProtoNarrowRecordingScreen(
            title = "录音 2026-12-19 05:26",
            elapsedLabel = "03:35",
            statusLabel = "原录音",
            progressFraction = 0.50f,
            playing = false,
            organizedSelected = true,
            speakerSpans = emptyList(),
            scrubPreview = ProtoScrubPreview(
                fraction = 0.50f,
                timeLabel = "01:46",
                totalLabel = "03:35",
                speakerId = null,
                speakerName = null,
                snippet = "后来太阳系进入一片宇宙能量异常区，引发持续性的全局电磁风暴，那套军用 AI 经脑机接口反向融入了他的神经系统。",
                actionHint = "松手播放",
            ),
            paragraphs = ProtoSingleTranscriptParagraphs,
        )
    }
}

@Preview(name = "3. 多人波形色段 + 自然段逐字稿·浅色", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun RecordingMultiSpeakerWaveformLightPreview() {
    ProtoRecordingTheme(dark = false) {
        ProtoNarrowRecordingScreen(
            title = "离线录音体验评审会",
            elapsedLabel = "06:18",
            statusLabel = "正在播放",
            progressFraction = 0.34f,
            playing = true,
            organizedSelected = false,
            speakerSpans = ProtoMultiSpeakerSpans,
            scrubPreview = null,
            paragraphs = ProtoMultiTranscriptParagraphs,
        )
    }
}

@Preview(name = "4. 多人波形拖动预览（含发言人色标）·深色", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun RecordingMultiSpeakerScrubDarkPreview() {
    ProtoRecordingTheme(dark = true) {
        ProtoNarrowRecordingScreen(
            title = "离线录音体验评审会",
            elapsedLabel = "18:42",
            statusLabel = "原录音",
            progressFraction = 0.34f,
            playing = false,
            organizedSelected = false,
            speakerSpans = ProtoMultiSpeakerSpans,
            scrubPreview = ProtoScrubPreview(
                fraction = 0.34f,
                timeLabel = "06:18",
                totalLabel = "18:42",
                speakerId = 1,
                speakerName = "苏晓",
                snippet = "我补充一下整理稿这边的问题：底部那几十个时间戳胶囊其实根本对应不到上面具体哪条结论，直接划波形预览文字效率高得多。",
                actionHint = "松手播放",
            ),
            paragraphs = ProtoMultiTranscriptParagraphs,
        )
    }
}

@Preview(name = "5. 窄屏大字号校验·360dp 1.3x 深色", widthDp = 360, heightDp = 820, fontScale = 1.3f, locale = "zh-rCN")
@Composable
fun RecordingCompactFontScaleScrubPreview() {
    ProtoRecordingTheme(dark = true) {
        ProtoNarrowRecordingScreen(
            title = "离线录音体验评审会",
            elapsedLabel = "18:42",
            statusLabel = "原录音",
            progressFraction = 0.34f,
            playing = false,
            organizedSelected = true,
            speakerSpans = ProtoMultiSpeakerSpans,
            scrubPreview = ProtoScrubPreview(
                fraction = 0.34f,
                timeLabel = "06:18",
                totalLabel = "18:42",
                speakerId = 1,
                speakerName = "苏晓",
                snippet = "我补充一下整理稿这边的问题：底部那几十个时间戳胶囊其实根本对应不到上面具体哪条结论，直接划波形预览文字效率高得多。",
                actionHint = "松手播放",
            ),
            paragraphs = ProtoMultiTranscriptParagraphs,
        )
    }
}

@Preview(name = "6. 桌面宽栏对照·860dp 悬停波形预览", widthDp = 860, heightDp = 760, locale = "zh-rCN")
@Composable
fun RecordingDesktopWideHoverPreview() {
    ProtoRecordingTheme(dark = true) {
        ProtoDesktopWideRecordingScreen(
            title = "离线录音体验评审会",
            elapsedLabel = "18:42",
            statusLabel = "原录音",
            progressFraction = 0.34f,
            speakerSpans = ProtoMultiSpeakerSpans,
            scrubPreview = ProtoScrubPreview(
                fraction = 0.34f,
                timeLabel = "06:18",
                totalLabel = "18:42",
                speakerId = 1,
                speakerName = "苏晓",
                snippet = "我补充一下整理稿这边的问题：底部那几十个时间戳胶囊其实根本对应不到上面具体哪条结论，直接划波形预览文字效率高得多。",
                actionHint = "点击跳转",
            ),
        )
    }
}
