package com.promenar.infinity.ui.chat.diff

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.data.model.ApprovalCallIdentity
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.repository.WorkspaceLinePatchResult
import com.promenar.infinity.data.repository.applyWorkspaceLinePatch
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isUserSkills
import com.promenar.infinity.domain.agentconfig.AgentConfigOp
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.repository.PatchOperation
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_config_untitled_session
import com.promenar.infinity.resources.agent_config_value_off
import com.promenar.infinity.resources.agent_config_value_on
import com.promenar.infinity.resources.common_mode_workspace
import com.promenar.infinity.ui.chat.ApprovalPreview
import com.promenar.infinity.ui.chat.reasoningEffortLabel
import com.promenar.infinity.ui.common.LocalLabSandbox
import com.promenar.infinity.ui.common.diff.FileChangeKind
import com.promenar.infinity.ui.common.diff.FileDiffContent
import com.promenar.infinity.ui.common.diff.FileDiffLimits
import com.promenar.infinity.ui.common.diff.FileDiffModel
import com.promenar.infinity.ui.common.diff.splitDiffText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import org.jetbrains.compose.resources.stringResource

/** 平台侧制作项锁定审批预检载荷；Android 端直接映射为 `ProductionLockPreflight`。 */
expect class ApprovalProductionLockPreflight {
    val productionTitle: String
}

/** 平台侧 ComfyUI 固定字段覆写审批预检载荷；Android 端直接映射为 `ComfyFixedOverridePreflight`。 */
expect class ApprovalComfyFixedOverridePreflight {
    val workflowName: String
    val hostName: String
}

/** 审批卡的差异预览；为空时界面回退到参数文本片段。 */
@Immutable
sealed interface ApprovalDiffPreview {
    /** 写入、新建或补丁应用后的逐行差异。 */
    data class Diff(val model: FileDiffModel) : ApprovalDiffPreview

    /** 删除文件：只给出将删除的行数。 */
    data class Deletion(val lines: Int) : ApprovalDiffPreview

    /** `production_update` 涉及已锁定制作项：结构化前后差异与自动退回待审影响。 */
    data class ProductionLock(val preflight: ApprovalProductionLockPreflight) : ApprovalDiffPreview

    /**
     * `agents_write`：操作与对象、有变化的字段（旧值 → 新值）、提示词差异与影响说明。
     * [targetName] 为 Agent 名称或会话标题；新建会话时 [ownerAgentName] 为归属 Agent。
     * [promptDiff] 为空表示提示词未改；[sessionPrompt] 区分会话提示词与 Agent 提示词。
     */
    data class AgentConfig(
        val op: AgentConfigOp,
        val targetName: String,
        val ownerAgentName: String? = null,
        val isCurrentTarget: Boolean = false,
        val fields: List<FieldChange> = emptyList(),
        val promptDiff: FileDiffModel? = null,
        val sessionPrompt: Boolean = false,
        val impact: AgentConfigImpact,
        val reason: String = "",
    ) : ApprovalDiffPreview

    /** 模板审批展示节点类型、模型输入和有效通道能力的变化。 */
    data class ComfyTemplate(
        val templateName: String,
        val hostName: String,
        val isNew: Boolean,
        val reason: String,
        val addedNodeTypes: List<String>,
        val removedNodeTypes: List<String>,
        val modelChanges: List<FieldChange>,
        val capabilityChanges: List<FieldChange>,
    ) : ApprovalDiffPreview

    /** ComfyUI 工作流/提交器脚本管理审批（新增/更新/删除必经一次性审批）。 */
    data class ComfyManagement(
        val title: String,
        val hostName: String,
        val reason: String,
        val rows: List<Pair<String, String>>,
        val isDeletion: Boolean = false,
    ) : ApprovalDiffPreview

    /** ComfyUI 固定字段单次实验覆写审批（仅当偏离基线时触发，且仅当次生效）。 */
    data class ComfyFixedOverride(
        val preflight: ApprovalComfyFixedOverridePreflight,
        val contentSummary: String,
        val chainContextSummary: String? = null,
    ) : ApprovalDiffPreview
}

/** 审批卡字段表的一行；[key] 为工具字段键，[oldValue]/[newValue] 已格式化为显示文本，旧值为空表示新建。 */
@Immutable
data class FieldChange(val key: String, val oldValue: String?, val newValue: String?)

