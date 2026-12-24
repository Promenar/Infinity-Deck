package com.promenar.infinity.ui.renderer

/**
 * 确定性修复 LLM 生成的 Mermaid 常见语法偏差，同时严守零副作用原则（不破坏任何合法 Mermaid 语法）。
 *
 * 当前覆盖 `flowchart` / `graph` 中高频模型错误：
 * 1. 裸双引号节点目标或起点（如 `B -->|"评估结论"|"文字"`、`A --> "文字"`、`"文字" --> B`）自动补全唯一节点 ID 与方括号；
 * 2. 简单方括号节点标签含未加引号的括号/特殊字符（如 `A[产品说明 (测试)]`）自动补全双引号包裹。
 */
internal fun repairMermaidSyntax(raw: String): String {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return normalized

    val lines = normalized.lines()
    val headerIndex = lines.indexOfFirst { line ->
        val trimmed = line.trim()
        trimmed.isNotEmpty() && !trimmed.startsWith("%%")
    }
    if (headerIndex < 0) return normalized

    val header = lines[headerIndex].trim()
    val isFlowchart = FLOWCHART_HEADER_REGEX.matches(header)
    if (!isFlowchart) return normalized

    var nextAutoId = 1
    fun allocateAutoNodeId(source: String): String {
        while (true) {
            val candidate = "auto_node_${nextAutoId++}"
            if (!source.contains(candidate)) return candidate
        }
    }

    val repaired = lines.mapIndexed { index, line ->
        if (index <= headerIndex) return@mapIndexed line
        val trimmed = line.trim()
        if (trimmed.isEmpty() ||
            trimmed.startsWith("%%") ||
            FLOWCHART_DIRECTIVE_REGEX.matches(trimmed)
        ) {
            return@mapIndexed line
        }
        var current = line
        current = repairBareQuotedSource(current) { allocateAutoNodeId(normalized) }
        current = repairBareQuotedTargets(current) { allocateAutoNodeId(normalized) }
        current = repairUnquotedSpecialCharsInBracketNodes(current)
        current
    }
    return repaired.joinToString("\n")
}

private val FLOWCHART_HEADER_REGEX = Regex(
    """^(?:flowchart|graph)(?:\s+(?:TB|TD|BT|RL|LR))?\s*$""",
    RegexOption.IGNORE_CASE,
)

private val FLOWCHART_DIRECTIVE_REGEX = Regex(
    """^(?:subgraph\b|end\b|direction\b|style\b|classDef\b|class\b|click\b|linkStyle\b).*""",
    RegexOption.IGNORE_CASE,
)

/**
 * 匹配流程图行首的裸引号源节点：如 `    "起点文字" --> B`
 * 仅在紧随其后出现标准连线箭头时触发，不影响合法声明。
 */
private val BARE_QUOTED_SOURCE_REGEX = Regex(
    """^(\s*)"([^"\n]+)"(\s*(?:-->|-.->|==>|---|~~~|--[ox]|o--o|x--x|<-->))""",
)

/**
 * 匹配连线箭头（及可选 `|标签|`）之后直接出现的裸引号目标节点：
 * 如 `B -->|"评估结论"|"工具调用能力太弱<br>..."` 或 `A --> "目标"`。
 * 若裸引号后面紧跟 `["` / `(` 等节点语法则跳过，避免误伤。
 */
private val BARE_QUOTED_TARGET_REGEX = Regex(
    """(-->|-.->|==>|---|~~~|--[ox]|o--o|x--x|<-->)((?:\s*\|[^|\n]*\|)?)\s*"([^"\n]+)"(?=\s*(?:$|;|-->|-.->|==>|---|~~~))""",
)

/**
 * 匹配未加引号、且内部含圆括号 `(` / `)` 或花括号/分号的普通方括号节点，如 `A[方案 (测试)]`。
 * 显式排除双括号 `[[...]]`、圆柱 `[(...)]`、平行四边形 `[/.../]`、`[\...\]` 以及已引号包裹 `["..."]`。
 */
private val UNQUOTED_SPECIAL_BRACKET_NODE_REGEX = Regex(
    """(\b[A-Za-z_][A-Za-z0-9_-]*)\[(?![\[("/\\])([^\]"\n]*[()][^\]"\n]*)\]""",
)

private fun repairBareQuotedSource(
    line: String,
    allocateId: () -> String,
): String = BARE_QUOTED_SOURCE_REGEX.replace(line) { match ->
    val indent = match.groupValues[1]
    val label = match.groupValues[2]
    val arrowSuffix = match.groupValues[3]
    val id = allocateId()
    """$indent$id["$label"]$arrowSuffix"""
}

private fun repairBareQuotedTargets(
    line: String,
    allocateId: () -> String,
): String {
    var result = line
    // 循环替换以支持链式连线 `A --> "B" --> "C"`
    while (true) {
        val next = BARE_QUOTED_TARGET_REGEX.replace(result) { match ->
            val arrow = match.groupValues[1]
            val edgeLabel = match.groupValues[2]
            val targetLabel = match.groupValues[3]
            val id = allocateId()
            """$arrow$edgeLabel $id["$targetLabel"]"""
        }
        if (next == result) break
        result = next
    }
    return result
}

private fun repairUnquotedSpecialCharsInBracketNodes(line: String): String =
    UNQUOTED_SPECIAL_BRACKET_NODE_REGEX.replace(line) { match ->
        val id = match.groupValues[1]
        val content = match.groupValues[2]
        // 若末尾是 `/` 或 `\`（梯形/反向平行四边形），跳过保持原样
        if (content.endsWith("/") || content.endsWith("\\")) {
            match.value
        } else {
            """$id["$content"]"""
        }
    }
