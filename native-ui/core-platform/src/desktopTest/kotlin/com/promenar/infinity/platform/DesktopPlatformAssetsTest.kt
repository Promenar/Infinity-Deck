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
    @Test fun `缺失资产与越界路径严格失败关闭`() {
        val jar = directory.resolve("minimal-assets.jar")
        JarOutputStream(jar.outputStream()).use { output ->
            output.putNextEntry(JarEntry("infinity-assets/_asset_index.txt"))
            output.write("sample/doc.txt\n".toByteArray())
            output.closeEntry()
            output.putNextEntry(JarEntry("infinity-assets/sample/doc.txt"))
            output.write("ok".toByteArray())
            output.closeEntry()
        }
        URLClassLoader(arrayOf(jar.toURI().toURL()), null).use { loader ->
            val assets = DesktopPlatformAssets(loader)
            assertTrue(assets.exists("sample/doc.txt"))
            assertFalse(assets.exists("missing/assets.json"))
            assertTrue(assets.list("missing").isEmpty())
            assertThrows(FileNotFoundException::class.java) { assets.open("missing.txt") }
            assertThrows(IllegalArgumentException::class.java) { assets.open("../outside") }
        }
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

    @Test fun `独立录音与导出资产索引在无主索引时仍可正常加载`() {
        val jar = directory.resolve("voice-only-assets.jar")
        JarOutputStream(jar.outputStream()).use { output ->
            val entries = mapOf(
                "recording-assets/_recording_asset_index.txt" to "asr/silero_vad.onnx\nlicenses/sherpa-onnx-LICENSE.txt\n",
                "recording-assets/asr/silero_vad.onnx" to "vad-bytes",
                "recording-assets/licenses/sherpa-onnx-LICENSE.txt" to "apache",
                "assets/_export_asset_index.txt" to "katex/katex.min.css\n",
                "assets/katex/katex.min.css" to "css",
            )
            entries.forEach { (path, text) ->
                output.putNextEntry(JarEntry(path))
                output.write(text.toByteArray())
                output.closeEntry()
            }
        }
        URLClassLoader(arrayOf(jar.toURI().toURL()), null).use { loader ->
            val assets = DesktopPlatformAssets(loader)
            assertTrue(assets.exists("asr/silero_vad.onnx"))
            assertEquals("vad-bytes", assets.readText("asr/silero_vad.onnx"))
            assertEquals("css", assets.readText("katex/katex.min.css"))
            assertEquals(listOf("silero_vad.onnx"), assets.list("asr"))
        }
    }
}
