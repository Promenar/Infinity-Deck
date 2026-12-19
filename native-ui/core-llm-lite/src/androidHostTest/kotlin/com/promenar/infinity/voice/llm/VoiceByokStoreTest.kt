package com.promenar.infinity.voice.llm

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class VoiceByokStoreTest {

    @Test
    fun `内置九家预设包含完整协议与默认地址且推荐模型配置自洽`() {
        val presets = VoiceByokPreset.entries
        assertThat(presets).hasSize(9)
        assertThat(presets.map { it.displayName }).containsExactly(
            "DeepSeek",
            "通义千问",
            "智谱",
            "Kimi",
            "MiniMax",
            "OpenAI",
            "Claude",
            "Gemini",
            "自定义",
        ).inOrder()

        presets.filter { it != VoiceByokPreset.CUSTOM }.forEach { preset ->
            assertThat(preset.defaultBaseUrl).startsWith("https://")
            assertThat(preset.recommendedModels).isNotEmpty()
            assertThat(preset.defaultModelId).isEqualTo(preset.recommendedModels.first())
            assertThat(VoiceByokPreset.fromId(preset.presetId)).isEqualTo(preset)
        }

        assertThat(VoiceByokPreset.CLAUDE.protocol).isEqualTo(VoiceByokProtocol.ANTHROPIC)
        assertThat(VoiceByokPreset.GEMINI.protocol).isEqualTo(VoiceByokProtocol.GEMINI)
        assertThat(VoiceByokPreset.CUSTOM.defaultBaseUrl).isEmpty()
        assertThat(VoiceByokPreset.CUSTOM.recommendedModels).isEmpty()
    }

    @Test
    fun `API Key 与明文配置物理隔离且序列化 JSON 绝不包含密钥`() {
        val kvPort = InMemoryVoiceKeyValuePort()
        val secretPort = InMemoryVoiceSecretPort()
        val store = VoiceByokStore(kvPort, secretPort)

        val secretKey = "sk-live-super-secret-token-998877"
        store.saveConfig(
            VoiceByokConfig(
                preset = VoiceByokPreset.DEEPSEEK,
                protocol = VoiceByokProtocol.OPENAI_COMPAT,
                baseUrl = "https://api.deepseek.com/v1/",
                modelId = "deepseek-chat",
                enabled = true,
            ),
        )
        store.saveApiKey(secretKey)

        val persistedJson = kvPort.getString(VoiceByokStore.DEFAULT_CONFIG_STORAGE_KEY)
        assertThat(persistedJson).isNotNull()
        assertThat(persistedJson).doesNotContain(secretKey)
        assertThat(persistedJson).doesNotContain("apiKey")
        assertThat(persistedJson).doesNotContain("api_key")
        assertThat(kvPort.snapshot().values.joinToString("\n")).doesNotContain(secretKey)

        assertThat(store.loadApiKey()).isEqualTo(secretKey)
        assertThat(store.hasApiKey()).isTrue()
        assertThat(store.maskedApiKeyHint()).isEqualTo(VoiceByokStore.MASKED_API_KEY_HINT)

        val resolved = store.resolveActiveTarget()
        assertThat(resolved).isNotNull()
        assertThat(resolved!!.config.baseUrl).isEqualTo("https://api.deepseek.com/v1")
        assertThat(resolved.apiKey).isEqualTo(secretKey)
        assertThat(resolved.toString()).doesNotContain(secretKey)
        assertThat(resolved.toString()).contains("apiKey=***")
    }

    @Test
    fun `切换厂商预设时各槽位密钥独立保留互不覆盖`() {
        val kvPort = InMemoryVoiceKeyValuePort()
        val secretPort = InMemoryVoiceSecretPort()
        val store = VoiceByokStore(kvPort, secretPort)

        store.selectPreset(VoiceByokPreset.DEEPSEEK, enabled = true)
        store.saveApiKey("sk-deepseek-key-11111111")

        store.selectPreset(VoiceByokPreset.CLAUDE, enabled = true)
        assertThat(store.hasApiKey()).isFalse()
        store.saveApiKey("sk-ant-claude-key-22222222")
        assertThat(store.resolveActiveTarget()?.config?.protocol).isEqualTo(VoiceByokProtocol.ANTHROPIC)
        assertThat(store.loadApiKey()).isEqualTo("sk-ant-claude-key-22222222")

        store.selectPreset(VoiceByokPreset.DEEPSEEK, enabled = true)
        assertThat(store.loadApiKey()).isEqualTo("sk-deepseek-key-11111111")

        // 重新构造实例验证持久化恢复一致性
        val reloadedStore = VoiceByokStore(kvPort, secretPort)
        assertThat(reloadedStore.loadConfig().preset).isEqualTo(VoiceByokPreset.DEEPSEEK)
        assertThat(reloadedStore.loadApiKey()).isEqualTo("sk-deepseek-key-11111111")
        assertThat(reloadedStore.loadApiKey(VoiceByokPreset.CLAUDE.presetId)).isEqualTo("sk-ant-claude-key-22222222")
    }

    @Test
    fun `拒绝在 Base URL 或槽位标识中夹带明文凭证`() {
        val store = VoiceByokStore(InMemoryVoiceKeyValuePort(), InMemoryVoiceSecretPort())

        assertThrows<IllegalArgumentException> {
            store.saveConfig(
                VoiceByokConfig(
                    preset = VoiceByokPreset.CUSTOM,
                    baseUrl = "https://user:secret@gateway.example.com/v1",
                    modelId = "gpt-5.4",
                ),
            )
        }

        assertThrows<IllegalArgumentException> {
            store.saveConfig(
                VoiceByokConfig(
                    preset = VoiceByokPreset.GEMINI,
                    protocol = VoiceByokProtocol.GEMINI,
                    baseUrl = "https://generativelanguage.googleapis.com/v1beta?key=AIzaSyDummySecret123456",
                    modelId = "gemini-2.5-flash",
                ),
            )
        }

        assertThrows<IllegalArgumentException> {
            store.saveConfig(
                VoiceByokConfig(
                    preset = VoiceByokPreset.OPENAI,
                    keySlotId = "sk-accidentally-passed-api-key",
                ),
            )
        }
    }

    @Test
    fun `未启用或缺少必要字段时 resolveActiveTarget 返回空且 clearAll 清空全部状态`() {
        val kvPort = InMemoryVoiceKeyValuePort()
        val secretPort = InMemoryVoiceSecretPort()
        val store = VoiceByokStore(kvPort, secretPort)

        store.saveConfig(VoiceByokConfig(preset = VoiceByokPreset.QWEN, enabled = false))
        store.saveApiKey("sk-qwen-secret-12345678")
        assertThat(store.resolveActiveTarget()).isNull()

        store.saveConfig(VoiceByokConfig(preset = VoiceByokPreset.CUSTOM, enabled = true))
        store.saveApiKey("sk-custom-secret-12345678")
        assertThat(store.resolveActiveTarget()).isNull()

        store.saveConfig(
            VoiceByokConfig(
                preset = VoiceByokPreset.CUSTOM,
                baseUrl = "https://llm.internal.example/v1",
                modelId = "qwen3.5-72b",
                enabled = true,
            ),
        )
        assertThat(store.resolveActiveTarget()).isNotNull()

        store.clearAll()
        assertThat(kvPort.snapshot()).isEmpty()
        assertThat(secretPort.keys()).isEmpty()
        assertThat(store.hasApiKey()).isFalse()
        assertThat(store.resolveActiveTarget()).isNull()
    }
}
