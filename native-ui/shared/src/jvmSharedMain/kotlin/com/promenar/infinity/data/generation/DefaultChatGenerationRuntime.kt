package com.promenar.infinity.data.generation

import com.promenar.infinity.data.remote.withModelReasoning

import com.promenar.infinity.data.branch.BranchPlanProtocol
import com.promenar.infinity.data.knowledge.withRetrievalExclusions
import com.promenar.infinity.data.repository.interactiveToolNames
import com.promenar.infinity.data.secret.hasCancelledSecretInputInCurrentTurn
import com.promenar.infinity.domain.ask.AskUserLimits
import com.promenar.infinity.domain.branch.BranchLimits
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.domain.tool.hasAsyncInteractiveWait
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.chat.manager.AskUserProtocol
import com.promenar.infinity.ui.chat.manager.skills.SecretRequestProtocol

import com.promenar.infinity.data.generation.ContextCompactionOutcome.Failure
import com.promenar.infinity.data.generation.ContextCompactionOutcome.Success
import com.promenar.infinity.data.remote.protocol.canonicalizedForRequest

import kotlinx.serialization.encodeToString

import com.promenar.infinity.data.model.TurnMemoryState
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.document.ContextBudgetDecision
import com.promenar.infinity.data.model.ApprovalRequest
import com.promenar.infinity.domain.usecase.resolvedKeepRecentTurns
import com.promenar.infinity.domain.usecase.inferenceDefaults
import com.promenar.infinity.domain.usecase.withDefaults
import com.promenar.infinity.domain.usecase.resolvedReasoningEffort
import com.promenar.infinity.data.model.contentForModel
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.PhaseStatus
import com.promenar.infinity.data.model.PostProcessStatus
import com.promenar.infinity.data.model.PostProcessType
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.RagPhase
import com.promenar.infinity.data.model.RagProgress
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.model.UpdateMessageOptions
import com.promenar.infinity.domain.ports.GenerationMemoryPort
import com.promenar.infinity.domain.ports.GenerationExtractionPort
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.StreamConfig
import com.promenar.infinity.data.remote.middleware.StreamTextParams
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ReasoningReplayCodec
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolToolChoice
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.data.remote.protocol.toGenerationFailure
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.ToolApprovalCreation
import com.promenar.infinity.data.repository.RolledBackSummaryUsageRecord
import com.promenar.infinity.data.repository.RolledBackSummaryUsageStore
import com.promenar.infinity.data.repository.ApprovalCallCandidate
import com.promenar.infinity.data.repository.ToolApprovalRequestFactory
import com.promenar.infinity.data.repository.ToolExecutionLedger
import com.promenar.infinity.data.repository.ToolInvocationIdentityFactory
import com.promenar.infinity.data.repository.ToolInvocationIdentityResolution
import com.promenar.infinity.data.security.SecretMutationRevision
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.generation.GenerationChunk
import com.promenar.infinity.domain.generation.GenerationFailure
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.domain.generation.GenerationFailureCodec
import com.promenar.infinity.domain.generation.GenerationPreparationOutcome
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationSnapshot
import com.promenar.infinity.domain.generation.GenerationTerminalStatus
import com.promenar.infinity.domain.generation.DEFAULT_TOOL_ROUNDS_PER_GENERATION
import com.promenar.infinity.domain.generation.GenerationToolBudget
import com.promenar.infinity.domain.generation.GenerationToolCall
import com.promenar.infinity.domain.generation.GenerationToolUsage
import com.promenar.infinity.domain.generation.MAX_CONFIGURABLE_TOOL_ROUNDS
import com.promenar.infinity.domain.generation.DEFAULT_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT
import com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY
import com.promenar.infinity.domain.generation.GenerationToolDecision
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.ContextBuilder
import com.promenar.infinity.ui.chat.manager.ContextBuilderParams
import com.promenar.infinity.ui.chat.manager.ContextBuilderResult
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.PostProcessor
import com.promenar.infinity.ui.chat.manager.PostProcessorParams
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.SummaryManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.ui.chat.manager.TurnRuntimeSnapshot
import com.promenar.infinity.ui.chat.manager.detectRuntimeHandoff
import com.promenar.infinity.ui.chat.manager.turnContextMetadata
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.utils.InfinityLogger
import com.promenar.infinity.data.trigger.isUnstartedCompletionPlaceholder
import com.promenar.infinity.domain.trigger.SystemTriggerMessage
import com.promenar.infinity.domain.trigger.usesSteeringDelivery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface GenerationUiPort {
    fun replaceRagPhases(phases: List<RagPhase>)
    fun updateRagPhases(transform: (List<RagPhase>) -> List<RagPhase>)
    fun setGenerating(value: Boolean)
    fun setStreamingContent(value: String)
    fun setStreamingContent(value: String, messageId: String?) { setStreamingContent(value) }
    fun setStreamingTarget(messageId: String) { setStreamingContent("") }
    fun setError(failure: GenerationFailure?)
    fun setFailureSurface(surface: GenerationFailureSurface?)
    fun setProviderFailure(failure: ProviderResolution.Failure?)
    fun onHandledFailure()
    fun addPostProcessTask(type: PostProcessType, detail: String): String
    fun updatePostProcessTask(
        id: String,
        status: PostProcessStatus? = null,
        progress: Float? = null,
        detail: String? = null,
    )
    fun removePostProcessTask(id: String)
    /** 发送前等待内置 Tailscale 的状态；null 表示没有在等待。 */
    fun setTailnetWait(state: TailnetWaitState?) {}
}

/** 请求发往 tailnet 而内置 Tailscale 尚未接入时，界面展示的等待状态。 */
sealed interface TailnetWaitState {
    data class Waiting(val progress: com.promenar.infinity.data.tailnet.TailnetConnectProgress) : TailnetWaitState
    /** 等待后接入成功，请求随即发出。 */
    data object Connected : TailnetWaitState
}

// 实际执行过的检索即使未命中或失败，也需要持久化轨迹以保留检索入口。
private fun ContextBuilderResult.hasPersistableRagContext(): Boolean =
    ragContext.isNotBlank() || ragReferences.isNotEmpty() || citations.isNotEmpty() ||
        kgPaths.isNotEmpty() || ragUsage != null || ragTrace != null

private fun ContextBuilderResult.toMessageRagUpdateOptions(): UpdateMessageOptions? {
    if (ragReferences.isEmpty() && citations.isEmpty() && kgPaths.isEmpty() && ragTrace == null) return null
    val hasReferenceMetadata = ragReferences.isNotEmpty() || citations.isNotEmpty() || ragTrace != null
    return UpdateMessageOptions(
        ragReferences = ragReferences.ifEmpty { null },
        citations = citations.ifEmpty { null },
        kgPaths = kgPaths.ifEmpty { null },
        ragMetadata = if (hasReferenceMetadata) {
            com.promenar.infinity.data.model.RagMetadata(
                chunkCount = ragReferences.size,
                totalTokens = ragUsage?.ragSystem ?: 0,
                retrievalTimeMs = ragTrace?.searchTimeMs ?: 0,
                trace = ragTrace,
            )
        } else null,
    )
}

/**
 * 生成业务的应用级具体实现。它不持有 Activity/ViewModel，只通过 [GenerationUiPort] 发布可选 UI effects。
 */
