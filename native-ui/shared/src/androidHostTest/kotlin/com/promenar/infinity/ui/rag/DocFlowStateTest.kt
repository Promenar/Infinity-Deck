package com.promenar.infinity.ui.rag

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.jupiter.api.Test

class DocFlowStateTest {
    private val source = (1..180).joinToString("\n") { "第 $it 行海风𠀀" }

    @Test fun 跨原分块正反选区只替换一次且撤销保留方向() {
        val start = source.indexOf("第 45 行")
        val end = source.indexOf("第 148 行")
        for (range in listOf(TextRange(start,end), TextRange(end,start))) {
            val changes = mutableListOf<String>()
            val state = DocFlowState(DocEditorUiState(content = source), DocEditorScreenActions(onContentChange = { changes.add(it) }))
            state.update(TextFieldValue(source,range))
            state.mark("**","**")
            check(changes.single() == source.substring(0,start) + "**" + source.substring(start,end) + "**" + source.substring(end))
            state.undo()
            check(state.raw == source && state.value.selection == range)
            state.redo()
            check(changes.last() == changes.first())
        }
    }

    @Test fun 受保护文稿只读仍可查找与定位到末尾() {
        val state = DocFlowState(DocEditorUiState(content=source,contentAccess=DocEditorContentAccess.PerformanceProtected),
            DocEditorScreenActions(onContentChange={error("不应写入")}))
        state.mark("**","**")
        state.update(TextFieldValue("覆盖"))
        state.searchFor("第 180 行")
        check(state.raw == source && state.point == source.indexOf("第 180 行"))
    }

    @Test fun 重载不带入旧选区且连续输入不依赖宿主重组() {
        val changes = mutableListOf<String>()
        val state = DocFlowState(DocEditorUiState(content="甲"), DocEditorScreenActions(onContentChange={changes.add(it)}))
        state.update(TextFieldValue("甲乙"))
        state.update(TextFieldValue("甲乙丙"))
        check(changes == listOf("甲乙","甲乙丙"))
        state.receive("新内容")
        state.undo()
        check(state.raw=="新内容")
    }

    @Test fun 目录排除代码围栏并支持千章二分与长段有界渲染() {
        val raw="前言\n\n```kt\n# 注释\n```\n\n"+(1..1000).joinToString("\n\n"){"## 第 $it 节\n\n文本"} + "\n\n"+"𠀀".repeat(40000)
        val state = DocFlowState(DocEditorUiState(content=raw), DocEditorScreenActions())
        check(state.heads.size==1000)
        state.heads.forEachIndexed { i,h -> check(state.chapterAt(h.start)==i) }
        check(state.chunks.all { it.raw.length<=16384 && raw.startsWith(it.raw,it.start) && it.raw.lastOrNull()?.isHighSurrogate()!=true })
    }
}
