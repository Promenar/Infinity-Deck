package com.promenar.infinity.ui.screensaver

import androidx.compose.runtime.compositionLocalOf
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
import com.promenar.infinity.ui.theme.OledScreensaverTrigger
import kotlin.math.PI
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

/** 设置页「立即预览」触发器，由 Android 宿主 Activity 注入。 */
val LocalOledScreensaverPreviewLauncher = compositionLocalOf<(() -> Unit)?> { null }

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
