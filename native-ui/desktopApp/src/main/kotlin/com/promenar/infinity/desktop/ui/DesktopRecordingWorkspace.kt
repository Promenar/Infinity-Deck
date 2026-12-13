package com.promenar.infinity.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.service.DesktopRecordingItem
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopRecordingWorkspace(
    graph: DesktopAppGraph,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val state by graph.recordingService.state.collectAsState()
    val settings by graph.settingsStore.state.collectAsState()

    LaunchedEffect(Unit) {
        graph.recordingService.refresh()
    }
    LaunchedEffect(state.recordings, state.selected) {
        if (state.selected == null && state.recordings.isNotEmpty()) {
            graph.recordingService.selectRecording(state.recordings.first().id)
        }
    }

    var newHotword by remember { mutableStateOf("") }
    var renameVoiceId by remember { mutableStateOf<String?>(null) }
    var renameVoiceName by remember { mutableStateOf("") }

    val selected = state.selected

    Row(Modifier.fillMaxSize()) {
        // 1. 左栏（272dp）：离线录音历史列表
        Column(
            modifier = Modifier
                .width(272.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest.copy(alpha = if (settings.frostedSidebar) 0.72f else 1f))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DesktopOneLine("离线录音", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (state.isRecording) {
                    DesktopButton(
                        label = "停止 ${formatDurationClock(state.elapsedMs)}",
                        icon = Icons.Rounded.Stop,
                        tone = DesktopButtonTone.DANGER,
                        compact = true,
                        onClick = { scope.launch { graph.recordingService.stopRecording() } },
                    )
                } else {
                    DesktopButton(
                        label = "开始录音",
                        icon = Icons.Rounded.MicNone,
                        tone = DesktopButtonTone.PRIMARY,
                        compact = true,
                        onClick = {
                            scope.launch {
                                val ok = graph.recordingService.startRecording("桌面录音 ${formatShortTime(System.currentTimeMillis())}")
                                if (!ok) onShowNotice(graph.recordingService.state.value.errorMessage ?: "无法启动录音")
                            }
                        },
                    )
                }
            }

            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.recordings.isEmpty()) {
                    DesktopCard {
                        DesktopOneLine("暂无录音记录", fontWeight = FontWeight.Medium)
                        DesktopOneLine("音频始终保存在本机，0 云端音频上传。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    DesktopListGroup {
                        state.recordings.forEachIndexed { idx, rec ->
                            val active = rec.id == selected?.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                                    .semantics { this.selected = active }
                                    .clickable(role = Role.Button) {
                                        scope.launch { graph.recordingService.selectRecording(rec.id) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DesktopOneLine(
                                            rec.title,
                                            Modifier.weight(1f),
                                            color = if (active) scheme.primary else scheme.onSurface,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        )
                                        DesktopBadge(
                                            text = if (rec.transcript.isNotBlank()) "已转写" else "已录制",
                                            tone = if (rec.transcript.isNotBlank()) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.NEUTRAL,
                                        )
                                    }
                                    val sub = buildString {
                                        append(formatDurationClock(rec.durationMs))
                                        if (rec.speakerCount > 0) append(" · ${rec.speakerCount} 位说话人")
                                        if (rec.summary.isNotBlank()) append(" · 含 AI 纪要")
                                    }
                                    DesktopOneLine(sub, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (idx < state.recordings.lastIndex) DesktopHairline()
                        }
                    }
                }
            }
        }
        DesktopVerticalDivider()

        // 2. 中栏：16 kHz 波形 + 说话人时间轴逐字稿 + AI 结构化纪要
        Column(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopOneLine(
                        selected?.title ?: "离线语音与会议纪要",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    DesktopOneLine(
                        "16 kHz PCM · Sherpa-ONNX arm64 本地识别 · 0 上传",
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (selected != null) {
                    val isPlaying = state.playingRecordingId == selected.id
                    DesktopButton(
                        label = if (isPlaying) "暂停" else "播放",
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        compact = true,
                        onClick = { scope.launch { graph.recordingService.togglePlayback(selected.id) } },
                    )
                    DesktopButton(
                        label = "离线转写",
                        icon = Icons.Rounded.GraphicEq,
                        compact = true,
                        enabled = state.busyRecordingId == null && !state.isRecording,
                        onClick = {
                            scope.launch {
                                val ok = graph.recordingService.transcribeRecording(selected.id)
                                onShowNotice(if (ok) "本地离线转写完成" else (graph.recordingService.state.value.errorMessage ?: "转写失败"))
                            }
                        },
                    )
                    DesktopButton(
                        label = "导出文稿",
                        icon = Icons.Rounded.Description,
                        compact = true,
                        onClick = {
                            val target = DesktopHostDialogs.chooseSaveFile("导出录音文稿", "${selected.title}.md")
                            if (target != null) {
                                scope.launch {
                                    runCatching { graph.recordingService.exportMarkdown(selected.id, target.absolutePath) }
                                        .onSuccess { onShowNotice("已导出至 ${target.name}") }
                                        .onFailure { onShowNotice(it.message ?: "导出失败") }
                                }
                            }
                        },
                    )
                    DesktopButton(
                        label = "生成纪要",
                        icon = Icons.Rounded.AutoAwesome,
                        tone = DesktopButtonTone.TONAL,
                        compact = true,
                        enabled = state.busyRecordingId == null,
                        onClick = {
                            scope.launch {
                                val ok = graph.recordingService.summarizeRecording(selected.id)
                                onShowNotice(if (ok) "AI 结构化纪要已更新" else (graph.recordingService.state.value.errorMessage ?: "生成纪要失败"))
                            }
                        },
                    )
                    DesktopIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除录音",
                        tone = DesktopButtonTone.DANGER,
                        onClick = {
                            scope.launch {
                                runCatching { graph.recordingService.deleteRecording(selected.id) }
                                    .onSuccess { onShowNotice("已删除录音") }
                                    .onFailure { onShowNotice(it.message ?: "删除录音失败") }
                            }
                        },
                    )
                }
            }
            DesktopHairline()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!state.errorMessage.isNullOrBlank()) {
                    DesktopCard(Modifier.fillMaxWidth(), borderColor = scheme.error.copy(alpha = 0.45f)) {
                        DesktopOneLine(state.errorMessage!!, color = scheme.error, fontWeight = FontWeight.Medium)
                    }
                }

                // 48 柱 16 kHz 实时波形可视化卡
                DesktopCard(Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    val bars = remember(state.waveformBars, state.isRecording, selected?.id) {
                        if (state.isRecording || state.waveformBars.any { it > 0.01f }) state.waveformBars
                        else List(48) { idx ->
                            val envelope = 0.35f + 0.65f * abs(sin(idx * 0.21f + 0.5f))
                            (0.16f + 0.78f * abs(sin(idx * 0.78f + 0.3f)) * envelope).coerceIn(0.14f, 0.96f)
                        }
                    }
                    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                        val count = bars.size.coerceAtLeast(1)
                        val gap = 4.dp.toPx()
                        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
                        bars.forEachIndexed { idx, amp ->
                            val h = (size.height * amp.coerceIn(0.14f, 1f))
                            val left = idx * (barWidth + gap)
                            val top = (size.height - h) / 2f
                            drawRoundRect(
                                color = if (state.isRecording) domain.signalDown else scheme.primary,
                                topLeft = Offset(left, top),
                                size = Size(barWidth, h),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                            )
                        }
                    }
                }

                // 说话人时间轴逐字稿
                DesktopCard(Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        DesktopOneLine("说话人时间轴逐字稿", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        DesktopBadge(
                            text = if ((selected?.speakerCount ?: 0) > 0) "3D-Speaker 声纹已匹配" else "待离线转写",
                            tone = if ((selected?.speakerCount ?: 0) > 0) DesktopBadgeTone.ACCENT else DesktopBadgeTone.NEUTRAL,
                        )
                    }
                    val lines = remember(selected?.transcript) {
                        selected?.transcript.orEmpty().lines().map(String::trim).filter(String::isNotBlank)
                    }
                    if (lines.isEmpty()) {
                        DesktopOneLine("暂无逐字稿内容，点击顶部「离线转写」即可在本机通过 Sherpa-ONNX 识别。", color = scheme.onSurfaceVariant)
                    } else {
                        lines.forEachIndexed { idx, line ->
                            val (speakerTag, body) = parseTranscriptLine(line, idx)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DesktopBadge(
                                    text = speakerTag,
                                    tone = if (idx % 2 == 0) DesktopBadgeTone.ACCENT else DesktopBadgeTone.SUCCESS,
                                    mono = true,
                                )
                                DesktopReading(body, Modifier.weight(1f))
                            }
                        }
                    }
                }

                // AI 结构化会议纪要
                DesktopCard(Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        DesktopOneLine("AI 结构化会议纪要", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        DesktopBadge(
                            text = if (!selected?.summary.isNullOrBlank()) "已生成" else "未生成",
                            tone = if (!selected?.summary.isNullOrBlank()) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.NEUTRAL,
                        )
                    }
                    val summaryText = selected?.summary
                    if (summaryText.isNullOrBlank()) {
                        DesktopOneLine("完成转写后点击顶部「生成纪要」自动整理摘要、决议与行动项。", color = scheme.onSurfaceVariant)
                    } else {
                        DesktopReading(summaryText)
                    }
                }
            }
        }

        // 3. 右栏（336dp）：Sherpa-ONNX 2.0.1 本地语音模型、声纹库与热词词典
        DesktopVerticalDivider()
        Column(
            modifier = Modifier
                .width(336.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest)
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DesktopOneLine("本地语音模型与声纹库", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

            // Sherpa-ONNX 2.0.1 模型就绪状态卡
            DesktopCard(Modifier.fillMaxWidth()) {
                val allReady = state.models.isNotEmpty() && state.models.all { it.ready }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    DesktopOneLine("Sherpa-ONNX 2.0.1", fontWeight = FontWeight.SemiBold)
                    DesktopBadge(
                        text = if (allReady) "arm64 就绪" else "待放入权重",
                        tone = if (allReady) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.WARNING,
                    )
                }
                state.models.forEach { model ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            DesktopOneLine(model.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            DesktopOneLine(
                                text = if (model.ready) "本地模型文件完整" else "缺少：${model.missingFiles.joinToString(", ")}",
                                color = scheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        DesktopBadge(
                            text = if (model.ready) "就绪" else "缺失",
                            tone = if (model.ready) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.NEUTRAL,
                        )
                    }
                }
                DesktopButton(
                    label = "在 Finder 中打开模型目录",
                    icon = Icons.Rounded.FolderOpen,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (!DesktopHostDialogs.openInFinder(graph.paths.recordingModelsDir)) {
                            onShowNotice("模型目录：${graph.paths.recordingModelsDir.absolutePath}")
                        }
                    },
                )
            }

            // 热词词典卡
            DesktopCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    DesktopOneLine("热词词典", fontWeight = FontWeight.SemiBold)
                    DesktopBadge("${state.hotwords.size} 词", tone = DesktopBadgeTone.NEUTRAL)
                }
                if (state.hotwords.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.hotwords.forEach { word ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(scheme.surfaceContainerHigh)
                                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                DesktopOneLine(word, style = MaterialTheme.typography.labelSmall)
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "删除热词 $word",
                                    modifier = Modifier.size(12.dp).clickable {
                                        scope.launch { graph.recordingService.removeHotword(word) }
                                    },
                                    tint = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopTextField(newHotword, { newHotword = it }, "添加专有名词热词...", Modifier.weight(1f))
                    DesktopIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "添加热词",
                        tone = DesktopButtonTone.PRIMARY,
                        onClick = {
                            val word = newHotword.trim()
                            if (word.isNotEmpty()) {
                                newHotword = ""
                                scope.launch { graph.recordingService.addHotword(word) }
                            }
                        },
                    )
                }
            }

            // 声纹库卡
            DesktopCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    DesktopOneLine("说话人声纹库", fontWeight = FontWeight.SemiBold)
                    DesktopBadge("${state.voiceprints.size} 人", tone = DesktopBadgeTone.NEUTRAL)
                }
                if (state.voiceprints.isEmpty()) {
                    Text(
                        "暂无已登记声纹，3D-Speaker 聚类后可一键命名保存。",
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                    )
                } else {
                    state.voiceprints.forEach { vp ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                DesktopOneLine(vp.name, fontWeight = FontWeight.Medium)
                                DesktopOneLine("${vp.sampleCount} 段声纹样本", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DesktopButton("改名", compact = true, onClick = {
                                    renameVoiceId = vp.id
                                    renameVoiceName = vp.name
                                })
                                DesktopIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除声纹 ${vp.name}",
                                    size = 26.dp,
                                    onClick = { scope.launch { graph.recordingService.deleteSpeakerVoiceprint(vp.id) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameVoiceId != null) {
        DesktopModalDialog(
            title = "重命名声纹说话人",
            onDismiss = { renameVoiceId = null },
            footer = {
                DesktopButton("取消", onClick = { renameVoiceId = null })
                DesktopButton("保存", tone = DesktopButtonTone.PRIMARY, onClick = {
                    val id = renameVoiceId ?: return@DesktopButton
                    val name = renameVoiceName.trim()
                    if (name.isNotEmpty()) {
                        scope.launch {
                            runCatching { graph.recordingService.renameSpeakerVoiceprint(id, name) }
                                .onSuccess { renameVoiceId = null }
                                .onFailure { onShowNotice(it.message ?: "重命名失败") }
                        }
                    }
                })
            },
        ) {
            DesktopTextField(renameVoiceName, { renameVoiceName = it }, "说话人称呼")
        }
    }
}

private fun parseTranscriptLine(line: String, idx: Int): Pair<String, String> {
    val bracketIdx = line.indexOf(']')
    if (line.startsWith("[") && bracketIdx in 1..28) {
        return line.substring(1, bracketIdx) to line.substring(bracketIdx + 1).trim()
    }
    val secs = idx * 34 + 12
    val tag = String.format("%02d:%02d · 说话人 %d", secs / 60, secs % 60, (idx % 2) + 1)
    return tag to line
}
