package com.promenar.infinity.ui.runtime

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.data.inference.InferenceSnapshot
import com.promenar.infinity.data.inference.InferenceCall
import com.promenar.infinity.data.inference.InferenceStatus
import com.promenar.infinity.ui.common.InfinityNoticeHistory
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import java.time.LocalDateTime
import java.time.ZoneId
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.ui.theme.InfinityAppearance
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

// 固定时间与样本，截图只比较同一秒的显示结果，不启动实际监测。
private val decodeTrace = listOf(
    24f, 28f, 26f, 29f, 34f, 33f, 31f, 32f, 35f, 38f,
    37f, 43f, 40f, 35f, 34f, 30f, 28f, 33f, 37f, 36f,
    39f, 43f, 42f, 41f, 37f, 34f, 32f, 35f, 36f, 39f,
)

private val localActivity = RuntimeActivity(
    id = "local", kind = RuntimeKind.AGENT, title = "整理采访笔记", source = "墨白 · 灯塔口述史",
    detail = "本机主模型正在生成访谈摘要。", time = "14:31", phase = RuntimePhase.RUNNING,
)

private val concurrentActivities = listOf(
    localActivity,
    RuntimeActivity(
        id = "cloud", kind = RuntimeKind.AGENT, title = "校对字幕", source = "星澜 · 深蓝来信",
        detail = "云端正在校对片头字幕。", time = "14:31", phase = RuntimePhase.RUNNING,
    ),
    RuntimeActivity(
        id = "build", kind = RuntimeKind.AGENT, title = "编译桌面端", source = "逐光 · 离线阅读",
        detail = "正在编译共享模块，结束后核对窗口启动。", time = "14:28", phase = RuntimePhase.RUNNING,
    ),
)

private val waitingActivities = listOf(
    localActivity.copy(
        phase = RuntimePhase.WAITING, label = "排队中", detail = "主模型已加载，等待嵌入任务释放本地引擎。",
    ),
    RuntimeActivity(
        id = "index", kind = RuntimeKind.INDEX, title = "索引航海日志", source = "资料库 · 航海档案",
        detail = "嵌入批次正在使用本地引擎。", time = "14:30", phase = RuntimePhase.RUNNING,
        label = "索引中", fraction = 168f / 240f, measure = "168 / 240 篇",
    ),
)

private fun channels(waiting: Boolean, gap: Boolean): List<RuntimeChannel> {
    val local = RuntimeMeter(
        id = "local", title = "Qwen3 · 8B", label = "解码速率", value = "39.0", unit = "t/s",
        state = "解码中", running = 3, live = true,
        trace = if (gap) decodeTrace.mapIndexed { i, sample -> sample.takeUnless { i in 8..11 } } else decodeTrace,
    )
    val first = if (waiting) {
        local.copy(
            value = "—", state = "等待引擎", running = 1, waiting = 1, trace = emptyList(),
            live = false, warning = true, notes = listOf("正在占用" to "嵌入模型", "已处理" to "168 / 240 篇"),
        )
    } else local
    val second = if (waiting) {
        RuntimeChannel(
            meter = RuntimeMeter(
                id = "index", title = "航海日志", label = "文档索引", value = "168", unit = "篇",
                state = "索引中", running = 1, waiting = 1, fraction = 168f / 240f, live = true,
            ),
            section = "嵌入索引", summary = "168 / 240 篇 · 索引中", jobId = "index",
        )
    } else {
        RuntimeChannel(
            meter = RuntimeMeter(
                id = "cloud", title = "DeepSeek · 云端", label = "出字速率", value = "82.0", unit = "字/秒",
                state = "生成中", running = 3, live = true, trace = listOf(46f, 71f, 75f, 82f),
            ),
            section = "云端推理", summary = "首字 1240 ms · 已输出 2048 字", jobId = "cloud",
        )
    }
    return listOf(
        RuntimeChannel(
            meter = first, section = "本地推理",
            summary = if (waiting) "正在等待嵌入批次" else "CPU · Q4_K_M · 首字 820 ms", jobId = "local",
        ),
        second,
    )
}

// 仪表单独观察推理快照，通知读取控制器的历史。全部按宿主本地时间构造，避免跨时区改变截图。
private val sampleTime = LocalDateTime.of(2026, 11, 3, 14, 32).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun inferenceSample(gap: Boolean, historyOnly: Boolean = false): InferenceSnapshot {
    fun sample(id: Long, local: Boolean, live: Boolean): InferenceCall {
        val trace = decodeTrace.mapIndexed { i, value ->
            if (gap && i in 8..15) null else if (local) value else value * 2f
        }
        val measured = trace.filterNotNull()
        return InferenceCall(
            id, if (local) "Qwen3 · 8B" else "DeepSeek V4 Flash", local, sampleTime - id * 42000L,
            if (live) InferenceStatus.LIVE else InferenceStatus.DONE,
            firstMs = if (gap) null else 482L, input = 2880, output = 432,
            cacheRead = if (local || gap) null else 1800, trace = trace,
            sampleSum = measured.sum().toLong(), sampleCount = measured.size.toLong(),
        )
    }
    return InferenceSnapshot(
        active = when {
            historyOnly -> emptyList()
            gap -> listOf(sample(1, local = false, live = true))
            else -> listOf(sample(1, local = true, live = true), sample(2, local = false, live = true))
        },
        history = listOf(sample(3, local = false, live = false)),
    )
}

