package com.promenar.infinity.data.production

import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.domain.mediagen.*
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** 引用段逐段 UTF-8 百分号编码；对白后缀只用于镜头附属音频。 */
data class ProductionSourceRef(val productionId: String, val episodeId: String, val shotCode: String, val dialogueIndex: Int? = null) {
    fun encode(): String = "${projectPrefix(productionId)}episode:${encodePart(episodeId)}/shot:${encodePart(shotCode)}" +
        (dialogueIndex?.let { "/dialogue:$it" } ?: "")
    companion object {
        fun projectPrefix(productionId: String): String {
            require(productionId.isNotBlank()) { "项目 id 不能为空。" }
            return "production:${encodePart(productionId)}/"
        }
        fun projectIdFromPrefix(prefix: String): String? = runCatching {
            if (!prefix.startsWith("production:") || !prefix.endsWith("/")) return null
            val id = URLDecoder.decode(prefix.removePrefix("production:").removeSuffix("/"), "UTF-8")
            id.takeIf { it.isNotBlank() && projectPrefix(it) == prefix }
        }.getOrNull()
        private fun encodePart(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        fun parse(value: String): ProductionSourceRef? = runCatching {
            val match = Regex("^production:([^/]+)/episode:([^/]+)/shot:([^/]+)(?:/dialogue:([0-9]+))?$").matchEntire(value) ?: return null
            fun part(i: Int) = URLDecoder.decode(match.groupValues[i], "UTF-8").also { require(it.isNotBlank()) }
            ProductionSourceRef(part(1), part(2), part(3), match.groupValues[4].takeIf { it.isNotEmpty() }?.toInt()).also { require(it.encode() == value) }
        }.getOrNull()
    }
}

interface ShotGenerationStore {
    suspend fun load(sessionId: String): ProductionSnapshot?
    suspend fun production(id: String): Production?
    suspend fun recompile(sessionId: String, revision: Long, episodeId: String, shotCode: String, prompt: String)
    /** false 表示项目未绑定或镜头已移除；保留任务以便后续恢复。 */
    suspend fun register(task: MediaTask): Boolean
}

/** 所有快照修改复用仓库的互斥与事务，不另建写入事实源。 */
class RepositoryShotGenerationStore(
    private val repository: ProductionRepository,
    private val byId: suspend (String) -> Production?,
    private val activeSession: suspend (String) -> String?,
    private val probe: suspend (String, String) -> MediaSpec = { _, _ -> MediaSpec() },
) : ShotGenerationStore {
    override suspend fun load(sessionId: String) = repository.get(sessionId)
    override suspend fun production(id: String) = byId(id)
    override suspend fun recompile(sessionId: String, revision: Long, episodeId: String, shotCode: String, prompt: String) {
        repository.apply(sessionId, revision, ProductionUserAction.RecompilePrompt(episodeId, shotCode, prompt))
    }
    override suspend fun register(task: MediaTask): Boolean {
        val projectId = ProductionSourceRef.parse(task.request.sourceRef)?.productionId ?: ProductionAssetSourceRef.parse(task.request.sourceRef)?.productionId ?: return false
        val session = activeSession(projectId) ?: return false
        if (session != task.request.sessionId) return false
        // 已落入快照的已完成任务直接幂等放行，跳过磁盘探测与重复事务（例如跨设备同步后本地无原始视频文件）。
        byId(projectId)?.let { cached ->
            if (isProductionTaskAlreadyRegistered(cached, task)) return true
        }
        val snapshot = repository.get(session)?.takeIf { it.production.id == projectId } ?: return false
        if (isProductionTaskAlreadyRegistered(snapshot.production, task)) return true
        val specs = if (task.request.productionContext != null) task.outputPaths.associateWith { probe(session, it) } else emptyMap()
        val changed = registerProductionTask(snapshot.production, task, System.currentTimeMillis(), specs) ?: return false
        if (changed == snapshot.production) return true
        repository.applyForProduction(session, projectId, snapshot.revision, ProductionUserAction.RegisterGeneratedTask(task, specs))
        return true
    }
}

/** 检查已完成任务的全部产物是否均已登记到项目快照中，用于幂等快速短路。 */
internal fun isProductionTaskAlreadyRegistered(production: Production, task: MediaTask): Boolean {
    if (task.state != MediaTaskState.COMPLETED || task.outputPaths.isEmpty()) return false
    val distinctOutputs = task.outputPaths.distinct()
    val assetRef = ProductionAssetSourceRef.parse(task.request.sourceRef)
    if (assetRef != null) {
        if (assetRef.productionId != production.id) return false
        val asset = production.assets.firstOrNull { it.id == assetRef.assetId } ?: return false
        if (task.request.productionContext?.assetId != asset.id || asset.kind != AssetKind.SOUND) return false
        return distinctOutputs.all { path -> asset.versions.any { it.taskId == task.id && it.path == path } }
    }
    if (task.request.productionContext?.chainId != null) return false
    val shotRef = ProductionSourceRef.parse(task.request.sourceRef)?.takeIf { it.productionId == production.id } ?: return false
    val targetShot = production.seasons
        .asSequence()
        .flatMap { it.episodes.asSequence() }
        .filter { it.id == shotRef.episodeId }
        .flatMap { it.scenes.asSequence() }
        .flatMap { it.shots.asSequence() }
        .firstOrNull { it.code == shotRef.shotCode } ?: return false
    return if (shotRef.dialogueIndex != null) {
        distinctOutputs.all { path -> targetShot.audio.any { it.taskId == task.id && it.path == path } }
    } else {
        distinctOutputs.all { path -> targetShot.takes.any { it.taskId == task.id && it.path == path } }
    }
}

internal fun Production.mapShot(episodeId: String, shotCode: String, transform: (Shot) -> Shot): Production = copy(seasons = seasons.map { season ->
    season.copy(episodes = season.episodes.map { episode -> if (episode.id != episodeId) episode else episode.copy(scenes = episode.scenes.map { scene ->
        scene.copy(shots = scene.shots.map { if (it.code == shotCode) transform(it) else it })
    }) })
})

/** 只使用任务冻结的请求；用户在提交后编辑的规划不影响候选谱系。 */
internal fun registerShotTask(production: Production, task: MediaTask, now: Long, specs: Map<String, MediaSpec> = emptyMap()): Production? {
    if (task.request.productionContext?.chainId != null) return null
    if (task.state != MediaTaskState.COMPLETED || task.outputPaths.isEmpty()) return null
    val ref = ProductionSourceRef.parse(task.request.sourceRef)?.takeIf { it.productionId == production.id } ?: return null
    val targetShot = production.seasons.flatMap { it.episodes }.filter { it.id == ref.episodeId }.flatMap { it.scenes }.flatMap { it.shots }.firstOrNull { it.code == ref.shotCode } ?: return null
    if (task.outputPaths.any { !it.startsWith("${task.request.outputDir}/") }) return null
    task.outputPaths.forEach(ProductionManifestCodec::validatePath)
    val distinctOutputs = task.outputPaths.distinct()
    val alreadyRegistered = if (ref.dialogueIndex != null) {
        distinctOutputs.all { path -> targetShot.audio.any { it.taskId == task.id && it.path == path } }
    } else {
        distinctOutputs.all { path -> targetShot.takes.any { it.taskId == task.id && it.path == path } }
    }
    if (alreadyRegistered) return production
    if (ProductionRules.generationRejection(production, ref.episodeId, ref.shotCode) != null) return null
    if (ref.dialogueIndex == null && targetShot.takes.size + distinctOutputs.count { path -> targetShot.takes.none { it.taskId == task.id && it.path == path } } > 30) return null
    val request = task.request
    val snapshot = TakePlanSnapshot(request.channelId, request.mode.toShotMode(), request.inputs.map { input ->
        ShotInput(when (input.role) {
            com.promenar.infinity.domain.mediagen.InputRole.FIRST_FRAME -> InputRole.FIRST_FRAME
            com.promenar.infinity.domain.mediagen.InputRole.LAST_FRAME -> InputRole.LAST_FRAME
            else -> InputRole.REFERENCE
        }, input.location)
    }, request.prompt, mediaInputs = request.inputs, specs = request.specs, generationMode = request.mode, templateFingerprint = request.productionContext?.templateFingerprint, params = request.params)
    val isDerived = request.productionContext?.sourceTakeId != null
    val updated = production.mapShot(ref.episodeId, ref.shotCode) { shot ->
        if (ref.dialogueIndex != null) {
            val additions = task.outputPaths.distinct().filter { path -> shot.audio.none { it.taskId == task.id && it.path == path } }.map { path ->
                ShotAudio(UUID.nameUUIDFromBytes("${task.id}:$path".toByteArray()).toString(), path, ref.dialogueIndex, task.id, snapshot, now)
            }
            shot.copy(audio = shot.audio + additions)
        } else {
            val additions = task.outputPaths.distinct().filter { path -> shot.takes.none { it.taskId == task.id && it.path == path } }.map { path ->
                Take(UUID.nameUUIDFromBytes("${task.id}:$path".toByteArray()).toString(), path,
                    TakeSource(request.channelId.take(120), mode = snapshot.mode, usageRef = task.id), now, taskId = task.id, planSnapshot = snapshot, spec = specs[path],
                    derivedFrom = request.productionContext?.sourceTakeId?.let { source -> TakeDerivation(source, requireNotNull(request.productionContext?.operation), request.productionContext?.templateId, request.params) })
            }
            shot.copy(takes = shot.takes + additions, status = if (additions.isNotEmpty() && shot.status !in setOf(ShotStatus.LOCKED, ShotStatus.REDO)) ShotStatus.REVIEW else shot.status)
        }
    }
    return if (isDerived) updated.autoActivatePostProcessIfNeeded() else updated
}

/** 首轮即扫持久任务；登记失败按任务隔离重试，取消不吞掉。空闲时挂起等待队列变更或外部唤醒，避免空轮询扫盘。 */
class ShotTaskCompletionRegistrar(
    private val queue: MediaGenerationQueue,
    private val store: ShotGenerationStore,
    private val reconcileProgress: suspend () -> Unit = {},
    private val pollIntervalMs: Long = 2_000L,
    private val wakeSignals: kotlinx.coroutines.flow.Flow<Unit> = kotlinx.coroutines.flow.emptyFlow(),
    private val hasPendingWork: () -> Boolean = { false },
) {
    private val registered = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val _pending = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())
    val pending: kotlinx.coroutines.flow.StateFlow<Set<String>> = _pending

