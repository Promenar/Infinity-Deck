package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.ui.story.DesktopTheaterRuntimeHost
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopTheaterParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `重启解除剧场全局运行占用并保留原分支头`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory)
        val interrupted = DesktopAppGraph.createEphemeral(paths).use { graph ->
            createRoomWithRunningLease(graph, "previous-process")
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val dao = graph.database.storyRoomDao()
            val run = requireNotNull(dao.getRun(interrupted.sessionId, "interrupted-run"))
            assertEquals("CANCELLED", run.status)
            assertNull(run.activeSlot)
            assertNull(run.ownerToken)
            assertFalse(graph.storyRunStore.isRoomBusy(interrupted.sessionId))
            val current = requireNotNull(dao.getRoom(interrupted.sessionId))
            assertEquals(interrupted.activeHeadMessageId, current.activeHeadMessageId)
            assertEquals(interrupted.headRevision, current.headRevision)
        }
    }

    @Test
    fun `剧场运行占用期间恢复入口拒绝覆盖应用数据`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val file = directory.resolve("theater-restore.idbk")
            val settings = graph.preferences.open("infinity_settings")
            assertTrue(settings.edit().putString("user_name", "包内配置").commit())
            file.outputStream().use {
                graph.backupRepository.exportTo(it, BackupExportOptions(layers = setOf(BackupLayer.CORE)))
            }
            val pending = file.inputStream().use { graph.backupRepository.stageLocalRestore(it) }
            graph.backupRepository.authorizePendingRestore(pending.txId)
            assertTrue(settings.edit().putString("user_name", "当前配置").commit())
            val room = createRoomWithRunningLease(graph, "current-process")
            assertTrue(graph.storyRunStore.isRoomBusy(room.sessionId))

            val failure = runCatching { graph.wave4SysSync.applyPendingRestore() }.exceptionOrNull()

            assertTrue(failure is IllegalStateException && failure.message.orEmpty().contains("剧场"))
            assertFalse(graph.backupRuntime.hasCompletedRestore(pending.txId))
            assertEquals("当前配置", settings.getString("user_name"))
            assertTrue(graph.storyRunStore.isRoomBusy(room.sessionId))
        }
    }

    @Test
    fun `实际剧场宿主重建世界书索引时发布模型未配置状态`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val book = graph.storyCatalogRepository.saveLorebook(Lorebook(
                name = "港湾世界书",
                entries = listOf(LorebookEntry("entry", content = "灯塔位于港湾以东。")),
            ))
            val room = graph.storyRoomManager.createRoom(StoryRoomDraft(
                title = "世界书测试",
                participants = listOf(StoryParticipantDraft.host(), StoryParticipantDraft("测试角色")),
                opening = "雾气升起。",
                lorebookIds = listOf(book.id),
                roomConfig = StoryRoomConfig(ragEnabled = true, ragTopK = 3),
            ))

            DesktopTheaterRuntimeHost(graph, copyToClipboard = {}).use { host ->
                val dependencies = host.dependencies
                dependencies.onEnsureLoreIndexed(room.sessionId, true)
                val status = withTimeout(5_000) {
                    dependencies.backgroundStatusFlow.first {
                        it[room.sessionId]?.loreIndexing?.state == StoryBackgroundStageState.UNCONFIGURED
                    }.getValue(room.sessionId).loreIndexing
                }
                assertEquals(1, status.totalCount)
                assertEquals(0, status.completedCount)
            }
        }
    }

    private suspend fun createRoomWithRunningLease(graph: DesktopAppGraph, owner: String): StoryRoomEntity {
        val room = graph.storyRoomManager.createRoom(StoryRoomDraft(
            title = "剧场恢复样本",
            participants = listOf(StoryParticipantDraft.host(), StoryParticipantDraft("测试角色")),
            opening = "测试开场。",
            perspective = StoryPerspective.DIRECTOR,
        ))
        graph.database.storyRoomDao().insertRun(StoryRunEntity(
            id = "interrupted-run",
            sessionId = room.sessionId,
            requestKey = "interrupted-request",
            requestJson = "{}",
            kind = "NARRATOR_ADVANCE",
            status = "RUNNING",
            activeSlot = "THEATER_GLOBAL",
            ownerToken = owner,
            fence = 1,
            expectedHeadRevision = room.headRevision,
            expectedPolicyRevision = room.policyRevision,
            baseMessageId = room.activeHeadMessageId,
            checkpointJson = "{}",
            createdAt = 1,
            updatedAt = 2,
        ))
        return room
    }
}
