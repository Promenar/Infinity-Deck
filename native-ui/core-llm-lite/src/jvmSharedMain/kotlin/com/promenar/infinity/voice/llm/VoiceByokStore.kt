package com.promenar.infinity.voice.llm

import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** 非敏感配置键值存储端口（由宿主接入 SharedPreferences / Properties 文件）。 */
public interface VoiceKeyValuePort {
    public fun getString(key: String): String?
    public fun putString(key: String, value: String)
    public fun remove(key: String)
}

/** 敏感凭证加密存储端口（由宿主接入 Android Keystore / macOS Keychain）。 */
public interface VoiceSecretPort {
    public fun getSecret(key: String): String?
    public fun putSecret(key: String, value: String)
    public fun removeSecret(key: String)
    public fun containsSecret(key: String): Boolean = !getSecret(key).isNullOrBlank()
}

/** 线程安全的内存键值端口实现，供离线测试或临时无状态预览使用。 */
public class InMemoryVoiceKeyValuePort : VoiceKeyValuePort {
    private val entries = ConcurrentHashMap<String, String>()

    override fun getString(key: String): String? = entries[key]

    override fun putString(key: String, value: String) {
        entries[key] = value
    }

    override fun remove(key: String) {
        entries.remove(key)
    }

    public fun snapshot(): Map<String, String> = entries.toMap()
}

/** 线程安全的内存密钥端口实现，供离线单元测试验证凭证隔离语义。 */
public class InMemoryVoiceSecretPort : VoiceSecretPort {
    private val secrets = ConcurrentHashMap<String, String>()

    override fun getSecret(key: String): String? = secrets[key]

    override fun putSecret(key: String, value: String) {
        secrets[key] = value
    }

    override fun removeSecret(key: String) {
        secrets.remove(key)
    }

    override fun containsSecret(key: String): Boolean = secrets[key]?.isNotBlank() == true

    public fun keys(): Set<String> = secrets.keys.toSet()
}

/**
 * 极简 BYOK 配置与凭证隔离持久化仓库：
 * - [VoiceKeyValuePort] 仅存放不含任何密钥字段的 [VoiceByokConfig] JSON；
 * - [VoiceSecretPort] 按命名空间隔离槽位存放 API Key，禁止将明文密钥写入键值配置或 URL。
 */
