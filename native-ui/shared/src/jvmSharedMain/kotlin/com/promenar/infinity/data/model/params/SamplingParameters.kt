package com.promenar.infinity.data.model.params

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

enum class SamplingParam {
    TEMPERATURE,
    TOP_P,
    TOP_K,
    MAX_TOKENS,
    FREQUENCY_PENALTY,
    PRESENCE_PENALTY,
    REPETITION_PENALTY,
}
