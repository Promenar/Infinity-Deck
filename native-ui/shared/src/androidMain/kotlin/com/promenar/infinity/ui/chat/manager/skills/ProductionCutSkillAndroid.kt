package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.production.*
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.cut.CutExportController
import com.promenar.infinity.data.cut.CutExportState
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import com.promenar.infinity.domain.mediagen.MediaTask

class ProductionCutSkill(
    private val load: suspend (String) -> ProductionSnapshot?,
    private val controller: () -> CutExportController,
) : SkillDefinition {
    override val id = "production_cut"
    override val name = id
    override val mcpServerId: String? = null
    override val risk = ToolRisk.SESSION_STATE
    override val description = "管理当前项目的剪辑版本。list 可传 episodeId 筛选；create 必填 episodeId，每集最多20个版本；export、status 必填 versionId，可附 episodeId 核对所属集。burnSubtitles 为布尔值，仅用于 create 或 export。export 异步启动，status 查询进度与产物。"
    override val parametersSchema = """{"type":"object","properties":{"action":{"type":"string","enum":["list","create","export","status"]},"episodeId":{"type":"string"},"versionId":{"type":"string"},"burnSubtitles":{"type":"boolean"}},"required":["action"],"additionalProperties":false}"""

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult = try {
        val parameters = parseCutArguments(args)
        val snapshot = requireNotNull(load(context.sessionId)) { "当前会话没有制作项目。" }
        val p = snapshot.production
        parameters.episodeId?.let { episode -> require(p.seasons.flatMap { it.episodes }.any { it.id == episode }) { "集不存在。" } }
        val version = parameters.versionId?.let { id ->
            requireNotNull(p.cuts.firstOrNull { it.id == id && (parameters.episodeId == null || it.episodeId == parameters.episodeId) }) { "剪辑版本不存在。" }
        }
        val cuts = controller()
        val body = when (parameters.action) {
            "list" -> buildJsonObject {
                put("versions", buildJsonArray { p.cuts.filter { parameters.episodeId == null || it.episodeId == parameters.episodeId }.forEach { cut ->
                    add(cutSummary(cut))
                } })
            }
            "create" -> {
                val cut = cuts.createVersion(context.sessionId, requireNotNull(parameters.episodeId) { "create 必填 episodeId。" })
                if (parameters.burnSubtitles == true) cuts.setBurnSubtitles(context.sessionId, cut.id, true)
                cutSummary(cut.copy(burnSubtitles = parameters.burnSubtitles ?: false))
            }
            "export" -> {
                val cut = requireNotNull(version) { "export 需要有效的 versionId。" }
                cuts.export(context.sessionId, cut.id, parameters.burnSubtitles)
                buildJsonObject { put("versionId", cut.id); put("status", "accepted") }
            }
            else -> cutState(requireNotNull(version) { "status 需要有效的 versionId。" }, cuts.observe().value[version.id])
        }
        ToolResult(id = id, content = body.toString())
    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
    catch (error: Exception) {
        // 领域与控制器的参数错误消息已是简短中文，直接交给智能体；其余异常不暴露底层细节。
        val reason = (error as? IllegalArgumentException ?: error as? IllegalStateException)?.message
            ?.takeIf { it.isNotBlank() && it.length <= 200 && it.any { c -> c.code > 0x2E80 } }
            ?: "请核对剪辑参数、当前项目与导出状态。"
        ToolResult(id = id, status = "error", content = buildJsonObject { put("error", if (reason.contains("当前会话没有制作项目")) "no_project" else "INVALID_PRODUCTION_CUT"); put("message", reason); put("suggestion", productionErrorSuggestion(reason)) }.toString())
    }
}

internal data class CutArguments(val action: String, val episodeId: String?, val versionId: String?, val burnSubtitles: Boolean?)

internal fun parseCutArguments(args: JsonObject): CutArguments {
    validateProductionToolKeys(args, setOf("action"), setOf("action", "episodeId", "versionId", "burnSubtitles"))
    fun text(key: String): String? = if (key !in args) null else
        (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() && it.length <= 300 }
            ?: throw IllegalArgumentException("$key 必须是 1～300 字的非空字符串。")
    val action = requireNotNull(text("action")) { "缺少 action，可用 list、create、export、status。" }
    require(action in setOf("list", "create", "export", "status")) { "action 仅支持 list、create、export、status。" }
    val episode = text("episodeId")
    val version = text("versionId")
    val burn = if ("burnSubtitles" !in args) null else
        (args["burnSubtitles"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: throw IllegalArgumentException("burnSubtitles 必须是布尔值 true 或 false。")
    when (action) {
        "create" -> require(episode != null && version == null) { "create 必填 episodeId，请省略 versionId。" }
        "export" -> require(version != null) { "export 必填 versionId。" }
        "status" -> require(version != null && burn == null) { "status 必填 versionId，请省略 burnSubtitles。" }
        "list" -> require(version == null && burn == null) { "list 可使用 episodeId，请省略 versionId 和 burnSubtitles。" }
    }
    return CutArguments(action, episode, version, burn)
}

private fun cutSummary(cut: CutVersion) = buildJsonObject {
    put("versionId", cut.id); put("episodeId", cut.episodeId); put("number", cut.number)
    put("clipCount", cut.clips.size); put("gapCount", cut.clips.count { it.path == null })
    put("durationSeconds", cut.clips.sumOf { it.seconds }); put("burnSubtitles", cut.burnSubtitles)
    put("export", cut.export?.let { ProductionToolJson.encodeToJsonElement(it) } ?: JsonNull)
}

private fun cutState(cut: CutVersion, state: CutExportState?) = buildJsonObject {
    put("versionId", cut.id)
    when (val effective = state ?: cut.export?.let(CutExportState::Succeeded) ?: CutExportState.Idle) {
        CutExportState.Idle -> put("status", "idle")
        is CutExportState.Running -> { put("status", "running"); put("progress", effective.progress?.let(::JsonPrimitive) ?: JsonNull) }
        is CutExportState.Succeeded -> { put("status", "succeeded"); put("record", ProductionToolJson.encodeToJsonElement(effective.record)) }
        is CutExportState.Failed -> { put("status", "failed"); put("reason", effective.reason)
            effective.recoveryReference?.let { put("recoveryReference", it) } }
    }
}
