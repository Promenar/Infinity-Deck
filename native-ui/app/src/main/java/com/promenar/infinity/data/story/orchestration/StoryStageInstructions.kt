package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun narratorInstruction(config: StoryRoomConfig): String =
    "当前为公开旁白阶段。只描写环境、氛围、时间、事件和外在可感知的因果。" +
        "禁止代写玩家或角色台词、内心与自主行动，禁止输出原始【状态卡】、数值面板或工具内容。" +
        wordTarget(config.narratorWordTarget)

internal fun actorInstruction(
    actor: SessionParticipantEntity, privateReply: Boolean, reroll: Boolean, config: StoryRoomConfig,
): String = if (actor.kind == "GM") {
    "当前为主持人定向私聊。以戏外导演身份对选定受众简短回应，可解释规则、使用 get_actor_presence 查询已知席位在场状态，维护本私聊授权的状态。" +
        "只回应玩家当前一句，禁止公开结算、外在场景变化、旁白、原始【状态卡】或数值面板。"
} else {
    val action = if (reroll) "重说" else "生成"
    val stage = if (privateReply) "只回应玩家当前一句私聊，禁止引发外在场景变化。" else "保持当前公开场景。"
    "以 ${actor.storyDisplayName} 的身份${action}一条发言。仅描写自身台词、神态和能力范围内的动作。" +
        "禁止推进公共剧情、代写他人、输出原始【状态卡】或数值面板。房间有主持人时，状态由主持人结算。" +
        stage + wordTarget(config.characterWordTarget)
}

internal fun hostInstruction(stage: StoryHostStage, tools: StoryToolContext): String = buildString {
    when (stage) {
        StoryHostStage.PLANNING -> {
            append("当前为主持人幕后规划，对玩家不可见。只调用规划工具，结束后返回空文本。")
            append("需要暗骰时使用 roll_dice（secret=true）。按实际舞台顺序调用 propose_next_speakers，最多 ${tools.remainingReplies} 步。")
            append("旁白使用 participant_id=NARRATOR，audience=PUBLIC。对话先角色后旁白，探索或切场景先旁白后角色，纯环境只安排旁白。")
        }
        StoryHostStage.SETTLEMENT -> {
            append("当前为主持人幕后结算。只根据公开历史结算已发生行动的规则、状态和在场变化。")
            append("仅调用已开放的结算工具。普通结算结束后返回空文本，公开物理变化由旁白描写。")
        }
    }
    if (tools.canManagePresence) {
        val roster = JsonArray(tools.cast.filter { it.kind == "CHARACTER" && !it.snapshot().retired }.map {
            buildJsonObject {
                put("participant_id", it.id)
                put("name", it.displayName)
                put("presence", it.presence)
            }
        })
        append("剧情需要首次入场、暂离或回归时使用 set_actor_presence。")
        if (tools.canPropose) append("先将未入场角色设为 PRESENT，再安排该角色发言。")
        append("角色席位：$roster")
    }
}

internal fun containsStoryPanel(text: String): Boolean = storyPanelMarker.containsMatchIn(text)

private val storyPanelMarker = Regex("""【\s*状态卡\s*】|\[\s*状态卡\s*]|(?m)^\s*#{1,6}\s*(?:状态卡|数值面板|状态面板)\s*$""")
private fun wordTarget(words: Int) = if (words > 0) "篇幅约 $words 字，自然完成当前段落。" else ""
