package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWorkspaceParityTest {
    @TempDir lateinit var directory: File
    private val paths by lazy { desktopParityPaths(directory) }

    @Test
    fun `后端挂载快照逐字节保存并记录来源`() = runBlocking<Unit> {
        val mounted = Files.createDirectory(directory.toPath().resolve("挂载目录")).toFile()
        val output = ByteArrayOutputStream()
        PDDocument().use { pdf ->
            pdf.addPage(PDPage())
            pdf.save(output)
        }
        val content = output.toByteArray()
        mounted.resolve("资料.pdf").writeBytes(content)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            graph.database.sessionDao().insert(SessionEntity(SESSION, "agent", createdAt = 1, updatedAt = 1))
            val root = graph.ensurePrivateRoot(SESSION)
            val mounts = graph.wave2S2.mounts
            val mount = mounts.addRealPath("附件", SESSION, mounted.canonicalPath)
            val imported = mounts.importSnapshot(SESSION, root.uuid, "/mnt/附件/资料.pdf")
            val entry = requireNotNull(graph.database.fileEntryDao().getActiveByUuid(root.uuid, imported))

            assertArrayEquals(content, File(root.physicalRootPath, entry.materializedPath.trimStart('/')).readBytes())
            assertEquals("application/pdf", entry.mimeType)
            val receipt = graph.database.externalMountDao().snapshots(mount.id, "/资料.pdf").single()
            assertEquals(root.uuid, receipt.workspaceRootUuid)
            assertEquals(imported, receipt.fileUuid)
            assertEquals(entry.hash, receipt.contentHash)
            assertFalse(mounts.snapshotChanged(SESSION, "/mnt/附件/资料.pdf"))
        }
    }

    @Test
    fun `资料库可从两个挂载导入同名快照并独立检测变更`() = runBlocking<Unit> {
        val first = Files.createDirectory(directory.toPath().resolve("来源甲")).toFile()
        val second = Files.createDirectory(directory.toPath().resolve("来源乙")).toFile()
        val firstFile = first.resolve("资料.txt").apply { writeText("第一份原文") }
        second.resolve("资料.txt").writeText("第二份原文")
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            graph.database.sessionDao().insert(SessionEntity(SESSION, "agent", createdAt = 1, updatedAt = 1))
            val root = graph.ensurePrivateRoot(SESSION)
            DesktopLibraryRuntime(graph).use { library ->
                val mounts = library.externalFolderManager
                mounts.addRealPath("甲", SESSION, first.canonicalPath)
                mounts.addRealPath("乙", SESSION, second.canonicalPath)
                val firstPath = "/mnt/甲/资料.txt"
                val secondPath = "/mnt/乙/资料.txt"
                val firstId = mounts.importSnapshot(SESSION, root.uuid, firstPath)
                val secondId = mounts.importSnapshot(SESSION, root.uuid, secondPath)
                val dao = graph.database.fileEntryDao()
                val firstEntry = requireNotNull(dao.getActiveByUuid(root.uuid, firstId))
                val secondEntry = requireNotNull(dao.getActiveByUuid(root.uuid, secondId))
                assertNotEquals(firstEntry.materializedPath, secondEntry.materializedPath)
                assertEquals("第一份原文", File(root.physicalRootPath, firstEntry.materializedPath.trimStart('/')).readText())
                assertEquals("第二份原文", File(root.physicalRootPath, secondEntry.materializedPath.trimStart('/')).readText())
                assertFalse(mounts.snapshotChanged(SESSION, firstPath))
                assertFalse(mounts.snapshotChanged(SESSION, secondPath))

                val previousStamp = Files.getLastModifiedTime(firstFile.toPath()).toMillis()
                firstFile.writeText("第一份变更")
                Files.setLastModifiedTime(firstFile.toPath(), FileTime.fromMillis(previousStamp + 10_000))
                assertTrue(mounts.snapshotChanged(SESSION, firstPath))
                assertFalse(mounts.snapshotChanged(SESSION, secondPath))
            }
        }
    }

    @Test
    fun `来源内容变化且保留原修改时间和大小时快照仍会报过期`() = runBlocking<Unit> {
        val mounted = Files.createDirectory(directory.toPath().resolve("retained-stamp")).toFile()
        val source = mounted.resolve("report.txt").apply { writeText("original") }
        val stamp = FileTime.fromMillis(1_700_000_000_000)
        Files.setLastModifiedTime(source.toPath(), stamp)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            graph.database.sessionDao().insert(SessionEntity(SESSION, "agent", createdAt = 1, updatedAt = 1))
            val root = graph.ensurePrivateRoot(SESSION)
            DesktopLibraryRuntime(graph).use { library ->
                val mounts = library.externalFolderManager
                mounts.addRealPath("reports", SESSION, mounted.canonicalPath)
                val path = "/mnt/reports/report.txt"
                mounts.importSnapshot(SESSION, root.uuid, path)
                assertFalse(mounts.snapshotChanged(SESSION, path))

                source.writeText("modified")
                Files.setLastModifiedTime(source.toPath(), stamp)
                assertEquals(8L, source.length())
                assertEquals(stamp, Files.getLastModifiedTime(source.toPath()))
                assertTrue(mounts.snapshotChanged(SESSION, path))
            }
        }
    }

    private companion object {
        const val SESSION = "mount-session"
    }
}
