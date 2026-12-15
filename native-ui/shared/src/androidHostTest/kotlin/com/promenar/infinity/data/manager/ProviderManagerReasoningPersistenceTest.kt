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
import com.promenar.infinity.data.model.params.encodeModelReasoningConfig
import com.promenar.infinity.data.model.withRecordedUserEdits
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
    private val secrets = object : SecretStore {
        private val data = mutableMapOf<SecretId, ByteArray>()
        override fun put(id: SecretId, value: ByteArray) { data[id] = value.copyOf() }
        override fun get(id: SecretId): ByteArray? = data[id]?.copyOf()
        override fun remove(id: SecretId) { data.remove(id)?.fill(0) }
        override fun contains(id: SecretId): Boolean = id in data
    }

    @Test
    fun `模型覆写与服务声明跨重启目录刷新和删除`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = configuredManager(app)
        val metadata = ProviderReasoningMetadata(supported = true, defaultEnabled = false)
        manager.syncModelMetadata("default", "网关", RemoteModelDescriptor("alias",
            metadata = ModelMetadataOverride(reasoningMetadata = metadata)))
        val model = manager.providerModels.value.single { it.remoteModelId == "alias" }
        val config = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, ModelReasoningWireMode.REASONING_EFFORT, listOf("low", "high"))
        manager.applyUserModelUpdate(model.copy(reasoningConfig = config).withRecordedUserEdits(model))
        manager.close()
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
        val submitted = reloaded.copy(reasoningConfig = null).withRecordedUserEdits(reloaded)
        assertTrue("reasoningConfig" in submitted.userEditedFields)
        restored.applyUserModelUpdate(submitted)
        val cleared = restored.providerModels.value.single { it.id == model.id }
        assertNull(cleared.reasoningConfig)
        assertFalse("reasoningConfig" in cleared.userEditedFields)
        assertFalse(settings.contains(keys.first()))
        assertFalse("reasoningConfig" in settings.getStringSet("model_info_${model.id}_user_edited_fields", emptySet()).orEmpty())

        restored.close()
        val restarted = ProviderManager.createForTest(app, secrets)
        val persisted = restarted.providerModels.value.single { it.id == model.id }
        assertNull(persisted.reasoningConfig)
        assertFalse("reasoningConfig" in persisted.userEditedFields)
        assertEquals(metadata, persisted.providerMetadata?.reasoningMetadata)
        restarted.deleteModel(model.id)
        assertFalse(keys.any(settings::contains))
        restarted.close()
    }

    @Test
    fun `显式自动模式也清除已保存的覆写`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = configuredManager(app)
        val model = manager.providerModels.value.single { it.remoteModelId == "alias" }
        val config = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE)
        manager.applyUserModelUpdate(model.copy(reasoningConfig = config).withRecordedUserEdits(model))
        val overridden = manager.providerModels.value.single { it.id == model.id }
        assertEquals(config, overridden.reasoningConfig)

        val submitted = overridden.copy(reasoningConfig = ModelReasoningConfig(ModelReasoningControlMode.AUTO))
            .withRecordedUserEdits(overridden)
        manager.applyUserModelUpdate(submitted)

        val cleared = manager.providerModels.value.single { it.id == model.id }
        assertNull(cleared.reasoningConfig)
        assertFalse("reasoningConfig" in cleared.userEditedFields)
        val settings = app.getSharedPreferences("infinity_settings", 0)
        assertFalse(settings.contains("model_info_${model.id}_reasoning_config"))
    }

    @Test
    fun `旧编辑快照只改名称时保留远端新增和替换的覆写`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = configuredManager(app)
        val displayed = manager.providerModels.value.single { it.remoteModelId == "alias" }
        assertNull(displayed.reasoningConfig)
        val settings = app.getSharedPreferences("infinity_settings", 0)
        val key = "model_info_${displayed.id}_reasoning_config"
        fun model() = manager.providerModels.value.single { it.id == displayed.id }
        fun syncReasoning(config: ModelReasoningConfig) {
            manager.applyRemoteConfiguration(reloadProviders = false, reloadModels = true) {
                assertTrue(settings.edit().putString(key, encodeModelReasoningConfig(config)).commit())
            }
            assertEquals(config, model().reasoningConfig)
        }

        val first = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE)
        syncReasoning(first)
        manager.applyUserModelUpdate(displayed.copy(name = "首次改名").withRecordedUserEdits(displayed))
        val renamed = model()
        assertEquals("首次改名", renamed.name)
        assertEquals(first, renamed.reasoningConfig)
        assertTrue("reasoningConfig" in renamed.userEditedFields)

        val second = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, levels = listOf("low", "high"))
        syncReasoning(second)
        manager.applyUserModelUpdate(renamed.copy(name = "再次改名").withRecordedUserEdits(renamed))
        assertEquals("再次改名", model().name)
        assertEquals(second, model().reasoningConfig)
        assertTrue("reasoningConfig" in model().userEditedFields)
        assertEquals(encodeModelReasoningConfig(second), settings.getString(key, null))
    }

    private fun configuredManager(app: Application): ProviderManager = ProviderManager.createForTest(app, secrets).apply {
        updateMainProvider(ProtocolType.Generic_OpenAI_Compat, "https://gateway.test/v1",
            CredentialUpdate.Replace("test"), "alias")
    }
}
