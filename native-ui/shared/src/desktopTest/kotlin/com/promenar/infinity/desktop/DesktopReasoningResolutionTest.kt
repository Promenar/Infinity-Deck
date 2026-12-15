package com.promenar.infinity.desktop

import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ModelReasoningControlMode
import com.promenar.infinity.data.model.params.ModelReasoningWireMode
import com.promenar.infinity.data.model.params.ProviderReasoningMetadata
import com.promenar.infinity.data.model.params.ReasoningDialect
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.model.params.encodeModelReasoningConfig
import com.promenar.infinity.data.model.params.encodeProviderReasoningMetadata
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.sync.realtime.SettingsRemoteSyncBridge
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.ui.chat.chatReasoningControl
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopReasoningResolutionTest {
    @TempDir lateinit var directory: File

    @Test
    fun `桌面模型目录和会话控件消费实时同步后的模型设置`() = runBlocking<Unit> {
        val stores = DesktopKeyValueStoreFactory(directory)
        val manager = ProviderManager.create(stores, InMemoryEphemeralSecretStore())
        val gemma = "gemma-4-26b-a4b-it"
        val qwen = "qwen4-30b"
        manager.updateMainProvider(ProtocolType.Generic_OpenAI_Compat, "http://127.0.0.1:11434/v1",
            CredentialUpdate.Replace("test"), gemma)
        manager.syncModelMetadata("default", "测试", gemma)
        manager.syncModelMetadata("default", "测试", qwen)
        fun control(model: String) = chatReasoningControl(
            "default::$model", manager.providers.value, manager.providerModels.value, null, null,
        )
        assertEquals(ReasoningDialect.OLLAMA_THINK, control(gemma)?.support?.dialect)
        assertEquals(ReasoningEffort.NONE, control(qwen)?.toggled())

        val bridge = SettingsRemoteSyncBridge(manager)
        val prefs = stores.open("infinity_settings")
        val qwenKey = "model_info_default::${qwen}_reasoning_config"
        val gemmaKey = "model_info_default::${gemma}_provider_reasoning"
        val config = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE, ModelReasoningWireMode.ENABLE_THINKING, defaultEnabled = false)
        bridge.applySettings(mapOf("settings" to setOf(qwenKey, gemmaKey)), write = {
            assertTrue(prefs.edit().putString(qwenKey, encodeModelReasoningConfig(config))
                .putString(gemmaKey, encodeProviderReasoningMetadata(ProviderReasoningMetadata(mandatory = true))).commit())
        }, readRecordingLibrary = { null })
        assertEquals(ReasoningDialect.ENABLE_THINKING, control(qwen)?.support?.dialect)
        assertEquals(ReasoningEffort.HIGH, control(qwen)?.toggled())
        assertNull(control(gemma))
        bridge.applySettings(mapOf("settings" to setOf(qwenKey, gemmaKey)), write = {
            assertTrue(prefs.edit().remove(qwenKey).remove(gemmaKey).commit())
        }, readRecordingLibrary = { null })
        assertEquals(ReasoningDialect.OLLAMA_THINK, control(qwen)?.support?.dialect)
        assertEquals(ReasoningDialect.OLLAMA_THINK, control(gemma)?.support?.dialect)
    }
}
