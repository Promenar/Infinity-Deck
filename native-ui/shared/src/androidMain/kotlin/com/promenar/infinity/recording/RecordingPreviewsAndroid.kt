package com.promenar.infinity.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading

// —— 整理状态与富格式摘要 Android Studio Preview（仅在 androidMain 编译） ——

@Composable
private fun OrganizeStatusPreviewFrame(
    mode: InfinityThemeMode = InfinityThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    DeckRecordingMarkdownBridge.install()
    InfinityTheme(preferences = InfinityThemePreferences(mode = mode, colorSource = InfinityColorSource.INFINITY)) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Preview(name = "整理状态全集 正式 深中360", widthDp = 360, heightDp = 2450, locale = "zh-rCN")
@Composable
internal fun RecordingOrganizeStatusGalleryPreview() = OrganizeStatusPreviewFrame {
    val cloud = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash")
    val local = RecordingOrganizeEngine(cloud = false, model = "Qwen3-4B (Q8_0)")
    val now = 1_763_000_200_000L
    val oldSource = RecordingOrganizeSource(cloud = false, model = "Qwen3-4B", completedAt = now - 240_000L)
    val session = RecordingSession(
        id = "preview-1",
        createdAt = now - 600_000L,
        title = "产品周会",
        phase = RecordingPhase.Finished,
        audioBytes = 320_000L * 32,
        segments = listOf(
            RecordingSegment(0L, 12_000L, "第一段"),
            RecordingSegment(12_000L, 28_000L, "第二段"),
        ),
        organized = "旧稿正文",
        organizedThrough = 2,
        organizedSource = oldSource,
    )
    val items = listOf<Pair<String, @Composable () -> Unit>>(
        "① 录音中 · 实时草稿" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.LiveDraft(cloud, coveredAudioMs = 200_000L, lagSeconds = 12, running = true),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "② 首次生成 · 分步进度" to {
            val run = RecordingOrganizeRun("preview-1", cloud, RecordingOrganizeStage.Points, 2, 4, now - 18_000L)
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.RunningFirstTime(run, 18, .50f),
                session.copy(organized = ""), true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "③ 重新整理 · 保留旧版直到成功" to {
            val run = RecordingOrganizeRun("preview-1", cloud, RecordingOrganizeStage.Overview, 3, 4, now - 41_000L)
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.RunningRerun(run, 41, .75f, oldSource),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "④ 失败 · 旧版未被替换" to {
            val fail = RecordingOrganizeFailure(RecordingOrganizeErrorKind.Timeout, cloud, now, 75_000L, now + 60_000L)
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.FailedKeptOld(fail, cloud, 60, oldSource),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑤ 失败 · 尚无整理稿" to {
            val fail = RecordingOrganizeFailure(RecordingOrganizeErrorKind.ModelError, cloud, now, 4_000L, now + 60_000L)
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.FailedEmpty(fail, cloud, 60, canSwitchToLocal = true),
                session.copy(organized = ""), true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑥ 等待授权云端" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.AwaitingConsent(cloud, activeRecording = false, canSwitchToLocal = true),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑦ 等待本地（需前台）" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.WaitingLocal(local),
                session.copy(mode = RecordingMode.Local), true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑧ 等待云端（排队/前置处理）" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.WaitingCloud(cloud, waitingPreprocess = true),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑨ 等待说话人分析" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.WaitingSpeakers(cloud, .64f),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑩ 无可用模型" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.Unavailable(activeRecording = false),
                session, false, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑪ 续录后有新内容" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.StaleNewSegments(cloud, addedSegments = 3, addedDurationMs = 102_000L, canceled = false),
                session, true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑫ 仅转写" to {
            val model = recordingOrganizeCardModel(
                RecordingOrganizeState.RawOnly(activeRecording = false),
                session.copy(mode = RecordingMode.Raw), true, {}, {}, {}, {}, {}, {},
            )!!
            RecordingOrganizeStatusCard(model)
        },
        "⑬ 成功 · 来源行" to {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RecordingProvenanceRow(
                    RecordingOrganizeSource(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash", completedAt = now),
                    justUpdated = true,
                    manualEdit = false,
                )
                RecordingProvenanceRow(oldSource, justUpdated = false, manualEdit = false)
            }
        },
    )
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items.forEach { (label, body) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, style = InfinityTypography.labelMedium, color = MaterialTheme.colorScheme.primary)
                body()
            }
        }
    }
}

