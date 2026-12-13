package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.utils.AtomicFileOps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.net.URI
import java.util.UUID

@Serializable
enum class DesktopProtocolType { OPENAI_COMPATIBLE, ANTHROPIC, GEMINI, OPENAI_RESPONSES }

@Serializable
data class DesktopModelPricing(val inputPerMillion: Double, val outputPerMillion: Double, val cacheReadPerMillion: Double? = null) {
    init { require(listOfNotNull(inputPerMillion, outputPerMillion, cacheReadPerMillion).all { it.isFinite() && it >= 0 }) { "单价必须为有限非负数" } }
}

@Serializable
data class DesktopModelEntry(
    val id: String, val remoteId: String, val displayName: String = remoteId,
    val type: String = "chat", val contextLength: Int = 128_000, val enabled: Boolean = true,
    val customPricing: DesktopModelPricing? = null,
)

@Serializable
data class DesktopProviderDraft(
    val id: String = UUID.randomUUID().toString(), val name: String,
    val protocolType: DesktopProtocolType = DesktopProtocolType.OPENAI_COMPATIBLE,
    val baseUrl: String, val enabled: Boolean = true,
    val models: List<DesktopModelEntry> = emptyList(), val hasApiKey: Boolean = false,
)

@Serializable
data class DesktopProvidersSnapshot(val providers: List<DesktopProviderDraft> = emptyList(), val defaultModelId: String? = null)
data class DesktopConnectionTestResult(val success: Boolean, val latencyMs: Long? = null, val errorCode: String? = null, val errorMessage: String? = null)
data class DesktopProviderTemplate(val name: String, val protocolType: DesktopProtocolType, val baseUrl: String)

class DesktopProviderStore internal constructor(paths: DesktopAppPaths, private val secrets: SecretStore) {
    private val file = paths.dataDir.resolve("providers.json")
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(if (file.isFile) desktopJson.decodeFromString<DesktopProvidersSnapshot>(file.readText()) else DesktopProvidersSnapshot())
    val state: StateFlow<DesktopProvidersSnapshot> = mutable.asStateFlow()
    internal var connectionTester: (suspend (String) -> DesktopConnectionTestResult)? = null

    suspend fun upsertProvider(draft: DesktopProviderDraft, apiKeyUpdate: String? = null) = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(draft.id.matches(Regex("[A-Za-z0-9_-]{1,128}")) && draft.name.isNotBlank()) { "提供商标识或名称无效" }
            val uri = URI(draft.baseUrl)
            require(uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null) { "接口地址须为不含凭据的 HTTP 地址" }
            require(draft.models.all { it.id.isNotBlank() && it.remoteId.isNotBlank() && it.contextLength > 0 }) { "模型配置无效" }
            val others = mutable.value.providers.filterNot { it.id == draft.id }
            val ids = (others.flatMap { it.models } + draft.models).map { it.id }
            require(ids.size == ids.toSet().size) { "模型标识必须全局唯一" }
            val key = keyId(draft.id)
            val old = if (apiKeyUpdate != null) secrets.get(key) else null
            try {
                if (apiKeyUpdate != null) {
                    if (apiKeyUpdate.isEmpty()) secrets.remove(key) else {
                        val bytes = apiKeyUpdate.encodeToByteArray()
                        try { secrets.put(key, bytes) } finally { bytes.fill(0) }
                    }
                }
                persist(mutable.value.copy(providers = others + draft.copy(hasApiKey = secrets.contains(key))))
            } catch (failure: Exception) {
                if (apiKeyUpdate != null) { if (old == null) secrets.remove(key) else secrets.put(key, old) }
                throw failure
            } finally { old?.fill(0) }
        }
    }

    suspend fun deleteProvider(providerId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = mutable.value.providers.filterNot { it.id == providerId }
            val previous = secrets.get(keyId(providerId))
            try {
                secrets.remove(keyId(providerId))
                persist(DesktopProvidersSnapshot(next, mutable.value.defaultModelId?.takeIf { id -> next.any { p -> p.models.any { it.id == id } } }))
            } catch (failure: Exception) { previous?.let { secrets.put(keyId(providerId), it) }; throw failure }
            finally { previous?.fill(0) }
        }
    }

    suspend fun setDefaultModel(modelId: String?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(modelId == null || mutable.value.providers.any { it.enabled && it.models.any { model -> model.id == modelId && model.enabled } }) { "默认模型不可用" }
            persist(mutable.value.copy(defaultModelId = modelId))
        }
    }

    suspend fun setModelCustomPricing(providerId: String, modelId: String, pricing: DesktopModelPricing?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(mutable.value.providers.any { it.id == providerId && it.models.any { model -> model.id == modelId } }) { "模型不存在" }
            persist(mutable.value.copy(providers = mutable.value.providers.map { provider ->
                if (provider.id != providerId) provider else provider.copy(models = provider.models.map { if (it.id == modelId) it.copy(customPricing = pricing) else it })
            }))
        }
    }

    suspend fun readApiKey(providerId: String): String? = withContext(Dispatchers.IO) {
        val bytes = secrets.get(keyId(providerId)) ?: return@withContext null
        try { bytes.decodeToString() } finally { bytes.fill(0) }
    }

    suspend fun testProviderConnection(providerId: String): DesktopConnectionTestResult = try {
        withTimeout(30_000) { checkNotNull(connectionTester) { "模型路由尚未装配" }.invoke(providerId) }
    } catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { DesktopConnectionTestResult(false, errorCode = "CONNECTION_FAILED", errorMessage = "连接失败，请检查接口地址、网络与密钥") }

    private fun persist(next: DesktopProvidersSnapshot) {
        AtomicFileOps.writeTextAtomically(file, desktopJson.encodeToString(next))
        mutable.value = next
    }

    internal fun reload() { mutable.value = if (file.isFile) desktopJson.decodeFromString(file.readText()) else DesktopProvidersSnapshot() }
    internal fun keyId(providerId: String) = SecretId("desktop_provider_key_$providerId")

    companion object {
        val templates: List<DesktopProviderTemplate> = listOf(
            DesktopProviderTemplate("OpenAI", DesktopProtocolType.OPENAI_COMPATIBLE, "https://api.openai.com"),
            DesktopProviderTemplate("Anthropic", DesktopProtocolType.ANTHROPIC, "https://api.anthropic.com"),
            DesktopProviderTemplate("Gemini", DesktopProtocolType.GEMINI, "https://generativelanguage.googleapis.com"),
            DesktopProviderTemplate("DeepSeek", DesktopProtocolType.OPENAI_COMPATIBLE, "https://api.deepseek.com"),
            DesktopProviderTemplate("MiniMax", DesktopProtocolType.OPENAI_COMPATIBLE, "https://api.minimax.io/v1"),
            DesktopProviderTemplate("Qwen", DesktopProtocolType.OPENAI_COMPATIBLE, "https://dashscope.aliyuncs.com/compatible-mode/v1"),
            DesktopProviderTemplate("OpenRouter", DesktopProtocolType.OPENAI_COMPATIBLE, "https://openrouter.ai/api/v1"),
            DesktopProviderTemplate("Ollama", DesktopProtocolType.OPENAI_COMPATIBLE, "http://localhost:11434/v1"),
            DesktopProviderTemplate("自定义", DesktopProtocolType.OPENAI_COMPATIBLE, "http://localhost:8080/v1"),
        )
    }
}
