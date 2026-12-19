package com.promenar.infinity.voice.llm

import java.io.IOException
import kotlinx.serialization.Serializable

/** 独立录音应用支持的极简云端文本协议族。 */
@Serializable
public enum class VoiceByokProtocol {
    OPENAI_COMPAT,
    ANTHROPIC,
    GEMINI,
}

/** 录音文本整理与热词提取支持的推理强度档位。 */
@Serializable
public enum class VoiceReasoningEffort {
    NONE,
    LOW,
}

/** 内置主流 BYOK 厂商预设，统一提供默认协议、基础端点与推荐纯文本模型列表。 */
@Serializable
public enum class VoiceByokPreset(
    public val presetId: String,
    public val displayName: String,
    public val protocol: VoiceByokProtocol,
    public val defaultBaseUrl: String,
    public val recommendedModels: List<String>,
) {
    DEEPSEEK(
        presetId = "deepseek",
        displayName = "DeepSeek",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.deepseek.com/v1",
        recommendedModels = listOf("deepseek-chat", "deepseek-v4-flash", "deepseek-reasoner"),
    ),
    QWEN(
        presetId = "qwen",
        displayName = "通义千问",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        recommendedModels = listOf("qwen-plus", "qwen-flash", "qwen3.8-flash"),
    ),
    ZHIPU(
        presetId = "zhipu",
        displayName = "智谱",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://open.bigmodel.cn/api/paas/v4",
        recommendedModels = listOf("glm-5.3-flash", "glm-5.1", "glm-5.3"),
    ),
    KIMI(
        presetId = "kimi",
        displayName = "Kimi",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.moonshot.cn/v1",
        recommendedModels = listOf("kimi-k2.6", "kimi-k2", "moonshot-v1-auto"),
    ),
    MINIMAX(
        presetId = "minimax",
        displayName = "MiniMax",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.minimax.cn/v1",
        recommendedModels = listOf("MiniMax-M3", "minimax-m3.1-flash", "MiniMax-M2.7-highspeed"),
    ),
    OPENAI(
        presetId = "openai",
        displayName = "OpenAI",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.openai.com/v1",
        recommendedModels = listOf("gpt-5.4", "gpt-5-nano", "gpt-4.1-mini"),
    ),
    CLAUDE(
        presetId = "claude",
        displayName = "Claude",
        protocol = VoiceByokProtocol.ANTHROPIC,
        defaultBaseUrl = "https://api.anthropic.com",
        recommendedModels = listOf("claude-haiku-5-5", "claude-sonnet-5-5", "claude-haiku-4-5"),
    ),
    GEMINI(
        presetId = "gemini",
        displayName = "Gemini",
        protocol = VoiceByokProtocol.GEMINI,
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        recommendedModels = listOf("gemini-3.8-flash", "gemini-3.1-flash-lite", "gemini-2.5-flash"),
    ),
    CUSTOM(
        presetId = "custom",
        displayName = "自定义",
        protocol = VoiceByokProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "",
        recommendedModels = emptyList(),
    );

    public val defaultModelId: String
        get() = recommendedModels.firstOrNull().orEmpty()

    public companion object {
        public fun fromId(id: String): VoiceByokPreset? {
            val normalized = id.trim()
            if (normalized.isEmpty()) return null
            return entries.firstOrNull {
                it.presetId.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            }
        }
    }
}

/**
 * BYOK 非敏感配置快照，可安全序列化至键值存储。
 * 结构上不包含 API Key 字段，凭证统一通过 [keySlotId] 存放于独立的 [VoiceSecretPort]。
 */
@Serializable
public data class VoiceByokConfig(
    val preset: VoiceByokPreset = VoiceByokPreset.DEEPSEEK,
    val protocol: VoiceByokProtocol = preset.protocol,
    val baseUrl: String = preset.defaultBaseUrl,
    val modelId: String = preset.defaultModelId,
    val enabled: Boolean = false,
    val keySlotId: String = preset.presetId,
) {
    public fun effectiveBaseUrl(): String = baseUrl.trim().ifEmpty { preset.defaultBaseUrl }

    public fun effectiveModelId(): String = modelId.trim().ifEmpty { preset.defaultModelId }
}