@Preview(name = "外屏 失败保留旧版 正式 深中360", widthDp = 360, heightDp = 640, locale = "zh-rCN")
@Composable
internal fun RecordingOrganizeNarrowFailedPreview() = OrganizeStatusPreviewFrame {
    val cloud = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash")
    val now = 1_763_000_200_000L
    val oldSource = RecordingOrganizeSource(cloud = false, model = "Qwen3-4B", completedAt = now - 240_000L)
    val fail = RecordingOrganizeFailure(RecordingOrganizeErrorKind.Timeout, cloud, now, 75_000L, now + 60_000L)
    val session = RecordingSession(id = "preview-f", createdAt = now, title = "周会", organized = "正文", organizedSource = oldSource, lastOrganizeFailure = fail)
    val model = recordingOrganizeCardModel(
        RecordingOrganizeState.FailedKeptOld(fail, cloud, 60, oldSource),
        session, true, {}, {}, {}, {}, {}, {},
    )!!
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InfinityPanelTabs(
            tabs = listOf(InfinityPanelTab(false, "逐字稿"), InfinityPanelTab(true, "整理稿", dot = MaterialTheme.colorScheme.error)),
            selected = true,
            onSelect = {},
        )
        RecordingOrganizeStatusCard(model)
        RecordingVersionLabel(isPrevious = false, source = oldSource)
        Text("会议结论", style = InfinityTypography.titleSmall)
        Text("本周明确了 SenseVoice 二遍精修在不同内存机型上的自动分级参数。", style = InfinityTypography.bodyLarge.forReading())
    }
}

@Preview(name = "外屏 失败保留旧版 浅英360", widthDp = 360, heightDp = 640, locale = "en")
@Composable
internal fun RecordingOrganizeNarrowFailedLightEnPreview() = OrganizeStatusPreviewFrame(InfinityThemeMode.LIGHT) {
    val cloud = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash")
    val now = 1_763_000_200_000L
    val oldSource = RecordingOrganizeSource(cloud = false, model = "Qwen3-4B", completedAt = now - 240_000L)
    val fail = RecordingOrganizeFailure(RecordingOrganizeErrorKind.Timeout, cloud, now, 75_000L, now + 60_000L)
    val session = RecordingSession(id = "preview-f-en", createdAt = now, title = "Sync", organized = "Body", organizedSource = oldSource, lastOrganizeFailure = fail)
    val model = recordingOrganizeCardModel(
        RecordingOrganizeState.FailedKeptOld(fail, cloud, 60, oldSource),
        session, true, {}, {}, {}, {}, {}, {},
    )!!
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InfinityPanelTabs(
            tabs = listOf(InfinityPanelTab(false, "Transcript"), InfinityPanelTab(true, "Cleaned up", dot = MaterialTheme.colorScheme.error)),
            selected = true,
            onSelect = {},
        )
        RecordingOrganizeStatusCard(model)
        RecordingVersionLabel(isPrevious = false, source = oldSource)
        Text("Key Decisions", style = InfinityTypography.titleSmall)
        Text("Confirmed automatic RAM-tier thresholds for SenseVoice two-pass refinement.", style = InfinityTypography.bodyLarge.forReading())
    }
}

