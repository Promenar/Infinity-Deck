package com.promenar.infinity.ui.chat.manager.skills

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.StateBoardRepository
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StateBoardSkillsTest : StoryTestRoom() {
    @Test fun `普通会话库存与时钟定义更新并由引擎标记触发`() = runBlocking<Unit> {
        db.agentDao().insert(AgentEntity("new-state-agent", "状态助手", createdAt = 0))
        db.sessionDao().insert(SessionEntity("new-state-session", "new-state-agent", createdAt = 0, updatedAt = 0))
        db.messageDao().insert(MessageEntity("new-owner", "new-state-session", "assistant", "", createdAt = 0))
        val repo = StateBoardRepository(db)
        val ctx = object : SkillExecutionContext {
            override val sessionId = "new-state-session"
            override val agentId = "new-state-agent"
            override val workspacePath: String? = null
            override val workspaceRootUuid = "state-workspace"
            override val assistantMessageId = "new-owner"
        }
        val define = StateDefineSkill(repo)
        val update = StateUpdateSkill(repo)
        val definition = Json.parseToJsonElement("""{"title":"探险","fields":[
            {"key":"bag","label":"库存","type":"inventory","value":[{"name":"火把","qty":2}]},
            {"key":"time","label":"时钟","type":"clock","value":{"current":0,"max":2,"on_trigger":"天亮"}}]}""").jsonObject
        assertThat(ToolSchemaValidator().validate(define.parametersSchema, definition)).isInstanceOf(ToolSchemaValidation.Valid::class.java)
        assertThat(define.execute(definition, ctx).status).isNotEqualTo("error")
        val operations = Json.parseToJsonElement("""{"operations":[{"key":"bag","op":"append","value":{"name":"火把","qty":1}},
            {"key":"time","op":"increment","value":2}]}""").jsonObject
        assertThat(update.execute(operations, ctx).status).isNotEqualTo("error")
        val fields = repo.get(ctx.sessionId)!!.board!!.fields.associateBy { it.key }
        assertThat(fields.getValue("bag").value.jsonArray.single().jsonObject["qty"]).isEqualTo(JsonPrimitive(3))
        assertThat(fields.getValue("time").value.jsonObject["status"]).isEqualTo(JsonPrimitive("TRIGGERED"))
        assertThat(fields.getValue("time").value.jsonObject["on_trigger"]).isEqualTo(JsonPrimitive("天亮"))
    }

    @Test fun `普通会话定义与更新持久化规范值且保留严格拒绝`() = runBlocking<Unit> {
        db.agentDao().insert(AgentEntity("state-agent", "状态助手", createdAt = 0))
        db.sessionDao().insert(SessionEntity("state-session", "state-agent", createdAt = 0, updatedAt = 0))
        db.messageDao().insert(MessageEntity("owner", "state-session", "assistant", "", createdAt = 0))
        val repo = StateBoardRepository(db)
        val context = object : SkillExecutionContext {
            override val sessionId = "state-session"
            override val agentId = "state-agent"
            override val workspacePath: String? = null
            override val workspaceRootUuid = "state-workspace"
            override val assistantMessageId = "owner"
        }
        val define = StateDefineSkill(repo)
        val update = StateUpdateSkill(repo)
        val definition = Json.parseToJsonElement("""{"title":"物资","fields":[
            {"key":"hp","label":"生命","type":"number","value":"40"},
            {"key":"progress","label":"进度","type":"meter","value":{"current":"100","max":"100"}},
            {"key":"bag","label":"物品","type":"list","value":{"item":["旧手机","泡面×2"]},"unit":""},
            {"key":"empty","label":"空袋","type":"list","value":""},
            {"key":"clue","label":"线索","type":"list","value":"线索A"},
            {"key":"start","label":"默认","type":"number","value":null}]}""").jsonObject
        val operations = Json.parseToJsonElement("""{"operations":[
            {"key":"hp","op":"increment","value":"-3.5"},
            {"key":"progress","op":"set","value":{"current":"77","max":"100"}},
            {"key":"bag","op":"append","value":{"item":["绳子"]}}]}""").jsonObject
        val validator = ToolSchemaValidator()
        assertThat(validator.validate(define.parametersSchema, definition)).isInstanceOf(ToolSchemaValidation.Valid::class.java)
        assertThat(validator.validate(update.parametersSchema, operations)).isInstanceOf(ToolSchemaValidation.Valid::class.java)
        assertThat(define.execute(definition, context).status).isNotEqualTo("error")
        val fields = repo.get(context.sessionId)!!.board!!.fields
        assertThat(JsonArray(fields.map { it.value }).toString())
            .isEqualTo("""[40,{"current":100,"max":100},["旧手机","泡面×2"],[],["线索A"],0]""")
        assertThat(fields[2].unit).isNull()
        assertThat(update.execute(operations, context).status).isNotEqualTo("error")
        val updated = repo.get(context.sessionId)!!
        assertThat(JsonArray(updated.board!!.fields.take(3).map { it.value }).toString())
            .isEqualTo("""[36.5,{"current":77,"max":100},["旧手机","泡面×2","绳子"]]""")

        suspend fun reject(key: String, value: String, path: String) {
            val args = Json.parseToJsonElement("""{"operations":[{"key":"$key","op":"set","value":$value}]}""").jsonObject
            val error = update.execute(args, context)
            assertThat(error.status).isEqualTo("error")
            val details = Json.parseToJsonElement(error.content).jsonObject.getValue("issues").jsonArray.single().jsonObject
            assertThat(details["path"]).isEqualTo(JsonPrimitive("/operations/0/value$path"))
            assertThat(details["example"]).isNotNull()
            assertThat(repo.get(context.sessionId)).isEqualTo(updated)
        }
        reject("hp", """{"number":40}""", "")
        reject("hp", JsonPrimitive("40点").toString(), "")
        reject("progress", JsonPrimitive("0/100").toString(), "")
        reject("progress", """{"current":0,"max":100,"min":0}""", "")
        val overflowingIncrement = update.execute(Json.parseToJsonElement(
            """{"operations":[{"key":"progress","op":"increment","value":"24"}]}""",
        ).jsonObject, context)
        val overflow = Json.parseToJsonElement(overflowingIncrement.content).jsonObject.getValue("issues").jsonArray.single().jsonObject
        assertThat(overflow["path"]).isEqualTo(JsonPrimitive("/operations/0/value"))
        assertThat(overflow["received_type"]).isEqualTo(JsonPrimitive("string"))
        val unknown = update.execute(Json.parseToJsonElement(
            """{"operations":[{"key":"private-example-key","op":"set","value":4}]}""",
        ).jsonObject, context)
        assertThat(unknown.content).contains("/operations/0/key")
        assertThat(unknown.content).doesNotContain("private-example-key")
        reject("progress", """{"current":101,"max":100}""", "/current")
        reject("bag", """{"item":[" "]}""", "/item/0")
        reject("bag", """[""]""", "/0")
        reject("bag", JsonPrimitive("").toString(), "")
    }
}
