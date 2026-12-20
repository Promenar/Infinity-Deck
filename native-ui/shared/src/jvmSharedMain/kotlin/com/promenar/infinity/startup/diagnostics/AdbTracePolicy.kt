package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.orchestration.StoryPlayerIntentCodec
import com.promenar.infinity.data.story.orchestration.StorySyncTurnCodec
import com.promenar.infinity.domain.secret.SecretIoLimits
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val TRACE_SECRET_TOOL = "secret_tool"
internal const val TRACE_SPOILER_LOCKED = "spoiler_locked"
internal const val TRACE_DISTRIBUTION = "distribution_policy"
internal const val TRACE_THEATER_STATE = "theater_state"

internal fun SessionEntity.isTheaterTrace(): Boolean =
    sessionMode == THEATER_SESSION_MODE || agentId == THEATER_SENTINEL_AGENT_ID

internal fun MessageEntity.isSyncTurnTraceMessage(): Boolean =
    StorySyncTurnCodec.isSyncMessage(turnContext)

internal fun MessageEntity.traceSourceIntent(): String? {
    if (role != "user" || storyAuthorKind != "PLAYER" || isSecretReceipt(this)) return null
    // 剧场输入由编排器独立写入。带工具载荷的消息不能作为指令溯源。
    if (toolCallId != null || !toolCalls.isNullOrBlank() || !executionSteps.isNullOrBlank()) return null
    val metadata = turnContext?.takeIf {
        it.startsWith("{") && it.length <= ADB_TRACE_SOURCE_BYTES && AdbTraceRedactor.hasBoundedNesting(it)
    } ?: return null
    return StoryPlayerIntentCodec.decode(metadata)?.intent ?: StorySyncTurnCodec.decode(metadata)?.sourceIntent
}

internal fun MessageEntity.traceStoryAuthorKind(): String? =
    storyAuthorKind?.takeIf { it in setOf("PLAYER", "NARRATOR", "CHARACTER", "GM", "DIRECTOR") }

internal fun traceOmitted(reason: String) = "[omitted:$reason]"

internal fun isSecretTraceTool(name: String?): Boolean {
    val tool = name?.substringAfterLast("::")?.lowercase() ?: return false
    return tool in setOf(SecretIoLimits.REQUEST_TOOL_NAME, SecretIoLimits.SHOW_TOOL_NAME) ||
        tool.startsWith("secret_input") || tool.startsWith("secret_output") ||
        tool.startsWith("secret_receipt") || tool.startsWith("secret_result")
}

internal fun isSecretTraceCapture(arguments: JsonObject?): Boolean =
    arguments?.keys?.any { it.equals(SecretIoLimits.CAPTURE_PARAMETER, ignoreCase = true) } == true

internal class AdbTracePolicy(
    val allowText: Boolean = true,
    private val roomLocked: suspend (String) -> Boolean? = { null },
    private val sessionById: suspend (String) -> SessionEntity? = { null },
) {
    constructor(db: InfinityDatabase, allowText: Boolean) : this(
        allowText, { db.storyRoomDao().getRoom(it)?.spoilerLocked }, db.sessionDao()::getById,
    )

    fun omitsTheaterState(names: Collection<String>, arguments: JsonObject?): Boolean {
        if (allowText) return false
        val tools = names.map { it.substringAfterLast("::").lowercase() }
        if (tools.any { it in setOf("state_get", "state_define", "state_update", "state_remove", "submit_host_settlement") }) return true
        if ("theater_room" !in tools) return false
        if (arguments == null || "initial_state" in arguments) return true
        return arguments["action"] in setOf(JsonPrimitive("inspect_state_board"), JsonPrimitive("migrate_state_fields"))
    }

    suspend fun spoilerLocked(session: SessionEntity, check: () -> Unit = {}): Boolean {
        if (allowText) return false
        var current = session
        val seen = mutableSetOf<String>()
        while (seen.add(current.id) && seen.size <= 16) {
            check()
            val lock = roomLocked(current.id)
            if (lock == true || (lock == null && current.isTheaterTrace())) return true
            val parent = current.parentSessionId ?: return current.parentSessionDeleted
            current = sessionById(parent) ?: return true
        }
        return true
    }

    fun targetsLockedRoom(
        names: Collection<String>, arguments: JsonObject?, lookup: (String) -> Boolean?,
    ): Boolean {
        if (allowText) return false
        if (names.none { it.substringAfterLast("::").startsWith("theater_") }) return false
        if (arguments == null) return true
        if (arguments["action"] == JsonPrimitive("get_room") &&
            names.any { it.substringAfterLast("::") == "theater_query" }
        ) return true // 历史查询回执可能保留旧主持人人设和导演模式内容。
        val room = arguments["room_id"] ?: return false
        val id = (room as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return true
        return lookup(id) != false
    }
}
