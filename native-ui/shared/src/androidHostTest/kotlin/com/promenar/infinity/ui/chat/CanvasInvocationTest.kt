package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class CanvasInvocationTest {
    @Test fun `同轮同画布多次更新只保留最后一次预览避免堆积WebView`() {
        val references = canvasTimelineReferences(listOf(
            invocation("canvas_create", """{"canvasId":"a","title":"A","version":1}"""),
            invocation("canvas_create", """{"canvasId":"b","title":"B","version":1}"""),
            invocation("canvas_update", """{"canvasId":"a","title":"A","version":2}"""),
        ))
        assertThat(references.map { it.id }).containsExactly("b", "a").inOrder()
        assertThat(references.last().version).isEqualTo(2)
    }

    @Test fun `只从成功的创建更新结果提取画布身份和版本`() {
        val result = """{"canvasId":"a","title":"统计","version":3}"""
        assertThat(canvasInvocation(invocation("canvas_create", result))?.id).isEqualTo("a")
        assertThat(canvasInvocation(invocation("canvas_update", result))?.version).isEqualTo(3)
        assertThat(canvasInvocation(invocation("canvas_read", result))).isNull()
        assertThat(canvasInvocation(invocation("web_fetch", result))).isNull()
        assertThat(canvasInvocation(invocation("canvas_create", result, failed = true))).isNull()
        for (bad in listOf("broken", "{}", "{\"canvasId\":\"\",\"version\":3}", "{\"canvasId\":\"a\",\"version\":0}", "{\"canvasId\":\"a\",\"version\":\"3\"}")) {
            assertThat(canvasInvocation(invocation("canvas_create", bad))).isNull()
        }
    }

    @Test fun `生成中画布卡锚定在产生它的步骤下方，结束后汇总为本轮产物`() {
        val nativeUiRoot = findNativeUiRoot()
        fun source(path: String) = resolveSharedSource(nativeUiRoot, "ui/$path").readText()
        val bubble = source("chat/PipelineBubble.kt")
        assertThat(bubble).contains("if (isGenerating) CanvasInvocationCards(step.steps, inline = true)")
        assertThat(bubble).contains("if (!isGenerating) CanvasInvocationCards(\n            allSteps")
        // 缩略图按固定手机宽度排版再整体缩小，卡片宽度不影响网页布局。
        assertThat(source("canvas/CanvasThumbnail.kt")).contains("internal val CanvasThumbnailVirtualWidth = 400.dp")
        val card = source("canvas/CanvasComponents.kt")
        assertThat(card).contains("ScaledCanvasThumbnail(Modifier.fillMaxSize()) {\n                    CanvasWebView(")
        assertThat(source("chat/CanvasInvocationCards.kt")).contains("Res.string.canvas_turn_artifacts")
    }

    private fun invocation(name: String, content: String, failed: Boolean = false) = ToolInvocationPresentation(listOf(
        ExecutionStep(id = "call", type = "tool_call", toolName = name),
        ExecutionStep(id = "result", type = if (failed) "error" else "tool_result", content = content),
    ))
}
