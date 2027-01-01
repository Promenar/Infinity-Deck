package com.promenar.infinity.domain.capability

/**
 * 只做规划与状态推演。trusted 由调用方通过独立信任链验证完整清单后提供，
 * 不从目录自身推断可信性。参数均为同一执行环境下不可变的快照。
 */
class CapabilityPackPlanner(catalog: List<PackManifest>, trusted: Set<PackManifest>) {
    private val entries = catalog.groupBy { it.key }
    private val approved = trusted.toSet()
    private val digest = Regex("[0-9a-f]{64}")

    fun plan(project: String, key: PackKey, state: PackState): PackPlan {
        fun blocked(status: PackStatus, cause: PackKey) = PackPlan(project, key, status, blockedBy = cause)
        if (project.isBlank() || state.environment.isBlank()) return blocked(PackStatus.CONFLICT, key)
        val binding = PackBinding(project, key.id)
        val pinned = state.active.filterKeys { it.project == project && it != binding }.values.flatten()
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

    /** 仅在用户确认后提交。调用方在目标项目及执行环境中逐包实测，失败不得发布新绑定。 */
    fun probe(plan: PackPlan, state: PackState, verify: (PackManifest) -> Boolean): PackTransition {
        fun unchanged(status: PackStatus) = PackTransition(status, state)
        when (plan.status) {
            PackStatus.INSTALL, PackStatus.ACTIVATE, PackStatus.PROBE -> Unit
            PackStatus.AVAILABLE -> return unchanged(PackStatus.CONFLICT)
            else -> return unchanged(plan.status)
        }
        val current = this.plan(plan.project, plan.key, state)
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

    fun rollback(
        project: String,
        rootId: String,
        state: PackState,
        verify: (PackManifest) -> Boolean,
    ): PackTransition {
        val binding = PackBinding(project, rootId)
        val previous = state.previous[binding]
        val root = previous?.lastOrNull() ?: return PackTransition(PackStatus.MISSING, state)
        if (root.key.id != rootId || !state.installed.containsAll(previous)) {
            return PackTransition(PackStatus.MISSING, state)
        }
        val target = plan(project, root.key, state)
        if (target.ordered != previous) {
            return PackTransition(if (target.ordered.isEmpty()) target.status else PackStatus.CONFLICT, state)
        }
        return probe(target, state, verify)
    }

    fun usage(pack: PackManifest, state: PackState): PackUsage {
        fun projects(bindings: Map<PackBinding, List<PackManifest>>) =
            bindings.filterValues { pack in it }.keys.map { it.project }.toSet()
        return PackUsage(
            projects(state.active), projects(state.previous),
            state.running.filterValues { pack in it }.keys,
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
        val current = plan(task.project, task.key, state)
        if (current.status != PackStatus.PROBE || !current.ordered.all(verify)) return null
        return state.copy(
            waiting = state.waiting - task.id,
            running = state.running + (task.id to current.ordered),
        )
    }
}
