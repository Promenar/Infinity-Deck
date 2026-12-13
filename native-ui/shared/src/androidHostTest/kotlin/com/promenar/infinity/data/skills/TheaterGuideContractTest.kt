package com.promenar.infinity.data.skills

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.story.agent.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.tool.*
import com.promenar.infinity.ui.chat.manager.SystemPromptSections
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.ui.chat.manager.skills.theaterTools
import com.promenar.infinity.ui.chat.manager.skills.StateDefineSkill
import com.promenar.infinity.ui.chat.manager.skills.StateUpdateSkill
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** 纯 JVM：真实 Schema、真实执行入口与能力矩阵共同约束内置说明。 */
class TheaterGuideContractTest {
    private val main = listOf(File("src/androidMain"), File("shared/src/androidMain"), File("native-ui/shared/src/androidMain"))
        .first { it.resolve("assets/builtin_skills/infinity-deck/references/theater.md").isFile }
    private val guide get() = main.resolve("assets/builtin_skills/infinity-deck/references/theater.md").readText()
    private fun service() = TheaterAgentService(mockk<InfinityDatabase>(relaxed = true), mockk(), mockk(), mockk(), mockk(),
        mockk(), mockk(), externalKnowledgeService = mockk())
    private fun context() = object : SkillExecutionContext {
        override val sessionId = "guide-contract"
        override val agentId = "guide-agent"
        override val workspacePath: String? = null
        override val workspaceRootUuid = "guide-workspace"
        override val isApprovalBoundExecution = true
    }
    private fun strings(value: JsonElement) = value.jsonArray.map { it.jsonPrimitive.content }.toSet()
    private fun props(schema: String) = Json.parseToJsonElement(schema).jsonObject.getValue("properties").jsonObject

    @Test fun `七工具动作参数能力矩阵与指南完全同步`() = runTest {
        val service = service()
        val definitions = theaterTools(service)
        val capabilities = service.execute("theater_query", buildJsonObject { put("action", "capabilities") }, "guide-contract")
        assertEquals(theaterCapabilities(), capabilities)
        assertEquals(7, definitions.size)
        assertEquals(theaterActionArguments.keys, definitions.map { it.name }.toSet())
        for (definition in definitions) {
            val properties = props(definition.parametersSchema)
            val actions = theaterActionArguments.getValue(definition.name)
            assertTrue(guide.contains("`${definition.name}`"))
            assertEquals(actions.keys, strings(properties.getValue("action").jsonObject.getValue("enum")))
            assertEquals(actions.values.flatten().toSet(), properties.keys)
            val declared = capabilities.getValue("tools").jsonObject.getValue(definition.name).jsonObject
            assertEquals(actions.keys, strings(declared.getValue("actions")))
            assertEquals(definition.risk.name, declared.getValue("risk").jsonPrimitive.content)
            for (action in actions.keys) assertTrue("${definition.name}/$action 缺少说明", guide.contains("`$action`"))
            assertTrue(ToolSchemaValidator().validateDefinition(definition.parametersSchema) is ToolSchemaValidation.Valid)
        }
        assertEquals(ToolExecutionTargets.theaterAdminActions, theaterActionArguments.getValue("theater_admin").keys)
        assertEquals(ToolExecutionTargets.theaterAdminActions, strings(capabilities.getValue("tools").jsonObject.getValue("theater_admin_once")))
    }

    @Test fun `全部动作两层入口拒绝未知或无效参数且不泄露键值`() = runTest {
        val service = service()
        for (definition in theaterTools(service)) {
            val actions = theaterActionArguments.getValue(definition.name)
            for ((action, allowed) in actions) {
                val wrongKeys = (actions.values.flatten().toSet() - allowed) + "private_unknown_key"
                for (key in wrongKeys) {
                    val args = buildJsonObject { put("action", action); put(key, "禁止回显的秘密样本") }
                    val failure = runCatching { service.execute(definition.name, args, "guide-contract") }.exceptionOrNull()
                    assertTrue("${definition.name}/$action/$key", failure is TheaterToolException)
                    val body = (failure as TheaterToolException).diagnostic()
                    assertEquals(JsonPrimitive("UNKNOWN_ARGUMENT"), body["code"])
                    assertEquals(allowed.sorted(), body.getValue("allowed_arguments").jsonArray.map { it.jsonPrimitive.content })
                    assertFalse(body.toString().contains("禁止回显的秘密样本"))
                    assertFalse(body.toString().contains("private_unknown_key"))
                    val skill = definition.execute(args, context())
                    assertEquals("error", skill.status)
                    assertEquals(body, Json.parseToJsonElement(skill.content))
                }
            }
        }
    }

