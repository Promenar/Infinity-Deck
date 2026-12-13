package com.promenar.infinity.data.mediagen

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.*
import com.promenar.infinity.data.mediagen.registry.DefaultMediaChannelRegistry
import com.promenar.infinity.data.mediagen.queue.MediaQueueConcurrency
import com.promenar.infinity.data.production.*
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.mediagen.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

/** 启动恢复完成后构造；界面与工具共享这些实例。 */
class ProductionMediaRuntime(private val app: InfinityApplication) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val providers = ProviderManager.getInstance()
    private val files = DefaultProductionWorkspaceFiles(app.workspaceRepository, app.fileOperationRepository, app.externalFolderManager, app.workspaceMediaResolver, app.sessionRunModes::modeFor, app.sessionWorkspaceResolver::resolve)
    private val models = ProviderCloudMediaModelSource(providers)
    private val http = KtorCloudMediaHttp(providers)
    private val inputs = WorkspaceCloudMediaInputSource(app.workspaceMediaResolver)
    private val outputs = WorkspaceCloudMediaOutputStore(app.workspaceMediaDownloader, app.workspaceMediaStore, app.workspaceMediaResolver)
    val geminiAudioBackend = GeminiMediaGenerationBackend(models, http, inputs, outputs, java.io.File(app.cacheDir, "media_audio_staging"))
    val registry = DefaultMediaChannelRegistry(providers.providerModels, providers.providers, app.comfyMedia.channels.asRegistrySource(), providers.mediaChannelOrders, scope)
    val bindings = productionMediaBindings(
        models = models,
        seedance = SeedanceMediaGenerationBackend(models, http, inputs, outputs),
        miniMax = MiniMaxMediaGenerationBackend(models, http, inputs, outputs),
        comfy = app.comfyMedia.backend,
        gemini = geminiAudioBackend,
        expectedOutputsFor = { channel -> if (channel.id.startsWith("comfy:")) comfyExpectedOutputCount(app.comfyMedia.repository.templateByChannel(channel.id).template) else 1 },
        configurationFor = { channel ->
            if (channel.id.startsWith("comfy:")) {
                val template = app.comfyMedia.repository.templateByChannel(channel.id).template
                comfyConfigurationFingerprint(template, app.comfyMedia.repository.host(template.hostId).endpoint)
            } else cloudConfigurationFingerprint(requireNotNull(models.find(channel.id)))
        }) { channel ->
        val template = app.comfyMedia.repository.templateByChannel(channel.id).template
        app.comfyMedia.repository.host(template.hostId).endpoint
    }
    private val progressWake = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val dirtyProgressSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val sessionsWithActiveChains = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val lastSeenChainTaskStates = java.util.concurrent.ConcurrentHashMap<String, MediaTaskState>()
    private val initialProgressScanned = java.util.concurrent.atomic.AtomicBoolean(false)
    private fun notifyProgressDirty(sessionId: String) {
        dirtyProgressSessions.add(sessionId)
        progressWake.tryEmit(Unit)
    }
    val workStore: ProductionWorkStore = object : ProductionWorkStore {
        private val delegate = RepositoryProductionWorkStore(app.productionRepository)
        override suspend fun load(sessionId: String) = delegate.load(sessionId)
        override suspend fun apply(sessionId: String, snapshot: ProductionSnapshot, action: ProductionUserAction) =
            delegate.apply(sessionId, snapshot, action).also {
                if (action is ProductionUserAction.SaveChain || action is ProductionUserAction.CancelChain || action is ProductionUserAction.SaveRun) {
                    notifyProgressDirty(sessionId)
                }
            }
        override suspend fun recoverWorkflowFailure(sessionId: String, productionId: String, runId: String, reason: String) =
            delegate.recoverWorkflowFailure(sessionId, productionId, runId, reason).also {
                if (it != null) notifyProgressDirty(sessionId)
            }
    }
    val chainMediaOps: ChainMediaOps = WorkspaceChainMediaOps(app, app.workspaceMediaResolver, app.workspaceMediaStore) { session, path, file -> files.publishChainMedia(session, path, file, app.cacheDir) }
    val fileAudit = ProductionFileAudit(workStore, files::listProductionMedia)
    private suspend fun templates() = app.comfyMedia.repository.templates().map { ProductionTemplate(it.template, it.template.locked && it.preflight.status == PreflightStatus.PASS) }
    private suspend fun template(channel: MediaChannel) = if (channel.id.startsWith("comfy:")) app.comfyMedia.repository.templateByChannel(channel.id).template else null
    private suspend fun channelReady(id: String) = if (id.startsWith("comfy:")) templates().any { it.template.channelId == id && it.ready && it.template.role == TemplateRole.GENERATE && it.template.slots.filter { slot -> slot.kind == SlotKind.OUTPUT }.sumOf { slot -> slot.capacity } == 1 } else registry.channel(id) != null
    private suspend fun planningSpecs(channel: MediaChannel, shot: Shot): GenerationSpecs =
        template(channel)?.let { comfyPlanningSpecs(it, shot) } ?: cloudPlanningSpecs(requireNotNull(models.find(channel.id)), shot)
    val processing: ProductionProcessing by lazy {
        DefaultProductionProcessing(
            workStore, registry, queue, ::templates, ::planningSpecs, files::isImageOrVideo,
            workflows = { app.comfyMedia.repository.workflowStates() },
            runs = runs,
            executeWorkflow = app.comfyMedia.executionEngine::execute,
        )
    }
    val chains by lazy { ShotChainCoordinator(workStore, registry, queue, planner, chainMediaOps,
        fingerprint = { id -> registry.channel(id)?.let { template(it)?.fingerprint() } }, ready = ::channelReady, specsFor = ::planningSpecs) }
    val runs by lazy { ProductionRunService(workStore, chainMediaOps::spec, files::isImageOrVideo, fileAudit::scan, normalizePath = files::normalizeRelativePath) }
    val store: ShotGenerationStore = RepositoryShotGenerationStore(app.productionRepository,
        byId = { id -> app.database.productionDao().get(id)?.let { Json { ignoreUnknownKeys = true }.decodeFromString(Production.serializer(), it.snapshot).normalizeStages() } },
        activeSession = { app.database.productionDao().activeSession(it) }, probe = chainMediaOps::spec)
    val queue: MediaGenerationQueue get() = requireNotNull(app.mediaGenerationModule).queue
    val planner: ShotGenerationPlanner by lazy {
        DefaultShotGenerationPlanner(store, registry, queue, files, CachedCharacterCompositor(files),
            backendFor = { channel -> bindings.filter { it.backend.handles(channel) }.singleOrNull()?.backend },
            specsFor = ::planningSpecs,
            validateBackend = { channel, request ->
                if (channel.id.startsWith("comfy:")) {
                    val state = app.comfyMedia.repository.templateByChannel(channel.id)
                    if (!state.template.locked || state.preflight.status != PreflightStatus.PASS) listOf("模板需要锁定并通过预检") else validateComfyShotPlan(state.template, request)
                } else models.find(channel.id)?.let { validateCloudShotPlan(it, channel, request) } ?: emptyList()
            },
            expectedOutputs = { channel -> if (channel.id.startsWith("comfy:")) comfyExpectedOutputCount(app.comfyMedia.repository.templateByChannel(channel.id).template) else 1 },
            kindOf = { session, path ->
                ProductionManifestCodec.validatePath(path)
                val resolved = app.workspaceMediaResolver.resolve(session, app.workspaceMediaResolver.productionPath(session, path)) as? MediaResolution.Available
                when (resolved?.ref?.kind) { MediaKind.IMAGE -> InputKind.IMAGE; MediaKind.VIDEO -> InputKind.VIDEO; MediaKind.AUDIO -> InputKind.AUDIO; else -> null }
            },
            labelOf = { channel ->
                if (channel.id.startsWith("comfy:")) app.comfyMedia.repository.templateByChannel(channel.id).template.name
                else providers.providerModels.value.firstOrNull { "cloud:${it.id}" == channel.id }?.let { "${it.name} · ${it.providerName}" } ?: channel.id
            },
            templateFor = ::template, messages = AndroidShotPlanningMessages(app))
    }
    private val auditedTerminals = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val chainJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private var registrarJob: Job? = null
    private val completionRegistrar by lazy {
        ShotTaskCompletionRegistrar(
            queue = queue,
            store = store,
            reconcileProgress = ::reconcileProductionProgress,
            wakeSignals = progressWake,
            hasPendingWork = {
                dirtyProgressSessions.isNotEmpty() ||
                    sessionsWithActiveChains.isNotEmpty() ||
                    chainJobs.values.any { it.isActive }
            },
        )
    }

    private suspend fun reconcileProductionProgress() {
        val currentTasks = queue.observeTasks().first()
        val chainTaskSessions = mutableSetOf<String>()
        val activeChainTaskIds = mutableSetOf<String>()
        for (task in currentTasks) {
            if (task.request.productionContext?.chainId == null) continue
            activeChainTaskIds += task.id
            val previousState = lastSeenChainTaskStates.put(task.id, task.state)
            val isActive = task.state in ACTIVE_CHAIN_TASK_STATES
            if (isActive || previousState != task.state) {
                task.request.sessionId?.let(chainTaskSessions::add)
            }
        }
        lastSeenChainTaskStates.keys.retainAll(activeChainTaskIds)

        val sessions = if (initialProgressScanned.compareAndSet(false, true)) {
            app.database.openHelper.readableDatabase.query("SELECT session_id FROM session_productions WHERE active = 1").use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
        } else {
            val dirty = buildList {
                val iterator = dirtyProgressSessions.iterator()
                while (iterator.hasNext()) {
                    val session = iterator.next()
                    iterator.remove()
                    add(session)
                }
            }
            (dirty + sessionsWithActiveChains + chainTaskSessions).distinct()
        }
        if (sessions.isEmpty()) return
        sessions.forEach { session ->
            // 拼接可能较慢；每个会话只保留一个恢复作业，普通任务登记仍按两秒节拍执行。
            if (chainJobs[session]?.isActive != true) {
                val launched = scope.launch(start = CoroutineStart.LAZY) {
                    val self = currentCoroutineContext()[Job]
                    try {
                        chains.reconcile(session)
                        val p = workStore.load(session)?.production
                        if (p == null) {
                            sessionsWithActiveChains.remove(session)
                        } else {
                            val hasActiveChain = p.seasons.any { season ->
                                season.episodes.any { episode ->
                                    episode.scenes.any { scene ->
                                        scene.shots.any { shot -> shot.chains.any { it.isActive() } }
                                    }
                                }
                            }
                            if (hasActiveChain) {
                                if (sessionsWithActiveChains.add(session)) {
                                    progressWake.tryEmit(Unit)
                                }
                            } else {
                                sessionsWithActiveChains.remove(session)
                            }
                            val terminal = p.runs.filter { !it.isActive() }.joinToString("|") { "${it.id}:${it.state}:${it.reportedAt}" }
                            if (terminal.isNotEmpty() && auditedTerminals[p.id] != terminal) {
                                fileAudit.scan(session)
                                auditedTerminals[p.id] = terminal
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                    } finally {
                        if (self != null) chainJobs.remove(session, self)
                    }
                }
                chainJobs[session] = launched
                launched.start()
            }
        }
    }

    private companion object {
        val ACTIVE_CHAIN_TASK_STATES = setOf(
            MediaTaskState.AWAITING_APPROVAL,
            MediaTaskState.QUEUED,
            MediaTaskState.SUBMITTING,
            MediaTaskState.RUNNING,
            MediaTaskState.DOWNLOADING,
        )
    }
    val pendingRegistrations get() = completionRegistrar.pending
    fun install() {
        if (app.mediaGenerationModule == null) app.installMediaGeneration(registry, bindings,
            MediaQueueConcurrency(maxTotal = 3, defaultProvider = 1, defaultChannel = 1),
            requestAvailable = { request ->
                productionRequestAvailable(request, store)
            })
        if (registrarJob?.isActive != true) registrarJob = completionRegistrar.start(scope)
        app.mediaGenerationModule?.resume()
    }
}