/** 已组装的运行时调用目标；[toString] 强制隐藏密钥，防止日志或异常回显泄露凭证。 */
public class VoiceResolvedByokTarget(
    public val config: VoiceByokConfig,
    public val apiKey: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VoiceResolvedByokTarget) return false
        return config == other.config && apiKey == other.apiKey
    }

    override fun hashCode(): Int = 31 * config.hashCode() + apiKey.hashCode()

    override fun toString(): String =
        "VoiceResolvedByokTarget(preset=${config.preset.presetId}, protocol=${config.protocol}, " +
            "baseUrl=${config.effectiveBaseUrl()}, modelId=${config.effectiveModelId()}, apiKey=***)"
}

/** 极简纯文本生成请求。 */
public data class VoiceTextRequest(
    val systemInstruction: String,
    val userPrompt: String,
    val maxTokens: Int? = null,
    val reasoningEffort: VoiceReasoningEffort = VoiceReasoningEffort.NONE,
    val modelId: String = "",
)

/** 统一错误分类枚举，用于重试策略、限流退避与 UI 状态提示。 */
public enum class VoiceErrorCode {
    UNAUTHORIZED,
    QUOTA_EXCEEDED,
    RATE_LIMITED,
    INVALID_REQUEST,
    CONTEXT_LENGTH_EXCEEDED,
    SERVER_ERROR,
    TIMEOUT,
    NETWORK_ERROR,
    PROTOCOL_ERROR,
}

/** 纯文本流式输出事件（思维链已在客户端侧实时剥离，[Delta] 仅包含可见正文）。 */
public sealed interface VoiceTextChunk {
    public data class Delta(
        val text: String,
    ) : VoiceTextChunk

    public data class Completed(
        val finishReason: String? = null,
    ) : VoiceTextChunk

    public data class Error(
        val code: VoiceErrorCode,
        val message: String,
        val retryable: Boolean,
        val retryAfterSeconds: Int? = null,
        val httpStatus: Int? = null,
    ) : VoiceTextChunk
}

/** 零推理成本连接探测与模型列表发现结果。 */
public sealed interface VoiceProbeResult {
    public data class Success(
        val models: List<String> = emptyList(),
        val latencyMs: Long = 0L,
    ) : VoiceProbeResult

    public data class Failure(
        val code: VoiceErrorCode,
        val message: String,
        val httpStatus: Int? = null,
        val retryAfterSeconds: Int? = null,
    ) : VoiceProbeResult
}

/** 严格的网络超时参数，区分长耗时文本流式生成与轻量连接探测。 */
public data class VoiceHttpTimeouts(
    val connectTimeoutMs: Long = 15_000L,
    val readTimeoutMs: Long = 60_000L,
    val writeTimeoutMs: Long = 30_000L,
    val streamCallTimeoutMs: Long = 240_000L,
    val probeReadTimeoutMs: Long = 15_000L,
    val probeCallTimeoutMs: Long = 15_000L,
) {
    init {
        require(connectTimeoutMs > 0L) { "connectTimeoutMs 必须大于 0" }
        require(readTimeoutMs > 0L) { "readTimeoutMs 必须大于 0" }
        require(writeTimeoutMs > 0L) { "writeTimeoutMs 必须大于 0" }
        require(streamCallTimeoutMs >= 0L) { "streamCallTimeoutMs 不能为负数" }
        require(probeReadTimeoutMs > 0L) { "probeReadTimeoutMs 必须大于 0" }
        require(probeCallTimeoutMs > 0L) { "probeCallTimeoutMs 必须大于 0" }
    }
}

/** 聚合调用或模型列表拉取遇到结构化失败时抛出的异常。 */
public class VoiceTextException(
    public val error: VoiceTextChunk.Error,
) : IOException(error.message)
