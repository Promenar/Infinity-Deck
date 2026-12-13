package com.promenar.infinity.ui.chat

internal fun stateToolSummary(invocation: ToolInvocationPresentation): StateToolSummary? {
    val result = invocation.results.lastOrNull { it.type == "tool_result" } ?: return null
    return stateToolSummary(
        toolName = invocation.name,
        failed = invocation.failed,
        complete = invocation.complete,
        resultContent = result.content,
    )
}