    suspend fun reconcile(): Set<String> = reconcileWithSnapshot().first

    private suspend fun reconcileWithSnapshot(): Pair<Set<String>, List<MediaTask>> {
        reconcileProgress()
        val tasks = queue.observeTasks().first()
        val pendingIds = buildSet {
            tasks.filter(::isRegistrableCompletedTask).forEach { task ->
                try {
                    if (!store.register(task)) add(task.id) else registered += task.id
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    add(task.id)
                }
            }
        }
        _pending.value = pendingIds
        return pendingIds to tasks
    }

    fun start(scope: CoroutineScope): Job = scope.launch {
        // 用 conflated 通道合并队列状态变更与外部唤醒信号；无活跃任务且无待重试项时彻底挂起，零轮询、零扫盘。
        val triggers = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
        val latestTasks = java.util.concurrent.atomic.AtomicReference<List<MediaTask>?>(null)
        val lastReconciledTasks = java.util.concurrent.atomic.AtomicReference<List<MediaTask>?>(null)
        var lastChainStates: Map<String, MediaTaskState> = emptyMap()

        val collector = launch {
            var firstEmission = true
            queue.observeTasks().collect { tasks ->
                val previousChainStates = lastChainStates
                val currentChainStates = chainTaskStates(tasks)
                lastChainStates = currentChainStates
                latestTasks.set(tasks)
                if (firstEmission) {
                    firstEmission = false
                    val reconciled = lastReconciledTasks.get()
                    if (reconciled != null && tasks != reconciled && (
                        needsReconcileForTasks(tasks, previousChainStates, currentChainStates) ||
                            _pending.value.isNotEmpty() ||
                            hasPendingWork()
                    )) {
                        triggers.trySend(Unit)
                    }
                } else if (
                    needsReconcileForTasks(tasks, previousChainStates, currentChainStates) ||
                    _pending.value.isNotEmpty() ||
                    hasPendingWork()
                ) {
                    triggers.trySend(Unit)
                }
            }
        }
        val wakeCollector = launch {
            wakeSignals.collect { triggers.trySend(Unit) }
        }
        try {
            // 启动后执行一次初始对账，覆盖断线重启恢复、未登记终态任务与历史终态文件审计。
            runReconcileSafely(lastReconciledTasks, latestTasks)
            var previousPending = _pending.value
            var consecutivePendingOnlyRetries = 0
            while (isActive) {
                val snapshot = latestTasks.get() ?: lastReconciledTasks.get().orEmpty()
                val wokenByEvent = if (shouldContinuePolling(snapshot)) {
                    val waitMs = nextPollDelayMs(snapshot, consecutivePendingOnlyRetries)
                    // 有活跃制作任务、待重试 pending 项或进行中衔接链时按节拍推进；仅剩持续不变的历史 pending 项时指数退避。
                    withTimeoutOrNull(waitMs) {
                        triggers.receive()
                    } != null
                } else {
                    // 队列空闲且无待处理项：挂起等待下一次相关制作任务变更或外部唤醒。
                    triggers.receive()
                    true
                }
                runReconcileSafely(lastReconciledTasks, latestTasks)
                val currentPending = _pending.value
                val afterSnapshot = latestTasks.get() ?: lastReconciledTasks.get().orEmpty()
                val hasActiveWork = hasPendingWork() ||
                    afterSnapshot.any { isProductionTask(it) && it.state in ACTIVE_TASK_STATES }
                consecutivePendingOnlyRetries = if (wokenByEvent || hasActiveWork || currentPending.isEmpty() || currentPending != previousPending) {
                    0
                } else {
                    (consecutivePendingOnlyRetries + 1).coerceAtMost(MAX_PENDING_BACKOFF_RETRIES)
                }
                previousPending = currentPending
            }
        } finally {
            collector.cancel()
            wakeCollector.cancel()
            triggers.close()
        }
    }

