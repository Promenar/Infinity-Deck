package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.JvmBoundRealPathFileSystem
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.storage.ExternalFolderException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

class ResourceFolderBackendsTest {
    @get:Rule val temp = TemporaryFolder()
    private val legacyName = ".infinity-write-00000000-0000-0000-0000-000000000001"

    @Test fun `技能库只能浏览和复制出且浏览不修改目录`() = runBlocking {
        val root = temp.newFolder("skills").canonicalFile
        val skill = root.resolve("demo").apply { mkdir() }
        skill.resolve("SKILL.md").writeText("示例")
        val legacy = skill.resolve(legacyName).apply { writeText("保留") }
        val outside = temp.newFile("outside").apply { writeText("边界") }
        Files.createSymbolicLink(skill.resolve("link").toPath(), outside.toPath())
        val backend = userSkillsBackend(root, JvmBoundRealPathFileSystem())
        assertEquals(listOf("SKILL.md"), backend.list("/demo").map { it.name })
        assertEquals("示例", backend.readStream("/demo/SKILL.md", 32) { it.readBytes().decodeToString() })
        assertTrue(legacy.isFile)
        expectError("INVALID_PATH") { backend.read("/demo/link") }
        expectError("READ_ONLY") { backend.write("/demo/new", byteArrayOf()) }
        expectError("READ_ONLY") { backend.delete("/demo/SKILL.md") }
        expectError("READ_ONLY") { backend.move("/demo/SKILL.md", "/demo/moved") }
        assertEquals("边界", outside.readText())
    }

    @Test fun `Linux 根只允许修改 root 子项且保护伪文件系统与链接`() = runBlocking {
        val rootfs = temp.newFolder("rootfs").canonicalFile
        listOf("root", "etc", "usr", "bin", "proc", "sys", "dev", "run", "runtime").forEach { rootfs.resolve(it).mkdir() }
        rootfs.resolve("etc/config").writeText("系统")
        val legacy = rootfs.resolve("etc/$legacyName").apply { writeText("保留") }
        rootfs.resolve("proc/status").writeText("进程")
        rootfs.resolve("root/.proot.l2s.fixture").writeText("内部节点")
        val outside = temp.newFolder("outside-dir")
        outside.resolve("file").writeText("边界")
        Files.createSymbolicLink(rootfs.resolve("root/escape").toPath(), outside.toPath())
        Files.createSymbolicLink(rootfs.resolve("root/system").toPath(), rootfs.resolve("etc").toPath())
        val backend = LinuxRootfsExternalFolderBackend(rootfs, fileSystem = JvmBoundRealPathFileSystem())

        assertEquals(setOf("root", "etc", "usr", "bin", "runtime"), backend.list("/").map { it.name }.toSet())
        assertEquals("系统", backend.read("/etc/config").decodeToString())
        assertEquals(listOf("config"), backend.list("/etc").map { it.name })
        assertTrue(legacy.isFile)
        assertEquals(emptyList<String>(), backend.list("/root").map { it.name })
        listOf("/proc", "/sys", "/dev", "/run").forEach { blocked ->
            expectError("PERMISSION_LOST") { backend.list(blocked) }
            expectError("PERMISSION_LOST") { backend.read("$blocked/status") }
            expectError("PERMISSION_LOST") { backend.validateTree(blocked) }
            expectError("PERMISSION_LOST") { backend.copy(blocked, "/root/new") }
            expectError("PERMISSION_LOST") { backend.delete(blocked) }
        }
        expectError("INVALID_PATH") { backend.read("/root/escape/file") }
        expectError("INVALID_PATH") { backend.delete("/root/.proot.l2s.fixture") }
        expectError("INVALID_PATH") { backend.write("/root/system/config", byteArrayOf()) }
        expectError("READ_ONLY") { backend.write("/etc/config", byteArrayOf()) }
        expectError("READ_ONLY") { backend.move("/etc/config", "/root/new") }
        expectError("READ_ONLY") { backend.delete("/root") }
        backend.copy("/etc/config", "/root/copy")
        backend.move("/root/copy", "/root/moved")
        backend.write("/root/new", "用户".encodeToByteArray())
        assertEquals("用户", backend.read("/root/new").decodeToString())
        backend.delete("/root/new")
        assertTrue(!rootfs.resolve("root/new").exists())
        assertEquals("系统", backend.read("/etc/config").decodeToString())
    }

    private suspend fun expectError(code: String, action: suspend () -> Unit) {
        try {
            action()
            fail("应拒绝该文件操作")
        } catch (failure: ExternalFolderException) {
            assertEquals(code, failure.code)
        } catch (failure: FileOpException) {
            assertEquals(code, failure.code.name)
        }
    }
}
