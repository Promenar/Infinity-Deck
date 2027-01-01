package com.promenar.infinity.recording

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow

/*
 * 录音听写页：外屏 360dp 为录音卡加页签，内屏 840dp 为通栏录音卡加逐字稿、整理稿双栏。
 * 覆盖待录音、录音中、暂停、逐字稿（播放中高亮）、整理稿、云端待确认、整理失败提示、
 * 已保存到资料、矮窗口整页滚动，以及编辑面板与录音方式弹层；深浅色、中英文、1.3 倍字号交叉取样。
 * 示例数据均为虚构。
 */

private const val SAMPLE_ORGANIZED =
    "产品讨论\n\n录音转写保留逐字稿与时间点，整理稿按议题分段。\n\nThe transcript preserves timestamps and original wording."

private fun recordingSample(
    phase: RecordingPhase = RecordingPhase.Finished,
    organized: String = SAMPLE_ORGANIZED,
    documentId: String? = null,
    segments: Int = 2,
    organizedThrough: Int = if (organized.isNotBlank()) segments else 0,
    organizedSource: RecordingOrganizeSource? = null,
    lastOrganizeFailure: RecordingOrganizeFailure? = null,
) = RecordingSession(
    id = "recording-preview",
    createdAt = 0L,
    title = "产品讨论 Product review",
    phase = phase,
    audioBytes = 92_000L * 32,
    segments = listOf(
        RecordingSegment(0, 26_000, "今天确认录音转写的交付范围。The transcript keeps the original wording."),
        RecordingSegment(26_000, 52_000, "逐字稿保留时间点，整理稿按议题分段。Review the English terminology."),
    ).take(segments),
    organized = organized,
    organizedThrough = organizedThrough,
    documentId = documentId,
    organizedSource = organizedSource,
    lastOrganizeFailure = lastOrganizeFailure,
)

@Composable
private fun RecordingFrame(mode: InfinityThemeMode, content: @Composable () -> Unit) {
    InfinityTheme(preferences = InfinityThemePreferences(mode = mode, colorSource = InfinityColorSource.INFINITY)) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}

// 测试对白按回放全长和实时末尾 16 秒采样，响度以整数百分比保存。
private val playbackSample = listOf(
    0, 0, 0, 0, 8, 60, 75, 72, 72, 31, 10, 36, 71, 70, 35, 56, 82, 78, 63, 53, 66, 44, 36, 29,
    46, 66, 38, 8, 47, 77, 74, 69, 49, 16, 0, 0, 0, 0, 0, 0, 11, 73, 71, 62, 58, 65, 77, 82,
    80, 53, 8, 66, 75, 70, 56, 62, 71, 71, 45, 8, 16, 57, 67, 68, 73, 75, 70, 67, 64, 58, 52, 28,
    1, 0, 0, 0, 0, 24, 65, 72, 68, 36, 17, 47, 75, 74, 69, 52, 70, 69, 68, 40, 65, 67, 45, 29,
    27, 64, 64, 72, 75, 71, 72, 67, 55, 13, 12, 54, 71, 65, 40, 5, 53, 78, 72, 63, 58, 70, 69, 59,
    38, 10, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 30, 65, 72, 54, 11, 0, 0,
    0, 0, 0, 0, 0, 0, 0, 0, 0, 40, 52, 56, 52, 36, 2, 75, 68, 70, 42, 1, 0, 0, 0, 0,
    0, 0, 2, 5, 20, 86, 62, 71, 77, 80, 78, 52, 10, 66, 88, 69, 2, 71, 81, 74, 32, 6, 19, 64,
    48, 25, 16, 76, 74, 70, 15, 0, 0, 0, 0, 0, 0, 38, 64, 54, 49, 19, 66, 54, 27, 68, 72, 36,
    16, 86, 77, 63, 38, 47, 68, 65, 59, 48, 26, 42, 60, 53, 16, 47, 83, 64, 71, 65, 58, 52, 51, 19,
    0, 0, 0, 0, 0, 0, 1, 83, 97, 76, 3, 62, 62, 53, 27, 7, 8, 9, 61, 62, 51, 8, 12, 9,
    50, 41, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
    0, 0, 93, 97, 81, 40, 2, 58, 82, 33, 43, 22, 27, 83, 73, 68, 52, 43, 13, 1, 0, 0, 0, 0,
    0, 0, 0, 0, 0, 0, 0, 3, 69, 98, 76, 56, 27, 2, 36, 63, 46, 37, 2, 2, 65, 90, 100, 100,
    100, 71, 60, 54, 98, 96, 68, 36, 5, 39, 74, 100, 70, 31, 56, 100, 100, 94, 76, 2, 0, 0, 0, 0,
    0, 0, 0, 64, 59, 40, 11, 68, 97, 80, 69, 64, 61, 58, 20, 72, 100, 69, 100, 80, 77, 57, 9, 62,
    100, 95, 45, 6, 98, 73, 62, 32, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 27, 76, 82, 80, 74,
    55, 21, 1, 0, 0, 0, 0, 0, 0, 16, 92, 77, 73, 75, 83, 62, 10, 70, 85, 76, 70, 74, 15, 52,
    82, 82, 74, 63, 82, 84, 80, 70, 19, 24, 74, 41, 12, 82, 73, 65, 51, 12, 0, 0, 0, 0, 1, 16,
    21, 72, 82, 76, 53, 10, 5, 27, 76, 77, 26, 25, 54, 76, 53, 12, 60, 81, 79, 46, 8, 6, 59, 82,
    79, 87, 27, 57, 87, 78, 59, 76, 71, 47, 10, 32, 84, 80, 68, 23, 75, 63, 10, 16, 31, 63, 60, 62,
    60, 32, 4, 0, 0, 0, 0, 0
).map { it / 100f }