    private suspend fun runReconcileSafely(
        lastReconciledTasks: java.util.concurrent.atomic.AtomicReference<List<MediaTask>?>,
        latestTasks: java.util.concurrent.atomic.AtomicReference<List<MediaTask>?>,
    ) {
        try {
            val (_, tasks) = reconcileWithSnapshot()
            lastReconciledTasks.set(tasks)
            latestTasks.compareAndSet(null, tasks)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
        }
    }

    private fun isProductionTask(task: MediaTask): Boolean =
        task.request.productionContext != null ||
            ProductionSourceRef.parse(task.request.sourceRef) != null ||
            ProductionAssetSourceRef.parse(task.request.sourceRef) != null

    private fun isRegistrableCompletedTask(task: MediaTask): Boolean =
        task.id !in registered &&
            task.state == MediaTaskState.COMPLETED &&
            task.request.productionContext?.chainId == null &&
            (ProductionSourceRef.parse(task.request.sourceRef) != null ||
                ProductionAssetSourceRef.parse(task.request.sourceRef) != null)

    private fun chainTaskStates(tasks: List<MediaTask>): Map<String, MediaTaskState> = buildMap {
        for (task in tasks) {
            if (task.request.productionContext?.chainId != null) {
                put(task.id, task.state)
            }
        }
    }

