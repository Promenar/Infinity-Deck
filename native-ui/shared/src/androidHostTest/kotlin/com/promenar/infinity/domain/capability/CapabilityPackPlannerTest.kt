package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CapabilityPackPlannerTest {
    private val platform = "android-arm64"
    private val initial = PackState(platform, freeBytes = 1000, online = true)
    private val runtime = PackManifest(
        PackKey("python", "3.12"), PackKind.RUNTIME, "受信源", "a".repeat(64), 10, 40, setOf(platform),
    )
    private val native = runtime.copy(
        key = PackKey("image", "1"), kind = PackKind.NATIVE_EXTENSION,
        sha256 = "b".repeat(64), dependencies = listOf(runtime.key),
    )
    private val wheel = runtime.copy(
        key = PackKey("report", "1"), kind = PackKind.PURE_PYTHON,
        sha256 = "c".repeat(64), dependencies = listOf(runtime.key, native.key),
    )
    private val upgrade = runtime.copy(key = PackKey("python", "3.13"), sha256 = "d".repeat(64))
    private val catalog = listOf(runtime, native, wheel, upgrade)
    private val planner = CapabilityPackPlanner(catalog, trusted = catalog.toSet())
    private val installed = initial.copy(installed = catalog.toSet())

    @Test fun `按依赖顺序去重并计算本次新增下载及安装空间`() {
        val state = initial.copy(cached = setOf(native.sha256))
        val plan = planner.plan("A", wheel.key, state)
        assertThat(plan.status).isEqualTo(PackStatus.INSTALL)
        assertThat(plan.ordered).containsExactly(runtime, native, wheel).inOrder()
        assertThat(plan.downloadBytes).isEqualTo(20L)
        assertThat(plan.installBytes).isEqualTo(120L)
        assertThat(plan.requiredBytes).isEqualTo(140L)
        assertThat(planner.plan("A", wheel.key, state.copy(freeBytes = 139)).status).isEqualTo(PackStatus.NO_SPACE)
        assertThat(planner.plan("A", wheel.key, state.copy(freeBytes = 140)).status).isEqualTo(PackStatus.INSTALL)
        assertThat(planner.plan("A", wheel.key, state.copy(online = false)).status).isEqualTo(PackStatus.OFFLINE)
        val offline = state.copy(online = false, cached = catalog.map { it.sha256 }.toSet())
        assertThat(planner.plan("A", wheel.key, offline).downloadBytes).isEqualTo(0L)
        assertThat(planner.plan("A", wheel.key, offline).status).isEqualTo(PackStatus.INSTALL)
    }

    @Test fun `未受信清单与平台不兼容即使有缓存或已安装也拒绝`() {
        for (bad in listOf(runtime.copy(source = "未知"), runtime.copy(installBytes = 1), runtime.copy(dependencies = listOf(wheel.key)))) {
            val changed = CapabilityPackPlanner(listOf(bad, native), catalog.toSet())
            assertThat(changed.plan("A", native.key, installed).status).isEqualTo(PackStatus.UNTRUSTED)
        }
        assertThat(planner.plan("A", wheel.key, installed.copy(platform = "mac-arm64")).status)
            .isEqualTo(PackStatus.INCOMPATIBLE)
        val corrupt = initial.copy(installed = setOf(runtime.copy(sha256 = "f".repeat(64))))
        assertThat(planner.plan("A", runtime.key, corrupt).status).isEqualTo(PackStatus.UNTRUSTED)
    }

    @Test fun `缺失环路版本分歧和超大空间请求均不能形成有效计划`() {
        fun resolve(vararg entries: PackManifest) =
            CapabilityPackPlanner(entries.toList(), entries.toSet()).plan("A", native.key, initial)
        assertThat(resolve(native).status).isEqualTo(PackStatus.MISSING)
        assertThat(resolve(native, runtime.copy(dependencies = listOf(native.key))).status).isEqualTo(PackStatus.CYCLE)
        val competing = native.copy(dependencies = listOf(runtime.key, upgrade.key))
        assertThat(resolve(competing, runtime, upgrade).status).isEqualTo(PackStatus.CONFLICT)
        assertThat(resolve(native, runtime, runtime.copy(installBytes = 1)).status).isEqualTo(PackStatus.CONFLICT)
        assertThat(resolve(native, runtime.copy(installBytes = Long.MAX_VALUE)).status).isEqualTo(PackStatus.NO_SPACE)
    }

    @Test fun `安装中断和探针失败均不发布项目绑定且必须重新检测`() {
        val plan = planner.plan("A", wheel.key, initial)
        val interrupted = initial.copy(installed = setOf(runtime))
        assertThat(planner.probe(plan, interrupted) { error("未完整安装") }.state).isEqualTo(interrupted)
        assertThat(planner.probe(plan, installed) { it != native }.status).isEqualTo(PackStatus.PROBE_FAILED)
        assertThat(planner.probe(plan, installed) { false }.state).isEqualTo(installed)
        val calls = mutableListOf<PackManifest>()
        val active = planner.probe(plan, installed) { calls.add(it) }
        assertThat(calls).containsExactly(runtime, native, wheel).inOrder()
        assertThat(active.status).isEqualTo(PackStatus.AVAILABLE)
        val check = planner.plan("A", wheel.key, active.state)
        assertThat(check.status).isEqualTo(PackStatus.PROBE)
        assertThat(planner.probe(check, active.state) { false }.status).isEqualTo(PackStatus.PROBE_FAILED)
        assertThat(planner.plan("B", wheel.key, active.state).status).isEqualTo(PackStatus.ACTIVATE)
        assertThat(planner.plan("A", upgrade.key, active.state).status).isEqualTo(PackStatus.CONFLICT)
    }

    @Test fun `过期计划和外部标记均不能产生可用结果`() {
        val original = planner.plan("A", runtime.key, installed)
        val forged = original.copy(status = PackStatus.AVAILABLE)
        val switched = installed.copy(environment = "linux")
        val changed = planner.probe(planner.plan("A", upgrade.key, installed), installed) { true }.state
        for ((plan, state) in listOf(forged to installed, original to switched, original to changed)) {
            val result = planner.probe(plan, state) { error("无效计划不得执行探针") }
            assertThat(result.status).isEqualTo(PackStatus.CONFLICT)
            assertThat(result.state).isEqualTo(state)
        }
    }

    @Test fun `升级与回退保留其他项目和任务的原始版本`() {
        val old = planner.probe(planner.plan("A", runtime.key, installed), installed) { true }.state
        val shared = planner.probe(planner.plan("B", runtime.key, old), old) { true }.state
        val busy = shared.copy(running = mapOf("t" to listOf(runtime)))
        val update = planner.plan("A", upgrade.key, busy)
        assertThat(planner.probe(update, busy) { false }.state).isEqualTo(busy)
        val switched = planner.probe(update, busy) { true }.state
        val usage = planner.usage(runtime, switched)
        assertThat(usage.projects).containsExactly("B")
        assertThat(usage.rollbackProjects).containsExactly("A")
        assertThat(usage.tasks).containsExactly("t")
        assertThat(usage.removable).isFalse()
        assertThat(planner.rollback("A", "python", switched) { false }.state).isEqualTo(switched)
        val reverted = planner.rollback("A", "python", switched) { true }.state
        assertThat(planner.usage(runtime, reverted).projects).containsExactly("A", "B")
        assertThat(planner.usage(upgrade, reverted).projects).isEmpty()
        assertThat(planner.usage(wheel, reverted).removable).isTrue()
    }

    @Test fun `仅允许原任务在未执行未扩权且复检通过后领取一次恢复机会`() {
        val task = PackTask("t", "A", runtime.key, "builtin", "workspace-1", "input-1", beforeFirstEffect = true)
        val waiting = installed.copy(waiting = mapOf(task.id to task))
        assertThat(planner.resume(task, waiting) { true }).isNull()
        val state = planner.probe(planner.plan("A", runtime.key, waiting), waiting) { true }.state
        for (changed in listOf(
            task.copy(environment = "linux"), task.copy(authorization = "full"), task.copy(inputRevision = "input-2"),
            task.copy(project = "B"), task.copy(key = upgrade.key),
        )) {
            assertThat(planner.resume(changed, state) { true }).isNull()
        }
        assertThat(planner.resume(task, state) { false }).isNull()
        val started = task.copy(beforeFirstEffect = false)
        assertThat(planner.resume(started, state.copy(waiting = mapOf(task.id to started))) { true }).isNull()
        val resumed = checkNotNull(planner.resume(task, state) { true })
        assertThat(planner.usage(runtime, resumed).tasks).containsExactly(task.id)
        assertThat(planner.resume(task, resumed) { true }).isNull()
    }
}
