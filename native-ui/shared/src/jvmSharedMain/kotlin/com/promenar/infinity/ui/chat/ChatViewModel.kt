package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.branch.BranchSessionService
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.repository.interactiveToolNames
import com.promenar.infinity.domain.tool.hasAsyncInteractiveWait
import com.promenar.infinity.domain.branch.BranchControls
import com.promenar.infinity.domain.branch.BranchPlanAnswer
import com.promenar.infinity.domain.branch.PendingBranchPlan

import com.promenar.infinity.ui.production.observeEntry
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyApplication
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
import org.jetbrains.compose.resources.StringResource
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.generation.ContextCompactionFailureReason
import com.promenar.infinity.data.session.EditedUserMessagePayload
import com.promenar.infinity.data.generation.isContextCompactionNotice
import com.promenar.infinity.data.workspace.isWorkspaceSwitchNotice
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.chat.DEFAULT_HISTORY_WINDOW_SIZE
import com.promenar.infinity.domain.chat.HISTORY_WINDOW_PAGE_STEP
import com.promenar.infinity.domain.chat.HistoryWindowState
import com.promenar.infinity.domain.media.ImageAnnotation
import com.promenar.infinity.domain.media.ImageAnnotationExport
import com.promenar.infinity.data.media.annotation.ImageAnnotationPreviewCodec
import com.promenar.infinity.data.media.annotation.ImageAnnotationStore
import com.promenar.infinity.data.media.annotation.ImageAnnotationContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.model.ApprovalRequest
import com.promenar.infinity.data.model.InferenceParams
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageQuote
import com.promenar.infinity.data.chat.queue.ComposerQuoteDraft
import com.promenar.infinity.data.chat.queue.ComposerQuotes
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.PostProcessStatus
import com.promenar.infinity.data.model.PostProcessTask
import com.promenar.infinity.data.model.PostProcessType
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.params.sampling
import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.model.UpdateMessageOptions
import com.promenar.infinity.data.model.RagMetadata
import com.promenar.infinity.data.model.RagPhase
import com.promenar.infinity.data.model.RagProgress
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.document.AGENT_INLINE_DOCUMENT_BYTES
import com.promenar.infinity.data.document.DocumentReadRejectReason
import com.promenar.infinity.data.document.DocumentReadResult
import com.promenar.infinity.data.document.DocumentTextDecoding
import com.promenar.infinity.data.document.DocumentWorkspaceBytesSaveResult
import com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure
import com.promenar.infinity.data.document.MAX_RAW_WORKSPACE_ATTACHMENT_BYTES
import com.promenar.infinity.data.document.RawAttachmentReadResult
import com.promenar.infinity.utils.InfinityLogger
import com.promenar.infinity.data.model.PhaseStatus
import com.promenar.infinity.data.model.findModelSpec
import com.promenar.infinity.domain.usecase.AgentConfigResolver
import com.promenar.infinity.domain.usecase.ExportSessionUseCase
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.domain.usecase.resolvedKeepRecentTurns
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.TurnMemoryState
import com.promenar.infinity.data.model.turnMemory
import com.promenar.infinity.data.rag.ConversationReachStats
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.rag.RetrievalScopeResolver
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.rag.MemoryManagerRagAdapter
import com.promenar.infinity.data.rag.RecursiveCharacterTextSplitter
import com.promenar.infinity.data.rag.VectorStore
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ImageInput
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.generation.ChatGenerationRunner
import com.promenar.infinity.data.generation.ChatGenerationRuntime
import com.promenar.infinity.data.repository.IMessageRepository
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.session.BranchSessionResult
import com.promenar.infinity.data.session.BranchSessionUseCase
import com.promenar.infinity.data.sync.realtime.ChatStoreRemoteSyncBridge
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.ui.chat.manager.ApprovalManager
import com.promenar.infinity.ui.chat.manager.ContextBuilder
import com.promenar.infinity.ui.chat.manager.ContextBuilderParams
import com.promenar.infinity.ui.chat.manager.ContextBuilderResult
import com.promenar.infinity.ui.chat.manager.KgProvider
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.ui.chat.manager.messageRemovalIds
import com.promenar.infinity.ui.chat.manager.PostProcessor
import com.promenar.infinity.ui.chat.manager.SessionManager
import com.promenar.infinity.ui.chat.manager.ToolExecutor
import com.promenar.infinity.ui.common.status.UiStatusNotice
import com.promenar.infinity.data.chat.queue.ComposerQueueStore
import com.promenar.infinity.data.chat.queue.QueuePauseReason
import com.promenar.infinity.data.chat.queue.QueuedMessage
import com.promenar.infinity.data.chat.queue.PanelMessageOrigin
import com.promenar.infinity.data.production.PanelMessageListener
import com.promenar.infinity.domain.generation.GenerationPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

enum class GenerationStatus {
    IDLE,
    UPLOADING,
    THINKING,
    RECEIVING,
    COMPLETED,
    ERROR
}

/** 面板发送结果：开轮、入队，或按原因暂不能发送（文档导入中、有待批准项、目标会话不是当前会话或已不存在）。 */
enum class PanelSendResult { STARTED, QUEUED, IMPORTING, APPROVAL_PENDING, UNAVAILABLE }

internal fun mergeToolCallsById(
    existing: List<ToolCall>,
    incoming: List<ToolCall>,
): List<ToolCall> {
    val merged = linkedMapOf<String, ToolCall>()
    existing.forEach { call -> merged.putIfAbsent(call.id, call) }
    incoming.forEach { call ->
        val previous = merged[call.id]
        merged[call.id] = if (previous == null) {
            call
        } else {
            previous.copy(
                name = call.name.ifBlank { previous.name },
                arguments = call.arguments.ifBlank { previous.arguments },
            )
        }
    }
    return merged.values.toList()
}

internal fun stableFallbackToolCallId(
    prefix: String,
    name: String,
    arguments: String,
    index: Int,
): String {
    val raw = "$prefix\u0000$name\u0000$arguments\u0000$index"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
    return "${prefix}_" + digest.take(16).joinToString("") { "%02x".format(it) }
}

/** 跨端附件 URI 句柄：Android 为 `android.net.Uri` 别名，Desktop 为文件路径/URI 包装。 */
expect abstract class PlatformChatUri {
    abstract override fun toString(): String
}

internal expect fun parsePlatformChatUri(value: String): PlatformChatUri

internal expect fun fileToPlatformChatUri(file: java.io.File): PlatformChatUri

internal expect fun PlatformChatUri.pathOrNull(): String?

internal expect fun platformChatViewModelFactory(
    application: LegacyApplication,
    generationCoordinatorOverride: com.promenar.infinity.domain.generation.GenerationCoordinator?,
): ViewModelProvider.Factory

/** 跨端全文文档附件读取器：Android 接入 ContentResolver，Desktop 接入 DesktopDocumentReader。 */
fun interface ChatDocumentReader {
    suspend fun read(uri: PlatformChatUri): DocumentReadResult
}

fun interface ChatRawAttachmentReader {
    suspend fun readRaw(uri: PlatformChatUri, maxBytes: Long): RawAttachmentReadResult

    suspend fun readRaw(uri: PlatformChatUri): RawAttachmentReadResult =
        readRaw(uri, MAX_RAW_WORKSPACE_ATTACHMENT_BYTES)
}

/** 跨端文案解析器，避免 ViewModel 层强依赖 Android Context/Resources。 */
interface ChatViewModelStringResolver {
    fun resolve(resource: StringResource): String

    fun format(resource: StringResource, vararg args: Any): String =
        String.format(java.util.Locale.getDefault(), resolve(resource), *args)
}

/**
 * [ChatViewModel] 的显式宿主依赖容器：Android 与 Desktop 分别从各自应用图组装，
 * 彻底解耦 `AndroidViewModel` 与 `InfinityApplication`。
 */
class ChatViewModelHost(
    val store: ChatStore,
    val composerQueueStore: ComposerQueueStore,
    val composerDraftRecovery: com.promenar.infinity.data.chat.queue.ComposerDraftRecoveryStore,
    val generationCoordinator: com.promenar.infinity.domain.generation.GenerationCoordinator,
    val generationPresentationStore: com.promenar.infinity.data.generation.GenerationPresentationStore,
    val generationForegroundController: com.promenar.infinity.background.generation.GenerationForegroundController,
    val sessionManager: SessionManager,
    val messageManager: MessageManager,
    val toolExecutor: ToolExecutor,
    val approvalManager: ApprovalManager,
    val taskPlanActions: TaskPlanActions,
    val timedApprovalGrants: com.promenar.infinity.data.approval.TimedApprovalGrantStore,
    val askUserLedger: com.promenar.infinity.data.repository.AskUserLedgerRepository,
    val stateBoardRepository: com.promenar.infinity.data.repository.StateBoardRepository,
    val productionRepository: com.promenar.infinity.data.repository.ProductionRepository,
    val productionMediaQueueFlow: kotlinx.coroutines.flow.Flow<com.promenar.infinity.domain.mediagen.MediaGenerationQueue?>,
    val sessionGraphPort: () -> com.promenar.infinity.data.rag.SessionGraphPort,
    val parameterSchemeRepository: () -> com.promenar.infinity.data.repository.ParameterSchemeRepository,
    val database: () -> com.promenar.infinity.data.local.db.InfinityDatabase,
    val availableMcpServersFlow: kotlinx.coroutines.flow.Flow<List<com.promenar.infinity.data.local.db.entity.McpServerEntity>>,
    val removeTurnMemory: suspend (sessionId: String, assistantMessageId: String) -> Unit,
    val rewriteTurnMemory: suspend (sessionId: String, assistantMessageId: String) -> Int,
    val canEmbedMemory: () -> Boolean,
    val citationStore: () -> com.promenar.infinity.data.library.ask.RoomKnowledgeCitationRepository,
    val workspaceLookup: suspend (String) -> com.promenar.infinity.data.local.db.entity.WorkspaceEntity?,
    val sessionWorkspaceRoot: suspend (String) -> Pair<String, String>,
    val registerDirectoryBusyCheck: ((String) -> Boolean) -> AutoCloseable?,
    val onSelectSessionInteraction: (String) -> Unit,
    val onCheckSessionRunMode: suspend (String) -> Unit,
    val gitCredentialStore: () -> com.promenar.infinity.data.git.remote.GitCredentialStore,
    val saveTargetsLoader: suspend () -> SecretSaveTargets,
    val annotationStore: () -> ImageAnnotationStore,
    val canSaveImageAnnotation: suspend (String) -> Boolean,
    val openUriInputStream: (PlatformChatUri) -> InputStream?,
    val ragSettingsStore: () -> KeyValueStore,
    val panelMessageListener: () -> PanelMessageListener?,
    val panelMessageScope: () -> CoroutineScope,
    val documentReader: ChatDocumentReader,
    val documentWorkspaceSaver: com.promenar.infinity.data.document.DocumentWorkspaceSaver,
    val contextCompactionService: com.promenar.infinity.data.generation.ContextCompactionService,
    val contextUsageEstimator: suspend (String) -> com.promenar.infinity.data.generation.ContextUsageEstimate,
    val draftDocumentBudgetEstimator: suspend (String, String, List<MessageDocumentAttachment>) -> com.promenar.infinity.data.generation.DraftDocumentBudget,
    val secretInputCoordinator: com.promenar.infinity.domain.secret.SecretInputCoordinator,
    val secretOutputController: com.promenar.infinity.domain.secret.SecretOutputController,
    val sshOwnerCloser: suspend (String) -> Unit,
    val sshOwnerPauser: suspend (String) -> Unit,
    val sshOwnerResumer: suspend (String) -> Unit,
    val onAnnounceKeptFiles: suspend (com.promenar.infinity.data.session.SessionDeletionResult) -> Unit,
    val stringResolver: ChatViewModelStringResolver,
    val providerManager: () -> ProviderManager? = { runCatching { ProviderManager.getInstance() }.getOrNull() },
    val onCleared: () -> Unit = {},
    val rawAttachmentReader: ChatRawAttachmentReader? = null,
    val localWorkspaceBindings: com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore? = null,
)

private val RAW_FALLBACK_REASONS = setOf(
    DocumentReadRejectReason.DocumentTooLarge,
    DocumentReadRejectReason.UnsupportedDocument,
    DocumentReadRejectReason.BinaryContent,
    DocumentReadRejectReason.InvalidTextEncoding,
)
private val RAW_TEXT_APPLICATION_TYPES = setOf("application/json", "application/xml", "application/yaml")

private sealed interface RawWorkspaceImport {
    data class Success(val attachment: MessageDocumentAttachment) : RawWorkspaceImport
    data class Failure(val message: String) : RawWorkspaceImport
}

private const val MAX_ANNOTATED_PREVIEW_BYTES = 50 * 1024 * 1024