private val captureSample = listOf(
    71, 65, 70, 38, 0, 0, 0, 0, 0, 1, 60, 50, 0, 0, 0, 0, 34, 55, 44, 73, 31, 0, 0, 4,
    65, 73, 76, 49, 75, 69, 57, 46, 39, 64, 57, 0, 0, 47, 51, 56, 59, 48, 77, 51, 68, 47, 51, 35,
    74, 66, 53, 6, 0, 0, 85, 56, 61, 18, 48, 51, 10, 44, 0, 0, 0, 0, 0, 0, 0, 0, 0, 77,
    73, 58, 52, 37, 78, 45, 2, 0, 0, 0, 0, 61, 80, 21, 54, 26, 68, 100, 81, 83, 71, 36, 86, 60,
    100, 61, 0, 0, 42, 52, 71, 77, 64, 62, 100, 84, 40, 99, 62, 71, 16, 0, 0, 0, 0, 77, 74, 27,
    0, 0, 52, 79, 79, 53, 78, 61, 74, 73, 83, 64, 58, 57, 68, 22, 0, 11, 61, 72, 9, 71, 30, 67,
    52, 72, 8, 79, 65, 80, 71, 52, 66, 65, 64, 15, 61, 56, 5, 0
).map { it / 100f }

@Composable
private fun RecordingExample(
    session: RecordingSession?,
    organized: Boolean = false,
    route: RecordingRoute = RecordingRoute.Local,
    failure: Int? = null,
    playing: Boolean = false,
    partial: String = "下一项：核对中英文界面。Check the controls.",
    history: List<RecordingSession> = listOfNotNull(session),
    asr: RecordingAsrModelState = RecordingAsrModelState.Installed,
    recognizing: Boolean = false,
    analyzing: Boolean = false,
    organizeRun: RecordingOrganizeRun? = null,
) {
    val active = session?.phase == RecordingPhase.Recording || session?.phase == RecordingPhase.Paused
    val waveform = remember { MutableStateFlow(RecordingWaveformSamples(captureSample, 160)) }
    RecordingPageContent(
        state = RecordingScreenState(
            sessions = history,
            activeId = session?.id.takeIf { active },
            organizingId = organizeRun?.sessionId,
            organizeRun = organizeRun,
            recognizingId = session?.id.takeIf { recognizing },
            recognizeProgress = if (recognizing) .45f else 0f,
            speakerAnalysisId = session?.id.takeIf { analyzing },
            speakerProgress = if (analyzing) .45f else 0f,
            durationMs = session?.durationMs ?: 0L,
            partial = partial,
            failure = failure,
            ready = true,
            cloudLabel = "DeepSeek · deepseek-v4-flash",
            localLabel = "Qwen3-0.6B",
        ),
        current = session,
        organized = organized,
        route = route,
        waveform = waveform,
        playbackEnvelope = if (!active && session != null && session.audioBytes > 0) playbackSample else emptyList(),
        playing = playing,
        positionMs = minOf(26_000f, (session?.durationMs ?: 0L) * .65f),
        asrModel = asr,
    )
}