@Preview(name = "内屏 首次生成 正式 深中840", widthDp = 840, heightDp = 520, locale = "zh-rCN")
@Composable
internal fun RecordingOrganizeWideRunningPreview() = OrganizeStatusPreviewFrame {
    val cloud = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash")
    val now = 1_763_000_200_000L
    val run = RecordingOrganizeRun("preview-w", cloud, RecordingOrganizeStage.Points, 2, 4, now - 18_000L)
    val model = recordingOrganizeCardModel(
        RecordingOrganizeState.RunningFirstTime(run, 18, .50f),
        RecordingSession(id = "preview-w", createdAt = now, title = "周会"), true, {}, {}, {}, {}, {}, {},
    )!!
    Row(Modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("逐字稿", style = InfinityTypography.titleSmall)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            listOf(
                "00:00  林妍  本周先核对二遍精修在不同内存档位下的退避阈值。",
                "00:24  陈默  连续两段 RTF 超过 0.65 会自动降级到纯流式识别。",
            ).forEach {
                Text(it, style = InfinityTypography.bodyLarge.forReading(), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("整理稿", style = InfinityTypography.titleSmall)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RecordingOrganizeStatusCard(model)
        }
    }
}

private val ProtoRichMarkdown = """
    ## 架构评审结论

    本次评审确认：工作区授权启用后，Agent 可直接读写录音文档 `.md` 并只读访问原始 `.wav` 音频；导出支持 `1440px` 基准宽度无上限 `1:1` 长图与自适应矢量 PDF。

    [00:12](recording://seek/12000) [02:48](recording://seek/168000) [05:30](recording://seek/330000)

    ### 模块分工与交付指标

    | 模块 | 状态 | 规格 |
    |---|---|---|
    | 资料库同步 | 已就绪 | CAS 写 |
    | 长图编码 | 已验证 | `1440px+` |
    | 矢量 PDF | 已验证 | 不拆块 |

    ```mermaid
    flowchart LR
        A[录音听写] --> B[云端富格式整理]
        B --> C[资料库双向同步]
        C --> D[无上限 1:1 导出]
    ```

    ```echarts
    {
      "title": { "text": "各环节耗时分布（ms）" },
      "tooltip": {},
      "xAxis": { "type": "category", "data": ["转写", "整理", "同步", "导出"] },
      "yAxis": { "type": "value" },
      "series": [{ "type": "bar", "data": [180, 420, 95, 260] }]
    }
    ```

    $$\text{ScaleRatio} = \frac{\text{CanvasWidth}_{\text{px}}}{720} \times 1.0, \quad W_{\text{base}} = 1440\text{px}$$
""".trimIndent()

private val ProtoEditorMarkdown = """
    ### 核心预算核算

    已核对 Q4 音频处理链路吞吐量，见 [01:15](recording://seek/75000)。

    | 指标 | 当前 | 目标 |
    |---|---|---|
    | 基准宽 | `1440px` | 无上限 |
    | 完整度 | 单文件 | `1:1` |

    $$\text{Memory}_{\text{band}} \approx 4 \times W \times 256\text{ B}$$
""".trimIndent()

private val ProtoSegmentStarts = setOf(12_000L, 75_000L, 168_000L, 330_000L)

private val ProtoOrganizeSource = RecordingOrganizeSource(
    cloud = true,
    provider = "OpenAI",
    model = "gpt-5.4",
    completedAt = 1_760_000_000_000L,
)

@Composable
private fun RecordingRichProtoFrame(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Preview(name = "1. 富格式整理稿 窄屏深色中文", widthDp = 360, heightDp = 1220, locale = "zh-rCN")
@Composable
internal fun ProtoRichSummaryNarrowDarkPreview() {
    RecordingRichProtoFrame(dark = true) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "录音整理与导出升级评审",
                        style = InfinityTypography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "编辑整理稿",
                        onClick = {},
                        size = InfinityIconButtonSize.Compact,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.IosShare,
                        contentDescription = "导出文档",
                        onClick = {},
                        size = InfinityIconButtonSize.Compact,
                    )
                }
                RecordingProvenanceRow(
                    source = ProtoOrganizeSource,
                    justUpdated = false,
                    manualEdit = false,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                RecordingRichSummaryBody(
                    markdown = ProtoRichMarkdown,
                    validSegmentStarts = ProtoSegmentStarts,
                    onPlayAtMs = {},
                )
            }
        }
    }
}

