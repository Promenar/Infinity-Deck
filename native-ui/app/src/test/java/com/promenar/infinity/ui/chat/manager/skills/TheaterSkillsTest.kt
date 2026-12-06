package com.promenar.infinity.ui.chat.manager.skills

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.agent.TheaterAgentService
import com.promenar.infinity.data.story.agent.TheaterWorkspaceMedia
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.subagent.SubagentLimits
import com.promenar.infinity.data.subagent.SubagentToolProfile
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaUnavailableReason
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.tool.ToolArgumentApprovalRules
import com.promenar.infinity.domain.tool.ToolExecutionPolicy
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TheaterSkillsTest : StoryTestRoom() {
    private fun skills() = theaterTools(storyAgent())

    private fun storyAgent(): TheaterAgentService {
        val access = StoryAccessPolicy(db)
        val resolver = object : WorkspaceMediaResolver {
            override suspend fun resolve(sessionId: String, path: String): MediaResolution =
                MediaResolution.Unavailable(path, MediaUnavailableReason.NOT_FOUND)
            override suspend fun open(resolution: MediaResolution.Available): InputStream = error("文件不存在")
        }
        return TheaterAgentService(db, catalog, manager, access, StoryRunStore(db, access) { 1L },
            StoryAvatarStore(File(assets.root, "avatars")),
            TheaterWorkspaceMedia(ApplicationProvider.getApplicationContext(), resolver, assets.root))
    }

    @Test fun `完整剧场可经工具创建与查询且管理员逐次审批`() = runBlocking<Unit> {
        val definitions = skills().associateBy { it.name }
        assertThat(definitions).hasSize(7)
        suspend fun run(tool: String, body: String, approved: Boolean = false, subagent: String? = null) =
            definitions.getValue("theater_$tool").execute(Json.parseToJsonElement(body).jsonObject,
                context(approved, subagent))
        val bookId = run("lorebook", """{"action":"create","name":"设定","entries":[{"content":"公开传说"}]}""").idFromContent()
        val cardId = run("character", """{"action":"create","name":"向导","secret_notes":"藏匿物品"}""").idFromContent()
        val roomId = run("room", """{"action":"create","title":"灯塔","lorebook_ids":["$bookId"],
            "participants":[{"character_id":"$cardId"}],"inline_player":{"name":"船员","save_to_library":true},
            "opening":"灯亮了","spoiler_locked":true}""").idFromContent()
        val detail = run("query", """{"action":"get_room","room_id":"$roomId"}""").content
        assertThat(detail).contains("向导")
        assertThat(detail).contains("船员")
        assertThat(detail).doesNotContain("藏匿物品")
        assertThat(detail).doesNotContain("灯亮了")
        val admin = definitions.getValue("theater_admin").toProtocolTool()
        assertThat(admin.risk).isEqualTo(ToolRisk.AGENT_CONFIG)
        assertThat(ToolArgumentApprovalRules.requiresNonGrantableApproval("theater_admin", null)).isTrue()
        ExecutionMode.entries.forEach { mode ->
            assertThat(ToolExecutionPolicy.requiresApproval(mode, "theater_admin", admin.risk)).isTrue()
            assertThat(ToolExecutionPolicy.grantCategory(mode, "theater_admin", admin.risk)).isNull()
        }
        assertThat(SubagentLimits.toolset(listOf(admin.copy(risk = ToolRisk.SAFE_READ)), SubagentToolProfile.INHERIT)).isEmpty()
        val deletion = """{"action":"delete_room","room_id":"$roomId"}"""
        assertThat(run("admin", deletion).status).isEqualTo("error")
        assertThat(run("admin", deletion, approved = true, subagent = "子代理").status).isEqualTo("error")
        val unlock = """{"action":"update_started_room","room_id":"$roomId","spoiler_locked":false}"""
        assertThat(run("admin", unlock, approved = true).status).isEqualTo("error")
        assertThat(db.storyRoomDao().getRoom(roomId)?.spoilerLocked).isTrue()
        assertThat(run("admin", deletion, approved = true).idFromContent()).isEqualTo(roomId)
        assertThat(db.storyRoomDao().getRoom(roomId)).isNull()
    }

    private fun com.promenar.infinity.data.model.ToolResult.idFromContent() =
        Json.parseToJsonElement(content).jsonObject.getValue("id").jsonPrimitive.content

    private fun context(approved: Boolean, subagent: String?) = object : SkillExecutionContext {
        override val sessionId = "普通会话"
        override val agentId = "智能体"
        override val workspacePath: String? = null
        override val workspaceRootUuid = "工作区"
        override val isApprovalBoundExecution = approved
        override val sourceSubagentId = subagent
    }
}
