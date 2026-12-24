package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.story.agent.TheaterAgentService
import com.promenar.infinity.data.story.agent.TheaterToolException
import com.promenar.infinity.data.story.agent.TheaterError
import com.promenar.infinity.data.story.agent.theaterIssue
import com.promenar.infinity.data.story.agent.theaterActionArguments
import com.promenar.infinity.data.story.agent.validateTheaterArguments
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.story.orchestration.storyRuleProperties
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.domain.tool.ToolExecutionTargets
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

private const val initialPlayerFieldsGuide =
    "initial_state.player_fields 专放主角私密属性、资源、随身空间和现金，建房时直接传入，默认 PLAYER_PRIVATE，无需建房后再迁移。"
private const val initialSharedFieldsGuide =
    "initial_state.shared_fields 仅放时间、地点、天气等全员客观环境，上限 20 项。"
private const val theaterOpeningGuide = "opening 只写开场叙事，正文严禁手写【状态卡】文本块，状态统一由 initial_state 承载。"

internal fun theaterTools(service: TheaterAgentService): List<SkillDefinition> = listOf(
    TheaterSkill(service, "theater_query", ToolRisk.SAFE_READ,
        "capabilities 从执行常量返回全部剧场能力与动作参数；list_bookmarks 仅返回当前视角可见存档点元数据；export_transcript 按书签区间或最近条数导出当前活跃分支干净实录（默认剔除戏外导演指令并附带状态摘要）。查询剧场房间、角色、人设、世界书、场景库（list_scenes/get_scene）、房间绑定场景（list_room_scenes）、舞台插画与视频产物（list_stage_media，kind 可选 image/video）、只读资料库合集、章节、切入点可见人物及当前会话媒体。" +
            "list_library_files 查询普通资料库文档与文件夹 ID，供 external_knowledge.document_ids、folder_ids、gm_only_document_ids、gm_only_folder_ids 使用，可按名称或路径 keyword 搜索，limit 默认 50、最大 200。房间按当前模式披露，房间锁定时只给安全摘要。删除前用 preview_delete，传 kind 和 id。",
        listOf("capabilities", "list_bookmarks", "list_rooms", "get_room", "export_transcript", "list_characters", "get_character", "list_personas", "list_lorebooks",
            "list_scenes", "get_scene", "list_room_scenes", "list_stage_media",
            "get_lorebook", "probe_workspace_media", "preview_delete",
            "list_library_files", "list_library_collections", "list_collection_chapters", "list_collection_characters"),
        fields("room_id", "character_id", "lorebook_id", "scene_id", "workspace_path", "keyword", "id", "collection_id", "cutoff_doc_id",
            "from_bookmark_id", "to_bookmark_id") + mapOf(
            "offset" to integer, "cutoff_ordinal" to integer,
            "kind" to enumSchema("room", "character", "persona", "lorebook", "image", "video"),
            "limit" to integer, "recent_limit" to integer, "include_history" to boolean,
            "include_director_cues" to boolean, "include_state_delta" to boolean,
        )),
    TheaterSkill(service, "theater_character", ToolRisk.SESSION_STATE,
        "创建或更新角色卡。创建提供 name，更新提供 character_id 和要改的字段。头像和立绘通过 theater_media 绑定。",
        listOf("create", "update"), characterFields + fields("character_id", "short_description", "first_message") +
            mapOf("tags" to array(string), "alternate_greetings" to array(string))),
    TheaterSkill(service, "theater_persona", ToolRisk.SESSION_STATE,
        "创建或更新玩家人设。创建提供 name，更新提供 persona_id 和要改的字段。",
        listOf("create", "update"), fields("persona_id", "name", "description", "secret_notes")),
    TheaterSkill(service, "theater_lorebook", ToolRisk.SESSION_STATE,
        "创建或更新世界书及词条。除创建外需 lorebook_id，upsert_entries 传 entries，remove_entries 传 entry_ids。用已查询的词条 id 更新，省略 id 新增。",
        listOf("create", "update", "upsert_entries", "remove_entries"), fields("lorebook_id", "name", "description") +
            mapOf("scan_depth" to integer, "entries" to array(loreEntry), "entry_ids" to array(string))),
    TheaterSkill(service, "theater_room", ToolRisk.SESSION_STATE,
        "创建剧场或编辑未开演且未锁定的房间。初始微规则写入 initial_state.rules，初始双向关系写入 initial_relations。clone_as_draft 克隆为开场草稿（可选 include_portrait_overrides），create_bookmark 创建命名章节存档点（可省 message_id 使用活跃头），两者支持已开演房间。" + initialPlayerFieldsGuide + initialSharedFieldsGuide + theaterOpeningGuide +
            "创建提供 title 和 participants，可选 persona_id 或 inline_player。创建导演参与房间传 participation_mode=DIRECTOR，perspective 可省略或设为 DIRECTOR。演员可用 character_id 或内联资料，新建和添加时用 present、absence_note 设置初始缺席。草稿可用 set_participant_presence 传 room_id、participant_id、present 和可选 note。update_draft 提供 initial_state 时替换整份初始状态。add_participant 传 participant，bind_lorebook 传 lorebook_id。scenario 保存当前幕次、公开设定与导演幕后设定，可独立调整上下文预算、检索、图谱和快捷行动开关，host_cast_proposals_enabled 控制主持人角色变动提案。" +
            "inspect_state_board 按房间当前持久化模式列字段 ID、可见域和 revision，不接受 perspective 参数。切换导演模式须由用户操作或经 theater_admin(update_started_room) 逐次审批。" +
            "migrate_state_fields 默认预览，提交须传 dry_run=false、预览的 expected_revision 和 field_ids。玩家模式允许 shared 公开字段移入 PLAYER（PLAYER_PRIVATE），也允许同一角色卡内 PUBLIC -> ACTOR_PLAYER。防剧透锁开启时仍可收窄。其他迁移须未锁定的导演模式。导演参与房间没有 PLAYER 主角状态卡。" +
            "完整剧场搭建与状态板分层规范见 infinity-deck 技能的 references/theater.md。" +
            "kind=\"GM\" 表示无角色人设的戏外主持人，名称可省略，技术字段为 model_id、sampling、speech_model_id 和 voice_id。剧中的“系统”或“GM”使用 kind=\"CHARACTER\"。" +
            "主持人的原生工具按阶段开放。幕后规划可用 roll_dice 暗骰、set_actor_presence 调整在场、propose_next_speakers 安排出场。" +
            "常规幕后结算用 submit_host_settlement 提交动作。状态动作包括 state_define、state_update、state_remove（text、number、meter、list、inventory、clock），支持 set/add/increment/append/remove/clear，clock 状态 ACTIVE/TRIGGERED/CANCELLED。可用 relation_update 更新关系、rule_upsert/rule_remove 管理 PER_PUBLIC_TURN_DELTA、THRESHOLD_LABEL、LINEAR_SUM 三种声明式微规则（最多 20 条，防侧信道、无环无级联，手动字段及当回合 GM 修改跳过）。也可用 set_actor_presence 和 propose_player_choices。roll_dice 可传 reason，单行最多 60 字。可选意图为 choices 数组，含 2～4 项 {label, intent}，label 是最长 24 个字符的标题，intent 是最长 120 个字符的一句具体主角行动。可附带 narration_cue（最多 240 字的公开外在描写提示），供紧随其后的旁白使用。禁止在提示中写入原始数值、私聊原文、随身空间和未公开秘密。" +
            "主持人只在定向私聊简短回应，可用 state_get 查询、写入本私聊授权的状态并用 get_actor_presence 查看在场。" +
            "角色只扮演自身台词、神态和动作。NARRATOR 是公开旁白步骤，专写环境与外在因果，不占席位及受众。" +
            "rag_top_k=0 关闭动态召回，常驻与关键词世界书仍生效。预算跟随实际模型窗口，budget_preset 仅用于旧数据兼容。" +
            "rag_top_k 范围 0～20（默认 8），auto_compaction_threshold 范围 0.50～0.95（默认 0.80），" +
            "keep_recent_messages 范围 6～30（默认 12）。character_word_target 与 narrator_word_target 分别为 0～2000、0～3000，0 时角色不设目标，旁白采用自然短段节奏。" +
            "host_model_id 覆盖主持规划、结算和戏外私聊，并与主持席位模型同步。intent_expander_model_id 指定扩写模型，缺省跟随房间模型。" +
            "模型覆盖字段传 null 或空白可清除。player_intent_word_target 范围 0～1000（默认 120），0 表示不设目标。" +
            "player_intent_pov 可选 AUTO、FIRST_PERSON、SECOND_PERSON、THIRD_PERSON。default_input_mode 可选 INTENT、PROSE，默认 INTENT。" +
            "update_draft 可用 participants 按 participant_id 更新现有席位人设。",
        listOf("create", "update_draft", "add_participant", "bind_lorebook", "set_participant_presence", "inspect_state_board", "migrate_state_fields", "clone_as_draft", "create_bookmark"),
        roomFields + roomContextFields + fields("lorebook_id", "participant_id", "note", "message_id") + mapOf(
            "opening" to described(string, theaterOpeningGuide),
            "present" to boolean,
            "inline_player" to objectSchema(fields("name", "description", "secret_notes") + ("save_to_library" to boolean), "name"),
            "participant" to participant, "participants" to array(participantWithOptionalId), "lorebook_ids" to array(string),
            "initial_state" to initialStateSchema(),
            "include_portrait_overrides" to boolean,
            "initial_relations" to array(objectSchema(mapOf(
                "from" to initialActorRefSchema, "to" to initialActorRefSchema,
                "label" to string, "attitude" to integer, "note" to string,
                "visibility" to enumSchema("PUBLIC", "PLAYER_PRIVATE", "ACTOR_PLAYER", "ACTOR_SECRET", "GM_ONLY"),
            ), "from", "to", "label")),
            "dry_run" to boolean,
            "expected_revision" to integer,
            "field_ids" to array(string),
            "source_target" to described(string, "来源为 shared、PLAYER 或角色卡 ID，默认 shared。"),
            "dest_target" to described(string, "目标为 shared、PLAYER 或角色卡 ID，默认 PLAYER。"),
            "visibility" to described(enumSchema("PUBLIC", "PLAYER_PRIVATE", "ACTOR_PLAYER", "ACTOR_SECRET", "GM_ONLY"),
                "shared 仅支持 PUBLIC（全员、旁白与玩家可见）。" +
                    "PLAYER 仅支持 PLAYER_PRIVATE（主角与主持人可见，默认）或 GM_ONLY（仅主持人可见）。" +
                    "角色卡默认 ACTOR_PLAYER（主角、该角色与主持可见，其他角色和旁白不可见），也支持 ACTOR_SECRET（仅该角色与主持可见）、PUBLIC（全员外在可见）或 GM_ONLY（仅主持可见）。" +
                    "角色卡不支持 PLAYER_PRIVATE。"),
        )),
    TheaterSkill(service, "theater_media", ToolRisk.SESSION_STATE,
        "绑定或清除角色库头像（character_id）、房间普通角色席位头像（room_id 和 participant_id）或玩家身份头像（persona_id）。" +
            "绑定使用当前会话的 workspace_path，头像仅接受静态图片，可传归一化 crop。" +
            "bind_portrait 和 clear_portrait 修改角色库主立绘或七种情绪立绘之一，并同步至引用该卡且仍沿用对应库槽的房间席位。" +
            "省略 mood 时操作主立绘。房间直接使用同步后的库立绘和情绪差分。" +
            "bind_room_portrait_override 和 clear_room_portrait_override 只修改指定房间席位的多情绪临时换装包。省略 mood 绑定默认槽或清除整包；指定 mood 仅操作该情绪槽。解析仅限覆盖包内 mood -> neutral -> default -> first，set_expression 由 effectiveExpressionMoods 控制。" +
            "bind_scene_image（传 scene_id、workspace_path、可选 view_label）与 bind_room_scene_image（传 room_id、binding_id、workspace_path、可选 view_label）为场景资产或房间场景绑定静态主图或视角图；set_active_scene（传 room_id、可选 binding_id 和 view_id）切换房间当前活跃场景与视角。" +
            "crop 用于静态图裁切或动图封面。戏外主持人不可配置媒体。",
        listOf("bind_avatar", "clear_avatar", "bind_room_avatar", "clear_room_avatar", "bind_persona_avatar",
            "clear_persona_avatar", "bind_portrait", "clear_portrait", "bind_room_portrait_override", "clear_room_portrait_override",
            "bind_scene_image", "bind_room_scene_image", "set_active_scene", "set_scene_cast"),
        fields("workspace_path", "character_id", "room_id", "participant_id", "persona_id", "scene_id", "binding_id", "view_label", "view_id") + mapOf(
            "mood" to enumSchema(*StoryMood.entries.map { it.key }.toTypedArray()),
            "crop" to objectSchema(listOf("left", "top", "right", "bottom").associateWith { number },
                "left", "top", "right", "bottom"),
            "sync_cast" to boolean,
            "participant_ids" to array(string),
        )),
    TheaterSkill(service, "theater_admin", ToolRisk.AGENT_CONFIG,
        "逐次一次性审批的剧场管理，不能限时免批。reset_to_draft 重置到开场草稿，清理试演历史，防剧透锁定时拒绝。支持删除房间及库条目、更新已开演房间或演员、设置在场状态与解绑世界书。update_started_room 可用 participants 按 participant_id 更新现有席位人设。先用 theater_query 核对目标。房间防剧透锁只能由用户在剧场内解除。更新主持人仅接受 model_id、sampling、speech_model_id 和 voice_id。房间标题须为 1～120 字。narrator_model_id、host_model_id、intent_expander_model_id 传 null 或空白可清除各阶段的模型覆盖。",
        ToolExecutionTargets.theaterAdminActions.toList(),
        roomFields + roomContextFields + characterFields + fields("character_id", "lorebook_id", "participant_id", "binding_id", "note") +
            mapOf("present" to boolean, "participants" to array(participantEdit))),
)