private fun recordingHistory() = listOf(
    recordingSample().copy(id = "history-1", title = "产品讨论 Product review"),
    recordingSample(
        RecordingPhase.Interrupted,
        lastOrganizeFailure = RecordingOrganizeFailure(RecordingOrganizeErrorKind.Timeout, failedAt = 0L),
    ).copy(id = "history-2", title = "周会 Weekly sync", audioBytes = 1_260_000L * 32),
    recordingSample().copy(id = "history-3", title = "访谈：离线同步 Offline sync interview", audioBytes = 3_725_000L * 32),
)

@PreviewTest
@Preview(name = "待录音 深中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Composable
fun recordingIdlePreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(session = null, history = recordingHistory())
}

@PreviewTest
@Preview(name = "待录音 浅英840 内屏 大字", widthDp = 840, heightDp = 720, locale = "en", fontScale = 1.3f)
@Composable
fun recordingIdleWidePreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(session = null, history = recordingHistory())
}

@PreviewTest
@Preview(name = "待录音 无记录 浅中840 内屏", widthDp = 840, heightDp = 720, locale = "zh-rCN")
@Composable
fun recordingIdleEmptyWidePreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(session = null, history = emptyList())
}

@PreviewTest
@Preview(name = "录音中 深中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "录音中 深英360 大字", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f)
@Preview(name = "录音中 深中840 内屏", widthDp = 840, heightDp = 720, locale = "zh-rCN")
@Composable
fun recordingRunningPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(
        recordingSample(RecordingPhase.Recording),
        partial = "这是正在听写的同一个段落。The live transcription wraps onto the next line and keeps the indicator after the last word.",
    )
}

@PreviewTest
@Preview(name = "录音刚开始 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "录音刚开始 浅英840 内屏", widthDp = 840, heightDp = 720, locale = "en")
@Composable
fun recordingListeningPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(recordingSample(RecordingPhase.Recording, organized = "", segments = 0), partial = "")
}

@PreviewTest
@Preview(name = "录音暂停 浅中360 大字", widthDp = 360, heightDp = 800, locale = "zh-rCN", fontScale = 1.3f)
@Preview(name = "录音暂停 浅英360", widthDp = 360, heightDp = 800, locale = "en")
@Preview(name = "录音暂停 浅英840 内屏 大字", widthDp = 840, heightDp = 720, locale = "en", fontScale = 1.3f)
@Composable
fun recordingPausedPreview() = RecordingFrame(InfinityThemeMode.LIGHT) { RecordingExample(recordingSample(RecordingPhase.Paused)) }

@PreviewTest
@Preview(name = "逐字稿 浅英360 大字", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f)
@Preview(name = "逐字稿 浅中840 内屏", widthDp = 840, heightDp = 720, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun recordingTranscriptPreview() = RecordingFrame(InfinityThemeMode.LIGHT) { RecordingExample(recordingSample(), playing = true) }

@PreviewTest
@Preview(name = "整理稿 深中360 大字", widthDp = 360, heightDp = 800, locale = "zh-rCN", fontScale = 1.3f)
@Preview(name = "整理稿 深英840 内屏", widthDp = 840, heightDp = 720, locale = "en")
@Composable
fun recordingOrganizedPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(
        recordingSample(
            organizedSource = RecordingOrganizeSource(cloud = false, model = "Qwen3-0.6B", completedAt = 1_763_000_000_000L),
        ),
        organized = true,
    )
}

