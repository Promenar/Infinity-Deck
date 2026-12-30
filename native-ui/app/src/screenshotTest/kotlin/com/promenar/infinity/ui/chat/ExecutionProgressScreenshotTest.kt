package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

@PreviewTest
@Preview(name = "流弦分区计划", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun executionPlanPhone() = ProgressExample()

@PreviewTest
@Preview(name = "流弦分区计划大字", widthDp = 340, heightDp = 844, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun executionPlanNarrow() = ProgressExample()

@PreviewTest
@Preview(name = "流弦大规模计划", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun executionPlanLarge() = ProgressExample(large = true)

@PreviewTest
@Preview(name = "当前轮未关联计划", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun executionNoReliableScope() = ProgressExample(linked = false)

@Composable
private fun ProgressExample(large: Boolean = false, linked: Boolean = true) {
    val names = listOf("北港", "西屿", "南岸", "东湾")
    val groups = if (large) List(16) { 64 } else listOf(16, 24, 31, 9)
    val cursor = if (large) 648 else 54
    var n = 0
    val tree = groups.mapIndexed { i, size ->
        val title = if (large) "航段 ${i + 1}" else names[i]
        TaskStep(id = "g$i", title = title, sortOrder = i, children = List(size) { j ->
            val index = n++
            TaskStep(id = "item$index", parentId = "g$i", title = "$title · 第 ${j + 1} 卷", sortOrder = j,
                status = when { index < cursor -> "done"; index == cursor -> "doing"; else -> "todo" })
        })
    }
    val calls = listOf(if (linked) "get_plan" else "list_files", "read_file", "search_files").mapIndexed { i, name -> ToolCall("c$i", name, "{}") }
    val steps = calls.flatMapIndexed { i, call ->
        val step = ExecutionStep(
            "s$i", "tool_call", call.name, call.arguments, call.id, timestamp = 1_760_000_000_000 + i * 1000L,
            taskStepId = if (linked) "item$cursor" else null,
        )
        if (i == calls.lastIndex) listOf(step)
        else listOf(step, step.copy(id = "r$i", type = "tool_result", content = if (call.name == "get_plan") """{"active":true,"planId":"g0"}""" else "已读取", timestamp = step.timestamp + 600))
    }
    val messages = listOf(
        Message("q", MessageRole.USER, "检查这一批手记的目录与引用。", createdAt = 1_760_000_000_000),
        Message("a", MessageRole.ASSISTANT, "", reasoning = "先核对卷号，再查找缺失的来源。",
            executionSteps = steps, toolCalls = calls, createdAt = 1_760_000_001_000),
    )
    InfinityTheme(preferences = InfinityThemePreferences(mode = if (large) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT)) {
        ChatScreenContent(
            state = ChatScreenState(
                uiState = ChatUiState(session = Session("scale", "agent", messages = messages, title = "海岸手记"),
                    agentName = "星澜", messages = messages, isGenerating = true, status = GenerationStatus.THINKING),
                taskPanel = taskPanelUiState(tree, isGenerating = true, goal = "海区核查"),
            ),
            actions = ChatScreenActions(),
        )
    }
}
