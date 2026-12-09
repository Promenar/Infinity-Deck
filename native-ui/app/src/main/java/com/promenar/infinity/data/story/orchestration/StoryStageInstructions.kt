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
            append("当前为主持人幕后规划，对玩家不可见。使用 propose_next_speakers 一次提交完整的非空计划，成功后立即结束本阶段。")
            append("需要暗骰时使用 roll_dice（省略 secret 或填写 secret=true）。按实际舞台顺序安排发言，最多 ${tools.remainingReplies} 步。")
            append("旁白使用 participant_id=NARRATOR，audience=PUBLIC。对话先角色后旁白，探索或切场景先旁白后角色，纯环境只安排旁白。")
        }
        StoryHostStage.SETTLEMENT -> {
            append("当前为主持人幕后结算。只结算已发生行动的规则、状态和在场变化。")
            if (tools.worldSettlement == null) {
                append("根据公开历史，用 submit_host_settlement 按顺序一次提交全部动作。无变更时提交空 actions。")
                append("若使用单项工具，把本阶段全部动作放在同一个响应中。结算成功即结束，公开外在变化由旁白描写。")
            } else {
                append("仅调用已开放的结算工具，并按世界结算要求返回可公开的外在后果。")
            }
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
