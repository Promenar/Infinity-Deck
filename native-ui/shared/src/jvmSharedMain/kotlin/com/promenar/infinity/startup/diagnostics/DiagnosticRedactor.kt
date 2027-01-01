package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.backup.BackupFailureDetail
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.story.agent.workspaceVirtualPath
import com.promenar.infinity.data.story.catalog.STORY_CAST_PROFILE_PATCH_FIELDS
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.orchestration.StoryHostEnd
import com.promenar.infinity.data.story.orchestration.StoryHostFailure
import com.promenar.infinity.data.story.orchestration.StoryHostOutcome
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.orchestration.traceRequestLimit
import com.promenar.infinity.data.story.orchestration.StoryStageSuccess
import com.promenar.infinity.data.story.orchestration.StorySyncOperation
import com.promenar.infinity.data.story.orchestration.StoryToolCode
import com.promenar.infinity.data.story.orchestration.StoryToolOutcome
import com.promenar.infinity.data.story.orchestration.STORY_HOST_REPAIR_LIMIT
import com.promenar.infinity.data.story.orchestration.STORY_MAX_TOOLS_PER_ROUND
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.engine.SYNC_FAILURE_EVENT
import com.promenar.infinity.data.sync.engine.syncBackupRule
import com.promenar.infinity.data.sync.engine.syncExceptionLabel
import com.promenar.infinity.data.sync.engine.syncFailureStages
import com.promenar.infinity.utils.SensitiveDataRedactor
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** 不保留任意正文；只有完整匹配的固定错误原因和结构化元数据可以进入诊断。 */
object DiagnosticRedactor {
    /** 诊断只投影可观测元数据，整份剧本与未知载荷字段不进入脱敏管线。 */
    internal fun storyArtifactFields(kind: String, payload: JsonObject): JsonObject {
        fun primitiveFields(source: JsonObject, keys: Set<String>) =
            source.filter { (key, value) -> key in keys && value is JsonPrimitive }
        return when (kind) {
            "CHAPTER_BOOKMARK" -> JsonObject(primitiveFields(payload, setOf("title", "note", "createdBy", "messagePreview")))
            "RELATION_SNAPSHOT" -> JsonObject(mapOf("relations" to JsonArray(
                (payload["edges"] as? JsonArray).orEmpty().take(512).mapNotNull { edge ->
                    (edge as? JsonObject)?.let { JsonObject(primitiveFields(it,
                        setOf("fromId", "toId", "label", "attitude", "note", "visibility"))) }
                },
            )))
            "SCENE_CHANGE_EVENT" -> buildJsonObject {
                (payload["sceneBindingId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?.let { put("sceneBindingId", correlationId(it)) }
                (payload["viewId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?.let { put("viewId", AdbTraceRedactor.sceneViewReference(it)) }
                val actor = (payload["updatedBy"] as? JsonPrimitive)?.content
                if (actor in setOf("USER", "GM", "AGENT")) put("updatedBy", actor)
                put("hasReason", (payload["reason"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.isNotBlank() == true)
            }
            "STAGE_MEDIA" -> buildJsonObject {
                val id = (payload["id"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }
                id?.let { put("id", correlationId(it.content)) }
                val mediaKind = (payload["kind"] as? JsonPrimitive)?.content
                val status = (payload["status"] as? JsonPrimitive)?.content
                if (mediaKind in StoryStageMediaKind.entries.map { it.name.lowercase() }) put("kind", mediaKind)
                if (status in StoryStageMediaStatus.entries.map { it.name.lowercase() }) put("status", status)
                val rawPath = (payload["mediaPath"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                put("mediaPath", rawPath?.let(::safeStageMediaPath))
                put("selected", (payload["selected"] as? JsonPrimitive)?.booleanOrNull ?: true)
                put("purpose", stageMediaPurpose(payload))
                put("replaceActiveScene", (payload["replaceActiveScene"] as? JsonPrimitive)?.booleanOrNull == true)
                put("hasTargetSceneName", (payload["targetSceneName"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.isNotBlank() == true)
                (payload["errorMessage"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?.takeIf(String::isNotBlank)?.let { put("errorSummary", AdbTraceRedactor.error(it)) }
            }
            "MEDIA_SUGGESTION" -> buildJsonObject {
                val id = (payload["id"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }
                id?.let { put("id", correlationId(it.content)) }
                val mediaKind = (payload["kind"] as? JsonPrimitive)?.content
                if (mediaKind in StoryStageMediaKind.entries.map { it.name.lowercase() }) put("kind", mediaKind)
                (payload["title"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?.let { put("title", AdbTraceRedactor.title(it)) }
                put("dismissed", (payload["dismissed"] as? JsonPrimitive)?.booleanOrNull ?: false)
                put("purpose", stageMediaPurpose(payload))
                put("hasSceneName", (payload["sceneName"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.isNotBlank() == true)
            }
            "CAST_PROPOSAL" -> buildJsonObject {
                val id = (payload["id"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }
                id?.let { put("id", correlationId(it.content)) }
                val proposalKind = (payload["kind"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                if (proposalKind in setOf("add_from_library", "create_room_actor", "archive_actor", "update_actor_profile")) {
                    put("kind", proposalKind)
                }
                val status = (payload["status"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "pending"
                if (status in setOf("pending", "applied", "dismissed")) put("status", status)
                (payload["actorName"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?.let { put("actorName", AdbTraceRedactor.title(it)) }
                (payload["characterCardId"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?.let { put("characterCardId", correlationId(it)) }
                (payload["targetParticipantId"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?.let { put("targetParticipantId", correlationId(it)) }
                (payload["appliedParticipantId"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?.let { put("appliedParticipantId", correlationId(it)) }
                val fields = (payload["profileChanges"] as? JsonArray).orEmpty().mapNotNull { item ->
                    ((item as? JsonObject)?.get("field") as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?.takeIf { it in STORY_CAST_PROFILE_PATCH_FIELDS }
                }.distinct()
                if (fields.isNotEmpty()) put("profileChangeFields", JsonArray(fields.map(::JsonPrimitive)))
                val soulFields = AdbTraceRedactor.soulFieldNames(payload)
                if (soulFields.isNotEmpty()) put("soulFields", JsonArray(soulFields.map(::JsonPrimitive)))
            }
            "CAST_ARCHIVE_EVENT" -> buildJsonObject {
                (payload["participantId"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?.let { put("participantId", correlationId(it)) }
                (payload["actorName"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?.let { put("actorName", AdbTraceRedactor.title(it)) }
                put("archived", (payload["archived"] as? JsonPrimitive)?.booleanOrNull ?: false)
                val updatedBy = (payload["updatedBy"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "USER"
                if (updatedBy in setOf("USER", "GM")) put("updatedBy", updatedBy)
                val reason = (payload["reason"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
                put("hasReason", reason.isNotBlank())
            }
            else -> JsonObject(emptyMap())
        }
    }

    private fun stageMediaPurpose(payload: JsonObject): String =
        if (payload["purpose"] == JsonPrimitive("scene_backdrop")) "scene_backdrop" else "illustration"

    private fun safeStageMediaPath(raw: String): String? {
        val path = runCatching { workspaceVirtualPath(raw) }.getOrNull() ?: return null
        return path.takeIf {
            !it.startsWith('/') && it.length <= 512 && it.none { char -> char in "?#" } &&
                !SensitiveDataRedactor.isSensitivePath(it) && AdbTraceRedactor.redactTextSecrets(it) == it &&
                !containsCredential(it) && it.split('/').none { part -> isPlainCredential(part.substringBeforeLast('.')) }
        }
    }

    private const val OMITTED = "[内容已隐藏]"
    private const val APP_PACKAGE = "com.promenar.infinity."
    private const val MAX_CAUSES = 4
    private const val MAX_CAUSE_FRAMES = 4
    private val safeMessages = setOf(
        "移动类 journal 文件布局冲突", "移动类 journal 的数据库路径冲突",
        "移动类 journal 的数据库目标不存在", "文件 journal 恢复失败",
        "文件 journal payload 摘要不匹配", "文件 journal 缺少数据库目标",
        "文件 journal 缺少根身份", "文件 journal 缺少目标路径", "文件 journal 工作区根不存在",
        "文件 journal 根身份与数据库不匹配", "文件 journal 无法清理",
        "文件 journal 相对路径无效", "文件 journal 路径越界", "文件 journal 数据库路径无效",
        "创建类 journal 的 ownership manifest 损坏", "创建类 journal 的 ownership target 不匹配",
        "创建类 journal 缺少归属 manifest", "旧创建 journal 缺少持续归属证明，节点已保留",
        "PREPARED 创建 journal 意外存在数据库目标", "创建类 journal 的物理目标缺少 operation 归属证明",
        "创建回滚存在多个隔离节点", "DB_COMMITTED 创建 journal 缺少数据库目标",
        "DB_COMMITTED 创建 journal 数据库路径不匹配", "DB_COMMITTED 创建 journal 缺少物理目标",
        "DB_COMMITTED 创建 journal 物理目标不属于原 staged node",
        "DB_COMMITTED 创建 journal 物理身份与数据库不匹配", "删除类 journal tombstone 布局冲突",
        "PREPARED journal 文件布局冲突", "DB_COMMITTED journal 同时存在 source 与 target",
        "工作区 tombstone 恢复存在冲突", "多个工作区根记录指向同一规范物理目录",
        "多个 Session 指向同一规范工作区根", "工作区根不能是符号链接", "会话工作区绑定已变化",
        "会话根身份或路径不一致", "会话根路径不一致",
        "工作区根数据库结构无效", "工作区根记录不唯一", "工作区根不是普通目录",
        "工作区存在未收尾的内部暂存，不能放弃 journal", "工作区数据库路径重复",
        "工作区数据库节点的物理根不一致", "工作区数据库父子关系不一致",
        "工作区数据库节点缺少物理对应", "工作区数据库节点的类型或内容不一致",
        "工作区物理布局在检查期间发生变化", "工作区包含符号链接或非普通节点",
        "工作区节点缺少稳定身份", "工作区数据库路径无效", "工作区数据库路径越界",
        "工作区根标识不能为空", "该 journal 类型需要保留内部恢复证据，不能安全放弃",
        "文件 journal 的根身份或数据库目标无效", "文件 journal 或工作区数据库在检查后发生变化",
        "工作区文件在检查后发生变化", "文件 journal 无法安全放弃", "会话标识不能为空",
        com.promenar.infinity.data.repository.LEGACY_ROOT_UNVERIFIED, "工作区根在身份格式迁移前发生变化",
        "文件 journal 在身份格式迁移期间发生变化", "工作区新旧身份的私有区同时存在，拒绝合并",
        "DELETE journal 无法确定恢复范围", "journal payload 摘要不匹配", "journal payload 无效",
        "journal 缺少根身份", "journal 缺少目标路径", "journal stage 目标与 operationId 不匹配",
        "会话 journal 源不是专用根", "会话 journal 仍有暂存节点，不能安全放弃",
        "PREPARED journal 的会话或源目录不存在", "DB_COMMITTED journal 的会话或源目录仍存在",
        "会话 journal 的物理布局在检查后发生变化", "会话 journal 或数据库状态发生变化，未完成安全放弃",
        "不支持自动恢复的 journal 类型", "journal 缺少会话标识", "journal stage 目标不在保留目录",
        "PREPARED journal 的会话已消失", "DB_COMMITTED journal 的会话仍存在", "工作区父目录无效",
        "journal 相对路径无效", "journal 路径越界", "journal source 使用保留目录",
        "journal 路径经过符号链接或非目录节点", "journal 目标不是普通目录", "工作区根身份验证失败",
        "数据库恢复失败", "备份恢复失败", "启动恢复失败", "工具台账恢复失败", "向量队列恢复失败",
        // 工作区文件端口、根身份与创建归属的固定原因，均不含路径或用户内容。
        "创建 ownership 维护清理失败", "创建回滚隔离节点已存在", "创建归属证明版本不可安全恢复，节点已保留", "创建持久身份只接受普通文件", "创建文件FD与目录绑定不匹配",
        "创建文件FD缺少稳定身份", "创建文件删除阶段令牌不匹配", "创建文件持久身份属性不匹配", "创建目录FD与目录绑定不匹配", "创建目录FD缺少稳定身份", "创建目录删除阶段令牌不匹配",
        "创建目录删除阶段证明不匹配", "创建目录包含额外内容，拒绝回滚删除", "创建目录持久标记不匹配", "创建目录标记已变化", "创建节点内容或身份发生变化",
        "创建身份锚点不支持 SecureDirectoryStream", "创建身份锚点不是目录", "工作区内部目录不是普通目录", "工作区文件无法按数据库哈希恢复", "工作区根目录FD身份与旧标记冲突",
        "工作区根目录FD身份与私有索引冲突", "工作区根目录在打开期间发生替换", "工作区根目录身份无效", "工作区根缺少受信父目录", "工作区根缺少持久身份标记", "工作区根缺少目录FD身份，拒绝从私有索引重建",
        "工作区根缺少稳定fileKey", "工作区根缺少进程内数据库身份绑定", "工作区根身份与数据库认领不一致", "工作区根身份标记与目录 fileKey 不一致", "工作区根身份标记过大",
        "工作区目录缺少稳定 fileKey", "工作区目录路径绑定发生变化", "工作区目录路径绑定无法复核", "工作区目标不可为符号链接", "工作区相对路径无效", "工作区节点缺少 fileKey",
        "已认领工作区根目录不存在", "当前文件系统不支持 SecureDirectoryStream，拒绝降低路径安全保证", "当前文件系统不支持工作区文件 fsync", "文件端口不支持安全跨根移动",
        "清理目标不是普通节点", "清理目标不能是符号链接", "私有元数据不支持fsync", "私有元数据目录不能是符号链接", "私有元数据目录无效", "私有工作区元数据目录在打开期间发生替换",
        "私有工作区元数据缺少安全目录能力", "私有工作区元数据过大", "私有根身份与旧标记冲突", "私有根身份并发记录冲突", "私有根身份记录冲突",
        "会话工作区根为符号链接", "会话工作区根不在应用专用父目录或类型无效", "会话工作区根匹配多个受信父目录",
        "会话工作区根使用备份保留名称", "会话工作区根在路径核验期间发生变化", "会话工作区根相对路径与解析结果不一致",
        "受信路径祖先包含可替换的符号链接", "删除 stage 目录不可为符号链接",
        "journal 备份恢复容器名无效", "journal source 使用备份保留名称", "未配置备份恢复父目录",
        "备份恢复父目录无效", "备份恢复尚未完成，拒绝访问恢复容器", "journal 备份恢复容器无效或未通过所有权核验",
        "journal 引用未登记的工作区父目录", "附加工作区父目录无效", "附加工作区父目录与受保护目录冲突",
        "附加工作区父目录存在重复绑定", "journal 源路径命名空间无效", "journal 源路径层级无效",
        "journal source 使用无效或保留目录名", "工作区根并非当前会话唯一所有", "会话与根记录的物理路径不一致",
    )
    /** 系统调用失败只保留函数名、errno 与系统描述，不含路径。 */
    private val errnoMessage = Regex("[A-Za-z_][A-Za-z0-9_]{0,40} failed: E[A-Z0-9]{1,15} \\([A-Za-z ,'-]{1,60}\\)")
    private val exceptionTypes = setOf(
        "Throwable", "Exception", "RuntimeException", "IllegalStateException", "IllegalArgumentException",
        "UnsupportedOperationException", "SecurityException", "IOException", "FileNotFoundException",
        "EOFException", "SocketException", "SocketTimeoutException", "UnknownHostException",
        "TimeoutException", "CancellationException", "TimeoutCancellationException", "SQLiteException",
        "SQLiteDatabaseCorruptException", "OutOfMemoryError", "AssertionError", "LinkageError",
        "NoSuchMethodError", "NoSuchFieldError", "NoClassDefFoundError", "IncompatibleClassChangeError",
        "AbstractMethodError", "IllegalAccessError", "InstantiationError", "BootstrapMethodError",
        "VerifyError", "UnsatisfiedLinkError", "ClassFormatError", "UnsupportedClassVersionError",
        "ExceptionInInitializerError", "ClassCircularityError",
        "WorkspaceMutationRecoveryException", "BackupStartupException", "BackupValidationException",
        "StartupCriticalRecoveryException", "StartupIsolationException",
        "SnapshotPublicationUncertainException", "SnapshotStagingRetainedException",
        "ErrnoException", "FileAlreadyExistsException", "NoSuchFileException", "AccessDeniedException",
        "FileSystemException", "ExternalFolderException",
    )
    private val startupSteps = setOf(
        "DUAL_DATABASE", "BACKUP_RESTORE", "WRITER_INITIALIZATION", "WORKSPACE_INVENTORY",
        "LEGACY_ADOPTION", "WORKSPACE_JOURNAL", "SESSION_JOURNAL", "TOMBSTONES", "TOOL_LEDGER",
        "VECTOR_QUEUE", "BACKGROUND_JOBS", "HEADLESS_INTERACTIONS", "SCHEDULED_TASKS", "MODEL_CATALOG",
        "MEMORY_CLEANUP",
    )
    private val scopeKinds = setOf("GLOBAL", "WORKSPACE_ROOT", "SESSION", "SUBSYSTEM")
    private val safeIdentifiers = startupSteps + scopeKinds + setOf(
        "application", "WORKSPACE_RECOVERY", "WorkspaceJournal", "ToolLedger", "BackupStartupRecovery",
        "SessionMountNormalization", "SystemTriggerResume", "SystemTriggerNotification",
        "VectorizationQueue.handoff", "VectorizationQueue.resumeAfterHandoff", "VectorQueue.processNext",
        "WorkspaceCommand.clearMarker", "WorkspaceCommand.reconcile", "WorkspaceCommand.recover",
        "WorkspaceCommand.afterDelete", "WorkspaceCommand.publishIndex", "WorkspaceDelete.afterCommitted",
        "WorkspaceRecycle.afterCommitted", "WorkspaceRestore.afterCommitted", "WorkspaceCreate.cleanupOwnership",
        "SessionListViewModel.loadSessions", "SessionListViewModel", "SessionDeletion", "DesktopSessionDeletion",
    )
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val reference = Regex("ref-[0-9a-f]{16}")
    private val className = Regex("com\\.promenar\\.infinity\\.[A-Za-z_$][A-Za-z0-9_.$]{0,175}")
    private val methodName = Regex("(?:[A-Za-z_$][A-Za-z0-9_$-]{0,95}|<init>|<clinit>)")
    private val sourceName = Regex("[A-Za-z_$][A-Za-z0-9_$.-]{0,95}\\.(?:kt|java)")
    private val storedFrame = Regex("(.+)\\.([^.(]+)\\(([^:()]+):(\\d{1,10})\\)")
    private val issueLine = Regex(
        "issue=(\\S{1,240}) type=(\\S{1,80}) severity=(\\S{1,40}) scope=(\\S{1,160}) " +
            "step=(\\S{1,80}) summary=(.{0,240}) actions=(\\S{1,40}) occurredAt=(\\d{1,19})",
    )

    fun redact(text: String): String = when {
        text in safeMessages -> text
        safeSummary(text) != null -> text
        else -> OMITTED
    }

    fun summary(error: Throwable): String {
        val type = exceptionType(error)
        val message = error.message?.takeIf { it.length <= 240 }?.let(SensitiveDataRedactor::redactMessage)
        val safeMessage = when {
            message in safeMessages -> message
            message != null && errnoMessage.matches(message) -> message
            message != null -> safeSummary(message)?.substringAfter(": ") ?: OMITTED
            else -> OMITTED
        }
        return "$type: $safeMessage"
    }

    /** 内部范围标识保留既有 UUID；未知值只保留稳定关联码。 */
    fun safeIdentifier(value: String): String {
        if (isSafeIdentifier(value)) return value
        return referenceFor(value)
    }

    // 只有显式登记的事件和标量字段会从来源进入诊断流。
    private val llmFields = keys("sessionId providerId modelId httpStatus firstTokenMs elapsedMs finishReason failureCode retryAfterSec attempt")
    private val toolFields = keys("sessionId messageId callId toolName runMode approvalOutcome status errorCode elapsedMs")
    private val processFields = keys("sessionId exitCode timedOut elapsedMs")
    private val structuredFields = mapOf(
        "app.uncaught" to keys("exception"),
        SYNC_FAILURE_EVENT to keys("stage code backupReason backupDetail exception rule cause"),
        "realtime_sync.event" to keys("action peerPrefix lane outcome lanInterface errorCode appliedSeq pairedCount nearbyCount cleanedCount"),
        "llm.route" to keys("sessionId providerId protocol sessionHeaderInjected sessionHeaderName"),
        "llm.complete" to llmFields,
        "llm.error" to llmFields,
        "tool.start" to toolFields,
        "tool.approval" to toolFields,
        "tool.end" to toolFields,
        "linux.exec_start" to processFields,
        "linux.exec_end" to processFields,
        "linux.reconcile" to keys("sessionId elapsedMs"),
        "job.start" to keys("sessionId runner background maxRuntimeMinutes foregroundState"),
        "job.end" to keys("sessionId runner state exitCode timedOut stoppedByUser killedExternally memoryPressureCancelled forkEnosys peakMemoryMb maxRuntimeMinutes elapsedMs"),
        "file.op" to keys("sessionId toolName routeKind status errorCode"),
        "schedule.callback_failure" to keys("taskId stage exception cause"),
        "composer_queue.corrupt" to keys("discarded"),
        "composer_queue.image_cleanup_failed" to keys("operation"),
        "composer_queue.pause_failed" to keys("reason"),
        "context.project_rules_read_failed" to keys("reason"),
        "generation.cleanup_timeout" to keys("sessionId stage elapsedMs"),
        "generation.completed" to keys("sessionId"),
        "generation.empty_reply_retry" to keys("sessionId"),
        "generation.failed" to keys("sessionId code elapsedMs retryable providerId"),
        "generation.latency" to keys("sessionId traceId messageId targetId attempt stage elapsedMs monotonicMs chars index"),
        "generation.presentation_first_text" to keys("sessionId traceId messageId elapsedMs monotonicMs chars"),
        "generation.runtime_handoff" to keys("fromPlatform toPlatform fromRunMode toRunMode deviceChanged"),
        "generation.send_accepted" to keys("sessionId traceId messageId monotonicMs"),
        "generation.local_context_overflow" to keys("sessionId messageId promptTokens requiredTokens contextSize imageCount"),
        "generation.stream_retry" to keys("sessionId providerId code elapsedMs attempt retry_after_s"),
        "generation.tool_budget_exhausted" to keys("sessionId rounds calls"),
        "generation.user_attachment_save_failed" to keys("sessionId messageId"),
        "interaction.submission" to keys("stage kind elapsedMs monotonicMs traceId"),
        "production_review.callback_failed" to keys("delivered"),
        "production_review.queue_maintenance_failed" to emptySet(),
        "production_review.receipt_failed" to emptySet(),
        "production_review.receipt_query_failed" to emptySet(),
        "production_review.reconcile_failed" to emptySet(),
        "recording.capture_backlog" to keys("lag_ms max_backlog_ms audio_ms"),
        "recording.decode" to keys("audio_ms beam_search decode_ms hotword_count backend language"),
        "recording.draft_batch" to keys("index elapsed_ms points segments start_audio_ms segment_end_ms first_output_ms"),
        "recording.draft_start" to keys("segments backend language duration_ms"),
        "recording.model_error" to keys("cause code kind backend"),
        "recording.organization_failed" to keys("cause stage kind"),
        "recording.scheduler_failed" to keys("cause"),
        "recording.summary_ready" to keys("segments duration_ms"),
        "theater.message_operation" to keys("sessionId operation status headRevision"),
        "theater.sync_turn" to keys("sessionId operation segmentCount publicCount privateCount narratorCount hasWorldSettlement outcome"),
        "theater.host_retry" to keys("sessionId stage attempt failureCode delayMs"),
        "theater.host_round" to keys("sessionId stage round elapsedMs toolCallCount completed textOnly"),
        "theater.host_tool_result" to keys("sessionId stage round toolName outcome reasonCode acceptedActions droppedActions"),
        "theater.host_outcome" to keys("sessionId stage requests repairs outcome reasonCode"),
        "session.delete" to keys("sessionId targetId deleted retentionMode outcome errorCode elapsedMs"),
        "mutation_refresh_failed" to keys("sessionId targetId cause reason"),
        "write_failed" to keys("sessionId targetId cause reason"),
        "user_attachment.workspace_store_failed" to keys("sessionId reason cause storage_reason"),
        "workspace.external_legacy_migration_failed" to keys("reason cause"),
        "workspace.identity_baseline_discarded" to keys("reason"),
        "workspace.real_path_move_copy_fallback" to keys("errno handle_errno path_attempted path_errno same_directory"),
        "workspace.real_path_move_path_retry" to keys("errno handle_errno path_attempted path_errno same_directory"),
        "workspace.real_path_root_unavailable" to keys("errno kind component_count component_index"),
        "backup_operation_failed" to keys("phase error reason causes"),
    )
    private val correlationFields = keys("sessionId messageId callId traceId taskId targetId")
    private val numericFields = keys(
        "httpStatus firstTokenMs elapsedMs retryAfterSec attempt exitCode maxRuntimeMinutes elapsed_ms duration_ms decode_ms headRevision " +
            "audio_ms monotonicMs chars index calls rounds lag_ms max_backlog_ms hotword_count points segments " +
            "start_audio_ms segment_end_ms first_output_ms errno handle_errno path_errno component_count component_index peakMemoryMb " +
            "promptTokens requiredTokens contextSize imageCount",
    )
    private val booleanFields = keys("sessionHeaderInjected timedOut retryable discarded delivered deleted path_attempted same_directory beam_search background stoppedByUser killedExternally memoryPressureCancelled forkEnosys")
    private val plainPathName = Regex("""[^/\\\s]{1,100}\.[A-Za-z0-9]{1,12}""")
    private val safeLedgerErrors = setOf(
        "用户拒绝工具执行", "目标授权无效", "工具执行失败", "工具调用预检失败", "工具执行已拒绝。",
    )
    private val credential = Regex(
        """(?i)(?:\b(?:bearer|basic)\s+\S|(?<![A-Za-z0-9])(?:sk-|gh[pousr]_|github_pat_|xox[baprs]-|AIza|AKIA|eyJ[A-Za-z0-9_-]+\.)[A-Za-z0-9_./-]+|-----BEGIN [A-Z ]*PRIVATE KEY-----|(?:[?&#]|\b)(?:[\w-]*(?:token|password|secret|api[_-]?key)|authorization|cookie|credential|signature)\s*[:=]|(?<!:)[^:@\s/]+:[^:@\s/]+@[A-Za-z0-9.-]+|://)""",
    )
    private val credentialKeyNeedles = arrayOf(
        "token", "password", "secret", "key", "authorization", "cookie", "credential", "signature",
    )
    private val structuralKeys = keys("depth offset limit startLine endLine")
    private val sensitiveArgNames = mapOf(
        "authorization" to "authorization", "cookie" to "cookie", "apikey" to "apiKey",
        "token" to "token", "accesstoken" to "accessToken", "refreshtoken" to "refreshToken",
        "password" to "password", "secret" to "secret", "privatekey" to "privateKey",
        "content" to "content", "prompt" to "prompt", "command" to "command",
        "body" to "body", "url" to "url", "headers" to "headers", "key" to "key",
    )

    internal fun isStructuredEvent(event: String): Boolean = event in structuredFields

    internal fun isTheaterEvent(event: String): Boolean =
        event == "theater.message_operation" || event == "theater.sync_turn" || event in theaterHostEvents

    internal fun diagnosticFieldNames(event: String): Set<String> = structuredFields[event].orEmpty()

    internal fun isCorrelationField(key: String): Boolean = key in correlationFields

    internal fun projectStructuredFields(
        event: String, fields: Map<String, JsonElement>, projected: Boolean = false,
    ): JsonObject = buildJsonObject {
        val allowed = if (event == "app.exception") setOf("sessionId") else diagnosticFieldNames(event)
        val hideRevision = event == "theater.message_operation" &&
            fields["operation"]?.let { it == JsonPrimitive("SWITCH_BRANCH") || it == JsonPrimitive("RETRY_FAILED_TURN") } == true
        for (key in allowed) {
            // 原始头修订可能反映隐藏分轨提交，切分支事件只保留操作结果。
            if (hideRevision && key == "headRevision") continue
            val value = fields[key] as? JsonPrimitive ?: continue
            val safe = when {
                event == SYNC_FAILURE_EVENT -> syncFailureField(key, value)
                event == "realtime_sync.event" -> realtimeSyncField(key, value)
                event == "generation.runtime_handoff" -> runtimeHandoffField(key, value)
                event in theaterHostEvents -> theaterHostField(event, key, value, projected, fields["stage"] as? JsonPrimitive)
                event == "theater.sync_turn" -> theaterSyncTurnField(key, value, projected)
                value == JsonNull -> value
                key in numericFields -> value.longOrNull?.takeIf { validNumber(key, it) }?.let(::JsonPrimitive)
                key in booleanFields -> value.booleanOrNull?.let(::JsonPrimitive)
                !value.isString -> null
                key in correlationFields -> JsonPrimitive(
                    if (projected) resolveReference(value.content) else correlationId(value.content),
                )
                event == "theater.message_operation" && key == "operation" -> value.takeIf {
                    it.content in theaterMessageOperations
                }
                event == "theater.message_operation" && key == "status" -> value.takeIf {
                    it.content in theaterMessageStatuses
                }
                key == "sessionHeaderName" -> JsonPrimitive(
                    safeLabel(value.content)?.takeIf(::isHeaderName) ?: "[omitted]",
                )
                else -> JsonPrimitive(safeLabel(value.content) ?: "[omitted]")
            }
            if (safe != null) put(key, safe)
        }
    }

    private fun runtimeHandoffField(key: String, value: JsonPrimitive): JsonPrimitive? = when (key) {
        "fromPlatform", "toPlatform" -> value.takeIf { it.isString && (it.content == "android" || it.content == "macos") }
        "fromRunMode", "toRunMode" -> value.takeIf {
            it.isString && (it.content == "linux" || it.content == "builtin" || it.content == "desktop_seatbelt")
        }
        "deviceChanged" -> value.takeUnless { it.isString }?.booleanOrNull?.let(::JsonPrimitive)
        else -> null
    }

    private val realtimeActions = setOf(
        "启动", "停止", "启动失败", "运行失败", "恢复交接失败", "全局凭据策略", "对端凭据策略",
        "暂停对端", "恢复对端", "撤销", "收到撤销", "撤销通知未送达", "本机变更捕获失败",
        "同步维护失败", "建链失败", "发布局域网服务", "局域网服务发布失败", "发现变化", "局域网服务发现失败",
        "清除旧版同步私有根引用", "清理跨端遗留外部工作区",
        "等待配对确认", "配对激活", "配对失败", "复制链路已建立", "复制链路中断", "确认", "增量", "基准",
    )
    private val realtimePeerPrefix = Regex("[0-9a-f]{8}")
    private val realtimeInterfaceName = Regex("[A-Za-z0-9._-]{1,64}")
    private val realtimeErrors = setOf(
        "SYNC_START_FAILED", "SYNC_RUNTIME_FAILED", "SYNC_RESTORE_HANDOFF_FAILED", "SYNC_CAPTURE_FAILED",
        "SYNC_MAINTENANCE_FAILED", "SYNC_CONNECT_FAILED", "SYNC_PUBLISH_FAILED", "SYNC_DISCOVERY_FAILED",
        "SYNC_PAIRING_FAILED", "SYNC_LINK_FAILED", "SYNC_REVOKE_NOTIFY_FAILED",
    )

    private fun realtimeSyncField(key: String, value: JsonPrimitive): JsonPrimitive? {
        val text = value.content
        return when (key) {
            "action" -> value.takeIf { it.isString && text in realtimeActions }
            "peerPrefix" -> value.takeIf { it.isString && realtimePeerPrefix.matches(text) }
            "lane" -> value.takeIf { it.isString && (text == "DATA" || text == "SECRET") }
            "outcome" -> value.takeIf { it.isString && (text == "成功" || text == "失败" || text == "开启" || text == "关闭") }
            "lanInterface" -> value.takeIf { it.isString && realtimeInterfaceName.matches(text) && safeLabel(text) == text }
            "errorCode" -> value.takeIf { it.isString && text in realtimeErrors }
            "appliedSeq", "pairedCount", "nearbyCount", "cleanedCount" -> value.longOrNull?.takeIf { it >= 0 }?.let(::JsonPrimitive)
            else -> null
        }
    }

    private val syncErrorNames = SyncError.entries.mapTo(hashSetOf()) { it.name }
    private val syncBackupReasons = BackupFailureReason.entries.mapTo(hashSetOf("-")) { it.name }
    private val syncBackupDetails = BackupFailureDetail.entries.mapTo(hashSetOf("-")) { it.name }

    private fun syncFailureField(key: String, value: JsonPrimitive): JsonPrimitive? {
        if (!value.isString) return null
        return when (key) {
            "stage" -> value.takeIf { it.content in syncFailureStages }
            "code" -> value.takeIf { it.content in syncErrorNames }
            "backupReason" -> value.takeIf { it.content in syncBackupReasons }
            "backupDetail" -> value.takeIf { it.content in syncBackupDetails }
            "exception", "cause" -> JsonPrimitive(syncExceptionLabel(value.content))
            "rule" -> JsonPrimitive(syncBackupRule(value.content))
            else -> null
        }
    }

    private val theaterMessageOperations = setOf(
        "DELETE_MESSAGE", "EDIT_MESSAGE", "REGENERATE_PLAYER", "EDIT_REGENERATE_PLAYER", "SETTLE_WORLD", "PRIVATE_WORLD",
        "NARRATOR_ADVANCE", "REROLL", "COMPACT_CONTEXT", "RETRY_FAILED_TURN", "RENAME_ROOM", "UPDATE_ROOM_CONFIG", "PLAYER", "SWITCH_BRANCH", "CONTINUE_STORY",
        "MOVE_STATE_TO_PLAYER", "UPDATE_STATE_VISIBILITY", "COMPACT_CHARACTER_CONTEXT",
        "ADD_STATE_FIELD", "UPDATE_STATE_FIELD", "DELETE_STATE_FIELD", "REORDER_STATE_FIELD",
    )
    private val theaterMessageStatuses = setOf("COMPLETED", "FAILED", "CANCELLED", "BUSY", "REJECTED", "INSUFFICIENT_MESSAGES")
    private val theaterSyncTurnOperations = StorySyncOperation.entries.mapTo(hashSetOf()) { it.name }
    private val theaterSyncTurnOutcomes = setOf("COMPLETED", "FAILED", "CANCELLED", "BUSY", "REJECTED", "STALE_RUN", "REPLAYED")
    private val theaterHostEvents = setOf("theater.host_round", "theater.host_tool_result", "theater.host_outcome", "theater.host_retry")
    private val theaterRetryFailures = setOf("NETWORK", "TIMEOUT", "RATE_LIMIT", "SERVER", "UNKNOWN", "STREAM_PROTOCOL")
    private val theaterStages = StoryLiveStage.entries.associateBy { it.name }
    private val theaterTools = setOf(
        "roll_dice", "propose_next_speakers", "set_actor_presence", "state_define",
        "state_update", "state_remove", "propose_player_choices", "submit_host_settlement",
        "state_get", "get_actor_presence", "set_expression", "generate_video",
        "propose_stage_media", "set_active_scene",
    )
    private val theaterToolOutcomes = StoryToolOutcome.entries.mapTo(hashSetOf()) { it.name }
    private val theaterToolReasons = StoryToolCode.entries.mapTo(hashSetOf()) { it.name }
    private val theaterHostOutcomes = StoryHostOutcome.entries.mapTo(hashSetOf()) { it.name }
    private val theaterHostReasons = buildSet {
        StoryHostEnd.entries.forEach { add(it.name) }
        StoryHostFailure.entries.forEach { add(it.name) }
        StoryStageSuccess.entries.forEach { add(it.name) }
    }

    internal fun theaterToolName(name: String): String = name.takeIf { it in theaterTools } ?: "UNKNOWN_TOOL"

    private fun theaterSyncTurnField(key: String, value: JsonPrimitive, projected: Boolean): JsonPrimitive? {
        if (value == JsonNull) return null
        return when (key) {
            "sessionId" -> value.takeIf { it.isString && it.content.isNotBlank() }?.let {
                JsonPrimitive(if (projected) resolveReference(it.content) else correlationId(it.content))
            }
            "operation" -> value.takeIf { it.isString && it.content in theaterSyncTurnOperations }
            "outcome" -> value.takeIf { it.isString && it.content in theaterSyncTurnOutcomes }
            "segmentCount", "publicCount", "privateCount", "narratorCount" ->
                value.longOrNull?.takeIf { !value.isString && it in 0L..Int.MAX_VALUE.toLong() }?.let(::JsonPrimitive)
            "hasWorldSettlement" -> value.booleanOrNull?.takeIf { !value.isString }?.let(::JsonPrimitive)
            else -> null
        }
    }

    private fun theaterHostField(
        event: String, key: String, value: JsonPrimitive, projected: Boolean, stage: JsonPrimitive?,
    ): JsonPrimitive? {
        if (value == JsonNull) return null
        fun label(allowed: Set<String>) = value.takeIf { it.isString && it.content in allowed }
        fun number(bounds: LongRange) = value.longOrNull?.takeIf { !value.isString && it in bounds }?.let(::JsonPrimitive)
        val toolResult = event == "theater.host_tool_result"
        val stageName = stage?.takeIf { it.isString }?.content
        val requestLimit = (theaterStages[stageName]?.traceRequestLimit ?: 0).toLong()
        return when (key) {
            "sessionId" -> value.takeIf { it.isString && it.content.isNotBlank() }?.let {
                JsonPrimitive(if (projected) resolveReference(it.content) else correlationId(it.content))
            }
            "stage" -> label(theaterStages.keys)
            "attempt" -> number(1L..2L)
            "delayMs" -> number(1_000L..15_000L)
            "failureCode" -> label(theaterRetryFailures)
            "round" -> number(1L..requestLimit)
            "requests" -> number(0L..requestLimit)
            "repairs" -> number(0L..STORY_HOST_REPAIR_LIMIT.toLong())
            "toolCallCount" -> number(0L..STORY_MAX_TOOLS_PER_ROUND.toLong())
            "acceptedActions", "droppedActions" -> number(0L..STORY_MAX_TOOLS_PER_ROUND.toLong())
                ?.takeIf { toolResult && stageName == StoryLiveStage.HOST_SETTLEMENT.name }
            "elapsedMs" -> number(0L..1_000_000_000_000L)
            "completed", "textOnly" -> value.booleanOrNull?.takeIf { !value.isString }?.let(::JsonPrimitive)
            "toolName" -> if (value.isString) JsonPrimitive(theaterToolName(value.content)) else null
            "outcome" -> label(if (toolResult) theaterToolOutcomes else theaterHostOutcomes)
            "reasonCode" -> label(if (toolResult) theaterToolReasons else theaterHostReasons)
            else -> null
        }
    }

    private fun validNumber(key: String, value: Long): Boolean = when (key) {
        "httpStatus" -> value in 100..599
        "exitCode" -> value in -1..255
        "attempt" -> value in 0..1_000
        "retryAfterSec" -> value in 0..Int.MAX_VALUE.toLong()
        else -> value in 0..1_000_000_000_000L
    }

    internal fun isReference(value: String): Boolean {
        if (value.length != 37 || !value.startsWith("~ref-")) return false
        for (i in 5 until 37) {
            val c = value[i]
            if (c !in '0'..'9' && c !in 'a'..'f') return false
        }
        return true
    }

    internal fun resolveReference(value: String): String = if (isReference(value)) value else correlationId(value)

    internal fun correlationId(value: String): String =
        safeLabel(value)?.takeUnless { it.startsWith("~ref-") } ?: "~" + referenceFor(value, 16)

    internal fun safeLabel(value: String): String? {
        if (!isLabel(value) || value[0] == '/' || containsCredential(value) || isPlainCredential(value)) return null
        if (SensitiveDataRedactor.redactSecretsOnly(value) != value) return null
        val redacted = SensitiveDataRedactor.redactMessage(value)
        return if (redacted === value || isLabel(redacted)) redacted else null
    }

    private fun isLabel(value: String): Boolean {
        val len = value.length
        if (len !in 1..160) return false
        for (i in 0 until len) {
            val c = value[i]
            val valid = c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
                c == '_' || c == '.' || c == ':' || c == '@' || c == '+' ||
                c == '>' || c == '/' || c == '~' || c == '-'
            if (!valid) return false
        }
        return true
    }

    private fun isPlainCredential(value: String): Boolean {
        val len = value.length
        if (len < 10) return false
        var allDigits = true
        for (i in 0 until len) {
            val c = value[i]
            if (c in '0'..'9') continue
            allDigits = false
            if (len < 32 || (c !in 'A'..'Z' && c !in 'a'..'z' && c != '_')) return false
        }
        return allDigits || len >= 32
    }

    private fun isHeaderName(value: String): Boolean {
        val len = value.length
        if (len !in 1..64) return false
        val first = value[0]
        if (first !in 'A'..'Z' && first !in 'a'..'z') return false
        for (i in 1 until len) {
            val c = value[i]
            if (c !in 'A'..'Z' && c !in 'a'..'z' && c !in '0'..'9' && c != '-') return false
        }
        return true
    }

    private fun isTraceMode(value: String): Boolean {
        val len = value.length
        if (len !in 1..32) return false
        val first = value[0]
        if (first !in 'A'..'Z' && first !in 'a'..'z') return false
        for (i in 1 until len) {
            val c = value[i]
            if (c !in 'A'..'Z' && c !in 'a'..'z' && c !in '0'..'9' && c != '_' && c != '-') return false
        }
        return true
    }

    /** 对 credential 的 6 个不区分大小写分支做零分配必要条件预检，完全等价无漏检。 */
    private fun containsCredential(value: String): Boolean {
        if (!mayContainCredential(value)) return false
        return credential.containsMatchIn(value)
    }

    private fun mayContainCredential(value: String): Boolean {
        if (value.length < 3) return false
        var hasColon = false
        var hasEquals = false
        var hasAt = false
        var hasWhitespace = false
        var dashRun = 0
        var hasFiveDashes = false
        for (i in value.indices) {
            val c = value[i]
            when (c) {
                ':' -> hasColon = true
                '=' -> hasEquals = true
                '@' -> hasAt = true
            }
            if (c == '-') {
                dashRun++
                if (dashRun == 5) hasFiveDashes = true
            } else {
                dashRun = 0
            }
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\u000B' || c == '\u000C' || (c.code >= 0x7F && c.isWhitespace())) {
                hasWhitespace = true
            }
        }
        if (hasColon) {
            if (value.indexOf("://") >= 0) return true
            if (hasAt) return true
        }
        if ((hasColon || hasEquals) && SensitiveDataRedactor.containsAnyAsciiIgnoreCase(value, credentialKeyNeedles)) {
            return true
        }
        if (hasWhitespace && value.length >= 7 &&
            (SensitiveDataRedactor.containsAsciiIgnoreCase(value, "bearer") || SensitiveDataRedactor.containsAsciiIgnoreCase(value, "basic"))
        ) {
            return true
        }
        if (hasFiveDashes && value.length >= 26 && SensitiveDataRedactor.containsAsciiIgnoreCase(value, "-----begin")) {
            return true
        }
        return SensitiveDataRedactor.mayContainPrefixedSecret(value)
    }

    internal fun toolArgumentSummary(arguments: JsonObject): JsonObject = buildJsonObject {
        for ((key, value) in arguments) {
            val sensitiveKey = sensitiveArgNames[key.lowercase().replace("_", "").replace("-", "")]
            when {
                sensitiveKey != null -> put(sensitiveKey, "[omitted]")
                key == "path" && value is JsonPrimitive && value.isString -> put(key, safePath(value.content))
                key == "mode" && value is JsonPrimitive && value.isString ->
                    put(key, safeLabel(value.content)?.takeIf(::isTraceMode) ?: "[omitted]")
                key in structuralKeys && value is JsonPrimitive ->
                    value.content.toLongOrNull()?.let { put(key, it) }
            }
        }
    }

    internal fun traceTitle(title: String, sessionId: String): String {
        if (title.isBlank()) return ""
        if (title == "New Chat" || title == "新对话") return title
        // 会话标题可能直接取自用户首条消息。自定义标题只保留稳定摘要。
        return "会话 ${referenceFor(sessionId).takeLast(8)}"
    }

    internal fun traceError(error: String): String {
        // 账本错误可能包含命令输出或消息正文，只保留已知错误描述。
        val firstLine = error.lineSequence().firstOrNull().orEmpty().take(240)
        val redacted = SensitiveDataRedactor.redactMessage(firstLine)
        return if (redacted in safeLedgerErrors) redacted else redact(redacted)
    }

    private fun safePath(path: String): String {
        if (path.length > 16_384 || path.any { it.isISOControl() || it in "?#" } ||
            containsCredential(path) ||
            SensitiveDataRedactor.isSensitivePath(path) || SensitiveDataRedactor.redactSecretsOnly(path) != path
        ) return "[omitted]"
        if (path !in setOf(".", "..") && '/' !in path && '\\' !in path && !plainPathName.matches(path)) {
            return "[omitted]"
        }
        if (path.split('/', '\\').any { isPlainCredential(it.substringBeforeLast('.')) }) return "[omitted]"
        val redacted = SensitiveDataRedactor.redactMessage(path)
        return redacted.substring(0, redacted.offsetByCodePoints(0, minOf(160, redacted.codePointCount(0, redacted.length))))
    }

    private fun keys(names: String): Set<String> = names.split(' ').toSet()

    private fun referenceFor(value: String, bytes: Int = 8): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return "ref-" + digest.take(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    internal fun snapshot(step: String, error: Throwable, scopeKind: String? = null, scopeId: String? = null): DiagnosticEvent = DiagnosticEvent(
        timestamp = System.currentTimeMillis(),
        step = step.takeIf { it in safeIdentifiers } ?: referenceFor(step),
        exceptionType = exceptionType(error),
        summary = summary(error),
        frames = appFrames(error, 8),
        scopeKind = scopeKind?.takeIf { it in scopeKinds },
        scopeId = scopeId?.takeIf { scopeKind in scopeKinds }?.let(::safeIdentifier),
        causes = causeChain(error).map { cause ->
            DiagnosticCause(exceptionType(cause), summary(cause), appFrames(cause, MAX_CAUSE_FRAMES))
        },
    )

    /** 外层恢复器常把原因包装成统一异常；保留有限的 cause 链才能定位真正失败的检查。 */
    private fun causeChain(error: Throwable): List<Throwable> {
        val seen = mutableSetOf<Throwable>(error)
        return generateSequence(error.cause) { it.cause }.takeWhile { seen.add(it) }.take(MAX_CAUSES).toList()
    }

    private fun appFrames(error: Throwable, limit: Int): List<String> =
        error.stackTrace.asSequence().filter { it.className.startsWith(APP_PACKAGE) }
            .mapNotNull { frame -> safeFrame(frame.className, frame.methodName, frame.fileName, frame.lineNumber) }
            .take(limit).toList()

    private fun sanitizeFrames(frames: List<String>, limit: Int): List<String> =
        frames.asSequence().take(limit).mapNotNull { value ->
            if (value.length > 320) return@mapNotNull null
            val match = storedFrame.matchEntire(value) ?: return@mapNotNull null
            val (clazz, method, source, line) = match.destructured
            safeFrame(clazz, method, source.takeUnless { it == "<source>" }, line.toIntOrNull() ?: 0)
        }.toList()

    internal fun sanitize(event: DiagnosticEvent): DiagnosticEvent = event.copy(
        timestamp = event.timestamp.coerceAtLeast(0),
        step = event.step.takeIf { it in safeIdentifiers || reference.matches(it) } ?: referenceFor(event.step),
        exceptionType = event.exceptionType.takeIf { it in exceptionTypes } ?: "Throwable",
        summary = safeSummary(event.summary) ?: OMITTED,
        scopeKind = event.scopeKind?.takeIf { it in scopeKinds },
        scopeId = event.scopeId?.takeIf { event.scopeKind in scopeKinds }?.let(::safeIdentifier),
        frames = sanitizeFrames(event.frames, 8),
        causes = event.causes.take(MAX_CAUSES).map { cause ->
            DiagnosticCause(
                exceptionType = cause.exceptionType.takeIf { it in exceptionTypes } ?: "Throwable",
                summary = safeSummary(cause.summary) ?: OMITTED,
                frames = sanitizeFrames(cause.frames, MAX_CAUSE_FRAMES),
            )
        },
    )

    internal fun sanitizeIssueSummary(text: String): String {
        if (text.isBlank()) return "无启动问题"
        return text.lineSequence().joinToString("\n") { line ->
            val match = if (line.length <= 1_200) issueLine.matchEntire(line) else null
            if (match == null) return@joinToString OMITTED
            val values = match.groupValues
            val id = safeIssueId(values[1])
            val type = values[2].takeIf { it in startupSteps } ?: OMITTED
            val severity = values[3].takeIf { it == "BLOCKING" || it == "ISOLATED" } ?: OMITTED
            val scope = safeIdentifier(values[4])
            val step = values[5].takeIf { it in startupSteps } ?: OMITTED
            val summary = safeSummary(values[6]) ?: OMITTED
            val actions = values[7].split(',').distinct().takeIf { items ->
                items.isNotEmpty() && items.all { it == "RETRY" || it == "ABANDON" }
            }?.joinToString(",") ?: OMITTED
            val occurredAt = values[8].toLongOrNull()?.toString() ?: "0"
            "issue=$id type=$type severity=$severity scope=$scope step=$step summary=$summary " +
                "actions=$actions occurredAt=$occurredAt"
        }
    }

    private fun safeIssueId(value: String): String {
        if (uuid.matches(value)) return value
        val parts = value.split(':')
        return value.takeIf {
            parts.size == 3 && parts[0] in startupSteps && parts[1] in scopeKinds && isSafeIdentifier(parts[2])
        } ?: OMITTED
    }

    private fun isSafeIdentifier(value: String): Boolean =
        value in safeIdentifiers || uuid.matches(value) || reference.matches(value)

    private fun safeSummary(value: String): String? {
        if (value.length > 240 || SensitiveDataRedactor.redactMessage(value) != value) return null
        val separator = value.indexOf(": ")
        if (separator < 0 || value.substring(0, separator) !in exceptionTypes) return null
        val message = value.substring(separator + 2)
        return value.takeIf { message == OMITTED || message in safeMessages || errnoMessage.matches(message) }
    }

    private fun exceptionType(error: Throwable): String {
        val name = error.javaClass.simpleName
        if (name in exceptionTypes) return name
        return when (error) {
            is IllegalStateException -> "IllegalStateException"
            is IllegalArgumentException -> "IllegalArgumentException"
            is java.io.IOException -> "IOException"
            is SecurityException -> "SecurityException"
            is RuntimeException -> "RuntimeException"
            is Exception -> "Exception"
            is LinkageError -> "LinkageError"
            else -> "Throwable"
        }
    }

    private fun safeFrame(clazz: String, method: String, source: String?, line: Int): String? {
        if (clazz.length > 200 || !className.matches(clazz) || !methodName.matches(method) ||
            containsCredential(clazz) || containsCredential(method)
        ) return null
        val safeSource = source?.takeIf { sourceName.matches(it) && !containsCredential(it) } ?: "<source>"
        return "$clazz.$method($safeSource:${line.coerceAtLeast(0)})"
    }
}

@Serializable
internal data class DiagnosticEvent(
    val timestamp: Long,
    val step: String,
    val exceptionType: String,
    val summary: String,
    val frames: List<String>,
    val scopeKind: String? = null,
    val scopeId: String? = null,
    val causes: List<DiagnosticCause> = emptyList(),
)

@Serializable
internal data class DiagnosticCause(
    val exceptionType: String,
    val summary: String,
    val frames: List<String>,
)