private class TheaterSkill(
    private val service: TheaterAgentService,
    override val name: String,
    override val risk: ToolRisk,
    override val description: String,
    private val actions: List<String>,
    fields: Map<String, JsonElement>,
) : SkillDefinition {
    private val fields = fields.filterKeys { key -> theaterActionArguments.getValue(name).values.any { key in it } }
    init {
        require(actions.toSet() == theaterActionArguments.getValue(name).keys)
        require(this.fields.keys == theaterActionArguments.getValue(name).values.flatten().toSet() - "action")
    }
    override val id get() = name
    override val mcpServerId: String? = null
    override val parametersSchema = objectSchema(fields + ("action" to enumSchema(*actions.toTypedArray())), "action").toString()

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult {
        try { validateTheaterArguments(name, args) } catch (rejected: TheaterToolException) { return error(rejected) }
        if (name == "theater_admin" && (context.sourceSubagentId != null || !context.isApprovalBoundExecution)) {
            return error(TheaterToolException("此操作需要用户逐次批准", TheaterError.ACCESS_DENIED))
        }
        return try {
            ToolResult(id = name, content = service.execute(name, args, context.sessionId).toString())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (rejected: TheaterToolException) {
            error(rejected)
        } catch (_: Exception) {
            // 底层异常可能含秘密字段或宿主机路径，回执采用固定文案。
            error(TheaterToolException("剧场操作失败，请先核对目标状态", TheaterError.INTERNAL_ERROR))
        }
    }

    private fun error(failure: TheaterToolException) =
        ToolResult(id = name, status = "error", content = failure.diagnostic().toString())
}

private val string = type("string")
private val integer = type("integer")
private val number = type("number")
private val boolean = type("boolean")

private fun type(value: String) = buildJsonObject { put("type", value) }
private fun fields(vararg names: String): Map<String, JsonElement> = names.associateWith { string }

private fun enumSchema(vararg values: String) = buildJsonObject {
    put("type", "string")
    put("enum", JsonArray(values.map(::JsonPrimitive)))
}

private fun array(item: JsonElement) = buildJsonObject {
    put("type", "array")
    put("items", item)
}

private fun objectSchema(properties: Map<String, JsonElement>, vararg required: String) = buildJsonObject {
    put("type", "object")
    put("properties", JsonObject(properties))
    if (required.isNotEmpty()) put("required", JsonArray(required.map(::JsonPrimitive)))
    put("additionalProperties", false)
}

private val characterFields = fields("name", "description", "personality", "scenario", "message_examples",
    "appearance", "speech_style", "mannerisms", "boundaries",
    "system_prompt", "post_history_instructions", "secret_notes", "model_id", "speech_model_id", "voice_id") +
    ("sampling" to type("object"))

private val participantEdit get() = objectSchema(characterFields + fields("participant_id"), "participant_id")

private val nullableModelId = buildJsonObject {
    put("type", JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("null"))))
}

