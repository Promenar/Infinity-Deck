package com.promenar.infinity.data.story.storage

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** 数据库 NULL 表示公开。非公开范围使用唯一、可比较的 JSON 表示。 */
object StoryVisibilityCodec {
    private val participantUuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    internal fun isParticipantId(id: String): Boolean = participantUuid.matches(id)

    fun encode(subjects: Collection<String>?, roomParticipantIds: Set<String>): String? {
        if (subjects == null) return null
        require(subjects.isNotEmpty()) { "非公开可见范围不能为空" }
        require(subjects.all { it == "PLAYER" || it == "GM" || (isParticipantId(it) && it in roomParticipantIds) }) {
            "可见范围包含非法主体或其它房间的席位"
        }
        return JsonArray(subjects.toSortedSet().map(::JsonPrimitive)).toString()
    }

    fun decode(value: String?, roomParticipantIds: Set<String>): Set<String>? {
        if (value == null) return null
        val array = try {
            Json.parseToJsonElement(value) as? JsonArray
        } catch (error: SerializationException) {
            throw IllegalArgumentException("可见范围必须是 JSON 数组", error)
        } ?: throw IllegalArgumentException("可见范围必须是 JSON 数组")
        val subjects = array.map {
            require(it is JsonPrimitive && it.isString) { "可见范围主体必须是字符串" }
            it.content
        }
        require(encode(subjects, roomParticipantIds) == value) { "可见范围必须采用规范编码" }
        return subjects.toSet()
    }
}

internal fun validateStoryAuthor(kind: String?, participantId: String?, participantKind: String?) {
    when (kind) {
        "PLAYER", "NARRATOR", "DIRECTOR" -> require(participantId == null) { "玩家、旁白或导演指令不能绑定席位" }
        "GM", "CHARACTER" -> require(participantId != null && participantKind == kind) {
            "作者必须绑定同房间且类型匹配的席位"
        }
        else -> throw IllegalArgumentException("无效的剧场作者类型")
    }
}
