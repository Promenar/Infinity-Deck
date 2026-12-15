package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.skills.FileSkillCatalog
import com.promenar.infinity.data.skills.store.SkillChannel
import com.promenar.infinity.data.skills.store.SkillStoreRepository
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopKeepAliveController
import com.promenar.infinity.desktop.monitorDesktopSkillStore
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.runDesktopRealtimeWork
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingVoicePerson
import com.promenar.infinity.recording.RecordingVoiceSample
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.ui.story.DesktopTheaterRuntimeHost
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopSyncAndKeepAliveParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `实时同步首次启动失败后退避重试且巡检失败不终止后续巡检`() = runTest {
        var starts = 0
        var polls = 0
        val failures = mutableListOf<String>()
        val work = backgroundScope.launch {
            runDesktopRealtimeWork(
                start = { if (++starts == 1) throw IOException("注入首次启动失败") },
                refreshPaths = { if (++polls == 1) throw IOException("注入首次巡检失败") },
                reportFailure = { _, code -> failures += code },
            )
        }

        runCurrent()
        assertEquals(1, starts)
        assertEquals(listOf("SYNC_START_FAILED"), failures)
        advanceTimeBy(999)
        runCurrent()
        assertEquals(1, starts)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, starts)
        repeat(2) {
            advanceTimeBy(10_000)
            runCurrent()
        }
        assertEquals(2, polls)
        assertEquals(2, starts)
        assertEquals(listOf("SYNC_START_FAILED", "SYNC_RUNTIME_FAILED"), failures)
        work.cancelAndJoin()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(2, polls)
    }

    @Test
    fun `实时同步启动取消直接向上透传`() = runTest {
        val cancelled = CancellationException("模拟取消")
        val failure = runCatching {
            runDesktopRealtimeWork(
                start = { throw cancelled },
                refreshPaths = { error("取消后不应巡检") },
                reportFailure = { _, _ -> error("取消不应记作失败") },
            )
        }.exceptionOrNull()
        assertTrue(failure === cancelled)
    }

    @Test
    fun `技能商店离线仍监听目录修订且恢复联网后继续定期检查`() = runTest {
        val online = MutableStateFlow(false)
        val revision = MutableStateFlow(0L)
        var checks = 0
        val rescans = mutableListOf<Long>()
        val monitor = backgroundScope.launch {
            monitorDesktopSkillStore(
                revisions = revision,
                online = online,
                maybeAutoCheck = { if (++checks == 1) throw IOException("注入首次检查失败") },
                rescan = {
                    rescans += revision.value
                    if (revision.value == 0L) throw IOException("注入首次扫描失败")
                },
            )
        }
        runCurrent()
        assertEquals(0, checks)
        revision.value = 1L
        runCurrent()
        assertEquals(listOf(0L, 1L), rescans)

        online.value = true
        runCurrent()
        assertEquals(1, checks)
        advanceTimeBy(15 * 60_000L)
        runCurrent()
        assertEquals(2, checks)
        online.value = false
        advanceTimeBy(15 * 60_000L)
        runCurrent()
        assertEquals(2, checks)

        monitor.cancelAndJoin()
        online.value = true
        revision.value = 2L
        advanceTimeBy(15 * 60_000L)
        runCurrent()
        assertEquals(2, checks)
        assertEquals(listOf(0L, 1L), rescans)
    }

    @Test
    fun `技能商店自动检查复用共享偏好与二十四小时节流`() = runBlocking<Unit> {
        val settings = DesktopKeyValueStoreFactory(directory.resolve("preferences")).open("infinity_settings")
        var now = 10 * 24 * 60 * 60_000L
        var requests = 0
        HttpClient(MockEngine {
            requests++
            respond("", HttpStatusCode.ServiceUnavailable)
        }).use { http ->
            val catalog = FileSkillCatalog(directory.resolve("skills"), settings, directory.resolve("state"))
            val store = SkillStoreRepository(
                http, catalog, settings, directory.resolve("cache"), SkillChannel.SIDELOAD, 1, clock = { now },
            )
            assertTrue(settings.edit().putBoolean("skill_store_auto_check", false).commit())
            store.maybeAutoCheck()
            assertEquals(0, requests)
            store.setAutoCheck(true)
            store.maybeAutoCheck()
            store.maybeAutoCheck()
            assertEquals(1, requests)
            assertEquals(now, settings.getLong("skill_store_last_checked", 0))
            now += 24 * 60 * 60_000L + 1
            store.maybeAutoCheck()
            assertEquals(2, requests)
        }
    }

    @Test
    fun `只有剧场运行时保持托盘忙碌并触发现有退出确认`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val room = graph.storyRoomManager.createRoom(StoryRoomDraft(
                title = "托盘测试",
                participants = listOf(StoryParticipantDraft.host(), StoryParticipantDraft("测试角色")),
                opening = "开场",
            ))
            val dao = graph.database.storyRoomDao()
            val run = StoryRunEntity(
                id = "tray-run", sessionId = room.sessionId, requestKey = "tray-request", requestJson = "{}",
                kind = "NARRATOR_ADVANCE", status = "RUNNING", activeSlot = "THEATER_GLOBAL", ownerToken = "fixture",
                fence = 1, expectedHeadRevision = room.headRevision, expectedPolicyRevision = room.policyRevision,
                baseMessageId = room.activeHeadMessageId, checkpointJson = "{}", createdAt = 1, updatedAt = 2,
            )
            DesktopKeepAliveController(graph, enableNativeTray = false).use { keepAlive ->
                assertFalse(keepAlive.shouldConfirmQuit())
                dao.insertRun(run)
                assertTrue(keepAlive.shouldConfirmQuit())
                keepAlive.start()
                val running = withTimeout(5_000) { keepAlive.snapshot.first { it.activeGenerations == 1 } }
                assertEquals(0, running.runningJobs)
                assertFalse(running.isRecording)
                assertTrue(running.keepAliveAsserted)
                assertTrue(running.shouldConfirmQuit)
                assertEquals(MacChromeBridge.STATUS_RUNNING, running.trayStatusLevel)

                dao.updateRun(run.copy(status = "COMPLETED", activeSlot = null, ownerToken = null))
                withTimeout(5_000) { keepAlive.snapshot.first { !it.keepAliveAsserted } }
                assertFalse(keepAlive.shouldConfirmQuit())
            }
        }
    }

    @Test
    fun `旧热词和声纹目录可升级且空热词备份恢复后不会重新导入`() = runBlocking<Unit> {
        val emptyPackage = directory.resolve("empty-core.idbk")
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory.resolve("empty"))).use { graph ->
            emptyPackage.outputStream().use {
                graph.backupRepository.exportTo(it, BackupExportOptions(layers = setOf(BackupLayer.CORE)))
            }
        }
        val paths = desktopParityPaths(directory.resolve("legacy"))
        val platform = DesktopPlatformPaths(paths)
        val hotword = RecordingHotword("legacy-word", "旧热词")
        val voice = RecordingVoicePerson("legacy-voice", "旧说话人", listOf(RecordingVoiceSample(
            id = "sample", source = "合成样本", durationMs = 2_000, createdAt = 1,
            embedding = List(192) { if (it == 0) 1f else 0f },
        )))
        RecordingHotwordStore(platform.filesDir.resolve(RecordingHotwordStore.FILE_NAME)).write(listOf(hotword))
        RecordingVoiceStore(platform.noBackupFilesDir.resolve(RecordingVoiceStore.FILE_NAME)).write(listOf(voice))

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val controller = graph.recordingRuntime.controller
            withTimeout(5_000) { controller.state.first { it.ready } }
            assertEquals(listOf(hotword), controller.hotwords.value)
            assertEquals(listOf(voice), controller.voicePeople.value)
            val pending = emptyPackage.inputStream().use { graph.backupRepository.stageLocalRestore(it) }
            graph.backupRepository.authorizePendingRestore(pending.txId)
            graph.wave4SysSync.applyPendingRestore()
            assertTrue(graph.recordingRuntime.controller.hotwords.value.isEmpty())
            assertEquals(listOf(voice), graph.recordingRuntime.controller.voicePeople.value)
        }
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val controller = graph.recordingRuntime.controller
            withTimeout(5_000) { controller.state.first { it.ready } }
            assertTrue(controller.hotwords.value.isEmpty())
            assertEquals(listOf(voice), controller.voicePeople.value)
        }
    }

    @Test
    fun `剧场世界书使用当前向量空间写入索引`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory)
        val settings = DesktopKeyValueStoreFactory(DesktopPlatformPaths(paths).prefsDir).open("infinity_settings")
        val model = "fixture::embedding"
        assertTrue(settings.edit().putString("preset_embedding_model", model).commit())
        val router = object : ProviderRequestRouter {
            override fun resolve(modelId: String): ProviderResolution {
                assertEquals(model, modelId)
                val config = UnifiedProviderConfig(
                    ProtocolType.OpenAI_ChatCompletions, "https://models.example.test/v1", "fixture", "embedding",
                )
                return ProviderResolution.Success(ResolvedProviderModel(model, "embedding", "fixture", "受控嵌入", config))
            }

            override fun createClient(resolved: ResolvedProviderModel): UnifiedLlmClient = error("测试仅使用嵌入接口")
        }
        HttpClient(MockEngine { request ->
            assertEquals("/v1/embeddings", request.url.encodedPath)
            respond(
                """{"data":[{"index":0,"embedding":[1.0,0.0,0.0]}],"usage":{"total_tokens":1}}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }) { install(HttpTimeout) }.use { http ->
            DesktopAppGraph.createEphemeral(paths, router = router, embeddingHttp = http).use { graph ->
                val book = graph.storyCatalogRepository.saveLorebook(Lorebook(
                    name = "港湾世界书", entries = listOf(LorebookEntry("entry", content = "灯塔位于港湾以东。")),
                ))
                val room = graph.storyRoomManager.createRoom(StoryRoomDraft(
                    title = "世界书测试",
                    participants = listOf(StoryParticipantDraft.host(), StoryParticipantDraft("测试角色")),
                    opening = "雾气升起。", lorebookIds = listOf(book.id),
                    roomConfig = StoryRoomConfig(ragEnabled = true, ragTopK = 3),
                ))
                DesktopTheaterRuntimeHost(graph, copyToClipboard = {}, embeddingHttp = http).use { host ->
                    host.dependencies.onEnsureLoreIndexed(room.sessionId, true)
                    val status = withTimeout(5_000) {
                        host.dependencies.backgroundStatusFlow.first {
                            it[room.sessionId]?.loreIndexing?.state == StoryBackgroundStageState.SUCCESS
                        }.getValue(room.sessionId).loreIndexing
                    }
                    assertEquals(1, status.totalCount)
                    assertEquals(1, status.completedCount)
                    val dao = graph.database.storyRoomDao()
                    val binding = dao.getLorebookBindings(room.sessionId).single()
                    val key = requireNotNull(graph.wave3.embeddingSpaceKey())
                    val embedding = dao.getLoreEmbeddings(binding.id, binding.bindingRevision, key).single()
                    assertEquals(book.book.entries.single().id, embedding.entryId)
                }
            }
        }
    }
}
