package com.promenar.infinity.ui.screensaver

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationProgress
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
import com.promenar.infinity.ui.theme.OledScreensaverTrigger
import org.junit.Test
import kotlin.math.abs

class OledScreensaverStateTest {

    @Test
    fun `充电条件判定严格区分未充电、有线充电与无线充电`() {
        assertThat(OledScreensaverTrigger.CHARGING.isSatisfiedBy(ChargingSource.NONE)).isFalse()
        assertThat(OledScreensaverTrigger.CHARGING.isSatisfiedBy(ChargingSource.WIRED)).isTrue()
        assertThat(OledScreensaverTrigger.CHARGING.isSatisfiedBy(ChargingSource.WIRELESS)).isTrue()

        assertThat(OledScreensaverTrigger.WIRELESS_CHARGING.isSatisfiedBy(ChargingSource.NONE)).isFalse()
        assertThat(OledScreensaverTrigger.WIRELESS_CHARGING.isSatisfiedBy(ChargingSource.WIRED)).isFalse()
        assertThat(OledScreensaverTrigger.WIRELESS_CHARGING.isSatisfiedBy(ChargingSource.WIRELESS)).isTrue()

        assertThat(OledScreensaverTrigger.ALWAYS.isSatisfiedBy(ChargingSource.NONE)).isTrue()
        assertThat(OledScreensaverTrigger.ALWAYS.isSatisfiedBy(ChargingSource.WIRED)).isTrue()
        assertThat(OledScreensaverTrigger.ALWAYS.isSatisfiedBy(ChargingSource.WIRELESS)).isTrue()
    }

    @Test
    fun `仅开启屏保且满足充电条件与前台条件时保持屏幕常亮，手动预览亦常亮`() {
        val disabled = OledScreensaverPreferences(enabled = false)
        assertThat(shouldKeepScreenOnForScreensaver(disabled, ChargingSource.WIRELESS, appInForeground = true, activePreview = false)).isFalse()
        assertThat(shouldKeepScreenOnForScreensaver(disabled, ChargingSource.NONE, appInForeground = true, activePreview = true)).isTrue()

        val wirelessOnly = OledScreensaverPreferences(enabled = true, trigger = OledScreensaverTrigger.WIRELESS_CHARGING)
        assertThat(shouldKeepScreenOnForScreensaver(wirelessOnly, ChargingSource.WIRED, appInForeground = true, activePreview = false)).isFalse()
        assertThat(shouldKeepScreenOnForScreensaver(wirelessOnly, ChargingSource.WIRELESS, appInForeground = true, activePreview = false)).isTrue()
        assertThat(shouldKeepScreenOnForScreensaver(wirelessOnly, ChargingSource.WIRELESS, appInForeground = false, activePreview = false)).isFalse()
    }

    @Test
    fun `自动触发遵守无操作等待阈值、充电条件与触摸锁优先规则`() {
        val prefs = OledScreensaverPreferences(
            enabled = true,
            trigger = OledScreensaverTrigger.CHARGING,
            idleTimeoutMinutes = 3,
        )
        val threeMinMs = 3 * 60_000L

        assertThat(shouldAutoTriggerScreensaver(prefs, ChargingSource.WIRELESS, true, false, threeMinMs - 1)).isFalse()
        assertThat(shouldAutoTriggerScreensaver(prefs, ChargingSource.WIRELESS, true, false, threeMinMs)).isTrue()
        assertThat(shouldAutoTriggerScreensaver(prefs, ChargingSource.NONE, true, false, threeMinMs + 5_000)).isFalse()
        assertThat(shouldAutoTriggerScreensaver(prefs, ChargingSource.WIRELESS, false, false, threeMinMs + 5_000)).isFalse()
        assertThat(shouldAutoTriggerScreensaver(prefs, ChargingSource.WIRELESS, true, touchLockActive = true, threeMinMs + 5_000)).isFalse()
    }

    @Test
    fun `停止充电时自动触发的屏保立即退出，但手动预览不受断电影响`() {
        val prefs = OledScreensaverPreferences(enabled = true, trigger = OledScreensaverTrigger.WIRELESS_CHARGING)

        assertThat(
            shouldAutoDismissScreensaver(
                active = true,
                manualPreview = false,
                prefs = prefs,
                charging = ChargingSource.NONE,
                appInForeground = true,
                touchLockActive = false,
            ),
        ).isTrue()

        // 手动预览在未充电时也允许继续查看，直到触碰屏幕或退到后台
        assertThat(
            shouldAutoDismissScreensaver(
                active = true,
                manualPreview = true,
                prefs = prefs,
                charging = ChargingSource.NONE,
                appInForeground = true,
                touchLockActive = false,
            ),
        ).isFalse()

        // 无论自动还是预览，进入后台或开启触摸锁均应立即退出
        assertThat(
            shouldAutoDismissScreensaver(
                active = true,
                manualPreview = true,
                prefs = prefs,
                charging = ChargingSource.WIRELESS,
                appInForeground = false,
                touchLockActive = false,
            ),
        ).isTrue()
        assertThat(
            shouldAutoDismissScreensaver(
                active = true,
                manualPreview = true,
                prefs = prefs,
                charging = ChargingSource.WIRELESS,
                appInForeground = true,
                touchLockActive = true,
            ),
        ).isTrue()
    }