public class VoiceByokStore(
    private val keyValuePort: VoiceKeyValuePort,
    private val secretPort: VoiceSecretPort,
    private val configStorageKey: String = DEFAULT_CONFIG_STORAGE_KEY,
    private val secretKeyPrefix: String = DEFAULT_SECRET_KEY_PREFIX,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val _state: MutableStateFlow<VoiceByokConfig>
    public val state: StateFlow<VoiceByokConfig>

    init {
        require(configStorageKey.isNotBlank()) { "配置存储键名不能为空" }
        require(secretKeyPrefix.isNotBlank()) { "密钥存储前缀不能为空" }
        _state = MutableStateFlow(readPersistedConfigOrDefault())
        state = _state.asStateFlow()
    }

    public fun loadConfig(): VoiceByokConfig = synchronized(lock) {
        val loaded = readPersistedConfigOrDefault()
        _state.value = loaded
        loaded
    }

    public fun saveConfig(config: VoiceByokConfig): VoiceByokConfig = synchronized(lock) {
        val normalizedSlot = validateKeySlotId(config.keySlotId.ifBlank { config.preset.presetId })
        val sanitizedBaseUrl = sanitizeConfiguredBaseUrl(config.baseUrl)
        val normalized = config.copy(
            baseUrl = sanitizedBaseUrl,
            modelId = config.modelId.trim(),
            keySlotId = normalizedSlot,
        )
        keyValuePort.putString(configStorageKey, json.encodeToString(VoiceByokConfig.serializer(), normalized))
        _state.value = normalized
        normalized
    }

    /** 切换到指定厂商预设并持久化，原有各预设槽位已保存的 API Key 保持独立不丢失。 */
    public fun selectPreset(
        preset: VoiceByokPreset,
        enabled: Boolean = _state.value.enabled,
    ): VoiceByokConfig = saveConfig(
        VoiceByokConfig(
            preset = preset,
            protocol = preset.protocol,
            baseUrl = preset.defaultBaseUrl,
            modelId = preset.defaultModelId,
            enabled = enabled,
            keySlotId = preset.presetId,
        ),
    )

    public fun saveApiKey(
        apiKey: String,
        slotId: String = _state.value.keySlotId,
    ): Unit = synchronized(lock) {
        val storageKey = secretStorageKeyFor(slotId)
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            secretPort.removeSecret(storageKey)
        } else {
            secretPort.putSecret(storageKey, trimmed)
        }
    }

    public fun loadApiKey(slotId: String = _state.value.keySlotId): String? = synchronized(lock) {
        secretPort.getSecret(secretStorageKeyFor(slotId))?.trim()?.takeIf { it.isNotEmpty() }
    }

    public fun hasApiKey(slotId: String = _state.value.keySlotId): Boolean = synchronized(lock) {
        secretPort.containsSecret(secretStorageKeyFor(slotId))
    }

    /** 面向设置界面的固定掩码提示，不暴露真实密钥长度或首尾字符。 */
    public fun maskedApiKeyHint(slotId: String = _state.value.keySlotId): String? =
        if (hasApiKey(slotId)) MASKED_API_KEY_HINT else null

    public fun clearApiKey(slotId: String = _state.value.keySlotId): Unit = synchronized(lock) {
        secretPort.removeSecret(secretStorageKeyFor(slotId))
    }

    /** 解析当前可用且已授权启用的云端调用目标；未启用、缺地址、缺模型或无密钥时返回 null。 */
    public fun resolveActiveTarget(): VoiceResolvedByokTarget? = synchronized(lock) {
        val current = _state.value
        if (!current.enabled) return null
        if (current.effectiveBaseUrl().isBlank() || current.effectiveModelId().isBlank()) return null
        val apiKey = loadApiKey(current.keySlotId) ?: return null
        VoiceResolvedByokTarget(config = current, apiKey = apiKey)
    }

    /** 清空配置及全部已知预设槽位与当前槽位的密钥。 */
    public fun clearAll(): Unit = synchronized(lock) {
        val activeSlot = _state.value.keySlotId
        keyValuePort.remove(configStorageKey)
        val slots = VoiceByokPreset.entries.map { it.presetId }.toSet() + activeSlot
        for (slot in slots) {
            runCatching { secretStorageKeyFor(slot) }.getOrNull()?.let(secretPort::removeSecret)
        }
        _state.value = VoiceByokConfig()
    }

    private fun readPersistedConfigOrDefault(): VoiceByokConfig {
        val raw = keyValuePort.getString(configStorageKey)?.trim()
        if (raw.isNullOrEmpty()) return VoiceByokConfig()
        val parsed = runCatching { json.decodeFromString(VoiceByokConfig.serializer(), raw) }.getOrNull()
            ?: return VoiceByokConfig()
        val validSlot = runCatching { validateKeySlotId(parsed.keySlotId.ifBlank { parsed.preset.presetId }) }
            .getOrDefault(parsed.preset.presetId)
        val validUrl = runCatching { sanitizeConfiguredBaseUrl(parsed.baseUrl) }
            .getOrDefault(parsed.preset.defaultBaseUrl)
        return parsed.copy(
            baseUrl = validUrl,
            modelId = parsed.modelId.trim(),
            keySlotId = validSlot,
        )
    }

    private fun secretStorageKeyFor(slotId: String): String =
        secretKeyPrefix + validateKeySlotId(slotId)

    private fun validateKeySlotId(rawSlotId: String): String {
        val trimmed = rawSlotId.trim()
        require(trimmed.length in 1..MAX_SLOT_ID_LENGTH && SLOT_ID_PATTERN.matches(trimmed)) {
            "无效的密钥槽位标识"
        }
        val lower = trimmed.lowercase()
        require(FORBIDDEN_SECRET_SLOT_PREFIXES.none { lower.startsWith(it) }) {
            "密钥槽位标识不得传入原始凭证"
        }
        return trimmed
    }

    private fun sanitizeConfiguredBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            throw IllegalArgumentException("Base URL 格式无效")
        }
        require(uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) {
            "Base URL 必须使用 HTTP 或 HTTPS 协议"
        }
        require(!uri.host.isNullOrBlank()) {
            "Base URL 缺少有效主机名"
        }
        require(uri.rawUserInfo.isNullOrEmpty()) {
            "Base URL 不得内嵌账号或密钥凭证"
        }
        require(uri.rawFragment == null) {
            "Base URL 不支持 URL 片段"
        }
        val rawQuery = uri.rawQuery
        if (!rawQuery.isNullOrEmpty()) {
            val queryKeys = rawQuery.split('&')
                .map { it.substringBefore('=').trim().lowercase() }
                .filter { it.isNotEmpty() }
            require(queryKeys.none { it in FORBIDDEN_QUERY_SECRET_KEYS }) {
                "Base URL 查询参数不得包含 API Key 或访问令牌"
            }
        }
        return trimmed.trimEnd('/')
    }

    public companion object {
        public const val DEFAULT_CONFIG_STORAGE_KEY: String = "voice.byok.config.v1"
        public const val DEFAULT_SECRET_KEY_PREFIX: String = "voice.byok.api_key.v1."
        public const val MASKED_API_KEY_HINT: String = "••••••••"

        private const val MAX_SLOT_ID_LENGTH = 32
        private val SLOT_ID_PATTERN = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
        private val FORBIDDEN_SECRET_SLOT_PREFIXES = listOf("sk-", "aiza", "eyj", "bearer ")
        private val FORBIDDEN_QUERY_SECRET_KEYS = setOf(
            "key",
            "api_key",
            "apikey",
            "token",
            "access_token",
            "secret",
            "authorization",
        )
    }
}
