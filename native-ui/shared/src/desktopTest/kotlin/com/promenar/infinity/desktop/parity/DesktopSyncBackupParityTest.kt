package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingVoicePerson
import com.promenar.infinity.recording.RecordingVoiceSample
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopSyncBackupParityTest {
    @TempDir lateinit var directory: File
    private val paths by lazy { desktopParityPaths(directory) }

    @Test
    fun `核心备份恢复实际录音控制器中的自定义热词`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val original = RecordingHotword(id = "keyword", text = "设计档案")
            val changed = original.copy(text = "临时用词")
            val controller = graph.recordingRuntime.controller
            withTimeout(5_000) { controller.state.first { it.ready } }
            assertNull(controller.saveHotword(original))
            assertEquals(listOf(original), controller.hotwords.value)
            val backup = directory.resolve("hotwords.idbk")
            backup.outputStream().use {
                graph.backupRepository.exportTo(it, BackupExportOptions(layers = setOf(BackupLayer.CORE)))
            }
            assertNull(controller.saveHotword(changed))
            assertEquals(listOf(changed), controller.hotwords.value)

            restore(graph, backup)

            val reloaded = graph.recordingRuntime.controller
            assertNotSame(controller, reloaded)
            assertEquals(listOf(original), reloaded.hotwords.value)
        }
    }

    @Test
    fun `加密核心备份恢复录音控制器中的合成声纹条目`() = runBlocking<Unit> {
        val password = "fixture-password".toCharArray()
        try {
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                val sample = RecordingVoiceSample(
                    id = "sample", source = "合成样本", durationMs = 2_000, createdAt = 1,
                    embedding = List(192) { index -> if (index == 0) 1f else 0f },
                )
                val original = RecordingVoicePerson("voice", "合成说话人", listOf(sample))
                val controller = graph.recordingRuntime.controller
                withTimeout(5_000) { controller.state.first { it.ready } }
                controller.saveVoicePerson(original)
                assertEquals(listOf(original), controller.voicePeople.value)
                val backup = directory.resolve("voiceprints.idbk")
                backup.outputStream().use {
                    graph.backupRepository.exportTo(it, BackupExportOptions(
                        encryptPackage = true, password = password, passwordConfirmation = password,
                        layers = setOf(BackupLayer.CORE),
                    ))
                }
                controller.deleteVoicePerson(original.id)
                assertEquals(emptyList<RecordingVoicePerson>(), controller.voicePeople.value)

                restore(graph, backup, password)

                val reloaded = graph.recordingRuntime.controller
                assertNotSame(controller, reloaded)
                assertEquals(listOf(original), reloaded.voicePeople.value)
            }
        } finally {
            password.fill('\u0000')
        }
    }

    private suspend fun restore(graph: DesktopAppGraph, backup: File, password: CharArray? = null) {
        val pending = backup.inputStream().use { graph.backupRepository.stageLocalRestore(it, password) }
        graph.backupRepository.authorizePendingRestore(pending.txId)
        graph.wave4SysSync.applyPendingRestore()
    }
}