@Preview(name = "2. 富格式整理稿 宽屏双栏浅色中文", widthDp = 840, heightDp = 960, locale = "zh-rCN")
@Composable
internal fun ProtoRichSummaryWideLightPreview() {
    RecordingRichProtoFrame(dark = false) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(0.95f).fillMaxHeight().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                ) {
                    Text("原始转写（共 4 段）", style = InfinityTypography.titleSmall)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val transcripts = listOf(
                        Triple("00:12", "架构师", "授权开启后 Agent 应该能按作用域读取录音文档，并且同步只读访问原始音频。"),
                        Triple("02:48", "客户端", "导出图像基准宽度升到 1440px，长内容直接放开高度和宽度的双向上限。"),
                        Triple("05:30", "渲染组", "通过分带流式 PNG 编码与自适应分页 PDF，确保图表与数学公式不截断。"),
                    )
                    transcripts.forEachIndexed { idx, (time, speaker, text) ->
                        Surface(
                            shape = InfinityShapeTokens.Field,
                            color = if (idx == 1) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                Modifier.padding(12.dp),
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
                                    Text(
                                        text = speaker,
                                        style = InfinityTypography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Text(text = text, style = InfinityTypography.bodyMedium)
                            }
                        }
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    Modifier.weight(1.15f).fillMaxHeight().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("整理稿", style = InfinityTypography.titleSmall, modifier = Modifier.weight(1f))
                        InfinityPillButton(
                            text = "导出文档",
                            onClick = {},
                            tone = InfinityPillTone.NEUTRAL,
                            icon = Icons.Rounded.IosShare,
                            compact = true,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RecordingProvenanceRow(
                        source = ProtoOrganizeSource,
                        justUpdated = true,
                        manualEdit = false,
                    )
                    RecordingRichSummaryBody(
                        markdown = ProtoRichMarkdown,
                        validSegmentStarts = ProtoSegmentStarts,
                        onPlayAtMs = {},
                    )
                }
            }
        }
    }
}

@Preview(name = "3. 整理稿内联编辑器与预览 窄屏大字深色", widthDp = 360, heightDp = 900, locale = "zh-rCN", fontScale = 1.3f)
@Composable
internal fun ProtoRichInlineEditorPreview() {
    RecordingRichProtoFrame(dark = true) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Text("编辑整理稿", style = InfinityTypography.titleLarge)
                RecordingRichInlineEditor(
                    draft = ProtoEditorMarkdown,
                    onDraftChange = {},
                    validSegmentStarts = ProtoSegmentStarts,
                    onPlayAtMs = {},
                    onCancel = {},
                    onSave = {},
                    initialPreviewMode = true,
                )
            }
        }
    }
}

@Composable
private fun RecordingExportProtoShell(
    title: String,
    state: RecordingExportSheetState,
    dark: Boolean,
) {
    RecordingRichProtoFrame(dark = dark) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .padding(vertical = 14.dp)
                                .width(40.dp)
                                .height(4.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                    }
                    Text(
                        text = title,
                        style = InfinityTypography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(12.dp))
                    RecordingExportSheetContent(
                        state = state,
                        onFormatChange = {},
                        onScopeChange = {},
                        onSave = {},
                        onShare = {},
                        onCancelExport = {},
                    )
                }
            }
        }
    }
}

@Preview(name = "4. 录音导出面板 PNG长图 浅色中文", widthDp = 360, heightDp = 760, locale = "zh-rCN")
@Composable
internal fun ProtoRecordingExportPngLightZhPreview() {
    RecordingExportProtoShell(
        title = "导出录音文档",
        dark = false,
        state = RecordingExportSheetState(
            visible = true,
            sessionTitle = "产品架构与音频权限评审会",
            durationLabel = "14:32",
            segmentCount = 48,
            hasOrganized = true,
            hasRaw = true,
            format = SessionExportFormat.PNG,
            scope = RecordingExportScope.ORGANIZED_AND_RAW,
            estimate = SessionExportEstimate(
                primaryFileCount = 1,
                attachmentArchive = false,
                approxBytes = 2_650_000L,
            ),
        ),
    )
}

@Preview(name = "5. Recording Export Sheet PDF Dark EN", widthDp = 360, heightDp = 760, locale = "en")
@Composable
internal fun ProtoRecordingExportPdfDarkEnPreview() {
    RecordingExportProtoShell(
        title = "Export recording",
        dark = true,
        state = RecordingExportSheetState(
            visible = true,
            sessionTitle = "Audio Pipeline & Canvas Design Sync",
            durationLabel = "14:32",
            segmentCount = 48,
            hasOrganized = true,
            hasRaw = true,
            format = SessionExportFormat.PDF,
            scope = RecordingExportScope.ORGANIZED_AND_RAW,
            estimate = SessionExportEstimate(
                primaryFileCount = 1,
                attachmentArchive = false,
                approxBytes = 420_000L,
                approxPages = 4,
            ),
        ),
    )
}