    private fun needsReconcileForTasks(
        tasks: List<MediaTask>,
        previousChainStates: Map<String, MediaTaskState>,
        currentChainStates: Map<String, MediaTaskState>,
    ): Boolean = currentChainStates != previousChainStates ||
        tasks.any { isRegistrableCompletedTask(it) || (isProductionTask(it) && it.state in ACTIVE_TASK_STATES) }

    private fun shouldContinuePolling(tasks: List<MediaTask>): Boolean =
        _pending.value.isNotEmpty() ||
            hasPendingWork() ||
            tasks.any { isRegistrableCompletedTask(it) || (isProductionTask(it) && it.state in ACTIVE_TASK_STATES) }

    private fun nextPollDelayMs(tasks: List<MediaTask>, consecutivePendingOnlyRetries: Int): Long {
        val hasActiveWork = hasPendingWork() ||
            tasks.any { isProductionTask(it) && it.state in ACTIVE_TASK_STATES }
        if (hasActiveWork || consecutivePendingOnlyRetries < PENDING_BACKOFF_THRESHOLD) {
            return pollIntervalMs
        }
        val shift = (consecutivePendingOnlyRetries - PENDING_BACKOFF_THRESHOLD + 1).coerceAtMost(8)
        return (pollIntervalMs * (1L shl shift)).coerceAtMost(MAX_PENDING_BACKOFF_MS)
    }

