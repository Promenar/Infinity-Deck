package com.promenar.infinity.ui.common

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.roundToInt

/**
 * 真机/模拟器 UI 几何不变量断言助手：
 * 用于验证同屏同类兄弟列表项/选项卡高度一致以及单行文本未折行。
 */
internal fun SemanticsNodeInteractionCollection.assertSiblingRowsUniformHeight(
    tolerancePx: Int = 2,
) {
    val nodes = fetchSemanticsNodes(atLeastOneRootRequired = true)
    require(nodes.size >= 2) { "至少需要 2 个兄弟行才能校验等高，当前为 ${nodes.size}" }
    val heights = nodes.map { it.boundsInRoot.height.roundToInt() }
    val minHeight = heights.min()
    val maxHeight = heights.max()
    val delta = maxHeight - minHeight
    check(delta <= tolerancePx) {
        "同组 ${nodes.size} 个兄弟行高度不一致：差值 ${delta}px > 允许容差 ${tolerancePx}px，实测高度=$heights"
    }
}

/** 断言单个文本节点在当前屏宽与字号下严格渲染为 1 行。 */
internal fun SemanticsNodeInteraction.assertSingleLineText() {
    val node = fetchSemanticsNode("assertSingleLineText")
    val results = mutableListOf<TextLayoutResult>()
    val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
    check(action != null) { "目标节点未暴露 GetTextLayoutResult，无法核验行数" }
    action.action?.invoke(results)
    check(results.isNotEmpty()) { "未获取到 TextLayoutResult" }
    val lineCount = results.first().lineCount
    check(lineCount == 1) { "预期严格单行，实际折为 $lineCount 行" }
}