private val roomContextFields get() = mapOf(
    "budget_preset" to enumSchema("COMPACT", "AUTO", "DEEP"),
    "rag_enabled" to boolean,
    "rag_top_k" to integer,
    "auto_compaction_threshold" to number,
    "keep_recent_messages" to integer,
    "character_word_target" to integer,
    "narrator_word_target" to integer,
    "narrator_model_id" to nullableModelId,
    "host_model_id" to nullableModelId,
    "intent_expander_model_id" to nullableModelId,
    "player_intent_word_target" to integer,
    "player_intent_pov" to enumSchema("AUTO", "FIRST_PERSON", "SECOND_PERSON", "THIRD_PERSON"),
    "default_input_mode" to enumSchema("INTENT", "PROSE"),
    "graph_enabled" to boolean,
    "quick_choices_enabled" to boolean,
    "presence_isolation_enabled" to boolean,
    "host_cast_proposals_enabled" to boolean,
    "external_knowledge" to objectSchema(mapOf(
        "enabled" to boolean,
        "graph_enabled" to boolean,
        "spoiler_policy" to enumSchema("STRICT_CUTOFF", "GM_BACKSTAGE_INERTIA"),
        "collections" to array(objectSchema(fields("collection_id", "cutoff_doc_id") +
            ("cutoff_ordinal" to integer), "collection_id")),
        "document_ids" to array(string),
        "folder_ids" to array(string),
        "gm_only_document_ids" to array(string),
        "gm_only_folder_ids" to array(string),
    )),
    "scenario" to objectSchema(fields("current_act", "public_objective", "premise", "hidden_truth",
        "world_timeline", "private_objective")),
)

