package com.promenar.infinity.data.model.params

import kotlin.math.abs

/** 推理强度档位，取值即各厂商请求体里的字符串。 */
enum class ReasoningEffort(val wireName: String) {
    NONE("none"),
    MINIMAL("minimal"),
    LOW("low"),
    MEDIUM("medium"),
    HIGH("high"),
    XHIGH("xhigh"),
    MAX("max");

    companion object {
        fun fromWireName(value: String?): ReasoningEffort? = entries.firstOrNull { it.wireName == value }

        /** 会话显式选择“模型默认”、不沿用助手档位时保存的取值；解析为 null，请求不发送推理字段。 */
        const val MODEL_DEFAULT_WIRE_NAME = "default"
    }
}

/** 推理字段的写法；字段外形（顶层、嵌套、Anthropic、Gemini）由协议决定。 */
enum class ReasoningDialect {
    /** `reasoning_effort` / `reasoning.effort`，关闭时发 none。 */
    EFFORT,
    /** `thinking` 自适应 + `output_config.effort`。 */
    CLAUDE,
    /** 旧版 Claude：`thinking.enabled` + `budget_tokens`，只能开关。 */
    CLAUDE_BUDGET,
    /** `thinkingConfig.thinkingLevel`。 */
    GEMINI_LEVEL,
    /** `thinkingConfig.thinkingBudget`（Gemini 2.5）。 */
    GEMINI_BUDGET,
    /** `thinking.type` 开关，可另带强度字段（DeepSeek、GLM、MiniMax、Kimi K2.6）。 */
    THINKING_TYPE,
    /** `enable_thinking` 开关（通义千问混合思考模型）。 */
    ENABLE_THINKING,
    CHAT_TEMPLATE_ENABLE_THINKING,
    OLLAMA_THINK,
    LOCAL_TEMPLATE,
}

data class ReasoningSupport(
    val dialect: ReasoningDialect,
    /** 可选强度，从低到高；为空表示只能开关。 */
    val levels: List<ReasoningEffort>,
    val canDisable: Boolean,
    /** 不发送推理字段时模型的行为：NONE 为默认不思考，null 为文档未写明。 */
    val defaultEffort: ReasoningEffort?,
) {
    val isToggleOnly: Boolean get() = levels.isEmpty()

    /**
     * 把会话里保存的档位换成本模型可发送的值，null 表示按模型默认、不发送推理字段。
     * 只能开关的模型以 [ReasoningEffort.HIGH] 表示“开启”；不支持的档位取最接近的一档，距离相同取较高一档。
     */
    fun effective(stored: ReasoningEffort?): ReasoningEffort? = when {
        stored == null -> null
        stored == ReasoningEffort.NONE -> if (canDisable) ReasoningEffort.NONE else null
        isToggleOnly -> ReasoningEffort.HIGH
        else -> levels.minWith(compareBy<ReasoningEffort> { abs(it.ordinal - stored.ordinal) }.thenByDescending { it.ordinal })
    }

    /** 这一档实际是否在思考；模型默认未写明时按思考处理，以便保守地剔除采样参数。 */
    fun thinks(effective: ReasoningEffort?): Boolean = (effective ?: defaultEffort) != ReasoningEffort.NONE
}

enum class LocalReasoningTemplateKind { NONE, THINK_TAG, GEMMA4_CHANNEL }

data class LocalReasoningProfile(
    val support: ReasoningSupport?,
    val thinksByDefault: Boolean,
    val templateKind: LocalReasoningTemplateKind = LocalReasoningTemplateKind.NONE,
)