    @Test fun `状态规则情绪枚举与实际原生工具均有明确说明`() {
        val capabilities = theaterCapabilities()
        val state = capabilities.getValue("state_board").jsonObject
        assertEquals(StateBoardEngine.SUPPORTED_TYPES, strings(state.getValue("types")))
        assertEquals(StateBoardEngine.SUPPORTED_OPS + "add", strings(state.getValue("ops")))
        assertEquals(StateBoardEngine.CLOCK_STATUSES, strings(state.getValue("clock_statuses")))
        assertEquals(StoryStateFieldVisibility.entries.map { it.name }.toSet(), strings(state.getValue("visibilities")))
        assertEquals(StoryMood.entries.map { it.key }.toSet(), strings(capabilities.getValue("portraits").jsonObject.getValue("moods")))
        assertEquals(StoryStateRuleKind.entries.map { it.name }.toSet(), strings(capabilities.getValue("rules").jsonObject.getValue("templates")))
        val values = StateBoardEngine.SUPPORTED_TYPES + storyStateUpdateOps + StateBoardEngine.CLOCK_STATUSES +
            StoryStateFieldVisibility.entries.map { it.name } + StoryMood.entries.map { it.key } + StoryStateRuleKind.entries.map { it.name }
        for (value in values) assertTrue("说明缺少 $value", guide.contains("`$value`"))
        val roomSchema = props(theaterTools(service()).single { it.name == "theater_room" }.parametersSchema)
            .getValue("initial_state").jsonObject.getValue("properties").jsonObject
        val initialTypes = roomSchema.getValue("shared_fields").jsonObject.getValue("items").jsonObject
            .getValue("properties").jsonObject.getValue("type").jsonObject.getValue("enum")
        assertEquals(StateBoardEngine.SUPPORTED_TYPES, strings(initialTypes))
        val initialFields = roomSchema.getValue("shared_fields").jsonObject.getValue("items").jsonObject.getValue("properties").jsonObject
        val initialRule = roomSchema.getValue("rules").jsonObject.getValue("items").jsonObject.getValue("properties").jsonObject
        assertEquals(StoryStateRuleKind.entries.map { it.name }.toSet(), strings(initialRule.getValue("kind").jsonObject.getValue("enum")))
        val definitions = theaterTools(service()).associateBy { it.name }
        assertEquals(StoryMood.entries.map { it.key }.toSet(), strings(props(definitions.getValue("theater_media").parametersSchema)
            .getValue("mood").jsonObject.getValue("enum")))
        assertEquals(StoryStateFieldVisibility.entries.map { it.name }.toSet(), strings(props(definitions.getValue("theater_room").parametersSchema)
            .getValue("visibility").jsonObject.getValue("enum")))
        val ordinaryFields = props(StateDefineSkill(mockk()).parametersSchema).getValue("fields").jsonObject.getValue("items").jsonObject.getValue("properties").jsonObject
        assertEquals(StateBoardEngine.SUPPORTED_TYPES, strings(ordinaryFields.getValue("type").jsonObject.getValue("enum")))
        val ordinaryOps = props(StateUpdateSkill(mockk()).parametersSchema).getValue("operations").jsonObject.getValue("items").jsonObject
            .getValue("properties").jsonObject.getValue("op").jsonObject.getValue("enum")
        assertEquals(StateBoardEngine.SUPPORTED_OPS, strings(ordinaryOps))
        for (status in StateBoardEngine.CLOCK_STATUSES) {
            assertTrue(initialFields.getValue("value").toString().contains(status))
            assertTrue(ordinaryFields.getValue("value").toString().contains(status))
        }
        val bridge = StoryToolBridge()
        val gm = seat("主持", kind = "GM")
        val actor = seat("角色")
        val base = StoryToolContext(gm, listOf(gm, actor), null, allowSelfStateWrite = true, gmRelay = true, remainingReplies = 3)
        val stages = mapOf(
            "planning" to base.copy(hostStage = StoryHostStage.PLANNING),
            "settlement" to base.copy(hostStage = StoryHostStage.SETTLEMENT),
            "world_settlement" to base.copy(hostStage = StoryHostStage.SETTLEMENT, worldSettlement = StoryWorldSettlement("source", emptyList(), com.promenar.infinity.data.local.db.entity.MessageEntity("anchor", "session", "user", "", createdAt = 0))),
            "public_character" to base.copy(actor = actor),
            "private_host" to base.copy(audience = listOf("GM", "PLAYER")),
        )
        for ((stage, ctx) in stages) {
            val actual = bridge.tools(ctx)
            assertEquals(storyNativeStageTools.getValue(stage) - if (stage == "public_character") setOf("set_expression") else emptySet(), actual.map { it.function.name }.toSet())
            val advertised = strings(capabilities.getValue("tools").jsonObject.getValue("native_stages").jsonObject.getValue(stage))
            for (tool in actual) {
                assertTrue(guide.contains("`${tool.function.name}`"))
                assertTrue(tool.function.name in advertised)
            }
        }
        val tools = bridge.tools(stages.getValue("settlement")).associateBy { it.function.name }
        fun nested(tool: String, field: String, name: String) = props(tools.getValue(tool).function.parameters)
            .getValue(field).jsonObject.getValue("items").jsonObject.getValue("properties").jsonObject.getValue(name).jsonObject.getValue("enum")
        assertEquals(StoryStateFieldVisibility.entries.map { it.name }.toSet(), strings(props(tools.getValue("state_define").function.parameters)
            .getValue("visibility").jsonObject.getValue("enum").jsonArray.filter { it != JsonNull }.let(::JsonArray)))
        assertEquals(StoryStateRuleKind.entries.map { it.name }.toSet(), strings(props(tools.getValue("rule_upsert").function.parameters)
            .getValue("kind").jsonObject.getValue("enum")))
        for (status in StateBoardEngine.CLOCK_STATUSES) assertTrue(tools.getValue("state_define").function.parameters.contains(status))
        assertEquals(StateBoardEngine.SUPPORTED_TYPES, strings(nested("state_define", "fields", "type")))
        assertEquals(storyStateUpdateOps, strings(nested("state_update", "operations", "op")))
        val actionProperties = props(tools.getValue(SETTLEMENT_TOOL).function.parameters).getValue("actions").jsonObject
            .getValue("items").jsonObject.getValue("properties").jsonObject
        assertEquals(settlementActions, strings(actionProperties.getValue("tool").jsonObject.getValue("enum")))

        val arguments = actionProperties.getValue("arguments").jsonObject
        val target = arguments.getValue("properties").jsonObject.getValue("target").jsonObject
        assertEquals(setOf("string", "object"), strings(target.getValue("type")))
        assertEquals(setOf("target", "key", "field_id"), target.getValue("properties").jsonObject.keys)
        assertEquals(setOf("target", "key"), strings(target.getValue("required")))
        assertEquals(JsonPrimitive(false), target.getValue("additionalProperties"))
        val description = arguments.getValue("description").jsonPrimitive.content
        for (action in settlementActions) assertTrue("批量参数说明缺少 $action", description.contains(action))
    }