private val roomFields = fields("room_id", "title", "persona_id", "model_id") + mapOf(
    "participation_mode" to enumSchema("ROLEPLAY", "DIRECTOR"),
    "narrative_style" to enumSchema("RPG_DIALOGUE", "NOVEL_ENSEMBLE"),
    "perspective" to enumSchema("PLAYER", "DIRECTOR"),
    "scheduling" to enumSchema("MANUAL", "ROUND_ROBIN", "NATURAL", "GM_LED"),
    "spoiler_locked" to boolean,
    "allow_backstage_actions" to boolean,
    "allow_self_state_write" to boolean,
    "max_auto_replies" to integer,
)

private val participantFields = characterFields + fields("character_id", "absence_note") + mapOf(
    "present" to boolean,
    "kind" to enumSchema("CHARACTER", "GM"), "save_to_library" to boolean,
)
private val participant = objectSchema(participantFields)
private val participantWithOptionalId = objectSchema(participantFields + fields("participant_id"))

private fun initialStateSchema(): JsonObject {
    val stateField = fields("label", "unit") + mapOf(
        "key" to described(string, "以小写字母开头，使用小写字母、数字和下划线。"),
        "type" to enumSchema(*StateBoardEngine.SUPPORTED_TYPES.toTypedArray()),
        "value" to described(JsonObject(emptyMap()),
            "text 为字符串，number 为数值，meter 为 {current: 当前值, max: 上限}，list 为字符串数组，inventory 为物品对象数组，clock 为 {current,max,status,deadline?,on_trigger?}，status 支持 ${StateBoardEngine.CLOCK_STATUSES.joinToString("/")}。"),
    )
    fun field(visibility: JsonObject? = null) = objectSchema(
        stateField + if (visibility == null) emptyMap() else mapOf("visibility" to visibility), "key", "label", "type",
    )
    val card = objectSchema(mapOf(
        "actor_name" to described(string, "唯一匹配的演员名称，与 participant_index 二选一。"),
        "participant_index" to described(integer, "按演员顺序从 0 开始的索引，与 actor_name 二选一。"),
        "fields" to array(field(described(enumSchema("ACTOR_PLAYER", "ACTOR_SECRET", "PUBLIC", "GM_ONLY"),
            "默认 ACTOR_PLAYER（主角、该角色与主持可见，其他角色与旁白不可见）。ACTOR_SECRET 仅该角色与主持可见，PUBLIC 全员外在可见，GM_ONLY 仅主持可见。"))),
    ))
    return described(objectSchema(mapOf(
        "player_fields" to described(array(field(described(enumSchema("PLAYER_PRIVATE", "GM_ONLY"),
            "默认 PLAYER_PRIVATE。"))), initialPlayerFieldsGuide),
        "shared_fields" to described(array(field()), initialSharedFieldsGuide),
        "player_title" to string,
        "shared_title" to string,
        "cards" to array(card),
        "rules" to array(initialRuleSchema()),
    )), initialPlayerFieldsGuide + initialSharedFieldsGuide + theaterOpeningGuide)
}