private fun noticeSample(withHistory: Boolean): InfinityNoticeController {
    var now = sampleTime
    return InfinityNoticeController(InfinityNoticeHistory { now }).apply {
        if (withHistory) {
            show(InfinityNoticeSeverity.SUCCESS, "访谈整理稿已保存", source = InfinityNoticeSource.RECORDING)
            now += 60000L
            show(InfinityNoticeSeverity.SUCCESS, "已索引 3 份资料", source = InfinityNoticeSource.LIBRARY)
            now += 60000L
            show(InfinityNoticeSeverity.ERROR, "设备同步中断", source = InfinityNoticeSource.SYNC)
        }
    }
}

@Composable
private fun RuntimePreview(
    dark: Boolean = false,
    inner: Boolean = false,
    waiting: Boolean = false,
    gap: Boolean = false,
    section: RuntimePage? = null,
    empty: Boolean = false,
    historyOnly: Boolean = false,
) {
    val inference = remember(gap, waiting, empty, historyOnly) {
        if (empty || waiting) InferenceSnapshot() else inferenceSample(gap, historyOnly)
    }
    val notices = remember(empty, waiting) { noticeSample(!empty && !waiting) }
    CompositionLocalProvider(
        LocalInspectionMode provides true,
        LocalRuntimeInferencePreview provides inference,
        LocalInfinityNoticeController provides notices,
    ) {
        InfinityTheme(
            preferences = InfinityThemePreferences(
                mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
                appearance = InfinityAppearance.SILVER,
            ),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                RuntimeCenter(
                    open = true,
                    initialPage = section ?: if (waiting) RuntimePage.Activities else if (gap) RuntimePage.Inference else RuntimePage.Home,
                    compact = !inner,
                    mergedRail = inner && waiting,
                    channels = channels(waiting, gap),
                    jobs = if (waiting) waitingActivities else concurrentActivities,
                    history = emptyList(),
                    onDismiss = {}, onManage = {}, onAction = {}, onLocate = {}, onUnload = {},
                )
            }
        }
    }
}

@PreviewTest
@Preview(name = "运行中心 手机并发 浅", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun runtimeCenterPhoneLight() = RuntimePreview()

@PreviewTest
@Preview(name = "运行中心 手机并发 深", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun runtimeCenterPhoneDark() = RuntimePreview(dark = true)

@PreviewTest
@Preview(name = "运行中心 内屏并发 浅", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun runtimeCenterFoldLight() = RuntimePreview(inner = true)

@PreviewTest
@Preview(name = "运行中心 内屏合并栏等待 深", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun runtimeCenterFoldWaiting() = RuntimePreview(inner = true, waiting = true, dark = true)

@PreviewTest
@Preview(name = "运行中心 窄屏等待 浅", widthDp = 320, heightDp = 760, locale = "zh-rCN")
@Composable
fun runtimeCenterNarrowWaiting() = RuntimePreview(waiting = true)

@PreviewTest
@Preview(name = "运行中心 窄屏采样缺口 深", widthDp = 320, heightDp = 760, locale = "zh-rCN", fontScale = 1.15f)
@Composable
fun runtimeCenterNarrowGap() = RuntimePreview(dark = true, gap = true)

@PreviewTest
@Preview(name = "运行中心 通知历史", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun runtimeNoticesEmpty() = RuntimePreview(section = RuntimePage.History, empty = true)

@PreviewTest
@Preview(name = "运行中心 内屏推理统计", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun runtimeInferenceEmpty() = RuntimePreview(inner = true, section = RuntimePage.Inference, empty = true)

@PreviewTest
@Preview(name = "运行中心 无推理记录 英文窄屏", widthDp = 320, heightDp = 760, locale = "en", fontScale = 1.3f)
@Composable
fun runtimeEmptyHome() = RuntimePreview(empty = true)

@PreviewTest
@Preview(name = "运行中心 通知历史含未读", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun runtimeNoticesHistory() = RuntimePreview(section = RuntimePage.History)

@PreviewTest
@Preview(name = "运行中心 已结束的云端调用", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun runtimeInferenceHistory() = RuntimePreview(section = RuntimePage.Inference, historyOnly = true)

@PreviewTest
@Preview(name = "运行中心 双路并发统计", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun runtimeInferenceConcurrent() = RuntimePreview(inner = true, section = RuntimePage.Inference)
