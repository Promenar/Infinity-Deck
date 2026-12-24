package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.story.catalog.STORY_DEFAULT_SCENE_VIEW
import com.promenar.infinity.data.story.catalog.StoryIntentPov
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal const val storyContinuationInstruction =
    "当前回合顺延剧情。按场景氛围自然安排角色互动，或用旁白推动事件、时间与环境变化，衔接当前剧情。"

internal fun playerIntentExpansionInstruction(
    playerName: String, config: StoryRoomConfig, audienceNames: List<String>?,
): String = buildString {
    append("将玩家最后一条指令扩写为主角「$playerName」的剧情正文。贴合当前场景、人物设定与语气，")
    append("描写主角自身的动作、神态、语气、台词或内心，呈现行动如何发起。")
    append(when (config.playerIntentPov) {
        StoryIntentPov.AUTO -> "严格沿用当前房间已有剧情或开场白中主角的叙述人称。"
        StoryIntentPov.FIRST_PERSON -> "使用第一人称「我」叙述主角。"
        StoryIntentPov.SECOND_PERSON -> "使用第二人称「你」叙述主角。"
        StoryIntentPov.THIRD_PERSON -> "使用第三人称，以「$playerName」指代主角。"
    })
    append(wordTarget(config.playerIntentWordTarget))
    append(privateAudienceInstruction(audienceNames))
    append("只输出主角正文。禁止代写 NPC 对话、动作与反应，禁止判定行动成败或推进外部事件。")
    append("禁止输出【状态卡】或数值面板。")
    append(speechPrefixContract)
    if (audienceNames == null) {
        append("公开场景中，只有玩家明确要求时才可揭示主角的私密底牌，例如随身空间或私密备注。")
    }
}

internal fun narratorInstruction(config: StoryRoomConfig, audienceNames: List<String>? = null): String =
    (if (audienceNames == null) "当前为公开旁白阶段。" else "当前为定向旁白阶段。") +
        privateAudienceInstruction(audienceNames) +
        "只描写环境、氛围、时间、事件和外在可感知的因果。直接从叙述正文开始。" +
        "严禁替在场角色代写回应台词、主动互动或表态。禁止代写玩家或角色台词、内心与自主行动，禁止输出原始【状态卡】、数值面板或工具内容。" +
        "严禁复述紧邻上一轮旁白已描写的环境意象、物品细节与固定句式。聚焦本回合新产生的时间推移、动作后果与场景变化。" +
        speechPrefixContract + if (config.narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE) {
            "采用第三人称群像小说体，以自然段落衔接角色对戏、环境变化与事件后果，保持文学性的节奏和场景连续性。" +
                if (config.narratorWordTarget == 0) "篇幅约 220～360 字，自然完成当前场景段落。" else wordTarget(config.narratorWordTarget)
        } else if (config.narratorWordTarget == 0) {
            "节奏从容，自然收束在 2～3 个短段、约 180～280 字，避免拉长或堆砌重复环境描写。"
        } else wordTarget(config.narratorWordTarget)

internal fun actorInstruction(
    actor: SessionParticipantEntity, audienceNames: List<String>?, reroll: Boolean, config: StoryRoomConfig,
    continuation: Boolean = false,
): String = if (actor.kind == "GM") {
    "当前为主持人定向私聊。" + privateAudienceInstruction(audienceNames) +
        "以戏外导演身份直接开始回应正文，可解释规则、使用 get_actor_presence 查询已知席位在场状态，维护本私聊授权的状态。" +
        "只回应玩家当前一句，禁止公开结算、外在场景变化、旁白、原始【状态卡】或数值面板。" + speechPrefixContract
} else {
    val action = if (reroll) "重说" else "生成"
    val stage = if (audienceNames == null) "保持当前公开场景。" else
        privateAudienceInstruction(audienceNames) + "只回应玩家当前一句私聊，禁止引发外在场景变化。"
    val plot = if (continuation) "当前回合顺延剧情。按场景氛围通过角色自身言行自然接续互动。" else "禁止推进公共剧情。"
    val opening = if (config.narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE) {
        "以 ${actor.storyDisplayName} 的身份${action}第三人称群像小说体段落。通过自然连贯的对话、动作、神态、心理与环境感知接续群像对戏，可完整展开当前角色的文学性叙事。"
    } else "以 ${actor.storyDisplayName} 的身份${action}一条发言。直接从自身台词、神态或能力范围内的动作开始。"
    opening +
        "引号内的台词保持角色自然口吻。引号外的动作、神态、体态和心理统一用第三人称，" +
        "以「${actor.storyDisplayName}」或「他」「她」指代自身。台词外禁止使用第一人称「我」。" +
        plot + "禁止代写他人、输出原始【状态卡】或数值面板。房间有主持人时，状态由主持人结算。" +
        stage + speechPrefixContract + wordTarget(config.characterWordTarget)
}