    @Test
    fun `运行态聚合器在无任务时返回空闲态，在有待审批时优先于普通运行态`() {
        val idle = resolveOledScreensaverStatus(
            generations = emptyMap(),
            activeSubagentCount = 0,
            pendingApprovals = emptyList(),
            theaterActiveTitle = null,
            theaterSpeakerName = null,
            sessionName = { it },
            taskStepsBySession = { emptyList() },
        )
        assertThat(idle).isEqualTo(OledScreensaverStatus.Idle)

        val runningSnapshot = GenerationTaskSnapshot(
            taskId = "t1",
            sessionId = "s1",
            assistantMessageId = "m1",
            phase = GenerationPhase.EXECUTING_TOOLS,
            generatedChars = 120,
            startedAt = 1_000L,
            progress = GenerationProgress(rounds = 4, calls = 9),
        )
        val steps = listOf(
            TaskStep(id = "1", title = "整理接口", status = "completed"),
            TaskStep(id = "2", title = "编写核心逻辑", status = "completed"),
            TaskStep(id = "3", title = "核对全量单元测试与截图基线", status = "in_progress"),
            TaskStep(id = "4", title = "真机验证", status = "pending"),
            TaskStep(id = "5", title = "提交推送", status = "pending"),
        )
        val running = resolveOledScreensaverStatus(
            generations = mapOf("s1" to runningSnapshot),
            activeSubagentCount = 0,
            pendingApprovals = emptyList(),
            theaterActiveTitle = null,
            theaterSpeakerName = null,
            sessionName = { "代码重构助手" },
            taskStepsBySession = { steps },
        )
        assertThat(running).isInstanceOf(OledScreensaverStatus.Running::class.java)
        val r = running as OledScreensaverStatus.Running
        assertThat(r.agentName).isEqualTo("代码重构助手")
        assertThat(r.round).isEqualTo(4)
        assertThat(r.completedSteps).isEqualTo(2)
        assertThat(r.totalSteps).isEqualTo(5)
        assertThat(r.currentStepTitle).isEqualTo("核对全量单元测试与截图基线")
        assertThat(r.progress).isWithin(0.001f).of(0.4f)

        val approval = resolveOledScreensaverStatus(
            generations = mapOf("s1" to runningSnapshot),
            activeSubagentCount = 1,
            pendingApprovals = listOf(
                ScreensaverPendingApprovalItem(
                    sourceName = "代码重构助手",
                    summary = "允许执行命令 git push",
                ),
            ),
            theaterActiveTitle = null,
            theaterSpeakerName = null,
            sessionName = { "代码重构助手" },
            taskStepsBySession = { steps },
        )
        assertThat(approval).isEqualTo(
            OledScreensaverStatus.PendingApproval(
                sourceName = "代码重构助手",
                detail = "允许执行命令 git push",
                pendingCount = 1,
            ),
        )
    }

    @Test
    fun `剧场演绎运行态与纯子代理运行态也可映射到运行概要`() {
        val theater = resolveOledScreensaverStatus(
            generations = emptyMap(),
            activeSubagentCount = 0,
            pendingApprovals = emptyList(),
            theaterActiveTitle = "帝国暗面 · 第七夜",
            theaterSpeakerName = "林砚",
            sessionName = { it },
            taskStepsBySession = { emptyList() },
        ) as OledScreensaverStatus.Running
        assertThat(theater.agentName).isEqualTo("帝国暗面 · 第七夜")
        assertThat(theater.currentStepTitle).isEqualTo("林砚")

        val subagent = resolveOledScreensaverStatus(
            generations = emptyMap(),
            activeSubagentCount = 2,
            pendingApprovals = emptyList(),
            theaterActiveTitle = null,
            theaterSpeakerName = null,
            sessionName = { it },
            taskStepsBySession = { emptyList() },
        ) as OledScreensaverStatus.Running
        assertThat(subagent.extraRunningCount).isEqualTo(2)
    }

    @Test
    fun `防烧屏利萨茹位移始终受限于安全边界且持续变化`() {
        val samples = (0..120 step 10).map { oledBurnInDriftOffsetDp(it.toFloat(), maxRadiusX = 10f, maxRadiusY = 14f) }
        samples.forEach { (dx, dy) ->
            assertThat(abs(dx)).isAtMost(10.001f)
            assertThat(abs(dy)).isAtMost(14.001f)
        }
        assertThat(samples.distinct().size).isGreaterThan(8)
    }

    @Test
    fun `亮度档位映射保持低亮有序且跟随系统返回空覆写`() {
        assertThat(OledScreensaverBrightness.ULTRA_DIM.toWindowBrightness()!!).isLessThan(
            OledScreensaverBrightness.DIM.toWindowBrightness()!!,
        )
        assertThat(OledScreensaverBrightness.SYSTEM.toWindowBrightness()).isNull()
        assertThat(OledScreensaverBrightness.ULTRA_DIM.contentAlpha()).isLessThan(
            OledScreensaverBrightness.DIM.contentAlpha(),
        )
    }
}
