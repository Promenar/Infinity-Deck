package com.promenar.infinity.desktop

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.sync.realtime.DeltaBatch
import com.promenar.infinity.data.sync.realtime.DeltaEntry
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.TrustEvent
import com.promenar.infinity.data.sync.realtime.domain.preferencePayload
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.desktop.shell.DesktopAgentRuntimeSettingsViewModel
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordPolicy
import com.promenar.infinity.ui.settings.SearchConfigViewModel
import com.promenar.infinity.ui.settings.UserProfileSettingsViewModel
import com.promenar.infinity.ui.theme.InfinityAppearance
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopRealtimeSyncSettingsReloadTest {
    @TempDir
    lateinit var temporary: File

    @Test
    fun `真实桌面装配在应用远端偏好后刷新模型和设置宿主`() = runBlocking<Unit> {
        val paths = DesktopAppPaths.fromBaseDir(temporary.canonicalFile)
        val preferences = DesktopKeyValueStoreFactory(DesktopPlatformPaths(paths).prefsDir)
        preferences.open("realtime_sync").edit().putBoolean("enabled", false).commit()
        val originalLocale = Locale.getDefault()
        val views = ViewModelStore()
        try {
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                try {
                    coroutineScope { exerciseRunningGraph(graph, views, this) }
                } finally {
                    views.clear()
                }
            }
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    private suspend fun exerciseRunningGraph(
        graph: DesktopAppGraph,
        views: ViewModelStore,
        scope: kotlinx.coroutines.CoroutineScope,
    ) {
        val manager = graph.providerManager
        val viewModels = ViewModelProvider.create(views, viewModelFactory {
            initializer { DesktopAgentRuntimeSettingsViewModel(graph) }
            initializer {
                graph.platformServices.userProfileSettingsViewModel(
                    remoteChanges = graph.settingsRemoteSyncBridge.changes("settings"),
                ) { "默认用户" }
            }
            initializer { SearchConfigViewModel(graph.preferences.open("infinity_search"), graph.secretStore) }
        })
        val host = viewModels[DesktopAgentRuntimeSettingsViewModel::class]
        val profile = viewModels[UserProfileSettingsViewModel::class]
        val search = viewModels[SearchConfigViewModel::class]
        // 观察器由测试关闭，应用图仍按正式装配创建。
        val themeJob = kotlinx.coroutines.SupervisorJob(scope.coroutineContext[kotlinx.coroutines.Job])
        val theme = ThemePreferenceStore(
            graph.preferences.open("infinity_settings"),
            kotlinx.coroutines.CoroutineScope(scope.coroutineContext + themeJob),
            graph.settingsRemoteSyncBridge.changes("settings"),
        )
        try {
            theme.setAppearance(InfinityAppearance.SILVER)
            val registry = graph.realtimeSyncCoordinator.registry
            val peer = DeviceId("a".repeat(64))
            val trust = RoomPeerTrustStore(graph.database, RealtimeIdentityManager(graph.secretStore), { 100L }) { true }
            val pairing = PairingId("桌面测试配对")
            val spki = ByteArray(32) { 7 }
            val transcript = ByteArray(32) { 9 }
            val pending = trust.transition(peer, 0, TrustEvent.StartSas(pairing, spki, transcript, 1000, "测试对端", "macOS"))
            val confirmed = trust.transition(peer, pending.trustGeneration, TrustEvent.ConfirmLocal(pairing, spki, transcript, 1000, "测试对端", "macOS"))
            val prepared = trust.transition(peer, confirmed.trustGeneration, TrustEvent.MarkPrepared(pairing, transcript))
            val active = trust.transition(peer, prepared.trustGeneration, TrustEvent.Activate(pairing))
            val fence = PeerFence(peer, active.trustGeneration, 1)
            val raw = registry.createOpLogStore(trust, { it == fence }) { 100L }
            registry.seeder(raw, trust.identity().deviceId).seedExistingRecords()
            val id = "default::desk-sync"
            val changes = listOf(
                Triple("provider", "protocol_id", ProtocolType.OpenAI_ChatCompletions.persistedId),
                Triple("provider", "model", "desk-sync"),
                Triple("settings", "all_models", setOf(id)),
                Triple("settings", "enabled_models", setOf(id)),
                Triple("settings", "all_models_order", id),
                Triple("settings", "model_info_${id}_name", "桌面远端模型"),
                Triple("settings", "model_info_${id}_provider_id", "default"),
                Triple("settings", "model_info_${id}_user_edited_fields", setOf("name")),
                Triple("settings", "preset_summary_model", id),
                Triple("settings", "loop_limit", 23),
                Triple("settings", "user_name", "远端用户"),
                Triple("settings", "language", "en"),
                Triple("settings", "theme_mode", "dark"),
                Triple("rag", "memory_chunk_size", 460),
                Triple("search", "search_engine", "tavily"),
                Triple("recording_hotwords", "library", RecordingHotwordPolicy.encode(listOf(RecordingHotword("test", "远端热词")))),
            ).mapIndexed { index, (namespace, key, value) ->
                val version = 500L + index
                Mutation(SyncLane.DATA, SyncDomain.SETTINGS, namespace, key, LamportVersion(version, peer, version), preferencePayload(value))
            }

            val receiving = registry.withProjection(raw)
            receiving.applyDelta(fence, DeltaBatch("桌面测试纪元", SyncLane.DATA, listOf(DeltaEntry(1, changes))))
            val credential = Mutation(
                SyncLane.SECRET, SyncDomain.CREDENTIALS, SecretCatalog.tavilyApiKey.value, "value",
                LamportVersion(800, peer, 800), byteArrayOf(7, 8, 9),
            )
            try {
                receiving.applyDelta(fence, DeltaBatch("桌面测试纪元", SyncLane.SECRET, listOf(DeltaEntry(1, listOf(credential)))))
            } finally {
                credential.payload?.fill(0)
            }

            assertEquals("桌面远端模型", manager.providerModels.value.single { it.id == id }.name)
            assertEquals(id, manager.summaryModelId.value)
            assertTrue(manager.providerModels.value.single { it.id == id }.enabled)
            assertEquals(460, graph.wave3.memoryManager.ragConfig.memoryChunkSize)
            assertTrue(graph.recordingRuntime.controller.hotwords.value.any { it.text == "远端热词" })
            withTimeout(5_000) {
                assertEquals(23, host.budgetState.first { it.loopLimit == 23 }.loopLimit)
                assertEquals("远端用户", profile.userName.first { it == "远端用户" })
                assertEquals("en", graph.platformServices.localeController.languageTag.first { it == "en" })
                assertEquals(InfinityThemeMode.DARK, theme.state.first { it.mode == InfinityThemeMode.DARK }.mode)
                assertEquals(InfinityAppearance.SILVER, theme.state.value.appearance)
                assertTrue(search.uiState.first { it.searchEngine == "tavily" && it.hasTavilyApiKey }.hasTavilyApiKey)
            }
        } finally {
            themeJob.cancel()
        }
    }
}