/** 有界读取图片流，杜绝无界 readBytes 引发 OOM。 */
private fun readBoundedChatImageBytes(input: InputStream, maxBytes: Int = MAX_ANNOTATED_PREVIEW_BYTES): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        total += read
        if (total > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

internal data class ChatStreamingOverlay(
    val content: String = "",
    val messageId: String? = null,
)

data class ChatUiState(
    val session: Session? = null,
    val agentName: String = "",
    /** 时间线窗口。需要完整历史的会话操作使用 [session]。 */
    val messages: List<Message> = emptyList(),
    val isGenerating: Boolean = false,
    val isLoading: Boolean = false,
    val status: GenerationStatus = GenerationStatus.IDLE,
    val streamingContent: String = "",
    val streamingMessageId: String? = null,
    val error: String? = null,
    val generationNotice: UiStatusNotice? = null,
    val generationFailureSurface: com.promenar.infinity.data.generation.GenerationFailureSurface? = null,
    val backgroundWarning: BackgroundGenerationWarning? = null,
    val approvalRequest: ApprovalRequest? = null,
    val isApprovalSubmitting: Boolean = false,
    val historyWindow: HistoryWindowState = HistoryWindowState(),
    /** 重试中的替换消息已排除，供目录检索窗口外的同一份历史，保留稳定列表引用。 */
    val directoryMessages: List<Message>? = null,
)

internal data class EffectiveApprovalExecutionState(
    val isGenerating: Boolean,
    val phase: com.promenar.infinity.domain.generation.GenerationPhase?,
    val status: GenerationStatus,
)

/**
 * 审批批准后、已批准工具尚未执行完成且下一轮生成任务尚未接棒前，协调器仍停在 WAITING_APPROVAL。
 * 批准执行期间将界面状态覆盖为工具执行态，避免输入框停止按钮、浮岛流光、运行坞与宠物停留在黄色审批等待态。
 */
internal fun resolveEffectiveApprovalExecutionState(
    coordinatorGenerating: Boolean,
    rawPhase: com.promenar.infinity.domain.generation.GenerationPhase?,
    rawStatus: GenerationStatus,
    isApprovalExecuting: Boolean,
): EffectiveApprovalExecutionState {
    if (!isApprovalExecuting) {
        return EffectiveApprovalExecutionState(
            isGenerating = coordinatorGenerating,
            phase = rawPhase,
            status = rawStatus,
        )
    }
    val phaseNeedsOverride = rawPhase == null ||
        rawPhase == com.promenar.infinity.domain.generation.GenerationPhase.WAITING_APPROVAL ||
        rawPhase in setOf(
            com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED,
            com.promenar.infinity.domain.generation.GenerationPhase.FAILED,
            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED,
            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED,
        )
    return EffectiveApprovalExecutionState(
        isGenerating = true,
        phase = if (phaseNeedsOverride) com.promenar.infinity.domain.generation.GenerationPhase.EXECUTING_TOOLS else rawPhase,
        status = if (phaseNeedsOverride) GenerationStatus.THINKING else rawStatus,
    )
}

enum class BackgroundWarningKind { FGS_UNAVAILABLE, NOTIFICATIONS_UNAVAILABLE }
/**
 * 删除后的撤销提示：[count] 为被删除的气泡数（用户消息与整轮回复各计一条），
 * [withMemory] 表示其中有已记入记忆的回复，提示需说明记忆一并删除。
 */
data class DeletionUndo(val token: String, val count: Int, val withMemory: Boolean = false)

/** 用户在待办面板上“标记完成”后可撤销的记录；[previousStatuses] 为各步骤原状态。 */
data class TaskCompletionUndo(
    val token: String,
    val sessionId: String,
    val previousStatuses: Map<String, String>,
)

data class BackgroundGenerationWarning(
    val taskId: String,
    val kind: BackgroundWarningKind,
    val message: String,
)
data class BackgroundServiceStoppedError(val taskId: String, val message: String)
data class NotificationPermissionRequest(val taskId: String)

data class EditedAttachmentPreparationResult(
    val imageDataUrls: List<String> = emptyList(),
    val documents: List<MessageDocumentAttachment> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * 等待通知权限裁决的待发送轮次：仅当 [BackgroundGenerationPolicy.REQUIRES_PERMISSION] 时暂存，
 * 取得系统权限结果后再按授权/拒绝恢复为后台或仅前台生成。
 */
internal data class PendingPermissionTurn(
    val token: String,
    val sessionId: String,
    val text: String,
    val imageDataUrls: List<String>,
    val documents: List<MessageDocumentAttachment>,
    val assistantMessageIdsToReplace: Set<String> = emptySet(),
    val reuseUserMessageId: String? = null,
    val quotes: List<MessageQuote> = emptyList(),
    val imageAnnotations: List<ImageAnnotation?> = emptyList(),
    val imageAnnotationContext: ImageAnnotationContext? = null,
    val consumeComposerDraft: Boolean = true,
    val editedUser: EditedUserMessagePayload? = null,
)

internal fun ContextBuilderResult.hasPersistableRagContext(): Boolean =
    ragContext.isNotBlank() || ragReferences.isNotEmpty() || citations.isNotEmpty() ||
        kgPaths.isNotEmpty() || ragUsage != null || ragTrace != null

private fun DocumentReadRejectReason.userMessage(resolve: (StringResource) -> String): String = when (this) {
    DocumentReadRejectReason.UnsupportedDocument -> resolve(Res.string.chat_document_error_unsupported)
    DocumentReadRejectReason.EmptyDocument -> resolve(Res.string.chat_document_error_empty)
    DocumentReadRejectReason.DocumentTooLarge -> resolve(Res.string.chat_document_error_too_large)
    DocumentReadRejectReason.BinaryContent -> resolve(Res.string.chat_document_error_binary)
    DocumentReadRejectReason.InvalidTextEncoding -> resolve(Res.string.chat_document_error_encoding)
    DocumentReadRejectReason.ReadFailed -> resolve(Res.string.chat_document_error_read)
}

internal fun ContextBuilderResult.toMessageRagUpdateOptions(): UpdateMessageOptions? {
    if (ragReferences.isEmpty() && citations.isEmpty() && kgPaths.isEmpty() && ragTrace == null) return null
    // 检索未命中也要留下记录，回复上才能显示“已检索但未命中”而不是什么都不显示。
    val hasReferenceMetadata = ragReferences.isNotEmpty() || citations.isNotEmpty() || ragTrace != null
    return UpdateMessageOptions(
        ragReferences = ragReferences.ifEmpty { null },
        citations = citations.ifEmpty { null },
        kgPaths = kgPaths.ifEmpty { null },
        ragMetadata = if (hasReferenceMetadata) {
            RagMetadata(
                chunkCount = ragReferences.size,
                totalTokens = ragUsage?.ragSystem ?: 0,
                retrievalTimeMs = ragTrace?.searchTimeMs ?: 0,
                trace = ragTrace,
            )
        } else null,
    )
}

class ChatViewModel(
    private val host: ChatViewModelHost,
    private val sessionRepository: ISessionRepository,
    private val messageRepository: IMessageRepository,
    private val agentRepository: IAgentRepository,
    private val llmProvider: LlmProvider,
    providerRequestRouter: ProviderRequestRouter,
    private val configResolver: AgentConfigResolver,
    providerResolutionDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val localLlmProviderFactory: (String) -> LlmProvider = { error("本地模型推理在当前平台不可用") },
    private val embeddingClient: EmbeddingClient? = null,
    private val vectorStore: VectorStore? = null,
    private val textSplitter: RecursiveCharacterTextSplitter? = null,
    private val memoryManager: MemoryManager? = null,
    private val kgProvider: KgProvider? = null,
    private val skillRegistry: com.promenar.infinity.ui.chat.manager.registry.SkillRegistry? = null,
    private val sessionToolResolver: com.promenar.infinity.data.generation.SessionToolResolver,
    private val exportSessionUseCase: ExportSessionUseCase? = null,
    private val branchSessionUseCase: BranchSessionUseCase? = null,
    notificationPermissionGateway:
        com.promenar.infinity.background.generation.NotificationPermissionGateway? = null,
    private val sshCleanupDispatcher: CoroutineDispatcher = com.promenar.infinity.data.generation.generationCleanupDispatcher,
    private val sshCleanupTimeoutMs: Long = com.promenar.infinity.data.generation.GENERATION_CLEANUP_TIMEOUT_MS,
    /** 切换提示文案；为 null 时按应用资源本地化。 */
    private val workspaceSwitchNoticeTextOverride: ((
        com.promenar.infinity.data.workspace.WorkspaceLabel,
        com.promenar.infinity.data.workspace.WorkspaceLabel,
    ) -> String)? = null,
    private val tokenEstimateDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val tokenEstimateDebounceMs: Long = 80L,
) : ViewModel() {

    private val sshOwnerCloser: suspend (String) -> Unit = host.sshOwnerCloser
    private val sshOwnerPauser: suspend (String) -> Unit = host.sshOwnerPauser
    private val sshOwnerResumer: suspend (String) -> Unit = host.sshOwnerResumer
    private val contextCompactionService = host.contextCompactionService
    private val contextUsageEstimator = host.contextUsageEstimator
    private val draftDocumentBudgetEstimator = host.draftDocumentBudgetEstimator
    private val documentWorkspaceSaver = host.documentWorkspaceSaver
    private val fullContextDocumentReader = host.documentReader
    private val store = host.store
    private val composerQueueStore = host.composerQueueStore
    private val composerDraftRecovery = host.composerDraftRecovery
    private val _composerQueue = MutableStateFlow(ComposerQueueUiState())
    val composerQueue: StateFlow<ComposerQueueUiState> = _composerQueue
    private val queueMutexes = ConcurrentHashMap<String, Mutex>()
    private fun queueMutex(sessionId: String) = queueMutexes.getOrPut(sessionId) { Mutex() }
    private val queueSubmissions = mutableMapOf<String, QueuedMessage>()
    private val queueUserMessageIds = mutableMapOf<String, String>()
    private class PanelSubmission(val origin: PanelMessageOrigin, var userMessageId: String? = null, var accepted: Boolean = false)
    private val panelSubmissions = ConcurrentHashMap<String, PanelSubmission>()
    private val panelMessageScope: CoroutineScope get() = host.panelMessageScope()

    private fun postPanelMessage(sessionId: String, origin: PanelMessageOrigin?, delivered: Boolean) {
        if (origin == null) return
        val listener = try { host.panelMessageListener() }
        catch (_: Exception) { InfinityLogger.diagnostic("production_review.callback_failed", emptyMap()); return }
            ?: return
        val withdrawal = if (delivered) null else listener.captureWithdrawal(sessionId, origin)
        panelMessageScope.launch {
            try {
                if (delivered) listener.delivered(sessionId, origin) else withdrawal?.invoke()
            } catch (_: Exception) {
                InfinityLogger.diagnostic("production_review.callback_failed", mapOf("delivered" to delivered.toString()))
            }
        }
    }

    private fun settlePanelSubmission(sessionId: String, submission: PanelSubmission) {
        if (!panelSubmissions.remove(sessionId, submission)) return
        if (submission.accepted && composerQueueStore.handlesPanelMessages) return
        panelMessageScope.launch {
            val persisted = try { submission.userMessageId?.let { withContext(Dispatchers.IO) { messageRepository.getById(it) != null } } == true }
            catch (_: Exception) {
                InfinityLogger.diagnostic("production_review.receipt_query_failed", emptyMap())
                return@launch
            }
            try {
                composerQueueStore.finishPanelMessage(sessionId, submission.origin, persisted)
                if (!composerQueueStore.handlesPanelMessages) postPanelMessage(sessionId, submission.origin, persisted)
            } catch (_: Exception) {
                postPanelMessage(sessionId, submission.origin, persisted)
                InfinityLogger.diagnostic("production_review.receipt_failed", emptyMap())
            }
        }
    }

    private val pendingQueueWrites = mutableMapOf<String, Int>()
    private val queueTerminalPhases = mutableMapOf<String, GenerationPhase>()
    private val queuePauseOverrides = mutableMapOf<String, QueuePauseReason>()
    /** “停止并立即发送”的会话：本轮以取消收尾时不暂停队列，直接发出排在队首的草稿。 */
    private val stopAndSendSessions = ConcurrentHashMap.newKeySet<String>()
    private val preparingSessions = ConcurrentHashMap.newKeySet<String>()
    private val annotationSavingSessions = ConcurrentHashMap.newKeySet<String>()
    private val queueDispatchJobs = ConcurrentHashMap<String, Job>()
    private val queueDispatchRequested = ConcurrentHashMap.newKeySet<String>()
    private val draftRecoveryRetries = ConcurrentHashMap.newKeySet<String>()
    private var editingQueueItem = false
    private var composerImages: List<PlatformChatUri> = emptyList()
    private val generationCoordinator = host.generationCoordinator
    private val generationPresentationStore = host.generationPresentationStore
    private val generationForegroundController = host.generationForegroundController
    private val notificationPermissionGateway = notificationPermissionGateway
    private val stringResourceResolver: (StringResource) -> String = { res -> host.stringResolver.resolve(res) }
    private val sessionWorkspaceRoot: suspend (String) -> Pair<String, String> = host.sessionWorkspaceRoot

    private val sessionManager = host.sessionManager
    private val directoryBusyRegistration = host.registerDirectoryBusyCheck { id ->
        id == _currentSessionId.value && isWorkspaceSwitchBlocked()
    }
    val availableSessionMcpServers = host.availableMcpServersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val messageManager = host.messageManager
    private val toolExecutor = host.toolExecutor
    private val taskPlanActions = host.taskPlanActions
    private val approvalManager = host.approvalManager

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText
    private val _draftDocuments = MutableStateFlow<List<MessageDocumentAttachment>>(emptyList())
    val draftDocuments: StateFlow<List<MessageDocumentAttachment>> = _draftDocuments
    private val _draftDocumentBudget = MutableStateFlow<com.promenar.infinity.data.generation.DraftDocumentBudget?>(null)
    /** null 表示没有会话或预算暂不可用；三种有效状态由 DraftBudgetStatus 表达。 */
    val draftDocumentBudget: StateFlow<com.promenar.infinity.data.generation.DraftDocumentBudget?> = _draftDocumentBudget
    /** 输入区上方的引用卡；发送时只有写了批注的进入消息。 */
    private val _draftQuotes = MutableStateFlow<List<ComposerQuoteDraft>>(emptyList())
    val draftQuotes: StateFlow<List<ComposerQuoteDraft>> = _draftQuotes
    private val _draftConsumptionEpoch = MutableStateFlow(0L)
    val draftConsumptionEpoch: StateFlow<Long> = _draftConsumptionEpoch
    /** 发送时已从输入框移走、尚未被生成接受的草稿；用户消息被回滚时还原。 */
    private var submittedDraft: com.promenar.infinity.data.generation.SubmittedGenerationDraft? = null
    private val _restoredDraftImages = MutableStateFlow<List<String>?>(null)
    /** 待还原到输入框的图片 URI；界面取用后调用 [consumeRestoredDraftImages]。 */
    val restoredDraftImages: StateFlow<List<String>?> = _restoredDraftImages
    private val _isImportingDocument = MutableStateFlow(false)
    private val documentImportMutex = Mutex()
    private var pendingDocumentImports = 0
    val isImportingDocument: StateFlow<Boolean> = _isImportingDocument

    private val _currentSessionId = MutableStateFlow<String?>(null)
    private var sessionLoadJob: Job? = null
    private var sessionLoadVersion = 0L
    private val stage2HydrationJobs = ConcurrentHashMap<String, Job>()
    internal var windowedSessionLoader: (suspend (String, Int) -> Pair<Session, Int>?)? =
        (sessionRepository as? SessionRepository)?.let { repo ->
            { id, limit -> repo.getByIdWindowed(id, limit) }
        }
    private data class HistoryWindowRequest(val sessionId: String? = null, val limit: Int = DEFAULT_HISTORY_WINDOW_SIZE)
    private val historyWindowRequest = MutableStateFlow(HistoryWindowRequest())

    private fun selectSessionId(sessionId: String) {
        if (_currentSessionId.value == sessionId) return
        historyWindowRequest.value = HistoryWindowRequest(sessionId)
        _currentSessionId.value = sessionId
    }
    private val timedApprovalGrants = host.timedApprovalGrants
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeTimedGrants: StateFlow<Map<com.promenar.infinity.domain.tool.ApprovalGrantCategory, Long>> = _currentSessionId
        .flatMapLatest { sessionId -> if (sessionId == null) flowOf(emptyMap()) else timedApprovalGrants.observe(sessionId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun revokeTimedGrants() {
        _currentSessionId.value?.let(timedApprovalGrants::revokeAll)
    }

    private val askUserLedger = host.askUserLedger
    private val questionSubmissionLock = Any()
    private val questionSubmissions = mutableSetOf<com.promenar.infinity.domain.ask.PendingQuestion>()
    private var lastAnsweredQuestion: com.promenar.infinity.domain.ask.PendingQuestion? = null
    private val questionResumptionAttempts = ConcurrentHashMap<String, String>()
    private val resumptionInFlight = ConcurrentHashMap.newKeySet<String>()
    private val interactiveSubmissions = InteractiveSubmissions(_currentSessionId)
    val interactiveSubmission: StateFlow<InteractiveSubmissionState?> = interactiveSubmissions.state
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val pendingQuestion: StateFlow<com.promenar.infinity.domain.ask.PendingQuestion?> = _currentSessionId
        .flatMapLatest { sessionId -> if (sessionId == null) flowOf(null) else askUserLedger.observePending(sessionId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val secretIo = ChatSecretIo(
        scope = viewModelScope,
        sessionId = _currentSessionId,
        coordinator = host.secretInputCoordinator,
        controller = host.secretOutputController,
        gitCredentials = host.gitCredentialStore,
        saveTargetsLoader = host.saveTargetsLoader,
        ioDispatcher = Dispatchers.IO,
        failureText = { stringResourceResolver(Res.string.secret_io_failed) },
        onSubmissionStarted = { expected ->
            acceptInteractiveSubmission(expected.sessionId, expected.assistantMessageId, expected.toolCallId,
                InteractiveSubmissionKind.SECRET_INPUT, expected.destinationLabel, expected.isAsync)
        },
        onSubmissionFailed = { expected, hasNoReceipt ->
            interactiveSubmissions.find(InteractiveSubmissions.Key(expected.sessionId, expected.assistantMessageId,
                expected.toolCallId, InteractiveSubmissionKind.SECRET_INPUT))
                ?.let(interactiveSubmissions::clear)
            if (hasNoReceipt && _currentSessionId.value == expected.sessionId)
                _error.value = stringResourceResolver(Res.string.secret_io_failed)
        },
        onSubmissionPersisted = { expected ->
            interactiveSubmissions.find(InteractiveSubmissions.Key(expected.sessionId, expected.assistantMessageId,
                expected.toolCallId, InteractiveSubmissionKind.SECRET_INPUT))?.let { markInteractivePersisted(it) }
        },
        onSettledForResume = { sessionId, toolCallId, _ ->
            launchQuestionResumption(sessionId, expectedToolCallId = toolCallId)
        },
    )
    /** 本会话等待用户输入的保密请求；卡片与 `ask_user` 提问卡在同一位置。 */
    internal val pendingSecretInput: StateFlow<com.promenar.infinity.domain.secret.PendingSecretInput?> = secretIo.pending
    /** 本会话 `show_secret` 交给用户的保密输出卡。 */
    internal val secretOutputCards: StateFlow<List<com.promenar.infinity.domain.secret.SecretOutputCard>> = secretIo.outputCards
    internal val secretInputReceipts: StateFlow<List<SecretInputReceipt>> = secretIo.receipts
    internal val secretInputNoticeEvents: SharedFlow<SecretInputReceipt> = secretIo.settledReceipts
    internal val secretInputSubmission: StateFlow<SecretInputSubmission?> = secretIo.submission
    private val _asyncInteractiveNotices = MutableSharedFlow<AsyncInteractiveNotice>(extraBufferCapacity = 8)
    internal val asyncInteractiveNotices: SharedFlow<AsyncInteractiveNotice> = _asyncInteractiveNotices.asSharedFlow()

    /** 提交保密输入；[value] 由此处起负责清零，调用方不再使用。返回 false 表示请求已不在等待。 */
    internal fun submitSecretInput(
        expected: com.promenar.infinity.domain.secret.PendingSecretInput,
        value: CharArray,
        username: String?,
    ): Boolean = secretIo.submit(expected, value, username)

    internal fun cancelSecretInput(expected: com.promenar.infinity.domain.secret.PendingSecretInput) = secretIo.cancel(expected)

    internal fun completeSecretInputWithGitHubLogin() = secretIo.completeWithGitHubLogin()

    internal fun interactiveBranchControls(controls: BranchControls): BranchControls {
        val service = controls as? BranchSessionService ?: return controls
        return object : BranchControls by controls {
            override suspend fun resolvePlan(pending: PendingBranchPlan, answer: BranchPlanAnswer) {
                val entry = acceptInteractiveSubmission(pending.sessionId, pending.assistantMessageId, pending.toolCallId,
                    InteractiveSubmissionKind.BRANCH_PLAN, pending.plan.title, pending.isAsync) ?: return
                var persisted = false
                try {
                    service.resolvePlan(pending, answer) { settlement ->
                        persisted = true
                        markInteractivePersisted(entry, settlement.continuation?.assistant?.id)
                        settlement.continuation?.let {
                            launchQuestionResumption(pending.sessionId, entry, expectedAssistantId = it.assistant.id)
                        }
                    }
                    if (!persisted) throw IllegalStateException("工作方案已变化或已经处理")
                } catch (cancelled: CancellationException) {
                    interactiveSubmissions.clear(entry)
                    throw cancelled
                } catch (_: Exception) {
                    interactiveSubmissions.clear(entry)
                    if (_currentSessionId.value == pending.sessionId)
                        _error.value = stringResourceResolver(Res.string.chat_branch_failed)
                } finally {
                    if (!persisted) interactiveSubmissions.clear(entry)
                }
            }
        }
    }

    private fun acceptInteractiveSubmission(
        sessionId: String, assistantId: String, toolCallId: String, kind: InteractiveSubmissionKind, summary: String, isAsync: Boolean,
    ): InteractiveSubmissions.Entry? = interactiveSubmissions.accept(
        InteractiveSubmissions.Key(sessionId, assistantId, toolCallId, kind),
        summary,
        isAsync,
        generationCoordinator.observe(sessionId).value,
    )

    private fun markInteractivePersisted(entry: InteractiveSubmissions.Entry, continuationId: String? = null) {
        // 只有本机成功提交的回执可以通过账本观察触发再次续跑。
        continuationId?.let { store.noteLocalQuestionContinuation(entry.key.sessionId, it) }
        if (entry.isAsync) {
            interactiveSubmissions.clear(entry)
            // 保密输入另有含保存去向的专属回执胶囊，此处仅对提问与分支方案发异步入队提示避免重复弹窗。
            if (entry.key.kind != InteractiveSubmissionKind.SECRET_INPUT) {
                _asyncInteractiveNotices.tryEmit(
                    AsyncInteractiveNotice(entry.key.sessionId, entry.key.kind, entry.summary),
                )
            }
            return
        }
        val task = generationCoordinator.observe(entry.key.sessionId).value
        interactiveSubmissions.persisted(entry, continuationId, task)
        task?.let {
            interactiveSubmissions.refresh(mapOf(entry.key.sessionId to it))
        }
    }

    /** 设备验证通过后取值；调用方用完立即清零。 */
    internal fun revealSecret(card: com.promenar.infinity.domain.secret.SecretOutputCard): CharArray? = secretIo.reveal(card)

    internal fun saveSecretAs(
        card: com.promenar.infinity.domain.secret.SecretOutputCard,
        destination: com.promenar.infinity.domain.secret.SecretDestination,
        username: String?,
        onResult: (com.promenar.infinity.domain.secret.SecretInputOutcome) -> Unit,
    ) = secretIo.saveAs(card, destination, username, onResult)

    internal fun destroySecret(card: com.promenar.infinity.domain.secret.SecretOutputCard) = secretIo.destroy(card)

    internal suspend fun secretSaveTargets(): SecretSaveTargets = secretIo.saveTargets()

    /** 输入框提醒里把 GitHub 令牌存进 Git 凭据；[token] 由此处起负责清零。 */
    internal fun saveComposerGitToken(host: String, username: String, token: CharArray, onResult: (Boolean) -> Unit) =
        secretIo.saveComposerGitToken(host, username, token, onResult)

    private val activeAgentId = combine(_currentSessionId, store.state) { sessionId, state ->
        state.sessions.firstOrNull { it.id == sessionId }?.agentId
    }.distinctUntilChanged()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeAgent: StateFlow<com.promenar.infinity.domain.model.Agent?> = activeAgentId.flatMapLatest { agentId ->
        if (agentId == null) flowOf(null) else agentRepository.observeById(agentId)
            .catch { failure ->
                InfinityLogger.logError("观察当前会话助手失败", failure)
                emit(null)
            }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val agentName = activeAgent.map(configResolver::resolveName)

    private val _streamingOverlay = MutableStateFlow(ChatStreamingOverlay())
    /** 重新生成期间被替换、暂不展示的旧回复；成功后由运行时删除，失败或取消后恢复展示。 */
    private val _replacingMessageIds = MutableStateFlow<Set<String>>(emptySet())
    /** 仅在轮次切换/清空时变更，供历史窗口锚定流式目标消息，绝不随高频 chunk 触发 uiState combine。 */
    private val _streamingTargetMessageId = MutableStateFlow<String?>(null)
    private val latestVisibleAssistantId: kotlinx.coroutines.flow.Flow<String?> = combine(
        store.state,
        _currentSessionId,
        _replacingMessageIds,
    ) { state, sessionId, replacingIds ->
        val messages = state.sessions.firstOrNull { it.id == sessionId }?.messages.orEmpty()
        messages.lastOrNull { it.role == MessageRole.ASSISTANT && it.id !in replacingIds }?.id
    }.distinctUntilChanged()
    internal val streamingOverlay: StateFlow<ChatStreamingOverlay> = combine(
        _streamingOverlay,
        latestVisibleAssistantId,
    ) { overlay, latestAssistantId ->
        val matchesLatestAssistant = overlay.messageId == null || overlay.messageId == latestAssistantId
        val effectiveContent = if (matchesLatestAssistant) overlay.content else ""
        val effectiveMessageId = overlay.messageId?.takeIf { effectiveContent.isNotEmpty() }
        ChatStreamingOverlay(content = effectiveContent, messageId = effectiveMessageId)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, ChatStreamingOverlay())
    private val _error = MutableStateFlow<String?>(null)
    private val workspaceErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    private val annotationStore by lazy { host.annotationStore() }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val imageAnnotationAvailable: StateFlow<Boolean> = combine(_currentSessionId, store.state, workspaceErrors) { id, state, errors ->
        Triple(id, state.sessions.firstOrNull { it.id == id }?.let {
            listOf(it.workspaceId, it.executionMode, it.runMode, it.worktreeDirectory, it.workspaceRootUuid)
        }, id != null && errors.containsKey(id))
    }.distinctUntilChanged().mapLatest { (id, binding, unavailable) ->
        id != null && binding != null && !unavailable && withContext(Dispatchers.IO) {
            host.canSaveImageAnnotation(id)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    suspend fun saveImageAnnotation(export: ImageAnnotationExport): PlatformChatUri {
        val sessionId = _currentSessionId.value ?: error("未打开会话")
        val session = store.getSession(sessionId) ?: error("会话已不存在")
        val protectedUris = composerImages.map(PlatformChatUri::toString) + _restoredDraftImages.value.orEmpty() +
            generationPresentationStore.composerAttachments(sessionId)?.imageUris.orEmpty() +
            generationPresentationStore.submittedDraft(sessionId)?.imageUris.orEmpty() + composerDraftRecovery.imageUris(sessionId)
        val cleanupAllowed = pendingQueueWrites[sessionId] == null && sessionId !in preparingSessions
        check(annotationSavingSessions.add(sessionId)) { "上次保存尚未完成" }
        return try {
            val file = annotationStore.save(sessionId, export, ImageAnnotationContext.from(session))
            val current = store.getSession(sessionId)
            check(_currentSessionId.value == sessionId && current?.workspaceId == session.workspaceId &&
                current?.executionMode == session.executionMode && current?.runMode == session.runMode && current?.worktreeDirectory == session.worktreeDirectory) {
                "会话或工作区已切换，请重新打开画板"
            }
            if (cleanupAllowed) {
                try {
                    // 队列副本由队列管理；原预览还可能由提交草稿或失败恢复持有。
                    val queued = composerQueueStore.snapshot(sessionId)
                    val protectedPaths = (protectedUris.mapNotNull { parsePlatformChatUri(it).pathOrNull() } +
                        queued.items.flatMap { it.imagePaths } + queued.sending?.imagePaths.orEmpty() + file.absolutePath).toSet()
                    annotationStore.cleanup(sessionId, protectedPaths)
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { /* 清理失败保留预览，留待下次保存时处理。 */ }
            }
            fileToPlatformChatUri(file)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            throw IllegalStateException(failure.message ?: "请检查工作区目录与授权", failure)
        } finally { annotationSavingSessions.remove(sessionId) }
    }

    suspend fun readImageAnnotation(uri: PlatformChatUri): ImageAnnotation? = withContext(Dispatchers.IO) {
        try {
            val preview = host.openUriInputStream(uri)?.use { ImageAnnotationPreviewCodec.readPreview(it) }
            preview?.takeIf { it.context?.matches(store.getSession(_currentSessionId.value ?: "")) == true }?.annotation
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { null }
    }

    private suspend fun readAnnotationForSend(uri: PlatformChatUri, session: Session): ImageAnnotation? = withContext(Dispatchers.IO) {
        val preview = host.openUriInputStream(uri)?.use { ImageAnnotationPreviewCodec.readPreview(it) }
        require(preview == null || preview.context?.matches(session) == true) { "画板所属的会话或工作区已变化，请重新打开画板确认原图。" }
        preview?.annotation
    }

    suspend fun readAnnotationSourceImage(path: String): ByteArray {
        val sessionId = _currentSessionId.value ?: error("请先打开会话，再读取画板原图。")
        return annotationStore.readSource(sessionId, path)
    }

    private val _generationNotice = MutableStateFlow<UiStatusNotice?>(null)
    private val _generationFailureSurface = MutableStateFlow<
        com.promenar.infinity.data.generation.GenerationFailureSurface?
    >(null)
    private val _backgroundServiceStoppedError =
        MutableStateFlow<BackgroundServiceStoppedError?>(null)
    private val _backgroundWarning = MutableStateFlow<BackgroundGenerationWarning?>(null)
    private var foregroundTrackedTaskId: String? = null
    private val mutableNotificationPermissionRequest =
        MutableStateFlow<NotificationPermissionRequest?>(null)
    val notificationPermissionRequests: StateFlow<NotificationPermissionRequest?> =
        mutableNotificationPermissionRequest
    private var pendingPermissionTurn: PendingPermissionTurn? = null
    private var pendingDraftClearTaskId: String? = null
    private var lastFailedTaskId: String? = null
    private var acknowledgedFailureTaskId: String? = null
    private val _providerResolutionFailure = MutableStateFlow<ProviderResolution.Failure?>(null)
    val providerResolutionFailure: StateFlow<ProviderResolution.Failure?> = _providerResolutionFailure
    private val _isGenerating = MutableStateFlow(false)
    private val _isLoading = MutableStateFlow(false)
    private val _generationStatus = MutableStateFlow(GenerationStatus.IDLE)
    private val _generationOutcomes = MutableSharedFlow<ChatGenerationOutcome>(extraBufferCapacity = 8)
    /** 每个生成任务进入终态时发出一次；终态在 [GenerationStatus] 上可能停留不足一帧，状态振动以此为准。 */
    internal val generationOutcomes: SharedFlow<ChatGenerationOutcome> = _generationOutcomes.asSharedFlow()
    private var lastOutcomeTaskId: String? = null
    private val _isApprovalSubmitting = MutableStateFlow(false)
    private val _isApprovalExecuting = MutableStateFlow(false)
    private val approvalExecutingSessions = ConcurrentHashMap.newKeySet<String>()

    data class TokenIndicatorState(
        val used: Int = 0,
        val max: Int = 128000,
        val systemTokens: Int = 0,
        val summaryTokens: Int = 0,
        val activeTokens: Int = 0,
        val ragTokens: Int = 0,
        val foldedToolResults: Int = 0,
        val autoCompactionThreshold: Double = 0.8,
        val isGenerating: Boolean = false,
        val keepRecentTurns: Int = 5,
        /** 系统提示、工具定义、对话三个分区及其叶子类别，供上下文面板平铺显示。 */
        val categories: List<com.promenar.infinity.data.generation.ContextUsageCategory> = emptyList(),
        /** MCP 服务器 id 到名称，面板据此给工具定义的各服务器行命名。 */
        val mcpServerNames: Map<String, String> = emptyMap(),
        /** 仅当估算仍对应当前会话与模型时，才在设置中展示数值和刻度。 */
        val estimatedSessionId: String? = null,
        val estimatedModelId: String? = null,
        val capacityKnown: Boolean = false,
    )
    private val _tokenIndicatorState = MutableStateFlow(TokenIndicatorState())
    val tokenIndicatorState: StateFlow<TokenIndicatorState> = _tokenIndicatorState

    private val _ragPhases = MutableStateFlow<List<RagPhase>>(emptyList())
    val ragPhases: StateFlow<List<RagPhase>> = _ragPhases

    data class CompressionState(
        val isCompressing: Boolean = false,
        val progress: Float = 0f,
        val detail: String = "",
        val result: String? = null,
        val failureReason: ContextCompactionFailureReason? = null,
        val startedAtMs: Long? = null,
        val isNoOp: Boolean = false,
        val anchoredNoticeId: String? = null,
    )

    private val _compressionState = MutableStateFlow(CompressionState())
    val compressionState: StateFlow<CompressionState> = _compressionState

    private val _postProcessTasks = MutableStateFlow<List<PostProcessTask>>(emptyList())
    val postProcessTasks: StateFlow<List<PostProcessTask>> = _postProcessTasks
    private val _generationRetry = MutableStateFlow<com.promenar.infinity.domain.generation.GenerationRetry?>(null)
    /** 当前正在等待的自动重试；为 null 时不显示重试提示。 */
    val generationRetry: StateFlow<com.promenar.infinity.domain.generation.GenerationRetry?> = _generationRetry
    private val _generationPhase = MutableStateFlow<com.promenar.infinity.domain.generation.GenerationPhase?>(null)
    /** 当前会话进行中生成任务的阶段，驱动生成动效；审批通过执行工具期间覆盖为工具执行态，没有任务时为 null。 */
    val generationPhase: StateFlow<com.promenar.infinity.domain.generation.GenerationPhase?> = combine(
        _generationPhase,
        _isApprovalExecuting,
    ) { phase, approvalExecuting ->
        resolveEffectiveApprovalExecutionState(
            coordinatorGenerating = false,
            rawPhase = phase,
            rawStatus = GenerationStatus.IDLE,
            isApprovalExecuting = approvalExecuting,
        ).phase
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _tailnetWait = MutableStateFlow<com.promenar.infinity.data.generation.TailnetWaitState?>(null)
    /** 发送到 tailnet 内的模型时，等待内置 Tailscale 接入的进度；为 null 时不显示连接浮窗。 */
    val tailnetWait: StateFlow<com.promenar.infinity.data.generation.TailnetWaitState?> = _tailnetWait

    fun addPostProcessTask(type: PostProcessType, status: PostProcessStatus = PostProcessStatus.RUNNING, progress: Float = 0f, detail: String = ""): String {
        val sessionId = _currentSessionId.value ?: return ""
        val taskId = generationCoordinator.observe(sessionId).value?.taskId ?: return ""
        val port = generationPresentationStore.port(sessionId, taskId)
        val id = port.addPostProcessTask(type, detail)
        port.updatePostProcessTask(id, status, progress, detail)
        return id
    }

    fun updatePostProcessTask(id: String, status: PostProcessStatus? = null, progress: Float? = null, detail: String? = null) {
        _currentSessionId.value?.let { sessionId ->
            val taskId = generationCoordinator.observe(sessionId).value?.taskId ?: return@let
            generationPresentationStore.port(sessionId, taskId)
                .updatePostProcessTask(id, status, progress, detail)
        }
    }

    fun removePostProcessTask(id: String) {
        _currentSessionId.value?.let { sessionId ->
            val taskId = generationCoordinator.observe(sessionId).value?.taskId ?: return@let
            generationPresentationStore.port(sessionId, taskId).removePostProcessTask(id)
        }
    }

    private val generationJobs = ConcurrentHashMap<String, Job>()
    private val approvalJobs = ConcurrentHashMap<String, Job>()
    private var fontSizePersistenceJob: Job? = null
    private val sendPreparationMutexes = ConcurrentHashMap<String, Mutex>()
    private fun sendPreparationMutex(sessionId: String) = sendPreparationMutexes.getOrPut(sessionId) { Mutex() }
    private val approvalSubmissionMutexes = ConcurrentHashMap<String, Mutex>()
    private fun approvalSubmissionMutex(sessionId: String) = approvalSubmissionMutexes.getOrPut(sessionId) { Mutex() }
    private val stateBoardRepository = host.stateBoardRepository
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val stateBoard = combine(_currentSessionId, _replacingMessageIds) { session, excluded -> session to excluded }
        .flatMapLatest { (session, excluded) ->
            if (session == null) kotlinx.coroutines.flow.flowOf(null) else stateBoardRepository.observe(session, excluded)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 制作面板数据源；会话页的面板组件直接读写它。 */
    val productionSource: com.promenar.infinity.data.production.ProductionPanelSource =
        host.productionRepository
    /** 当前会话的制作面板入口状态：曾绑定时可用，待审数与生成中供功能面板入口显示。 */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val productionEntry = combine(_currentSessionId, host.productionMediaQueueFlow) { session, queue ->
        session to queue
    }.flatMapLatest { (session, queue) ->
        when {
            session == null -> kotlinx.coroutines.flow.flowOf(com.promenar.infinity.ui.production.ProductionEntryState.Disabled)
            queue == null -> productionSource.observeEntry(session)
            else -> productionSource.observeEntry(session, queue) { com.promenar.infinity.data.production.ProductionSourceRef.projectPrefix(it.id) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.promenar.infinity.ui.production.ProductionEntryState.Disabled)

    suspend fun editStateField(revision: Long, operation: com.promenar.infinity.data.state.StateOperation): String? {
        val session = _currentSessionId.value ?: return stringResourceResolver(Res.string.state_save_failed)
        return try {
            stateBoardRepository.edit(session, revision, listOf(operation), _replacingMessageIds.value)
            null
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { stringResourceResolver(Res.string.state_save_failed) }
    }

    suspend fun removeStateBoard(revision: Long): String? {
        val session = _currentSessionId.value ?: return stringResourceResolver(Res.string.state_save_failed)
        return try {
            stateBoardRepository.removeByUser(session, revision, _replacingMessageIds.value)
            null
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { stringResourceResolver(Res.string.state_save_failed) }
    }

    /** 隐藏旧回复所对应的生成任务；该任务结束或进入等待审批后恢复展示（成功时旧回复已被删除）。 */
    private val replacingMessagesBySession = ConcurrentHashMap<String, Pair<String, Set<String>>>()
    private val historyWindowSlicer = StableHistoryWindowSlicer()
    private val _deletionUndo = MutableStateFlow<DeletionUndo?>(null)
    /** 最近一次删除的可撤销提示；为空表示没有可撤销的删除。 */
    val deletionUndo: StateFlow<DeletionUndo?> = _deletionUndo

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<ChatUiState> = combine(
        store.state,
        historyWindowRequest,
        agentName,
        _isGenerating,
        _isLoading,
        _generationStatus,
        _streamingTargetMessageId,
        _error,
        _generationNotice,
        _generationFailureSurface,
        _backgroundServiceStoppedError,
        _backgroundWarning,
        _isApprovalSubmitting,
        _replacingMessageIds,
        workspaceErrors,
        _generationPhase,
        _isApprovalExecuting,
    ) { args: Array<Any?> ->
        val state = args[0] as com.promenar.infinity.ui.chat.ChatState
        val historyRequest = args[1] as HistoryWindowRequest
        val sessionId = historyRequest.sessionId
        val agentName = args[2] as String
        val rawIsGenerating = args[3] as Boolean
        val isLoading = args[4] as Boolean
        val rawStatus = args[5] as GenerationStatus
        val streamingTargetId = args[6] as String?
        val error = (args[7] as String?) ?: (args[14] as Map<String, String>)[sessionId]
        val generationNotice = args[8] as UiStatusNotice?
        val generationFailureSurface = args[9] as com.promenar.infinity.data.generation.GenerationFailureSurface?
        val backgroundServiceStoppedError = args[10] as BackgroundServiceStoppedError?
        val backgroundWarning = args[11] as BackgroundGenerationWarning?
        val isApprovalSubmitting = args[12] as Boolean
        val replacingMessageIds = args[13] as Set<String>
        val rawPhase = args[15] as com.promenar.infinity.domain.generation.GenerationPhase?
        val isApprovalExecuting = args[16] as Boolean
        val effectiveApprovalState = resolveEffectiveApprovalExecutionState(
            coordinatorGenerating = rawIsGenerating,
            rawPhase = rawPhase,
            rawStatus = rawStatus,
            isApprovalExecuting = isApprovalExecuting,
        )
        val isGenerating = effectiveApprovalState.isGenerating
        val status = effectiveApprovalState.status

        val session = state.sessions.find { it.id == sessionId }
        val partialEntry = sessionId?.let { store.partialHydration(it) }
        if (session != null && partialEntry == null) {
            updateTokenIndicator(session, isGenerating)
        } else if (session == null) {
            tokenEstimateJob?.cancel()
            lastTokenEstimateSession = null
            lastTokenEstimateSessionId = null
            lastTokenEstimateMessageCount = -1
            lastTokenEstimateModelId = null
            lastTokenEstimateGenerating = null
        }
        val visibleMessages = historyWindowSlicer.visibleMessages(session?.messages.orEmpty(), replacingMessageIds)
        val latestAssistantId = visibleMessages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
        val effectiveStreamingAnchor = streamingTargetId?.takeIf { it == latestAssistantId }
        val windowLimit = listOfNotNull(session?.approvalRequest?.assistantMessageId, effectiveStreamingAnchor)
            .fold(historyRequest.limit) { limit, anchor ->
                ChatHistoryWindowSlicer.ensureMessageIncluded(visibleMessages, limit, anchor)
            }
        val window = historyWindowSlicer.slice(visibleMessages, windowLimit, knownTotalCount = partialEntry?.knownTotalCount)
        ChatUiState(
            session = session,
            agentName = agentName,
            messages = window.messages,
            isGenerating = isGenerating,
            isLoading = isLoading,
            status = status,
            streamingContent = "",
            streamingMessageId = null,
            error = backgroundServiceStoppedError?.message ?: error,
            generationNotice = generationNotice,
            generationFailureSurface = generationFailureSurface,
            backgroundWarning = backgroundWarning,
            approvalRequest = session?.approvalRequest,
            isApprovalSubmitting = isApprovalSubmitting,
            historyWindow = window.state,
            directoryMessages = visibleMessages,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ChatUiState())

    fun loadOlderHistory() {
        val state = uiState.value
        val sessionId = state.session?.id ?: return
        val window = state.historyWindow
        if (!window.hasOlder || sessionId != _currentSessionId.value) return
        val partial = store.partialHydration(sessionId)
        if (partial != null) {
            viewModelScope.launch {
                try {
                    partial.fullLoad.await()
                } catch (_: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    return@launch
                } catch (_: Throwable) {
                    return@launch
                }
                if (_currentSessionId.value == sessionId && store.partialHydration(sessionId) == null) {
                    applyLoadOlderHistory(sessionId)
                }
            }
            return
        }
        applyLoadOlderHistory(sessionId)
    }

    private fun applyLoadOlderHistory(sessionId: String) {
        val state = uiState.value
        val window = state.historyWindow
        if (state.session?.id != sessionId || !window.hasOlder || sessionId != _currentSessionId.value) return
        historyWindowRequest.update { request ->
            if (request.sessionId != sessionId || window.loadedCount < request.limit) request else
                request.copy(limit = window.loadedCount + minOf(window.remainingCount, HISTORY_WINDOW_PAGE_STEP))
        }
    }

    fun ensureMessageVisible(messageId: String) {
        val sessionId = _currentSessionId.value ?: return
        val partial = store.partialHydration(sessionId)
        if (partial != null) {
            viewModelScope.launch {
                try {
                    partial.fullLoad.await()
                } catch (_: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    return@launch
                } catch (_: Throwable) {
                    return@launch
                }
                if (_currentSessionId.value == sessionId && store.partialHydration(sessionId) == null) {
                    applyEnsureMessageVisible(sessionId, messageId)
                }
            }
            return
        }
        applyEnsureMessageVisible(sessionId, messageId)
    }

    private fun applyEnsureMessageVisible(sessionId: String, messageId: String) {
        val visible = visibleHistoryMessages(store.getSession(sessionId), _replacingMessageIds.value)
        historyWindowRequest.update { request ->
            if (request.sessionId != sessionId) request else
                request.copy(limit = ChatHistoryWindowSlicer.ensureMessageIncluded(visible, request.limit, messageId))
        }
    }

    private suspend fun ensureNotPartiallyHydrated(sessionId: String): Session? {
        store.getHydratedSession(sessionId)?.let { return it }
        store.partialHydration(sessionId)?.let { entry ->
            try {
                entry.fullLoad.await()
            } catch (_: CancellationException) {
                currentCoroutineContext().ensureActive()
            } catch (_: Throwable) {
                // Stage 2 失败时交由下方回退至常规全量水合。
            }
            store.getHydratedSession(sessionId)?.let { return it }
        }
        // 未完整水合（含 Stage 2 中断或仅摘要入库）时强制走全量水合，防止写路径读取残缺窗口。
        return store.getOrLoadSession(sessionId) { sessionRepository.getById(sessionId) }
    }

    private fun visibleHistoryMessages(session: Session?, replacingIds: Set<String>): List<Message> {
        val messages = session?.messages.orEmpty()
        return if (replacingIds.isEmpty()) messages else messages.filterNot { it.id in replacingIds }
    }

    init {
        if (sessionRepository is SessionRepository) {
            ChatStoreRemoteSyncBridge(
                database = host.database(),
                sessionRepository = sessionRepository,
                chatStore = store,
                isSessionBusy = { id ->
                    generationCoordinator.isSessionBusy(id) || id in preparingSessions ||
                        (_currentSessionId.value == id && isSessionGenerating(id))
                },
                hasPendingMessageFlush = {
                    val pending = messageManager.coordinationState()
                    pending.pendingUi > 0 || pending.inFlightUi > 0 || pending.pendingDb > 0 ||
                        pending.dbJobs > 0 || pending.purging > 0
                },
                activeSessionIdProvider = { _currentSessionId.value },
            ).startFromDatabase(viewModelScope)
        }
        viewModelScope.launch {
            combine(store.state, _currentSessionId, _inputText, _draftDocuments, _draftQuotes) { state, id, text, documents, quotes ->
                // 无草稿文档时直接短路为 null，避免输入逐键或无关会话更新触发全上下文预算估算。
                if (documents.isEmpty()) {
                    null
                } else {
                    state.sessions.firstOrNull { it.id == id }?.let { session ->
                        Triple(
                            session,
                            com.promenar.infinity.data.model.MessageQuoteFormatter.formatUserContent(text, ComposerQuotes.toMessageQuotes(quotes)),
                            documents,
                        )
                    }
                }
            }.distinctUntilChanged().collectLatest { draft ->
                _draftDocumentBudget.value = null
                if (draft != null) {
                    try {
                        val budget = withContext(Dispatchers.Default) {
                            // 带草稿文档打字时做 250ms 防抖，合并连续按键后再异步估算全上下文预算。
                            delay(DRAFT_DOCUMENT_BUDGET_DEBOUNCE_MS)
                            draftDocumentBudgetEstimator(draft.first.id, draft.second, draft.third)
                        }
                        _draftDocumentBudget.value = budget
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { _draftDocumentBudget.value = null }
                }
            }
        }
        viewModelScope.launch {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            val resumptions = _currentSessionId.flatMapLatest { sessionId ->
                if (sessionId != null) questionResumptionAttempts.remove(sessionId)
                if (sessionId == null) flowOf(null)
                else combine(askUserLedger.observeResumption(sessionId), generationCoordinator.observe(sessionId)) { resumption, task ->
                    resumption?.takeIf {
                        store.ownsLocalQuestionContinuation(sessionId, it.assistant.id) &&
                            (task == null || task.phase in FOREGROUND_STOPPING_PHASES ||
                                task.assistantMessageId == it.result.parentMessageId)
                    }?.let { sessionId to it.assistant.id }
                }.distinctUntilChanged()
            }
            resumptions.collect { candidate ->
                candidate?.let { (sessionId, assistantId) ->
                    launchQuestionResumption(sessionId, expectedAssistantId = assistantId)
                }
            }
        }
        viewModelScope.launch {
            _currentSessionId.collectLatest { sessionId ->
                _composerQueue.value = ComposerQueueUiState()
                if (sessionId == null) return@collectLatest
                try {
                    val queue = composerQueueStore.observe(sessionId)
                    if (!isSessionGenerating(sessionId) && queue.value.pauseReason == null) {
                        queue.value.sending?.let {
                            composerQueueStore.rollback(sessionId, it.id, QueuePauseReason.INTERRUPTED)
                            queueSubmissions.remove(sessionId)
                            queueUserMessageIds.remove(sessionId)
                        }
                        composerQueueStore.pause(sessionId, QueuePauseReason.INTERRUPTED)
                    }
                    var settledTask: String? = null
                    combine(queue, generationPresentationStore.observe(sessionId), generationCoordinator.observe(sessionId)) { state, presentation, active ->
                        Triple(state, presentation, active)
                    }.collect { (state, presentation, active) ->
                        _composerQueue.value = ComposerQueueUiState(
                            state.items.map { QueuedMessageUi(it.id, it.text, it.imagePaths.size, it.documents.map { doc -> doc.name }, it.steering) },
                            state.pauseReason?.let { ComposerQueuePauseReason.valueOf(it.name) },
                        )
                        if (presentation?.phase in TERMINAL_GENERATION_PHASES) queueTerminalPhases[sessionId] = requireNotNull(presentation?.phase)
                        if (presentation?.phase in DRAFT_SETTLING_PHASES && settledTask != presentation?.taskId) {
                            settledTask = presentation?.taskId
                            val reason = terminalQueuePauseReason(sessionId, presentation?.phase)
                            if (state.pauseReason == null && !dispatchesAfterTerminal(sessionId, presentation?.phase)) composerQueueStore.pause(sessionId, reason)
                        }
                        if (dispatchesAfterTerminal(sessionId, queueTerminalPhases[sessionId]) && (active == null || active.phase in QUEUE_INACTIVE_PHASES) &&
                            state.pauseReason == null && state.items.isNotEmpty() && pendingQueueWrites[sessionId] == null
                        ) dispatchComposerQueue(sessionId)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    _error.value = stringResourceResolver(Res.string.chat_queue_error_load)
                    _composerQueue.value = _composerQueue.value.copy(pauseReason = ComposerQueuePauseReason.FAILED)
                } finally {
                    queueTerminalPhases.remove(sessionId)
                    withContext(NonCancellable) {
                        runCatching { composerQueueStore.pauseIfRunningAway(sessionId) }.onFailure {
                            InfinityLogger.diagnostic("composer_queue.pause_failed", mapOf("reason" to "storage"))
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            _currentSessionId.collectLatest { sessionId ->
                _compressionState.value = CompressionState()
                if (sessionId != null) contextCompactionService.observe(sessionId).collect { progress ->
                    _compressionState.value = projectCompressionProgress(sessionId, progress)
                    if (!progress.isRunning && progress.result != null) {
                        store.getSession(sessionId)?.let { updateTokenIndicator(it, force = true) }
                    }
                }
            }
        }

        viewModelScope.launch {
            _currentSessionId.collectLatest { sessionId ->
                if (sessionId == null) return@collectLatest
                resetSessionTransientState()
                _isApprovalSubmitting.value = approvalJobs[sessionId]?.isActive == true
                _isApprovalExecuting.value = sessionId in approvalExecutingSessions && approvalJobs[sessionId]?.isActive == true
                submittedDraft = generationPresentationStore.submittedDraft(sessionId)
                pendingDraftClearTaskId = submittedDraft?.taskId
                restoreFailedComposerDraft(sessionId)
                restoreHistoricalRagProjection(sessionId)
                try {
                    combine(
                        generationPresentationStore.observe(sessionId),
                        generationPresentationStore.observeSubmittedDraft(sessionId),
                    ) { presentation, draft -> presentation to draft }.collect { (presentation, draft) ->
                        if (draft != null) {
                            submittedDraft = draft
                            if (draft.recoveryReady) {
                                restoreSubmittedDraftFromPresentation(sessionId)
                                return@collect
                            }
                            if (draft.taskId != null && pendingDraftClearTaskId == null) pendingDraftClearTaskId = draft.taskId
                        }
                        if (presentation == null) {
                            if (draft?.taskId != null && pendingDraftClearTaskId == draft.taskId &&
                                generationCoordinator.observe(sessionId).value == null
                            ) {
                                pendingDraftClearTaskId = null
                                if (submittedUserMessageRolledBack(sessionId)) restoreSubmittedDraftFromPresentation(sessionId)
                                else consumeAcceptedDraft(sessionId)
                            }
                            if (pendingDraftClearTaskId != DRAFT_PENDING_START) pendingDraftClearTaskId = null
                            _streamingOverlay.value = ChatStreamingOverlay()
                            _streamingTargetMessageId.value = null
                            _postProcessTasks.value = emptyList()
                            _generationRetry.value = null
                            _tailnetWait.value = null
                            _ragPhases.value = emptyList()
                            if (_generationStatus.value != GenerationStatus.ERROR) {
                                _error.value = null
                                _generationNotice.value = null
                                _providerResolutionFailure.value = null
                                _generationStatus.value = GenerationStatus.IDLE
                            }
                            return@collect
                        }
                        _ragPhases.value = presentation.ragPhases
                        _streamingOverlay.value = ChatStreamingOverlay(
                            content = presentation.streamingContent,
                            messageId = presentation.streamingMessageId,
                        )
                        _streamingTargetMessageId.value = presentation.streamingMessageId?.takeIf {
                            presentation.streamingContent.isNotEmpty()
                        }
                        if (
                            pendingDraftClearTaskId != null &&
                            (
                                pendingDraftClearTaskId == DRAFT_PENDING_START ||
                                    presentation.taskId == pendingDraftClearTaskId
                                ) &&
                            presentation.promptAccepted
                        ) {
                            pendingDraftClearTaskId = null
                            consumeAcceptedDraft(sessionId)
                        } else if (
                            pendingDraftClearTaskId != null &&
                            presentation.taskId == pendingDraftClearTaskId &&
                            !presentation.promptAccepted &&
                            presentation.phase in DRAFT_SETTLING_PHASES
                        ) {
                            // 准备阶段就结束：用户消息被回滚（如全文文档超出预算）才还原草稿，否则消息已在历史中可重试。
                            pendingDraftClearTaskId = null
                            if (submittedUserMessageRolledBack(sessionId)) {
                                restoreSubmittedDraftFromPresentation(sessionId)
                            } else {
                                consumeAcceptedDraft(sessionId)
                            }
                        }
                        val failureAcknowledged = presentation.taskId == acknowledgedFailureTaskId
                        if (
                            presentation.handledFailure ||
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.FAILED ||
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED
                        ) {
                            lastFailedTaskId = presentation.taskId
                        }
                        _generationFailureSurface.value =
                            if (failureAcknowledged) null else presentation.failureSurface
                        _generationNotice.value =
                            if (failureAcknowledged) null else presentation.error?.let(GenerationFailureNotice::from)
                        _providerResolutionFailure.value = presentation.providerFailure
                        _isGenerating.value = presentation.generating
                        _postProcessTasks.value = presentation.postProcessTasks
                        _generationRetry.value = presentation.retry
                        _tailnetWait.value = presentation.tailnetWait
                        _generationStatus.value = when {
                            presentation.handledFailure ->
                                if (failureAcknowledged) GenerationStatus.IDLE else GenerationStatus.ERROR
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.THINKING ||
                                presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.EXECUTING_TOOLS ->
                                GenerationStatus.THINKING
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.STREAMING ->
                                GenerationStatus.RECEIVING
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED ->
                                GenerationStatus.COMPLETED
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.FAILED ->
                                if (failureAcknowledged) GenerationStatus.IDLE else GenerationStatus.ERROR
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED ->
                                GenerationStatus.IDLE
                            presentation.phase == com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED ->
                                if (failureAcknowledged) GenerationStatus.IDLE else GenerationStatus.ERROR
                            else -> _generationStatus.value
                        }
                    }
                } finally {
                    generationPresentationStore.release(sessionId)
                }
            }
        }
        viewModelScope.launch {
            generationCoordinator.sessions.collect { tasks ->
                interactiveSubmissions.refresh(tasks)
                replacingMessagesBySession.forEach { (sessionId, entry) ->
                    val task = generationCoordinator.sessions.value[sessionId]
                    if (task?.taskId != entry.first || task.phase in FOREGROUND_STOPPING_PHASES) {
                        replacingMessagesBySession.remove(sessionId, entry)
                    }
                }
            }
        }
        viewModelScope.launch {
            _currentSessionId.collectLatest { sessionId ->
                interactiveSubmissions.refresh(generationCoordinator.sessions.value)
                _generationPhase.value = null
                if (sessionId == null) return@collectLatest
                var observedTaskId: String? = null
                run {
                    combine(
                        generationCoordinator.observe(sessionId),
                        generationPresentationStore.observe(sessionId),
                    ) { task, presentation -> task to presentation }
                        .collect { (task, presentation) ->
                        updateReplacingMessages(sessionId, generationCoordinator.observe(sessionId).value)
                        _generationPhase.value = task?.phase
                        if (task == null) {
                            _isGenerating.value = false
                            observedTaskId?.let {
                                clearBackgroundWarningForTask(it)
                                clearNotificationPermissionRequestForTask(it)
                            }
                            observedTaskId = null
                            if (
                                _generationStatus.value == GenerationStatus.COMPLETED ||
                                (
                                    _generationStatus.value == GenerationStatus.ERROR &&
                                        _generationNotice.value == null &&
                                        _error.value == null
                                    )
                            ) {
                                _generationStatus.value = GenerationStatus.IDLE
                            }
                            return@collect
                        }
                        observedTaskId = task.taskId
                        _isGenerating.value = task.phase !in setOf(
                            com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED,
                            com.promenar.infinity.domain.generation.GenerationPhase.FAILED,
                            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED,
                            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED,
                            com.promenar.infinity.domain.generation.GenerationPhase.WAITING_APPROVAL,
                            com.promenar.infinity.domain.generation.GenerationPhase.WAITING_INPUT,
                        )
                        _generationStatus.value = when (task.phase) {
                            com.promenar.infinity.domain.generation.GenerationPhase.QUEUED,
                            com.promenar.infinity.domain.generation.GenerationPhase.PREPARING,
                            com.promenar.infinity.domain.generation.GenerationPhase.BUILDING_CONTEXT,
                            com.promenar.infinity.domain.generation.GenerationPhase.CONNECTING -> GenerationStatus.UPLOADING
                            com.promenar.infinity.domain.generation.GenerationPhase.THINKING -> GenerationStatus.THINKING
                            com.promenar.infinity.domain.generation.GenerationPhase.STREAMING -> GenerationStatus.RECEIVING
                            com.promenar.infinity.domain.generation.GenerationPhase.EXECUTING_TOOLS -> GenerationStatus.THINKING
                            com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED -> GenerationStatus.COMPLETED
                            com.promenar.infinity.domain.generation.GenerationPhase.FAILED -> GenerationStatus.ERROR
                            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED -> GenerationStatus.IDLE
                            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED -> GenerationStatus.ERROR
                            com.promenar.infinity.domain.generation.GenerationPhase.WAITING_APPROVAL,
                            com.promenar.infinity.domain.generation.GenerationPhase.WAITING_INPUT -> _generationStatus.value
                            com.promenar.infinity.domain.generation.GenerationPhase.POST_PROCESSING -> GenerationStatus.RECEIVING
                        }
                        if (task.phase in TERMINAL_GENERATION_PHASES) {
                            clearBackgroundWarningForTask(task.taskId)
                            clearNotificationPermissionRequestForTask(task.taskId)
                            val terminalPresentation = presentation
                                ?.takeIf { it.taskId == task.taskId }
                                ?.takeIf {
                                    it.handledFailure ||
                                        it.phase?.let { phase -> phase in TERMINAL_GENERATION_PHASES } == true
                                }
                                ?: return@collect
                            if (lastOutcomeTaskId != task.taskId) {
                                lastOutcomeTaskId = task.taskId
                                queueTerminalPhases[sessionId] = task.phase
                                if (
                                    (task.phase == GenerationPhase.COMPLETED && !terminalPresentation.handledFailure) ||
                                    (task.phase == GenerationPhase.CANCELLED && sessionId in stopAndSendSessions)
                                ) {
                                    dispatchComposerQueue(sessionId)
                                } else {
                                    queueAction {
                                        val queue = composerQueueStore.snapshot(sessionId)
                                        if (queue.pauseReason == null) composerQueueStore.pause(sessionId,
                                            terminalQueuePauseReason(sessionId, task.phase))
                                    }
                                }
                                chatGenerationOutcomeKind(task.phase, terminalPresentation.handledFailure)?.let { kind ->
                                    _generationOutcomes.tryEmit(ChatGenerationOutcome(sessionId, kind))
                                }
                            }
                            terminalPresentation.error?.let {
                                _generationNotice.value = GenerationFailureNotice.from(it)
                            }
                            _providerResolutionFailure.value =
                                terminalPresentation.providerFailure ?: _providerResolutionFailure.value
                            _ragPhases.value = terminalPresentation.ragPhases
                            _postProcessTasks.value = terminalPresentation.postProcessTasks
                            if (task.phase != com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED) {
                                generationCoordinator.acknowledgeTerminal(task.taskId)
                            }
                        }
                        }
                }
            }
        }
        viewModelScope.launch {
            generationForegroundController.failures.collect { failure ->
                if (
                    failure.outcome ==
                    com.promenar.infinity.background.generation.ForegroundServiceFailureOutcome.GENERATION_STOPPED &&
                    foregroundTrackedTaskId == failure.taskId
                ) {
                    _backgroundServiceStoppedError.value = BackgroundServiceStoppedError(
                        taskId = failure.taskId,
                        message = stringResourceResolver(
                            Res.string.generation_background_service_stopped,
                        ),
                    )
                }
            }
        }
        approvalManager.setCallbacks(
            onGenerateMessage = { sessionId, _, _ -> resumeAfterApproval(sessionId) },
            onExecuteTools = { sessionId, targetMessageId, allowedToolCallIds ->
                val session = store.getSession(sessionId) ?: return@setCallbacks
                val msg = session.messages.find { it.id == targetMessageId } ?: return@setCallbacks
                if (msg.toolCalls != null && msg.toolCalls.any { it.id in allowedToolCallIds }) {
                    executeWithApprovedSshOwner(sessionId) {
                        toolExecutor.executeTools(
                            sessionId,
                            targetMessageId,
                            msg.toolCalls,
                            allowedToolCallIds,
                        )
                    }
                }
            }
        )
    }

    fun updateInputText(text: String) {
        if (_generationStatus.value == GenerationStatus.ERROR) {
            acknowledgeGenerationFailure()
        }
        _inputText.update { text }
    }

    /** 画布只能追加到它所在会话的草稿，发送仍由用户触发。 */
    fun appendCanvasText(sessionId: String, text: String) {
        com.promenar.infinity.ui.canvas.appendCanvasDraft(sessionId, _currentSessionId.value, _inputText.value, text)
            ?.let(::updateInputText)
    }

    /**
     * 用户确认生成失败：解除失败态，恢复发送按钮。
     * 同一 taskId 的失败 presentation 之后不再把状态拉回 ERROR。
     */
    fun acknowledgeGenerationFailure() {
        if (_generationStatus.value != GenerationStatus.ERROR) return
        acknowledgedFailureTaskId = lastFailedTaskId
        _generationStatus.value = GenerationStatus.IDLE
        _generationFailureSurface.value = null
        _generationNotice.value = null
    }

    fun importFullContextDocument(uri: PlatformChatUri) = importFullContextDocuments(listOf(uri))

    fun importFullContextDocuments(uris: List<PlatformChatUri>) {
        if (uris.isEmpty()) return
        val selectedSessionId = _currentSessionId.value
        pendingDocumentImports++
        _isImportingDocument.value = true
        viewModelScope.launch {
            try {
                documentImportMutex.withLock {
                    if (_currentSessionId.value == selectedSessionId) importDocuments(selectedSessionId, uris)
                }
            } finally {
                pendingDocumentImports--
                _isImportingDocument.value = pendingDocumentImports > 0
            }
        }
    }

    private suspend fun importDocuments(selectedSessionId: String?, uris: List<PlatformChatUri>) {
        val (imported, importError) = readDocumentsForSession(selectedSessionId, uris)
        if (_currentSessionId.value != selectedSessionId) return
        addDraftDocuments(imported)
        _error.value = importError
    }

    /** 为历史消息编辑准备附件，结果由调用方合并到该消息的编辑状态。 */
    suspend fun prepareAttachmentsForMessageEdit(
        imageUris: List<PlatformChatUri> = emptyList(),
        documentUris: List<PlatformChatUri> = emptyList(),
    ): EditedAttachmentPreparationResult {
        val selectedSessionId = _currentSessionId.value
        val converted = withContext(Dispatchers.IO) {
            imageUris.map { uri ->
                try {
                    uriToDataUrl(uri)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
        }
        val imageError = if (converted.any { it == null }) stringResourceResolver(Res.string.chat_image_read_failed) else null
        val (documents, documentError) = if (documentUris.isEmpty()) {
            emptyList<MessageDocumentAttachment>() to null
        } else {
            documentImportMutex.withLock {
                readDocumentsForSession(selectedSessionId, documentUris)
            }
        }
        if (_currentSessionId.value != selectedSessionId) {
            return EditedAttachmentPreparationResult(errorMessage = "当前会话已切换，请重试。")
        }
        return EditedAttachmentPreparationResult(
            imageDataUrls = converted.filterNotNull(),
            documents = documents,
            errorMessage = listOfNotNull(imageError, documentError).joinToString(" ").ifEmpty { null },
        )
    }

    private suspend fun readDocumentsForSession(
        selectedSessionId: String?,
        uris: List<PlatformChatUri>,
    ): Pair<List<MessageDocumentAttachment>, String?> {
        val session = selectedSessionId?.let { store.getSession(it) }
            ?: uiState.value.session?.takeIf { it.id == selectedSessionId }
        val sessionId = session?.id ?: selectedSessionId
        val toolsEnabled = session?.options?.toolsEnabled != false
        val workspaceSessionId = sessionId?.takeIf { toolsEnabled && host.rawAttachmentReader != null }
        var importError: String? = null
        val imported = buildList {
            for (uri in uris) {
                if (_currentSessionId.value != selectedSessionId) break
                when (val result = fullContextDocumentReader.read(uri)) {
                    is DocumentReadResult.Success -> {
                        val attachment = result.attachment
                        val oversized = attachment.sizeBytes > AGENT_INLINE_DOCUMENT_BYTES ||
                            attachment.content.length > AGENT_INLINE_DOCUMENT_BYTES
                        val saved = if (workspaceSessionId != null && oversized) importRawToWorkspace(workspaceSessionId, uri) else null
                        add((saved as? RawWorkspaceImport.Success)?.attachment ?: attachment)
                    }
                    is DocumentReadResult.Rejected -> {
                        if (workspaceSessionId != null && result.reason in RAW_FALLBACK_REASONS) {
                            when (val saved = importRawToWorkspace(workspaceSessionId, uri)) {
                                is RawWorkspaceImport.Success -> add(saved.attachment)
                                is RawWorkspaceImport.Failure -> importError = saved.message
                            }
                        } else {
                            importError = result.reason.userMessage(stringResourceResolver)
                        }
                    }
                }
            }
        }
        return imported to importError
    }

    private suspend fun importRawToWorkspace(sessionId: String, uri: PlatformChatUri): RawWorkspaceImport {
        fun canSave() = _currentSessionId.value == sessionId && store.getSession(sessionId)?.options?.toolsEnabled != false
        val unavailable = RawWorkspaceImport.Failure("当前会话的工作区不可用，无法保存文件。")
        if (!canSave()) return unavailable
        val reader = host.rawAttachmentReader ?: return unavailable
        val read = try {
            reader.readRaw(uri)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
        }
        val payload = when (read) {
            is RawAttachmentReadResult.Success -> read.payload
            is RawAttachmentReadResult.Rejected -> return RawWorkspaceImport.Failure(
                if (read.reason == DocumentReadRejectReason.DocumentTooLarge) "文件过大，工作区附件上限为 50 MiB。"
                else read.reason.userMessage(stringResourceResolver),
            )
        }
        val mimeType = payload.mimeType
        val (lineCount, estimatedTokens) = if (mimeType.startsWith("text/") || mimeType in RAW_TEXT_APPLICATION_TYPES) {
            withContext(Dispatchers.Default) { DocumentTextDecoding.countUtf8LinesAndTokens(payload.bytes) }
        } else {
            0 to 0
        }
        if (!canSave()) return unavailable
        val saved = try {
            documentWorkspaceSaver.saveBytes(sessionId, payload.name, mimeType, payload.bytes, lineCount, estimatedTokens)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            DocumentWorkspaceBytesSaveResult.Failure(DocumentWorkspaceSaveFailure.SaveFailed)
        }
        return when (saved) {
            is DocumentWorkspaceBytesSaveResult.Success -> RawWorkspaceImport.Success(
                MessageDocumentAttachment(
                    id = UUID.randomUUID().toString(),
                    name = payload.name,
                    mimeType = mimeType,
                    content = "",
                    sizeBytes = payload.sizeBytes,
                    sha256 = payload.sha256,
                    estimatedTokens = 0,
                    workspaceReference = saved.reference,
                    inlineInCurrentTurn = false,
                ),
            )
            is DocumentWorkspaceBytesSaveResult.Failure -> when (saved.reason) {
                DocumentWorkspaceSaveFailure.WorkspaceUnavailable -> unavailable
                DocumentWorkspaceSaveFailure.ReadOnly -> RawWorkspaceImport.Failure("当前工作区为只读，无法保存文件。")
                DocumentWorkspaceSaveFailure.InvalidPath -> RawWorkspaceImport.Failure("文件名或工作区路径无效，无法保存文件。")
                DocumentWorkspaceSaveFailure.NameConflict -> RawWorkspaceImport.Failure("工作区中存在同名文件，无法保存附件。")
                else -> RawWorkspaceImport.Failure("无法将文件保存到当前工作区，请检查工作区访问权限或存储空间。")
            }
        }
    }

    /** 并入从其它入口（例如外部文档查看器）送来的草稿附件；同一内容只留最新一份。 */
    fun addDraftDocuments(documents: List<MessageDocumentAttachment>) {
        if (documents.isEmpty()) return
        _draftDocuments.update { current -> com.promenar.infinity.data.document.mergeDraftDocuments(current, documents) }
    }

    fun removeDraftDocument(documentId: String) {
        _draftDocuments.update { documents -> documents.filterNot { it.id == documentId } }
    }

    /** 项目规则指定的落点由 relativeDirectory 传入；未指定时使用附件日期目录。 */
    suspend fun saveDraftDocumentToWorkspace(documentId: String, relativeDirectory: String? = null): com.promenar.infinity.data.document.DocumentWorkspaceSaveResult {
        val sessionId = _currentSessionId.value ?: return com.promenar.infinity.data.document.DocumentWorkspaceSaveResult.Failure(
            com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure.WorkspaceUnavailable)
        val document = _draftDocuments.value.firstOrNull { it.id == documentId }
            ?: return com.promenar.infinity.data.document.DocumentWorkspaceSaveResult.Failure(com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure.DocumentNotFound)
        val result = documentWorkspaceSaver.save(sessionId, document, relativeDirectory)
        if (result is com.promenar.infinity.data.document.DocumentWorkspaceSaveResult.Success) {
            var replaced = false
            if (_currentSessionId.value == sessionId) _draftDocuments.update { current -> current.map {
                if (it == document) { replaced = true; result.attachment } else it
            } }
            if (!replaced) return com.promenar.infinity.data.document.DocumentWorkspaceSaveResult.Failure(
                com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure.DraftChanged)
        }
        return result
    }

    /** 选字工具条的“引用”：同一来源的同一段引文只加一张卡。 */
    fun addQuote(sourceMessageId: String, selectedText: String) {
        val draft = ComposerQuotes.draft(sourceMessageId, selectedText) ?: return
        _draftQuotes.update { current ->
            if (current.any { it.sourceMessageId == draft.sourceMessageId && it.text == draft.text }) current else current + draft
        }
    }

    fun updateQuoteAnnotation(id: String, annotation: String) {
        _draftQuotes.update { quotes -> quotes.map { if (it.id == id) it.copy(annotation = annotation) else it } }
    }

    fun removeQuote(id: String) {
        _draftQuotes.update { quotes -> quotes.filterNot { it.id == id } }
    }

    /** 面板只发送指定文本；运行中等待队列写盘，输入区的草稿及附件保持独立。 */
    suspend fun sendPanelMessage(sessionId: String, text: String, origin: PanelMessageOrigin? = null): PanelSendResult = withContext(Dispatchers.Main.immediate) {
        val session = store.getSession(sessionId)
        if (_currentSessionId.value != sessionId || session == null) return@withContext PanelSendResult.UNAVAILABLE
        if (_isImportingDocument.value) return@withContext PanelSendResult.IMPORTING
        if (session.approvalRequest != null) return@withContext PanelSendResult.APPROVAL_PENDING
        if (isSessionGenerating(sessionId)) {
            pendingQueueWrites[sessionId] = (pendingQueueWrites[sessionId] ?: 0) + 1
            var stored = false
            try {
                composerQueueStore.enqueue(sessionId, text, origin = origin)
                stored = true
                if (_currentSessionId.value != sessionId || !viewModelScope.isActive) {
                    composerQueueStore.pause(sessionId, queuePauseOverrides[sessionId] ?: QueuePauseReason.INTERRUPTED)
                } else if (queueTerminalPhases[sessionId] in DRAFT_SETTLING_PHASES && sessionId !in stopAndSendSessions) {
                    val state = composerQueueStore.snapshot(sessionId)
                    if (state.pauseReason == null) composerQueueStore.pause(sessionId, queuePauseOverrides[sessionId] ?: QueuePauseReason.FAILED)
                }
            } catch (failure: Throwable) {
                if (!stored) {
                    postPanelMessage(sessionId, origin, false)
                    throw failure
                }
                InfinityLogger.diagnostic("production_review.queue_maintenance_failed", emptyMap())
            } finally {
                val remaining = (pendingQueueWrites[sessionId] ?: 1) - 1
                if (remaining == 0) pendingQueueWrites.remove(sessionId) else pendingQueueWrites[sessionId] = remaining
                if (viewModelScope.isActive && dispatchesAfterTerminal(sessionId, queueTerminalPhases[sessionId])) dispatchComposerQueue(sessionId)
            }
            return@withContext PanelSendResult.QUEUED
        }

        cancelPendingPreparation(sessionId)
        val panelSubmission = origin?.let { PanelSubmission(it) }
        if (panelSubmission != null) panelSubmissions[sessionId] = panelSubmission
        preparingSessions.add(sessionId)
        generationJobs[sessionId] = viewModelScope.launch {
            try {
                sendPreparationMutex(sessionId).withLock {
                    val current = ensureNotPartiallyHydrated(sessionId) ?: return@withLock
                    if (_currentSessionId.value != sessionId || _isImportingDocument.value || current.approvalRequest != null) return@withLock
                    closePendingApprovalBeforeNewTurn(sessionId)
                    _generationStatus.value = GenerationStatus.UPLOADING
                    _isGenerating.value = true
                    _error.value = null
                    _generationNotice.value = null
                    _backgroundServiceStoppedError.value = null
                    _backgroundWarning.value = null
                    _providerResolutionFailure.value = null
                    applyBackgroundPolicyGate(sessionId, current, text, emptyList(), emptyList(), consumeComposerDraft = false)
                }
            } finally {
                preparingSessions.remove(sessionId)
                if (queueTerminalPhases[sessionId] == GenerationPhase.COMPLETED) dispatchComposerQueue(sessionId)
            }
        }.also { job ->
            job.invokeOnCompletion {
                if (panelSubmission != null && pendingPermissionTurn?.sessionId != sessionId) settlePanelSubmission(sessionId, panelSubmission)
            }
        }
        PanelSendResult.STARTED
    }

    fun sendMessage(text: String, imageUris: List<PlatformChatUri> = emptyList()) {
        val sessionId = _currentSessionId.value
        if (sessionId == null) return
        if (_isImportingDocument.value) {
            _error.value = stringResourceResolver(Res.string.chat_document_import_in_progress)
            return
        }
        val documents = _draftDocuments.value
        val quotes = ComposerQuotes.toMessageQuotes(_draftQuotes.value)
        if (text.isBlank() && imageUris.isEmpty() && documents.isEmpty() && quotes.isEmpty()) return

        if (store.getSession(sessionId) == null) return

        if (generationPresentationStore.submittedDraft(sessionId)?.recoveryReady == true) {
            if (!draftRecoveryRetries.add(sessionId)) return
            val inputAtClick = _inputText.value
            val textAtClick = inputAtClick.ifBlank { text }
            val documentsAtClick = documents.toList()
            val quotesAtClick = _draftQuotes.value.toList()
            val composerImagesAtClick = composerImages.toList()
            val imagesAtClick = (imageUris + composerImagesAtClick).distinct()
            viewModelScope.launch {
                try {
                    restoreSubmittedDraftFromPresentation(sessionId)
                    if (_currentSessionId.value == sessionId && generationPresentationStore.submittedDraft(sessionId) == null) {
                        if (_inputText.value == inputAtClick && _draftDocuments.value == documentsAtClick && _draftQuotes.value == quotesAtClick && composerImages == composerImagesAtClick) {
                            sendMessage(text, imageUris)
                        } else {
                            if (textAtClick.isNotBlank() && !_inputText.value.contains(textAtClick)) {
                                _inputText.value = listOf(textAtClick, _inputText.value).filter { it.isNotBlank() }.joinToString("\n\n")
                            }
                            _draftDocuments.value = (documentsAtClick + _draftDocuments.value).distinctBy { it.id }
                            _draftQuotes.value = ComposerQuotes.merge(quotesAtClick, _draftQuotes.value)
                            composerImages = (imagesAtClick + composerImages).distinct()
                            _restoredDraftImages.value = composerImages.map(PlatformChatUri::toString).takeIf { it.isNotEmpty() }
                        }
                    }
                } finally {
                    draftRecoveryRetries.remove(sessionId)
                }
            }
            return
        }
        if (isSessionGenerating(sessionId)) {
            enqueueComposerDraft(sessionId, text, imageUris, documents, quotes)
            return
        }
        InfinityLogger.diagnostic("generation.send_accepted", mapOf(
            "sessionId" to sessionId, "monotonicMs" to System.nanoTime() / 1_000_000,
        ))
        cancelPendingPreparation(sessionId)
        preparingSessions.add(sessionId)
        val submissionId = takeDraftForSending(sessionId, text, imageUris)
        generationJobs[sessionId] = viewModelScope.launch {
            try {
                sendPreparationMutex(sessionId).withLock {
                    closePendingApprovalBeforeNewTurn(sessionId)
                    val session = ensureNotPartiallyHydrated(sessionId) ?: return@withLock
                    if (_currentSessionId.value == sessionId) {
                        _generationStatus.update { GenerationStatus.UPLOADING }
                        _isGenerating.update { true }
                        _error.update { null }
                        _generationNotice.value = null
                        _backgroundServiceStoppedError.value = null
                        _backgroundWarning.value = null
                        _providerResolutionFailure.value = null
                        if (!_compressionState.value.isCompressing) dismissCompressionResult()
                    }

                    val imageAnnotations = try {
                        imageUris.map { readAnnotationForSend(it, session) }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) {
                        restoreSubmittedDraft(sessionId)
                        if (_currentSessionId.value == sessionId) {
                            _error.value = failure.message ?: stringResourceResolver(Res.string.chat_image_read_failed)
                            _generationStatus.value = GenerationStatus.ERROR
                            _isGenerating.value = false
                        }
                        return@withLock
                    }
                    val imageDataUrls = if (imageUris.isNotEmpty()) {
                        val converted = withContext(Dispatchers.IO) {
                            imageUris.mapIndexed { index, uri -> uriToDataUrl(uri, annotated = imageAnnotations[index] != null) }
                        }
                        if (converted.any { it == null }) {
                            restoreSubmittedDraft(sessionId)
                            if (_currentSessionId.value == sessionId) {
                                _error.update { stringResourceResolver(Res.string.chat_image_read_failed) }
                                _generationStatus.update { GenerationStatus.ERROR }
                                _isGenerating.update { false }
                            }
                            return@withLock
                        }
                        converted.filterNotNull()
                    } else {
                        emptyList()
                    }

                    applyBackgroundPolicyGate(sessionId, session, text, imageDataUrls, documents, quotes, imageAnnotations = imageAnnotations, imageAnnotationContext = ImageAnnotationContext.from(session))
                }
            } finally {
                try {
                    val draft = generationPresentationStore.submittedDraft(sessionId)
                    if (draft?.submissionId == submissionId && draft.taskId == null && pendingPermissionTurn?.sessionId != sessionId) {
                        withContext(NonCancellable) { restoreSubmittedDraft(sessionId, expectedSubmissionId = submissionId) }
                    }
                } finally {
                    preparingSessions.remove(sessionId)
                    if (queueTerminalPhases[sessionId] == GenerationPhase.COMPLETED) dispatchComposerQueue(sessionId)
                }
            }
        }
    }


    private fun isSessionGenerating(sessionId: String): Boolean {
        if (sessionId in preparingSessions || pendingPermissionTurn?.sessionId == sessionId ||
            generationPresentationStore.submittedDraft(sessionId) != null
        ) return true
        if (store.getSession(sessionId)?.approvalRequest != null) return false
        val active = generationCoordinator.observe(sessionId).value
        return (active?.sessionId == sessionId && active.phase !in QUEUE_INACTIVE_PHASES) ||
            generationPresentationStore.observe(sessionId).value?.generating == true ||
            (_currentSessionId.value == sessionId && generationJobs[sessionId]?.isActive == true && _generationStatus.value == GenerationStatus.UPLOADING)
    }

    private suspend fun ComposerQueueStore.pauseIfRunningAway(sessionId: String) {
        var state = snapshot(sessionId)
        if (state.sending != null && generationCoordinator.observe(sessionId).value?.phase.let { it == null || it in QUEUE_INACTIVE_PHASES } && sessionId !in preparingSessions) {
            generationCoordinator.awaitSessionIdle(sessionId)
            state = snapshot(sessionId)
            state.sending?.let { sending ->
                rollback(sessionId, sending.id, state.pauseReason ?: queuePauseOverrides[sessionId] ?: QueuePauseReason.INTERRUPTED)
                queueSubmissions.remove(sessionId)
                queueUserMessageIds.remove(sessionId)
                return
            }
        }
        if (state.pauseReason == null && (state.items.isNotEmpty() || state.sending != null)) {
            pause(sessionId, queuePauseOverrides[sessionId] ?: QueuePauseReason.INTERRUPTED)
        }
    }

    private fun enqueueComposerDraft(sessionId: String, text: String, imageUris: List<PlatformChatUri>, documents: List<MessageDocumentAttachment>, quotes: List<MessageQuote>, steer: Boolean = false, moveToFront: Boolean = false, beforeEnqueue: () -> Unit = {}) {
        generationPresentationStore.discardComposerAttachments(sessionId)
        _inputText.value = ""
        _draftDocuments.value = emptyList()
        _draftQuotes.value = emptyList()
        _restoredDraftImages.value = null
        composerImages = emptyList()
        _draftConsumptionEpoch.value += 1
        pendingQueueWrites[sessionId] = (pendingQueueWrites[sessionId] ?: 0) + 1
        beforeEnqueue()
        viewModelScope.launch {
            var stored = false
            try {
                val item = composerQueueStore.enqueue(sessionId, text, imageUris.map(PlatformChatUri::toString), documents, quotes)
                stored = true
                if (steer && composerQueueStore.steer(sessionId, item.id)) queuePauseOverrides.remove(sessionId)
                if (moveToFront) composerQueueStore.moveToFront(sessionId, item.id)
                composerQueueStore.releaseDraftImages(sessionId, imageUris.mapNotNull { it.pathOrNull() })
                if (_currentSessionId.value != sessionId || !viewModelScope.isActive) composerQueueStore.pause(sessionId, queuePauseOverrides[sessionId] ?: QueuePauseReason.INTERRUPTED)
                else if (queueTerminalPhases[sessionId] in DRAFT_SETTLING_PHASES && sessionId !in stopAndSendSessions) {
                    val state = composerQueueStore.snapshot(sessionId)
                    if (state.pauseReason == null) composerQueueStore.pause(sessionId, queuePauseOverrides[sessionId] ?: QueuePauseReason.FAILED)
                }
                sessionManager.updateSessionDraft(sessionId, if (_currentSessionId.value == sessionId) _inputText.value.ifBlank { null } else store.getSession(sessionId)?.draft)
            } catch (failure: Exception) {
                withContext(NonCancellable) {
                    if (stored) {
                        val state = composerQueueStore.snapshot(sessionId)
                        composerQueueStore.pause(sessionId, state.pauseReason ?: if (failure is CancellationException) QueuePauseReason.INTERRUPTED else QueuePauseReason.FAILED)
                        _error.value = stringResourceResolver(Res.string.chat_queue_error_draft_after_enqueue)
                    } else {
                        composerDraftRecovery.retain(sessionId, com.promenar.infinity.data.chat.queue.RecoverableComposerDraft(text, imageUris.map(PlatformChatUri::toString), documents, quotes))
                        if (_currentSessionId.value == sessionId && viewModelScope.isActive) restoreFailedComposerDraft(sessionId)
                        _error.value = stringResourceResolver(Res.string.chat_queue_error_enqueue)
                    }
                }
                if (failure is kotlinx.coroutines.CancellationException) throw failure
            } finally {
                val remaining = (pendingQueueWrites[sessionId] ?: 1) - 1
                if (remaining == 0) pendingQueueWrites.remove(sessionId) else pendingQueueWrites[sessionId] = remaining
                if (viewModelScope.isActive && dispatchesAfterTerminal(sessionId, queueTerminalPhases[sessionId])) dispatchComposerQueue(sessionId)
            }
        }
    }

    /** 本轮终态后是否继续发出队列：正常完成，或“停止并立即发送”触发的取消。 */
    private fun dispatchesAfterTerminal(sessionId: String, phase: GenerationPhase?): Boolean =
        phase == GenerationPhase.COMPLETED || (phase == GenerationPhase.CANCELLED && sessionId in stopAndSendSessions)

    private suspend fun restoreFailedComposerDraft(sessionId: String) {
        if (_currentSessionId.value != sessionId || !viewModelScope.isActive) return
        val recovered = composerDraftRecovery.take(sessionId)
        if (recovered.isEmpty()) return
        _inputText.value = (recovered.map { it.text } + _inputText.value).filter { it.isNotBlank() }.joinToString("\n\n")
        _draftDocuments.value = (recovered.flatMap { it.documents } + _draftDocuments.value).distinctBy { it.id }
        _draftQuotes.value = ComposerQuotes.merge(ComposerQuotes.fromMessageQuotes(recovered.flatMap { it.quotes }), _draftQuotes.value)
        composerImages = (recovered.flatMap { it.imageUris }.map(::parsePlatformChatUri) + composerImages).distinct()
        _restoredDraftImages.value = composerImages.map(PlatformChatUri::toString).takeIf { it.isNotEmpty() }
        runCatching { sessionManager.updateSessionDraft(sessionId, _inputText.value.ifBlank { null }) }
            .onFailure { _error.value = stringResourceResolver(Res.string.chat_queue_error_draft_after_restore) }
    }

    /**
     * 本轮未成功结束时队列的暂停原因。用户停止会先同步记下 STOPPED，再异步写盘；
     * 终态处理可能读到写盘前的快照，取消时必须优先采用它，不能误报成“离开会话”。
     */
    private fun terminalQueuePauseReason(sessionId: String, phase: GenerationPhase?): QueuePauseReason =
        if (phase == GenerationPhase.CANCELLED) queuePauseOverrides[sessionId] ?: QueuePauseReason.INTERRUPTED
        else QueuePauseReason.FAILED

    /** 界面选图或移除图片时同步，用于编辑队列项前检查输入区是否为空。 */
    fun updateComposerImages(imageUris: List<PlatformChatUri>) {
        composerImages = imageUris.toList()
    }

    fun steerQueuedMessage(id: String) {
        val sessionId = _currentSessionId.value ?: return
        queueAction {
            if (composerQueueStore.steer(sessionId, id)) {
                queuePauseOverrides.remove(sessionId)
                dispatchComposerQueue(sessionId)
            }
        }
    }

    /** 生成中立即打断当前步骤并注入当前循环；不在生成时等同普通发送。 */
    fun sendMessageSteering(text: String, imageUris: List<PlatformChatUri> = emptyList()) {
        val sessionId = _currentSessionId.value ?: return
        if (!queuesDraft(sessionId, text, imageUris)) return sendMessage(text, imageUris)
        enqueueComposerDraft(sessionId, text, imageUris, _draftDocuments.value, ComposerQuotes.toMessageQuotes(_draftQuotes.value), steer = true)
    }

    /** 停止本轮，草稿排到队首并在停止落定后立即发出；不在生成时等同普通发送。 */
    fun stopAndSendNow(text: String, imageUris: List<PlatformChatUri> = emptyList()) {
        val sessionId = _currentSessionId.value ?: return
        if (!queuesDraft(sessionId, text, imageUris)) return sendMessage(text, imageUris)
        stopAndSendSessions += sessionId
        // 先登记待写入草稿再取消旧循环，新条目入队时旧循环已撤销，终态派发也会等待写盘。
        enqueueComposerDraft(sessionId, text, imageUris, _draftDocuments.value, ComposerQuotes.toMessageQuotes(_draftQuotes.value),
            moveToFront = true, beforeEnqueue = ::cancelCurrentSessionGeneration)
        viewModelScope.launch {
            sendPreparationMutex(sessionId).withLock { terminateSessionWork(sessionId) }
        }
    }

    /** 与 [sendMessage] 的排队判定一致：只有生成中且没有待审批时，草稿才进入队列。 */
    private fun queuesDraft(sessionId: String, text: String, imageUris: List<PlatformChatUri>): Boolean =
        !_isImportingDocument.value &&
            (text.isNotBlank() || imageUris.isNotEmpty() || _draftDocuments.value.isNotEmpty() || ComposerQuotes.annotatedCount(_draftQuotes.value) > 0) &&
            store.getSession(sessionId)?.approvalRequest == null && isSessionGenerating(sessionId)

    fun removeQueuedMessage(id: String) {
        val sessionId = _currentSessionId.value ?: return
        queueAction {
            queueMutex(sessionId).withLock {
                val item = composerQueueStore.snapshot(sessionId).items.firstOrNull { it.id == id }
                try { composerQueueStore.remove(sessionId, id) }
                finally {
                    if (!composerQueueStore.handlesPanelMessages && item != null && composerQueueStore.snapshot(sessionId).items.none { it.id == id })
                        postPanelMessage(sessionId, item.origin, false)
                }
            }
        }
    }

    fun moveQueuedMessageToFront(id: String) {
        val sessionId = _currentSessionId.value ?: return
        queueAction { composerQueueStore.moveToFront(sessionId, id) }
    }

    fun editQueuedMessage(id: String): Boolean {
        val sessionId = _currentSessionId.value ?: return false
        if (editingQueueItem || _inputText.value.isNotBlank() || _draftDocuments.value.isNotEmpty() || _draftQuotes.value.isNotEmpty() ||
            composerImages.isNotEmpty() || !_restoredDraftImages.value.isNullOrEmpty() || _isImportingDocument.value
        ) return false
        if (composerQueue.value.items.none { it.id == id }) return false
        editingQueueItem = true
        queueAction {
            withContext(NonCancellable) {
                queueMutex(sessionId).withLock {
                    var prepared: QueuedMessage? = null
                    var committed = false
                    try {
                        prepared = composerQueueStore.prepareEdit(sessionId, id) ?: return@withLock
                        // 复制之后重验输入区，确认接受时先同步交接草稿，再提交队列移除。
                        if (!viewModelScope.isActive || _currentSessionId.value != sessionId || _inputText.value.isNotBlank() ||
                            _draftDocuments.value.isNotEmpty() || _draftQuotes.value.isNotEmpty() || composerImages.isNotEmpty() || !_restoredDraftImages.value.isNullOrEmpty()
                        ) return@withLock
                        val item = prepared
                        _inputText.value = item.text
                        _draftDocuments.value = item.documents
                        _draftQuotes.value = ComposerQuotes.fromMessageQuotes(item.quotes)
                        composerImages = item.imagePaths.map { fileToPlatformChatUri(java.io.File(it)) }
                        _restoredDraftImages.value = composerImages.map(PlatformChatUri::toString).takeIf { it.isNotEmpty() }
                        try {
                            committed = composerQueueStore.completeEdit(sessionId, item)
                        } catch (failure: Exception) {
                            releaseUncommittedEditFromComposer(sessionId, item)
                            throw failure
                        }
                        if (!committed) {
                            releaseUncommittedEditFromComposer(sessionId, item)
                        } else {
                            if (!composerQueueStore.handlesPanelMessages) postPanelMessage(sessionId, item.origin, false)
                            sessionManager.updateSessionDraft(sessionId, if (_currentSessionId.value == sessionId) _inputText.value.ifBlank { null } else item.text.ifBlank { null })
                            if (_currentSessionId.value != sessionId || !viewModelScope.isActive) {
                                composerDraftRecovery.retain(sessionId, com.promenar.infinity.data.chat.queue.RecoverableComposerDraft(item.text, item.imagePaths.map { fileToPlatformChatUri(java.io.File(it)).toString() }, item.documents, item.quotes))
                            }
                        }
                    } finally {
                        if (!committed) prepared?.let { composerQueueStore.cancelEdit(sessionId, it) }
                        editingQueueItem = false
                    }
                }
            }
        }
        return true
    }

    private fun releaseUncommittedEditFromComposer(sessionId: String, item: QueuedMessage) {
        if (_currentSessionId.value != sessionId) return
        if (_inputText.value == item.text) _inputText.value = ""
        _draftDocuments.value = _draftDocuments.value.filterNot { doc -> item.documents.any { it.id == doc.id } }
        _draftQuotes.value = _draftQuotes.value.filterNot { draft -> item.quotes.any { it.sourceMessageId == draft.sourceMessageId && it.text == draft.text } }
        composerImages = composerImages.filterNot { it.pathOrNull() in item.imagePaths }
        _restoredDraftImages.value = composerImages.map(PlatformChatUri::toString).takeIf { it.isNotEmpty() }
    }

    fun resumeComposerQueue() {
        val sessionId = _currentSessionId.value ?: return
        queuePauseOverrides.remove(sessionId)
        queueAction {
            composerQueueStore.pause(sessionId, null)
            dispatchComposerQueue(sessionId)
        }
    }

    private fun queueAction(action: suspend () -> Unit) {
        viewModelScope.launch {
            try { action() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) { _error.value = stringResourceResolver(Res.string.chat_queue_error_update) }
        }
    }

    private fun dispatchComposerQueue(sessionId: String) {
        if (!viewModelScope.isActive) return
        if (queueDispatchJobs[sessionId]?.isActive == true) {
            queueDispatchRequested.add(sessionId)
            return
        }
        lateinit var dispatch: Job
        dispatch = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                queueMutex(sessionId).withLock queue@ {
                    if (_currentSessionId.value != sessionId || isSessionGenerating(sessionId) ||
                        pendingQueueWrites[sessionId] != null || queueSubmissions.containsKey(sessionId) || pendingDraftClearTaskId != null || submittedDraft?.sessionId == sessionId
                    ) return@queue
                    generationCoordinator.awaitSessionIdle(sessionId)
                    if (_currentSessionId.value != sessionId || isSessionGenerating(sessionId) || pendingQueueWrites[sessionId] != null) return@queue
                    val state = composerQueueStore.snapshot(sessionId)
                    if (state.pauseReason != null || state.items.isEmpty()) return@queue
                    val item = composerQueueStore.claimNext(sessionId) ?: return@queue
                    queueTerminalPhases.remove(sessionId)
                    stopAndSendSessions.remove(sessionId)
                    queuePauseOverrides.remove(sessionId)
                    queueSubmissions[sessionId] = item
                    preparingSessions.add(sessionId)
                    try {
                        sendPreparationMutex(sessionId).withLock preparation@ {
                            if (_currentSessionId.value != sessionId) {
                                restoreSubmittedDraft(sessionId, queueReason = QueuePauseReason.INTERRUPTED)
                                return@preparation
                            }
                            closePendingApprovalBeforeNewTurn(sessionId)
                            val session = ensureNotPartiallyHydrated(sessionId) ?: error("会话已删除")
                            _isGenerating.value = true
                            _generationStatus.value = GenerationStatus.UPLOADING
                            val imageAnnotations = item.imagePaths.map { readAnnotationForSend(fileToPlatformChatUri(java.io.File(it)), session) }
                            val images = if (item.imagePaths.isEmpty()) emptyList() else withContext(Dispatchers.IO) {
                                item.imagePaths.mapIndexed { index, path ->
                                    uriToDataUrl(fileToPlatformChatUri(java.io.File(path)), annotated = imageAnnotations[index] != null) ?: error("无法读取排队图片")
                                }
                            }
                            if (_currentSessionId.value != sessionId) {
                                restoreSubmittedDraft(sessionId, queueReason = QueuePauseReason.INTERRUPTED)
                            } else {
                                applyBackgroundPolicyGate(sessionId, session, item.text, images, item.documents, item.quotes, imageAnnotations = imageAnnotations, imageAnnotationContext = ImageAnnotationContext.from(session))
                            }
                        }
                    } catch (failure: Exception) {
                        withContext(NonCancellable) {
                            restoreSubmittedDraft(sessionId, queueReason = if (failure is CancellationException) QueuePauseReason.INTERRUPTED else QueuePauseReason.FAILED)
                        }
                        if (failure is kotlinx.coroutines.CancellationException) throw failure
                        if (_currentSessionId.value == sessionId) {
                            _error.value = stringResourceResolver(Res.string.chat_queue_error_send)
                            _isGenerating.value = false
                        }
                    } finally {
                        preparingSessions.remove(sessionId)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                queueTerminalPhases[sessionId] = GenerationPhase.FAILED
                if (_currentSessionId.value == sessionId) _error.value = stringResourceResolver(Res.string.chat_queue_error_send)
                runCatching { composerQueueStore.pause(sessionId, QueuePauseReason.FAILED) }
                if (_currentSessionId.value == sessionId) _composerQueue.value = _composerQueue.value.copy(pauseReason = ComposerQueuePauseReason.FAILED)
            } finally {
                if (queueDispatchJobs.remove(sessionId, dispatch)) {
                    val requested = queueDispatchRequested.remove(sessionId)
                    if (requested) dispatchComposerQueue(sessionId)
                    else if (viewModelScope.isActive && _currentSessionId.value == sessionId &&
                        queueTerminalPhases[sessionId] == GenerationPhase.COMPLETED &&
                        !isSessionGenerating(sessionId) && !queueSubmissions.containsKey(sessionId) && pendingQueueWrites[sessionId] == null
                    ) {
                        val remaining = composerQueueStore.snapshot(sessionId)
                        if (remaining.items.isNotEmpty() && remaining.pauseReason == null) dispatchComposerQueue(sessionId)
                    }
                }
            }
        }
        queueDispatchJobs[sessionId] = dispatch
        dispatch.start()
    }


    private fun currentBackgroundAllowed(): Boolean {
        val snapshot = notificationPermissionGateway?.current() ?: return true
        return snapshot.sdkInt < 33 || snapshot.granted
    }

    /**
     * 发送后台可持续生成前的权限时序门：在添加消息/启动生成之前决定运行策略。
     * 未授权且从未问过时必须先解释并取得系统结果，因此暂存该轮次并发出权限请求，
     * 绝不在此状态下以 BACKGROUND_ALLOWED 启动前台服务。
     */
    private suspend fun applyBackgroundPolicyGate(
        sessionId: String,
        session: Session,
        text: String,
        imageDataUrls: List<String>,
        documents: List<MessageDocumentAttachment>,
        quotes: List<MessageQuote> = emptyList(),
        assistantMessageIdsToReplace: Set<String> = emptySet(),
        reuseUserMessageId: String? = null,
        imageAnnotations: List<ImageAnnotation?> = emptyList(),
        imageAnnotationContext: ImageAnnotationContext? = null,
        consumeComposerDraft: Boolean = true,
        editedUser: EditedUserMessagePayload? = null,
    ) {
        when (
            com.promenar.infinity.background.generation.resolveBackgroundGenerationPolicy(
                notificationPermissionGateway?.current(),
            )
        ) {
            com.promenar.infinity.background.generation.BackgroundGenerationPolicy.BACKGROUND_ALLOWED ->
                enqueuePreparedUserTurnAfterReplacement(
                    sessionId,
                    session,
                    text,
                    imageDataUrls,
                    documents,
                    backgroundAllowed = true,
                    assistantMessageIdsToReplace = assistantMessageIdsToReplace,
                    reuseUserMessageId = reuseUserMessageId,
                    quotes = quotes,
                    imageAnnotations = imageAnnotations,
                    imageAnnotationContext = imageAnnotationContext,
                    consumeComposerDraft = consumeComposerDraft,
                    editedUser = editedUser,
                )
            com.promenar.infinity.background.generation.BackgroundGenerationPolicy.FOREGROUND_ONLY ->
                enqueuePreparedUserTurnAfterReplacement(
                    sessionId,
                    session,
                    text,
                    imageDataUrls,
                    documents,
                    backgroundAllowed = false,
                    assistantMessageIdsToReplace = assistantMessageIdsToReplace,
                    reuseUserMessageId = reuseUserMessageId,
                    quotes = quotes,
                    imageAnnotations = imageAnnotations,
                    imageAnnotationContext = imageAnnotationContext,
                    consumeComposerDraft = consumeComposerDraft,
                    editedUser = editedUser,
                )
            com.promenar.infinity.background.generation.BackgroundGenerationPolicy.REQUIRES_PERMISSION -> {
                if (_currentSessionId.value != sessionId) {
                    restoreSubmittedDraft(sessionId)
                    return
                }
                val token = IdGenerator.message("perm")
                pendingPermissionTurn = PendingPermissionTurn(
                    token,
                    sessionId,
                    text,
                    imageDataUrls,
                    documents,
                    assistantMessageIdsToReplace,
                    reuseUserMessageId,
                    quotes,
                    imageAnnotations,
                    imageAnnotationContext,
                    consumeComposerDraft,
                    editedUser,
                )
                mutableNotificationPermissionRequest.value = NotificationPermissionRequest(token)
                _isGenerating.value = false
                _generationStatus.value = GenerationStatus.IDLE
            }
        }
    }

    private fun resumePendingPermissionTurn(token: String, granted: Boolean) {
        val pending = pendingPermissionTurn ?: return
        if (pending.token != token) return
        pendingPermissionTurn = null
        clearNotificationPermissionRequestForTask(token)
        generationJobs[pending.sessionId] = viewModelScope.launch {
            try {
                sendPreparationMutex(pending.sessionId).withLock {
                    if (_currentSessionId.value != pending.sessionId) {
                        restoreSubmittedDraft(pending.sessionId, queueReason = QueuePauseReason.INTERRUPTED)
                        return@withLock
                    }
                    _generationStatus.update { GenerationStatus.UPLOADING }
                    _isGenerating.update { true }
                    _error.update { null }
                    _generationNotice.value = null
                    _backgroundServiceStoppedError.value = null
                    _backgroundWarning.value = null
                    _providerResolutionFailure.value = null
                    val session = store.getSession(pending.sessionId)
                    if (session == null) {
                        _isGenerating.update { false }
                        return@withLock
                    }
                    try {
                        enqueuePreparedUserTurnAfterReplacement(
                            pending.sessionId,
                            session,
                            pending.text,
                            pending.imageDataUrls,
                            pending.documents,
                            backgroundAllowed = granted,
                            assistantMessageIdsToReplace = pending.assistantMessageIdsToReplace,
                            reuseUserMessageId = pending.reuseUserMessageId,
                            quotes = pending.quotes,
                            imageAnnotations = pending.imageAnnotations,
                            imageAnnotationContext = pending.imageAnnotationContext,
                            consumeComposerDraft = pending.consumeComposerDraft,
                            editedUser = pending.editedUser,
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        if (_currentSessionId.value == pending.sessionId) {
                            _error.value = if (pending.editedUser != null) stringResourceResolver(Res.string.chat_message_edit_failed)
                            else "旧回复删除失败，已取消重试"
                            _generationStatus.update { GenerationStatus.ERROR }
                            _isGenerating.update { false }
                        }
                    }
                }
            } finally {
                panelSubmissions[pending.sessionId]?.let { settlePanelSubmission(pending.sessionId, it) }
                if (generationPresentationStore.submittedDraft(pending.sessionId)?.taskId == null) {
                    withContext(NonCancellable) {
                        restoreSubmittedDraftFromPresentation(pending.sessionId)
                    }
                }
            }
        }
    }

    private suspend fun enqueuePreparedUserTurnAfterReplacement(
        sessionId: String,
        session: Session,
        text: String,
        imageDataUrls: List<String>,
        documents: List<MessageDocumentAttachment>,
        backgroundAllowed: Boolean,
        assistantMessageIdsToReplace: Set<String>,
        reuseUserMessageId: String?,
        quotes: List<MessageQuote> = emptyList(),
        imageAnnotations: List<ImageAnnotation?> = emptyList(),
        imageAnnotationContext: ImageAnnotationContext? = null,
        consumeComposerDraft: Boolean = true,
        editedUser: EditedUserMessagePayload? = null,
    ) {
        if (reuseUserMessageId != null) {
            enqueuePreparedAssistantRetry(
                sessionId,
                session,
                reuseUserMessageId,
                text,
                backgroundAllowed,
                assistantMessageIdsToReplace,
                editedUser,
            )
        } else {
            enqueuePreparedUserTurn(sessionId, session, text, imageDataUrls, documents, backgroundAllowed, quotes, imageAnnotations, imageAnnotationContext, consumeComposerDraft)
        }
    }

    private fun updateReplacingMessages(sessionId: String, task: GenerationTaskSnapshot?) {
        val entry = replacingMessagesBySession[sessionId]
        val ids = if (entry != null && task?.taskId == entry.first && task.phase !in FOREGROUND_STOPPING_PHASES) {
            entry.second
        } else {
            if (entry != null) replacingMessagesBySession.remove(sessionId, entry)
            emptySet()
        }
        if (_currentSessionId.value == sessionId) _replacingMessageIds.value = ids
    }

    private fun clearReplacingMessages(sessionId: String) {
        replacingMessagesBySession.remove(sessionId)
        if (_currentSessionId.value == sessionId) _replacingMessageIds.value = emptySet()
    }

    private suspend fun enqueuePreparedAssistantRetry(
        sessionId: String,
        session: Session,
        userMessageId: String,
        text: String,
        backgroundAllowed: Boolean,
        assistantMessageIdsToReplace: Set<String>,
        editedUser: EditedUserMessagePayload? = null,
    ): Boolean = store.turnAdmission.withLock(sessionId) {
        val assistantMessageId = IdGenerator.message("ai")
        var editStaged = false
        var admitted = false
        try {
            // 权限裁决完成后才暂存，切会话或取消权限请求时数据库无需恢复。
            if (editedUser != null) {
                editStaged = true
                messageManager.stageUserMessageEditForRegeneration(sessionId, userMessageId, editedUser)
            }
            messageManager.addMessage(
                sessionId,
                Message(
                    id = assistantMessageId,
                    role = MessageRole.ASSISTANT,
                    content = "",
                    modelId = session.modelId,
                    parentMessageId = userMessageId,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                val result = generateMessage(
                    sessionId = sessionId,
                    interventionContent = "",
                    isResumption = false,
                    existingAssistantMsgId = assistantMessageId,
                    userMsgId = userMessageId,
                    userContent = text,
                    backgroundAllowed = backgroundAllowed,
                    rollbackUserOnPreparationFailure = false,
                    assistantMessageIdsToReplace = assistantMessageIdsToReplace,
                )
                val taskId = when (result) {
                    is com.promenar.infinity.domain.generation.StartGenerationResult.Started -> result.taskId
                    is com.promenar.infinity.domain.generation.StartGenerationResult.Queued -> result.taskId
                    else -> null
                }
                admitted = taskId != null
                if (taskId != null && assistantMessageIdsToReplace.isNotEmpty()) {
                    replacingMessagesBySession[sessionId] = taskId to assistantMessageIdsToReplace
                    updateReplacingMessages(sessionId, generationCoordinator.observe(sessionId).value)
                }
            }
            if (admitted) return@withLock true
        } catch (failure: Throwable) {
            if (!admitted) {
                try {
                    discardUnstartedRetry(sessionId, assistantMessageId, userMessageId.takeIf { editStaged })
                } catch (cleanup: Throwable) {
                    failure.addSuppressed(cleanup)
                }
            }
            throw failure
        }
        discardUnstartedRetry(sessionId, assistantMessageId, userMessageId.takeIf { editStaged })
        if (_currentSessionId.value == sessionId) {
            _isGenerating.value = false
            _generationStatus.value = GenerationStatus.ERROR
        }
        false
    }

    private suspend fun discardUnstartedRetry(sessionId: String, assistantMessageId: String, editedUserId: String?) =
        withContext(NonCancellable) {
            clearReplacingMessages(sessionId)
            try {
                messageManager.discardPreparedMessages(sessionId, listOf(assistantMessageId))
            } finally {
                editedUserId?.let { messageManager.rollbackStagedUserMessageEditIfPresent(sessionId, it) }
            }
        }

    private fun uriToDataUrl(uri: PlatformChatUri, annotated: Boolean = false): String? =
        if (annotated) {
            host.openUriInputStream(uri)?.use { readBoundedChatImageBytes(it) }?.let(ChatImageEncoder::encodeAnnotatedPreview)
        } else {
            ChatImageEncoder.encodeToDataUrl { host.openUriInputStream(uri) }
        }

    private suspend fun enqueuePreparedUserTurn(
        sessionId: String,
        session: Session,
        text: String,
        imageDataUrls: List<String>,
        documents: List<MessageDocumentAttachment>,
        backgroundAllowed: Boolean,
        quotes: List<MessageQuote> = emptyList(),
        imageAnnotations: List<ImageAnnotation?> = emptyList(),
        imageAnnotationContext: ImageAnnotationContext? = null,
        consumeComposerDraft: Boolean = true,
    ) = store.turnAdmission.withLock(sessionId) {
        val userMsgId = IdGenerator.message("user")
        val assistantMsgId = IdGenerator.message("ai")
        val queuedSubmission = queueSubmissions[sessionId]
        val panelSubmission = panelSubmissions[sessionId]?.takeIf { queuedSubmission == null }
        if (panelSubmission != null) {
            withContext(NonCancellable) {
                composerQueueStore.bindPanelMessage(sessionId, panelSubmission.origin, userMsgId)
                panelSubmission.userMessageId = userMsgId
            }
        }
        if (consumeComposerDraft && queuedSubmission == null) {
            generationPresentationStore.submittedDraft(sessionId)?.copy(userMessageId = userMsgId)?.let { draft ->
                if (_currentSessionId.value == sessionId) submittedDraft = draft
                generationPresentationStore.retainSubmittedDraft(draft)
            }
        }
        queuedSubmission?.let { item ->
            queueUserMessageIds[sessionId] = userMsgId
            composerQueueStore.bindSending(sessionId, item.id, userMsgId)
        }

        try {
            val userMessage = Message(
                id = userMsgId,
                role = MessageRole.USER,
                content = text,
                userImages = imageDataUrls.ifEmpty { null },
                userImageAnnotations = imageAnnotations.takeIf { annotations -> annotations.any { it != null } },
                userImageAnnotationContext = imageAnnotationContext?.takeIf { imageAnnotations.any { it != null } },
                userDocuments = documents.ifEmpty { null },
                quotes = quotes.ifEmpty { null },
                createdAt = System.currentTimeMillis()
            )
            messageManager.addMessage(sessionId, userMessage)

            val assistantMessage = Message(
                id = assistantMsgId,
                role = MessageRole.ASSISTANT,
                content = "",
                modelId = session.modelId,
                parentMessageId = userMsgId,
                createdAt = System.currentTimeMillis()
            )
            messageManager.addMessage(sessionId, assistantMessage)

            when (
                val start = generateMessage(
                    sessionId,
                    "",
                    false,
                    assistantMsgId,
                    userMsgId,
                    text,
                    backgroundAllowed,
                    rollbackUserOnPreparationFailure = true,
                    clearDraftOnConnecting = consumeComposerDraft && queuedSubmission == null,
                )
            ) {
                is com.promenar.infinity.domain.generation.StartGenerationResult.Started,
                is com.promenar.infinity.domain.generation.StartGenerationResult.Queued,
                is com.promenar.infinity.domain.generation.StartGenerationResult.Existing -> {
                    if (panelSubmission != null) panelSubmission.accepted = true
                    if (queuedSubmission != null) {
                        viewModelScope.launch {
                            composerQueueStore.observe(sessionId).first { it.sending?.id != queuedSubmission.id }
                            if (queueSubmissions[sessionId]?.id == queuedSubmission.id) {
                                queueSubmissions.remove(sessionId)
                                queueUserMessageIds.remove(sessionId)
                            }
                            if (queueTerminalPhases[sessionId] == GenerationPhase.COMPLETED) dispatchComposerQueue(sessionId)
                        }
                    } else if (consumeComposerDraft &&
                        _currentSessionId.value == sessionId &&
                        pendingDraftClearTaskId != null &&
                        generationPresentationStore.observe(sessionId).value == null &&
                        generationCoordinator.observe(sessionId).value == null &&
                        messageRepository.getById(userMsgId) != null
                    ) {
                        pendingDraftClearTaskId = null
                        consumeAcceptedDraft(sessionId)
                    }
                }
                is com.promenar.infinity.domain.generation.StartGenerationResult.Busy,
                is com.promenar.infinity.domain.generation.StartGenerationResult.Rejected,
                null -> {
                    messageManager.discardPreparedMessages(
                        sessionId,
                        listOf(assistantMsgId, userMsgId),
                    )
                    if (_currentSessionId.value == sessionId) pendingDraftClearTaskId = null
                    restoreSubmittedDraft(sessionId, fallbackText = text,
                        queueReason = if (start is com.promenar.infinity.domain.generation.StartGenerationResult.Busy) QueuePauseReason.BUSY else QueuePauseReason.FAILED)
                    if (_currentSessionId.value == sessionId) {
                        _isGenerating.value = false
                        _generationStatus.value = GenerationStatus.ERROR
                        _generationNotice.value = when (start) {
                        is com.promenar.infinity.domain.generation.StartGenerationResult.Busy ->
                            GenerationFailureNotice.from(
                                com.promenar.infinity.domain.generation.GenerationFailure.busy(),
                            )
                        is com.promenar.infinity.domain.generation.StartGenerationResult.Rejected ->
                            GenerationFailureNotice.from(start.error.failure)
                        else -> GenerationFailureNotice.from(
                            com.promenar.infinity.domain.generation.GenerationFailure.unknown(
                                technical = "generation request did not start",
                            ),
                        )
                        }
                    }
                }
            }
        } catch (failure: Throwable) {
            withContext(NonCancellable) {
                runCatching {
                    messageManager.discardPreparedMessages(
                        sessionId,
                        listOf(assistantMsgId, userMsgId),
                    )
                }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                runCatching { restoreSubmittedDraft(sessionId, fallbackText = text) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                if (_currentSessionId.value == sessionId) _isGenerating.value = false
            }
            throw failure
        }
    }

    /**
     * 新回合（发送、重新生成、删除待审批回复）开始前关闭仍在等待的审批：
     * 未决调用写入“已取消”结果，协议历史中每个工具调用都有对应结果。
     */
    private suspend fun closePendingApprovalBeforeNewTurn(sessionId: String) {
        val session = store.getSession(sessionId) ?: return
        if (session.approvalRequest == null && session.loopStatus !in setOf(
                com.promenar.infinity.data.model.LoopStatus.PAUSED,
                com.promenar.infinity.data.model.LoopStatus.WAITING_FOR_INPUT,
                com.promenar.infinity.data.model.LoopStatus.INPUT_ANSWERED,
            )) return
        terminateSessionWork(sessionId, cancelAsyncInteractions = false)
    }

    /** 终止当前任务时同步审批终态，并在不可取消的 IO 清理中关闭该会话的 SSH owner。 */
    private suspend fun terminateSessionWork(sessionId: String, cancelAsyncInteractions: Boolean = true) {
        // 准备锁等待期间可能登记了续跑任务，获锁后必须再次同步取消。
        fun cancelCurrentTask() {
            generationCoordinator.observe(sessionId).value?.let {
                generationCoordinator.cancel(it.taskId, com.promenar.infinity.domain.generation.CancellationReason.USER)
            }
        }
        suspend fun closeInteractionLedger() {
            val results = if (cancelAsyncInteractions) askUserLedger.cancel(sessionId) else askUserLedger.cancelBlocking(sessionId)
            results.forEach { messageManager.mirrorPersistedMessage(sessionId, it) }
        }
        cancelCurrentTask()
        try {
            val session = store.getSession(sessionId)
            val waitingForInput = session?.loopStatus in setOf(LoopStatus.WAITING_FOR_INPUT, LoopStatus.INPUT_ANSWERED) ||
                pendingQuestion.value?.let { !it.isAsync && it.sessionId == sessionId } == true
            val mayHaveAsyncInput = cancelAsyncInteractions && (session == null || session.messages.any { message ->
                message.toolCalls.orEmpty().any { it.name in interactiveToolNames && hasAsyncInteractiveWait(it.arguments) }
            })
            if (waitingForInput) generationCoordinator.cancelAndJoinSession(sessionId, com.promenar.infinity.domain.generation.CancellationReason.USER)
            if ((waitingForInput || mayHaveAsyncInput) &&
                !com.promenar.infinity.startup.StartupWriteBarrier.isSubsystemIsolated(com.promenar.infinity.startup.StartupSubsystem.TOOL_LEDGER)
            ) {
                if (mayHaveAsyncInput) store.turnAdmission.withLock(sessionId) {
                    // 邮箱空闲唤醒与显式停止共用准入锁，期间可能已经登记新任务。
                    cancelCurrentTask()
                    closeInteractionLedger()
                } else closeInteractionLedger()
            }
            interactiveSubmissions.clearSession(sessionId)
            if (store.getSession(sessionId)?.approvalRequest != null) {
                try {
                    approvalManager.cancelPendingApproval(sessionId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // 台账无法写入取消结果时仍关闭请求，缺失结果由协议历史修复补齐。
                    InfinityLogger.logError("[ChatViewModel] close pending approval failed", error)
                }
            }
            approvalManager.setApprovalRequest(sessionId, null)
            approvalManager.setLoopStatus(sessionId, com.promenar.infinity.data.model.LoopStatus.PAUSED)
        } finally {
            if (!closeSessionSshOwner(sessionId)) throw CancellationException("SSH_CLEANUP_FAILED")
        }
    }

    private suspend fun closeSessionSshOwner(sessionId: String): Boolean =
        withContext(NonCancellable) {
            try {
                com.promenar.infinity.data.generation.awaitGenerationCleanup(
                    "closeSessionSshOwner", sessionId, sshCleanupTimeoutMs, sshCleanupDispatcher,
                ) { sshOwnerCloser("agent:$sessionId") }
                true
            } catch (_: com.promenar.infinity.data.generation.GenerationCleanupTimeout) {
                true
            } catch (_: Exception) {
                _error.value = "SSH_CLEANUP_FAILED"
                false
            }
        }

    /** 审批返回后为待决定的资源登记租约；已终止的审批释放资源。 */
    internal suspend fun settleApprovalSshOwner(sessionId: String, expectedTaskId: String?) {
        val currentTaskId = generationCoordinator.observe(sessionId).value?.taskId
        if (currentTaskId != null && currentTaskId != expectedTaskId) return
        val session = store.getSession(sessionId) ?: return
        if (session.approvalRequest != null && session.loopStatus == com.promenar.infinity.data.model.LoopStatus.WAITING_FOR_APPROVAL) {
            withContext(NonCancellable + sshCleanupDispatcher) {
                try {
                    sshOwnerPauser("agent:$sessionId")
                } catch (_: Exception) {
                    _error.value = "SSH_CLEANUP_FAILED"
                    closeSessionSshOwner(sessionId)
                }
            }
        } else if (session.approvalRequest == null && session.loopStatus == com.promenar.infinity.data.model.LoopStatus.PAUSED) {
            closeSessionSshOwner(sessionId)
        }
    }

    /** 仅供精确审批通过后的工具执行回调调用，执行前解除该 owner 的等待租约。 */
    internal suspend fun executeWithApprovedSshOwner(sessionId: String, execute: suspend () -> Unit) {
        withContext(sshCleanupDispatcher) {
            try {
                sshOwnerResumer("agent:$sessionId")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                throw com.promenar.infinity.data.ssh.SshFailure("SSH_RESUME_FAILED")
            }
        }
        execute()
    }

    /**
     * 审批决定完成后继续本轮：新建助手消息承接后续回答并携带本轮用户消息，
     * 发起工具调用的原消息与其工具结果保持不变，协议历史才能保持调用与结果成对。
     */
    internal suspend fun resumeAfterApproval(sessionId: String) {
        val session = store.getSession(sessionId) ?: return
        val userMessage = com.promenar.infinity.data.generation.generationResumption(session)?.user ?: return
        enqueuePreparedAssistantRetry(
            sessionId = sessionId,
            session = session,
            userMessageId = userMessage.id,
            text = userMessage.content,
            backgroundAllowed = currentBackgroundAllowed(),
            assistantMessageIdsToReplace = emptySet(),
        )
    }

    /** 返回值仅表示本地受理；数据库失败保留原提问并通过错误通道提示。 */
    fun answerQuestion(
        expected: com.promenar.infinity.domain.ask.PendingQuestion,
        answer: com.promenar.infinity.domain.ask.AskUserAnswer,
    ): Boolean {
        val frozenAnswer = answer.copy(
            answers = answer.answers.mapValues { (_, labels) -> labels.toList() },
            customAnswers = answer.customAnswers.toMap(),
        )
        synchronized(questionSubmissionLock) {
            if (_currentSessionId.value != expected.sessionId || pendingQuestion.value != expected ||
                lastAnsweredQuestion == expected ||
                com.promenar.infinity.ui.chat.manager.AskUserValidation.answer(expected.request, frozenAnswer) != null ||
                !questionSubmissions.add(expected)) return false
        }
        val summary = when {
            frozenAnswer.skipped -> "已跳过"
            else -> {
                val text = buildList {
                    expected.request.questions.forEach { question ->
                        addAll(frozenAnswer.answers[question.header].orEmpty())
                        frozenAnswer.customAnswers[question.header]?.let(::add)
                    }
                    if (frozenAnswer.other != null) add("已填写补充回答")
                }.joinToString("、")
                val limit = 160
                val cut = if (text.length > limit && Character.isSurrogatePair(text[limit - 1], text[limit])) {
                    limit - 1
                } else {
                    limit
                }
                text.take(cut)
            }
        }
        val entry = acceptInteractiveSubmission(expected.sessionId, expected.assistantMessageId, expected.toolCallId,
            InteractiveSubmissionKind.ASK_USER, summary, expected.isAsync)
        if (entry == null) {
            synchronized(questionSubmissionLock) { questionSubmissions.remove(expected) }
            return false
        }
        viewModelScope.launch {
            var persisted = false
            try {
                val deferredAssistantId = sendPreparationMutex(expected.sessionId).withLock {
                    val result = askUserLedger.answer(expected, frozenAnswer)
                        ?: error("提问已变化或已经处理")
                    persisted = true
                    val continuation = result.continuation
                    markInteractivePersisted(entry, continuation?.assistant?.id)
                    synchronized(questionSubmissionLock) { lastAnsweredQuestion = expected }
                    messageManager.mirrorPersistedMessage(expected.sessionId, result.result)
                    if (continuation == null) return@withLock null
                    messageManager.mirrorPersistedMessage(expected.sessionId, continuation.assistant)
                    store.updateSession(expected.sessionId) { it.copy(loopStatus = LoopStatus.INPUT_ANSWERED) }
                    val oldPhase = generationCoordinator.observe(expected.sessionId).value?.phase
                    if (oldPhase == GenerationPhase.WAITING_INPUT || oldPhase == GenerationPhase.WAITING_APPROVAL)
                        return@withLock continuation.assistant.id
                    // 旧任务已退出时，在本次准备租约内直接续跑。
                    continuation.assistant.id.takeUnless {
                        tryStartQuestionResumption(expected.sessionId, it, entry)
                    }
                }
                deferredAssistantId?.let {
                    launchQuestionResumption(expected.sessionId, entry, expectedAssistantId = it)
                }
            } catch (cancelled: CancellationException) {
                interactiveSubmissions.clear(entry)
                throw cancelled
            } catch (_: Exception) {
                interactiveSubmissions.clear(entry)
                if (_currentSessionId.value == expected.sessionId)
                    _error.value = stringResourceResolver(
                        if (persisted) Res.string.ask_user_resume_failed else Res.string.ask_user_answer_failed,
                    )
            } finally {
                if (!persisted) interactiveSubmissions.clear(entry)
                synchronized(questionSubmissionLock) { questionSubmissions.remove(expected) }
            }
        }
        return true
    }

    private fun launchQuestionResumption(
        sessionId: String,
        entry: InteractiveSubmissions.Entry? = null,
        expectedAssistantId: String? = null,
        expectedToolCallId: String? = null,
    ) {
        viewModelScope.launch {
            try {
                resumeAfterQuestion(sessionId, entry, expectedAssistantId, expectedToolCallId)
            } catch (cancelled: CancellationException) {
                entry?.let(interactiveSubmissions::clear)
                throw cancelled
            } catch (_: Exception) {
                entry?.let(interactiveSubmissions::clear)
                if (_currentSessionId.value == sessionId) _error.value = stringResourceResolver(Res.string.ask_user_resume_failed)
            }
        }
    }

    private suspend fun resumeAfterQuestion(
        sessionId: String,
        fallbackEntry: InteractiveSubmissions.Entry?,
        expectedAssistantId: String?,
        expectedToolCallId: String?,
    ) {
        val continuation = askUserLedger.resumption(sessionId)?.takeIf {
            (expectedAssistantId != null && expectedAssistantId == it.assistant.id) ||
                (expectedToolCallId != null && expectedToolCallId == it.result.toolCallId && it.result.name == "request_secret")
        }
        if (continuation == null) {
            fallbackEntry?.let(interactiveSubmissions::clear)
            return
        }
        val continuationId = continuation.assistant.id
        if (expectedToolCallId != null) store.noteLocalQuestionContinuation(sessionId, continuationId)
        if (!resumptionInFlight.add(continuationId)) return
        var submission: InteractiveSubmissions.Entry? = null
        try {
            val callId = continuation.result.toolCallId
            val kind = when (continuation.result.name) {
                "ask_user" -> InteractiveSubmissionKind.ASK_USER
                "request_secret" -> InteractiveSubmissionKind.SECRET_INPUT
                "session_branch" -> InteractiveSubmissionKind.BRANCH_PLAN
                else -> null
            }
            val originAssistantId = continuation.result.parentMessageId
            if (callId != null && kind != null && originAssistantId != null) {
                submission = interactiveSubmissions.find(InteractiveSubmissions.Key(sessionId, originAssistantId, callId, kind))
            }
            val task = generationCoordinator.observe(sessionId).value
            if (task?.assistantMessageId == continuation.assistant.id && task.phase !in TERMINAL_GENERATION_PHASES) return
            if (task != null && task.phase !in FOREGROUND_STOPPING_PHASES &&
                task.assistantMessageId != originAssistantId) return
            while (true) {
                // 等待旧任务和资源退出时不持有发送准备锁或轮次准入锁。
                generationCoordinator.awaitSessionIdle(sessionId)
                val settled = sendPreparationMutex(sessionId).withLock {
                    tryStartQuestionResumption(sessionId, continuationId, submission)
                }
                if (settled) return
                kotlinx.coroutines.yield()
            }
        } catch (failure: Exception) {
            submission?.let(interactiveSubmissions::clear)
            throw failure
        } finally {
            resumptionInFlight.remove(continuationId)
        }
    }

    private suspend fun tryStartQuestionResumption(
        sessionId: String,
        assistantId: String,
        submission: InteractiveSubmissions.Entry?,
    ): Boolean = store.turnAdmission.withLock(sessionId) {
        if (questionResumptionAttempts[sessionId] == assistantId) return@withLock true
        if (generationCoordinator.isSessionBusy(sessionId)) return@withLock false
        val current = askUserLedger.resumption(sessionId)?.takeIf { it.assistant.id == assistantId }
        if (current == null) {
            submission?.let(interactiveSubmissions::clear)
            return@withLock true
        }
        submission?.diagnostic("old_task_idle")
        messageManager.mirrorPersistedMessage(sessionId, current.result)
        messageManager.mirrorPersistedMessage(sessionId, current.assistant)
        questionResumptionAttempts[sessionId] = assistantId
        val result = try {
            generateMessage(sessionId, current.user.content, isResumption = true,
                existingAssistantMsgId = assistantId, userMsgId = current.user.id,
                userContent = current.user.content, generationRequestId = assistantId)
        } catch (failure: Exception) {
            questionResumptionAttempts.remove(sessionId, assistantId)
            throw failure
        }
        val taskId = when (result) {
            is com.promenar.infinity.domain.generation.StartGenerationResult.Busy -> {
                questionResumptionAttempts.remove(sessionId, assistantId)
                return@withLock false
            }
            null, is com.promenar.infinity.domain.generation.StartGenerationResult.Rejected -> {
                questionResumptionAttempts.remove(sessionId, assistantId)
                error("续跑未被生成器接受")
            }
            is com.promenar.infinity.domain.generation.StartGenerationResult.Started -> result.taskId
            is com.promenar.infinity.domain.generation.StartGenerationResult.Queued -> result.taskId
            is com.promenar.infinity.domain.generation.StartGenerationResult.Existing -> result.snapshot.taskId
        }
        submission?.let { interactiveSubmissions.started(it, taskId) }
        true
    }

    @Suppress("UNUSED_PARAMETER")
    private suspend fun generateMessage(
        sessionId: String,
        interventionContent: String,
        isResumption: Boolean,
        existingAssistantMsgId: String? = null,
        userMsgId: String? = null,
        userContent: String? = null,
        backgroundAllowed: Boolean = currentBackgroundAllowed(),
        rollbackUserOnPreparationFailure: Boolean = false,
        clearDraftOnConnecting: Boolean = false,
        assistantMessageIdsToReplace: Set<String> = emptySet(),
        generationRequestId: String? = null,
    ): com.promenar.infinity.domain.generation.StartGenerationResult? {
        val session = store.getSession(sessionId) ?: return null
        val assistantMsgId = existingAssistantMsgId
            ?: session.messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
            ?: return null
        val effectiveUserContent = userContent
            ?: interventionContent.ifBlank { session.pendingIntervention }
            ?: session.messages.lastOrNull { it.role == MessageRole.USER }?.content
            ?: ""
        val request = com.promenar.infinity.domain.generation.GenerationRequest(
            sessionId = sessionId,
            assistantMessageId = assistantMsgId,
            userMessageId = userMsgId,
            userContent = effectiveUserContent,
            imageDataUrls = session.messages.lastOrNull { it.id == userMsgId }?.userImages.orEmpty(),
            runtimePolicy = if (backgroundAllowed) {
                com.promenar.infinity.domain.generation.GenerationRuntimePolicy.BACKGROUND_ALLOWED
            } else {
                com.promenar.infinity.domain.generation.GenerationRuntimePolicy.FOREGROUND_ONLY
            },
            rollbackUserOnPreparationFailure = rollbackUserOnPreparationFailure,
            messageIdsToReplace = assistantMessageIdsToReplace,
            requestId = generationRequestId ?: IdGenerator.message("generation"),
        )
        if (clearDraftOnConnecting && _currentSessionId.value == sessionId) {
            pendingDraftClearTaskId = DRAFT_PENDING_START
        }
        return generationCoordinator.start(request).also { result ->
            if (clearDraftOnConnecting) {
                val taskId = when (result) {
                    is com.promenar.infinity.domain.generation.StartGenerationResult.Started -> result.taskId
                    is com.promenar.infinity.domain.generation.StartGenerationResult.Queued -> result.taskId
                    is com.promenar.infinity.domain.generation.StartGenerationResult.Existing -> result.snapshot.taskId
                    else -> null
                }
                if (taskId != null) generationPresentationStore.submittedDraft(sessionId)?.copy(taskId = taskId)?.let { draft ->
                    if (_currentSessionId.value == sessionId) submittedDraft = draft
                    generationPresentationStore.retainSubmittedDraft(draft)
                }
                if (_currentSessionId.value == sessionId) {
                    if (pendingDraftClearTaskId == DRAFT_PENDING_START) pendingDraftClearTaskId = taskId
                    val presentation = generationPresentationStore.observe(sessionId).value
                    if (presentation?.taskId == pendingDraftClearTaskId && presentation?.promptAccepted == true) {
                        pendingDraftClearTaskId = null
                        consumeAcceptedDraft(sessionId)
                    } else if (presentation != null && presentation.taskId == pendingDraftClearTaskId &&
                        presentation.phase in DRAFT_SETTLING_PHASES
                    ) {
                        // 任务在 start 返回前就已在准备阶段结束，订阅方当时还无法匹配任务。
                        pendingDraftClearTaskId = null
                        if (submittedUserMessageRolledBack(sessionId)) restoreSubmittedDraft(sessionId)
                        else consumeAcceptedDraft(sessionId)
                    }
                }
            }
            when (result) {
            is com.promenar.infinity.domain.generation.StartGenerationResult.Started -> {
                if (backgroundAllowed) {
                    generationCoordinator.observe(sessionId).value
                        ?.takeIf { it.taskId == result.taskId }
                        ?.let(::trackForegroundGeneration)
                }
            }
            is com.promenar.infinity.domain.generation.StartGenerationResult.Queued -> {
                if (backgroundAllowed) {
                    generationCoordinator.observe(sessionId).value
                        ?.takeIf { it.taskId == result.taskId }
                        ?.let(::trackForegroundGeneration)
                }
            }
            is com.promenar.infinity.domain.generation.StartGenerationResult.Existing -> {
                if (backgroundAllowed) {
                    trackForegroundGeneration(result.snapshot)
                }
            }
            is com.promenar.infinity.domain.generation.StartGenerationResult.Busy -> {
                if (_currentSessionId.value == sessionId) _generationNotice.value = GenerationFailureNotice.from(
                    com.promenar.infinity.domain.generation.GenerationFailure.busy(),
                )
            }
            is com.promenar.infinity.domain.generation.StartGenerationResult.Rejected -> {
                if (_currentSessionId.value == sessionId) {
                    _generationNotice.value = GenerationFailureNotice.from(result.error.failure)
                    _generationStatus.value = GenerationStatus.ERROR
                }
            }
        }
        }
    }

    private fun trackForegroundGeneration(
        snapshot: com.promenar.infinity.domain.generation.GenerationTaskSnapshot,
    ) {
        val current = generationCoordinator.observe(snapshot.sessionId).value
        if (current?.taskId != snapshot.taskId || current.phase in FOREGROUND_STOPPING_PHASES) return
        val result = generationForegroundController.track(current)
        if (_currentSessionId.value != current.sessionId) return
        foregroundTrackedTaskId = current.taskId
        when (result) {
            com.promenar.infinity.background.generation.ForegroundStartResult.StartedWithNotifications -> {
                clearBackgroundWarningForTask(current.taskId)
            }
            com.promenar.infinity.background.generation.ForegroundStartResult.StartedWithoutNotifications -> {
                publishBackgroundWarning(current.taskId, BackgroundWarningKind.NOTIFICATIONS_UNAVAILABLE)
                mutableNotificationPermissionRequest.value =
                    NotificationPermissionRequest(current.taskId)
            }
            is com.promenar.infinity.background.generation.ForegroundStartResult.NotAllowed,
            is com.promenar.infinity.background.generation.ForegroundStartResult.PermissionDenied -> {
                publishBackgroundWarning(current.taskId, BackgroundWarningKind.FGS_UNAVAILABLE)
            }
        }
    }

    fun onNotificationPermissionResult(taskId: String, granted: Boolean) {
        val pending = pendingPermissionTurn
        if (pending != null && pending.token == taskId) {
            resumePendingPermissionTurn(taskId, granted)
            return
        }
        clearNotificationPermissionRequestForTask(taskId)
        if (granted) clearBackgroundWarningForTask(taskId)
    }

    fun clearBackgroundWarning(taskId: String) {
        clearBackgroundWarningForTask(taskId)
    }

    private fun publishBackgroundWarning(taskId: String, kind: BackgroundWarningKind) {
        _backgroundWarning.value = BackgroundGenerationWarning(
            taskId = taskId,
            kind = kind,
            message = stringResourceResolver(
                when (kind) {
                    BackgroundWarningKind.FGS_UNAVAILABLE -> Res.string.generation_background_unavailable
                    BackgroundWarningKind.NOTIFICATIONS_UNAVAILABLE ->
                        Res.string.generation_notifications_unavailable
                },
            ),
        )
    }

    private fun clearBackgroundWarningForTask(taskId: String) {
        if (_backgroundWarning.value?.taskId == taskId) _backgroundWarning.value = null
    }

    private fun clearNotificationPermissionRequestForTask(taskId: String) {
        if (mutableNotificationPermissionRequest.value?.taskId == taskId) {
            mutableNotificationPermissionRequest.value = null
        }
    }

    fun loadSession(sessionId: String) {
        val requestVersion = ++sessionLoadVersion
        sessionLoadJob?.cancel()
        host.onSelectSessionInteraction(sessionId)
        viewModelScope.launch(Dispatchers.IO) { host.onCheckSessionRunMode(sessionId) }
        // 折叠屏展开或旋转会让界面重建并重新载入同一会话：会话 id 不变时各收集器不会重启，
        // 输入、生成状态、提示与撤销都仍是最新的，不能清空后等待下一次事件再补回。
        val reattaching = _currentSessionId.value == sessionId
        val abandonedPermissionSession = pendingPermissionTurn?.sessionId?.takeIf { it != sessionId }
        val liveInput = _inputText.value.takeIf { reattaching }
        if (!reattaching) {
            saveCurrentDraft()
            _inputText.value = ""
            _draftDocuments.value = emptyList()
            _draftQuotes.value = emptyList()
            _restoredDraftImages.value = null
            composerImages = emptyList()
            resetSessionTransientState()
        }
        val existing = store.getHydratedSession(sessionId)
        if (existing != null) {
            _isLoading.value = false
            if (existing.workspaceRootUuid.isNullOrBlank()) {
                viewModelScope.launch { ensureSessionWorkspace(sessionId) }
            }
            _inputText.value = liveInput ?: generationPresentationStore.composerText(sessionId) ?: existing.draft.orEmpty()
            if (!reattaching) restoreComposerAttachments(sessionId)
            selectSessionId(sessionId)
            abandonedPermissionSession?.let(generationPresentationStore::markSubmittedDraftRecoverable)
            viewModelScope.launch { messageManager.reconcileTurnMemory(sessionId) }
            // 同步当前会话的 ragOptions 到缓存
            existing.ragOptions?.let { _currentRagOptions.value = it }
            // P0 持久化修复: 恢复历史检索指示器
            val lastMsg = existing.messages.lastOrNull { it.role == MessageRole.ASSISTANT && !it.ragReferences.isNullOrEmpty() }
            if (!reattaching && lastMsg?.ragReferences.isNullOrEmpty() == false) {
                _ragPhases.update {
                    listOf(
                        RagPhase("retrieved", "已检索", PhaseStatus.DONE, 100,
                            "${lastMsg!!.ragReferences!!.size} 个来源")
                    )
                }
            }
            viewModelScope.launch { restoreFailedComposerDraft(sessionId) }
            autoStartBranchIfPending(sessionId)
            return
        }
        val existingPartial = store.partialHydration(sessionId)
        val partialSession = if (existingPartial != null) store.getSession(sessionId) else null
        if (existingPartial != null && partialSession != null) {
            _isLoading.value = false
            _inputText.value = liveInput ?: generationPresentationStore.composerText(sessionId) ?: partialSession.draft.orEmpty()
            if (!reattaching) restoreComposerAttachments(sessionId)
            selectSessionId(sessionId)
            abandonedPermissionSession?.let(generationPresentationStore::markSubmittedDraftRecoverable)
            partialSession.ragOptions?.let { _currentRagOptions.value = it }
            if (!reattaching) restoreHistoricalRagProjection(sessionId)
            viewModelScope.launch { restoreFailedComposerDraft(sessionId) }
            autoStartBranchIfPending(sessionId)
            if (stage2HydrationJobs[sessionId]?.isActive != true && !existingPartial.fullLoad.isCompleted) {
                launchStage2FullHydration(sessionId, existingPartial.fullLoad)
            }
            return
        }

        sessionLoadJob = viewModelScope.launch {
            _isLoading.update { true }
            try {
                val windowedLoader = windowedSessionLoader
                val loadToken = if (windowedLoader != null && store.partialHydration(sessionId) == null) {
                    store.beginLoadToken(sessionId)
                } else null
                val windowedResult = try {
                    if (loadToken != null) {
                        windowedLoader!!.invoke(sessionId, DEFAULT_HISTORY_WINDOW_SIZE)
                    } else null
                } catch (failure: Throwable) {
                    if (loadToken != null) store.endLoadToken(sessionId, loadToken)
                    throw failure
                }
                if (windowedResult != null && loadToken != null) {
                    try {
                        val (windowedSession, totalCount) = windowedResult
                        // Stage 1：在 Default 池并行预热底部 4-6 条可见助手消息的 Markdown 解析缓存，消除首屏布局抖动。
                        withContext(Dispatchers.Default) {
                            prewarmVisibleMarkdownCaches(windowedSession.messages)
                        }
                        if (requestVersion != sessionLoadVersion) return@launch
                        val needsStage2 = totalCount > windowedSession.messages.size
                        if (needsStage2) {
                            val fullLoad = CompletableDeferred<Unit>()
                            val enteredPartial = store.applyPartialHydration(
                                windowedSession = windowedSession,
                                knownTotalCount = totalCount,
                                fullLoad = fullLoad,
                                loadToken = loadToken,
                            )
                            // 一旦登记部分水合，立即启动 Stage 2 后台全量加载，避免中途切走导致 fullLoad 无人完成。
                            if (enteredPartial) {
                                launchStage2FullHydration(sessionId, fullLoad)
                            }
                            val loaded = store.getSession(sessionId) ?: return@launch
                            if (loaded.ragOptions == null) {
                                val defaultOptions = getDefaultRagOptions(loaded.agentId)
                                sessionManager.updateSession(sessionId, mapOf("ragOptions" to defaultOptions))
                            }
                            if (loaded.workspaceRootUuid.isNullOrBlank()) ensureSessionWorkspace(sessionId)
                            if (requestVersion != sessionLoadVersion) return@launch
                            val current = store.getSession(sessionId) ?: return@launch
                            _inputText.value = liveInput ?: generationPresentationStore.composerText(sessionId) ?: current.draft.orEmpty()
                            if (!reattaching) restoreComposerAttachments(sessionId)
                            selectSessionId(sessionId)
                            autoStartBranchIfPending(sessionId)
                            current.ragOptions?.let { _currentRagOptions.value = it }
                            restoreHistoricalRagProjection(sessionId)
                            restoreFailedComposerDraft(sessionId)
                            _isLoading.value = false
                            return@launch
                        } else {
                            val hydrated = store.completeFullHydration(
                                id = sessionId,
                                fullSession = windowedSession,
                                loadToken = loadToken,
                            ) ?: return@launch
                            if (hydrated.ragOptions == null) {
                                val defaultOptions = getDefaultRagOptions(hydrated.agentId)
                                sessionManager.updateSession(sessionId, mapOf("ragOptions" to defaultOptions))
                            }
                            if (hydrated.workspaceRootUuid.isNullOrBlank()) ensureSessionWorkspace(sessionId)
                            if (requestVersion != sessionLoadVersion) return@launch
                            val latest = store.getHydratedSession(sessionId) ?: return@launch
                            _inputText.value = liveInput ?: generationPresentationStore.composerText(sessionId) ?: latest.draft.orEmpty()
                            if (!reattaching) restoreComposerAttachments(sessionId)
                            selectSessionId(sessionId)
                            autoStartBranchIfPending(sessionId)
                            latest.ragOptions?.let { _currentRagOptions.value = it }
                            restoreHistoricalRagProjection(sessionId)
                            messageManager.reconcileTurnMemory(sessionId)
                            restoreFailedComposerDraft(sessionId)
                            return@launch
                        }
                    } finally {
                        store.endLoadToken(sessionId, loadToken)
                    }
                } else if (loadToken != null) {
                    store.endLoadToken(sessionId, loadToken)
                }
                val session = store.getOrLoadSession(sessionId) { sessionRepository.getById(sessionId) }
                if (session != null) {
                    if (session.ragOptions == null) {
                        val defaultOptions = getDefaultRagOptions(session.agentId)
                        sessionManager.updateSession(sessionId, mapOf("ragOptions" to defaultOptions))
                    }
                    if (session.workspaceRootUuid.isNullOrBlank()) ensureSessionWorkspace(sessionId)
                    if (requestVersion != sessionLoadVersion) return@launch
                    val hydrated = store.getHydratedSession(sessionId) ?: return@launch
                    _inputText.value = liveInput ?: generationPresentationStore.composerText(sessionId) ?: hydrated.draft.orEmpty()
                    if (!reattaching) restoreComposerAttachments(sessionId)
                    selectSessionId(sessionId)
                    autoStartBranchIfPending(sessionId)
                    // 同步当前会话的 ragOptions 到缓存
                    hydrated.ragOptions?.let { _currentRagOptions.value = it }
                    restoreHistoricalRagProjection(sessionId)
                    messageManager.reconcileTurnMemory(sessionId)
                    restoreFailedComposerDraft(sessionId)
                } else if (requestVersion == sessionLoadVersion) {
                    _error.value = "会话不存在"
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                InfinityLogger.logError("加载会话失败", failure)
                if (requestVersion == sessionLoadVersion) _error.value = "加载会话失败"
            } finally {
                abandonedPermissionSession?.let(generationPresentationStore::markSubmittedDraftRecoverable)
                if (requestVersion == sessionLoadVersion) _isLoading.value = false
            }
        }
    }

    /** Stage 2：后台全量加载并与 Stage 1 后的本地增量按消息 ID 安全合并。 */
    private fun launchStage2FullHydration(sessionId: String, fullLoad: CompletableDeferred<Unit>) {
        stage2HydrationJobs.remove(sessionId)?.cancel()
        lateinit var job: Job
        job = viewModelScope.launch(Dispatchers.IO) {
            try {
                val full = sessionRepository.getById(sessionId)
                if (full != null) {
                    store.completeFullHydration(sessionId, full, fullLoad)
                    if (_currentSessionId.value == sessionId) {
                        messageManager.reconcileTurnMemory(sessionId)
                        store.getHydratedSession(sessionId)?.let { updateTokenIndicator(it, _isGenerating.value) }
                    }
                } else {
                    store.abortPartialHydration(sessionId, fullLoad)
                }
            } catch (cancelled: CancellationException) {
                store.abortPartialHydration(sessionId, fullLoad, cancelled)
                throw cancelled
            } catch (failure: Exception) {
                InfinityLogger.logError("后台全量水合会话失败", failure)
                store.abortPartialHydration(sessionId, fullLoad, failure)
            } finally {
                stage2HydrationJobs.remove(sessionId, job)
            }
        }
        stage2HydrationJobs[sessionId] = job
    }

    private suspend fun prewarmVisibleMarkdownCaches(messages: List<Message>) {
        val candidates = messages.asReversed().asSequence()
            .filter { it.role == MessageRole.ASSISTANT && it.content.isNotBlank() }
            .take(6)
            .toList()
        if (candidates.isEmpty()) return
        coroutineScope {
            candidates.map { msg ->
                async(Dispatchers.Default) {
                    val text = msg.content
                    if (text.length > com.promenar.infinity.ui.common.PreparedReadingContentCache.DEFAULT_MAX_ENTRY_CHARS) {
                        return@async
                    }
                    runCatching {
                        val preparedEntry = com.promenar.infinity.ui.common.PreparedReadingContentCache.shared
                            .getOrPrepare(text, isStreaming = false, isMessageReading = true)
                        for (positioned in preparedEntry.segments) {
                            val segment = positioned.segment as? com.promenar.infinity.ui.common.ContentSegment.Markdown ?: continue
                            val segmentText = segment.content
                            if (segmentText.isBlank() ||
                                segmentText.length > com.promenar.infinity.ui.common.ParsedMarkdownStateCache.DEFAULT_MAX_ENTRY_CHARS
                            ) continue
                            if (com.promenar.infinity.ui.common.ParsedMarkdownStateCache.shared.get(segmentText) == null) {
                                val parsed = com.mikepenz.markdown.model.parseMarkdown(content = segmentText)
                                if (parsed is com.mikepenz.markdown.model.State.Success && parsed.content == segmentText) {
                                    com.promenar.infinity.ui.common.ParsedMarkdownStateCache.shared.put(segmentText, parsed)
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private fun resetSessionTransientState() {
        submittedDraft = null
        _replacingMessageIds.value = emptySet()
        _deletionUndo.value = null
        _streamingOverlay.value = ChatStreamingOverlay()
        _streamingTargetMessageId.value = null
        _postProcessTasks.value = emptyList()
        _generationRetry.value = null
        _ragPhases.value = emptyList()
        _error.value = null
        _generationNotice.value = null
        _generationFailureSurface.value = null
        _backgroundServiceStoppedError.value = null
        _backgroundWarning.value = null
        foregroundTrackedTaskId = null
        pendingPermissionTurn?.sessionId?.let { id -> panelSubmissions[id]?.let { settlePanelSubmission(id, it) } }
        pendingPermissionTurn = null
        pendingDraftClearTaskId = null
        mutableNotificationPermissionRequest.value = null
        _providerResolutionFailure.value = null
        _generationStatus.value = GenerationStatus.IDLE
        _isGenerating.value = false
        _isApprovalExecuting.value = false
    }

    private fun restoreHistoricalRagProjection(sessionId: String) {
        val lastMessage = store.getSession(sessionId)?.messages
            ?.lastOrNull { it.role == MessageRole.ASSISTANT && !it.ragReferences.isNullOrEmpty() }
            ?: return
        _ragPhases.value = listOf(
            RagPhase(
                "retrieved",
                "已检索",
                PhaseStatus.DONE,
                100,
                "${lastMessage.ragReferences!!.size} 个来源",
            ),
        )
    }

    fun createNewSession(agentId: String) {
        viewModelScope.launch {
            val sessionId = insertNewSession(agentId)
            selectSessionId(sessionId)
            host.onSelectSessionInteraction(sessionId)
        }
    }

    /** 斜杠命令 /new：以当前会话的助手新建会话并返回其 ID；当前没有会话或写入失败时返回 null。 */
    suspend fun createSessionForCurrentAgent(): String? {
        val agentId = _currentSessionId.value?.let(store::getSession)?.agentId ?: return null
        return try {
            insertNewSession(agentId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("ChatViewModel.createSessionForCurrentAgent", failure)
            null
        }
    }

    private suspend fun insertNewSession(agentId: String): String {
        val sessionId = IdGenerator.session()
        val agent = agentRepository.getById(agentId)
        val globalRagConfig = com.promenar.infinity.domain.usecase.RagConfigPersistence(
            host.ragSettingsStore(),
        ).loadFullConfig()
        val session = com.promenar.infinity.domain.usecase.newSessionDefaults(
            sessionId, agentId, agent, resolveDefaultModelId(), globalRagConfig, System.currentTimeMillis(),
        )
        sessionManager.addSession(session)
        ensureSessionWorkspace(sessionId)
        return sessionId
    }

    private suspend fun ensureSessionWorkspace(sessionId: String) {
        val (rootUuid, rootPath) = resolveSessionWorkspace(sessionId) ?: return
        sessionManager.updateSession(
            sessionId,
            mapOf("workspaceRootUuid" to rootUuid, "workspacePath" to rootPath),
        )
    }

    /** 身份失败只阻断文件访问；已持久化的会话仍可打开并对话，取消继续向上传播。 */
    private suspend fun resolveSessionWorkspace(sessionId: String): Pair<String, String>? = try {
        sessionWorkspaceRoot(sessionId).also { workspaceErrors.update { errors -> errors - sessionId } }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        InfinityLogger.logError("ChatViewModel.resolveSessionWorkspace", failure)
        val message = stringResourceResolver(Res.string.legacy_root_marker_workspace_unavailable)
        workspaceErrors.update { it + (sessionId to message) }
        null
    }

    private fun resolveDefaultModelId(): String? {
        return runCatching {
            val providerManager = host.providerManager() ?: return@runCatching null
            providerManager.summaryModelId.value.takeIf { it.isNotBlank() }
                ?: providerManager.getMainConfiguredModelId()
        }.getOrNull()
    }

    fun stopGeneration() {
        _currentSessionId.value?.let { id ->
            stopAndSendSessions.remove(id)
            queuePauseOverrides[id] = QueuePauseReason.STOPPED
            viewModelScope.launch { composerQueueStore.pause(id, QueuePauseReason.STOPPED) }
        }
        cancelCurrentSessionGeneration()
        val sessionId = _currentSessionId.value
        if (sessionId != null) {
            viewModelScope.launch {
                sendPreparationMutex(sessionId).withLock {
                    terminateSessionWork(sessionId)
                }
            }
        }
    }

    private fun cancelPendingPreparation(sessionId: String) {
        queueDispatchJobs[sessionId]?.cancel()
        generationJobs.remove(sessionId)?.cancel()
        approvalJobs.remove(sessionId)?.cancel()
        if (approvalExecutingSessions.remove(sessionId) && _currentSessionId.value == sessionId) {
            _isApprovalExecuting.value = false
        }
        if (pendingPermissionTurn?.sessionId == sessionId) {
            val pendingSession = pendingPermissionTurn?.sessionId
            pendingPermissionTurn = null
            pendingSession?.let { id -> panelSubmissions[id]?.let { settlePanelSubmission(id, it) } }
            if (pendingSession != null) {
                queueAction { restoreSubmittedDraft(pendingSession, queueReason = QueuePauseReason.INTERRUPTED) }
            }
            mutableNotificationPermissionRequest.value = null
            _isGenerating.value = false
            _generationStatus.value = GenerationStatus.IDLE
        }
    }

    private fun cancelCurrentSessionGeneration() {
        val sessionId = _currentSessionId.value ?: return
        cancelPendingPreparation(sessionId)
        generationCoordinator.observe(sessionId).value?.taskId?.let { taskId ->
            generationCoordinator.cancel(
                taskId,
                com.promenar.infinity.domain.generation.CancellationReason.USER,
            )
        }
    }

    fun retryLastMessage() {
        val sessionId = _currentSessionId.value ?: return
        val lastUserMsg = store.getSession(sessionId)?.messages?.lastOrNull {
            it.role == MessageRole.USER && it.isConversationMessage()
        } ?: return
        regenerateMessage(lastUserMsg.id)
    }

    fun approveRequest(expectedRequest: ApprovalRequest, intervention: String? = null) {
        val sessionId = _currentSessionId.value ?: return
        submitApproval(sessionId, expectedRequest, approved = true, intervention = intervention)
    }

    /**
     * 批准当前批次中剩余的全部调用：按队列逐个精确批准，最后一个决定后由审批管理器统一继续生成。
     * 新一轮生成产生的审批（属于其它助手消息）不在本次批准范围内。
     */
    fun approveAllRequests(expectedRequest: ApprovalRequest) {
        submitBatchApproval(expectedRequest, timed = false)
    }

    fun approveWithTimedGrant(request: ApprovalRequest) {
        if (request.calls.firstOrNull()?.grantCategory == null) return
        submitBatchApproval(request, timed = true)
    }

    private fun submitBatchApproval(expectedRequest: ApprovalRequest, timed: Boolean) {
        val sessionId = _currentSessionId.value ?: return
        val approvalLock = approvalSubmissionMutex(sessionId)
        if (!approvalLock.tryLock()) return
        _isApprovalSubmitting.value = true
        approvalExecutingSessions.add(sessionId)
        _isApprovalExecuting.value = true
        val expectedTaskId = generationCoordinator.observe(sessionId).value?.taskId
        approvalJobs[sessionId] = viewModelScope.launch {
            try {
                if (timed) approvalManager.approveWithTimedGrant(sessionId, expectedRequest)
                else approvalManager.approveAll(sessionId, expectedRequest)
            } finally {
                try {
                    sendPreparationMutex(sessionId).withLock {
                        settleApprovalSshOwner(sessionId, expectedTaskId)
                    }
                } finally {
                    approvalExecutingSessions.remove(sessionId)
                    if (_currentSessionId.value == sessionId) {
                        _isApprovalSubmitting.value = false
                        _isApprovalExecuting.value = false
                    }
                    approvalLock.unlock()
                }
            }
        }
    }

    fun rejectRequest(expectedRequest: ApprovalRequest) {
        val sessionId = _currentSessionId.value ?: return
        submitApproval(sessionId, expectedRequest, approved = false, intervention = null)
    }

    private fun submitApproval(
        sessionId: String,
        expectedRequest: ApprovalRequest,
        approved: Boolean,
        intervention: String?,
    ) {
        val approvalLock = approvalSubmissionMutex(sessionId)
        if (!approvalLock.tryLock()) return
        _isApprovalSubmitting.value = true
        if (approved) {
            approvalExecutingSessions.add(sessionId)
            _isApprovalExecuting.value = true
        }
        val expectedTaskId = generationCoordinator.observe(sessionId).value?.taskId
        approvalJobs[sessionId] = viewModelScope.launch {
            try {
                approvalManager.resumeGeneration(
                    sessionId,
                    expectedRequest = expectedRequest,
                    approved = approved,
                    intervention = intervention,
                )
            } finally {
                try {
                    sendPreparationMutex(sessionId).withLock {
                        settleApprovalSshOwner(sessionId, expectedTaskId)
                    }
                } finally {
                    if (approved) approvalExecutingSessions.remove(sessionId)
                    if (_currentSessionId.value == sessionId) {
                        _isApprovalSubmitting.value = false
                        if (approved) _isApprovalExecuting.value = false
                    }
                    approvalLock.unlock()
                }
            }
        }
    }

    fun updateExecutionMode(mode: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            sessionManager.updateSessionExecutionMode(sessionId, mode)
        }
    }

    fun clearError() {
        _generationNotice.value = null
        _generationFailureSurface.value = null
        if (_backgroundServiceStoppedError.value != null) {
            _backgroundServiceStoppedError.value = null
            return
        }
        _currentSessionId.value?.let { sessionId ->
            workspaceErrors.update { it - sessionId }
            generationCoordinator.observe(sessionId).value
                ?.takeIf {
                    it.phase == com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED
                }
                ?.let { generationCoordinator.acknowledgeTerminal(it.taskId) }
        }
        _error.update { null }
        _providerResolutionFailure.value = null
        if (
            _generationStatus.value == GenerationStatus.ERROR &&
            _currentSessionId.value?.let { generationCoordinator.observe(it).value } == null
        ) {
            _generationStatus.value = GenerationStatus.IDLE
        }
    }

    fun regenerateLastMessage() {
        retryLastMessage()
    }

    private val _currentRagOptions = MutableStateFlow(com.promenar.infinity.data.model.RagOptions())
    val currentRagOptions: StateFlow<com.promenar.infinity.data.model.RagOptions> = _currentRagOptions

    fun updateRagOptions(options: com.promenar.infinity.data.model.RagOptions) {
        val sessionId = _currentSessionId.value ?: return
        _currentRagOptions.value = options  // 立即缓存，绕过 store 异步延迟
        InfinityLogger.log("[ChatViewModel] updateRagOptions: enableMemory=${options.enableMemory}, enableDocs=${options.enableDocs}, scope=${options.memoryScope}/${options.graphScope}/${options.documentScope}, enableRerank=${options.enableRerank}, enableKG=${options.enableKnowledgeGraph}")
        viewModelScope.launch {
            sessionManager.updateSession(sessionId, mapOf("ragOptions" to options))
        }
    }

    fun compactNow() {
        val sessionId = _currentSessionId.value ?: return
        if (_compressionState.value.isCompressing) return
        viewModelScope.launch {
            try {
                contextCompactionService.compactNow(sessionId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: com.promenar.infinity.data.generation.ContextCompactionBusyException) {
                if (_currentSessionId.value == sessionId) _compressionState.value = CompressionState(
                    detail = stringResourceResolver(Res.string.chat_context_compress_unavailable_generating),
                    failureReason = ContextCompactionFailureReason.GENERATION_ACTIVE,
                )
            } catch (_: Exception) {
                val reason = contextCompactionService.observe(sessionId).value.failureReason
                    ?: ContextCompactionFailureReason.UNKNOWN
                if (_currentSessionId.value == sessionId) _compressionState.value = CompressionState(
                    detail = stringResourceResolver(compactionFailureReasonRes(reason)),
                    failureReason = reason,
                )
            }
        }
    }

    private fun projectCompressionProgress(
        sessionId: String,
        progress: com.promenar.infinity.data.generation.ContextCompactionProgress,
    ): CompressionState {
        if (progress.isRunning) {
            return CompressionState(
                isCompressing = true,
                detail = stringResourceResolver(Res.string.chat_context_compacting),
                startedAtMs = progress.startedAtMs,
            )
        }
        if (progress.failed) {
            val reason = progress.failureReason ?: ContextCompactionFailureReason.UNKNOWN
            return CompressionState(
                detail = stringResourceResolver(compactionFailureReasonRes(reason)),
                failureReason = reason,
            )
        }
        val result = progress.result ?: return CompressionState()
        val session = store.getSession(sessionId)
        val keep = com.promenar.infinity.domain.usecase.resolveKeepRecentTurns(
            session?.inferenceParams?.keepRecentTurns, session?.inferenceParams?.activeContextWindow,
        )
        return if (result.newlyFoldedToolResults == 0 && result.summarizedTurns == 0) {
            CompressionState(
                progress = 1f,
                detail = String.format(
                    java.util.Locale.getDefault(),
                    stringResourceResolver(Res.string.chat_context_nothing_to_compress),
                    keep,
                ),
                isNoOp = true,
            )
        } else CompressionState(
            progress = 1f,
            result = String.format(
                java.util.Locale.getDefault(),
                stringResourceResolver(Res.string.chat_context_compacted_delta),
                formatCompactTokenCount(result.beforeTokens),
                formatCompactTokenCount(result.afterTokens),
            ),
            failureReason = progress.failureReason,
            anchoredNoticeId = result.noticeMessageId,
        )
    }

    private fun compactionFailureReasonRes(reason: ContextCompactionFailureReason): StringResource = when (reason) {
        ContextCompactionFailureReason.GENERATION_ACTIVE -> Res.string.chat_context_compress_unavailable_generating
        ContextCompactionFailureReason.OUTPUT_LIMIT -> Res.string.chat_context_compaction_reason_output_limit
        ContextCompactionFailureReason.CONTEXT_LIMIT -> Res.string.chat_context_compaction_reason_context_limit
        ContextCompactionFailureReason.TIMEOUT -> Res.string.chat_context_compaction_reason_timeout
        ContextCompactionFailureReason.NETWORK -> Res.string.chat_context_compaction_reason_network
        ContextCompactionFailureReason.RATE_LIMITED -> Res.string.chat_context_compaction_reason_rate_limited
        ContextCompactionFailureReason.AUTH -> Res.string.chat_context_compaction_reason_auth
        ContextCompactionFailureReason.ROUTE_UNAVAILABLE -> Res.string.chat_context_compaction_reason_route_unavailable
        ContextCompactionFailureReason.BUDGET_EXHAUSTED -> Res.string.chat_context_compaction_reason_budget_exhausted
        ContextCompactionFailureReason.EMPTY_OUTPUT -> Res.string.chat_context_compaction_reason_empty_output
        ContextCompactionFailureReason.PROVIDER_ERROR -> Res.string.chat_context_compaction_reason_provider_error
        ContextCompactionFailureReason.UNKNOWN -> Res.string.chat_context_compaction_reason_unknown
    }

    private fun formatCompactTokenCount(tokens: Int): String = when {
        tokens >= 1_000_000 -> String.format(java.util.Locale.ROOT, "%.1fM", tokens / 1_000_000.0)
        tokens >= 1_000 -> String.format(java.util.Locale.ROOT, "%.1fk", tokens / 1_000.0)
        else -> tokens.toString()
    }

    fun dismissCompressionResult() {
        _currentSessionId.value?.let(contextCompactionService::dismiss)
        _compressionState.value = CompressionState()
    }

    fun toggleTool(toolName: String, enabled: Boolean) {
        val sessionId = _currentSessionId.value ?: return
        val session = store.getSession(sessionId) ?: return
        val options = session.options ?: SessionOptions()
        val nextOptions = when (toolName) {
            "timeInjection" -> options.copy(enableTimeInjection = enabled)
            "toolsEnabled" -> options.copy(toolsEnabled = enabled)
            "keepWebSearchWhenToolsOff" -> options.copy(keepWebSearchWhenToolsOff = enabled)
            "enableGeminiSearch" -> options.copy(enableGeminiSearch = enabled)
            "webSearch" -> options.copy(webSearch = enabled)
            else -> options
        }
        viewModelScope.launch {
            sessionManager.updateSessionOptions(sessionId, nextOptions)
        }
    }

    fun toggleSessionMcpServer(serverId: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch { sessionManager.toggleMcpServer(sessionId, serverId) }
    }

    fun updateFontSize(size: Int) {
        fontSizePersistenceJob?.cancel()
        val sessionId = _currentSessionId.value ?: return
        val session = store.getSession(sessionId) ?: return
        val options = session.options ?: SessionOptions()
        viewModelScope.launch {
            sessionManager.updateSessionOptions(sessionId, options.copy(fontSize = size))
        }
    }

    fun updateFontSizeLocally(size: Int) {
        val sessionId = _currentSessionId.value ?: return
        store.updateSession(sessionId) { s ->
            val options = s.options ?: SessionOptions()
            s.copy(options = options.copy(fontSize = size))
        }
        fontSizePersistenceJob?.cancel()
        fontSizePersistenceJob = viewModelScope.launch {
            delay(FONT_SIZE_PERSISTENCE_DEBOUNCE_MS)
            val latest = store.getSession(sessionId)?.options ?: SessionOptions()
            sessionManager.updateSessionOptions(sessionId, latest.copy(fontSize = size))
        }
    }

    fun updateSessionTitle(title: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            sessionManager.updateSessionTitle(sessionId, title)
        }
    }

    /** 当前会话智能体预设的推理参数，供设置面板显示会话未覆盖项的实际取值。 */
    /** 当前会话所属助手的记忆权限，用于会话设置显示可选档位与上限。 */
    suspend fun agentMemoryPolicy(): com.promenar.infinity.data.agent.AgentMemoryPolicy {
        val agentId = _currentSessionId.value?.let(store::getSession)?.agentId
        return configResolver.resolve(agentId?.let { agentRepository.getById(it) }).memoryPolicy
    }

    /** 当前会话在三档对话范围下各可检索多少会话与助手，供会话设置说明范围。 */
    suspend fun conversationReachStats(): Map<ConversationScope, ConversationReachStats> {
        val sessionId = _currentSessionId.value ?: return emptyMap()
        val resolver = RetrievalScopeResolver(host.database())
        return ConversationScope.entries.associateWith { scope ->
            resolver.stats(resolver.resolve(sessionId, RagOptions(memoryScope = scope)).memory)
        }
    }

    /** 会话设置“知识图谱”一节的绑定状态；没有当前会话时为 null。 */
    suspend fun sessionGraphBinding(): com.promenar.infinity.data.rag.SessionGraphBindingData? {
        val sessionId = _currentSessionId.value ?: return null
        return com.promenar.infinity.data.rag.loadSessionGraphBinding(
            host.database(), sessionId, _currentRagOptions.value,
        )
    }

    /** 改绑图谱或切换只读/读写；collectionId 为 null 表示本会话图谱。经 updateRagOptions 保持内存缓存一致。 */
    fun updateGraphBinding(collectionId: String?, readOnly: Boolean) {
        val sessionId = _currentSessionId.value ?: return
        val own = com.promenar.infinity.data.rag.KgCollectionRepository.sessionCollectionId(sessionId)
        val mode = if (readOnly) com.promenar.infinity.data.model.GraphBindingMode.READ_ONLY
            else com.promenar.infinity.data.model.GraphBindingMode.READ_WRITE
        updateRagOptions(_currentRagOptions.value.copy(
            graphBinding = com.promenar.infinity.data.model.GraphBinding(collectionId?.takeIf { it != own }, mode),
        ))
    }

    /** 撤回本会话写入指定图谱的证据，返回撤回的证据数。 */
    suspend fun retractSessionGraph(collectionId: String): Int {
        val sessionId = _currentSessionId.value ?: return 0
        return withContext(Dispatchers.IO) {
            com.promenar.infinity.data.rag.KgCollectionRepository(host.database())
                .revokeSessionEvidence(sessionId, collectionId)
        }
    }

    private val sessionGraphPort by lazy { host.sessionGraphPort() }

    /** 当前会话每轮的图谱抽取状态，键为该轮最后一条助手消息。只在界面订阅时读取数据库。 */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val turnGraphStates: StateFlow<Map<String, com.promenar.infinity.data.rag.TurnGraphState>> = _currentSessionId
        .flatMapLatest { sessionId ->
            if (sessionId == null) flowOf(emptyMap()) else sessionGraphPort.observeTurns(sessionId)
        }
        .catch { error ->
            InfinityLogger.logError("[ChatViewModel] 读取会话图谱状态失败", error)
            emit(emptyMap())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** 会话设置中的后台抽取队列；开关关闭时为 null。 */
    val sessionGraphQueue: StateFlow<com.promenar.infinity.data.rag.SessionGraphQueueStatus?> =
        flow { emitAll(sessionGraphPort.observeQueue()) }
            .catch { error ->
                InfinityLogger.logError("[ChatViewModel] 读取会话图谱队列失败", error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun loadTurnGraph(assistantMessageId: String): com.promenar.infinity.data.rag.TurnGraphDetails =
        sessionGraphPort.turnDetails(assistantMessageId)

    /** 按当前正文重新排入这一轮的图谱抽取。 */
    fun retryTurnGraph(assistantMessageId: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            try {
                sessionGraphPort.retry(sessionId, assistantMessageId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("[ChatViewModel] 重新排入会话图谱抽取失败", error)
            }
        }
    }

    suspend fun loadTurnMemory(assistantMessageId: String): TurnMemoryDetails {
        val sessionId = _currentSessionId.value ?: return TurnMemoryDetails(emptyList(), true)
        val chunks = withContext(Dispatchers.IO) {
            host.database().vectorDao()
                .getMemoryByAssistantMessage(sessionId, assistantMessageId)
                .sortedWith(compareBy({ it.createdAt }, { memoryChunkIndex(it.metadata) }))
                .map { it.content }
        }
        return TurnMemoryDetails(chunks, agentMemoryPolicy().shareWithOtherAgents)
    }

    /** 只从记忆中移除这一轮，消息保留；之后可在面板中重新记入。 */
    fun removeTurnMemory(assistantMessageId: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            try {
                host.removeTurnMemory(sessionId, assistantMessageId)
                messageManager.setTurnMemoryState(sessionId, assistantMessageId,
                    TurnMemoryState(TurnMemoryState.Status.REMOVED, updatedAt = System.currentTimeMillis()))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("[ChatViewModel] 移除本轮记忆失败", error)
                _error.value = stringResourceResolver(Res.string.turn_memory_remove_failed)
            }
        }
    }

    /** 按当前正文重新写入这一轮的记忆，用于写入失败后重试或移除后重新记入。 */
    fun rewriteTurnMemory(assistantMessageId: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val previous = store.getSession(sessionId)?.messages?.firstOrNull { it.id == assistantMessageId }?.turnMemory
            messageManager.writeTurnMemory(sessionId, assistantMessageId, previous) {
                check(host.canEmbedMemory()) { "未配置嵌入模型" }
                val written = host.rewriteTurnMemory(sessionId, assistantMessageId)
                TurnMemoryState(
                    status = if (written > 0) TurnMemoryState.Status.STORED else TurnMemoryState.Status.FAILED,
                    chunkCount = written,
                    updatedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    suspend fun agentInferenceDefaults(): InferenceParams {
        val agentId = _currentSessionId.value?.let(store::getSession)?.agentId
        val agent = agentId?.let { agentRepository.getById(it) }
        return configResolver.resolve(agent).inferenceDefaults
    }

    fun updateInferenceParams(params: InferenceParams) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            sessionManager.updateSessionInferenceParams(sessionId, params)
        }
    }

    /** 当前会话所属助手保存的推理强度（原始取值），输入区胶囊在会话未设置时沿用。 */
    val agentReasoningEffort: StateFlow<String?> = activeAgent
        .map { it?.reasoningEffort }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val parameterSchemeRepository by lazy { host.parameterSchemeRepository() }

    /** 当前模型的已存方案；读取失败时视为没有方案。 */
    fun parameterSchemes(modelKey: String): kotlinx.coroutines.flow.Flow<List<com.promenar.infinity.data.model.params.ParameterScheme>> =
        flow { emitAll(parameterSchemeRepository.observeForModel(modelKey)) }
            .catch { error ->
                InfinityLogger.logError("[ChatViewModel] 读取参数方案失败", error)
                emit(emptyList())
            }

    private fun editSessionParams(transform: suspend (InferenceParams, InferenceParams) -> InferenceParams?) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val session = store.getSession(sessionId) ?: return@launch
            val next = transform(session.inferenceParams ?: InferenceParams(), agentInferenceDefaults()) ?: return@launch
            sessionManager.updateSessionInferenceParams(sessionId, next)
        }
    }

    fun applyModelDefaultSampling() = editSessionParams { params, _ -> params.withModelDefaultSampling() }

    fun applyParameterScheme(scheme: com.promenar.infinity.data.model.params.ParameterScheme) =
        editSessionParams { params, _ -> params.withScheme(scheme) }

    fun updateSamplingParam(param: com.promenar.infinity.data.model.params.SamplingParam, value: Double?) =
        editSessionParams { params, agent ->
            params.withSamplingParam(param, value, agent.sampling)
        }

    /** 把当前取值存为本模型的新方案，会话随即选用它。 */
    fun saveParameterScheme(modelKey: String, name: String, values: com.promenar.infinity.data.model.params.SamplingValues) =
        editSessionParams { params, _ ->
            params.withScheme(parameterSchemeRepository.create(modelKey, name, values))
        }

    fun overwriteParameterScheme(
        scheme: com.promenar.infinity.data.model.params.ParameterScheme,
        values: com.promenar.infinity.data.model.params.SamplingValues,
    ) = editSessionParams { params, _ ->
        if (parameterSchemeRepository.overwrite(scheme.id, values)) params.withScheme(scheme.copy(values = values)) else null
    }

    fun renameParameterScheme(scheme: com.promenar.infinity.data.model.params.ParameterScheme, name: String) {
        viewModelScope.launch { parameterSchemeRepository.rename(scheme.id, name) }
    }

    /** 删除方案不改动正在使用它的会话取值。 */
    fun deleteParameterScheme(scheme: com.promenar.infinity.data.model.params.ParameterScheme) {
        viewModelScope.launch { parameterSchemeRepository.delete(scheme.id) }
    }

    /** 输入区选择推理强度，只写入当前会话；null 为模型默认。 */
    fun updateReasoningEffort(effort: com.promenar.infinity.data.model.params.ReasoningEffort?) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val session = store.getSession(sessionId) ?: return@launch
            val agentValue = session.agentId?.let { agentRepository.getById(it) }?.reasoningEffort
            val params = (session.inferenceParams ?: InferenceParams())
                .copy(reasoningEffort = sessionReasoningEffortFor(effort, agentValue))
            sessionManager.updateSessionInferenceParams(sessionId, params)
        }
    }


    fun updateModelId(modelId: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            sessionManager.updateSessionModel(sessionId, modelId)
        }
    }

    private val _workspaceSwitchNotice = MutableStateFlow<com.promenar.infinity.data.workspace.WorkspaceSwitchResult.Switched?>(null)
    /** 最近一次成功切换的前后工作区；只属于当前会话，切换会话时界面按 sessionId 过滤。 */
    val workspaceSwitchNotice: StateFlow<com.promenar.infinity.data.workspace.WorkspaceSwitchResult.Switched?> =
        _workspaceSwitchNotice

    /** 生成进行中或有待审批的工具调用时禁止切换工作区：本轮执行目标已按原工作区解析。 */
    fun isWorkspaceSwitchBlocked(): Boolean {
        val sessionId = _currentSessionId.value ?: return true
        val phase = generationCoordinator.observe(sessionId).value?.phase
        val running = phase != null && phase !in setOf(
            com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED,
            com.promenar.infinity.domain.generation.GenerationPhase.FAILED,
            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED,
            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED,
        )
        return sessionId in annotationSavingSessions || _isGenerating.value || running || store.getSession(sessionId)?.approvalRequest != null
    }

    /** 切换当前会话的工作区；[workspaceId] 为 null 时改回会话私有工作区。不改动任何目录内容。 */
    fun switchSessionWorkspace(
        workspaceId: String?,
        onResult: (com.promenar.infinity.data.workspace.WorkspaceSwitchResult) -> Unit = {},
    ) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val lookup = host.workspaceLookup
            val result = com.promenar.infinity.data.workspace.switchSessionWorkspace(
                sessionId = sessionId,
                currentWorkspaceId = store.getSession(sessionId)?.workspaceId,
                targetWorkspaceId = workspaceId,
                busy = isWorkspaceSwitchBlocked(),
                persist = { target -> sessionManager.updateSession(sessionId, mapOf("workspaceId" to target)) },
                lookup = lookup,
                localWorkspaceBindings = host.localWorkspaceBindings,
            )
            if (result is com.promenar.infinity.data.workspace.WorkspaceSwitchResult.Switched) {
                _workspaceSwitchNotice.value = result
                // 聊天流里留下可见记录；该消息不进入模型上下文。
                runCatching {
                    messageManager.addMessage(
                        sessionId,
                        com.promenar.infinity.data.workspace.WorkspaceSwitchNotice.create(
                            (workspaceSwitchNoticeTextOverride ?: ::workspaceSwitchNoticeText)(result.from, result.to),
                        ),
                    )
                }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            }
            onResult(result)
        }
    }

    private fun workspaceSwitchNoticeText(
        from: com.promenar.infinity.data.workspace.WorkspaceLabel,
        to: com.promenar.infinity.data.workspace.WorkspaceLabel,
    ): String {
        val disambiguate = from is com.promenar.infinity.data.workspace.WorkspaceLabel.Registered &&
            to is com.promenar.infinity.data.workspace.WorkspaceLabel.Registered &&
            from.name == to.name &&
            from.location != to.location
        return host.stringResolver.format(
            Res.string.workspace_switch_notice,
            workspaceLabelText(from, includeLocation = disambiguate),
            workspaceLabelText(to, includeLocation = disambiguate),
        )
    }

    private fun workspaceLabelText(
        label: com.promenar.infinity.data.workspace.WorkspaceLabel,
        includeLocation: Boolean = false,
    ): String = when (label) {
        com.promenar.infinity.data.workspace.WorkspaceLabel.Private -> stringResourceResolver(Res.string.workspace_kind_private)
        is com.promenar.infinity.data.workspace.WorkspaceLabel.Registered -> {
            if (!includeLocation || label.location.isBlank()) {
                label.name
            } else {
                val compact = label.location
                    .removePrefix("/storage/emulated/0")
                    .removePrefix("/storage/self/primary")
                    .removePrefix("/sdcard")
                    .let { if (it.length > 32) "…${it.takeLast(31)}" else it }
                "${label.name} ($compact)"
            }
        }
        is com.promenar.infinity.data.workspace.WorkspaceLabel.Missing -> stringResourceResolver(Res.string.workspace_missing_name)
    }

    fun updateCustomPrompt(prompt: String) {
        viewModelScope.launch {
            saveCustomPrompt(prompt)
        }
    }

    /** 仅在仓库确认成功后更新内存 Store，供 Prompt 编辑器决定是否关闭。 */
    suspend fun saveCustomPrompt(prompt: String): Result<Unit> {
        val sessionId = _currentSessionId.value
            ?: return Result.failure(IllegalStateException("会话尚未加载"))
        return try {
            sessionRepository.updatePartial(sessionId, mapOf("customPrompt" to prompt))
            store.updateSession(sessionId) { session -> session.copy(customPrompt = prompt) }
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }




    private val lastDeletedMessages = mutableListOf<Pair<String, Message>>()
    private var lastDeletedStateVersions = emptyList<com.promenar.infinity.data.local.db.entity.StateBoardVersionEntity>()
    private var lastDeletedCitations = emptyList<com.promenar.infinity.data.library.ask.KnowledgeCitationEntity>()
    private val citationStore get() = host.citationStore()

    fun undoLastDeletion() {
        _deletionUndo.value = null
        if (lastDeletedMessages.isEmpty()) return
        val stateVersions = lastDeletedStateVersions
        lastDeletedStateVersions = emptyList()
        val citations = lastDeletedCitations
        lastDeletedCitations = emptyList()
        val restored = lastDeletedMessages.toList()
        lastDeletedMessages.clear()
        viewModelScope.launch {
            restored.groupBy({ it.first }, { it.second }).forEach { (sid, messages) ->
                messageManager.restoreMessages(sid, messages.sortedBy { it.createdAt })
                stateBoardRepository.restoreVersions(stateVersions.filter { it.sessionId == sid })
                runCatching { citationStore.restoreChat(citations.filter { it.sessionId == sid }) }
            }
        }
    }

    private val _taskCompletionUndo = MutableStateFlow<TaskCompletionUndo?>(null)
    val taskCompletionUndo: StateFlow<TaskCompletionUndo?> = _taskCompletionUndo

    /** 把当前计划未完成的步骤全部标记为完成，并提供撤销；生成中不可用。 */
    fun completeActivePlan() {
        val sessionId = _currentSessionId.value ?: return
        if (_isGenerating.value) return
        viewModelScope.launch {
            val previous = try {
                taskPlanActions.completeRemaining(sessionId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("ChatViewModel.completeActivePlan", error)
                null
            } ?: return@launch
            _taskCompletionUndo.value = TaskCompletionUndo(IdGenerator.message("undo"), sessionId, previous)
        }
    }

    fun undoTaskCompletion() {
        val undo = _taskCompletionUndo.value ?: return
        _taskCompletionUndo.value = null
        viewModelScope.launch {
            try {
                taskPlanActions.restore(undo.sessionId, undo.previousStatuses)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("ChatViewModel.undoTaskCompletion", error)
            }
        }
    }

    fun dismissTaskCompletionUndo(token: String) {
        if (_taskCompletionUndo.value?.token == token) _taskCompletionUndo.value = null
    }

    /** 清除已全部完成的计划，面板随之收起。 */
    fun clearCompletedPlan() {
        val sessionId = _currentSessionId.value ?: return
        _taskCompletionUndo.value = null
        viewModelScope.launch {
            try {
                taskPlanActions.clearCompleted(sessionId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("ChatViewModel.clearCompletedPlan", error)
            }
        }
    }

    private fun retainComposerAttachments(sessionId: String) {
        generationPresentationStore.retainComposerAttachments(
            sessionId,
            com.promenar.infinity.data.generation.SessionComposerAttachments(
                documents = _draftDocuments.value,
                imageUris = (composerImages.map(PlatformChatUri::toString) + _restoredDraftImages.value.orEmpty()).distinct(),
                quotes = _draftQuotes.value,
            ),
        )
    }

    private fun restoreComposerAttachments(sessionId: String) {
        val attachments = generationPresentationStore.composerAttachments(sessionId)
        _draftDocuments.value = attachments?.documents.orEmpty()
        _draftQuotes.value = attachments?.quotes.orEmpty()
        composerImages = attachments?.imageUris.orEmpty().map(::parsePlatformChatUri)
        _restoredDraftImages.value = attachments?.imageUris?.takeIf { it.isNotEmpty() }
    }

    /**
     * 离开会话时调用，ViewModel 随后就会被清理：先同步改内存会话（重新进入读的是它），
     * 再不可取消地落库；否则写库途中作用域被取消，手动删掉的草稿会在重新进入时复活。
     */
    fun saveCurrentDraft() {
        val sessionId = _currentSessionId.value ?: return
        retainComposerAttachments(sessionId)
        val draft = _inputText.value.ifBlank { null }
        generationPresentationStore.retainComposerText(sessionId, draft.orEmpty())
        store.updateSession(sessionId) { it.copy(draft = draft) }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                generationPresentationStore.withDraftRecovery(sessionId) {
                    sessionManager.updateSessionDraft(sessionId, draft)
                }
            }
        }
    }

    override fun onCleared() {
        val abandonedPermissionSession = pendingPermissionTurn?.sessionId
        _currentSessionId.value?.let(::retainComposerAttachments)
        directoryBusyRegistration?.close()
        super.onCleared()
        abandonedPermissionSession?.let(generationPresentationStore::markSubmittedDraftRecoverable)
        abandonedPermissionSession?.let { id -> panelSubmissions[id]?.let { settlePanelSubmission(id, it) } }
        host.onCleared()
        // 生成由应用级 owner 持有；ViewModel 销毁只移除观察者，不终止请求。
    }

    /**
     * 删除消息。助手回复按整轮删除（同一气泡中的全部助手与工具消息），用户消息连同其回复一起删除；
     * 删除后发布可撤销提示。
     */
    fun deleteMessage(messageId: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val fullSession = ensureNotPartiallyHydrated(sessionId) ?: return@launch
            val target = fullSession.messages.find { it.id == messageId } ?: return@launch
            val targetIds = if (target.role == MessageRole.USER) {
                listOf(messageId)
            } else {
                buildPipelineGroups(fullSession.messages)
                    .firstOrNull { group -> !group.isUser && group.messages.any { it.id == messageId } }
                    ?.messages?.map { it.id }
                    ?: listOf(messageId)
            }
            val approvalTarget = fullSession.approvalRequest?.assistantMessageId
            val questionTarget = askUserLedger.pending(sessionId)?.assistantMessageId
            val expanded = targetIds.flatMapTo(linkedSetOf()) { messageRemovalIds(fullSession.messages, it) }
            if ((approvalTarget != null && approvalTarget in expanded) || (questionTarget != null && questionTarget in expanded)) {
                sendPreparationMutex(sessionId).withLock {
                    closePendingApprovalBeforeNewTurn(sessionId)
                }
            }
            val current = ensureNotPartiallyHydrated(sessionId)?.messages.orEmpty()
            val removalIds = targetIds.flatMapTo(linkedSetOf()) { messageRemovalIds(current, it) }
            val messagesToRestore = current.filter { it.id in removalIds }
            // 删除会级联删掉这些回答的引用记录，先保存一份供撤销放回。
            val citations = runCatching { citationStore.snapshotChat(removalIds) }.getOrDefault(emptyList())
            val stateVersions = messageManager.deleteMessagesWithStateUndo(sessionId, targetIds) { targetSession ->
                if (_currentSessionId.value == targetSession) stopGeneration()
                else {
                    queuePauseOverrides[targetSession] = QueuePauseReason.STOPPED
                    generationCoordinator.observe(targetSession).value?.taskId?.let { generationCoordinator.cancel(it) }
                    viewModelScope.launch {
                        composerQueueStore.pause(targetSession, QueuePauseReason.STOPPED)
                        sendPreparationMutex(targetSession).withLock { terminateSessionWork(targetSession) }
                    }
                }
            }
            lastDeletedStateVersions = stateVersions
            lastDeletedCitations = citations
            lastDeletedMessages.clear()
            messagesToRestore.forEach { lastDeletedMessages.add(sessionId to it) }
            _deletionUndo.value = DeletionUndo(
                token = IdGenerator.message("undo"),
                count = buildPipelineGroups(messagesToRestore).size,
                withMemory = messagesToRestore.any { it.turnMemory?.status == TurnMemoryState.Status.STORED },
            )
        }
    }

    fun dismissDeletionUndo(token: String) {
        if (_deletionUndo.value?.token == token) _deletionUndo.value = null
    }

    fun updateMessageContentOnly(messageId: String, newContent: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            try {
                messageManager.editMessageContent(sessionId, messageId, newContent)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (_currentSessionId.value == sessionId) {
                    _error.value = stringResourceResolver(Res.string.chat_message_edit_failed)
                }
            }
        }
    }

    private fun Message.isConversationMessage(): Boolean =
        !isWorkspaceSwitchNotice && !isContextCompactionNotice &&
            !SessionMessageStore.isInternal(name) && !SessionMessageStore.isTimelineRecord(name)

    private fun List<Message>.userTurnIndex(messageId: String): Int {
        val messageIndex = indexOfFirst { it.id == messageId }
        if (messageIndex < 0) return -1
        return subList(0, messageIndex + 1).indexOfLast { it.role == MessageRole.USER }
    }

    fun countSubsequentUserTurns(messageId: String): Int {
        val messages = _currentSessionId.value?.let { store.getSession(it) }?.messages.orEmpty()
            .filter { it.isConversationMessage() }
        val userIndex = messages.userTurnIndex(messageId)
        return if (userIndex < 0) 0 else messages.drop(userIndex + 1).count { it.role == MessageRole.USER }
    }

    fun canEditUserMessage(messageId: String): Boolean =
        _currentSessionId.value?.let { store.getSession(it) }?.messages.orEmpty().any {
            it.id == messageId && it.role == MessageRole.USER && it.isConversationMessage()
        }

    fun editAndRegenerateMessage(
        messageId: String,
        newContent: String,
        userImages: List<String>? = null,
        userDocuments: List<MessageDocumentAttachment>? = null,
        quotes: List<MessageQuote>? = null,
    ) {
        val sessionId = _currentSessionId.value ?: return
        val original = store.getSession(sessionId)?.messages?.firstOrNull {
            it.id == messageId && it.role == MessageRole.USER && it.isConversationMessage()
        } ?: return
        if (!hasEditedUserInput(newContent, userImages ?: original.userImages, userDocuments ?: original.userDocuments,
                quotes ?: original.quotes)) return

        cancelCurrentSessionGeneration()
        generationJobs[sessionId] = viewModelScope.launch {
            sendPreparationMutex(sessionId).withLock {
                try {
                    // 等上一任务完成回滚后再读原消息，连续编辑共用同一份已提交历史。
                    generationCoordinator.cancelAndJoinSession(sessionId, com.promenar.infinity.domain.generation.CancellationReason.USER)
                    closePendingApprovalBeforeNewTurn(sessionId)
                    val session = ensureNotPartiallyHydrated(sessionId) ?: return@withLock
                    val index = session.messages.indexOfFirst { it.id == messageId && it.role == MessageRole.USER && it.isConversationMessage() }
                    if (index < 0) return@withLock
                    val user = session.messages[index]
                    val payload = EditedUserMessagePayload(newContent, userImages = userImages, userDocuments = userDocuments, quotes = quotes)
                    val candidate = payload.applyTo(user)
                    if (!hasEditedUserInput(candidate.content, candidate.userImages, candidate.userDocuments, candidate.quotes)) return@withLock
                    val replacedIds = session.messages.drop(index + 1).mapTo(linkedSetOf()) { it.id }
                    applyBackgroundPolicyGate(
                        sessionId,
                        session,
                        candidate.content,
                        candidate.userImages.orEmpty(),
                        candidate.userDocuments.orEmpty(),
                        quotes = candidate.quotes.orEmpty(),
                        assistantMessageIdsToReplace = replacedIds,
                        reuseUserMessageId = user.id,
                        consumeComposerDraft = false,
                        editedUser = payload,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    clearReplacingMessages(sessionId)
                    if (_currentSessionId.value == sessionId) {
                        _error.value = stringResourceResolver(Res.string.chat_message_edit_failed)
                        _generationStatus.value = GenerationStatus.ERROR
                        _isGenerating.value = false
                    }
                }
            }
        }
    }

    private fun hasEditedUserInput(
        content: String,
        images: List<String>?,
        documents: List<MessageDocumentAttachment>?,
        quotes: List<MessageQuote>?,
    ): Boolean = content.isNotBlank() || !images.isNullOrEmpty() || !documents.isNullOrEmpty() || !quotes.isNullOrEmpty()

    /**
     * 从 [messageId] 所在轮次的用户消息重新生成。该用户消息之后的全部消息先隐藏，
     * 新回复成功（或进入等待审批）后才删除；启动失败、准备失败或取消时旧消息原样恢复。
     */
    fun regenerateMessage(messageId: String) {
        val sessionId = _currentSessionId.value ?: return
        val visible = store.getSession(sessionId)?.messages.orEmpty().filter { it.isConversationMessage() }
        val userMessageId = visible.getOrNull(visible.userTurnIndex(messageId))?.id ?: return

        cancelCurrentSessionGeneration()
        generationJobs[sessionId] = viewModelScope.launch {
            sendPreparationMutex(sessionId).withLock {
                try {
                    generationCoordinator.cancelAndJoinSession(sessionId, com.promenar.infinity.domain.generation.CancellationReason.USER)
                    closePendingApprovalBeforeNewTurn(sessionId)
                    val session = ensureNotPartiallyHydrated(sessionId) ?: return@withLock
                    val currentIndex = session.messages.indexOfFirst { it.id == userMessageId }
                    if (currentIndex < 0) return@withLock
                    val userMessage = session.messages[currentIndex]
                    val replacedIds = session.messages.drop(currentIndex + 1).mapTo(linkedSetOf()) { it.id }
                    applyBackgroundPolicyGate(
                        sessionId,
                        session,
                        userMessage.content,
                        userMessage.userImages.orEmpty(),
                        userMessage.userDocuments.orEmpty(),
                        quotes = userMessage.quotes.orEmpty(),
                        assistantMessageIdsToReplace = replacedIds,
                        reuseUserMessageId = userMessage.id,
                        imageAnnotations = userMessage.userImageAnnotations.orEmpty(),
                        imageAnnotationContext = userMessage.userImageAnnotationContext,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    clearReplacingMessages(sessionId)
                    if (_currentSessionId.value == sessionId) {
                        _error.value = "旧回复删除失败，已取消重试"
                        _generationStatus.value = GenerationStatus.ERROR
                        _isGenerating.value = false
                    }
                }
            }
        }
    }

    fun clearHistory() {
        val sessionId = _currentSessionId.value ?: return
        cancelCurrentSessionGeneration()
        viewModelScope.launch {
            try {
                sendPreparationMutex(sessionId).withLock {
                    terminateSessionWork(sessionId)
                    messageManager.clearMessages(sessionId)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                InfinityLogger.logError("ChatViewModel.clearHistory", failure)
            }
        }
    }

    fun renameSession(newName: String) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            sessionManager.updateSessionTitle(sessionId, newName)
        }
    }

    fun deleteSession(onDeleted: () -> Unit = {}, keepFiles: Boolean = false) {
        deleteSession(
            onDeleted = onDeleted,
            retentionMode = if (keepFiles) com.promenar.infinity.domain.session.SessionFileRetentionMode.PROMOTE_TO_PROJECT
            else com.promenar.infinity.domain.session.SessionFileRetentionMode.DELETE,
        )
    }

    fun deleteSession(
        onDeleted: () -> Unit = {},
        retentionMode: com.promenar.infinity.domain.session.SessionFileRetentionMode,
        removeWorktree: Boolean = false,
    ) {
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val failure = SessionDeletionUiAction {
                val result = sessionManager.deleteSession(sessionId, retentionMode, removeWorktree)
                host.onAnnounceKeptFiles(result)
                generationCoordinator.release(sessionId, discardTerminal = true)
                generationPresentationStore.release(sessionId)
            }.run(onDeleted)
            if (failure != null) {
                // 审计缺陷 P1-10：失败码与根因原先被吞掉，仅剩通用文案，无法定位删除链断点
                InfinityLogger.logError("ChatViewModel", failure)
                _error.value = stringResourceResolver(Res.string.chat_delete_session_failed)
                if (sessionRepository.getById(sessionId) == null) onDeleted()
            }
        }
    }

    suspend fun exportSession(
        sessionId: String,
        format: ExportSessionUseCase.Format
    ): ExportSessionUseCase.ExportResult {
        val useCase = exportSessionUseCase ?: throw IllegalStateException("ExportSessionUseCase not available")
        return useCase.export(sessionId, format)
    }

    suspend fun branchFromMessage(
        messageId: String,
        editedUser: EditedUserMessagePayload? = null,
    ): BranchSessionResult {
        val sessionId = _currentSessionId.value
            ?: return BranchSessionResult.Rejected(
                com.promenar.infinity.data.session.BranchSessionRejectReason.SourceNotFound,
            )
        val useCase = branchSessionUseCase
            ?: return BranchSessionResult.Rejected(
                com.promenar.infinity.data.session.BranchSessionRejectReason.SourceNotFound,
            )
        val result = useCase.branch(sessionId, messageId, editedUser)
        if (result is BranchSessionResult.Success &&
            sessionRepository.getById(result.sessionId)?.messages?.lastOrNull()?.let {
                it.role == MessageRole.USER && it.isConversationMessage()
            } == true
        ) {
            store.markBranchPendingAutoStart(result.sessionId)
        }
        return result
    }

    private fun autoStartBranchIfPending(sessionId: String) {
        if (_currentSessionId.value != sessionId || !store.consumePendingAutoStartBranch(sessionId)) return
        val last = store.getSession(sessionId)?.messages?.lastOrNull()
        if (!_isGenerating.value &&
            !generationCoordinator.isSessionBusy(sessionId) &&
            last?.role == MessageRole.USER &&
            last.isConversationMessage()
        ) {
            retryLastMessage()
        }
    }

    /** 点击发送即清空输入框与附件，保留副本直到生成接受或回滚；持久化草稿在接受后才清除。 */
    private fun takeDraftForSending(sessionId: String, text: String, imageUris: List<PlatformChatUri>): String {
        queueTerminalPhases.remove(sessionId)
        stopAndSendSessions.remove(sessionId)
        queuePauseOverrides.remove(sessionId)
        val draft = com.promenar.infinity.data.generation.SubmittedGenerationDraft(
            sessionId = sessionId,
            text = _inputText.value.ifBlank { text },
            documents = _draftDocuments.value,
            imageUris = imageUris.map(PlatformChatUri::toString),
            quotes = ComposerQuotes.toMessageQuotes(_draftQuotes.value),
        )
        submittedDraft = draft
        generationPresentationStore.retainSubmittedDraft(draft)
        generationPresentationStore.discardComposerAttachments(sessionId)
        _inputText.value = ""
        _draftDocuments.value = emptyList()
        _draftQuotes.value = emptyList()
        _restoredDraftImages.value = null
        composerImages = emptyList()
        _draftConsumptionEpoch.value += 1
        return draft.submissionId
    }

    private fun submittedUserMessageRolledBack(sessionId: String): Boolean {
        val messageId = queueUserMessageIds[sessionId] ?: generationPresentationStore.submittedDraft(sessionId)?.userMessageId ?: return true
        return store.getSession(sessionId)?.messages?.none { it.id == messageId } ?: true
    }

    private suspend fun restoreSubmittedDraftFromPresentation(sessionId: String) {
        try {
            restoreSubmittedDraft(sessionId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (_currentSessionId.value == sessionId) _error.value = stringResourceResolver(Res.string.chat_queue_error_draft_after_restore)
        }
    }

    /** 与用户随后输入的内容合并，成功保存后才移除待恢复副本。 */
    private suspend fun restoreSubmittedDraft(
        sessionId: String,
        fallbackText: String = "",
        queueReason: QueuePauseReason = QueuePauseReason.FAILED,
        expectedSubmissionId: String? = null,
    ) = generationPresentationStore.withDraftRecovery(sessionId) {
        queueSubmissions[sessionId]?.let { item ->
            val reason = composerQueueStore.snapshot(sessionId).pauseReason ?: queueReason
            composerQueueStore.rollback(sessionId, item.id, reason)
            queueSubmissions.remove(sessionId)
            queueUserMessageIds.remove(sessionId)
            return@withDraftRecovery
        }
        val draft = generationPresentationStore.submittedDraft(sessionId)
            ?: return@withDraftRecovery
        if (expectedSubmissionId != null && draft.submissionId != expectedSubmissionId) return@withDraftRecovery
        if (_currentSessionId.value != sessionId || !viewModelScope.isActive) {
            generationPresentationStore.markSubmittedDraftRecoverable(sessionId)
            return@withDraftRecovery
        }
        if (!draft.recoveryApplied) {
            val text = draft.text.ifBlank { fallbackText }
            if (text.isNotBlank()) _inputText.value = listOf(text, _inputText.value).filter { it.isNotBlank() }.joinToString("\n\n")
            _draftDocuments.value = (draft.documents + _draftDocuments.value).distinctBy { it.id }
            _draftQuotes.value = ComposerQuotes.merge(ComposerQuotes.fromMessageQuotes(draft.quotes), _draftQuotes.value)
            val images = (draft.imageUris + composerImages.map(PlatformChatUri::toString) + _restoredDraftImages.value.orEmpty()).distinct()
            if (images.isNotEmpty()) {
                composerImages = images.map(::parsePlatformChatUri)
                _restoredDraftImages.value = images
            }
            generationPresentationStore.retainSubmittedDraft(draft.copy(recoveryApplied = true))
        }
        try {
            sessionManager.updateSessionDraft(sessionId, _inputText.value.ifBlank { null })
        } catch (failure: Throwable) {
            generationPresentationStore.markSubmittedDraftRecoverable(sessionId)
            throw failure
        }
        if (_currentSessionId.value != sessionId || !viewModelScope.isActive) {
            generationPresentationStore.markSubmittedDraftRecoverable(sessionId)
            return@withDraftRecovery
        }
        retainComposerAttachments(sessionId)
        generationPresentationStore.submittedDraft(sessionId)?.takeIf { it.submissionId == draft.submissionId }
            ?.let(generationPresentationStore::discardSubmittedDraft)
        if (submittedDraft?.submissionId == draft.submissionId) submittedDraft = null
    }

    fun consumeRestoredDraftImages() {
        _restoredDraftImages.value = null
    }

    /**
     * 生成已接受：发送时已清空过输入框的，只把此后新输入的内容落为会话草稿，不再清空，
     * 以免吞掉生成期间新输入的文字与附件；没有发送副本的路径仍按原样清空。
     */
    private suspend fun consumeAcceptedDraft(sessionId: String) {
        queueSubmissions[sessionId]?.let { item ->
            // 审核消息的持久租约由应用运行时结清，界面连接态只消费本地提交映射。
            if (item.origin == null || !composerQueueStore.handlesPanelMessages) composerQueueStore.accept(sessionId, item.id)
            if (!composerQueueStore.handlesPanelMessages) postPanelMessage(sessionId, item.origin, true)
            queueSubmissions.remove(sessionId)
            queueUserMessageIds.remove(sessionId)
            if (queueTerminalPhases[sessionId] == GenerationPhase.COMPLETED) dispatchComposerQueue(sessionId)
            return
        }
        val draftImages = submittedDraft?.takeIf { it.sessionId == sessionId }?.imageUris.orEmpty()
        composerQueueStore.releaseDraftImages(sessionId, draftImages.mapNotNull { parsePlatformChatUri(it).pathOrNull() })
        val clearedOnSend = submittedDraft?.sessionId == sessionId
        submittedDraft?.takeIf { it.sessionId == sessionId }?.let(generationPresentationStore::discardSubmittedDraft)
        submittedDraft = null
        if (clearedOnSend) {
            sessionManager.updateSessionDraft(sessionId, _inputText.value.ifBlank { null })
            if (queueTerminalPhases[sessionId] == GenerationPhase.COMPLETED) dispatchComposerQueue(sessionId)
            return
        }
        _inputText.value = ""
        _draftDocuments.value = emptyList()
        _draftQuotes.value = emptyList()
        _draftConsumptionEpoch.value += 1
        sessionManager.updateSessionDraft(sessionId, null)
    }

    companion object {
        private val QUEUE_INACTIVE_PHASES = setOf(
            GenerationPhase.COMPLETED, GenerationPhase.FAILED, GenerationPhase.PERSISTENCE_FAILED,
            GenerationPhase.CANCELLED, GenerationPhase.WAITING_APPROVAL, GenerationPhase.WAITING_INPUT,
        )
        private val DRAFT_SETTLING_PHASES = setOf(
            com.promenar.infinity.domain.generation.GenerationPhase.FAILED,
            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED,
            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED,
        )

        /** 审计缺陷 A：<1K 显示原始 token 数，避免整数截断把数百 token 吞成 0K。 */
        fun formatTokenCount(tokens: Int): String {
            if (tokens < 0) return "0"
            if (tokens < 1000) return tokens.toString()
            if (tokens >= 999_500) {
                val m = tokens / 1_000_000.0
                val text = if (m < 100) String.format(java.util.Locale.US, "%.1f", m) else String.format(java.util.Locale.US, "%.0f", m)
                return text.removeSuffix(".0") + "M"
            }
            val k = tokens / 1000.0
            val text = if (k < 100) String.format(java.util.Locale.US, "%.1f", k) else String.format(java.util.Locale.US, "%.0f", k)
            return text.removeSuffix(".0") + "K"
        }
        private val TERMINAL_GENERATION_PHASES = setOf(
            com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED,
            com.promenar.infinity.domain.generation.GenerationPhase.FAILED,
            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED,
            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED,
        )
        private val FOREGROUND_STOPPING_PHASES = TERMINAL_GENERATION_PHASES +
            setOf(GenerationPhase.WAITING_APPROVAL, GenerationPhase.WAITING_INPUT)
        private const val FONT_SIZE_PERSISTENCE_DEBOUNCE_MS = 180L
        private const val DRAFT_PENDING_START = "__pending_generation_start__"

        fun factory(
            application: LegacyApplication,
            generationCoordinatorOverride:
                com.promenar.infinity.domain.generation.GenerationCoordinator? = null,
        ): ViewModelProvider.Factory = platformChatViewModelFactory(
            application = application,
            generationCoordinatorOverride = generationCoordinatorOverride,
        )

        fun factory(creator: () -> ChatViewModel): ViewModelProvider.Factory = viewModelFactory {
            initializer { creator() }
        }
    }

    private fun providerRoutingErrorMessage(failure: ProviderResolution.Failure): String =
        if (failure.reason == ProviderResolutionError.LOCAL_INFERENCE_UNAVAILABLE) {
            stringResourceResolver(Res.string.local_inference_release_unavailable)
        } else {
            "Provider 路由失败：${failure.reason.name}；请打开对应 Provider 设置" +
                (failure.providerId?.let { "（$it）" } ?: "")
        }

    private var tokenEstimateJob: Job? = null
    private var lastTokenEstimateSession: Session? = null
    private var lastTokenEstimateSessionId: String? = null
    private var lastTokenEstimateMessageCount: Int = -1
    private var lastTokenEstimateModelId: String? = null
    private var lastTokenEstimateGenerating: Boolean? = null

    private fun updateTokenIndicator(
        session: Session,
        isGenerating: Boolean = _isGenerating.value,
        force: Boolean = false,
    ) {
        _tokenIndicatorState.update { previous ->
            previous.copy(
                isGenerating = isGenerating,
                autoCompactionThreshold = session.inferenceParams?.autoSummaryThreshold ?: 0.8,
                keepRecentTurns = session.inferenceParams.resolvedKeepRecentTurns,
            )
        }
        // 流式叠加正文或瞬态 UI 提示变化不影响上下文估算；同一会话快照与生成状态未变化时直接跳过。
        if (!force && session === lastTokenEstimateSession && isGenerating == lastTokenEstimateGenerating) {
            return
        }
        // 流式生成中消息数量与模型均未变化时跳过重复估算，仅在回合起点、工具落库、生成结束或强制刷新时重算。
        if (!force &&
            isGenerating &&
            lastTokenEstimateGenerating == true &&
            session.id == lastTokenEstimateSessionId &&
            session.messages.size == lastTokenEstimateMessageCount &&
            session.modelId == lastTokenEstimateModelId
        ) {
            lastTokenEstimateSession = session
            return
        }
        lastTokenEstimateSession = session
        lastTokenEstimateSessionId = session.id
        lastTokenEstimateMessageCount = session.messages.size
        lastTokenEstimateModelId = session.modelId
        lastTokenEstimateGenerating = isGenerating
        tokenEstimateJob?.cancel()
        tokenEstimateJob = viewModelScope.launch(tokenEstimateDispatcher) {
            try {
                // 轻量防抖：高速切换会话或连续刷新时避免在转场首帧立即抢占 CPU。
                if (tokenEstimateDebounceMs > 0L) delay(tokenEstimateDebounceMs)
                val estimate = contextUsageEstimator(session.id)
                currentCoroutineContext().ensureActive()
                if (_currentSessionId.value != session.id) return@launch
                _tokenIndicatorState.value = TokenIndicatorState(
                    used = estimate.totalTokens, max = estimate.modelContextTokens,
                    capacityKnown = estimate.capacityKnown,
                    estimatedSessionId = session.id, estimatedModelId = session.modelId,
                    systemTokens = estimate.systemTokens, summaryTokens = estimate.summaryTokens,
                    activeTokens = estimate.conversationTokens, ragTokens = estimate.ragTokens,
                    foldedToolResults = estimate.foldedToolResults,
                    categories = estimate.categories,
                    mcpServerNames = availableSessionMcpServers.value.associate { it.id to it.name },
                    autoCompactionThreshold = session.inferenceParams?.autoSummaryThreshold ?: 0.8,
                    isGenerating = isGenerating,
                    keepRecentTurns = com.promenar.infinity.domain.usecase.resolveKeepRecentTurns(
                        session.inferenceParams?.keepRecentTurns, session.inferenceParams?.activeContextWindow,
                    ),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: com.promenar.infinity.data.session.SessionDeletingException) {
                // 删除屏障关闭后不再为旧会话发布估算。
            } catch (_: Exception) {
                // 无法重建上下文时保留最近一次完整估算。
            }
        }
    }


    /** 新会话的检索选项：开关取全局 RAG 设置，范围档位取助手默认值。 */
    private suspend fun getDefaultRagOptions(agentId: String): com.promenar.infinity.data.model.RagOptions {
        val global = com.promenar.infinity.domain.usecase.RagConfigPersistence(
            host.ragSettingsStore(),
        ).loadFullConfig()
        return com.promenar.infinity.domain.usecase.defaultSessionRagOptions(agentRepository.getById(agentId), global)
    }

}

/** 带草稿文档时输入防抖时间（毫秒），避免逐键触发全上下文预算估算。 */
internal const val DRAFT_DOCUMENT_BUDGET_DEBOUNCE_MS = 250L

/** 记忆片段在一轮内的顺序，取自向量元数据的 chunkIndex。 */
private fun memoryChunkIndex(metadata: String?): Int =
    metadata?.let { Regex("\"chunkIndex\":(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0
