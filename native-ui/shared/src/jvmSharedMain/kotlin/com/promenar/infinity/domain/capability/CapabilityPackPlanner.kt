package com.promenar.infinity.domain.capability

/**
 * 只做规划与状态推演。trusted 由调用方通过独立信任链验证完整清单后提供，
 * 不从目录自身推断可信性。参数均为同一执行环境下不可变的快照。
 */
class CapabilityPackPlanner(catalog: List<PackManifest>, trusted: Set<PackManifest>) {
    private val entries = catalog.groupBy { it.key }
    private val approved = trusted.toSet()
    private val digest = Regex("[0-9a-f]{64}")

    fun planGlobal(key: PackKey, state: PackState): PackPlan = planBinding(null, key, state)

    /** 仅供显式项目锁定。即使当前全局版本相同，也需单独确认锁定。 */
    fun plan(project: String, key: PackKey, state: PackState): PackPlan = planBinding(project, key, state)

    /**
     * 返回当前生效、可复检的绑定。无项目时传 null，项目锁定失效时不可绕过锁定。
     * 查询不授予使用权限，调用方仍须按当前智能体和任务复核权限并执行探针。
     */
    fun resolve(project: String?, rootId: String, state: PackState): PackPlan? {
        if (project?.isBlank() == true || rootId.isBlank()) return null
        val local = PackBinding(project, rootId)
        val binding = if (local in state.active) local else PackBinding(null, rootId)
        val key = state.active[binding]?.lastOrNull()?.key ?: return null
        if (key.id != rootId) return null
        val plan = planBinding(binding.project, key, state)
        if (plan.status != PackStatus.PROBE) return null
        return if (binding == local) plan else plan.copy(inheritedBy = project)
    }

    private fun planBinding(project: String?, key: PackKey, state: PackState): PackPlan {
        fun blocked(status: PackStatus, cause: PackKey) = PackPlan(project, key, status, blockedBy = cause)
        if (project?.isBlank() == true || state.environment.isBlank()) return blocked(PackStatus.CONFLICT, key)
        val binding = PackBinding(project, key.id)
        // 同根按项目覆盖。全局变更还须兼容所有继承该根的项目，项目变更仅核对本项目实际生效的根。
        val pinned = state.active.filterKeys { other ->
            when {
                other.rootId == key.id -> false
                other.project == project -> true
                project == null -> PackBinding(other.project, key.id) !in state.active
                other.project == null -> PackBinding(project, other.rootId) !in state.active
                else -> false
            }
        }.values.flatten()
        val versions = mutableMapOf<String, PackManifest>()
        val visiting = mutableSetOf<PackKey>()
        val ordered = mutableListOf<PackManifest>()
        val stack = ArrayDeque<Pair<PackKey, Boolean>>()
        stack.addLast(key to false)
        // 显式后序遍历，避免长依赖链耗尽调用栈。
        while (stack.isNotEmpty()) {
            val (next, exit) = stack.removeLast()
            if (exit) {
                visiting.remove(next)
                ordered.add(versions.getValue(next.id))
                continue
            }
            if (next in visiting) return blocked(PackStatus.CYCLE, next)
            val existing = versions[next.id]
            if (existing != null) {
                if (existing.key != next) return blocked(PackStatus.CONFLICT, next)
                continue
            }
            val candidates = entries[next] ?: return blocked(PackStatus.MISSING, next)
            val compatible = candidates.filter { state.platform.isNotBlank() && state.platform in it.platforms }
            if (compatible.isEmpty()) return blocked(PackStatus.INCOMPATIBLE, next)
            val pack = compatible.singleOrNull() ?: return blocked(PackStatus.CONFLICT, next)
            if (pack !in approved || next.id.isBlank() || next.version.isBlank() ||
                pack.source.isBlank() || !digest.matches(pack.sha256) ||
                pack.downloadBytes <= 0 || pack.installBytes <= 0 ||
                state.installed.any { it.key == next && it != pack }
            ) return blocked(PackStatus.UNTRUSTED, next)
            if (pinned.any { it.key.id == next.id && it != pack }) return blocked(PackStatus.CONFLICT, next)
            versions[next.id] = pack
            visiting.add(next)
            stack.addLast(next to true)
            for (dependency in pack.dependencies.asReversed()) stack.addLast(dependency to false)
        }

        val missing = ordered.filterNot { it in state.installed }
        val downloads = missing.filterNot { it.sha256 in state.cached }.distinctBy { it.sha256 }
        val prior = state.active[binding]
        // 下载保留在共享缓存内，安装峰值需同时容纳压缩包与独立展开目录。
        val download: Long
        val install: Long
        val required: Long
        try {
            download = downloads.fold(0L) { total, pack -> Math.addExact(total, pack.downloadBytes) }
            install = missing.fold(0L) { total, pack -> Math.addExact(total, pack.installBytes) }
            required = Math.addExact(download, install)
        } catch (_: ArithmeticException) {
            return blocked(PackStatus.NO_SPACE, key)
        }
        val status = when {
            !state.online && download > 0 -> PackStatus.OFFLINE
            required > state.freeBytes -> PackStatus.NO_SPACE
            missing.isNotEmpty() -> PackStatus.INSTALL
            prior != ordered -> PackStatus.ACTIVATE
            else -> PackStatus.PROBE
        }
        return PackPlan(
            project, key, status, ordered, download, install, required,
            prior = prior, platform = state.platform, environment = state.environment,
        )
    }