@PreviewTest
@Preview(name = "云端待确认 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "云端待确认 浅英360 大字", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f)
@Preview(name = "云端待确认 浅中840 内屏", widthDp = 840, heightDp = 720, locale = "zh-rCN")
@Composable
fun recordingConsentPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(recordingSample(RecordingPhase.Recording, organized = ""), organized = true, route = RecordingRoute.Consent)
}

@PreviewTest
@Preview(name = "整理失败提示 深中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "整理失败提示 深英360 大字", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f)
@Preview(name = "整理失败提示 深英840 内屏", widthDp = 840, heightDp = 720, locale = "en")
@Composable
fun recordingFailurePreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(
        recordingSample(
            organized = "",
            lastOrganizeFailure = RecordingOrganizeFailure(
                kind = RecordingOrganizeErrorKind.Timeout,
                engine = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash"),
                failedAt = 1_763_000_000_000L,
                elapsedMs = 75_000L,
                retryAtEpochMs = 60_000L,
            ),
        ),
        organized = true,
    )
}

@PreviewTest
@Preview(name = "重新整理中 深中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "重新整理中 深英840 内屏", widthDp = 840, heightDp = 720, locale = "en")
@Composable
fun recordingOrganizeRerunPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(
        session = recordingSample(
            organizedSource = RecordingOrganizeSource(cloud = false, model = "Qwen3-4B", completedAt = 1_763_000_000_000L),
        ),
        organized = true,
        organizeRun = RecordingOrganizeRun(
            sessionId = "recording-preview",
            engine = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash"),
            stage = RecordingOrganizeStage.Overview,
            step = 3,
            totalSteps = 4,
        ),
    )
}

@PreviewTest
@Preview(name = "整理失败保留旧稿 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "整理失败保留旧稿 浅英360", widthDp = 360, heightDp = 800, locale = "en")
@Composable
fun recordingOrganizeFailedKeptOldPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(
        session = recordingSample(
            organizedSource = RecordingOrganizeSource(cloud = false, model = "Qwen3-4B", completedAt = 1_763_000_000_000L),
            lastOrganizeFailure = RecordingOrganizeFailure(
                kind = RecordingOrganizeErrorKind.Timeout,
                engine = RecordingOrganizeEngine(cloud = true, provider = "DeepSeek", model = "deepseek-v4-flash"),
                failedAt = 1_763_000_000_000L,
                elapsedMs = 75_000L,
                retryAtEpochMs = 60_000L,
            ),
        ),
        organized = true,
    )
}

@PreviewTest
@Preview(name = "已保存到资料 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Composable
fun recordingSavedPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(recordingSample(documentId = "/产品讨论 Product review-1a2b3c4d.md"))
}

@PreviewTest
@Preview(name = "已保存到资料 深英840 内屏 大字", widthDp = 840, heightDp = 720, locale = "en", fontScale = 1.3f)
@Composable
fun recordingSavedWidePreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(recordingSample(documentId = "/产品讨论 Product review-1a2b3c4d.md"))
}

@PreviewTest
@Preview(name = "录音中断 深中360 大字", widthDp = 360, heightDp = 800, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun recordingInterruptedPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(recordingSample(RecordingPhase.Interrupted, organized = ""), route = RecordingRoute.Raw)
}

@PreviewTest
@Preview(name = "录音中断 浅英840 内屏", widthDp = 840, heightDp = 720, locale = "en")
@Composable
fun recordingInterruptedWidePreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(recordingSample(RecordingPhase.Interrupted, organized = ""), route = RecordingRoute.Raw)
}

@PreviewTest
@Preview(name = "仅转写 整理稿 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Composable
fun recordingRawOnlyPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(recordingSample(organized = ""), organized = true, route = RecordingRoute.Raw)
}

@PreviewTest
@Preview(name = "矮窗口整页滚动 深中360", widthDp = 360, heightDp = 420, locale = "zh-rCN")
@Preview(name = "矮窗口整页滚动 深英800 横屏", widthDp = 800, heightDp = 360, locale = "en")
@Composable
fun recordingShortWindowPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(recordingSample())
}