/** 审批卡的影响说明。 */
@Immutable
sealed interface AgentConfigImpact {
    /** 修改 Agent 提示词：影响全部 [sessionCount] 个会话，修改前的内容可在编辑页恢复。 */
    data class AgentPrompt(val agentName: String, val sessionCount: Int) : AgentConfigImpact
    /** 修改 Agent 其它字段：影响之后的轮次与新建会话的默认值。 */
    data class AgentFields(val agentName: String, val sessionCount: Int) : AgentConfigImpact
    data object NewAgent : AgentConfigImpact
    data object NewSession : AgentConfigImpact
    data object CurrentSession : AgentConfigImpact
    data object OtherSession : AgentConfigImpact
}

/**
 * 在组合之外为待审批的文件工具计算差异预览：
 * - `write_file`：当前内容 → 参数中的新内容；
 * - `create_file`：全部为新增，不读取文件；
 * - `patch_file`：当前内容 → 按补丁干运行（与执行时同一应用逻辑）后的内容；
 * - `delete_file`：只统计将删除的行数。
 *
 * 当前内容在 [Dispatchers.IO] 读取，私有工作区与 `/mnt` 挂载、自选目录工作区（rooted）都支持；
 * 差异在 [Dispatchers.Default] 计算。读取失败、二进制、目录、超过 [FileDiffLimits] 阈值或补丁无法应用时返回空。
 */
