package com.promenar.infinity.ui.screensaver

import androidx.compose.runtime.compositionLocalOf
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.ui.theme.DesktopScreensaverDisplayScope
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
import com.promenar.infinity.ui.theme.OledScreensaverTrigger
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 充电电源类型（由 Android BatteryManager 映射，零额外权限）。 */
enum class ChargingSource {
    NONE,
    WIRED,
    WIRELESS,
}

/** 屏保内待用户确认项的轻量脱敏摘要。 */
data class ScreensaverPendingApprovalItem(
    val sourceName: String,
    val summary: String,
)

/** 屏保底部状态区模型：空闲态彻底隐藏，保持纯黑留白。 */
sealed interface OledScreensaverStatus {
    data object Idle : OledScreensaverStatus

    data class Running(
        val agentName: String,
        val round: Int = 0,
        val completedSteps: Int = 0,
        val totalSteps: Int = 0,
        val currentStepTitle: String? = null,
        val progress: Float? = null,
        val phase: GenerationPhase? = null,
        val extraRunningCount: Int = 0,
    ) : OledScreensaverStatus

    data class PendingApproval(
        val sourceName: String,
        val detail: String,
        val pendingCount: Int = 1,
    ) : OledScreensaverStatus
}

/** 进程级触摸锁活跃计数：只要任一会话或剧场开启触摸锁，待机屏保自动让位。 */
internal object ActiveTouchLockTracker {
    private val _activeCount = MutableStateFlow(0)
    val activeCount: StateFlow<Int> = _activeCount.asStateFlow()

    fun enter() {
        _activeCount.update { it + 1 }
    }

    fun exit() {
        _activeCount.update { (it - 1).coerceAtLeast(0) }
    }
}

/** 设置页「立即预览 / 立即护屏」触发器，由 Android 或桌面端宿主注入。 */
val LocalOledScreensaverPreviewLauncher = compositionLocalOf<(() -> Unit)?> { null }

/** 桌面端原生桥识别护屏主动画窗口的专用标题（与主窗口 chrome 隔离）。 */
const val DESKTOP_SCREENSAVER_WINDOW_TITLE = "Infinity Deck Screensaver"

/** macOS 物理/逻辑显示器拓扑描述（坐标与尺寸为 AppKit 全局逻辑点）。 */
data class DesktopDisplayInfo(
    val index: Int,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val isMain: Boolean,
    val isBuiltIn: Boolean,
)

/** 桌面多屏护屏分配方案：一块主动画屏 + 其余纯黑熄灭副屏索引。 */
data class DesktopScreensaverTargetPlan(
    val primaryDisplay: DesktopDisplayInfo,
    val blackoutDisplayIndices: List<Int>,
)

/** 解析原生桥返回的多屏描述行：`index,x,y,width,height,isMain(0/1),isBuiltIn(0/1)`。 */
fun parseMacDisplaysSpec(raw: String): List<DesktopDisplayInfo> =
    raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { line ->
            val parts = line.split(',')
            if (parts.size != 7) return@mapNotNull null
            val index = parts[0].toIntOrNull() ?: return@mapNotNull null
            val x = parts[1].toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null
            val y = parts[2].toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null
            val w = parts[3].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
            val h = parts[4].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
            DesktopDisplayInfo(
                index = index,
                x = x,
                y = y,
                width = w,
                height = h,
                isMain = parts[5] == "1",
                isBuiltIn = parts[6] == "1",
            )
        }
        .toList()

/**
 * 按用户选择的保护范围生成桌面端多屏护屏目标：
 * - [DesktopScreensaverDisplayScope.ALL_DISPLAYS]：主屏呈现星尘时钟与品牌动画，其余全部屏幕纯黑熄灭；
 * - [DesktopScreensaverDisplayScope.PRIMARY_ONLY]：仅覆盖主屏，不熄灭副屏；
 * - [DesktopScreensaverDisplayScope.EXTERNAL_ONLY]：仅保护外接屏幕（外接主屏优先，否则选面积最大的外接屏）；
 *   若当前未连接外接屏，自动触发返回 null 跳过，手动立即护屏可通过 [fallbackToPrimaryWhenNoExternal] 兜底保护主屏。
 */
fun resolveDesktopScreensaverTargets(
    displays: List<DesktopDisplayInfo>,
    scope: DesktopScreensaverDisplayScope,
    fallbackToPrimaryWhenNoExternal: Boolean = false,
): DesktopScreensaverTargetPlan? {
    if (displays.isEmpty()) return null
    val mainDisplay = displays.firstOrNull { it.isMain } ?: displays.first()
    return when (scope) {
        DesktopScreensaverDisplayScope.ALL_DISPLAYS -> DesktopScreensaverTargetPlan(
            primaryDisplay = mainDisplay,
            blackoutDisplayIndices = displays.filter { it.index != mainDisplay.index }.map { it.index },
        )
        DesktopScreensaverDisplayScope.PRIMARY_ONLY -> DesktopScreensaverTargetPlan(
            primaryDisplay = mainDisplay,
            blackoutDisplayIndices = emptyList(),
        )
        DesktopScreensaverDisplayScope.EXTERNAL_ONLY -> {
            val externals = displays.filter { !it.isBuiltIn }
            if (externals.isEmpty()) {
                if (!fallbackToPrimaryWhenNoExternal) return null
                DesktopScreensaverTargetPlan(
                    primaryDisplay = mainDisplay,
                    blackoutDisplayIndices = emptyList(),
                )
            } else {
                val primary = externals.firstOrNull { it.isMain }
                    ?: externals.maxBy { it.width * it.height }
                DesktopScreensaverTargetPlan(
                    primaryDisplay = primary,
                    blackoutDisplayIndices = externals.filter { it.index != primary.index }.map { it.index },
                )
            }
        }
    }
}