    @Test fun `系统与技能能力指引及重置逐次审批契约`() {
        val system = SystemPromptSections.toolGuidance(setOf("theater_query", "theater_room"), generic = false)
        val skill = main.resolve("assets/builtin_skills/infinity-deck/SKILL.md").readText()
        for (text in listOf(system, skill)) {
            assertTrue(text.contains("说明、评估或排查剧场功能能力前"))
            assertTrue(text.contains("references/theater.md"))
            assertTrue(text.contains("theater_query(action=\"capabilities\")"))
            assertTrue(text.contains("read_skill_file(name=\"infinity-deck\", path=\"references/theater.md\")"))
        }
        val tool = theaterTools(service()).single { it.name == "theater_admin" }.toProtocolTool()
        val arguments = """{"action":"reset_to_draft","room_id":"room"}"""
        val target = requireNotNull(ToolExecutionTargets.extract(tool, arguments))
        assertTrue(target.contains("\"oneShot\":true"))
        assertFalse(ToolExecutionTargets.canRemember(target))
        for (mode in ExecutionMode.entries) {
            assertTrue(ToolExecutionPolicy.requiresApproval(mode, tool.function.name, ToolRisk.AGENT_CONFIG, arguments, target))
            assertNull(ToolExecutionPolicy.grantCategory(mode, tool.function.name, ToolRisk.AGENT_CONFIG, arguments, target))
        }
    }
}
