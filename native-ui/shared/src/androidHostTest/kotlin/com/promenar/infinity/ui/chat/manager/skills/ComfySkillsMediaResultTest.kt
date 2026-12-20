package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.mediagen.comfy.ComfyHost
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import com.promenar.infinity.data.mediagen.comfy.ComfyWorkflowExecutionEngine
import com.promenar.infinity.data.mediagen.comfy.ComfyWorkflowExecutionResult
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.domain.mediagen.ComfyWorkflow
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class ComfySkillsMediaResultTest {
    private val repository = mockk<ComfyRepository>()
    private val engine = mockk<ComfyWorkflowExecutionEngine>()
    private val workflow = ComfyWorkflow("workflow", "host", "测试工作流", rawWorkflowJson = JsonObject(emptyMap()))
    private val host = ComfyHost("host", "测试主机", "http://localhost:8188")
    private val skill = ComfyRunWorkflowSkill(repository, engine)

    @Test fun successfulWorkflowPreservesAllMediaAndPayloadPaths() = runTest {
        val refs = listOf(
            MediaRef("/media/a.png", "image/png", MediaKind.IMAGE, 10),
            MediaRef("/media/b.mp4", "video/mp4", MediaKind.VIDEO, 20),
            MediaRef("/media/c.png", "image/png", MediaKind.IMAGE, 30),
        )
        coEvery { engine.execute(any()) } returns ComfyWorkflowExecutionResult(
            workflow, host, refs, summary = "生成完成",
        )
        val result = skill.execute(buildJsonObject { put("workflow_id", workflow.workflowId) }, mediaTestContext)
        assertEquals(result.content, "success", result.status)
        assertEquals(refs, result.media)
        val payload = Json.parseToJsonElement(result.content).jsonObject
        assertEquals(refs.map { it.path }, payload["media"]!!.jsonArray.map { it.jsonObject["path"]!!.jsonPrimitive.content })
        assertEquals(workflow.workflowId, payload["workflow_id"]!!.jsonPrimitive.content)
    }

    @Test fun successfulWorkflowWithoutMediaKeepsNullReferenceAndEmptyPayloadArray() = runTest {
        coEvery { engine.execute(any()) } returns ComfyWorkflowExecutionResult(
            workflow, host, emptyList(), summary = "检查完成",
        )
        val result = skill.execute(buildJsonObject { put("workflow_id", workflow.workflowId) }, mediaTestContext)
        assertEquals(result.content, "success", result.status)
        assertNull(result.media)
        assertTrue(Json.parseToJsonElement(result.content).jsonObject["media"]!!.jsonArray.isEmpty())
    }
}
