package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.access.key
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class StorySyncActionChannel { PUBLIC, PRIVATE, NARRATOR }

data class StorySyncActionInput(
    val channel: StorySyncActionChannel,
    val content: String,
    val audience: List<String>? = null,
    val settleWorldEffects: Boolean = false,
    val expandIntent: Boolean = false,
)

data class StorySyncSegmentSnapshot(
    val messageId: String,
    val channel: StorySyncActionChannel,
    val content: String,
    val audienceIds: List<String>?,
    val audienceNames: List<String>?,
    val settleWorldEffects: Boolean = false,
    val sourceIntent: String? = null,
)

internal const val MAX_SYNC_SEGMENTS = 8

@Serializable
internal data class StorySyncSegmentContext(
    val groupId: String,
    val order: Int,
    val total: Int,
    val settleWorldEffects: Boolean = false,
    val sourceIntent: String? = null,
)

internal object StorySyncTurnCodec {
    private const val TYPE = "theater.sync_segment.v1"
    private val marker = JsonPrimitive(TYPE)
    private val replyMarker = JsonPrimitive("theater.sync_reply.v1")
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(segment: StorySyncSegmentContext): String {
        require(segment.isValid())
        val fields = json.encodeToJsonElement(StorySyncSegmentContext.serializer(), segment) as JsonObject
        return JsonObject(mapOf("type" to marker) + fields).toString()
    }

    fun decode(value: String?): StorySyncSegmentContext? {
        val fields = taggedFields(value) ?: return null
        return runCatching {
            json.decodeFromJsonElement(StorySyncSegmentContext.serializer(), JsonObject(fields - "type"))
        }.getOrNull()?.takeIf { it.isValid() }
    }

    fun isTagged(value: String?): Boolean = taggedFields(value) != null

    fun encodeReply(sourceId: String): String = JsonObject(mapOf(
        "type" to replyMarker, "sourceId" to JsonPrimitive(sourceId),
    )).toString()

    fun isReply(value: String?): Boolean = taggedFields(value, replyMarker) != null

    fun isSyncMessage(value: String?): Boolean = isTagged(value) || isReply(value)

    fun replySource(value: String?): String? =
        (taggedFields(value, replyMarker)?.get("sourceId") as? JsonPrimitive)
            ?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)

    private fun taggedFields(value: String?, expected: JsonPrimitive = marker): JsonObject? {
        if (value == null || !value.trimStart().startsWith("{")) return null
        return (runCatching { Json.parseToJsonElement(value) }.getOrNull() as? JsonObject)
            ?.takeIf { it["type"] == expected }
    }

    private fun StorySyncSegmentContext.isValid() =
        groupId.isNotBlank() && total in 1..MAX_SYNC_SEGMENTS && order in 0 until total
}

internal val MessageEntity.syncChannel: StorySyncActionChannel?
    get() = when {
        role != "user" || storyParticipantId != null -> null
        storyAuthorKind == "NARRATOR" && visibleToJson == null -> StorySyncActionChannel.NARRATOR
        storyAuthorKind == "PLAYER" && visibleToJson == null -> StorySyncActionChannel.PUBLIC
        storyAuthorKind == "PLAYER" -> StorySyncActionChannel.PRIVATE
        else -> null
    }


internal data class StorySyncGroup(val id: String, val messages: List<MessageEntity>) {
    val root get() = messages.first()
    val tail get() = messages.last()
}

/** 只承认序号、父链、轨道类型都完整的同步组。 */
internal class StorySyncGroups(rows: List<MessageEntity>) {
    private val groups = rows.mapNotNull { row ->
        StorySyncTurnCodec.decode(row.turnContext)?.let { it to row }
    }.groupBy { it.first.groupId }.mapNotNull { (id, entries) ->
        val sorted = entries.sortedBy { it.first.order }
        val messages = sorted.map { it.second }
        if (messages.first().parentMessageId in messages.map { it.id } || sorted.withIndex().any { (index, pair) ->
                val (meta, row) = pair
                val channel = row.syncChannel
                meta.order != index || meta.total != sorted.size || channel == null ||
                    (meta.settleWorldEffects && channel != StorySyncActionChannel.PRIVATE) ||
                    (index > 0 && row.parentMessageId != messages[index - 1].id)
            }) null
        else StorySyncGroup(id, messages)
    }.flatMap { group -> group.messages.map { it.id to group } }.toMap()

