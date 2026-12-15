package com.promenar.infinity.data.manager

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.promenar.infinity.data.backup.BackupPreferencePolicy
import com.promenar.infinity.data.backup.DurableBackupPreferenceStore
import com.promenar.infinity.data.backup.PreferenceValueType
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.catalog.ModelMetadataOverride
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ModelReasoningControlMode
import com.promenar.infinity.data.model.params.ModelReasoningWireMode
import com.promenar.infinity.data.model.params.ProviderReasoningMetadata
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.RemoteModelDescriptor
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProviderManagerReasoningPersistenceTest {
    @Test
    fun `模型覆写与服务声明跨重启目录刷新和删除`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val secrets = object : SecretStore {
            private val data = mutableMapOf<SecretId, ByteArray>()
            override fun put(id: SecretId, value: ByteArray) { data[id] = value.copyOf() }
            override fun get(id: SecretId): ByteArray? = data[id]?.copyOf()
            override fun remove(id: SecretId) { data.remove(id)?.fill(0) }
            override fun contains(id: SecretId): Boolean = id in data
        }
        val manager = ProviderManager.createForTest(app, secrets)
        manager.updateMainProvider(ProtocolType.Generic_OpenAI_Compat, "https://gateway.test/v1",
            CredentialUpdate.Replace("test"), "alias")
        val metadata = ProviderReasoningMetadata(supported = true, defaultEnabled = false)
        manager.syncModelMetadata("default", "网关", RemoteModelDescriptor("alias",
            metadata = ModelMetadataOverride(reasoningMetadata = metadata)))
        val model = manager.providerModels.value.single { it.remoteModelId == "alias" }
        val config = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, ModelReasoningWireMode.REASONING_EFFORT, listOf("low", "high"))
        manager.applyUserModelUpdate(model.copy(reasoningConfig = config, userEditedFields = model.userEditedFields + "reasoningConfig"))
        val restored = ProviderManager.createForTest(app, secrets)
        restored.syncModelMetadata("default", "网关", RemoteModelDescriptor("alias"))
        restored.refreshCatalogMetadata()
        val reloaded = restored.providerModels.value.single { it.id == model.id }
        assertEquals(config, reloaded.reasoningConfig)
        assertTrue("reasoningConfig" in reloaded.userEditedFields)
        assertEquals(metadata, reloaded.providerMetadata?.reasoningMetadata)
        val route = DefaultProviderRequestRouter(restored).resolve(model.id) as ProviderResolution.Success
        assertEquals(config, route.value.config.modelReasoningConfig)
        assertEquals(metadata, route.value.config.providerReasoning)

        val settings = app.getSharedPreferences("infinity_settings", 0)
        val keys = listOf("reasoning_config", "provider_reasoning").map { "model_info_${model.id}_$it" }
        for (key in keys) {
            assertTrue(BackupPreferencePolicy.isAllowed("settings", key))
            assertEquals(PreferenceValueType.STRING, DurableBackupPreferenceStore.expectedType("settings", key))
            assertNotNull(settings.getString(key, null))
        }
        restored.applyUserModelUpdate(reloaded.copy(reasoningConfig = null))
        assertFalse(settings.contains(keys.first()))
        assertFalse("reasoningConfig" in restored.providerModels.value.single { it.id == model.id }.userEditedFields)
        restored.deleteModel(model.id)
        assertFalse(keys.any(settings::contains))
    }
}