private const val speechPrefixContract = "禁止在正文开头添加频道标签、私聊受众标记或署名，包括方括号和方头括号格式。"

private fun privateAudienceInstruction(names: List<String>?): String =
    names?.joinToString("、")?.let { "当前私聊受众为${it.ifBlank { "本次授权的席位" }}，发言仅对该受众可见。" }.orEmpty()

internal fun hostInstruction(stage: StoryHostStage, tools: StoryToolContext): String = buildString {
    when (stage) {
        StoryHostStage.PLANNING -> {
            append(if (tools.isDirectorParticipation) "当前为主持人幕后规划。" else "当前为主持人幕后规划，对玩家不可见。")
            append("使用 propose_next_speakers 一次提交完整的非空计划，成功后立即结束本阶段。")
            append("需要暗骰时使用 roll_dice（省略 secret 或填写 secret=true）。按实际舞台顺序安排发言，最多 ${tools.remainingReplies} 步。")
            append("旁白使用 participant_id=NARRATOR，audience=PUBLIC。")
            if (tools.isDirectorParticipation) {
                append("根据本轮导演指令与场景中已经发生的剧情安排各角色之间的互动、行动与发言，再按需要安排公开旁白。场上存在在场角色却全部跳过时，必须填写 skip_present_reason 说明具体剧情理由。")
            } else {
                append("主角本回合公开发言中，只要向在场且能回应的角色开口（含引号对白）、提问、递交物品、肢体接触或点名互动，必须先安排该角色发言，再视情况安排旁白。")
                append("仅在场上没有在场角色，或主角独处、移动、探索环境且未与在场角色互动时，才可只安排旁白。场上存在在场角色却全部跳过时，必须填写 skip_present_reason 说明具体剧情理由，例如角色昏迷、已离开听力范围或主角仅有内心活动。")
            }
        }
        StoryHostStage.SETTLEMENT -> {
            append("当前为主持人幕后结算。只结算已发生行动的规则、状态和在场变化。状态字段支持 text、number、meter、list、inventory、clock；操作 set、add（increment 别名）、increment、append、remove、clear。roll_dice 可附 reason，单行最多 60 字。")
            if (tools.worldSettlement == null) {
                append("根据公开历史和当前状态，用 submit_host_settlement 按顺序一次提交全部动作，每个动作填写 tool 和 arguments。无变更时提交空 actions。")
                append("可附带可选 narration_cue，用最多 240 字提供 1～2 句可公开的外在神态、语气、体态或氛围，供紧随其后的旁白描写。禁止写入原始数值、私聊原文、随身空间和未公开秘密。")
                append("时间、地点、天气与公共危机写入 shared。")
                if (!tools.isDirectorParticipation) append("主角属性、库存、随身空间和系统数值写入 PLAYER。")
                append("角色状态写入对应席位。")
                if (tools.isDirectorParticipation) {
                    append("ACTOR_SECRET 仅该角色与主持可见，PUBLIC 是全员可见的外在状态，GM_ONLY 仅主持可见。")
                } else {
                    append("默认 ACTOR_PLAYER，主角、该角色与主持人可见，其他角色与旁白不可见。ACTOR_SECRET 仅该角色与主持可见，PUBLIC 是全员可见的外在状态，GM_ONLY 仅主持可见。")
                }
                append("无需 narration_cue 时，也可以在同一个响应中直接调用所需的单项工具：state_define、state_update、state_remove、relation_update、rule_upsert、rule_remove、set_actor_presence")
                if (tools.quickChoicesEnabled && !tools.isDirectorParticipation) append("、propose_player_choices")
                if (tools.canSetActiveScene) append("、set_active_scene")
                if (tools.canSuggestStageMedia) append("、propose_stage_media")
                if (tools.canProposeCastChange) append("、propose_cast_change")
                append("。每批使用一种提交方式。结算成功即结束，公开外在变化由旁白描写。")
                if (tools.canSetActiveScene) {
                    val scenes = JsonArray(tools.boundScenes.filter { it.sessionId == tools.actor.sessionId }.map {
                        buildJsonObject {
                            put("scene_id", it.id)
                            put("name", it.name)
                            put("active", it.id == tools.activeSceneBindingId)
                            if (it.id == tools.activeSceneBindingId) put("active_view_id", tools.activeSceneViewId)
                            val manifest = it.manifest()
                            putJsonArray("views") {
                                add(buildJsonObject { put("id", STORY_DEFAULT_SCENE_VIEW); put("label", "默认") })
                                manifest.views.filter { view -> view.id != STORY_DEFAULT_SCENE_VIEW }.forEach { view ->
                                    add(buildJsonObject { put("id", view.id); put("label", view.label) })
                                }
                            }
                        }
                    })
                    append("已绑定场景：$scenes。剧情转场时用 set_active_scene 切换至相应场景，可传 view_id 选择视角。")
                    if (tools.sceneCastMap.isNotEmpty()) append("切换已配置演员组的场景时，同步相应角色的在场状态。")
                }
                if (tools.canSuggestStageMedia) {
                    append("仅在转场、核心角色登场或高潮时刻，通过 propose_stage_media 提出供用户手动确认的画面建议。画面只包含可公开的场景与在场角色。")
                    append("剧情转入尚未绑定场景图的新地点或新时段时，可用 propose_stage_media(purpose=\"scene_backdrop\", scene_name=新场景名称) 提出绘制并换景建议，等待用户手动确认。")
                }
                if (tools.canProposeCastChange) {
                    append("仅当新出场角色正式成为需要独立记忆与多轮对话的核心人物（create_room_actor / add_from_library）、已有角色完成当前剧情弧线彻底退场（archive_actor，短期暂离仍用 set_actor_presence）、或角色经历重大身份揭露/性格转折需修订本房人设（update_actor_profile，仅作用于当前房间）时，才通过 propose_cast_change 提出供用户手动确认的建议。严禁为一次性路人、龙套、背景侍卫或短暂提及的配角提议建角；无明确变动需要时不要调用，单回合最多 2 条。")
                    if (tools.libraryCandidates.isNotEmpty()) {
                        val candidates = JsonArray(tools.libraryCandidates.take(24).map { candidate ->
                            buildJsonObject {
                                put("card_id", candidate.id)
                                put("name", candidate.name)
                                put("summary", candidate.summary)
                            }
                        })
                        append("角色库候选（未加入当前分支，优先使用 add_from_library 拉入）：$candidates")
                    }
                }
            } else {
                append("仅调用已开放的结算工具，并按世界结算要求返回可公开的外在后果。")
            }
        }
    }
    if (tools.canManagePresence) {
        val roster = JsonArray(tools.cast.activeCharacterSeats().map {
            buildJsonObject {
                put("participant_id", it.id)
                put("name", it.storyDisplayName)
                put("presence", it.presence)
            }
        })
        append("剧情需要首次入场、暂离或回归时使用 set_actor_presence。")
        if (tools.canPropose) append("先将未入场角色设为 PRESENT，再安排该角色发言。")
        if (stage == StoryHostStage.SETTLEMENT) {
            append("角色状态的 target 与在场变更的 participant_id 请使用下列名册中的席位 ID。")
        }
        append("角色席位：$roster")
    }
}