    private companion object {
        const val PENDING_BACKOFF_THRESHOLD = 3
        const val MAX_PENDING_BACKOFF_RETRIES = 16
        const val MAX_PENDING_BACKOFF_MS = 300_000L
        val ACTIVE_TASK_STATES = setOf(
            MediaTaskState.AWAITING_APPROVAL,
            MediaTaskState.QUEUED,
            MediaTaskState.SUBMITTING,
            MediaTaskState.RUNNING,
            MediaTaskState.DOWNLOADING,
        )
    }
}

internal fun ShotMode.toGenerationMode(): GenerationMode = when (this) {
    ShotMode.TEXT -> GenerationMode.TEXT
    ShotMode.FIRST_FRAME -> GenerationMode.FIRST_FRAME
    ShotMode.LAST_FRAME -> GenerationMode.LAST_FRAME
    ShotMode.FIRST_LAST -> GenerationMode.FIRST_LAST_FRAME
    ShotMode.REFERENCE -> GenerationMode.REFERENCE
}
private fun GenerationMode.toShotMode(): ShotMode = when (this) {
    GenerationMode.FIRST_FRAME -> ShotMode.FIRST_FRAME
    GenerationMode.LAST_FRAME -> ShotMode.LAST_FRAME
    GenerationMode.FIRST_LAST_FRAME -> ShotMode.FIRST_LAST
    GenerationMode.REFERENCE -> ShotMode.REFERENCE
    else -> ShotMode.TEXT
}

internal fun registerProductionTask(production: Production, task: MediaTask, now: Long, specs: Map<String, MediaSpec> = emptyMap()): Production? {
    val ref = ProductionAssetSourceRef.parse(task.request.sourceRef) ?: return registerShotTask(production, task, now, specs)
    if (ref.productionId != production.id || task.state != MediaTaskState.COMPLETED || task.outputPaths.isEmpty()) return null
    val asset = production.assets.firstOrNull { it.id == ref.assetId } ?: return null
    if (task.request.productionContext?.assetId != asset.id || asset.kind != AssetKind.SOUND) return null
    var updated = asset
    for (path in task.outputPaths.distinct()) {
        ProductionCuts.validateProjectPath(production, path)
        if (!path.startsWith(task.request.outputDir + "/") || mediaKindFromPath(path) != InputKind.AUDIO) return null
        if (updated.versions.any { it.taskId == task.id && it.path == path }) continue
        val number = (updated.versions.maxOfOrNull { it.number } ?: 0) + 1
        updated = updated.addProductionVersion(AssetVersion(number, path, now, taskId = task.id, seed = task.request.specs.seed,
            durationSeconds = specs[path]?.durationSeconds ?: task.request.specs.durationSecondsExact ?: task.request.specs.durationSeconds?.toDouble()))
    }
    return production.copy(assets = production.assets.map { if (it.id == updated.id) updated else it })
}
