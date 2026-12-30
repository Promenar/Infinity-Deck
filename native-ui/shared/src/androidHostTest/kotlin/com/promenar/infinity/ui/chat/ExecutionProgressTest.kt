package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.*
import com.promenar.infinity.data.exec.*
import org.junit.Assert.*
import org.junit.Test

class ExecutionProgressTest {
    private val plan = taskPanelUiState(listOf(
        TaskStep("a", title = "A", status = "doing"), TaskStep("b", title = "B", status = "todo"),
    ), true)!!
    private fun messages(vararg steps: ExecutionStep) = listOf(Message("owner", MessageRole.ASSISTANT, "", executionSteps = steps.toList()))
    private val call = ExecutionStep("s", "tool_call", "search_files", toolCallId = "c")

    @Test fun unrelatedAndUnconfirmedWorkHasNoScale() {
        assertFalse(turnOwnsPlan(messages(call), plan))
        assertFalse(turnOwnsPlan(messages(call.copy(taskStepId = "old")), plan))
        assertFalse(turnOwnsPlan(messages(call.copy(taskStepId = "a")), plan))
        val success = call.copy(type = "tool_result", toolName = "initialize_plan", content = """{"planId":"a"}""")
        assertFalse(turnOwnsPlan(messages(success.copy(type = "error")), plan))
        assertFalse(turnOwnsPlan(messages(success.copy(content = """{"planId":"other"}""")), plan))
        assertFalse(turnOwnsPlan(messages(success.copy(content = "invalid")), plan))
        assertTrue(turnOwnsPlan(messages(success), plan))
        assertFalse(turnOwnsPlan(messages(success, success.copy(toolName = "drop_plan")), plan))
        assertTrue(turnOwnsPlan(messages(success.copy(toolName = "update_plan", content = """{"currentPlan":{"planId":"a"}}""")), plan))
    }

    @Test fun toolOutputIsNeverUsedToEstimateCompletion() {
        val result = call.copy(type = "tool_result", content = "100%")
        assertEquals(ScaleSource("owner", "s"), runningBatchSource(messages(call)))
        assertNull(runningBatchSource(messages(call, result)))
        assertNull(runningBatchSource(messages(call, result.copy(type = "error"))))
        assertNull(runningBatchSource(emptyList()))
    }

    @Test fun onlySuccessfulItemsContributeToDone() {
        val batch = BatchSnapshot(ToolBatchKind.SEARCH, listOf(BatchItem.DONE, BatchItem.FAILED, BatchItem.SKIPPED, BatchItem.ACTIVE))
        val progress = batch.toScale("run", "Files") { "File $it" }
        assertEquals(1, progress.panel.doneCount)
        assertEquals(4, progress.panel.totalCount)
        assertEquals(1, progress.failedIds.size)
        assertEquals("File 4", progress.panel.currentStepTitle)
        assertFalse(progress.panel.isCompleted)
    }
}