/** 桌面端自动触发判定：基于系统级无权限 HID 空闲秒数，不受第三方应用禁止息屏断言阻断。 */
fun shouldAutoTriggerDesktopScreensaver(
    prefs: OledScreensaverPreferences,
    systemIdleSeconds: Double,
    hasTargetDisplays: Boolean,
): Boolean {
    if (!prefs.enabled || !hasTargetDisplays) return false
    if (!systemIdleSeconds.isFinite() || systemIdleSeconds < 0.0) return false
    return systemIdleSeconds >= prefs.normalizedIdleTimeoutMinutes * 60.0
}

/** 桌面端鼠标防微震唤醒判定：默认位移达到 24pt 才唤醒，防止桌面微振误退护屏。 */
fun exceedsMouseWakeThreshold(
    startX: Double,
    startY: Double,
    currentX: Double,
    currentY: Double,
    thresholdPt: Double = 24.0,
): Boolean = hypot(currentX - startX, currentY - startY) >= thresholdPt

fun OledScreensaverTrigger.isSatisfiedBy(source: ChargingSource): Boolean = when (this) {
    OledScreensaverTrigger.CHARGING -> source == ChargingSource.WIRED || source == ChargingSource.WIRELESS
    OledScreensaverTrigger.WIRELESS_CHARGING -> source == ChargingSource.WIRELESS
    OledScreensaverTrigger.ALWAYS -> true
}

/** 仅在启用待机屏保且满足充电条件与前台条件时（或处于手动预览态）保持屏幕常亮，避免无故耗电。 */
fun shouldKeepScreenOnForScreensaver(
    prefs: OledScreensaverPreferences,
    charging: ChargingSource,
    appInForeground: Boolean,
    activePreview: Boolean,
): Boolean {
    if (!appInForeground) return false
    if (activePreview) return true
    return prefs.enabled && prefs.trigger.isSatisfiedBy(charging)
}

/** 满足启用、充电条件、前台、无触摸锁且连续无操作到达阈值时自动进入屏保。 */
fun shouldAutoTriggerScreensaver(
    prefs: OledScreensaverPreferences,
    charging: ChargingSource,
    appInForeground: Boolean,
    touchLockActive: Boolean,
    idleElapsedMs: Long,
): Boolean {
    if (!prefs.enabled || !appInForeground || touchLockActive) return false
    if (!prefs.trigger.isSatisfiedBy(charging)) return false
    val thresholdMs = prefs.normalizedIdleTimeoutMinutes * 60_000L
    return idleElapsedMs >= thresholdMs
}

/**
 * 自动触发的屏保在离开前台、触摸锁介入、功能关闭或停止充电（不满足触发条件）时立即退出；
 * 手动预览不受未充电影响，但离开前台或触摸锁介入时仍立即退出。
 */
fun shouldAutoDismissScreensaver(
    active: Boolean,
    manualPreview: Boolean,
    prefs: OledScreensaverPreferences,
    charging: ChargingSource,
    appInForeground: Boolean,
    touchLockActive: Boolean,
): Boolean {
    if (!active) return false
    if (!appInForeground || touchLockActive) return true
    if (manualPreview) return false
    if (!prefs.enabled) return true
    return !prefs.trigger.isSatisfiedBy(charging)
}

/** 窗口亮度覆写（0..1）；跟随系统时返回 null，恢复系统默认亮度策略。 */
fun OledScreensaverBrightness.toWindowBrightness(): Float? = when (this) {
    OledScreensaverBrightness.ULTRA_DIM -> 0.03f
    OledScreensaverBrightness.DIM -> 0.12f
    OledScreensaverBrightness.SYSTEM -> null
}

/** 画面整体不透明度：配合窗口亮度确保 OLED 柔和低亮、不刺眼。 */
fun OledScreensaverBrightness.contentAlpha(): Float = when (this) {
    OledScreensaverBrightness.ULTRA_DIM -> 0.76f
    OledScreensaverBrightness.DIM -> 0.92f
    OledScreensaverBrightness.SYSTEM -> 0.96f
}

/**
 * OLED 防烧屏缓慢利萨茹像素漂移（dp）：横向周期约 64 秒、纵向采用无理数频率比（~89 秒），
 * 画面在极小范围内柔和游走而不重复单一轨迹，消除静止像素驻留。
 */