internal class DefaultChatGenerationRuntime(
    private val preferences: KeyValueStore,
    private val applicationScope: CoroutineScope,
    private val store: ChatStore,
    private val agentRepository: IAgentRepository,
    private val configResolver: AgentConfigResolver,
    private val routeGate: ChatProviderRouteGate,
    private val contextBuilder: ContextBuilder,
    private val messageManager: MessageManager,
    private val localProviderFactory: (String) -> LlmProvider,
    private val provider: LlmProvider,
    private val toolLedger: ToolExecutionLedger,
    private val toolExecutor: ToolExecutor,
    private val postProcessor: PostProcessor,
    private val memoryManager: GenerationMemoryPort?,
    private val summaryManager: SummaryManager,
    private val sessionManager: SessionManager,
    private val contentStrategy: ChatGenerationContentStrategy,
    private val ui: GenerationUiPort,
    private val skillCatalog: GenerationSkillCatalog? = null,
    private val toolAllowlistStore: com.promenar.infinity.data.repository.ToolAllowlistStore? = null,
    private val workspaceRepository: com.promenar.infinity.domain.repository.IWorkspaceRepository? = null,
    private val outputStore: com.promenar.infinity.data.repository.ToolOutputStore? = null,
    private val interactionStore: GenerationInteractionStore? = null,
    private val externalFolders: com.promenar.infinity.domain.storage.ExternalWorkspaceAccess? = null,
    private val sshRuntime: com.promenar.infinity.data.ssh.SshRuntime? = null,
    private val compactionPipeline: ContextCompactionPipeline = ContextCompactionPipeline(),
    private val compactionService: ContextCompactionService? = null,
    /** 会话当前工作区，用于系统提示词的工作区说明；null 时按私有工作区说明。 */
    private val sessionWorkspace: (suspend (String) -> com.promenar.infinity.data.workspace.SessionWorkspace)? = null,
    /** 构建工具表的调度器；工具注册表会同步扫描技能目录，不能落在主线程。 */
    private val mediaContextLoader: ViewedMediaContextLoader? = null,
    /** 会话图谱抽取排队；为空或全局开关关闭时不抽取。 */
    private val sessionGraph: GenerationExtractionPort? = null,
    private val subagentUsage: com.promenar.infinity.data.subagent.SubagentUsageLedger? = null,
    private val toolBuildDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO,
    private val sessionState: GenerationExtractionPort? = null,
    /** 接口在 tailnet 内时，请求前等待内置 Tailscale 接入；为空时不等待。 */
    private val tailnetGate: com.promenar.infinity.data.tailnet.TailnetConnectGate? = null,
    private val composerQueueStore: com.promenar.infinity.data.chat.queue.ComposerQueueStore? = null,
    private val stateBoardRepository: com.promenar.infinity.data.repository.StateBoardRepository? = null,
    private val runModeCheck: (suspend (String) -> GenerationFailure?)? = null,
    private val platformToolTarget: (suspend (Session, ProtocolTool, String) -> String?)? = null,
    private val builtinFiles: com.promenar.infinity.ui.chat.manager.skills.BuiltinRealPathWorkspaceAccess? = null,
    private val askUserLedger: com.promenar.infinity.data.repository.AskUserLedgerRepository? = null,
    private val secretInputLedger: com.promenar.infinity.data.secret.SecretInputLedgerRepository? = null,
    private val subagentCompletions: com.promenar.infinity.data.trigger.SubagentCompletionSteering? = null,
    private val branchService: (() -> com.promenar.infinity.data.branch.BranchSessionService)? = null,
    private val branchPlans: com.promenar.infinity.data.branch.BranchPlanLedger? = null,
    private val sessionMailbox: com.promenar.infinity.data.branch.SessionMessageStore? = null,
    private val knowledge: GenerationKnowledgePort? = null,
    private val toolProgressReminder: ToolProgressReminder = ToolProgressReminder(),
    private val timedGrants: com.promenar.infinity.data.approval.TimedApprovalGrantStore? = null,
    private val agentConfigService: (() -> com.promenar.infinity.data.agentconfig.AgentConfigService)? = null,
    private val attachmentWorkspaceStore: com.promenar.infinity.data.document.UserAttachmentWorkspaceStore? = null,
    private val productionRepository: com.promenar.infinity.data.repository.ProductionRepository? = null,
    /** 回合结束时扫描制作项目的未登记文件；在应用作用域异步执行，失败不影响本轮结果。 */
    private val productionTurnEnd: (suspend (String) -> Unit)? = null,
    private val comfyRepository: com.promenar.infinity.data.mediagen.comfy.ComfyRepository? = null,
    private val builtinWorkspacePathProvider: (suspend (String) -> String?)? = null,
    private val builtinUserSkillsPathProvider: (() -> String?)? = null,
    private val runtimeHostIdentity: (() -> RuntimeHostIdentity?)? = null,
    private val prepareLocalContext: (suspend (String) -> Int)? = null,
    private val fallbackModelId: () -> String? = { runCatching { ProviderManager.getInstance().getMainConfiguredModelId() }.getOrNull() },
) : ChatGenerationRuntime {
    private var interactionMode = com.promenar.infinity.domain.generation.GenerationInteractionMode.INTERACTIVE
    private val compactionTurnState = ContextCompactionTurnState()
    private val attachmentPersistenceAttempts = mutableSetOf<String>()
    private val contextLimitRecovery = ContextLimitRecovery()
    private var loadedLocalContext: Int? = null

    private suspend fun prepareRouteContext(route: ChatProviderRoute) {
        loadedLocalContext = if (route.useLocalProvider) route.remoteModelId?.let { prepareLocalContext?.invoke(it) } else null
    }

    private var activeToolBudget: GenerationToolBudget? = null
    private var baselineTokens = 0L
    private var mainSpentTokens = 0L
    private var summarySpentTokens = 0L
    private var summaryUsageEstimated = false
    private var preparedRoute: ChatProviderRoute? = null
    override val resolvedModelId: String?
        get() = preparedRoute?.takeIf { it.failure == null }?.let { it.modelId ?: it.remoteModelId }
    override val resolvedLocalModel: Boolean?
        get() = preparedRoute?.takeIf { it.failure == null }?.useLocalProvider
    private var preparedContext: ContextBuilderResult? = null
    private var preparedContextSummary: String? = null
    private var preparedPrompt: PromptRequest? = null
    private var preparedTools: List<ProtocolTool> = emptyList()
    private var toolRounds = 0
    private var finalAnswerMode = false
    /** 下一次发送附加空回复提醒；发送后即清除，只作用于那一次请求。 */
    private var emptyReplyReminder = false
    private var currentAssistantMessageId: String? = null
    private var rollbackBaselineMessageIds: Set<String> = emptySet()
    private var replacementCommitted = false
    private var manualCompaction = false
    private var frozenTurnContext: String? = null
    private var replacementTurnContext: Pair<String, String?>? = null
    private var refreshingForSend = false
    private var preparedSend: PreparedSend? = null
    private val unsentInstructionIds = mutableSetOf<String>()
    private var observedStateRevision = 0L
    private var observedProductionRevision = 0L
    private var observedProductionId: String? = null
    private var cachedRetrieval: com.promenar.infinity.ui.chat.manager.ContextRetrieval? = null
    private val terminalEdits = Mutex()
    private val providerCancelled = java.util.concurrent.atomic.AtomicBoolean()
    private val activeProviderStream = java.util.concurrent.atomic.AtomicReference<kotlinx.coroutines.Job?>()

    private data class SendConfiguration(
        private val preferences: Map<String, *>,
        private val models: List<ModelInfo>,
        private val activeLocalModel: ModelInfo?,
        private val providerRevision: Long,
        private val secretRevision: Long,
    ) {
        val stable: Boolean get() = providerRevision % 2L == 0L && secretRevision % 2L == 0L
    }

    private class PreparedSend(
        val request: GenerationRequest,
        val assistantId: String,
        val session: Session,
        val stagedUserEdit: Boolean,
        val agent: Agent?,
        val model: String,
        val configuration: SendConfiguration,
        val skillRevision: Long,
        val workspace: SessionWorkspace?,
        val mounts: List<ExternalMount>,
    )

    private val providerManager by lazy { runCatching { ProviderManager.getInstance() }.getOrNull() }

    private fun sendConfiguration(): SendConfiguration? {
        val preferences = runCatching { preferences.all() }.getOrNull() ?: return null
        return SendConfiguration(
            preferences,
            providerManager?.providerModels?.value.orEmpty(),
            platformActiveGenerationModel(),
            ProviderConfigurationRevision.current(),
            SecretMutationRevision.current(),
        ).takeIf { it.stable }
    }

    private fun skillRevision(): Long? {
        val catalog = skillCatalog ?: return 0L
        return runCatching { catalog.revision }.getOrNull()
    }

    /** 生成运行在主线程作用域；工具表要按会话扫描技能目录，统一放到 IO 上构建。 */
    private suspend fun buildToolsOffMain(
        session: com.promenar.infinity.data.model.Session,
        modelId: String? = preparedRoute?.modelId,
        hasEnabledSkills: Boolean? = null,
    ): List<ProtocolTool> =
        kotlinx.coroutines.withContext(toolBuildDispatcher + (hasEnabledSkills?.let {
            com.promenar.infinity.ui.chat.manager.skills.ScannedSkillAvailability(it)
        } ?: kotlin.coroutines.EmptyCoroutineContext)) {
            val secretCancelledInTurn = hasCancelledSecretInputInCurrentTurn(session.messages)
            contentStrategy.buildToolsAsync(if (modelId == null) session else session.copy(modelId = modelId)).filterNot {
                (secretCancelledInTurn && it.function.name == SecretIoLimits.REQUEST_TOOL_NAME) ||
                    (interactionMode == com.promenar.infinity.domain.generation.GenerationInteractionMode.HEADLESS &&
                        it.function.name in interactiveToolNames)
            }.canonicalizedForRequest()
        }

    private suspend fun buildMessagesWithMedia(
        session: com.promenar.infinity.data.model.Session,
        systemPrompt: String,
        pinnedUserMessageId: String? = null,
        excludedMessageIds: Set<String> = emptySet(),
        modelId: String? = null,
    ): List<ProtocolMessage> {
        val messages = contentStrategy.buildProtocolMessages(session, systemPrompt, pinnedUserMessageId, excludedMessageIds, modelId)
        return mediaContextLoader?.attach(session, messages, modelId) ?: messages
    }

    private suspend fun scanSkills(workspace: com.promenar.infinity.data.workspace.SessionWorkspace?): GenerationSkillSnapshot {
        val directory = workspace as? com.promenar.infinity.data.workspace.SessionWorkspace.Directory
        return try {
            skillCatalog?.scan(directory) ?: GenerationSkillSnapshot()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.log("[AgentSkills] 上下文目录扫描失败：${failure.javaClass.simpleName}")
            GenerationSkillSnapshot()
        }
    }

    /** 读取失败时提示中不列挂载，工具调用仍按实时挂载判定。 */
    private suspend fun visibleMounts(sessionId: String): List<com.promenar.infinity.domain.storage.ExternalMount> = try {
        externalFolders?.visible(sessionId).orEmpty()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        InfinityLogger.log("[Mounts] 上下文挂载读取失败：${failure.javaClass.simpleName}")
        emptyList()
    }

    /**
     * 本轮用户消息以 `/技能名` 开头时预先加载该技能（与 `activate_skill` 等价）。
     * 按落库的用户消息原文判断，排队发送、重新生成与审批后续写都能还原同一技能。
     */
    private suspend fun requestedSkill(
        session: com.promenar.infinity.data.model.Session,
        userMessageId: String?,
        fallbackText: String,
        skills: GenerationSkillSnapshot,
    ): com.promenar.infinity.ui.chat.manager.skills.RequestedSkill? {
        val text = session.messages.firstOrNull { it.id == userMessageId && it.role == MessageRole.USER }?.content
            ?: fallbackText
        return skills.requested(text)
    }

    private suspend fun requestedSkills(
        session: com.promenar.infinity.data.model.Session,
        userMessageId: String?,
        fallbackText: String,
        skills: GenerationSkillSnapshot,
    ): List<com.promenar.infinity.ui.chat.manager.skills.RequestedSkill> {
        val text = session.messages.firstOrNull { it.id == userMessageId && it.role == MessageRole.USER }?.content ?: fallbackText
        return skills.requestedAll(text)
    }

    private fun userContent(request: GenerationRequest, session: com.promenar.infinity.data.model.Session): String =
        session.messages.firstOrNull { it.id == request.userMessageId && it.role == MessageRole.USER }
            ?.takeIf { !it.quotes.isNullOrEmpty() }?.contentForModel() ?: request.userContent

    private fun hasStagedUserEdit(request: GenerationRequest): Boolean =
        request.userMessageId?.let { messageManager.hasStagedUserEdit(request.sessionId, it) } == true

    private fun retrievalExclusions(request: GenerationRequest): Set<String> {
        if (replacementCommitted || (request.messageIdsToReplace.isEmpty() && !hasStagedUserEdit(request))) return emptySet()
        // 旧记录可能只关联复用的用户消息。该 ID 仅用于检索隔离，不进入待删除集合。
        return request.messageIdsToReplace + listOfNotNull(request.userMessageId)
    }

    private fun hasInvalidatedSummary(request: GenerationRequest, session: com.promenar.infinity.data.model.Session): Boolean =
        isSummaryInvalidatedByReplacement(session, request.userMessageId, request.messageIdsToReplace) ||
            (session.messages.any { it.id == request.userMessageId && it.isArchived } && hasStagedUserEdit(request))

    private fun com.promenar.infinity.data.model.Session.forReplacementContext(request: GenerationRequest) =
        if (hasInvalidatedSummary(request, this)) copy(
            summary = null,
            messages = messages.map { if (it.isArchived) it.copy(isArchived = false) else it },
            stats = stats?.copy(contextUsageBaseline = null),
        ) else this

    private fun fitLocalImages(session: Session, prompt: PromptRequest, modelId: String?): PromptRequest {
        if (preparedRoute?.useLocalProvider != true) return prompt
        val filtered = contextLimitRecovery.applyImageEvictions(prompt)
        // 真实超限后的每次重试仅移出一张，后续是否继续由原生预检决定。
        if (contextLimitRecovery.useExactImageRecovery) return filtered
        val fitted = PreparedPromptBudgetGate.fitHistoricalImages(
            session, filtered, PreparedPromptBudgetGate.resolveWindow(session, filtered, preferences, modelId, loadedLocalContext), modelId,
        )
        contextLimitRecovery.rememberImageEvictions(filtered, fitted)
        return fitted
    }

    private suspend fun compactContext(
        request: GenerationRequest,
        session: com.promenar.infinity.data.model.Session,
        prompt: PromptRequest,
        systemPrompt: String,
        anchorBeforeMessageId: String?,
        manual: Boolean = false,
        currentTurnId: String? = request.userMessageId,
        onProgress: (ContextCompactionStage) -> Unit = {},
        recoveryBudget: Int? = null,
    ): ContextCompactionResult {
        val operation: suspend () -> ContextCompactionResult = operation@{
            val summaryInvalidated = hasInvalidatedSummary(request, session)
            val contextSession = session.forReplacementContext(request)
            val eligible = contextSession.copy(messages = contextSession.messages.filterNot { it.id in request.messageIdsToReplace })
            val result = compactionPipeline.compact(
                ContextCompactionInput(
                    session = eligible,
                    currentTurnId = currentTurnId,
                    keepRecentTurns = if (recoveryBudget != null) 1 else session.inferenceParams.resolvedKeepRecentTurns,
                    threshold = session.inferenceParams?.autoSummaryThreshold ?: 0.8,
                    window = PreparedPromptBudgetGate.resolveWindow(session, prompt, preferences, preparedRoute?.modelId, loadedLocalContext),
                    manual = manual,
                    turnState = compactionTurnState,
                    stableModelId = preparedRoute?.modelId,
                    inputBudgetOverride = recoveryBudget,
                    allowEstimatedFloorOverflow = recoveryBudget != null && preparedRoute?.useLocalProvider == true,
                ),
                buildPrompt = { updated ->
                    val previousSummary = if (summaryInvalidated) session.summary ?: preparedContextSummary else preparedContextSummary
                    val updatedSystem = replaceHistorySummary(
                        systemPrompt,
                        updated.summary,
                        previousSummary,
                        includeRecallHint = canRecallHistorySummary(updated, prompt.tools?.mapTo(linkedSetOf()) { it.function.name }),
                    )
                    fitLocalImages(updated, prompt.copy(messages = offloadToolResults(
                        request.sessionId,
                        buildMessagesWithMedia(
                            updated, updatedSystem, currentTurnId, request.messageIdsToReplace, preparedRoute?.modelId,
                        ),
                    )), preparedRoute?.modelId)
                },
                summarizeTool = { text -> summarizeToolResult(request, prompt, text) },
                summarizeHistory = history@{ previous, messages ->
                    // 替换提交前保留原摘要与归档状态，以便生成失败时恢复。
                    if (summaryInvalidated) return@history Failure(ContextCompactionFailureReason.GENERATION_ACTIVE)
                    preparedRoute?.failure?.let { return@history Failure(it.reason.toCompactionFailure()) }
                    val estimatedInput = 128L + ApproximateTokenEstimator.estimate(previous.summary.orEmpty()) +
                        messages.sumOf { ApproximateTokenEstimator.estimate(it.contentForModel().take(2000)).toLong() + 8 }
                    if (!canSpendOnSummary(request, estimatedInput + 1024)) {
                        return@history Failure(ContextCompactionFailureReason.BUDGET_EXHAUSTED)
                    }
                    if (memoryEnabled(session)) {
                        archiveMessages(request, preparedRoute?.modelId ?: prompt.model, messages)
                    }
                    when (val outcome = summarize(request, previous, messages)) {
                        is Failure -> outcome
                        is Success -> Success(outcome.value.copy(
                            messages = outcome.value.messages.filterNot { it.id in request.messageIdsToReplace },
                        ))
                    }
                },
                onProgress = onProgress,
            )
            if (result.newlyFoldedToolResults == 0 && result.summarizedTurns == 0) return@operation result
            sessionManager.updateContextUsageBaseline(request.sessionId, null)
            if (result.summaryFailed) return@operation result

            val messages = store.getSession(request.sessionId)?.messages ?: session.messages
            val timestamp = resolveCompactionNoticeTimestamp(messages, anchorBeforeMessageId, System.currentTimeMillis())
            val notice = ContextCompactionNotice.create(result.beforeTokens, result.afterTokens, timestamp)
            try {
                messageManager.addMessage(request.sessionId, notice)
                result.copy(noticeMessageId = notice.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("[GenerationRuntime] 上下文压缩锚点写入失败", error)
                result
            }
        }
        return if (manual || compactionService == null) operation()
            else compactionService.compactAutomatically(request.sessionId, operation)
    }

    private fun canSpendOnSummary(request: GenerationRequest, estimatedTokens: Long): Boolean {
        val limit = toolBudget(request).maxTokens
        return !finalAnswerMode && (limit <= 0 ||
            baselineTokens + mainSpentTokens + summarySpentTokens + estimatedTokens <= limit)
    }

    private suspend fun summarizeToolResult(
        request: GenerationRequest,
        prompt: PromptRequest,
        text: String,
    ): ContextCompactionOutcome<String> {
        preparedRoute?.failure?.let { return Failure(it.reason.toCompactionFailure()) }
        if (!canSpendOnSummary(request, ApproximateTokenEstimator.estimate(text).toLong() + 384)) {
            return Failure(ContextCompactionFailureReason.BUDGET_EXHAUSTED)
        }
        var reported: TokenUsage? = null
        var result: ContextCompactionOutcome<RoutedToolSummary>? = null
        try {
            val outcome = kotlinx.coroutines.withTimeoutOrNull(12_000) {
                RoutedToolResultSummarizer(routeGate, localProviderFactory).summarizeWithUsageOutcome(
                    text, preparedRoute?.modelId ?: prompt.model, sessionId = request.sessionId, onUsage = { reported = it },
                )
            } ?: Failure(ContextCompactionFailureReason.TIMEOUT)
            result = outcome
            return when (outcome) {
                is Failure -> outcome
                is Success -> Success(outcome.value.content)
            }
        } finally {
            val failed = result as? Failure
            val usage = result?.getOrNull()?.usage ?: reported ?: failed?.takeIf { it.reason.canEstimateUsage() }?.let {
                val input = ApproximateTokenEstimator.estimate(text) + 128
                TokenUsage(input = input, output = 256, total = input + 256, estimated = true)
            }
            if (usage != null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { recordSummaryUsage(request, usage) }
            }
        }
    }

    private suspend fun offloadToolResults(
        sessionId: String,
        messages: List<com.promenar.infinity.data.remote.protocol.ProtocolMessage>,
    ) = messages.map { message ->
        if (message.role != "tool" || message.name == "view_media" || outputStore == null) message else {
            val content = try {
                outputStore.offload(sessionId, message.content)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: java.io.IOException) {
                ContextCompactionPipeline.headTail(message.content, 2000)
            }
            message.copy(content = content)
        }
    }

    /** 手动压缩只重建系统与现有历史，不触发新的联网或知识库检索。 */
    private suspend fun prepareStoredContext(sessionId: String): StoredContext {
        preparedSend = null
        loadedLocalContext = null
        val session = requireNotNull(store.getSession(sessionId)) { "压缩会话不存在" }
        val agent = agentRepository.getById(session.agentId)
        val config = configResolver.resolve(agent)
        val model = session.modelId?.takeIf(String::isNotBlank)
            ?: config.modelId.takeIf(String::isNotBlank)
            ?: fallbackModelId().orEmpty()
        val lastUser = session.messages.lastOrNull { it.role == MessageRole.USER }
        val request = GenerationRequest(
            sessionId = sessionId,
            assistantMessageId = "manual-compaction-${java.util.UUID.randomUUID()}",
            userMessageId = lastUser?.id,
            userContent = lastUser?.contentForModel().orEmpty(),
            imageDataUrls = emptyList(),
            runtimePolicy = com.promenar.infinity.domain.generation.GenerationRuntimePolicy.FOREGROUND_ONLY,
        )
        currentAssistantMessageId = request.assistantMessageId
        activeToolBudget = readToolBudget()
        preparedRoute = when (val result = routeGate.prepare(model) { Unit }) {
            is ChatRoutePreparation.Success -> result.route
            is ChatRoutePreparation.Failure -> ChatProviderRoute(
                null, model, result.failure, modelId = model, supportsToolCalls = false,
            )
        }
        val workspace = sessionWorkspace?.invoke(sessionId)
        val storedSkills = scanSkills(workspace)
        val tools = if (preparedRoute?.supportsToolCalls == true) buildToolsOffMain(
            session, hasEnabledSkills = skillCatalog?.let { storedSkills.entries.any { it.enabled } },
        ) else emptyList()
        val prompt = PromptRequest(
            model = preparedRoute?.remoteModelId ?: model,
            messages = emptyList(),
            tools = tools.ifEmpty { null },
            maxTokens = session.inferenceParams.withDefaults(config.inferenceDefaults()).maxTokens,
        )
        val isBuiltinRun = usesBuiltinPromptPaths(session.runMode)
        val builtinWorkspacePath = if (isBuiltinRun) resolveBuiltinWorkspacePath(sessionId) else null
        val builtinPrivateWorkspacePath = if (isBuiltinRun) runCatching { builtinFiles?.privateWorkspacePath(sessionId) }.getOrNull() else null
        val builtinUserSkillsPath = if (isBuiltinRun) resolveBuiltinUserSkillsPath() else null
        val context = contextBuilder.buildContext(ContextBuilderParams(
            sessionId = sessionId,
            content = lastUser?.contentForModel().orEmpty(),
            assistantMsgId = request.assistantMessageId,
            session = session,
            ragOptions = session.ragOptions,
            agentSystemPrompt = config.systemPrompt.takeIf(String::isNotBlank),
            sessionCustomPrompt = session.customPrompt,
            retrievalMode = com.promenar.infinity.data.rag.effectiveRetrievalMode(agent?.retrievalConfig, session.options.toolsEnabled),
            agentMemoryPolicy = config.memoryPolicy,
            availableToolNames = tools.mapTo(linkedSetOf()) { it.function.name },
            availableSkills = storedSkills.entries,
            requestedSkill = requestedSkill(session, lastUser?.id, lastUser?.contentForModel().orEmpty(), storedSkills),
            cachedRetrieval = com.promenar.infinity.ui.chat.manager.ContextRetrieval("", emptyList(), "", emptyList(), null, "", emptyList()),
            workspace = workspace,
            mounts = visibleMounts(sessionId),
            modelContextTokens = PreparedPromptBudgetGate.resolveWindow(session, prompt, preferences, preparedRoute?.modelId, loadedLocalContext).modelContextTokens,
            runtimeModelId = prompt.model,
            builtinWorkspacePath = builtinWorkspacePath,
            builtinPrivateWorkspacePath = builtinPrivateWorkspacePath,
            builtinUserSkillsPath = builtinUserSkillsPath,
        ))
        val includeRecallHint = canRecallHistorySummary(session, tools.mapTo(linkedSetOf()) { it.function.name })
        val systemPrompt = replaceHistorySummary(context.finalSystemPrompt, session.summary, session.summary, includeRecallHint)
        preparedContext = context.copy(
            finalSystemPrompt = systemPrompt,
            systemPromptSections = context.systemPromptSections.map { section ->
                if (section.id == "history_summary") section.copy(content = replaceHistorySummary(section.content, session.summary, session.summary, includeRecallHint)) else section
            },
        )
        preparedContextSummary = session.summary
        preparedPrompt = prompt
        return StoredContext(session, request, prompt, systemPrompt)
    }

    private data class StoredContext(
        val session: com.promenar.infinity.data.model.Session,
        val request: GenerationRequest,
        val prompt: PromptRequest,
        val systemPrompt: String,
    )

    private fun usesBuiltinPromptPaths(storedRunMode: SessionRunMode?): Boolean {
        // Android 渠道继续按已存模式决定内置路径注入，桌面按运行时映射决定。
        val runMode = if (defaultPlatformCapabilities().isDesktop) storedRunMode.effectiveForPlatform() else storedRunMode
        return (runMode ?: SessionRunMode.BUILTIN) == SessionRunMode.BUILTIN
    }

    private suspend fun readRuntimeHostIdentity(): RuntimeHostIdentity? {
        val readIdentity = runtimeHostIdentity ?: return null
        return try {
            withContext(Dispatchers.IO) { readIdentity() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 本机身份存储暂时不可用时，允许生成继续，后续轮次可重试读取。
            null
        }
    }

    private fun previousRuntimeSnapshot(messages: List<Message>, request: GenerationRequest): TurnRuntimeSnapshot? {
        val anchor = messages.indexOfFirst { it.id == request.userMessageId && it.role == MessageRole.USER }
        if (anchor < 0) return null
        return messages.subList(0, anchor).asReversed().asSequence()
            .filter { it.role == MessageRole.USER && it.id !in request.messageIdsToReplace }
            .firstNotNullOfOrNull { turnContextMetadata(it.turnContext)?.runtime }
    }

    private suspend fun resolveBuiltinWorkspacePath(sessionId: String): String? =
        runCatching { builtinFiles?.workingDirectory(sessionId) }.getOrNull()
            ?: runCatching { builtinWorkspacePathProvider?.invoke(sessionId) }
                .onFailure { if (it is CancellationException) throw it }.getOrNull()

    private fun resolveBuiltinUserSkillsPath(): String? =
        builtinFiles?.userSkillsRealPath ?: runCatching { builtinUserSkillsPathProvider?.invoke() }.getOrNull()

    internal suspend fun compactNow(sessionId: String, onProgress: (ContextCompactionStage) -> Unit): ContextCompactionResult {
        manualCompaction = true
        val context = prepareStoredContext(sessionId)
        return compactContext(
            context.request, context.session, context.prompt, context.systemPrompt,
            anchorBeforeMessageId = null, manual = true, onProgress = onProgress,
        )
    }

    internal suspend fun estimateContext(sessionId: String): ContextUsageEstimate {
        val context = prepareStoredContext(sessionId)
        val messages = buildMessagesWithMedia(context.session, context.systemPrompt, modelId = preparedRoute?.modelId).map { message ->
            if (message.role != "tool" || message.name == "view_media" || outputStore == null) message else message.copy(content = try {
                outputStore.previewForContext(sessionId, message.content)
            } catch (_: java.io.IOException) { ContextCompactionPipeline.headTail(message.content, 2000) })
        }
        val preview = compactionPipeline.preview(context.session, context.prompt.copy(messages = messages), preparedRoute?.modelId)
        val window = PreparedPromptBudgetGate.resolveWindow(context.session, context.prompt, preferences, preparedRoute?.modelId)
        val local = ContextUsageBreakdown.estimate(
            preview.prompt, preparedContext?.systemPromptSections.orEmpty(),
            preview.foldedToolResults, window.modelContextTokens,
        )
        return ContextUsageCalibration.scale(local, preview.afterTokens)
    }

    internal suspend fun estimateDraftDocumentBudget(sessionId: String, text: String,
        documents: List<com.promenar.infinity.data.model.MessageDocumentAttachment>): DraftDocumentBudget {
        val context = prepareStoredContext(sessionId)
        val messages = buildMessagesWithMedia(context.session, context.systemPrompt, modelId = preparedRoute?.modelId).map { message ->
            if (message.role != "tool" || message.name == "view_media" || outputStore == null) message else message.copy(content = try {
                outputStore.previewForContext(sessionId, message.content)
            } catch (_: java.io.IOException) { ContextCompactionPipeline.headTail(message.content, 2000) })
        }
        val preview = compactionPipeline.preview(context.session, context.prompt.copy(messages = messages), preparedRoute?.modelId)
        // 合成用户轮只用于只读预估，使原当前轮附件和工具媒体采用历史引用。
        val nextTurn = context.session.copy(messages = context.session.messages + com.promenar.infinity.data.model.Message(
            "draft-budget-preview", MessageRole.USER, "",
        ))
        val nextMessages = buildMessagesWithMedia(nextTurn, context.systemPrompt, modelId = preparedRoute?.modelId).dropLast(1).map { message ->
            if (message.role != "tool" || message.name == "view_media" || outputStore == null) message else message.copy(content = try {
                outputStore.previewForContext(sessionId, message.content)
            } catch (_: java.io.IOException) { ContextCompactionPipeline.headTail(message.content, 2000) })
        }
        val nextPreview = compactionPipeline.preview(nextTurn, context.prompt.copy(messages = nextMessages), preparedRoute?.modelId)
        return DraftDocumentBudgetEvaluator.evaluate(context.session, DraftBudgetContext(
            preparedRoute?.modelId ?: context.prompt.model, preview.prompt,
            PreparedPromptBudgetGate.resolveWindow(context.session, context.prompt, preferences, preparedRoute?.modelId),
            historyForNextTurn = nextPreview.prompt), text, documents)
    }

    private var latencyPreparationStart = 0L

    override suspend fun prepare(request: GenerationRequest) {
        preparedSend = null
        loadedLocalContext = null
        contextLimitRecovery.reset()
        latencyPreparationStart = System.nanoTime() / 1_000_000
        toolProgressReminder.start()
        interactionMode = request.interactionMode
        val initialSession = requireNotNull(store.getSession(request.sessionId)) { "生成会话不存在" }
        rollbackBaselineMessageIds = initialSession.messages.mapTo(mutableSetOf()) { it.id }.apply {
            remove(request.assistantMessageId)
        }
        val input = initialSession.messages.firstOrNull { it.id == request.userMessageId }
        if (input?.role == MessageRole.USER && input.name == null && !request.assistantMessageId.startsWith("ask_resume_"))
            sessionMailbox?.resetForUserInput(request.sessionId)
        branchService?.invoke()?.prepareWorkspace(request.sessionId)
        stateBoardRepository?.beginGeneration(request.sessionId, request.assistantMessageId, request.messageIdsToReplace)
        sshRuntime?.resumeOwner("agent:${request.sessionId}")
        val session = requireNotNull(store.getSession(request.sessionId)) { "生成会话不存在" }
        currentAssistantMessageId = request.assistantMessageId
        require(session.messages.any {
            it.id == assistantMessageId(request) && it.role == MessageRole.ASSISTANT
        }) { "生成目标消息不存在" }
        ui.setGenerating(true)
        ui.setStreamingTarget(assistantMessageId(request))
        activeToolBudget = readToolBudget()
        baselineTokens = consumedToolUsageInTurn(session.messages, request).tokens
        ensureAutomaticConsent(request, session.executionMode)
    }

    private suspend fun ensureAutomaticConsent(request: GenerationRequest, mode: String) {
        val consent = UnlimitedAutomationConsent(preferences)
        if (consent.requiresConfirmation(toolBudget(request).maxRounds == 0, mode)) {
            val confirmed = interactionStore?.awaitDecision(request.sessionId, GenerationInteractionKind.UNLIMITED_AUTO, request.interactionMode) == true
            if (!confirmed) throw CancellationException("用户未确认不限轮次全自动执行")
            consent.confirm()
        }
    }

    private suspend fun persistCurrentUserAttachments(request: GenerationRequest) {
        val saver = attachmentWorkspaceStore ?: return
        val session = store.getSession(request.sessionId) ?: return
        if (!session.options.toolsEnabled) return
        val user = session.messages.firstOrNull { it.id == request.userMessageId && it.role == MessageRole.USER } ?: return
        if (user.userImages.isNullOrEmpty() && user.userDocuments.isNullOrEmpty()) return
        if (!attachmentPersistenceAttempts.add(user.id)) return
        try {
            val saved = saver.save(session, user.userImages.orEmpty(), user.userDocuments.orEmpty())
            if (saved.imageReferences != user.userImageReferences || saved.documents != user.userDocuments.orEmpty())
                messageManager.persistUserAttachments(session.id, user, saved.imageReferences, saved.documents)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            InfinityLogger.diagnostic("generation.user_attachment_save_failed", mapOf("sessionId" to session.id, "messageId" to user.id))
        }
    }

    private suspend fun deliverSubagentCompletions(request: GenerationRequest, previousAssistantId: String? = null) {
        val bridge = subagentCompletions ?: return
        sessionMailbox?.stageInteractiveOutcomes(request.sessionId)
        val target = store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == assistantMessageId(request) }
        bridge.deliver(request.sessionId, store, messageManager,
            consumerAssistantId = previousAssistantId ?: target?.takeIf { it.isUnstartedCompletionPlaceholder() }?.id)
    }

    private fun nextRequestInstruction(): String = when {
        finalAnswerMode -> FINAL_ANSWER_INSTRUCTION.trimStart()
        emptyReplyReminder -> EMPTY_REPLY_INSTRUCTION
        toolProgressReminder.shouldRemind() -> PROGRESS_INSTRUCTION
        else -> ""
    }

    override suspend fun buildContext(request: GenerationRequest): GenerationPreparationOutcome {
        preparedSend = null
        if (latencyPreparationStart == 0L) latencyPreparationStart = System.nanoTime() / 1_000_000
        interactionMode = request.interactionMode
        deliverSubagentCompletions(request)
        runModeCheck?.invoke(request.sessionId)?.let { failure ->
            handlePreparationFailure(request, failure, null)
            return GenerationPreparationOutcome.Handled(failure)
        }
        persistCurrentUserAttachments(request)
        val storedUser = store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == request.userMessageId && it.role == MessageRole.USER }
        val turnMessages = store.getSession(request.sessionId)?.messages.orEmpty()
            .dropWhile { it.id != request.userMessageId }.drop(1).takeWhile { !it.startsNewUserTurn() }
        val hasPreviousAssistant = turnMessages.any { it.role == MessageRole.ASSISTANT && it.id != assistantMessageId(request) && it.id !in request.messageIdsToReplace }
        val originalOwner = turnContextMetadata(storedUser?.turnContext)?.assistantMessageId
        val regenerate = request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request) ||
            (originalOwner != null && originalOwner != request.assistantMessageId && !hasPreviousAssistant)
        val legacyResumption = storedUser?.turnContext == null && hasPreviousAssistant && !regenerate
        if (frozenTurnContext == null && replacementTurnContext == null && regenerate && storedUser != null)
            replacementTurnContext = storedUser.id to storedUser.turnContext
        val savedTurnContext = frozenTurnContext ?: if (regenerate) null else
            storedUser?.turnContext ?: if (legacyResumption) "" else null
        val reusedRetrieval = cachedRetrieval ?: savedTurnContext?.let {
            com.promenar.infinity.ui.chat.manager.ContextRetrieval("", emptyList(), "", emptyList(), null, "", emptyList())
        }
        if (reusedRetrieval == null) ui.replaceRagPhases(emptyList())
        val sendConfiguration = if (refreshingForSend || emptyReplyReminder) null else sendConfiguration()
        val stagedUserEdit = hasStagedUserEdit(request)
        var session = (store.getSession(request.sessionId) ?: error("生成会话不存在")).forReplacementContext(request)
        val savedConfiguration = turnContextMetadata(savedTurnContext)?.configuration
        val agent = agentRepository.getById(session.agentId)
        val agentConfig = configResolver.resolve(agent)
        val inference = savedConfiguration?.inferenceParams ?: session.inferenceParams.withDefaults(agentConfig.inferenceDefaults())
        val toolSession = if (savedConfiguration == null) session else session.copy(
            activeSkillIds = savedConfiguration.activeSkillIds ?: session.activeSkillIds,
            activeMcpServerIds = savedConfiguration.activeMcpServerIds ?: session.activeMcpServerIds,
        )
        val model = savedConfiguration?.modelId ?: session.modelId?.takeIf(String::isNotBlank)
            ?: agentConfig.modelId.takeIf(String::isNotBlank)
            ?: fallbackModelId().orEmpty()
        val effectiveRagOptions = session.ragOptions ?: RagOptions()
        val isBuiltinTurn = usesBuiltinPromptPaths(session.runMode)
        val turnBuiltinWorkspacePath = if (isBuiltinTurn) resolveBuiltinWorkspacePath(request.sessionId) else null
        val turnBuiltinPrivatePath = if (isBuiltinTurn) runCatching { builtinFiles?.privateWorkspacePath(request.sessionId) }.getOrNull() else null
        val turnBuiltinSkillsPath = if (isBuiltinTurn) resolveBuiltinUserSkillsPath() else null
        val params = ContextBuilderParams(
            sessionId = request.sessionId,
            stateExcludedMessageIds = request.messageIdsToReplace,
            excludedMessageIds = retrievalExclusions(request),
            content = userContent(request, session),
            assistantMsgId = assistantMessageId(request),
            session = session,
            ragOptions = effectiveRagOptions,
            onRagProgress = { stage, percentage, detail ->
                messageManager.updateMessageProgress(
                    request.sessionId,
                    assistantMessageId(request),
                    RagProgress(stage, percentage, detail),
                )
                ui.updateRagPhases {
                    val base = if (it.isEmpty()) defaultRagPhases() else it
                    updateRagProgress(base, stage, percentage, detail)
                }
            },
            agentSystemPrompt = agentConfig.systemPrompt.takeIf(String::isNotBlank),
            sessionCustomPrompt = session.customPrompt,
            turnConfiguration = savedConfiguration ?: com.promenar.infinity.ui.chat.manager.TurnConfigurationSnapshot(
                agentConfig.systemPrompt.takeIf(String::isNotBlank), session.customPrompt, model, inference, session.activeSkillIds, session.activeMcpServerIds,
            ),
            retrievalMode = com.promenar.infinity.data.rag.effectiveRetrievalMode(agent?.retrievalConfig, session.options.toolsEnabled),
            knowledgeCatalog = if (savedTurnContext == null && com.promenar.infinity.data.rag.effectiveRetrievalMode(agent?.retrievalConfig, session.options.toolsEnabled) != com.promenar.infinity.data.agent.AgentRetrievalMode.AUTO) {
                knowledge?.renderCatalog(session, com.promenar.infinity.data.rag.resolveEffectiveRagOptions(session.ragOptions, memoryPolicy = agentConfig.memoryPolicy)).orEmpty()
            } else "",
            agentMemoryPolicy = agentConfig.memoryPolicy,
            workspace = sessionWorkspace?.invoke(request.sessionId),
            mounts = visibleMounts(request.sessionId),
            builtinWorkspacePath = turnBuiltinWorkspacePath,
            builtinPrivateWorkspacePath = turnBuiltinPrivatePath,
            builtinUserSkillsPath = turnBuiltinSkillsPath,
        )
        val currentRuntime = if (savedTurnContext == null) {
            readRuntimeHostIdentity()?.snapshot(session.runMode, params.workspace)
        } else null
        val previousRuntime = currentRuntime?.let { previousRuntimeSnapshot(session.messages, request) }
        val turnId = request.userMessageId ?: generationTurnId(session, assistantMessageId(request))
        knowledge?.seed(session, turnId)
        val citationScope = knowledge?.citationContext(session.id, turnId)
        var routeTools: List<ProtocolTool> = emptyList()
        val initialSkillRevision = if (sendConfiguration == null) null else skillRevision()
        val preparation = try {
            routeGate.prepareWithRoute(model) { route ->
                prepareRouteContext(route)
                // Vertex 的多轮函数调用要求 thought signature 原样回传；夹具闭环前保持能力关闭。
                routeTools = if (route.supportsToolCalls) buildToolsOffMain(toolSession, route.modelId) else emptyList()
                val skills = scanSkills(params.workspace)
                val toolNames = routeTools.mapTo(linkedSetOf()) { it.function.name }
                val contextParams = params.copy(
                    runtimeModelId = requireNotNull(route.remoteModelId),
                    availableToolNames = toolNames,
                    availableSkills = skills.entries,
                    requestedSkills = if (savedTurnContext == null) requestedSkills(session, request.userMessageId, request.userContent, skills) else emptyList(),
                    cachedTurnContext = savedTurnContext,
                    modelContextTokens = PreparedPromptBudgetGate.resolveWindow(
                        session, PromptRequest(model = route.remoteModelId ?: model, messages = emptyList()), preferences, route.modelId, loadedLocalContext,
                    ).modelContextTokens,
                    cachedRetrieval = reusedRetrieval,
                    currentRuntime = currentRuntime,
                    previousRuntime = previousRuntime,
                )
                if (citationScope == null) contextBuilder.buildContext(contextParams) else withContext(citationScope) {
                    contextBuilder.buildContext(contextParams)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val failure = error.failureOrUnknown()
            handlePreparationFailure(request, failure, null)
            return GenerationPreparationOutcome.Handled(failure)
        }
        val (route, context) = when (preparation) {
            is ChatRoutePreparation.Failure -> {
                val providerFailure = preparation.failure
                val failure = providerFailure.toGenerationFailure()
                handlePreparationFailure(request, failure, providerFailure)
                return GenerationPreparationOutcome.Handled(failure)
            }
            is ChatRoutePreparation.Success -> preparation.route to preparation.context
        }
        ui.setProviderFailure(null)
        // 检索只依赖用户问题：首轮检索并把引用挂到首条回复上，后续工具轮次复用结果，不重复联网与检索。
        if (reusedRetrieval == null) {
            if (!context.hasPersistableRagContext()) {
                ui.replaceRagPhases(emptyList())
                messageManager.clearMessageRagState(request.sessionId, assistantMessageId(request))
            } else {
                ui.updateRagPhases { phases ->
                    val executed = phases.filter { it.status != PhaseStatus.PENDING }.map { it.id }.toSet()
                    phases.map { if (it.id in executed) it.copy(status = PhaseStatus.DONE) else it }
                }
            }
            context.toMessageRagUpdateOptions()?.let {
                messageManager.updateMessageContent(request.sessionId, assistantMessageId(request), "", it)
                messageManager.flushNonApprovalUpdatesNow(request.sessionId, assistantMessageId(request))
            }
            cachedRetrieval = context.retrieval
            knowledge?.seed(session, turnId, context.ragReferences)
        }
        val tools = routeTools
        preparedRoute = route
        preparedContext = context
        observedStateRevision = maxOf(observedStateRevision, context.stateBoardRevision, observedStateRevision(session, request))
        stateBoardRepository?.recordContextRead(request.sessionId, assistantMessageId(request), observedStateRevision)
        val currentProductionId = productionRepository?.get(request.sessionId)?.production?.id
        if (observedProductionId != currentProductionId) { observedProductionId = currentProductionId; observedProductionRevision = 0 }
        val contextProductionRevision = if (context.productionId == currentProductionId) context.productionRevision else 0
        observedProductionRevision = maxOf(observedProductionRevision, contextProductionRevision, observedProductionRevision(session, request, observedProductionId))
        if (currentProductionId != null) productionRepository?.recordContextRead(request.sessionId, assistantMessageId(request), observedProductionRevision, currentProductionId)
        preparedContextSummary = session.summary
        preparedTools = tools
        if (frozenTurnContext == null) {
            if (storedUser != null && !legacyResumption && storedUser.turnContext != context.turnContext) {
                messageManager.persistModelInputs(request.sessionId, storedUser.id, mapOf("turnContext" to context.turnContext))
            }
            frozenTurnContext = context.turnContext
            detectRuntimeHandoff(previousRuntime, currentRuntime)?.let { handoff ->
                AppDiagnostics.record("generation.runtime_handoff", mapOf(
                    "fromPlatform" to handoff.previous.platform,
                    "toPlatform" to handoff.current.platform,
                    "fromRunMode" to handoff.previous.runMode,
                    "toRunMode" to handoff.current.runMode,
                    "deviceChanged" to handoff.deviceChanged,
                ))
            }
        }
        val target = store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == assistantMessageId(request) }
        if (target != null && (target.requestInstruction == null || target.id in unsentInstructionIds)) {
            val instruction = nextRequestInstruction()
            if (target.requestInstruction != instruction)
                messageManager.persistModelInputs(request.sessionId, target.id, mapOf("requestInstruction" to instruction))
            unsentInstructionIds += target.id
        }
        if (target != null && target.modelId != route.modelId)
            messageManager.persistModelInputs(request.sessionId, target.id, mapOf("modelId" to route.modelId))
        val storedSession = store.getSession(request.sessionId) ?: error("生成会话不存在")
        session = storedSession.forReplacementContext(request)
        val systemPrompt = replaceHistorySummary(
            context.finalSystemPrompt,
            session.summary,
            preparedContextSummary,
            includeRecallHint = canRecallHistorySummary(session, tools.mapTo(linkedSetOf()) { it.function.name }),
        )
        val rawPrompt = PromptRequest(
            messages = buildMessagesWithMedia(
                session,
                systemPrompt,
                request.userMessageId,
                request.messageIdsToReplace,
                route.modelId,
            ),
            model = requireNotNull(route.remoteModelId),
            temperature = inference.temperature,
            topP = inference.topP,
            maxTokens = inference.maxTokens,
            frequencyPenalty = inference.frequencyPenalty,
            presencePenalty = inference.presencePenalty,
            topK = inference.topK,
            repetitionPenalty = inference.repetitionPenalty,
            reasoningEffort = inference.resolvedReasoningEffort,
            tools = tools.ifEmpty { null },
            // 收尾轮仍声明工具（历史中的调用需要它们才能被部分协议解析），但禁止再发起调用。
            toolChoice = if (finalAnswerMode) ProtocolToolChoice.NONE else ProtocolToolChoice.AUTO,
            stream = true,
        )
        val prompt = fitLocalImages(session, rawPrompt, route.modelId)
        val exactLocalVision = route.useLocalProvider && (contextLimitRecovery.useExactImageRecovery || prompt.messages.any { !it.imageUrls.isNullOrEmpty() })
        val hasFullContextDocuments = session.messages.firstOrNull { it.id == request.userMessageId }
            ?.userDocuments.orEmpty().any { it.workspaceReference == null || it.inlineInCurrentTurn } || prompt.messages.any { !it.documentData.isNullOrEmpty() }
        val window = PreparedPromptBudgetGate.resolveWindow(session, prompt, preferences, route.modelId, loadedLocalContext)
        val floor = compactionPipeline.inputFloor(session, prompt, window, route.modelId)
        if ((floor.exceeded && !exactLocalVision) || (hasFullContextDocuments && window.inputBudgetTokens == null)) {
            val failure = if (floor.exceeded) floor.failure(hasFullContextDocuments) else GenerationFailure(
                GenerationFailureCode.CONTEXT_LIMIT, mapOf(
                    GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "UNKNOWN_WINDOW",
                    GenerationFailure.KEY_REQUIRED_TOKENS to floor.tokens.toString(),
                    GenerationFailure.KEY_AVAILABLE_TOKENS to "0",
                    GenerationFailure.KEY_FULL_CONTEXT_DOCUMENTS to hasFullContextDocuments.toString(),
                ))
            handleDocumentBudgetFailure(request, failure)
            return GenerationPreparationOutcome.Handled(failure)
        }
        val compacted = if (refreshingForSend) {
            compactionPipeline.preview(session, prompt.copy(messages = offloadToolResults(request.sessionId, prompt.messages)), route.modelId)
        } else compactContext(request, storedSession, prompt, systemPrompt, anchorBeforeMessageId = request.userMessageId)
        compacted.blockedFloor?.takeUnless { exactLocalVision }?.let { blocked ->
            val failure = blocked.failure(hasFullContextDocuments)
            handleDocumentBudgetFailure(request, failure)
            return GenerationPreparationOutcome.Handled(failure)
        }
        val budgetedPrompt = compacted.prompt
        val budgetDecision = PreparedPromptBudgetGate.evaluate(
            store.getSession(request.sessionId) ?: session,
            budgetedPrompt,
            preferences,
            hasFullContextDocuments,
            route.modelId,
            loadedLocalContext,
        )
        if (budgetDecision is ContextBudgetDecision.Blocked && !exactLocalVision) {
            val failure = GenerationFailure(
                code = GenerationFailureCode.CONTEXT_LIMIT,
                formatArgs = mapOf(
                    GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "TOTAL_INPUT",
                    GenerationFailure.KEY_REQUIRED_TOKENS to budgetDecision.requiredTokens.toString(),
                    GenerationFailure.KEY_AVAILABLE_TOKENS to budgetDecision.availableTokens.toString(),
                    GenerationFailure.KEY_FULL_CONTEXT_DOCUMENTS to hasFullContextDocuments.toString(),
                ),
                technical = "full-context budget blocked: reason=${budgetDecision.reason}, " +
                    "required=${budgetDecision.requiredTokens}, available=${budgetDecision.availableTokens}",
            )
            handleDocumentBudgetFailure(request, failure)
            return GenerationPreparationOutcome.Handled(failure)
        }
        preparedPrompt = budgetedPrompt
        // MCP 发现结果有独立的更新来源，运行时没有可核对的修订号。
        if (sendConfiguration != null && initialSkillRevision != null && initialSkillRevision == skillRevision() &&
            toolSession.activeMcpServerIds.isEmpty() &&
            params.session.copy(messages = emptyList(), summary = null, stats = null) ==
            storedSession.copy(messages = emptyList(), summary = null, stats = null)
        ) {
            preparedSend = PreparedSend(
                request, assistantMessageId(request), storedSession, stagedUserEdit, agent, model,
                sendConfiguration, initialSkillRevision, params.workspace, params.mounts,
            )
        }
        return GenerationPreparationOutcome.Ready
    }

    private fun matchesPreparedSession(ready: PreparedSend): Boolean {
        val current = store.getSession(ready.request.sessionId) ?: return false
        val previous = ready.session
        if (current === previous) return true
        if (current.copy(messages = previous.messages) != previous || current.messages.size != previous.messages.size) return false
        return previous.messages.indices.all { index ->
            val before = previous.messages[index]
            val after = current.messages[index]
            before == after || (before.id == ready.assistantId &&
                before.copy(tokens = after.tokens, citations = after.citations, toolCalls = before.toolCalls.orEmpty()) ==
                after.copy(toolCalls = after.toolCalls.orEmpty()))
        }
    }

    private suspend fun reusableSendRoute(request: GenerationRequest, ready: PreparedSend): ChatProviderRoute? {
        if (ready.request != request || ready.assistantId != assistantMessageId(request) || emptyReplyReminder) return null

        fun matchesSnapshot(): Boolean =
            matchesPreparedSession(ready) && hasStagedUserEdit(request) == ready.stagedUserEdit &&
                sendConfiguration() == ready.configuration && skillRevision() == ready.skillRevision

        if (!matchesSnapshot()) return null
        val previousRoute = preparedRoute ?: return null
        val checkedRoute = (routeGate.prepare(ready.model) { Unit } as? ChatRoutePreparation.Success)?.route ?: return null
        deliverSubagentCompletions(request)
        if (agentRepository.getById(ready.session.agentId) != ready.agent ||
            sessionWorkspace?.invoke(request.sessionId) != ready.workspace ||
            visibleMounts(request.sessionId) != ready.mounts ||
            runModeCheck?.invoke(request.sessionId) != null
        ) return null
        if (checkedRoute.copy(client = null) != previousRoute.copy(client = null) || !matchesSnapshot()) return null
        if (ready.assistantId in unsentInstructionIds &&
            ready.session.messages.firstOrNull { it.id == ready.assistantId }?.requestInstruction != nextRequestInstruction()
        ) return null
        return checkedRoute
    }

    override suspend fun recoverContextLimit(request: GenerationRequest, failure: GenerationFailure,
        beforeRetry: suspend () -> Unit): Boolean {
        preparedSend = null
        val prompt = preparedPrompt
        if (ContextLimitRecovery.isNativeOverflow(failure)) {
            loadedLocalContext = (failure.cause as com.promenar.infinity.data.local.inference.LocalPromptException)
                .result.contextSize.toInt()
        }
        if (prompt != null && contextLimitRecovery.evictOldestImage(failure, prompt)) {
            beforeRetry()
            return true
        }
        return contextLimitRecovery.attempt(failure, compactionTurnState.historySummaryAttempted) {
            recoverContextLimit(request, beforeRetry, ContextLimitRecovery.isNativeOverflow(failure))
        }
    }

    private suspend fun recoverContextLimit(
        request: GenerationRequest, beforeRetry: suspend () -> Unit, nativeOverflow: Boolean,
    ): Boolean {
        val session = store.getSession(request.sessionId) ?: return false
        val prompt = preparedPrompt ?: return false
        val window = PreparedPromptBudgetGate.resolveWindow(session, prompt, preferences, preparedRoute?.modelId, loadedLocalContext)
        // 服务端已拒绝本地口径，补救前清除基线，避免沿用失配的实际输入。
        sessionManager.updateContextUsageBaseline(request.sessionId, null)
        val uncalibrated = store.getSession(request.sessionId) ?: return false
        val floor = compactionPipeline.inputFloor(uncalibrated, prompt, window, preparedRoute?.modelId)
        val available = window.inputBudgetTokens ?: return false
        if ((!nativeOverflow && floor.exceeded) || historyCompactionCandidates(uncalibrated.messages, request.userMessageId, 1).isEmpty()) return false
        val failedTokens = PromptUsageCalibration.estimate(uncalibrated, prompt, preparedRoute?.modelId)
        val budget = maxOf(floor.tokens.toLong(), minOf(available * 4 / 5, failedTokens.toLong() * 3 / 4)).toInt()
        beforeRetry()
        val reset = store.getSession(request.sessionId) ?: return false
        val result = compactContext(
            request, reset, prompt, preparedContext?.finalSystemPrompt.orEmpty(),
            anchorBeforeMessageId = request.userMessageId, manual = true, recoveryBudget = budget,
        )
        return if (nativeOverflow) result.summarizedTurns > 0 && !result.summaryFailed
        else ContextLimitRecovery.meetsRecoveryBudget(result, budget)
    }

    override suspend fun stream(request: GenerationRequest, attempt: Int): Flow<GenerationChunk> {
        // 每个新构建的上下文只能用于一次发送。同轮重试沿用 attempt，但标记已经消费。
        val ready = preparedSend
        preparedSend = null
        val reusableRoute = ready?.let { reusableSendRoute(request, it) }
        if (reusableRoute != null) {
            preparedRoute = reusableRoute
        } else {
            refreshingForSend = true
            val refreshed = try { buildContext(request) } finally { refreshingForSend = false }
            if (refreshed is GenerationPreparationOutcome.Handled)
                return kotlinx.coroutines.flow.flowOf(GenerationChunk.Failure(refreshed.failure))
        }
        val route = requireNotNull(preparedRoute) { "生成路由尚未准备完成" }
        prepareRouteContext(route)
        val prepared = requireNotNull(preparedPrompt) { "生成请求尚未准备完成" }
        // 每次真正发起请求前都要重新校验工作区媒体。
        val mediaPrompt = if (mediaContextLoader == null) prepared else {
            val currentSession = store.getSession(request.sessionId)
                ?: com.promenar.infinity.data.model.Session(request.sessionId, "")
            prepared.copy(messages = mediaContextLoader.attach(currentSession, prepared.messages, route.modelId))
        }
        val currentSession = store.getSession(request.sessionId) ?: error("生成会话不存在")
        val prompt = fitLocalImages(currentSession, mediaPrompt, route.modelId)
        val exactLocalVision = route.useLocalProvider && (contextLimitRecovery.useExactImageRecovery || prompt.messages.any { !it.imageUrls.isNullOrEmpty() })
        val finalHasDocuments = prompt.messages.any { !it.documentData.isNullOrEmpty() } ||
            currentSession.messages.firstOrNull { it.id == request.userMessageId }?.userDocuments.orEmpty().any { it.workspaceReference == null || it.inlineInCurrentTurn }
        val finalBudget = PreparedPromptBudgetGate.evaluate(currentSession, prompt, preferences,
            finalHasDocuments, route.modelId, loadedLocalContext)
        if (finalBudget is ContextBudgetDecision.Blocked && !exactLocalVision) {
            val failure = GenerationFailure(code = GenerationFailureCode.CONTEXT_LIMIT, formatArgs = mapOf(
                GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "TOTAL_INPUT",
                GenerationFailure.KEY_REQUIRED_TOKENS to finalBudget.requiredTokens.toString(),
                GenerationFailure.KEY_AVAILABLE_TOKENS to finalBudget.availableTokens.toString(),
                GenerationFailure.KEY_FULL_CONTEXT_DOCUMENTS to finalHasDocuments.toString(),
            ), technical = "media budget blocked before request: ${finalBudget.reason}")
            handleDocumentBudgetFailure(request, failure)
            return kotlinx.coroutines.flow.flowOf(GenerationChunk.Failure(failure))
        }
        // 准备与最终预算都通过、用户消息不会再被回滚后才结清队列发送租约；页面已切走或销毁时仍由应用级运行时完成。
        // 之前的失败路径由 releaseToolResources 按用户消息是否存在确认或撤回。
        composerQueueStore?.acceptForUser(request.sessionId, request.userMessageId)
        preparedPrompt = prompt
        if (!route.useLocalProvider) {
            awaitTailnet(route)?.let { failure -> return kotlinx.coroutines.flow.flowOf(GenerationChunk.Failure(failure)) }
        }
        unsentInstructionIds.remove(assistantMessageId(request))
        emptyReplyReminder = false
        logPrefixDiagnostic(platformGenerationDiagnostics(),
            { mainPromptPrefixTracker.observe(request.sessionId, prompt) }, InfinityLogger::log,
            dispatcher = toolBuildDispatcher)
        val traceId = java.util.UUID.randomUUID().toString()
        val trace = com.promenar.infinity.data.remote.ModelLatencyTrace(
            latencyPreparationStart.takeIf { it > 0 } ?: System.nanoTime() / 1_000_000,
            { System.nanoTime() / 1_000_000 },
        ) { stage, elapsed ->
            InfinityLogger.diagnostic("generation.latency", mapOf(
                "sessionId" to request.sessionId, "targetId" to assistantMessageId(request), "traceId" to traceId, "attempt" to attempt,
                "stage" to stage, "elapsedMs" to elapsed, "monotonicMs" to System.nanoTime() / 1_000_000,
            ))
        }
        latencyPreparationStart = 0L
        val source = if (route.useLocalProvider) {
            localProviderFactory(prompt.model).sendPrompt(route.config?.let { prompt.withModelReasoning(it) } ?: prompt)
        } else {
            val client = requireNotNull(route.client) { "Router 成功但未创建云端请求客户端" }
            client.sendStream(
                StreamTextParams(
                    messages = prompt.messages,
                    model = prompt.model,
                    temperature = prompt.temperature,
                    topP = prompt.topP,
                    maxOutputTokens = prompt.maxTokens,
                    frequencyPenalty = prompt.frequencyPenalty,
                    presencePenalty = prompt.presencePenalty,
                    topK = prompt.topK,
                    repetitionPenalty = prompt.repetitionPenalty,
                    reasoningEffort = prompt.reasoningEffort,
                    streamTimeout = prompt.streamTimeout,
                    tools = preparedTools.associateBy { it.function.name },
                    toolChoice = prompt.toolChoice,
                ),
                StreamConfig(sessionId = request.sessionId, latencyTrace = trace),
            )
        }
        val recorder = RequestInputUsageRecorder(currentSession, prompt, route.modelId) { baseline ->
            sessionManager.updateContextUsageBaseline(request.sessionId, baseline)
        }
        return kotlinx.coroutines.flow.channelFlow {
            val streamJob = checkNotNull(coroutineContext[kotlinx.coroutines.Job])
            activeProviderStream.set(streamJob)
            try {
                if (providerCancelled.get()) streamJob.cancel()
                streamJob.ensureActive()
                recorder.start()
                source.mapNotNull { chunk ->
                    if (chunk is StreamChunk.Usage) recorder.observe(chunk.usage)
                    val mapped = toGenerationChunk(chunk)?.let { mapped ->
                        if (mapped !is GenerationChunk.Failure || mapped.failure.code != GenerationFailureCode.CONTEXT_LIMIT) mapped else
                            mapped.copy(failure = mapped.failure.copy(formatArgs = mapped.failure.formatArgs + mapOf(
                                GenerationFailure.KEY_REQUIRED_TOKENS to PromptUsageCalibration.estimate(
                                    store.getSession(request.sessionId) ?: currentSession, prompt, route.modelId).toString(),
                                GenerationFailure.KEY_AVAILABLE_TOKENS to (PreparedPromptBudgetGate.resolveWindow(currentSession, prompt, preferences, route.modelId, loadedLocalContext).inputBudgetTokens ?: 0).toString(),
                                GenerationFailure.KEY_FULL_CONTEXT_DOCUMENTS to finalHasDocuments.toString(),
                            )))
                    }
                    mapped?.also {
                        if (it is GenerationChunk.Text) {
                            if (it.content.isNotEmpty()) trace.firstVisible()
                            toolProgressReminder.onUserFacingText(it.content)
                        }
                    }
                }.collect { send(it) }
            } catch (failed: com.promenar.infinity.domain.generation.GenerationFailedException) {
                if (!ContextLimitRecovery.isNativeOverflow(failed.failure)) throw failed
                val failure = failed.failure.copy(formatArgs = failed.failure.formatArgs +
                    (GenerationFailure.KEY_FULL_CONTEXT_DOCUMENTS to finalHasDocuments.toString()))
                val native = failure.cause as com.promenar.infinity.data.local.inference.LocalPromptException
                InfinityLogger.diagnostic("generation.local_context_overflow", mapOf(
                    "sessionId" to request.sessionId, "messageId" to assistantMessageId(request),
                    "promptTokens" to native.result.promptTokens, "requiredTokens" to native.result.requiredTokens,
                    "contextSize" to native.result.contextSize, "imageCount" to native.imageCount,
                ))
                throw com.promenar.infinity.domain.generation.GenerationFailedException(failure)
            } finally {
                activeProviderStream.compareAndSet(streamJob, null)
            }
        }.buffer(0)
    }

    /**
     * 接口在 tailnet 内且内置 Tailscale 未接入时等待接入（用户发送视为主动重试，忽略失败退避）；
     * 等待期间通过 [GenerationUiPort.setTailnetWait] 展示进度。接入失败返回失败，请求不发出。
     */
    private suspend fun awaitTailnet(route: ChatProviderRoute): GenerationFailure? {
        val gate = tailnetGate ?: return null
        var waited = false
        val result = try {
            gate.await(route.endpointHost, force = true) { progress ->
                waited = true
                ui.setTailnetWait(TailnetWaitState.Waiting(progress))
            }
        } catch (error: Throwable) {
            if (waited) ui.setTailnetWait(null)
            throw error
        }
        when (result) {
            is com.promenar.infinity.data.tailnet.TailnetConnectResult.Ready -> {
                if (waited) ui.setTailnetWait(if (result.waited) TailnetWaitState.Connected else null)
                return null
            }
            com.promenar.infinity.data.tailnet.TailnetConnectResult.NotRequired -> {
                if (waited) ui.setTailnetWait(null)
                return null
            }
            is com.promenar.infinity.data.tailnet.TailnetConnectResult.Unavailable -> {
                if (waited) ui.setTailnetWait(null)
                return GenerationFailure(
                    code = GenerationFailureCode.TAILNET_UNAVAILABLE,
                    formatArgs = mapOf(GenerationFailure.KEY_TAILNET_REASON to result.reason.name),
                    technical = "tailnet unavailable before request: reason=${result.reason}",
                )
            }
        }
    }

    override fun knownToolNames(request: GenerationRequest): Set<String> =
        preparedTools.mapTo(linkedSetOf()) { it.function.name }

    override suspend fun normalize(request: GenerationRequest, snapshot: GenerationSnapshot): GenerationSnapshot {
        val calls = snapshot.toolCalls.map { ToolCall(it.id, it.name, it.arguments) }
        val normalized = contentStrategy.normalize(snapshot.content, calls)
        if (normalized.syntheticSteps.isNotEmpty()) {
            // 基于最新视图追加，避免覆盖上一轮工具调用尚未刷入 store 的执行步骤。
            messageManager.updateFromLatest(request.sessionId, assistantMessageId(request)) { current ->
                UpdateMessageOptions(executionSteps = current.executionSteps.orEmpty() + normalized.syntheticSteps)
            }
        }
        return snapshot.copy(content = normalized.content)
    }

    override suspend fun finalizeStream(request: GenerationRequest, snapshot: GenerationSnapshot): GenerationSnapshot {
        val current = snapshot.toolCalls.map { ToolCall(it.id, it.name, it.arguments) }
        if (current.isNotEmpty()) return snapshot
        if (snapshot.content.isBlank()) return snapshot
        val fallback = contentStrategy.extractFallbackToolCalls(snapshot.content)
        if (fallback.isEmpty()) return snapshot
        // 文本 fallback 仅用于兼容展示清理；没有 Provider Completed IDs，绝不能转为可执行调用。
        return snapshot.copy(
            content = contentStrategy.stripToolCallMarkup(snapshot.content),
        )
    }

    override suspend fun restoreContextSnapshot(request: GenerationRequest, snapshot: GenerationSnapshot) {
        val current = store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == assistantMessageId(request) }
            ?: error("重试回复不存在")
        messageManager.restoreModelReply(request.sessionId, current.id, current.copy(
            content = snapshot.content, reasoning = snapshot.reasoning.takeIf(String::isNotBlank),
            thoughtSignature = snapshot.reasoningReplay, toolCalls = snapshot.toolCalls.map { ToolCall(it.id, it.name, it.arguments) },
            citations = snapshot.citations.map { com.promenar.infinity.data.model.Citation(it.title, it.url, it.source) },
            tokens = mainAndSummaryUsage(request, snapshot), isError = snapshot.failure != null,
            errorMessage = snapshot.failure?.let(GenerationFailureCodec::encode),
        ))
        if (snapshot.failure != null) {
            ui.setFailureSurface(GenerationFailureSurface.INLINE_MESSAGE)
            ui.setError(snapshot.failure)
        }
    }

    override suspend fun persist(request: GenerationRequest, snapshot: GenerationSnapshot) {
        val calls = snapshot.toolCalls.map { ToolCall(it.id, it.name, it.arguments) }
        val failureEnvelope = snapshot.failure?.let(GenerationFailureCodec::encode)
        // 流式正文统一由 ChatGenerationRunner -> GenerationEvent.SnapshotChanged 单通道合批写入 GenerationPresentationStore，
        // 消除逐 chunk 双写；仅在发生错误时同步回传结构化错误以保留直接调用 persist 的单测契约。
        if (snapshot.failure != null) {
            ui.setFailureSurface(GenerationFailureSurface.INLINE_MESSAGE)
            ui.setError(snapshot.failure)
        }
        messageManager.updateMessageContent(
            request.sessionId,
            assistantMessageId(request),
            snapshot.content,
            UpdateMessageOptions(
                reasoning = snapshot.reasoning.ifBlank { null },
                thoughtSignature = snapshot.reasoningReplay,
                tokens = mainAndSummaryUsage(request, snapshot),
                toolCalls = calls.takeIf { it.isNotEmpty() },
                clearToolCalls = calls.isEmpty(),
                citations = snapshot.citations.map {
                    com.promenar.infinity.data.model.Citation(it.title, it.url, it.source)
                }.takeIf { it.isNotEmpty() },
                isError = snapshot.failure?.let { true },
                errorMessage = failureEnvelope,
                clearError = snapshot.failure == null,
            ),
        )
    }

    override suspend fun recordTaskUsage(request: GenerationRequest, snapshot: GenerationSnapshot) {
        mainSpentTokens += snapshot.totalTokens
        val usage = mainAndSummaryUsage(request, snapshot)
        messageManager.updateFromLatest(request.sessionId, assistantMessageId(request)) {
            UpdateMessageOptions(tokens = usage)
        }
    }

    private fun mainAndSummaryUsage(request: GenerationRequest, snapshot: GenerationSnapshot): TokenUsage {
        val existing = store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == assistantMessageId(request) }?.tokens
            ?: TokenUsage()
        fun add(a: Int, b: Int) = (a.toLong() + b).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return existing.copy(
            input = add(snapshot.inputTokens, existing.summaryInput),
            output = add(snapshot.outputTokens, existing.summaryOutput),
            total = add(snapshot.totalTokens, existing.summaryTotal),
            estimated = snapshot.tokensEstimated || existing.summaryEstimated,
            cacheReadInput = snapshot.cacheReadInputTokens,
            cacheWriteInput = snapshot.cacheWriteInputTokens,
            cacheWriteLongTtlInput = snapshot.cacheWriteLongTtlInputTokens,
            reasoningOutput = snapshot.reasoningOutputTokens,
            timing = snapshot.timing?.let {
                com.promenar.infinity.data.model.GenerationTimingRecord(it.requestStartedAt, it.firstOutputAt, it.endedAt)
            } ?: existing.timing,
        )
    }

    private suspend fun recordSummaryUsage(request: GenerationRequest, usage: TokenUsage) {
        summarySpentTokens += usage.total
        summaryUsageEstimated = summaryUsageEstimated || usage.estimated
        val message = if (manualCompaction) null else store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == assistantMessageId(request) }
        if (message == null) {
            // 没有助手消息的手动任务将费用写入既有摘要账本，不创建会话占位消息。
            val record = RolledBackSummaryUsageRecord(
                messageId = "manual-summary-${java.util.UUID.randomUUID()}",
                sessionId = request.sessionId,
                modelId = preparedRoute?.modelId ?: preparedPrompt?.model.orEmpty(),
                usage = usage,
                createdAt = System.currentTimeMillis(),
            )
            RolledBackSummaryUsageStore(preferences).preserveBeforeDiscard(listOf(record)) {}
            return
        }
        val existing = message.tokens ?: TokenUsage()
        fun add(a: Int, b: Int) = (a.toLong() + b).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val combined = existing.copy(
            input = add(existing.input, usage.input), output = add(existing.output, usage.output), total = add(existing.total, usage.total),
            estimated = existing.estimated || usage.estimated,
            summaryInput = add(existing.summaryInput, usage.input), summaryOutput = add(existing.summaryOutput, usage.output),
            summaryTotal = add(existing.summaryTotal, usage.total), summaryEstimated = existing.summaryEstimated || usage.estimated,
        )
        messageManager.updateMessageContent(request.sessionId, assistantMessageId(request), message.content, UpdateMessageOptions(tokens = combined))
        messageManager.flushNonApprovalUpdatesNow(request.sessionId, assistantMessageId(request))
    }

    /** 子代理用量计入父会话本轮：并入助手消息的附加用量，不计入主模型的速度统计。 */
    private suspend fun recordSubagentUsage(request: GenerationRequest) {
        val usage = subagentUsage?.drain(request.sessionId) ?: return
        // 取出即结算：写入在不可取消区内完成，取消不会让同一笔用量被重复计入。
        try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { recordSummaryUsage(request, usage) }
        } catch (error: Exception) {
            InfinityLogger.logError("[GenerationRuntime] 子代理用量写入失败", error)
        }
    }

    override fun additionalTokenUsage(request: GenerationRequest): GenerationToolUsage =
        GenerationToolUsage(tokens = summarySpentTokens, tokensEstimated = summaryUsageEstimated)

    override suspend fun handleTools(
        request: GenerationRequest,
        toolCalls: List<GenerationToolCall>,
    ): GenerationToolDecision {
        val queue = composerQueueStore?.observe(request.sessionId)
        val decision = withRetrievalExclusions(request.sessionId, retrievalExclusions(request)) {
            if (queue == null) handleToolRound(request, toolCalls) else
                withContext(com.promenar.infinity.data.exec.SteeringContext(queue)) { handleToolRound(request, toolCalls) }
        }
        if (toolCalls.isNotEmpty() && decision == GenerationToolDecision.CONTINUE) toolProgressReminder.onToolsCompleted()
        return decision
    }

    private suspend fun handleToolRound(
        request: GenerationRequest,
        toolCalls: List<GenerationToolCall>,
    ): GenerationToolDecision {
        val session = store.getSession(request.sessionId) ?: error("生成会话不存在")
        messageManager.flushGenerationTerminal(request.sessionId, assistantMessageId(request))
        settleQuestionResumption(request)
        val allCalls = toolCalls.map { ToolCall(it.id, it.name, it.arguments) }.distinctBy { it.id }
        if (kotlinx.coroutines.currentCoroutineContext()[com.promenar.infinity.data.exec.SteeringContext]?.pending() == true) {
            toolExecutor.rejectTools(request.sessionId, assistantMessageId(request), allCalls, "用户插入了新消息，此调用未执行。")
            return GenerationToolDecision.CONTINUE
        }
        val (asyncCalls, calls) = allCalls.partition { it.name in interactiveToolNames && hasAsyncInteractiveWait(it.arguments) }
        val blockingName = listOf(BranchLimits.TOOL_NAME, AskUserLimits.TOOL_NAME, SecretIoLimits.REQUEST_TOOL_NAME)
            .firstOrNull { name -> calls.any { it.name == name } }
        val isolated = com.promenar.infinity.startup.StartupWriteBarrier.isSubsystemIsolated(
            com.promenar.infinity.startup.StartupSubsystem.TOOL_LEDGER)
        val currentTools = if ((asyncCalls.isNotEmpty() || blockingName != null) && !isolated &&
            request.interactionMode == com.promenar.infinity.domain.generation.GenerationInteractionMode.INTERACTIVE
        ) buildToolsOffMain(session) else emptyList()
        fun available(name: String): ProtocolTool? {
            val advertised = preparedTools.singleOrNull { it.function.name == name }
            return currentTools.singleOrNull { it.function.name == name && it == advertised }
        }

        if (blockingName != null) {
            toolRounds++
            // 取消后的保密调用须有专属失败回执，其他阻塞交互仍保持原有批次优先级。
            if (blockingName != SecretIoLimits.REQUEST_TOOL_NAME && !isolated && secretInputLedger != null &&
                hasCancelledSecretInputInCurrentTurn(session.messages)) {
                allCalls.filter { it.name == SecretIoLimits.REQUEST_TOOL_NAME }.forEach { call ->
                    persistInteractionBatch(request, listOf(call), call.name, null, isolated)
                }
            }
            val result = persistInteractionBatch(request, allCalls, blockingName, available(blockingName), isolated)
            if (!result.blocking) return GenerationToolDecision.CONTINUE
            store.updateSession(request.sessionId) {
                it.copy(approvalRequest = null, loopStatus = com.promenar.infinity.data.model.LoopStatus.WAITING_FOR_INPUT)
            }
            commitReplacement(request)
            ui.setGenerating(false)
            return if (blockingName == BranchLimits.TOOL_NAME) GenerationToolDecision.WAIT_FOR_APPROVAL
                else GenerationToolDecision.WAIT_FOR_INPUT
        }
        val normalizedAsyncCalls = asyncCalls.mapNotNull { call ->
            persistInteractionBatch(request, listOf(call), call.name, available(call.name), isolated).normalizedCall
        }.associateBy { it.id }
        if (calls.isEmpty()) {
            toolRounds++
            return GenerationToolDecision.CONTINUE
        }
        ensureAutomaticConsent(request, session.executionMode.ifEmpty { "workspace" })
        if (com.promenar.infinity.startup.StartupWriteBarrier.isSubsystemIsolated(com.promenar.infinity.startup.StartupSubsystem.TOOL_LEDGER)) {
            toolRounds++
            try {
                toolExecutor.executeTools(request.sessionId, assistantMessageId(request), calls, preparedTools = preparedTools)
            } finally { recordSubagentUsage(request) }
            return GenerationToolDecision.CONTINUE
        }
        val preparedByName = preparedTools.groupBy { it.function.name }
        val configPreflights = calls.filter { it.name == com.promenar.infinity.domain.agentconfig.AgentConfigTools.WRITE }
            .associate { call -> call.id to (agentConfigService?.invoke()?.preflight(session, call.arguments)
                ?: com.promenar.infinity.data.agentconfig.AgentConfigPreflight(error = "配置工具不可用")) }
        val invalidConfigCalls = configPreflights.filterValues { it.error != null }.keys
        val targets = calls.associate { call ->
            val tool = preparedByName[call.name]?.singleOrNull()
            call.id to tool?.let { if (call.name == com.promenar.infinity.domain.agentconfig.AgentConfigTools.WRITE) {
                configPreflights[call.id]?.target
            } else if (call.name == "request_knowledge_access") {
                val args = (com.promenar.infinity.domain.tool.ToolArgumentsValidator().validate(call.arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
                knowledge?.approvalTarget(session.id, args)
            } else if (call.name == "production_update") {
                val args = (com.promenar.infinity.domain.tool.ToolArgumentsValidator().validate(call.arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
                val ops = args?.get("operations") as? kotlinx.serialization.json.JsonArray
                val reason = args?.let {
                    runCatching { com.promenar.infinity.data.production.ProductionLockApprovalPlanner.extractReason(it) }.getOrDefault("")
                }.orEmpty()
                ops?.let {
                    productionRepository?.preflightLockApproval(session.id, assistantMessageId(request), it, reason)
                        ?.authorizationTarget
                }
            } else if (call.name == "comfy_run_workflow") {
                val args = (com.promenar.infinity.domain.tool.ToolArgumentsValidator().validate(call.arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
                args?.let { validArgs ->
                    comfyRepository?.let { repo ->
                        com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner
                            .analyze(repo, validArgs)?.authorizationTarget
                    }
                }
            } else branchService?.invoke()?.approvalTarget(session, call.name, call.arguments) ?: if (platformToolTarget != null) platformToolTarget.invoke(session, it, call.arguments)
                else resolveSharedSessionToolTarget(session, it, call.arguments, workspaceRepository, externalFolders, sshRuntime?.hostStore, sshRuntime?.let { runtime -> runtime::sessionHost }, builtinFiles = builtinFiles, sftpRuntime = sshRuntime) }
        }
        // 平台适配器已将预检快照序列化为审批目标，明确拒绝的申请直接落失败回执。
        val deniedKnowledgeCalls = calls.filter { it.name == "request_knowledge_access" }.mapNotNull { call ->
            val preview = targets[call.id]?.let { target ->
                runCatching {
                    com.promenar.infinity.data.model.json.decodeFromString(
                        com.promenar.infinity.data.knowledge.KnowledgeAccessPreview.serializer(), target,
                    )
                }.getOrNull()
            }
            if (preview?.allowed == false) call.id to (preview.reason ?: "知识库访问未获有效授权") else null
        }.toMap()
        val mode = com.promenar.infinity.domain.model.ExecutionModeCodec.parseOrWorkspace(session.executionMode)
        val turnId = request.userMessageId ?: generationTurnId(session, assistantMessageId(request))
        knowledge?.seed(session, turnId)
        val usesLinux = session.runMode.effectiveForPlatform() == com.promenar.infinity.domain.model.SessionRunMode.LINUX
        // 毁灭性根目录命令两档模式均硬拦截，不进入审批卡，直接由执行器落账返回结构化拒绝。
        val catastrophicBlockedIds = calls.filter { call ->
            com.promenar.infinity.domain.tool.ToolExecutionPolicy.catastrophicBlock(call.name, call.arguments, usesLinux) != null
        }.mapTo(mutableSetOf()) { it.id }
        val grantCategories = calls.associate { call ->
            call.id to if (call.id in catastrophicBlockedIds) null else com.promenar.infinity.domain.tool.ToolExecutionPolicy.grantCategory(
                mode, call.name, preparedByName[call.name]?.singleOrNull()?.risk ?: contentStrategy.riskForTool(call.name),
                call.arguments, targets[call.id], usesLinux = usesLinux,
            )
        }
        // 授权在本轮判定时取快照，执行中到期不改变已经准入的调用。
        val timedGrantTargets = calls.filter { call ->
            call.id !in catastrophicBlockedIds &&
                grantCategories[call.id]?.let { timedGrants?.isValid(session.id, it) } == true
        }.associate { it.id to targets[it.id] }
        val requestedPendingIds = calls.filter { call ->
            call.id !in catastrophicBlockedIds &&
                call.id !in invalidConfigCalls && call.id !in deniedKnowledgeCalls && call.id !in timedGrantTargets &&
                !(call.name == "request_knowledge_access" && knowledge?.isDenied(session.id, turnId) == true) &&
                com.promenar.infinity.domain.tool.ToolExecutionPolicy.requiresApproval(
                    mode, call.name, preparedByName[call.name]?.singleOrNull()?.risk ?: contentStrategy.riskForTool(call.name),
                    call.arguments, targets[call.id], usesLinux = usesLinux,
                )
        }.mapTo(mutableSetOf()) { it.id }
        val grantTargets = emptyMap<String, String>()
        val validInvocations = calls.mapNotNull { call ->
            if (call.id in deniedKnowledgeCalls) return@mapNotNull null
            val tool = preparedByName[call.name]?.singleOrNull() ?: return@mapNotNull null
            val resolved = ToolInvocationIdentityFactory.fromPreparedToolCall(
                call = call,
                tool = tool,
                requiresApproval = call.id in requestedPendingIds,
            ) as? ToolInvocationIdentityResolution.Valid ?: return@mapNotNull null
            Triple(call, tool, resolved.identity)
        }
        val pendingIds = validInvocations
            .filter { (call, _, identity) -> call.id in requestedPendingIds && identity.requiresApproval }
            .map { it.first.id }
        val allowedIds = validInvocations
            .filterNot { it.first.id in pendingIds }
            .mapTo(linkedSetOf()) { it.first.id }
        if (pendingIds.isEmpty()) toolRounds++
        suspend fun executeBatch() {
            for (call in calls.distinctBy { it.id }) {
                val reason = deniedKnowledgeCalls[call.id] ?: continue
                toolExecutor.rejectTools(request.sessionId, assistantMessageId(request), listOf(call), "ACCESS_DENIED：$reason")
            }
            val executableCalls = calls.filterNot { it.id in deniedKnowledgeCalls }
            if (executableCalls.isEmpty()) return
            toolExecutor.executeTools(
                request.sessionId,
                assistantMessageId(request),
                executableCalls,
                allowedIds,
                preparedTools,
                expectedGrantTargets = grantTargets,
                timedGrantTargets = timedGrantTargets,
            )
        }
        try {
            // 只给桌面命令附加权限快照，其他平台保留原有取消异常和调用上下文。
            if (defaultPlatformCapabilities().isDesktop) {
                withContext(com.promenar.infinity.data.exec.DesktopCommandAdmission(mode)) { executeBatch() }
            } else executeBatch()
        } finally {
            // 停止本轮时子代理已消耗的用量同样计入本轮，不留给下一轮。
            recordSubagentUsage(request)
        }
        if (kotlinx.coroutines.currentCoroutineContext()[com.promenar.infinity.data.exec.SteeringContext]?.pending() == true) {
            // 待审批集合在执行前计算；插队后的跳过结果已经配对，不能再用旧集合创建审批。
            toolExecutor.rejectTools(request.sessionId, assistantMessageId(request), calls.filter { it.id in pendingIds }, "用户插入了新消息，此调用未执行。")
            store.updateSession(request.sessionId) { it.copy(approvalRequest = null, loopStatus = com.promenar.infinity.data.model.LoopStatus.RUNNING) }
            return GenerationToolDecision.CONTINUE
        }
        if (pendingIds.isNotEmpty()) {
            val approval = ToolApprovalRequestFactory.create(
                assistantMessageId = assistantMessageId(request),
                candidates = validInvocations.filter { it.first.id in pendingIds }.map { (call, tool, identity) ->
                    ApprovalCallCandidate(call, tool.risk, identity, executionTarget = targets[call.id], grantCategory = grantCategories[call.id])
                },
                reason = "Execution mode: ${session.executionMode.ifEmpty { "workspace" }}",
            )
            messageManager.flushNonApprovalUpdatesNow(request.sessionId, assistantMessageId(request))
            val creation = toolLedger.createToolApproval(
                request.sessionId,
                assistantMessageId(request),
                allCalls.map { normalizedAsyncCalls[it.id] ?: it },
                pendingIds.toSet(),
                approval,
            )
            if (creation == ToolApprovalCreation.CONFLICT) {
                if (!replacementCommitted && (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request))) {
                    discardPreparedMessagesPreservingSummaryUsage(request, messagesCreatedSincePrepare(request))
                }
                ui.setFailureSurface(GenerationFailureSurface.OVERLAY)
                ui.setError(
                    GenerationFailure.busy(
                        technical = "tool approval conflict: sessionId=${request.sessionId}",
                    ),
                )
                ui.setGenerating(false)
                return GenerationToolDecision.WAIT_FOR_APPROVAL
            }
            messageManager.mirrorPersistedPendingApprovalState(
                request.sessionId,
                assistantMessageId(request),
                pendingIds,
            )
            store.updateSession(request.sessionId) {
                it.copy(
                    approvalRequest = approval,
                    loopStatus = com.promenar.infinity.data.model.LoopStatus.WAITING_FOR_APPROVAL,
                )
            }
            // 新回复已持久化待审批调用，本次运行在此结束且不会再到达终态，旧回复必须在此完成替换。
            commitReplacement(request)
            ui.setGenerating(false)
            return GenerationToolDecision.WAIT_FOR_APPROVAL
        }
        return GenerationToolDecision.CONTINUE
    }

    private data class InteractiveBatch(
        val blocking: Boolean = false,
        val normalizedCall: ToolCall? = null,
    )

    private suspend fun persistInteractionBatch(
        request: GenerationRequest,
        calls: List<ToolCall>,
        toolName: String,
        available: ProtocolTool?,
        isolated: Boolean,
    ): InteractiveBatch {
        val sessionId = request.sessionId
        val assistantId = assistantMessageId(request)
        val toolCallId = calls.firstOrNull { it.name == toolName && !hasAsyncInteractiveWait(it.arguments) }?.id
            ?: calls.single().id
        fun mirror(results: List<Message>) = results.forEach { messageManager.mirrorPersistedMessage(sessionId, it) }
        suspend fun unavailable(reason: String): InteractiveBatch {
            toolExecutor.rejectTools(sessionId, assistantId, calls, reason)
            return InteractiveBatch()
        }
        return when (toolName) {
            BranchLimits.TOOL_NAME -> {
                val repository = branchPlans
                if (repository == null || isolated) {
                    val reason = "当前运行无法创建分支方案。"
                    return unavailable(if (calls.size == 1 && hasAsyncInteractiveWait(calls.single().arguments))
                        BranchPlanProtocol.failure(reason) else reason)
                }
                try {
                    val result = repository.createBatch(sessionId, assistantId, calls, available)
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    mirror(result.messages)
                    val normalized = result.pending?.let { pending ->
                        calls.single { it.id == pending.toolCallId }.copy(arguments = BranchPlanProtocol.encode(pending.plan))
                    }
                    if (normalized != null) store.updateMessageInSession(sessionId, assistantId) { message ->
                        message.copy(toolCalls = message.toolCalls?.map { if (it.id == normalized.id) normalized else it })
                    }
                    InteractiveBatch(result.pending?.isAsync == false, normalized)
                } catch (cancelled: CancellationException) {
                    withContext(kotlinx.coroutines.NonCancellable) { mirror(repository.cancelForSession(sessionId, assistantId, toolCallId)) }
                    throw cancelled
                }
            }
            AskUserLimits.TOOL_NAME -> {
                val repository = askUserLedger
                if (repository == null || isolated) return unavailable(AskUserProtocol.unavailable())
                try {
                    val result = repository.createBatch(sessionId, assistantId, calls, available)
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    mirror(result.messages)
                    InteractiveBatch(result.pending?.isAsync == false)
                } catch (cancelled: CancellationException) {
                    withContext(kotlinx.coroutines.NonCancellable) { mirror(repository.cancelRequest(sessionId, assistantId, toolCallId)) }
                    throw cancelled
                }
            }
            SecretIoLimits.REQUEST_TOOL_NAME -> {
                val repository = secretInputLedger
                if (repository == null || isolated) return unavailable(SecretRequestProtocol.failure("SECRET_INPUT_UNAVAILABLE"))
                try {
                    // 即使本轮已停止声明保密工具，原始调用仍交由持久账本判定取消状态。
                    val result = repository.createBatch(sessionId, assistantId, calls, available)
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    mirror(result.messages)
                    InteractiveBatch(result.pending?.isAsync == false)
                } catch (cancelled: CancellationException) {
                    withContext(kotlinx.coroutines.NonCancellable) { mirror(repository.cancelForSession(sessionId, assistantId, toolCallId)) }
                    throw cancelled
                }
            }
            else -> error("未知交互工具")
        }
    }

    override suspend fun interruptPendingTools(request: GenerationRequest, toolCalls: List<GenerationToolCall>): Boolean {
        val queue = composerQueueStore?.observe(request.sessionId) ?: return false
        if (!com.promenar.infinity.data.exec.SteeringContext(queue).pending()) return false
        withContext(kotlinx.coroutines.NonCancellable) {
            val reason = "用户插队打断了本步，调用未执行。"
            if (toolCalls.any { it.name in setOf("session_branch", com.promenar.infinity.domain.ask.AskUserLimits.TOOL_NAME, com.promenar.infinity.domain.secret.SecretIoLimits.REQUEST_TOOL_NAME) }) {
                requireNotNull(askUserLedger) { "等待账本不可用，无法安全中断提问" }
                    .cancel(request.sessionId, interruptionReason = reason)
                    .forEach { messageManager.mirrorPersistedMessage(request.sessionId, it) }
            }
            toolExecutor.rejectTools(request.sessionId, assistantMessageId(request),
                toolCalls.map { ToolCall(it.id, it.name, it.arguments) }, reason)
            val transition = toolLedger.completeToolApproval(request.sessionId, assistantMessageId(request))
            transition.terminalMessages.forEach { messageManager.mirrorPersistedMessage(request.sessionId, it) }
            messageManager.mirrorPersistedPendingApprovalState(request.sessionId, assistantMessageId(request), null)
            store.updateSession(request.sessionId) { it.copy(approvalRequest = null, loopStatus = com.promenar.infinity.data.model.LoopStatus.RUNNING) }
            ui.setGenerating(true)
        }
        return true
    }

    override fun toolBudget(request: GenerationRequest): GenerationToolBudget = activeToolBudget ?: readToolBudget()

    private fun readToolBudget(): GenerationToolBudget {
        val saved = preferences.getInt(LOOP_LIMIT_KEY, DEFAULT_TOOL_ROUNDS_PER_GENERATION)
        return GenerationToolBudget(
            maxRounds = if (saved == 0) 0 else saved.coerceIn(1, MAX_CONFIGURABLE_TOOL_ROUNDS),
            maxCalls = if (saved == 0) 0 else com.promenar.infinity.domain.generation.MAX_TOOL_CALLS_PER_GENERATION,
            maxTokens = preferences.getInt("task_token_limit", 0).coerceAtLeast(0).toLong(),
        )
    }

    override fun estimatedInputTokens(request: GenerationRequest): Int = preparedPrompt?.let { prompt ->
        store.getSession(request.sessionId)?.let { PromptUsageCalibration.estimate(it, prompt, preparedRoute?.modelId) }
            ?: ApproximateTokenEstimator.estimate(prompt)
    } ?: 0

    override fun maxStreamRetries(request: GenerationRequest): Int =
        preferences.getInt(STREAM_RETRY_LIMIT_KEY, DEFAULT_STREAM_RETRY_LIMIT).coerceIn(0, MAX_STREAM_RETRY_LIMIT)

    override fun loopDetectionThreshold(request: GenerationRequest): Int =
        preferences.getInt("tool_loop_repeat_limit", 3).coerceIn(2, 20)

    override suspend fun confirmLoopContinuation(request: GenerationRequest): Boolean =
        interactionStore?.awaitDecision(request.sessionId, GenerationInteractionKind.REPEATED_TOOL, request.interactionMode) == true

    override suspend fun consumedToolUsage(request: GenerationRequest): GenerationToolUsage {
        val messages = store.getSession(request.sessionId)?.messages ?: return GenerationToolUsage()
        return consumedToolUsageInTurn(messages, request)
    }

    override suspend fun rejectToolCalls(
        request: GenerationRequest,
        toolCalls: List<GenerationToolCall>,
        reason: String,
    ) {
        messageManager.flushGenerationTerminal(request.sessionId, assistantMessageId(request))
        settleQuestionResumption(request)
        toolExecutor.rejectTools(
            request.sessionId,
            assistantMessageId(request),
            toolCalls.map { ToolCall(it.id, it.name, it.arguments) },
            reason,
        )
    }

    override fun enterFinalAnswerMode(request: GenerationRequest) {
        finalAnswerMode = true
    }

    override fun requestReplyAfterEmptyTurn(request: GenerationRequest): Boolean {
        preparedSend = null
        emptyReplyReminder = true
        // 当前回复的尾部指令已随上一次请求发出；重新标为未发送，下一次发送时改写为提醒。
        unsentInstructionIds += assistantMessageId(request)
        return true
    }

    override suspend fun steeringContext(request: GenerationRequest): com.promenar.infinity.data.exec.SteeringContext? =
        composerQueueStore?.observe(request.sessionId)?.let { com.promenar.infinity.data.exec.SteeringContext(it) }

    override suspend fun markStepInterrupted(request: GenerationRequest, snapshot: GenerationSnapshot) {
        messageManager.flushGenerationTerminal(request.sessionId, assistantMessageId(request))
        messageManager.markGenerationTerminal(request.sessionId, assistantMessageId(request), snapshot.content, "interrupted")
    }

    override suspend fun injectSteering(request: GenerationRequest): GenerationRequest? = injectQueuedMessage(request, true)
    override suspend fun injectQueuedAtBoundary(request: GenerationRequest): GenerationRequest? = injectQueuedMessage(request, false)
    private suspend fun injectQueuedMessage(request: GenerationRequest, steeringOnly: Boolean): GenerationRequest? {
        val queue = composerQueueStore ?: return null
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        val item = (if (steeringOnly) queue.claimSteering(request.sessionId) else queue.claimBoundary(request.sessionId)) ?: return null
        try {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
        } catch (cancelled: CancellationException) {
            withContext(kotlinx.coroutines.NonCancellable) {
                queue.rollback(request.sessionId, item.id, com.promenar.infinity.data.chat.queue.QueuePauseReason.INTERRUPTED)
            }
            throw cancelled
        }
        // 消息插入和认领回执形成不可取消区间，避免停止时消息已落盘却又回到托盘。
        return withContext(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
            val userId = "steer_${item.id}"
            var inserted = false
            try {
                val annotationSession = store.getSession(request.sessionId) ?: error("会话已不存在，无法读取排队画板。")
                val loadedImages = item.imagePaths.map { QueuedUserImage.read(it, annotationSession) }
                val images = loadedImages.map { it.dataUrl }
                val annotations = loadedImages.map { it.annotation }.takeIf { values -> values.any { it != null } }
                queue.bindSending(request.sessionId, item.id, userId)
                messageManager.flushGenerationTerminal(request.sessionId, assistantMessageId(request))
                val target = store.getSession(request.sessionId)?.messages?.firstOrNull { it.id == assistantMessageId(request) }
                    ?: error("插队目标消息不存在")
                messageManager.markGenerationTerminal(request.sessionId, target.id, target.content,
                    if (target.status == "interrupted") "interrupted" else "success")
                if (!replacementCommitted && (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request))) {
                    if (target.status == "interrupted") {
                        discardPreparedMessagesPreservingSummaryUsage(request, messagesCreatedSincePrepare(request))
                    } else {
                        commitReplacement(request)
                    }
                }
                messageManager.addMessage(request.sessionId, com.promenar.infinity.data.model.Message(
                    id = userId, role = MessageRole.USER, content = item.text,
                    userImages = images.takeIf { it.isNotEmpty() }, userDocuments = item.documents.takeIf { it.isNotEmpty() },
                    userImageAnnotations = annotations,
                    userImageAnnotationContext = annotations?.let { com.promenar.infinity.data.media.annotation.ImageAnnotationContext.from(annotationSession) },
                    quotes = item.quotes.takeIf { it.isNotEmpty() }, createdAt = System.currentTimeMillis(),
                ))
                inserted = true
                queue.accept(request.sessionId, item.id)
                frozenTurnContext = null
                replacementTurnContext = null
                cachedRetrieval = null
                preparedContext = null
                emptyReplyReminder = false
                compactionTurnState.historySummaryAttempted = false
                contextLimitRecovery.reset()
                request.copy(userMessageId = userId, userContent = item.text, imageDataUrls = images,
                    rollbackUserOnPreparationFailure = false, messageIdsToReplace = emptySet())
            } catch (failure: Throwable) {
                // 已插入的消息按绑定 ID 恢复回执；尚未插入的消息保留待用户重试。
                if (!inserted) queue.rollback(request.sessionId, item.id, com.promenar.infinity.data.chat.queue.QueuePauseReason.FAILED)
                throw failure
            }
        }
    }

    // 步骤边界通知属于正在运行的轮次；只有独立用户输入或独立系统唤醒才切断读取范围。
    private fun Message.startsNewUserTurn(): Boolean =
        role == MessageRole.USER && (!SystemTriggerMessage.isDeliveryMessage(name) ||
            SystemTriggerMessage.parse(content)?.let { it.kind.usesSteeringDelivery && it.consumerAssistantId != null } != true)

    /** 只继承本轮成功的内置状态工具读数，恢复生成时也不必改写初始快照。 */
    private fun observedStateRevision(session: com.promenar.infinity.data.model.Session, request: GenerationRequest): Long {
        val start = session.messages.indexOfFirst { it.id == request.userMessageId && it.role == MessageRole.USER }
        if (start < 0) return 0
        val stateTools = setOf("state_define", "state_update", "state_get", "state_remove")
        val history = sanitizeProtocolHistory(session.messages.drop(start + 1).takeWhile { !it.startsNewUserTurn() }
            .filterNot { it.id in request.messageIdsToReplace || it.parentMessageId in request.messageIdsToReplace })
        val calls = history.filter { it.role == MessageRole.ASSISTANT }.flatMap { it.toolCalls.orEmpty() }
            .filter { it.name in stateTools }.associate { it.id to it.name }
        return history.asSequence()
            .filter { it.role == MessageRole.TOOL && !it.isError && it.name in stateTools && calls[it.toolCallId] == it.name }
            .mapNotNull { message -> runCatching {
                val result = com.promenar.infinity.data.model.json.parseToJsonElement(message.content) as? kotlinx.serialization.json.JsonObject
                val action = (result?.get("action") as? kotlinx.serialization.json.JsonPrimitive)?.content
                if (action != message.name || result?.containsKey("error") == true) null else
                    (result?.get("revision") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull()?.takeIf { it >= 0 }
            }.getOrNull() }.maxOrNull() ?: 0
    }

    private fun observedProductionRevision(session: com.promenar.infinity.data.model.Session, request: GenerationRequest, productionId: String?): Long {
        if (productionId == null) return 0
        val start = session.messages.indexOfFirst { it.id == request.userMessageId && it.role == MessageRole.USER }
        if (start < 0) return 0
        val history = sanitizeProtocolHistory(session.messages.drop(start + 1).takeWhile { !it.startsNewUserTurn() }.filterNot { it.id in request.messageIdsToReplace || it.parentMessageId in request.messageIdsToReplace })
        val calls = history.filter { it.role == MessageRole.ASSISTANT }.flatMap { it.toolCalls.orEmpty() }.filter { it.name == "production_get" }.map { it.id }.toSet()
        return history.asSequence().filter { it.role == MessageRole.TOOL && !it.isError && it.name == "production_get" && it.toolCallId in calls }.mapNotNull { message -> runCatching { (com.promenar.infinity.data.model.json.parseToJsonElement(message.content) as? kotlinx.serialization.json.JsonObject)?.let { body -> if ((body["production_id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == productionId) (body["revision"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull() else null } }.getOrNull() }.maxOrNull() ?: 0
    }

    override suspend fun prepareContinuation(request: GenerationRequest): String {
        // 通知在新占位之前追加。续轮仍归属原用户消息，保持审批和轮次恢复使用的父链。
        deliverSubagentCompletions(request, previousAssistantId = assistantMessageId(request))
        val session = store.getSession(request.sessionId) ?: error("生成会话不存在")
        val nextAssistantMessageId = com.promenar.infinity.domain.usecase.IdGenerator.message("ai")
        observedStateRevision = maxOf(observedStateRevision, observedStateRevision(session, request))
        val productionId = productionRepository?.get(request.sessionId)?.production?.id
        if (observedProductionId != productionId) { observedProductionId = productionId; observedProductionRevision = 0 }
        observedProductionRevision = maxOf(observedProductionRevision, observedProductionRevision(session, request, productionId))
        ui.setStreamingTarget(nextAssistantMessageId)
        messageManager.addMessage(
            request.sessionId,
            com.promenar.infinity.data.model.Message(
                id = nextAssistantMessageId,
                role = MessageRole.ASSISTANT,
                content = "",
                modelId = session.modelId,
                parentMessageId = request.userMessageId,
                createdAt = System.currentTimeMillis(),
            ),
        )
        currentAssistantMessageId = nextAssistantMessageId
        stateBoardRepository?.recordContextRead(request.sessionId, nextAssistantMessageId, observedStateRevision)
        if (productionId != null) productionRepository?.recordContextRead(request.sessionId, nextAssistantMessageId, observedProductionRevision, productionId)
        return nextAssistantMessageId
    }

    override suspend fun postProcess(request: GenerationRequest, snapshot: GenerationSnapshot) {
        ui.setStreamingContent("", assistantMessageId(request))
        // 审批通过后由审批流程执行的子代理，用量在本轮结束时汇入。
        recordSubagentUsage(request)
        val userMessageId = request.userMessageId ?: return
        val context = requireNotNull(preparedContext)
        val session = store.getSession(request.sessionId) ?: return
        val userContent = userContent(request, session)
        try {
            val rag = session.ragOptions
            postProcessor.updateStats(
                PostProcessorParams(
                    sessionId = request.sessionId,
                    assistantMsgId = assistantMessageId(request),
                    userMsgId = userMessageId,
                    userContent = userContent,
                    assistantContent = snapshot.content,
                    agent = com.promenar.infinity.data.model.Agent(session.agentId, session.agentId),
                    session = session,
                    ragEnabled = rag?.enableMemory == true || rag?.enableDocs == true,
                    ragUsage = if (knowledge != null) knowledge.combinedUsage(context.ragUsage, session.id, userMessageId) else context.ragUsage,
                    accumulatedUsage = TokenUsage(snapshot.inputTokens, snapshot.outputTokens, snapshot.totalTokens),
                    totalContextTokens = context.ragUsage?.ragSystem ?: 0,
                    modelId = session.modelId ?: "",
                ),
            )
            val memory = memoryManager
            // 未配置嵌入模型时不写入也不显示写入状态，由嵌入模型设置提示引导用户。
            if (memoryEnabled(session) && userContent.isNotBlank() &&
                snapshot.content.isNotBlank() && memory != null && memory.canEmbed
            ) {
                val turnMessageId = assistantMessageId(request)
                messageManager.writeTurnMemory(request.sessionId, turnMessageId, previous = null) {
                    val written = memory.addTurnToMemory(
                        request.sessionId,
                        userContent,
                        snapshot.content,
                        userMessageId,
                        turnMessageId,
                    )
                    if (written > 0) TurnMemoryState(TurnMemoryState.Status.STORED, written, System.currentTimeMillis()) else null
                }
            }
            // 后台抽取从数据库读取本轮正文，并在写回前核对正文未变；流式正文按防抖落库，
            // 此时可能还缺最后一段，必须先落库，否则抽取读到残缺正文、结果又在终态写入后被判为过期。
            val extractable = snapshot.failure == null && memoryEnabled(session) &&
                userContent.isNotBlank() && snapshot.content.isNotBlank() &&
                (sessionGraph != null || sessionState != null) && try {
                    messageManager.flushNonApprovalUpdatesNow(request.sessionId, assistantMessageId(request))
                    true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    InfinityLogger.logError("[GenerationRuntime] 本轮正文落库失败，跳过后台抽取", error)
                    false
                }
            // 图谱抽取只需要抽取模型，不依赖嵌入模型；会话关闭记忆时同样不抽取对话内容。
            val graph = sessionGraph
            if (graph != null && extractable) {
                try {
                    graph.schedule(request.sessionId, assistantMessageId(request), userMessageId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    InfinityLogger.logError("[GenerationRuntime] 会话图谱抽取排队失败", error)
                }
            }
            if (sessionState != null && extractable && memory?.canEmbed == true) {
                try {
                    sessionState.schedule(request.sessionId, assistantMessageId(request), userMessageId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    InfinityLogger.logError("[GenerationRuntime] 状态记忆抽取排队失败", error)
                }
            }
            // 轮后按下一次请求实际发送的未摘要历史估算，不使用累计账单 token 触发摘要。
            val nextPrompt = (preparedPrompt ?: PromptRequest(model = session.modelId.orEmpty(), messages = emptyList()))
            compactContext(
                request, store.getSession(request.sessionId) ?: session, nextPrompt, context.finalSystemPrompt,
                anchorBeforeMessageId = null,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            InfinityLogger.logError("[GenerationRuntime] postProcess failed", error)
        }
    }

    override suspend fun markTerminal(
        request: GenerationRequest,
        status: GenerationTerminalStatus,
        snapshot: GenerationSnapshot,
        cause: Throwable?,
    ) {
        messageManager.markGenerationTerminal(
            request.sessionId,
            assistantMessageId(request),
            snapshot.content,
            when (status) {
                GenerationTerminalStatus.SUCCESS -> "success"
                GenerationTerminalStatus.ERROR -> "error"
                GenerationTerminalStatus.CANCELLED -> "cancelled"
            },
            if (status == GenerationTerminalStatus.ERROR) {
                GenerationFailureCodec.encode(
                    snapshot.failure
                        ?: cause?.failureOrUnknown()
                        ?: GenerationFailure.unknown("terminal error without failure"),
                )
            } else null,
        )
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        settleQuestionResumption(request)
        val citationSession = if (status == GenerationTerminalStatus.SUCCESS && knowledge?.recordsCitations == true) {
            store.getSession(request.sessionId)
        } else null
        val createdCitationIds = if (citationSession != null) messagesCreatedSincePrepare(request).toSet() else emptySet()
        terminalEdits.withLock {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (status == GenerationTerminalStatus.SUCCESS) {
                try {
                    commitReplacement(request)
                } catch (failure: Throwable) {
                    if (!replacementCommitted && (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request))) {
                        try {
                            discardPreparedMessagesPreservingSummaryUsage(request, messagesCreatedSincePrepare(request))
                        } catch (cleanup: Throwable) {
                            failure.addSuppressed(cleanup)
                        }
                    }
                    throw failure
                }
            } else if (!replacementCommitted && (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request))) {
                discardPreparedMessagesPreservingSummaryUsage(request, messagesCreatedSincePrepare(request))
            }
        }
        if (citationSession != null && knowledge != null) {
            val retained = store.getSession(request.sessionId)?.messages.orEmpty().mapTo(hashSetOf()) { it.id }
            knowledge.recordTurn(
                citationSession, createdCitationIds, retained, request.messageIdsToReplace,
                request.userMessageId ?: generationTurnId(citationSession, assistantMessageId(request)),
                assistantMessageId(request), snapshot.content, preparedContext?.ragReferences.orEmpty(),
            )
        }
    }

    override suspend fun flush(request: GenerationRequest) =
        messageManager.flushGenerationTerminal(request.sessionId, assistantMessageId(request))

    override suspend fun pauseForUser(request: GenerationRequest, snapshot: GenerationSnapshot) {
        messageManager.markGenerationTerminal(request.sessionId, assistantMessageId(request), snapshot.content, "paused")
        sessionManager.updateSession(request.sessionId, mapOf("loopStatus" to com.promenar.infinity.data.model.LoopStatus.PAUSED))
        commitReplacement(request)
    }

    override suspend fun releaseToolResources(request: GenerationRequest, awaitingApproval: Boolean) {
        preparedSend = null
        stateBoardRepository?.endGeneration(request.sessionId, request.assistantMessageId)
        try {
            if (!awaitingApproval && hasStagedUserEdit(request)) {
                terminalEdits.withLock {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    if (!replacementCommitted) {
                        discardPreparedMessagesPreservingSummaryUsage(request, messagesCreatedSincePrepare(request))
                    }
                }
            }
            val userId = request.userMessageId
            if (store.getSession(request.sessionId)?.messages.orEmpty().any { it.id == userId }) {
                composerQueueStore?.acceptForUser(request.sessionId, userId)
            } else {
                composerQueueStore?.rollbackForUser(request.sessionId, userId)
            }
        } finally {
            val owner = "agent:${request.sessionId}"
            try {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (awaitingApproval) sshRuntime?.pauseOwner(owner) else sshRuntime?.closeOwner(owner)
            } finally {
                if (!awaitingApproval && kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive != false) productionTurnEnd?.let { scan ->
                    applicationScope.launch {
                        try { scan(request.sessionId) } catch (e: kotlin.coroutines.cancellation.CancellationException) { throw e } catch (e: Exception) {
                            InfinityLogger.logError("ProductionFileAudit.TurnEnd", e)
                        }
                    }
                }
            }
        }
    }

    override suspend fun cancelBeforeStart(request: GenerationRequest) {
        if (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request)) {
            discardPreparedMessagesPreservingSummaryUsage(request, listOf(request.assistantMessageId))
        } else {
            messageManager.markGenerationTerminal(request.sessionId, request.assistantMessageId, "", "cancelled")
            messageManager.flushGenerationTerminal(request.sessionId, request.assistantMessageId)
        }
        composerQueueStore?.acceptForUser(request.sessionId, request.userMessageId)
    }

    // 网络流与本地推理由任务自身的协程取消；共享 Provider 的取消入口会影响其它会话。
    override fun cancelProvider() {
        providerCancelled.set(true)
        activeProviderStream.get()?.cancel()
    }

    /** 批量删除旧回复与已失效的摘要，再确认暂存的用户编辑。 */
    private suspend fun commitReplacement(request: GenerationRequest) = withContext(kotlinx.coroutines.NonCancellable) {
        if (replacementCommitted) return@withContext
        if (request.messageIdsToReplace.isEmpty() && !hasStagedUserEdit(request)) return@withContext
        val present = store.getSession(request.sessionId)?.messages.orEmpty().mapTo(hashSetOf()) { it.id }
        val idsToDelete = request.messageIdsToReplace.filter { it in present }
        if (idsToDelete.isNotEmpty()) {
            messageManager.deleteMessages(request.sessionId, idsToDelete, replacementUserMessageId = request.userMessageId)
            replacementCommitted = true
        }
        request.userMessageId?.let { messageManager.commitStagedUserMessageEditIfPresent(request.sessionId, it) }
        replacementCommitted = true
    }

    /**
     * 本轮是否使用对话记忆：按检索时实际生效的选项判断；会话未保存检索选项（null）时即为默认选项，记忆开启。
     */
    private fun memoryEnabled(session: com.promenar.infinity.data.model.Session): Boolean =
        preparedContext?.retrieval?.effectiveRagOptions?.enableMemory
            ?: (session.ragOptions ?: RagOptions()).enableMemory

    private fun assistantMessageId(request: GenerationRequest): String =
        currentAssistantMessageId ?: request.assistantMessageId

    private fun messagesCreatedSincePrepare(request: GenerationRequest): List<String> {
        val currentIds = store.getSession(request.sessionId)?.messages.orEmpty()
            .filterNot { it.isContextCompactionNotice }
            .map { it.id }
            .filterNot { it in rollbackBaselineMessageIds }
        return (listOf(request.assistantMessageId) + currentIds + assistantMessageId(request)).distinct()
    }

    private suspend fun handlePreparationFailure(
        request: GenerationRequest,
        generationFailure: GenerationFailure,
        failure: ProviderResolution.Failure?,
    ) {
        if (refreshingForSend) return
        ui.setFailureSurface(
            if (request.messageIdsToReplace.isEmpty() && !hasStagedUserEdit(request)) {
                GenerationFailureSurface.INLINE_MESSAGE
            } else {
                GenerationFailureSurface.OVERLAY
            },
        )
        ui.setError(generationFailure)
        ui.setProviderFailure(failure)
        ui.setGenerating(false)
        ui.onHandledFailure()
        if (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request)) {
            discardPreparedMessagesPreservingSummaryUsage(
                request,
                messagesCreatedSincePrepare(request),
            )
        } else {
            messageManager.markGenerationTerminal(
                request.sessionId,
                assistantMessageId(request),
                "",
                "error",
                GenerationFailureCodec.encode(generationFailure),
            )
        }
        settleQuestionResumption(request)
    }

    private suspend fun handleDocumentBudgetFailure(
        request: GenerationRequest,
        generationFailure: GenerationFailure,
    ) {
        if (refreshingForSend) return
        ui.setFailureSurface(GenerationFailureSurface.OVERLAY)
        ui.setError(generationFailure)
        ui.setProviderFailure(null)
        ui.setGenerating(false)
        ui.onHandledFailure()
        if (askUserLedger?.resumptionForAssistant(request.sessionId, request.assistantMessageId) != null) {
            messageManager.markGenerationTerminal(request.sessionId, assistantMessageId(request), "", "error", GenerationFailureCodec.encode(generationFailure))
            settleQuestionResumption(request)
            return
        }
        if (request.messageIdsToReplace.isNotEmpty() || hasStagedUserEdit(request)) {
            discardPreparedMessagesPreservingSummaryUsage(
                request,
                messagesCreatedSincePrepare(request),
            )
        } else if (toolRounds == 0) {
            val preparedIds = listOfNotNull(
                assistantMessageId(request),
                request.userMessageId.takeIf { request.rollbackUserOnPreparationFailure },
            )
            discardPreparedMessagesPreservingSummaryUsage(request, preparedIds)
        }
    }

    /** 首个模型回合或终态已落盘后才关闭恢复入口；工具副作用发生前必须完成。 */
    private suspend fun settleQuestionResumption(request: GenerationRequest) {
        if (askUserLedger?.consumeResumption(request.sessionId, request.assistantMessageId) == true) {
            store.updateSession(request.sessionId) { it.copy(loopStatus = com.promenar.infinity.data.model.LoopStatus.RUNNING) }
        }
    }

    private suspend fun discardPreparedMessagesPreservingSummaryUsage(request: GenerationRequest, messageIds: List<String>) = withContext(kotlinx.coroutines.NonCancellable) {
        try {
            if (request.messageIdsToReplace.isNotEmpty() && !replacementCommitted && !hasStagedUserEdit(request)) {
                replacementTurnContext?.let { (userId, original) ->
                    messageManager.persistModelInputs(request.sessionId, userId, mapOf("turnContext" to original))
                }
            }
            val session = store.getSession(request.sessionId)
            val ids = messageIds.toSet()
            val usageRecords = session?.messages.orEmpty().filter { it.id in ids }.mapNotNull { message ->
                val tokens = message.tokens ?: return@mapNotNull null
                if (tokens.summaryInput <= 0 && tokens.summaryOutput <= 0 && tokens.summaryTotal <= 0) return@mapNotNull null
                RolledBackSummaryUsageRecord(
                    messageId = message.id,
                    sessionId = request.sessionId,
                    modelId = message.modelId ?: session?.modelId ?: "unknown",
                    usage = TokenUsage(tokens.summaryInput, tokens.summaryOutput, tokens.summaryTotal, tokens.summaryEstimated),
                    createdAt = message.createdAt,
                )
            }
            // 无摘要费用时保留原调度；已有费用的补偿重试仍须与统计读取串行。
            if (usageRecords.isEmpty() && summarySpentTokens == 0L) {
                messageManager.discardPreparedMessages(request.sessionId, messageIds)
                return@withContext
            }
            RolledBackSummaryUsageStore(preferences).preserveBeforeDiscard(usageRecords) {
                messageManager.discardPreparedMessages(request.sessionId, messageIds)
            }
        } finally {
            if (!replacementCommitted) {
                request.userMessageId?.let { messageManager.rollbackStagedUserMessageEditIfPresent(request.sessionId, it) }
            }
        }
    }

    private suspend fun archiveMessages(
        request: GenerationRequest,
        modelId: String,
        messages: List<com.promenar.infinity.data.model.Message>,
    ) {
        try {
            postProcessor.archiveMessagesToRag(
                request.sessionId, messages.map { it.copy(content = it.contentForModel(), quotes = null) }, modelId,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 归档失败时继续生成历史摘要。
        }
    }

    private suspend fun summarize(
        request: GenerationRequest,
        session: com.promenar.infinity.data.model.Session,
        messages: List<com.promenar.infinity.data.model.Message>,
    ): ContextCompactionOutcome<com.promenar.infinity.data.model.Session> {
        return try {
            var usage: TokenUsage? = null
            val outcome = try {
                summaryManager.summarizeOutcome(
                    session.summary,
                    messages.map { it.copy(content = it.contentForModel(), quotes = null) },
                    preparedRoute?.modelId ?: preparedPrompt?.model ?: session.modelId.orEmpty(),
                    onUsage = { usage = it },
                    sessionId = request.sessionId,
                    sourceSession = session,
                )
            } finally {
                usage?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { recordSummaryUsage(request, it) } }
            }
            if (outcome is Failure) return outcome
            val summary = (outcome as Success).value
            sessionManager.commitContextCompaction(
                request.sessionId, summary, messages.map { it.id },
                com.promenar.infinity.data.model.ContextCompactionSource(session.summary, messages.toList()),
            )
            val updated = checkNotNull(store.getSession(request.sessionId)) { "压缩后的会话不存在" }
            Success(updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Failure(error.toCompactionFailure())
        }
    }

    private fun toGenerationChunk(chunk: StreamChunk): GenerationChunk? = when (chunk) {
        is StreamChunk.TextDelta -> GenerationChunk.Text(chunk.content, chunk.reasoning)
        is StreamChunk.Thinking -> GenerationChunk.Thinking(chunk.content)
        is StreamChunk.ToolCallDelta -> GenerationChunk.ToolCall(chunk.id, chunk.name, chunk.arguments)
        is StreamChunk.Usage -> GenerationChunk.Usage(
            input = chunk.usage.input,
            output = chunk.usage.output,
            total = chunk.usage.total,
            cacheReadInput = chunk.usage.cacheReadInput,
            cacheWriteInput = chunk.usage.cacheWriteInput,
            cacheWriteLongTtlInput = chunk.usage.cacheWriteLongTtlInput,
            reasoningOutput = chunk.usage.reasoningOutput,
        )
        is StreamChunk.Citations -> GenerationChunk.Citations(
            chunk.citations.map { com.promenar.infinity.domain.generation.GenerationCitation(it.title, it.url, it.source) },
        )
        is StreamChunk.Error -> GenerationChunk.Failure(chunk.toGenerationFailure())
        is StreamChunk.Completed -> GenerationChunk.Completed(chunk.reason, chunk.completedToolCallIds)
        is StreamChunk.ToolCallLifecycle -> null
        is StreamChunk.ReasoningState -> preparedRoute?.modelId?.takeIf(String::isNotBlank)?.let { source ->
            GenerationChunk.ReasoningState(ReasoningReplayCodec.encode(source, chunk.replay))
        }
    }

    private fun defaultRagPhases() = listOf(
        RagPhase("embed", "Embedding query", PhaseStatus.PENDING),
        RagPhase("memory", "Searching memory", PhaseStatus.PENDING),
        RagPhase("docs", "Searching documents", PhaseStatus.PENDING),
        RagPhase("hybrid", "Hybrid fusion", PhaseStatus.PENDING),
        RagPhase("rank", "Ranking results", PhaseStatus.PENDING),
        RagPhase("rerank", "Reranking", PhaseStatus.PENDING),
        RagPhase("kg", "KG retrieval", PhaseStatus.PENDING),
        RagPhase("ready", "Context ready", PhaseStatus.PENDING),
    )

    private fun updateRagProgress(
        phases: List<RagPhase>,
        stage: String,
        percentage: Int,
        detail: String?,
    ): List<RagPhase> {
        val phaseId = when {
            stage.contains("Embedding", true) -> "embed"
            stage.contains("memory", true) -> "memory"
            stage.contains("document", true) -> "docs"
            stage.contains("Hybrid", true) || stage.contains("fusion", true) -> "hybrid"
            stage.contains("Rerank", true) -> "rerank"
            stage.contains("Ranking", true) || stage.contains("Rank", true) -> "rank"
            stage.contains("KG", true) -> "kg"
            stage.contains("Context ready", true) -> "ready"
            else -> return phases
        }
        val target = phases.indexOfFirst { it.id == phaseId }
        if (target < 0) return phases
        return phases.mapIndexed { index, phase ->
            when {
                index == target -> phase.copy(
                    status = if (phaseId == "ready") PhaseStatus.DONE else PhaseStatus.ACTIVE,
                    progress = if (phaseId == "ready") 100 else percentage,
                    detail = detail,
                )
                index < target && phase.status == PhaseStatus.ACTIVE -> phase.copy(status = PhaseStatus.DONE)
                else -> phase
            }
        }
    }

    private fun ProviderResolution.Failure.toGenerationFailure(): GenerationFailure {
        val code = when (reason) {
            ProviderResolutionError.API_KEY_MISSING,
            ProviderResolutionError.VERTEX_CREDENTIAL_INVALID,
            -> GenerationFailureCode.AUTH

            ProviderResolutionError.MODEL_NOT_FOUND,
            ProviderResolutionError.MODEL_DISABLED,
            ProviderResolutionError.PROVIDER_ID_MISSING,
            ProviderResolutionError.PROVIDER_NOT_FOUND,
            ProviderResolutionError.PROVIDER_DISABLED,
            ProviderResolutionError.BASE_URL_INVALID,
            ProviderResolutionError.MODEL_PROVIDER_MISMATCH,
            ProviderResolutionError.PROTOCOL_MISMATCH,
            ProviderResolutionError.PROTOCOL_UNSUPPORTED,
            ProviderResolutionError.LOCAL_INFERENCE_UNAVAILABLE,
            -> GenerationFailureCode.INVALID_REQUEST
        }
        return GenerationFailure(
            code = code,
            technical = buildString {
                append("provider route failure: reason=")
                append(reason.name)
                append(", modelId=")
                append(modelId)
                providerId?.let {
                    append(", providerId=")
                    append(it)
                }
            },
        )
    }

    private companion object {
        const val LOOP_LIMIT_KEY = "loop_limit"
        private const val EMPTY_REPLY_INSTRUCTION = "[System reminder]\nYour previous response ended without any text for the user. " +
            "If the task is not finished, continue working; otherwise reply to the user now with the results and any next steps."
        private const val PROGRESS_INSTRUCTION = "[System reminder]\nBefore continuing, give the user one concise sentence about your current progress or next action. Avoid filler and repeating tool results."
        const val FINAL_ANSWER_INSTRUCTION = "\n\n## Tool Budget Exhausted\n" +
            "The tool budget for this request is used up. Do NOT call any tool. " +
            "Using only the results already obtained, summarize what was completed, the current state, " +
            "and the remaining steps, and tell the user they can send a message to continue.\n"
    }

}

/**
 * 统计 [request] 所属对话轮在本次生成之前已发起的工具轮次与调用数。
 * 只计本轮用户消息之后、下一条用户消息之前的助手消息；本次生成的目标消息与待替换的旧回复不计入。
 */
internal fun consumedToolUsageInTurn(
    messages: List<com.promenar.infinity.data.model.Message>,
    request: GenerationRequest,
): GenerationToolUsage {
    val userMessageId = request.userMessageId ?: return GenerationToolUsage()
    val start = messages.indexOfFirst { it.id == userMessageId && it.role == MessageRole.USER }
    if (start < 0) return GenerationToolUsage()
    val excluded = request.messageIdsToReplace + request.assistantMessageId
    var rounds = 0
    var calls = 0
    var tokens = 0L
    var estimated = false
    for (message in messages.drop(start + 1)) {
        if (message.role == MessageRole.USER) break
        if (message.role != MessageRole.ASSISTANT || message.id in excluded) continue
        val usage = message.tokens
        val reported = usage?.let { maxOf(it.total.toLong(), it.input.toLong() + it.output) } ?: 0
        if (reported > 0) {
            tokens += reported
            estimated = estimated || usage?.estimated == true
        } else {
            tokens += ApproximateTokenEstimator.estimate(message.content + message.reasoning.orEmpty()) +
                message.toolCalls.orEmpty().sumOf { ApproximateTokenEstimator.estimate(it.name + it.arguments) }
            if (message.content.isNotBlank() || !message.reasoning.isNullOrBlank() || !message.toolCalls.isNullOrEmpty()) estimated = true
        }
        val count = message.toolCalls?.size ?: 0
        if (count > 0) {
            rounds++
            calls += count
        }
    }
    return GenerationToolUsage(rounds, calls, tokens, estimated)
}