private fun described(schema: JsonObject, description: String) =
    JsonObject(schema + ("description" to JsonPrimitive(description)))

private val loreEntry = objectSchema(fields("id", "name", "content", "position", "secondary_logic") + mapOf(
    "keys" to array(string), "secondary_keys" to array(string), "visible_roles" to array(string),
    "enabled" to boolean, "constant" to boolean, "selective" to boolean, "priority" to integer,
), "content")

private val initialActorRefSchema: JsonObject get() = buildJsonObject {
    put("description", "PLAYER、已有席位 ID，或 {actor_name} / {participant_index} 对象；participant_index 按 participants 从 0 开始。")
    put("type", JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("object"))))
    put("properties", JsonObject(fields("target", "actor_name") + ("participant_index" to integer)))
    put("additionalProperties", false)
}

private fun initialRuleSchema(): JsonObject {
    fun expand(node: JsonElement): JsonElement = when (node) {
        is JsonArray -> JsonArray(node.map(::expand))
        is JsonObject -> {
            val expanded = node.mapValues { expand(it.value) }.toMutableMap()
            val properties = node["properties"] as? JsonObject
            if (properties != null && "target" in properties && "key" in properties) {
                expanded["properties"] = JsonObject(properties + fields("actor_name") + ("participant_index" to integer))
                expanded["required"] = JsonArray(listOf(JsonPrimitive("key")))
            }
            JsonObject(expanded)
        }
        else -> node
    }
    return expand(objectSchema(storyRuleProperties, "id", "name", "kind", "target")).jsonObject
}
