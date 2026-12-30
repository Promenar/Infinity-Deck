package com.promenar.infinity.data.generation

data class ContextUsageEstimate(
    val systemTokens: Int,
    val summaryTokens: Int,
    val conversationTokens: Int,
    val ragTokens: Int,
    val foldedToolResults: Int,
    val modelContextTokens: Int,
    /** 当前实际请求的分层估算；父项包含全部子项，界面仅对同层求和。 */
    val categories: List<ContextUsageCategory> = emptyList(),
    /** 窗口来自实际运行时、模型配置或精确目录。估算保底值不代表模型容量。 */
    val capacityKnown: Boolean = modelContextTokens > 0,
) {
    val totalTokens: Int get() = (systemTokens.toLong() + summaryTokens + conversationTokens + ragTokens)
        .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

data class ContextUsageCategory(
    val id: String,
    val tokens: Int,
    val children: List<ContextUsageCategory> = emptyList(),
)

/** 构建器提供真实段落边界，避免把项目规则或用户指令中的同名标题当成系统段落。 */
data class ContextPromptSection(val id: String, val content: String)
