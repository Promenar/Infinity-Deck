package com.promenar.infinity.ui.chat

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.background.generation.GENERATION_NOTIFICATION_PERMISSION_ASKED
import com.promenar.infinity.background.generation.GENERATION_NOTIFICATION_PERMISSION_PREFS
import com.promenar.infinity.background.generation.GenerationForegroundController
import com.promenar.infinity.background.generation.NotificationPermissionGateway
import com.promenar.infinity.background.generation.NotificationPermissionPromptState
import com.promenar.infinity.data.chat.queue.ComposerDraftRecoveryStore
import com.promenar.infinity.data.chat.queue.ComposerQueueStore
import com.promenar.infinity.data.document.AndroidRawAttachmentReader
import com.promenar.infinity.data.document.DocumentWorkspaceSaver
import com.promenar.infinity.data.document.FullContextDocumentReader
import com.promenar.infinity.data.generation.ContextCompactionService
import com.promenar.infinity.data.generation.ContextUsageEstimate
import com.promenar.infinity.data.generation.DraftDocumentBudget
import com.promenar.infinity.data.generation.GENERATION_CLEANUP_TIMEOUT_MS
import com.promenar.infinity.data.generation.GenerationPresentationStore
import com.promenar.infinity.data.generation.SessionToolResolver
import com.promenar.infinity.data.generation.generationCleanupDispatcher
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.media.annotation.ImageAnnotationStore
import com.promenar.infinity.data.model.ApprovalCallIdentity
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.production.PanelMessageListener
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.rag.RecursiveCharacterTextSplitter
import com.promenar.infinity.data.rag.SessionGraphPort
import com.promenar.infinity.data.rag.VectorStore
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.IMessageRepository
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.repository.ParameterSchemeRepository
import com.promenar.infinity.data.session.BranchSessionUseCase
import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.data.workspace.WorkspaceLabel
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.secret.PendingSecretInput
import com.promenar.infinity.domain.secret.SecretDestination
import com.promenar.infinity.domain.secret.SecretInputCoordinator
import com.promenar.infinity.domain.secret.SecretInputOutcome
import com.promenar.infinity.domain.secret.SecretInputRecord
import com.promenar.infinity.domain.secret.SecretOutputCard
import com.promenar.infinity.domain.secret.SecretOutputController
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.domain.usecase.ExportSessionUseCase
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.ask_user_answer_failed
import com.promenar.infinity.resources.ask_user_resume_failed
import com.promenar.infinity.resources.chat_branch_failed
import com.promenar.infinity.resources.chat_context_compacted_delta
import com.promenar.infinity.resources.chat_context_compacting
import com.promenar.infinity.resources.chat_context_compaction_reason_auth
import com.promenar.infinity.resources.chat_context_compaction_reason_budget_exhausted
import com.promenar.infinity.resources.chat_context_compaction_reason_context_limit
import com.promenar.infinity.resources.chat_context_compaction_reason_empty_output
import com.promenar.infinity.resources.chat_context_compaction_reason_network
import com.promenar.infinity.resources.chat_context_compaction_reason_output_limit
import com.promenar.infinity.resources.chat_context_compaction_reason_provider_error
import com.promenar.infinity.resources.chat_context_compaction_reason_rate_limited
import com.promenar.infinity.resources.chat_context_compaction_reason_route_unavailable
import com.promenar.infinity.resources.chat_context_compaction_reason_timeout
import com.promenar.infinity.resources.chat_context_compaction_reason_unknown
import com.promenar.infinity.resources.chat_context_compress_unavailable_generating
import com.promenar.infinity.resources.chat_context_nothing_to_compress
import com.promenar.infinity.resources.chat_delete_session_failed
import com.promenar.infinity.resources.chat_document_error_binary
import com.promenar.infinity.resources.chat_document_error_empty
import com.promenar.infinity.resources.chat_document_error_encoding
import com.promenar.infinity.resources.chat_document_error_read
import com.promenar.infinity.resources.chat_document_error_too_large
import com.promenar.infinity.resources.chat_document_error_unsupported
import com.promenar.infinity.resources.chat_document_import_in_progress
import com.promenar.infinity.resources.chat_image_read_failed
import com.promenar.infinity.resources.chat_message_edit_failed
import com.promenar.infinity.resources.chat_queue_error_draft_after_enqueue
import com.promenar.infinity.resources.chat_queue_error_draft_after_restore
import com.promenar.infinity.resources.chat_queue_error_enqueue
import com.promenar.infinity.resources.chat_queue_error_load
import com.promenar.infinity.resources.chat_queue_error_send
import com.promenar.infinity.resources.chat_queue_error_update
import com.promenar.infinity.resources.generation_background_service_stopped
import com.promenar.infinity.resources.generation_background_unavailable
import com.promenar.infinity.resources.generation_notifications_unavailable
import com.promenar.infinity.resources.legacy_root_marker_workspace_unavailable
import com.promenar.infinity.resources.local_inference_release_unavailable
import com.promenar.infinity.resources.secret_io_failed
import com.promenar.infinity.resources.state_save_failed
import com.promenar.infinity.resources.turn_memory_remove_failed
import com.promenar.infinity.resources.workspace_kind_private
import com.promenar.infinity.resources.workspace_missing_name
import com.promenar.infinity.resources.workspace_switch_notice
import com.promenar.infinity.ui.chat.manager.ApprovalManager
import com.promenar.infinity.ui.chat.manager.KgProvider
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.ui.chat.manager.registry.SkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.ui.common.providerDisplayName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource

actual typealias PlatformChatUri = Uri

internal actual fun parsePlatformChatUri(value: String): PlatformChatUri = Uri.parse(value)

internal actual fun fileToPlatformChatUri(file: java.io.File): PlatformChatUri = Uri.fromFile(file)

internal actual fun PlatformChatUri.pathOrNull(): String? = this.path

internal suspend fun resolveChatApprovalExecutionTarget(
    session: Session,
    assistantMessageId: String,
    identity: ApprovalCallIdentity,
    toolLookup: (String) -> ProtocolTool?,
    workspaceRepository: IWorkspaceRepository?,
    sshSessionHost: (String, String) -> String?,
    mounts: ExternalWorkspaceAccess? = null,
    sshHostStore: SshHostStore? = null,
    linuxFiles: com.promenar.infinity.ui.chat.manager.skills.LinuxSessionExternalWorkspaceAccess? = null,
    builtinFiles: com.promenar.infinity.ui.chat.manager.skills.BuiltinRealPathWorkspaceAccess? = null,
    sessionCommunicationTarget: (suspend (Session, String, String) -> String?)? = null,
    knowledgeAccessTarget: (suspend (Session, String, String) -> String?)? = null,
    productionLockTarget: (suspend (Session, String, String, String, String?) -> String?)? = null,
    comfyOverrideTarget: (suspend (String, String) -> String?)? = null,
): String? {
    val call = session.messages.firstOrNull { it.id == assistantMessageId }?.toolCalls.orEmpty()
        .firstOrNull { it.id == identity.toolCallId && it.name == identity.toolName } ?: return null
    val tool = toolLookup(identity.runtimeToolId) ?: return null
    return knowledgeAccessTarget?.invoke(session, call.name, call.arguments)
        ?: productionLockTarget?.invoke(session, assistantMessageId, call.name, call.arguments, identity.executionTarget)
        ?: comfyOverrideTarget?.invoke(call.name, call.arguments)
        ?: sessionCommunicationTarget?.invoke(session, call.name, call.arguments)
        ?: com.promenar.infinity.data.generation.resolveSessionToolTarget(
            session, tool, call.arguments, workspaceRepository, mounts, sshHostStore, sshSessionHost, linuxFiles, builtinFiles = builtinFiles,
        )
}