internal fun containsStoryPanel(text: String): Boolean = storyPanelMarker.containsMatchIn(text)

private val storyPanelMarker = Regex("""【\s*状态卡\s*】|\[\s*状态卡\s*]|(?m)^\s*#{1,6}\s*(?:状态卡|数值面板|状态面板)\s*$""")

internal data class StorySpeechText(val cleanedText: String, val stripped: Boolean)

internal fun cleanStorySpeech(text: String, speakerName: String, streaming: Boolean = false): StorySpeechText =
    stripStoryPanelBlocks(stripStorySpeechPrefixes(text, speakerName, streaming), streaming)

internal fun stripStorySpeechPrefixes(text: String, speakerName: String?, streaming: Boolean = false): String {
    var bodyStart = 0
    while (true) {
        var bracket = bodyStart
        while (text.getOrNull(bracket)?.isWhitespace() == true) bracket++
        val close = when (text.getOrNull(bracket)) {
            '[' -> ']'
            '【' -> '】'
            else -> break
        }
        val start = bracket + 1
        val end = privateSpeechLabelEnd(text, start, close, streaming)
            ?: speakerName?.takeIf(String::isNotBlank)?.let { speakerLabelEnd(text, start, "$it$close", streaming) }
            ?: break
        bodyStart = end
    }
    return if (bodyStart == 0) text else text.substring(bodyStart).trimStart()
}