    /** 仅在用户确认后提交。调用方在目标范围及执行环境中逐包实测，失败不得发布新绑定。 */
    fun probe(plan: PackPlan, state: PackState, verify: (PackManifest) -> Boolean): PackTransition {
        fun unchanged(status: PackStatus) = PackTransition(status, state)
        when (plan.status) {
            PackStatus.INSTALL, PackStatus.ACTIVATE, PackStatus.PROBE -> Unit
            PackStatus.AVAILABLE -> return unchanged(PackStatus.CONFLICT)
            else -> return unchanged(plan.status)
        }
        // 查询后新增了项目锁定时，旧全局版本不再适用于该项目。
        if (plan.inheritedBy != null && PackBinding(plan.inheritedBy, plan.key.id) in state.active) {
            return unchanged(PackStatus.CONFLICT)
        }
        val current = planBinding(plan.project, plan.key, state)
        if (current.status != PackStatus.ACTIVATE && current.status != PackStatus.PROBE) {
            return unchanged(current.status)
        }
        if (plan.ordered != current.ordered || current.prior != plan.prior ||
            current.environment != plan.environment || current.platform != plan.platform
        ) return unchanged(PackStatus.CONFLICT)
        if (!current.ordered.all(verify)) return unchanged(PackStatus.PROBE_FAILED)
        if (current.status == PackStatus.PROBE) return unchanged(PackStatus.AVAILABLE)
        val binding = PackBinding(current.project, current.key.id)
        val previous = current.prior?.let { state.previous + (binding to it) } ?: state.previous
        return PackTransition(
            PackStatus.AVAILABLE,
            state.copy(active = state.active + (binding to current.ordered), previous = previous),
        )
    }

    fun rollbackGlobal(
        rootId: String,
        state: PackState,
        verify: (PackManifest) -> Boolean,
    ): PackTransition = rollbackBinding(PackBinding(null, rootId), state, verify)

    fun rollback(
        project: String,
        rootId: String,
        state: PackState,
        verify: (PackManifest) -> Boolean,
    ): PackTransition = rollbackBinding(PackBinding(project, rootId), state, verify)

    private fun rollbackBinding(
        binding: PackBinding,
        state: PackState,
        verify: (PackManifest) -> Boolean,
    ): PackTransition {
        val previous = state.previous[binding]
        val root = previous?.lastOrNull() ?: return PackTransition(PackStatus.MISSING, state)
        if (root.key.id != binding.rootId || !state.installed.containsAll(previous)) {
            return PackTransition(PackStatus.MISSING, state)
        }
        val target = planBinding(binding.project, root.key, state)
        if (target.ordered != previous) {
            return PackTransition(if (target.ordered.isEmpty()) target.status else PackStatus.CONFLICT, state)
        }
        return probe(target, state, verify)
    }

    fun usage(pack: PackManifest, state: PackState): PackUsage {
        fun scopes(bindings: Map<PackBinding, List<PackManifest>>) =
            bindings.filterValues { pack in it }.keys.map { it.project }.toSet()
        val active = scopes(state.active)
        val previous = scopes(state.previous)
        return PackUsage(
            active.filterNotNull().toSet(), previous.filterNotNull().toSet(),
            state.running.filterValues { pack in it }.keys,
            globallyActive = null in active, globalRollback = null in previous,
        )
    }

    /**
     * 返回待原子提交的快照。调度器须比对原快照并仅在提交成功后启动一次，
     * 任务取消、权限失效或执行结果不确定时应先撤销等待记录。
     */
    fun resume(task: PackTask, state: PackState, verify: (PackManifest) -> Boolean): PackState? {
        if (!task.beforeFirstEffect || task.id.isBlank() || task.authorization.isBlank() ||
            task.inputRevision.isBlank() || task.environment != state.environment ||
            task.id in state.running || state.waiting[task.id] != task
        ) return null
        val current = resolve(task.project, task.key.id, state) ?: return null
        if (current.key != task.key || !current.ordered.all(verify)) return null
        return state.copy(
            waiting = state.waiting - task.id,
            running = state.running + (task.id to current.ordered),
        )
    }
}
