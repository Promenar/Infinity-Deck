package com.promenar.infinity.data.sync.realtime

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.sync.realtime.domain.SettingsProjector
import com.promenar.infinity.data.sync.realtime.domain.preferencePayload
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RealtimeSyncSettingsLiveReloadTest {
    @Test
    fun `运行中的接收端在账本确认前重载且后续开关保留远端模型`(): Unit = runBlocking {
        DomainFixture().use { sender ->
            DomainFixture().use { receiver ->
                ProviderManager.create(sender.preferences, sender.secrets).use { source ->
                    ProviderManager.create(receiver.preferences, receiver.secrets).use { target ->
                        receiver.registry.attachSettingsRemoteSyncBridge(SettingsRemoteSyncBridge(target))
                        source.addProvider(ProviderListItem("extra-sync", "同步测试提供商", "https://example.invalid", "", ProtocolType.OpenAI_ChatCompletions))
                        val original = model("existing")
                        source.addModel(original)
                        sender.ready(receiver.device())
                        receiver.ready(sender.device())
                        transferBaseline(sender, receiver, SyncLane.DATA)
                        transferBaseline(sender, receiver, SyncLane.SECRET)
                        val remote = model("incoming")
                        source.addModel(remote)
                        source.setPresetModel("summary", remote.id)
                        source.setPresetModel("embedding", remote.id)
                        source.setPresetModel("rerank", remote.id)
                        sender.preferences.open("rag_settings").edit().putInt("rerank_max_per_call", 19).apply()
                        sender.preferences.open("infinity_search").edit().putString("search_engine", "tavily").apply()
                        sender.preferences.open("infinity_settings").edit()
                            .putString("theme_mode", "dark").putString("language", "en")
                            .putInt("model_timeout_llm_seconds", 67)
                            .putString("media_channel_order_image", "[\"cloud:extra-sync::incoming\"]").apply()
                        source.replaceApiKey("extra-sync", byteArrayOf(7, 8, 9))
                        val capture = sender.registry.localBridge(sender.store, sender.device())
                        capture.captureLocalChangesOnce()

                        sender.transferTo(receiver, SyncLane.DATA)
                        sender.transferTo(receiver, SyncLane.SECRET)

                        assertThat(target.providers.value.single().id).isEqualTo("extra-sync")
                        val loaded = target.providerModels.value.single { it.id == remote.id }
                        assertThat(loaded.name).isEqualTo(remote.name)
                        assertThat(loaded.type).isEqualTo(remote.type)
                        assertThat(loaded.contextLength).isEqualTo(remote.contextLength)
                        assertThat(loaded.capabilities).containsExactlyElementsIn(remote.capabilities)
                        assertThat(loaded.enabled).isTrue()
                        assertThat(target.summaryModelId.value).isEqualTo(remote.id)
                        assertThat(target.embeddingModelId.value).isEqualTo(remote.id)
                        assertThat(target.rerankModelId.value).isEqualTo(remote.id)
                        assertThat(target.getProviderSummary("extra-sync")?.hasApiKey).isTrue()
                        assertThat(receiver.secrets.contains(SecretCatalog.providerApiKey("extra-sync"))).isTrue()
                        assertThat(target.modelTimeouts.value.llmSeconds).isEqualTo(67)
                        assertThat(target.mediaChannelOrders.orders.value[com.promenar.infinity.domain.mediagen.MediaGroup.IMAGE])
                            .containsExactly("cloud:extra-sync::incoming")
                        assertThat(
                            RagConfigPersistence(receiver.preferences.open("rag_settings"))
                                .loadFullConfig(migrateLegacy = false).rerankMaxPerCall,
                        ).isEqualTo(19)
                        assertThat(receiver.preferences.open("infinity_search").getString("search_engine")).isEqualTo("tavily")
                        assertThat(receiver.preferences.open("infinity_settings").getString("theme_mode")).isEqualTo("dark")
                        assertThat(receiver.preferences.open("infinity_settings").getString("language")).isEqualTo("en")

                        val receiverCapture = receiver.registry.localBridge(receiver.store, receiver.device())
                        assertThat(receiverCapture.captureLocalChangesOnce()).isEmpty()
                        target.toggleModel(original.id)
                        target.applyUserModelUpdate(original.copy(name = "接收端改名", userEditedFields = setOf("name")))
                        assertThat(receiverCapture.captureLocalChangesOnce()).isNotEmpty()
                        val settings = receiver.preferences.open("infinity_settings")
                        assertThat(settings.getStringSet("all_models", emptySet())).containsExactly(original.id, remote.id)
                        assertThat(settings.getStringSet("enabled_models", emptySet())).containsExactly(remote.id)
                        assertThat(settings.getString("model_info_${remote.id}_name")).isEqualTo(remote.name)
                        assertThat(receiver.database.realtimeSyncDao().record(
                            SyncLane.DATA.code, SyncDomain.SETTINGS.code, "settings", "all_models",
                        )?.payload?.toList()).isEqualTo(preferencePayload(setOf(original.id, remote.id))?.toList())
                        assertThat(receiverCapture.captureLocalChangesOnce()).isEmpty()
                    }
                }
            }
        }
    }

    @Test
    fun `本地开关进入投影确认窗口时读到一整个模型批次`(): Unit = runBlocking {
        DomainFixture().use { receiver ->
            ProviderManager.create(receiver.preferences, receiver.secrets).use { target ->
                val original = model("existing")
                val remote = model("incoming")
                target.addModel(original)
                receiver.ready()
                val namespace = "settings"
                val incoming = mapOf(
                    "all_models" to setOf(original.id, remote.id),
                    "all_models_order" to "${original.id},${remote.id}",
                    "enabled_models" to setOf(original.id, remote.id),
                    "model_info_${remote.id}_name" to remote.name,
                    "model_info_${remote.id}_context" to remote.contextLength,
                    "model_info_${remote.id}_user_edited_fields" to remote.userEditedFields,
                )
                for ((key, value) in incoming) {
                    receiver.receive(
                        receiver.mutation(SyncDomain.SETTINGS, namespace, key, preferencePayload(value), lamport = 500),
                        project = false,
                    )
                }
                var checked = false
                val projector = SettingsProjector(receiver.database, receiver.preferences) {
                    if (!checked) {
                        checked = true
                        assertThat(target.providerModels.value.single { it.id == remote.id }.contextLength)
                            .isEqualTo(remote.contextLength)
                        target.toggleModel(original.id)
                    }
                }
                projector.liveReload = SettingsRemoteSyncBridge(target)
                projector.projectPending()

                assertThat(checked).isTrue()
                val settings = receiver.preferences.open("infinity_settings")
                assertThat(settings.getStringSet("all_models", emptySet())).containsExactly(original.id, remote.id)
                assertThat(settings.getStringSet("enabled_models", emptySet())).containsExactly(remote.id)
                assertThat(receiver.registry.localBridge(receiver.store, receiver.device()).captureLocalChangesOnce()).isNotEmpty()
            }
        }
    }

    private fun model(id: String) = ModelInfo(
        name = "自定义 $id", id = "extra-sync::$id", description = "", enabled = true, type = "chat",
        contextLength = 12345, capabilities = listOf("vision", "function_calling"),
        providerName = "同步测试提供商", providerId = "extra-sync", remoteModelId = id,
        userEditedFields = setOf("name", "type", "contextLength", "capabilities"),
    )

    private suspend fun transferBaseline(sender: DomainFixture, receiver: DomainFixture, lane: SyncLane) {
        sender.store.openBaseline(sender.fence, lane).use { baseline ->
            val payload = baseline.inputStream.readBytes()
            try {
                receiver.projectingStore.applyBaseline(receiver.fence, VerifiedBaseline(
                    baseline.replicaEpoch, lane, baseline.baseSeq,
                    java.security.MessageDigest.getInstance("SHA-256").digest(payload), payload.inputStream(),
                ))
            } finally {
                if (lane == SyncLane.SECRET) payload.fill(0)
            }
        }
    }
}