private val privateSpeechHeaders = listOf("私聊：", "私聊:")
private const val maxPrivateAudienceLength = 96

private fun privateSpeechLabelEnd(text: String, start: Int, close: Char, streaming: Boolean): Int? {
    val available = text.length - start
    val header = privateSpeechHeaders.firstOrNull { text.startsWith(it, start) } ?: return text.length.takeIf {
        streaming && privateSpeechHeaders.any { available < it.length && text.regionMatches(start, it, 0, available) }
    }
    val from = start + header.length
    var hasName = false
    // 旧标签只需明确的私聊语法。限制受众长度和句读，避免吞掉正文里的括号长句。
    for (index in from until minOf(text.length, from + maxPrivateAudienceLength + 1)) {
        val char = text[index]
        if (char == close) {
            val isLink = close == ']' && text.getOrNull(index + 1) == '('
            return (index + 1).takeIf { hasName && !isLink }
        }
        if (char in "[]【】\r\n\u2028\u2029:：。！？!?；;…“”‘’「」『』\"") return null
        if (!char.isWhitespace() && char !in "、，,") hasName = true
    }
    return text.length.takeIf { streaming && text.length - from <= maxPrivateAudienceLength }
}

private fun speakerLabelEnd(text: String, start: Int, label: String, streaming: Boolean): Int? {
    val available = text.length - start
    if (!text.regionMatches(start, label, 0, minOf(available, label.length))) return null
    val colon = start + label.length
    return when (text.getOrNull(colon)) {
        ':', '：' -> colon + 1
        null -> text.length.takeIf { streaming }
        else -> null
    }
}

internal fun stripStoryPanelBlocks(text: String, streaming: Boolean = false): StorySpeechText {
    val lines = text.lineSequence().iterator()
    val body = StringBuilder()
    val narrativeQuotes = ArrayDeque<Char>()
    var stripped = false
    var inPanel = false
    var separated = false
    var panelLevel: Int? = null
    var inPanelSubsection = false
    var fence: String? = null
    while (lines.hasNext()) {
        val line = lines.next()
        val trimmed = line.trim()
        val openedFence = fence
        if (openedFence != null) {
            val delimiter = markdownFence.matchEntire(line.trimEnd())?.groupValues?.get(1)
            if (delimiter?.startsWith(openedFence) == true) {
                fence = null
                separated = true
            }
            continue
        }
        val bracket = panelBracket.findAll(line).firstOrNull {
            storyTextBoundary(line, it.range.first, narrativeQuotes) &&
                (line[it.range.first] != '[' || line.getOrNull(it.range.last + 1) != '(')
        }
        val heading = if (narrativeQuotes.isEmpty()) panelHeading.matchEntire(trimmed) else null
        if (bracket != null || heading != null) {
            val prefix = bracket?.let { line.substring(0, it.range.first).trimEnd() }.orEmpty()
            if ((!inPanel || separated && !panelRow.containsMatchIn(prefix.trim())) && prefix.isNotBlank()) {
                if (inPanel && body.isNotEmpty() && !body.endsWith("\n\n")) body.appendLine()
                body.appendLine(prefix)
            }
            val level = heading?.groupValues?.get(1)?.length
            if (!inPanel || level != null) {
                inPanelSubsection = inPanel && level != null && panelLevel?.let { level > it } == true
                panelLevel = if (inPanel) panelLevel?.let { minOf(it, level ?: it) } ?: level else level
            }
            stripped = true
            inPanel = true
            separated = false
            continue
        }
        if (inPanel) {
            val delimiter = markdownFence.find(line)?.groupValues?.get(1)
            if (delimiter != null) {
                fence = delimiter
                continue
            }
            if (trimmed.isEmpty()) {
                separated = true
                continue
            }
            val nextHeading = markdownHeading.find(trimmed)?.groupValues?.get(1)?.length
            // Markdown 子标题仍属于面板。带括号的面板支持通过空行恢复普通段落。
            val endsSection = nextHeading != null && panelLevel?.let { nextHeading <= it } == true
            if (nextHeading != null && !endsSection && panelLevel != null) inPanelSubsection = true
            val resumesNarrative = nextHeading == null && !inPanelSubsection && separated &&
                (!panelRow.containsMatchIn(trimmed) || narrativeDialogue.containsMatchIn(trimmed))
            if (!endsSection && !resumesNarrative) continue
            if (streaming && !lines.hasNext()) continue
            inPanel = false
            if (separated && body.isNotEmpty() && !body.endsWith("\n\n")) body.appendLine()
        }
        if (streaming && !lines.hasNext()) {
            val headingPrefix = if (narrativeQuotes.isEmpty()) {
                partialPanelHeading.matchEntire(trimmed)?.groupValues?.get(1)
            } else null
            if (headingPrefix != null && panelTitles.any { it.startsWith(headingPrefix) }) break
            val partial = partialPanelBracket.find(line)?.takeIf { storyTextBoundary(line, it.range.first, narrativeQuotes) }
            body.appendLine(if (partial == null) line else line.substring(0, partial.range.first).trimEnd())
        } else {
            body.appendLine(line)
            if (trimmed.isEmpty()) narrativeQuotes.clear() else updateQuotes(line, narrativeQuotes)
        }
    }
    val cleaned = if (!stripped && !streaming) text else body.toString()
    // 只裁掉首尾空行，保留已有正文的 Markdown 缩进。
    val paragraphs = cleaned.lineSequence().dropWhile(String::isBlank).toList()
    return StorySpeechText(paragraphs.dropLastWhile(String::isBlank).joinToString("\n"), stripped)
}

