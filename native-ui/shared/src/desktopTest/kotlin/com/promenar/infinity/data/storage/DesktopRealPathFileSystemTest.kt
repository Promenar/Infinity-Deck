package com.promenar.infinity.data.storage

import com.promenar.infinity.data.skills.SkillCatalogDirectoryTraversal
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopRealPathFileSystemTest {
    @TempDir lateinit var directory: Path

    @Test
    fun `批量路径打开后祖先被替换为链接时拒绝文件读取`() {
        val root = directory.toRealPath()
        val parent = Files.createDirectories(root.resolve("skill/refs"))
        Files.writeString(parent.resolve("file.txt"), "内部数据")
        val outside = Files.createDirectories(root.resolve("outside/refs"))
        Files.writeString(outside.resolve("file.txt"), "外部数据")

        defaultRealPathFileSystem().openFileSystemRoot().use { filesystem ->
            val traversal = filesystem as SkillCatalogDirectoryTraversal
            traversal.openPath(parent.map(Path::toString)).use { bound ->
                bound.openRead("file.txt").use { assertEquals("内部数据", it.input.readBytes().decodeToString()) }
                Files.move(root.resolve("skill"), root.resolve("original"))
                Files.createSymbolicLink(root.resolve("skill"), root.resolve("outside"))
                assertThrows(Exception::class.java) { bound.openRead("file.txt").close() }
                assertThrows(Exception::class.java) { traversal.openPath(parent.map(Path::toString)).close() }
            }
        }
    }
}