class ApprovalDiffPreviewLoader(
    private val workspace: IWorkspaceRepository,
    private val mounts: ExternalWorkspaceAccess?,
    private val limits: FileDiffLimits = FileDiffLimits.Default,
    private val privateReader: PrivateWorkspaceReader = PrivateWorkspaceReader.Default,
) {
    suspend fun load(
        toolName: String,
        args: JsonObject,
        sessionId: String,
        privateWorkspaceRootUuid: String?,
    ): ApprovalDiffPreview? = try {
        when (toolName) {
            "create_file" -> {
                val content = args.string("content").orEmpty()
                diff("", content, FileChangeKind.CREATED)
            }
            "write_file", "patch_file", "delete_file" -> loadExisting(toolName, args, sessionId, privateWorkspaceRootUuid)
            else -> null
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private suspend fun loadExisting(
        toolName: String,
        args: JsonObject,
        sessionId: String,
        privateWorkspaceRootUuid: String?,
    ): ApprovalDiffPreview? {
        val reader = reader(sessionId, privateWorkspaceRootUuid) ?: return null
        val uuid = args.string("uuid")?.trim()
        val path = if (uuid != null) reader.pathOf(uuid) ?: return null
            else args.string("path")?.let(::normalizePreviewToolPath) ?: return null
        val current = (reader.read(path).snapshot as? FileSnapshot.Text)?.text ?: return null
        return when (toolName) {
            "write_file" -> diff(current, args.string("content") ?: return null, FileChangeKind.MODIFIED)
            "patch_file" -> {
                val operations = (args["operations"] as? JsonArray)
                    ?.let(::parsePreviewPatchOperations)
                    ?.takeIf { it.isNotEmpty() }
                    ?: return null
                val patched = withContext(Dispatchers.Default) {
                    applyWorkspaceLinePatch(current, operations, fileUuid = "")
                } as? WorkspaceLinePatchResult.Applied ?: return null
                diff(current, patched.content, FileChangeKind.MODIFIED)
            }
            "delete_file" -> ApprovalDiffPreview.Deletion(withContext(Dispatchers.Default) { splitDiffText(current).lines.size })
            else -> null
        }
    }

    private suspend fun reader(sessionId: String, privateWorkspaceRootUuid: String?): WorkspaceSnapshotReader? {
        val workspaceMount = mounts?.workspaceMount(sessionId)
        val rooted = workspaceMount != null
        val rootUuid = workspaceMount?.let { ExternalMountPaths.uuid(it, "/") } ?: privateWorkspaceRootUuid
            ?: mounts?.visible(sessionId)?.firstOrNull { it.isUserSkills }?.let { ExternalMountPaths.uuid(it, "/") }
            ?: return null
        val namespace = mounts?.let { mountedWorkspaceNamespace(workspace, it, sessionId, rooted) } ?: workspace
        return WorkspaceSnapshotReader(namespace, workspace, mounts, sessionId, rootUuid, rooted, privateReader = privateReader)
    }

    /** 只有逐行差异可用时才给出预览；二进制与超阈值的摘要降级回退到文本片段。 */
    private suspend fun diff(oldText: String, newText: String, kind: FileChangeKind): ApprovalDiffPreview? =
        withContext(Dispatchers.Default) {
            val model = FileDiffModel.fromTexts(oldText, newText, changeKind = kind, limits = limits)
            if (model.content is FileDiffContent.Lines) ApprovalDiffPreview.Diff(model) else null
        }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)

    private fun normalizePreviewToolPath(raw: String): String {
        val segments = raw.trim().replace('\\', '/').split('/').filter { it.isNotEmpty() }
        return "/" + segments.joinToString("/")
    }

    private fun parsePreviewPatchOperations(raw: JsonArray): List<PatchOperation>? = raw.map { element ->
        val obj = element as? JsonObject ?: return null
        fun rawString(key: String): String? = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun rawInt(key: String): Int? = (obj[key] as? JsonPrimitive)?.intOrNull
        PatchOperation(
            action = rawString("action") ?: return null,
            startLine = rawInt("startLine"),
            endLine = rawInt("endLine"),
            afterLine = rawInt("afterLine"),
            newContent = rawString("newContent"),
            expectedContent = rawString("expectedContent"),
        )
    }
}

internal expect fun mountedWorkspaceNamespace(
    workspace: IWorkspaceRepository,
    mounts: ExternalWorkspaceAccess,
    sessionId: String,
    rooted: Boolean,
): IWorkspaceRepository

/** 跨端审批差异预览宿主：由 Android 默认桥接或桌面宿主按工具路由生成结构化差异预览。 */
interface ApprovalDiffPreviewHost {
    suspend fun load(
        call: ApprovalCallIdentity,
        arguments: JsonObject,
        assistantMessageId: String?,
        sessionId: String,
        privateWorkspaceRootUuid: String?,
        approvalReason: String,
        agentConfigLabels: AgentConfigValueLabels,
    ): ApprovalDiffPreview?
}

val LocalApprovalDiffPreviewHost = staticCompositionLocalOf<ApprovalDiffPreviewHost?> { null }

@Composable
internal expect fun rememberDefaultApprovalDiffPreviewHost(): ApprovalDiffPreviewHost?

/**
 * 审批卡的差异预览状态：首次组合为空（显示文本片段），后台计算完成后切换为差异预览。
 * 实验室沙箱或预览/截图环境中不读工作区，回退到文本片段。
 */
@Composable
internal fun rememberApprovalDiffPreview(
    call: ApprovalCallIdentity,
    messages: List<Message>,
    assistantMessageId: String?,
    sessionId: String?,
    privateWorkspaceRootUuid: String?,
    approvalReason: String = "",
): ApprovalDiffPreview? {
    // 实验室沙箱里不读工作区，审批卡回退为参数片段。
    val sandboxed = LocalLabSandbox.current
    val host = (LocalApprovalDiffPreviewHost.current ?: rememberDefaultApprovalDiffPreviewHost())
        ?.takeUnless { sandboxed }
    val arguments = remember(call, messages, assistantMessageId) {
        ApprovalPreview.arguments(call, messages, assistantMessageId)
    }
    val agentConfigLabels = rememberAgentConfigValueLabels()
    val preview by produceState<ApprovalDiffPreview?>(
        null,
        host,
        call.toolName,
        call.executionTarget,
        assistantMessageId,
        arguments,
        sessionId,
        privateWorkspaceRootUuid,
        approvalReason,
        agentConfigLabels,
    ) {
        value = if (host == null || arguments == null || sessionId == null) {
            null
        } else {
            host.load(
                call = call,
                arguments = arguments,
                assistantMessageId = assistantMessageId,
                sessionId = sessionId,
                privateWorkspaceRootUuid = privateWorkspaceRootUuid,
                approvalReason = approvalReason,
                agentConfigLabels = agentConfigLabels,
            )
        }
    }
    return preview
}

@Composable
private fun rememberAgentConfigValueLabels(): AgentConfigValueLabels {
    val on = stringResource(Res.string.agent_config_value_on)
    val off = stringResource(Res.string.agent_config_value_off)
    val workspace = stringResource(Res.string.common_mode_workspace)
    val untitled = stringResource(Res.string.agent_config_untitled_session)
    val efforts = ReasoningEffort.entries.associate {
        it.wireName to reasoningEffortLabel(it)
    }
    return remember(on, off, workspace, untitled, efforts) {
        AgentConfigValueLabels(on, off, workspace, untitled) { wire -> efforts[wire] ?: wire }
    }
}