@PreviewTest
@Preview(name = "编辑录音 浅中360 大字", widthDp = 360, heightDp = 640, locale = "zh-rCN", fontScale = 1.3f)
@Preview(name = "编辑录音 浅中640 宽面板", widthDp = 640, heightDp = 640, locale = "zh-rCN")
@Composable
fun recordingEditLightPreview() = RecordingFrame(InfinityThemeMode.LIGHT) { RecordingEditExample() }

@PreviewTest
@Preview(name = "编辑录音 深英360 大字", widthDp = 360, heightDp = 640, locale = "en", fontScale = 1.3f)
@Preview(name = "编辑录音 深英360 矮窗口", widthDp = 360, heightDp = 360, locale = "en", fontScale = 1.3f)
@Composable
fun recordingEditDarkPreview() = RecordingFrame(InfinityThemeMode.DARK) { RecordingEditExample() }

@Composable
private fun RecordingEditExample() {
    val sample = recordingSample()
    Column(Modifier.padding(InfinitySpacing.ScreenHorizontal)) {
        RecordingEditorContent(
            sample.title, listOf("Zipformer", "Infinity Deck"), true, 3, sample.organized,
            onTitle = {}, onHotwords = {}, onUseLibrary = {}, onDraft = {}, onSave = {}, onCancel = {},
        )
    }
}

/** 设置页里的整理方式分段控件。 */
@PreviewTest
@Preview(name = "录音方式 浅英360 大字", widthDp = 360, locale = "en", fontScale = 1.3f)
@Preview(name = "录音方式 浅中360", widthDp = 360, locale = "zh-rCN")
@Composable
fun recordingModesPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    Column(Modifier.fillMaxWidth().padding(InfinitySpacing.ScreenHorizontal)) {
        RecordingModeOptions(RecordingMode.Auto) {}
    }
}

/** 录音设置页音频归档单行下拉策略分区。 */
@PreviewTest
@Preview(name = "音频归档策略 深中360", widthDp = 360, locale = "zh-rCN")
@Preview(name = "音频归档策略 深英360 大字", widthDp = 360, locale = "en", fontScale = 1.3f)
@Composable
fun recordingArchivePolicyPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    Column(Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Large)) {
        RecordingArchivePolicySection(
            policy = RecordingArchivePolicy.KEEP_PCM,
            onSelect = {},
        )
    }
}

@PreviewTest
@Preview(name = "听写模型下载 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Composable
fun recordingAsrDownloadPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(
        session = recordingSample().copy(segments = emptyList(), organized = ""),
        asr = RecordingAsrModelState.Downloading(56_000_000, 134_000_000),
    )
}

@PreviewTest
@Preview(name = "重新识别 深英840 内屏", widthDp = 840, heightDp = 720, locale = "en")
@Composable
fun recordingRecognizingPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(recordingSample().copy(manualEdit = true), recognizing = true)
}

@PreviewTest
@Preview(name = "热词库 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Preview(name = "热词库 浅英840 内屏", widthDp = 840, heightDp = 720, locale = "en", fontScale = 1.3f)
@Composable
fun recordingHotwordLibraryPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingHotwordLibraryContent(
        entries = listOf(
            RecordingHotword("a", "Infinity Deck"),
            RecordingHotword("b", "llama.cpp", "Lama CPP"),
            RecordingHotword("c", "Zipformer", enabled = false),
            RecordingHotword("d", "蔺晨"),
        ),
        ready = true,
        unknown = { text -> listOf('蔺').filter { it in text } },
        onSave = { null }, onDelete = {}, onToggle = { _, _ -> }, onImport = { null }, onBack = {},
    )
}