internal fun canStartNewStorySpeech(text: CharSequence): Boolean =
    storyTextBoundary(text, text.length, ArrayDeque())

private fun storyTextBoundary(line: CharSequence, offset: Int, narrativeQuotes: ArrayDeque<Char>): Boolean {
    val before = line.take(offset).trimEnd()
    if (before.isEmpty()) return narrativeQuotes.isEmpty()
    if (before.last() !in "。！？.!?”’」』\"" || before.endsWith("...")) return false
    val quotes = ArrayDeque(narrativeQuotes)
    updateQuotes(before, quotes)
    return quotes.isEmpty()
}

private fun updateQuotes(text: CharSequence, quotes: ArrayDeque<Char>) {
    for (match in narrativeQuote.findAll(text)) {
        val char = match.value[0]
        if (char == quotes.lastOrNull()) quotes.removeLast()
        else quoteClosers[char]?.let(quotes::addLast)
    }
}

private val quoteClosers = mapOf('“' to '”', '‘' to '’', '「' to '」', '『' to '』', '"' to '"')
private val narrativeQuote = Regex("""[“”‘’「」『』"]""")
private val panelTitles = listOf("状态卡", "数值面板", "状态面板")
private val panelBracket = Regex("""【\h*状态卡\h*】|\[\h*状态卡\h*]""")
private val partialPanelBracket = Regex("""[【\[]\h*(?:状(?:态(?:卡\h*)?)?)?$""")
private val markdownHeading = Regex("""^(#{1,6})(?:\h+|$)""")
private val markdownFence = Regex("""^ {0,3}(\x60{3,}|~{3,})""")
private val panelHeading = Regex("""^(#{1,6})\h*(?:状态卡|数值面板|状态面板)(?:\h+#+)?$""")
private val partialPanelHeading = Regex("""^#{1,6}\h*(.*)$""")
private val panelRow = Regex("""^(?:[-+*]\h+|\d+[.)、]\h*|[|•{}\[\]]|[^：:，。！？]{1,40}[:：])""")
private val narrativeDialogue = Regex("""^[^：:，。！？]+[:：]\h*[“‘「『"].+[”’」』"][。！？…!?]?$""")
private fun wordTarget(words: Int) = if (words > 0) "篇幅约 $words 字，自然完成当前段落。" else ""