private fun androidStringResId(resource: StringResource): Int = when (resource) {
    Res.string.ask_user_answer_failed -> R.string.ask_user_answer_failed
    Res.string.ask_user_resume_failed -> R.string.ask_user_resume_failed
    Res.string.chat_branch_failed -> R.string.chat_branch_failed
    Res.string.chat_context_compacted_delta -> R.string.chat_context_compacted_delta
    Res.string.chat_context_compacting -> R.string.chat_context_compacting
    Res.string.chat_context_compaction_reason_auth -> R.string.chat_context_compaction_reason_auth
    Res.string.chat_context_compaction_reason_budget_exhausted -> R.string.chat_context_compaction_reason_budget_exhausted
    Res.string.chat_context_compaction_reason_context_limit -> R.string.chat_context_compaction_reason_context_limit
    Res.string.chat_context_compaction_reason_empty_output -> R.string.chat_context_compaction_reason_empty_output
    Res.string.chat_context_compaction_reason_network -> R.string.chat_context_compaction_reason_network
    Res.string.chat_context_compaction_reason_output_limit -> R.string.chat_context_compaction_reason_output_limit
    Res.string.chat_context_compaction_reason_provider_error -> R.string.chat_context_compaction_reason_provider_error
    Res.string.chat_context_compaction_reason_rate_limited -> R.string.chat_context_compaction_reason_rate_limited
    Res.string.chat_context_compaction_reason_route_unavailable -> R.string.chat_context_compaction_reason_route_unavailable
    Res.string.chat_context_compaction_reason_timeout -> R.string.chat_context_compaction_reason_timeout
    Res.string.chat_context_compaction_reason_unknown -> R.string.chat_context_compaction_reason_unknown
    Res.string.chat_context_compress_unavailable_generating -> R.string.chat_context_compress_unavailable_generating
    Res.string.chat_context_nothing_to_compress -> R.string.chat_context_nothing_to_compress
    Res.string.chat_delete_session_failed -> R.string.chat_delete_session_failed
    Res.string.chat_document_error_binary -> R.string.chat_document_error_binary
    Res.string.chat_document_error_empty -> R.string.chat_document_error_empty
    Res.string.chat_document_error_encoding -> R.string.chat_document_error_encoding
    Res.string.chat_document_error_read -> R.string.chat_document_error_read
    Res.string.chat_document_error_too_large -> R.string.chat_document_error_too_large
    Res.string.chat_document_error_unsupported -> R.string.chat_document_error_unsupported
    Res.string.chat_document_import_in_progress -> R.string.chat_document_import_in_progress
    Res.string.chat_image_read_failed -> R.string.chat_image_read_failed
    Res.string.chat_message_edit_failed -> R.string.chat_message_edit_failed
    Res.string.chat_queue_error_draft_after_enqueue -> R.string.chat_queue_error_draft_after_enqueue
    Res.string.chat_queue_error_draft_after_restore -> R.string.chat_queue_error_draft_after_restore
    Res.string.chat_queue_error_enqueue -> R.string.chat_queue_error_enqueue
    Res.string.chat_queue_error_load -> R.string.chat_queue_error_load
    Res.string.chat_queue_error_send -> R.string.chat_queue_error_send
    Res.string.chat_queue_error_update -> R.string.chat_queue_error_update
    Res.string.generation_background_service_stopped -> R.string.generation_background_service_stopped
    Res.string.generation_background_unavailable -> R.string.generation_background_unavailable
    Res.string.generation_notifications_unavailable -> R.string.generation_notifications_unavailable
    Res.string.legacy_root_marker_workspace_unavailable -> R.string.legacy_root_marker_workspace_unavailable
    Res.string.local_inference_release_unavailable -> R.string.local_inference_release_unavailable
    Res.string.secret_io_failed -> R.string.secret_io_failed
    Res.string.state_save_failed -> R.string.state_save_failed
    Res.string.turn_memory_remove_failed -> R.string.turn_memory_remove_failed
    Res.string.workspace_kind_private -> R.string.workspace_kind_private
    Res.string.workspace_missing_name -> R.string.workspace_missing_name
    Res.string.workspace_switch_notice -> R.string.workspace_switch_notice
    else -> error("未映射的 ChatViewModel 字符串资源：$resource")
}

/**
 * Android 构造入口兼容既有 `ChatViewModel(application, ...)` 调用，
 * 确保 `ChatViewModelTest`、`MainActivity` 与 `NavGraphAndroid` 零断裂。
 */