@PreviewTest
@Preview(name = "多人声纹 深中390", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun recordingVoiceprintPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    val bytes = 20_550L * 32
    RecordingExample(
        recordingSample(organized = "").copy(
            title = "地铁听写",
            audioBytes = bytes,
            distinguishSpeakers = true,
            speakerAnalyzedBytes = bytes,
            speakers = List(3) { RecordingSpeaker(it) },
            segments = listOf(
                RecordingSegment(150, 4940, "进隧道的时候，网络断了几秒。录下来的声音还在吗？", speakerId = 0),
                RecordingSegment(5490, 10730, "在。你听，从我说话开始，一直到关门的声音，都很清楚。", speakerId = 1),
                RecordingSegment(11640, 15800, "我听到了。中间停了一小会儿，那是我们都没说话。", speakerId = 2),
                RecordingSegment(16200, 20380, "对，这一段就留着吧。下次直接从这里接着听。", speakerId = 0),
            ),
        ),
        playing = true,
    )
}

private fun speakerRecordingSample() = recordingSample().let { sample ->
    sample.copy(
        distinguishSpeakers = true,
        speakers = listOf(RecordingSpeaker(0, "林妍"), RecordingSpeaker(1)),
        segments = sample.segments.mapIndexed { index, segment -> segment.copy(speakerId = index) },
        speakerAnalyzedBytes = sample.audioBytes,
        organized = "**林妍**\n\n本周完成热词库。\n\n**说话人 2**\n\n内屏逐字稿与整理稿并排。",
    )
}

@PreviewTest
@Preview(name = "说话人 深中840 内屏", widthDp = 840, heightDp = 800, locale = "zh-rCN")
@Preview(name = "说话人 深英360 外屏", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f)
@Composable
fun recordingSpeakerDetailPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(speakerRecordingSample())
}

@PreviewTest
@Preview(name = "说话人分析 浅中360", widthDp = 360, heightDp = 800, locale = "zh-rCN")
@Composable
fun recordingSpeakerAnalysisPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingExample(recordingSample().copy(distinguishSpeakers = true), analyzing = true)
}

@PreviewTest
@Preview(name = "声纹库 浅中840 内屏", widthDp = 840, heightDp = 800, locale = "zh-rCN")
@Preview(name = "声纹库 浅英360 外屏", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f)
@Composable
fun recordingVoiceLibraryPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingVoiceLibraryContent(
        people = listOf(
            RecordingVoicePerson(id = "preview-1", name = "林妍", samples = listOf(
                RecordingVoiceSample(id = "preview-s1", source = "产品讨论", durationMs = 15_000L,
                    createdAt = 1_763_000_000_000, embedding = emptyList()),
            )),
            RecordingVoicePerson(id = "preview-2", name = "James Park"),
        ),
        model = RecordingAsrModelState.Installed, ready = true, onBack = {}, onPerson = {}, onEnroll = {},
        onDownload = {}, onCancelDownload = {},
    )
}

@PreviewTest
@Preview(name = "富格式整理稿集成 深中360", widthDp = 360, heightDp = 1200, locale = "zh-rCN")
@Preview(name = "富格式整理稿集成 深中840 内屏", widthDp = 840, heightDp = 960, locale = "zh-rCN")
@Composable
fun recordingRichOrganizedPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    val richMarkdown = """
        ### 架构与交付同步

        授权开启后 Agent 可读写录音文档 `.md` 并只读访问原始 `.wav`；导出支持 `1440px` 基准宽无上限 `1:1` 长图。

        [00:00](recording://seek/0) [00:26](recording://seek/26000)

        | 模块 | 状态 | 规格 |
        |---|---|---|
        | 资料库同步 | 已就绪 | CAS 写 |
        | 长图编码 | 已验证 | `1440px+` |

        ```mermaid
        flowchart LR
            A[录音听写] --> B[富格式整理]
            B --> C[无上限导出]
        ```

        ```echarts
        {
          "title": { "text": "阶段耗时（ms）" },
          "tooltip": {},
          "xAxis": { "type": "category", "data": ["转写", "整理", "同步", "导出"] },
          "yAxis": { "type": "value" },
          "series": [{ "type": "bar", "data": [180, 420, 95, 260] }]
        }
        ```

        $$\text{ExportWidth}_{\text{px}} = \max(1440,\; 2 \times W)$$
    """.trimIndent()
    val sample = recordingSample(
        organized = richMarkdown,
        organizedSource = RecordingOrganizeSource(cloud = true, provider = "OpenAI", model = "gpt-5.4", completedAt = 1_763_000_000_000L),
    )
    RecordingPageContent(
        state = RecordingScreenState(sessions = listOf(sample), durationMs = sample.durationMs, ready = true, cloudLabel = "OpenAI · gpt-5.4"),
        current = sample,
        organized = true,
        route = RecordingRoute.Cloud,
        waveform = remember { MutableStateFlow(RecordingWaveformSamples(List(80) { .35f }, 80)) },
        onExport = {},
    )
}