    /** 同步回复须从完整组的尾节点接出，后续回复可继续引用同组任一分轨。 */
    private val replyGroups by lazy(LazyThreadSafetyMode.NONE) {
        val children = rows.filter { StorySyncTurnCodec.isReply(it.turnContext) }.groupBy { it.parentMessageId }
        val attached = mutableMapOf<String, StorySyncGroup>()
        val pending = ArrayDeque(groups.values.distinctBy { it.id }.map { it.tail.id })
        while (pending.isNotEmpty()) {
            val parentId = pending.removeFirst()
            val group = checkNotNull(attached[parentId] ?: groups[parentId])
            for (reply in children[parentId].orEmpty()) {
                val sourceId = StorySyncTurnCodec.replySource(reply.turnContext)
                if (groups[sourceId] != group) continue
                attached[reply.id] = group
                pending.addLast(reply.id)
            }
        }
        attached
    }

    operator fun get(message: MessageEntity): StorySyncGroup? = groups[message.id]

    fun replyGroup(message: MessageEntity): StorySyncGroup? = replyGroups[message.id]

    fun continuationGroup(message: MessageEntity): StorySyncGroup? =
        get(message)?.takeIf { it.tail.id == message.id } ?: replyGroup(message)

    fun requireComplete(message: MessageEntity): StorySyncGroup? = get(message).also {
        require(it != null || !StorySyncTurnCodec.isTagged(message.turnContext)) { "同步回合数据无效" }
    }
}

internal fun StorySyncActionInput.shouldExpand(normalizedAudience: List<String>? = audience): Boolean =
    expandIntent && channel != StorySyncActionChannel.NARRATOR && normalizedAudience.allowsPlayerIntentExpansion()

internal fun List<StorySyncActionInput>.validateSyncShape() {
    require(size in 1..MAX_SYNC_SEGMENTS) { "同步回合需要一至八条分轨" }
    for (action in this) {
        require(action.content.isNotBlank()) { "同步分轨内容不能为空" }
        if (action.channel == StorySyncActionChannel.PRIVATE) {
            require(!action.audience.isNullOrEmpty()) { "私聊须指定在场受众" }
        } else {
            require(action.audience == null && !action.settleWorldEffects) { "当前分轨不支持私聊受众或世界结算" }
        }
    }
}

internal fun StoryScope.normalizeSyncActions(actions: List<StorySyncActionInput>): List<StorySyncActionInput> {
    actions.validateSyncShape()
    val present = participants.values.filter { it.isAvailable() }.associateBy { it.reader().key }
    val host = presentGm(participants.values)
    return actions.map { action ->
        when (action.channel) {
            StorySyncActionChannel.PUBLIC -> action.copy(content = action.content.trim())
            StorySyncActionChannel.NARRATOR -> action
            StorySyncActionChannel.PRIVATE -> {
                val targets = checkNotNull(action.audience).map { if (it == host?.id) "GM" else it }
                    .filterNot { it == "PLAYER" }
                require(targets.isNotEmpty() && targets.all { it in present }) { "私聊须指定在场受众" }
                require(!action.settleWorldEffects || host != null) { "结算需要在场主持人" }
                action.copy(content = action.content.trim(), audience = access.normalize(targets + "PLAYER"))
            }
        }
    }
}

/** 一次同步输入提交只增加一个头修订，提交后的所有分轨共享该修订。 */
internal fun List<MessageEntity>.revisionsAfter(index: Int): Long =
    subList(index + 1, size).count { (StorySyncTurnCodec.decode(it.turnContext)?.order ?: 0) == 0 }.toLong()