fun oledBurnInDriftOffsetDp(
    elapsedSeconds: Float,
    maxRadiusX: Float = 10f,
    maxRadiusY: Float = 14f,
): Pair<Float, Float> {
    val omegaX = (2.0 * PI / 64.0).toFloat()
    val omegaY = (2.0 * PI / 89.3).toFloat()
    return (sin(elapsedSeconds * omegaX) * maxRadiusX) to (sin(elapsedSeconds * omegaY) * maxRadiusY)
}

private val ActiveGenerationPhases = setOf(
    GenerationPhase.QUEUED,
    GenerationPhase.PREPARING,
    GenerationPhase.BUILDING_CONTEXT,
    GenerationPhase.CONNECTING,
    GenerationPhase.THINKING,
    GenerationPhase.STREAMING,
    GenerationPhase.EXECUTING_TOOLS,
    GenerationPhase.POST_PROCESSING,
)

private val WaitingConfirmationPhases = setOf(
    GenerationPhase.WAITING_APPROVAL,
    GenerationPhase.WAITING_INPUT,
)

/**
 * 将全局运行中的会话、子代理、剧场与待确认项归一为屏保底部状态。
 * 优先级：待确认项 > 活跃智能体生成 > 剧场演绎 > 后台子代理 > 空闲隐藏。
 */
fun resolveOledScreensaverStatus(
    generations: Map<String, GenerationTaskSnapshot>,
    activeSubagentCount: Int,
    pendingApprovals: List<ScreensaverPendingApprovalItem>,
    theaterActiveTitle: String?,
    theaterSpeakerName: String?,
    sessionName: (String) -> String,
    taskStepsBySession: (String) -> List<TaskStep>,
): OledScreensaverStatus {
    // 1. 显式待审批/提问/保密输入优先（柔和琥珀提示）
    if (pendingApprovals.isNotEmpty()) {
        val primary = pendingApprovals.first()
        return OledScreensaverStatus.PendingApproval(
            sourceName = primary.sourceName,
            detail = primary.summary,
            pendingCount = pendingApprovals.size,
        )
    }

    // 2. 会话快照中处于等待批准/等待输入态
    val waitingSnapshot = generations.values
        .filter { it.phase in WaitingConfirmationPhases }
        .maxByOrNull { it.startedAt }
    if (waitingSnapshot != null) {
        return OledScreensaverStatus.PendingApproval(
            sourceName = sessionName(waitingSnapshot.sessionId),
            detail = "",
            pendingCount = generations.values.count { it.phase in WaitingConfirmationPhases },
        )
    }

    // 3. 活跃智能体生成会话
    val runningSnapshots = generations.values
        .filter { it.phase in ActiveGenerationPhases }
        .sortedByDescending { it.startedAt }
    val primaryGen = runningSnapshots.firstOrNull()
    if (primaryGen != null) {
        val steps = taskStepsBySession(primaryGen.sessionId)
        val (completed, total) = countLeafTaskSteps(steps)
        val activeStepTitle = findCurrentTaskStepTitle(steps)
        val progress = if (total > 0) (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
        val extras = (runningSnapshots.size - 1).coerceAtLeast(0) + activeSubagentCount
        return OledScreensaverStatus.Running(
            agentName = sessionName(primaryGen.sessionId),
            round = primaryGen.progress.rounds,
            completedSteps = completed,
            totalSteps = total,
            currentStepTitle = activeStepTitle,
            progress = progress,
            phase = primaryGen.phase,
            extraRunningCount = extras,
        )
    }

    // 4. 活跃剧场演绎
    if (!theaterActiveTitle.isNullOrBlank()) {
        return OledScreensaverStatus.Running(
            agentName = theaterActiveTitle,
            currentStepTitle = theaterSpeakerName?.takeIf(String::isNotBlank),
            extraRunningCount = activeSubagentCount,
        )
    }

    // 5. 仅后台子代理仍在执行
    if (activeSubagentCount > 0) {
        return OledScreensaverStatus.Running(
            agentName = "",
            extraRunningCount = activeSubagentCount,
        )
    }

    return OledScreensaverStatus.Idle
}

private fun countLeafTaskSteps(steps: List<TaskStep>): Pair<Int, Int> {
    var done = 0
    var total = 0
    fun visit(list: List<TaskStep>) {
        for (step in list) {
            if (step.children.isEmpty()) {
                total++
                if (step.status.equals("completed", ignoreCase = true) || step.status.equals("done", ignoreCase = true)) {
                    done++
                }
            } else {
                visit(step.children)
            }
        }
    }
    visit(steps)
    return done to total
}

private fun findCurrentTaskStepTitle(steps: List<TaskStep>): String? {
    fun findByStatus(list: List<TaskStep>, target: String): String? {
        for (step in list) {
            if (step.children.isEmpty()) {
                if (step.status.equals(target, ignoreCase = true) && step.title.isNotBlank()) return step.title
            } else {
                findByStatus(step.children, target)?.let { return it }
            }
        }
        return null
    }
    return findByStatus(steps, "in_progress")
        ?: findByStatus(steps, "running")
        ?: findByStatus(steps, "pending")
}
