package com.promenar.infinity.platform

import java.io.FileNotFoundException
import java.net.URLClassLoader
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DesktopPlatformAssetsTest {
    @TempDir lateinit var directory: File
    @Test fun `构建资产可读取并精确枚举目录`() {
        val assets = DesktopPlatformAssets()
        assertTrue(assets.readText("model-catalog/models-dev.normalized.json").isNotBlank())
        assertTrue(assets.readText("kg_template.html").contains("html", ignoreCase = true))
        assertTrue(assets.exists("model-catalog/models-dev.normalized.json"))
        assertFalse(assets.exists("missing/assets.json"))
        assertTrue(assets.exists("model_brands"))
        assertEquals(22, assets.list("model_brands").count { it.endsWith(".svg") })
        assertTrue(assets.list("builtin_skills").isNotEmpty())
        assertTrue(assets.list("").contains("kg_template.html"))
        assertEquals(assets.list("model_brands"), assets.list("model_brands/"))
        assertTrue(assets.list("missing").isEmpty())
        assertThrows(FileNotFoundException::class.java) { assets.open("missing.txt") }
        assertThrows(IllegalArgumentException::class.java) { assets.open("../outside") }
    }

    @Test fun `JAR 资源无需目录条目也能精确列举直接子项`() {
        val jar = directory.resolve("assets.jar")
        JarOutputStream(jar.outputStream()).use { output ->
            val entries = mapOf(
                "_asset_index.txt" to "nested/a.txt\nnested/child/b.txt\nroot.txt\n",
                "nested/a.txt" to "一", "nested/child/b.txt" to "二", "root.txt" to "根",
            )
            entries.forEach { (path, text) ->
                output.putNextEntry(JarEntry("infinity-assets/$path"))
                output.write(text.toByteArray())
                output.closeEntry()
            }
        }
        URLClassLoader(arrayOf(jar.toURI().toURL()), null).use { loader ->
            val assets = DesktopPlatformAssets(loader)
            assertEquals(listOf("a.txt", "child"), assets.list("nested"))
            assertEquals(listOf("nested", "root.txt"), assets.list(""))
            assertEquals("二", assets.readText("nested/child/b.txt"))
            assertTrue(assets.exists("nested/child"))
            assertFalse(assets.exists("nest"))
        }
    }
}
