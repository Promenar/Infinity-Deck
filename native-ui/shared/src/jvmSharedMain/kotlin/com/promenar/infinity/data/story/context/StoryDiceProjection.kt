package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.data.story.storage.STORY_WINDOW_QUERY_BATCH_SIZE
import kotlinx.serialization.json.*

data class StoryDiceLogItem(
    val id: String,
    val anchorMessageId: String,
    val actorSeatId: String?,
    val actorName: String,
    val isSecret: Boolean,
    val reason: String?,
    val expression: String,
    val total: Long?,
    val dc: Long? = null,
    val skillValue: Long? = null,
    val success: Boolean? = null,
    val critical: String? = null,
    val createdAt: Long = 0,
) {
    val outcome: String? get() = listOfNotNull(
        success?.let { if (it) "成功" else "失败" },
        when (critical) {
            "SUCCESS" -> "大成功标记"
            "FAILURE" -> "大失败标记"
            else -> null
        },
    ).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

data class StoryDiceLogProjection(val items: List<StoryDiceLogItem>, val hiddenDiceCount: Int = 0)

class StoryDiceProjection(private val db: InfinityDatabase) {
    private val access = StoryAccessPolicy(db)

    suspend fun project(scope: StoryScope, forContext: Boolean = false, hostPhase: Boolean = false): StoryDiceLogProjection = db.runInDatabaseTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        val reader = if (forContext) scope.speaker else scope.viewer
        val privileged = reader == StoryReader.Director || (reader == StoryReader.Gm &&
            (!forContext || scope.hasPrivateHostContext(hostPhase)))
        val rolls = scope.activeAncestorIds.toList().chunked(STORY_WINDOW_QUERY_BATCH_SIZE)
            .flatMap { db.storyArtifactDao().getWindowDiceRolls(scope.sessionId, it) }
            .sortedWith(compareBy<StoryDiceRollEntity> { scope.chainOrder[it.anchorMessageId] ?: -1 }
                .thenBy { it.createdAt }.thenBy { it.id })
        var hidden = 0
        val visible = rolls.mapNotNull { roll ->
            val anchor = scope.messagesById[roll.anchorMessageId] ?: return@mapNotNull null
            val secret = roll.isSecretDice()
            if (!privileged && secret) {
                hidden++
                return@mapNotNull null
            }
            val allowed = if (privileged) {
                scope.access.isVisibleToReader(anchor.visibleToJson, reader) &&
                    scope.access.isVisibleToReader(roll.visibleToJson, reader)
            } else {
                scope.knows(anchor, reader) && scope.access.isVisibleToReader(anchor.visibleToJson, reader) &&
                    scope.access.isVisibleToReader(roll.visibleToJson, reader) &&
                    (!forContext || (scope.allows(anchor.visibleToJson) && scope.allows(roll.visibleToJson)))
            }
            if (!allowed) return@mapNotNull null
            val name = when (roll.actorKind) {
                "PLAYER" -> scope.room.playerSnapshot().name
                "GM" -> STORY_HOST_DISPLAY_NAME
                "NARRATOR" -> "旁白"
                else -> scope.participants[roll.participantId]?.storyDisplayName ?: "演员"
            }
            roll.toDiceLogItem(name)
        }
        StoryDiceLogProjection(visible, if (privileged) 0 else hidden)
    }

    suspend fun format(scope: StoryScope, hostPhase: Boolean = false): String {
        val privileged = scope.speaker == StoryReader.Director || scope.hasPrivateHostContext(hostPhase)
        val items = project(scope, forContext = true, hostPhase = hostPhase).items.takeLast(if (privileged) 12 else 5)
        if (items.isEmpty()) return ""
        val heading = "## 最近判定日志\n"
        var remaining = 1500 - heading.length
        val lines = mutableListOf<String>()
        for (item in items.asReversed()) {
            val line = buildString {
                append(if (item.isSecret) "[暗骰] " else "[公开] ")
                append(item.actorName.take(80)).append(" · ")
                item.reason?.let { append(it.take(180).replace('\n', ' ')).append(" · ") }
                append(item.expression.take(120)).append(" = ").append(item.total ?: "未知")
                item.dc?.let { append(" · DC ").append(it) }
                item.skillValue?.let { append(" · 技能值 ").append(it) }
                item.outcome?.let { append(" · ").append(it) }
            }
            if (line.length + 1 > remaining) break
            lines += line
            remaining -= line.length + 1
        }
        return heading + lines.asReversed().joinToString("\n")
    }
}

private fun String.diceJson(): JsonObject? = runCatching { storySnapshotJson.parseToJsonElement(this) as? JsonObject }.getOrNull()

internal fun StoryDiceRollEntity.isSecretDice(): Boolean {
    val input = inputJson.diceJson()
    if (input?.get("secret")?.let { (it as? JsonPrimitive)?.booleanOrNull } == true) return true
    // 旧回执没有 secret 字段时，主持人独占的授权即为暗骰；损坏授权按隐藏处理。
    val audience = visibleToJson ?: return false
    val values = runCatching { storySnapshotJson.parseToJsonElement(audience) as? JsonArray }.getOrNull() ?: return true
    return values.isEmpty() || values.all { (it as? JsonPrimitive)?.content == "GM" }
}

internal fun StoryDiceRollEntity.toDiceLogItem(actorName: String): StoryDiceLogItem {
    val input = inputJson.diceJson()
    val result = resultJson.diceJson()
    fun primitive(source: JsonObject?, key: String) = source?.get(key) as? JsonPrimitive
    return StoryDiceLogItem(
        id, anchorMessageId, participantId, actorName, isSecretDice(),
        primitive(input, "reason")?.takeIf { it.isString }?.content,
        primitive(result, "expression")?.content ?: primitive(input, "expression")?.content.orEmpty(),
        primitive(result, "total")?.longOrNull, primitive(result, "dc")?.longOrNull,
        primitive(result, "skill_value")?.longOrNull, primitive(result, "success")?.booleanOrNull,
        primitive(result, "critical")?.content?.takeIf { it in setOf("SUCCESS", "FAILURE") }, createdAt,
    )
}

/** 幕后阶段只允许内部输出；混合受众不能借主持人身份扩大可见域。 */
internal fun StoryScope.hasPrivateHostContext(hostPhase: Boolean): Boolean = speaker == StoryReader.Gm &&
    (outputAudience == listOf("GM") || (hostPhase && outputAudience == null))