fun ChatViewModel(
    application: Application,
    sessionRepository: ISessionRepository,
    messageRepository: IMessageRepository,
    agentRepository: IAgentRepository,
    llmProvider: LlmProvider,
    providerRequestRouter: ProviderRequestRouter,
    configResolver: AgentConfigResolver,
    providerResolutionDispatcher: CoroutineDispatcher = Dispatchers.IO,
    localLlmProviderFactory: (String) -> LlmProvider = { modelId ->
        (application as InfinityApplication).generationLocalProviders.create(modelId)
    },
    embeddingClient: EmbeddingClient? = null,
    vectorStore: VectorStore? = null,
    textSplitter: RecursiveCharacterTextSplitter? = null,
    memoryManager: MemoryManager? = null,
    kgProvider: KgProvider? = null,
    skillRegistry: SkillRegistry? = null,
    sessionToolResolver: SessionToolResolver =
        (application as InfinityApplication).sessionToolResolver,
    exportSessionUseCase: ExportSessionUseCase? = null,
    fullContextDocumentReader: FullContextDocumentReader =
        FullContextDocumentReader(application.contentResolver),
    branchSessionUseCase: BranchSessionUseCase? = null,
    generationCoordinatorOverride: GenerationCoordinator? = null,
    generationPresentationStoreOverride: GenerationPresentationStore? = null,
    generationForegroundControllerOverride: GenerationForegroundController? = null,
    notificationPermissionGateway: NotificationPermissionGateway? = null,
    stringResourceResolverOverride: ((Int) -> String)? = null,
    sessionWorkspaceRootOverride: (suspend (String) -> Pair<String, String>)? = null,
    sshOwnerCloser: suspend (String) -> Unit = { owner ->
        (application as InfinityApplication).sshRuntime.closeOwner(owner)
    },
    sshOwnerPauser: suspend (String) -> Unit = { owner ->
        (application as InfinityApplication).sshRuntime.pauseOwner(owner)
    },
    sshOwnerResumer: suspend (String) -> Unit = { owner ->
        (application as InfinityApplication).sshRuntime.resumeOwner(owner)
    },
    sshCleanupDispatcher: CoroutineDispatcher = generationCleanupDispatcher,
    sshCleanupTimeoutMs: Long = GENERATION_CLEANUP_TIMEOUT_MS,
    contextCompactionService: ContextCompactionService =
        (application as InfinityApplication).contextCompactionService,
    contextUsageEstimator: suspend (String) -> ContextUsageEstimate =
        { sessionId -> (application as InfinityApplication).estimateContextUsage(sessionId) },
    workspaceLookupOverride: (suspend (String) -> WorkspaceEntity?)? = null,
    workspaceSwitchNoticeTextOverride: ((WorkspaceLabel, WorkspaceLabel) -> String)? = null,
    sessionGraphPortOverride: SessionGraphPort? = null,
    parameterSchemeRepositoryOverride: ParameterSchemeRepository? = null,
    composerQueueStoreOverride: ComposerQueueStore? = null,
    panelMessageListenerOverride: PanelMessageListener? = null,
    panelMessageScopeOverride: CoroutineScope? = null,
    composerDraftRecoveryOverride: ComposerDraftRecoveryStore? = null,
    secretInputCoordinator: SecretInputCoordinator =
        LazySecretInputCoordinator { (application as InfinityApplication).secretInputCoordinator },
    secretOutputController: SecretOutputController =
        LazySecretOutputController { (application as InfinityApplication).secretOutputController },
    draftDocumentBudgetEstimator: suspend (String, String, List<MessageDocumentAttachment>) -> DraftDocumentBudget =
        { id, text, documents -> (application as InfinityApplication).estimateDraftDocumentBudget(id, text, documents) },
    documentWorkspaceSaver: DocumentWorkspaceSaver =
        (application as InfinityApplication).documentWorkspaceSaver,
    tokenEstimateDispatcher: CoroutineDispatcher = Dispatchers.Default,
    tokenEstimateDebounceMs: Long = 80L,
    rawAttachmentReader: ChatRawAttachmentReader? = null,
): ChatViewModel {
    val app = application as InfinityApplication
    val store = app.chatStore
    val coordinator = generationCoordinatorOverride ?: app.generationCoordinator
    val presentationStore = generationPresentationStoreOverride ?: app.generationPresentationStore
    val foregroundController = generationForegroundControllerOverride ?: app.generationForegroundController
    val queueStore = composerQueueStoreOverride ?: app.composerQueueStore
    val draftRecovery = composerDraftRecoveryOverride ?: app.composerDraftRecovery
    val toolLedger = app.toolExecutionLedger

    val sessionManager = SessionManager(
        store = store,
        sessionRepository = sessionRepository,
        coordinatedDelete = { id: String, keepFiles: Boolean -> app.deleteSessionRecoverably(id, keepFiles) },
        coordinatedRetentionDelete = { id, mode -> app.deleteSessionRecoverably(id, mode) },
    )
    val messageManager = MessageManager(
        store,
        messageRepository,
        sessionRepository,
        memoryLifecycle = app.conversationMemoryLifecycle,
        stateBoardRepository = app.stateBoardRepository,
        isSessionGenerating = coordinator::isSessionBusy,
    )
    val toolExecutor = ToolExecutor(
        store,
        messageManager,
        skillRegistry,
        sessionToolResolver,
        app.taskRepository,
        toolLedger,
        app.sessionExecutionGate,
        grantVerifier = app::verifyTargetGrant,
        liveOutput = app.toolLiveOutputStore,
        afterTools = { sessionId ->
            try { app.reconcileBranchWorkspace(sessionId) } finally { runCatching { app.gitStatusCache.invalidateAll() } }
        },
    )
    val taskPlanActions = TaskPlanActions(app.taskRepository)
    val approvalManager = ApprovalManager(
        store,
        toolLedger,
        messageManager,
        sessionRepository,
        app.sessionExecutionGate,
        app.toolAllowlistStore,
        resolveExecutionTarget = { session, assistantMessageId, identity ->
            resolveChatApprovalExecutionTarget(
                session, assistantMessageId, identity,
                toolLookup = { runtimeId -> skillRegistry?.getSkillByRuntimeToolId(runtimeId)?.toProtocolTool() },
                workspaceRepository = app.workspaceRepository,
                sshSessionHost = app.sshRuntime::sessionHost,
                mounts = app.externalFolderManager,
                sshHostStore = app.sshHostStore,
                linuxFiles = app.linuxSessionFiles,
                builtinFiles = app.builtinSessionFiles,
                sessionCommunicationTarget = app::sessionCommunicationApprovalTarget,
                knowledgeAccessTarget = app::knowledgeAccessApprovalTarget,
                productionLockTarget = { currentSession, msgId, toolName, arguments, expectedTarget ->
                    if (toolName != "production_update") null else {
                        val validArgs = (com.promenar.infinity.domain.tool.ToolArgumentsValidator()
                            .validate(arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
                        val ops = validArgs?.get("operations") as? kotlinx.serialization.json.JsonArray
                        val reason = validArgs?.let {
                            runCatching { com.promenar.infinity.data.production.ProductionLockApprovalPlanner.extractReason(it) }.getOrDefault("")
                        }.orEmpty()
                        ops?.let {
                            app.productionRepository
                                .preflightLockApproval(currentSession.id, msgId, it, reason, expectedTarget = expectedTarget)
                                ?.authorizationTarget
                        }
                    }
                },
                comfyOverrideTarget = { toolName, arguments ->
                    if (toolName != "comfy_run_workflow") null else {
                        val validArgs = (com.promenar.infinity.domain.tool.ToolArgumentsValidator()
                            .validate(arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments
                        validArgs?.let {
                            com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner
                                .analyze(app.comfyMedia.repository, it)
                                ?.authorizationTarget
                        }
                    }
                },
            )
        },
        resolveAllowlistScope = app::resolveToolAllowlistScope,
        timedGrants = app.timedApprovalGrants,
    )

    val stringResolver = object : ChatViewModelStringResolver {
        override fun resolve(resource: StringResource): String {
            val resId = androidStringResId(resource)
            return stringResourceResolverOverride?.invoke(resId) ?: application.getString(resId)
        }

        override fun format(resource: StringResource, vararg args: Any): String {
            val resId = androidStringResId(resource)
            val override = stringResourceResolverOverride
            return if (override != null) {
                String.format(java.util.Locale.getDefault(), override(resId), *args)
            } else {
                application.getString(resId, *args)
            }
        }
    }

    val host = ChatViewModelHost(
        store = store,
        composerQueueStore = queueStore,
        composerDraftRecovery = draftRecovery,
        generationCoordinator = coordinator,
        generationPresentationStore = presentationStore,
        generationForegroundController = foregroundController,
        sessionManager = sessionManager,
        messageManager = messageManager,
        toolExecutor = toolExecutor,
        approvalManager = approvalManager,
        taskPlanActions = taskPlanActions,
        timedApprovalGrants = app.timedApprovalGrants,
        askUserLedger = app.askUserLedger,
        stateBoardRepository = app.stateBoardRepository,
        productionRepository = app.productionRepository,
        productionMediaQueueFlow = app.installedProductionMediaRuntime.map { it?.queue },
        sessionGraphPort = { sessionGraphPortOverride ?: app.sessionGraphPort },
        parameterSchemeRepository = { parameterSchemeRepositoryOverride ?: app.parameterSchemeRepository },
        database = { app.database },
        availableMcpServersFlow = app.skillRepository.getAllMcpServers(),
        removeTurnMemory = { sessionId, assistantMessageId ->
            app.conversationMemoryLifecycle.removeTurn(sessionId, assistantMessageId)
        },
        rewriteTurnMemory = { sessionId, assistantMessageId ->
            app.conversationMemoryLifecycle.rewriteTurn(sessionId, assistantMessageId)
        },
        canEmbedMemory = { app.memoryManager.canEmbed },
        citationStore = { app.roomKnowledgeCitationRepository },
        workspaceLookup = workspaceLookupOverride ?: { id -> app.database.workspaceDao().getById(id) },
        sessionWorkspaceRoot = sessionWorkspaceRootOverride ?: { sessionId ->
            val root = app.workspaceRepository.ensureSessionRoot(sessionId)
            root.uuid to root.physicalRootPath
        },
        registerDirectoryBusyCheck = { check -> app.registerDirectoryWorkspaceBusyCheck(check) },
        onSelectSessionInteraction = { sessionId -> app.generationInteractions.selectSession(sessionId) },
        onCheckSessionRunMode = { sessionId -> app.checkSessionRunMode(sessionId) },
        gitCredentialStore = { app.gitCredentialStore },
        saveTargetsLoader = {
            SecretSaveTargets(
                sshHosts = app.sshHostStore.observeHosts().first().map { SecretSaveTargets.Target(it.id, it.alias) },
                providers = ProviderManager.getInstance().providers.value.map {
                    SecretSaveTargets.Target(it.id, providerDisplayName(it.name, it.protocolType, app.resources))
                },
                gitHosts = app.gitCredentialStore.credentials.value.map { it.host to it.username },
            )
        },
        annotationStore = {
            ImageAnnotationStore(
                app.workspaceMediaStore,
                app.workspaceMediaResolver,
                java.io.File(application.filesDir, "image_annotation_previews"),
            )
        },
        canSaveImageAnnotation = { sessionId -> app.workspaceMediaStore.canSave(sessionId) },
        openUriInputStream = { uri -> application.contentResolver.openInputStream(uri) },
        ragSettingsStore = {
            application.getSharedPreferences("rag_settings", android.content.Context.MODE_PRIVATE).asKeyValueStore("rag_settings")
        },
        panelMessageListener = { panelMessageListenerOverride ?: app.productionReviewDispatcher },
        panelMessageScope = { panelMessageScopeOverride ?: app.productionReviewScope },
        documentReader = ChatDocumentReader { uri -> fullContextDocumentReader.read(uri) },
        documentWorkspaceSaver = documentWorkspaceSaver,
        rawAttachmentReader = rawAttachmentReader,
        contextCompactionService = contextCompactionService,
        contextUsageEstimator = contextUsageEstimator,
        draftDocumentBudgetEstimator = draftDocumentBudgetEstimator,
        secretInputCoordinator = secretInputCoordinator,
        secretOutputController = secretOutputController,
        sshOwnerCloser = sshOwnerCloser,
        sshOwnerPauser = sshOwnerPauser,
        sshOwnerResumer = sshOwnerResumer,
        onAnnounceKeptFiles = { result -> com.promenar.infinity.ui.workspace.announceKeptFiles(application, result) },
        stringResolver = stringResolver,
        providerManager = { runCatching { ProviderManager.getInstance() }.getOrNull() },
        localWorkspaceBindings = if (workspaceLookupOverride == null) {
            com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore(app.database)
        } else null,
    )

    return ChatViewModel(
        host = host,
        sessionRepository = sessionRepository,
        messageRepository = messageRepository,
        agentRepository = agentRepository,
        llmProvider = llmProvider,
        providerRequestRouter = providerRequestRouter,
        configResolver = configResolver,
        providerResolutionDispatcher = providerResolutionDispatcher,
        localLlmProviderFactory = localLlmProviderFactory,
        embeddingClient = embeddingClient,
        vectorStore = vectorStore,
        textSplitter = textSplitter,
        memoryManager = memoryManager,
        kgProvider = kgProvider,
        skillRegistry = skillRegistry,
        sessionToolResolver = sessionToolResolver,
        exportSessionUseCase = exportSessionUseCase,
        branchSessionUseCase = branchSessionUseCase,
        notificationPermissionGateway = notificationPermissionGateway,
        sshCleanupDispatcher = sshCleanupDispatcher,
        sshCleanupTimeoutMs = sshCleanupTimeoutMs,
        workspaceSwitchNoticeTextOverride = workspaceSwitchNoticeTextOverride,
        tokenEstimateDispatcher = tokenEstimateDispatcher,
        tokenEstimateDebounceMs = tokenEstimateDebounceMs,
    )
}

internal actual fun platformChatViewModelFactory(
    application: LegacyApplication,
    generationCoordinatorOverride: GenerationCoordinator?,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = application as InfinityApplication
        return ChatViewModel(
            application = application,
            sessionRepository = app.sessionRepository,
            messageRepository = app.messageRepository,
            agentRepository = app.agentRepository,
            llmProvider = app.llmProvider,
            providerRequestRouter = app.providerRequestRouter,
            configResolver = app.configResolver,
            providerResolutionDispatcher = Dispatchers.IO,
            rawAttachmentReader = AndroidRawAttachmentReader(application.contentResolver),
            localLlmProviderFactory = { modelId ->
                app.generationLocalProviders.create(modelId)
            },
            embeddingClient = app.embeddingClient,
            vectorStore = app.vectorStore,
            textSplitter = app.textSplitter,
            memoryManager = app.memoryManager,
            kgProvider = app.kgProvider,
            skillRegistry = app.skillRegistry,
            exportSessionUseCase = ExportSessionUseCase(
                app.messageRepository as com.promenar.infinity.domain.repository.IMessageRepository,
                app.sessionRepository as com.promenar.infinity.domain.repository.ISessionRepository,
            ),
            branchSessionUseCase = BranchSessionUseCase(
                app.database,
                canvasStore = LazyCanvasStore { app.canvasStore },
                branchTitle = { title ->
                    application.getString(R.string.chat_branch_title, title)
                },
            ),
            generationCoordinatorOverride = generationCoordinatorOverride,
            notificationPermissionGateway = {
                val prefs = application.getSharedPreferences(GENERATION_NOTIFICATION_PERMISSION_PREFS, 0)
                NotificationPermissionPromptState(
                    sdkInt = android.os.Build.VERSION.SDK_INT,
                    granted = android.os.Build.VERSION.SDK_INT < 33 ||
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            application,
                            android.Manifest.permission.POST_NOTIFICATIONS,
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED,
                    alreadyAsked = prefs.getBoolean(GENERATION_NOTIFICATION_PERMISSION_ASKED, false),
                )
            },
        ) as T
    }
}

private class LazySecretInputCoordinator(provider: () -> SecretInputCoordinator) : SecretInputCoordinator {
    private val delegate = lazy(LazyThreadSafetyMode.SYNCHRONIZED, provider)
    override fun observePending(sessionId: String): Flow<PendingSecretInput?> =
        flow { emitAll(delegate.value.observePending(sessionId)) }
    override suspend fun submit(expected: PendingSecretInput, value: CharArray, username: String?): SecretInputOutcome? =
        delegate.value.submit(expected, value, username)
    override suspend fun cancel(expected: PendingSecretInput): SecretInputOutcome? =
        delegate.value.cancel(expected)
    override suspend fun completeWithGitHubLogin(expected: PendingSecretInput): SecretInputOutcome? =
        delegate.value.completeWithGitHubLogin(expected)
    override fun observeHistory(sessionId: String): Flow<List<SecretInputRecord>> =
        flow { emitAll(delegate.value.observeHistory(sessionId)) }
}

private class LazySecretOutputController(provider: () -> SecretOutputController) : SecretOutputController {
    private val delegate = lazy(LazyThreadSafetyMode.SYNCHRONIZED, provider)
    override fun observeCards(sessionId: String): Flow<List<SecretOutputCard>> =
        flow { emitAll(delegate.value.observeCards(sessionId)) }
    override fun reveal(sessionId: String, name: String): CharArray? = delegate.value.reveal(sessionId, name)
    override suspend fun saveAs(
        sessionId: String,
        name: String,
        destination: SecretDestination,
        username: String?,
    ): SecretInputOutcome = delegate.value.saveAs(sessionId, name, destination, username)
    override fun destroy(sessionId: String, name: String) = delegate.value.destroy(sessionId, name)
}