@PreviewTest
@Preview(name = "整理稿内联编辑预览 深中360 大字", widthDp = 360, heightDp = 880, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun recordingRichEditorPreviewMode() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingRichInlineEditor(
        draft = "### 核对结论\n\n见 [00:00](recording://seek/0)。\n\n| 项目 | 结果 |\n|---|---|\n| 单图 | `1440px+` |\n\n" +
            "\$\$\\text{Memory} \\approx 4W\$\$",
        onDraftChange = {},
        validSegmentStarts = setOf(0L),
        onPlayAtMs = {},
        onCancel = {},
        onSave = {},
        modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.ScreenHorizontal),
        initialPreviewMode = true,
    )
}

@PreviewTest
@Preview(name = "整理稿内联编辑源码 浅英360", widthDp = 360, heightDp = 560, locale = "en")
@Composable
fun recordingRichEditorEditMode() = RecordingFrame(InfinityThemeMode.LIGHT) {
    RecordingRichInlineEditor(
        draft = "### Summary\n\nSee [00:00](recording://seek/0).",
        onDraftChange = {},
        validSegmentStarts = setOf(0L),
        onPlayAtMs = {},
        onCancel = {},
        onSave = {},
        modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.ScreenHorizontal),
        initialPreviewMode = false,
    )
}

@PreviewTest
@Preview(name = "录音导出面板 PNG 浅中360", widthDp = 360, heightDp = 700, locale = "zh-rCN")
@Composable
fun recordingExportSheetPngPreview() = RecordingFrame(InfinityThemeMode.LIGHT) {
    Column(Modifier.fillMaxWidth().padding(InfinitySpacing.ScreenHorizontal), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
        RecordingExportSheetContent(
            state = RecordingExportSheetState(
                visible = true,
                sessionTitle = "产品架构与音频权限评审",
                durationLabel = "14:32",
                segmentCount = 48,
                format = SessionExportFormat.PNG,
                scope = RecordingExportScope.ORGANIZED_AND_RAW,
                estimate = SessionExportEstimate(primaryFileCount = 1, attachmentArchive = false, approxBytes = 2_650_000L),
            ),
            onFormatChange = {},
            onScopeChange = {},
            onSave = {},
            onShare = {},
            onCancelExport = {},
        )
    }
}

@PreviewTest
@Preview(name = "录音导出面板 PDF 深英360", widthDp = 360, heightDp = 700, locale = "en")
@Composable
fun recordingExportSheetPdfPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    Column(Modifier.fillMaxWidth().padding(InfinitySpacing.ScreenHorizontal), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
        RecordingExportSheetContent(
            state = RecordingExportSheetState(
                visible = true,
                sessionTitle = "Audio Pipeline Sync",
                durationLabel = "14:32",
                segmentCount = 48,
                format = SessionExportFormat.PDF,
                scope = RecordingExportScope.ORGANIZED_AND_RAW,
                estimate = SessionExportEstimate(primaryFileCount = 1, attachmentArchive = false, approxBytes = 420_000L, approxPages = 4),
            ),
            onFormatChange = {},
            onScopeChange = {},
            onSave = {},
            onShare = {},
            onCancelExport = {},
        )
    }
}

@PreviewTest
@Preview(name = "暂停保存 英文窄屏大字", widthDp = 320, heightDp = 800, locale = "en", fontScale = 1.3f)
@Composable
fun recordingPausedNarrowPreview() = RecordingFrame(InfinityThemeMode.DARK) {
    RecordingExample(recordingSample(RecordingPhase.Paused))
}
