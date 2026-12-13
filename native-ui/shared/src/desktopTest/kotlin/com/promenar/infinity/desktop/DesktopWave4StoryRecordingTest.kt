package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.inference.LocalModelRevisionStore
import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.data.story.catalog.StoryAnimatedMediaHelper
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryPortraitContainer
import com.promenar.infinity.data.story.catalog.cropDesktopStoryAnimation
import com.promenar.infinity.data.story.catalog.decodeStoryAnimation
import com.promenar.infinity.data.story.catalog.storyAnimationFramePng
import com.promenar.infinity.data.story.catalog.cropStoryImage
import com.promenar.infinity.data.story.catalog.encodeStoryAvatarImage
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.recording.*
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class DesktopWave4StoryRecordingTest {
    @Test fun `剧场偏好使用原键名并跨实例持久化`() = temporaryDirectory { root ->
        StoryDefaultModelStore(DesktopKeyValueStoreFactory(root).open("infinity_settings")).use { store ->
            store.setChatModelId("chat")
            store.setSpeechModelId("speech")
            store.setHostModelId("host")
            store.setPortraitDisplayMode(StoryPortraitDisplayMode.entries.last())
            assertEquals("chat", store.state.value.chatModelId)
        }
        val preferences = DesktopKeyValueStoreFactory(root).open("infinity_settings")
        StoryDefaultModelStore(preferences).use { reopened ->
            assertEquals("speech", reopened.current().speechModelId)
            assertEquals("host", reopened.current().hostModelId)
            assertEquals(StoryPortraitDisplayMode.entries.last(), reopened.current().portraitDisplayMode)
            reopened.setSpeechModelId(" ")
            assertNull(preferences.getString(StoryDefaultModelStore.KEY_DEFAULT_SPEECH_MODEL))
        }
    }

    @Test fun `Skiko 裁切保留坐标与透明度并输出 PNG`() {
        val source = BufferedImage(12, 8, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until source.height) for (x in 0 until 6) source.setRGB(x, y, 0xffff0000.toInt())
        val bytes = ByteArrayOutputStream().apply { assertTrue(ImageIO.write(source, "png", this)) }.toByteArray()
        val cropped = ImageIO.read(cropStoryImage(bytes, NormalizedCropRect(0.5f, 0f, 1f, 1f), 4).inputStream())
        assertEquals(3, cropped.width)
        assertEquals(4, cropped.height)
        assertEquals(0, cropped.getRGB(2, 1) ushr 24)
        assertEquals(12, ImageIO.read(encodeStoryAvatarImage(bytes).inputStream()).width)
    }

    @Test fun `桌面 GIF 与 WebP 重编码保留前后帧及帧时长`() = runBlocking<Unit> {
        val gif = "GIF89a".encodeToByteArray() + byteArrayOf(
            1, 0, 1, 0, 0x80.toByte(), 0, 0, -1, 0, 0, 0, -1, 0,
        ) + gifFrame(10, 0x44) + gifFrame(20, 0x4c) + byteArrayOf(0x3b)
        for (extension in listOf("gif", "webp")) {
            val encoded = cropDesktopStoryAnimation(gif, NormalizedCropRect.FULL, 16, extension)
            val format = StoryPortraitContainer.detect(encoded)
            assertEquals(extension, format.extension)
            assertEquals(300L, requireNotNull(format.animation).durationMs)
            decodeStoryAnimation(encoded, format).use { frames ->
                fun pixelAt(ms: Long) = ImageIO.read(
                    storyAnimationFramePng(frames, ms, NormalizedCropRect.FULL, 1, 1).inputStream(),
                ).getRGB(0, 0)
                assertTrue((pixelAt(0) ushr 16 and 255) > 200)
                assertTrue((pixelAt(150) ushr 8 and 255) > 200)
            }
        }
    }

    private fun gifFrame(delay: Byte, pixel: Byte) = byteArrayOf(
        0x21, 0xf9.toByte(), 4, 0, delay, 0, 0, 0,
        0x2c, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, pixel, 1, 0,
    )

    @Test fun `无视频能力时直接返回不支持且不创建输出文件`() = temporaryDirectory { root ->
        val media = StoryAnimatedMediaHelper(StoryPortraitStore(root))
        val target = root.resolve("out.mp4")
        assertThrows(UnsupportedOperationException::class.java) {
            runBlocking {
                media.exportLoopMp4(root.resolve("input.gif"), NormalizedCropRect.FULL, destination = target)
            }
        }
        assertFalse(target.exists())
    }

    @Test fun `推荐模型清单与本地版本锁定分开校验`() = temporaryDirectory { root ->
        runBlocking {
            val paths = DesktopPlatformPaths(DesktopAppPaths.fromBaseDir(root))
            val prefs = DesktopKeyValueStoreFactory(paths.prefsDir).open("local_model_revision")
            DesktopWave4StoryAndRecordingRuntime.open(paths).use { runtime ->
                val installer = runtime.recordingModelInstaller
                assertEquals(RecordingModelPackage.sha256, installer.manifest.sha256)
                assertFalse(installer.installed())
                assertNull(installer.state.value)
                val model = paths.filesDir.resolve("models/test.gguf")
                model.parentFile.mkdirs()
                model.writeBytes(byteArrayOf(71, 71, 85, 70, 3, 0, 0, 0) + ByteArray(16))
                val revision = installer.revisions.pin(model.path)
                val reopened = LocalModelRevisionStore(paths.filesDir.resolve("models"), prefs)
                assertEquals(revision, reopened.read())
                assertTrue(reopened.verify(revision))
                model.appendBytes(byteArrayOf(1))
                assertFalse(reopened.verify(revision))
                reopened.unpin()
                assertNull(reopened.read())
            }
        }
    }

    @Test fun `Sherpa 安装器使用固定清单并识别缺失文件`() = temporaryDirectory { root ->
        val paths = DesktopPlatformPaths(DesktopAppPaths.fromBaseDir(root))
        DesktopWave4StoryAndRecordingRuntime.open(paths).use { runtime ->
            val recording = runtime.recording
            val asr = recording.asrInstaller
            assertEquals(RecordingAsrPackage.CURRENT, asr.spec)
            assertEquals("asr/bpe.vocab", asr.spec.vocabAsset)
            assertFalse(asr.isInstalled())
            val directory = paths.filesDir.resolve("asr-models/${asr.spec.version}")
            assertTrue(directory.mkdirs())
            directory.resolve("version").writeText(asr.spec.version)
            directory.resolve("encoder.int8.onnx").writeBytes(byteArrayOf(1))
            assertFalse(asr.isInstalled())
            assertNull(recording.refineInstaller.installedDirectory())
            assertNull(recording.speakerInstaller.installed())
        }
    }

    @Test fun `资料库按哈希更新与导出 MD TXT WAV`() = temporaryDirectory { root ->
        runBlocking {
            val paths = DesktopPlatformPaths(DesktopAppPaths.fromBaseDir(root))
            DesktopWave4StoryAndRecordingRuntime.open(paths).use { runtime ->
                val store = runtime.recordingController.store
                val item = store.newSession("测试录音").copy(
                    phase = RecordingPhase.Finished, audioBytes = 3200,
                    segments = listOf(RecordingSegment(0, 100, "测试转写")), organized = "整理稿正文",
                )
                val published = runtime.recordingLibrary.publish(item) { base, _ -> assertNull(base) }
                assertEquals(published, runtime.recordingLibrary.publish(item) { _, _ -> error("重复发布") })
                val updated = runtime.recordingLibrary.publish(item.copy(organized = "更新纪要")) { base, _ ->
                    assertEquals(published.hash, base)
                }
                assertEquals(published.path, updated.path)
                assertNotEquals(published.hash, updated.hash)
                val wav = store.audio(item.id)
                assertTrue(wav.parentFile.mkdirs() || wav.parentFile.isDirectory)
                RandomAccessFile(wav, "rw").use {
                    it.setLength(3244)
                    updateRecordingWavHeader(it, 3200)
                }
                val exporter = runtime.recordingExporter
                val md = exporter.export(item, RecordingExportFormat.MARKDOWN, RecordingExportScope.ORGANIZED_AND_RAW)
                    .files.single().file.readText()
                val txt = exporter.export(item, RecordingExportFormat.TXT, RecordingExportScope.RAW_ONLY)
                    .files.single().file.readText()
                val audio = exporter.exportWav(item, wav).files.single().file
                assertTrue(md.contains("## 整理稿") && md.contains("测试转写"))
                assertTrue(txt.contains("原始转写") && "整理稿正文" !in txt)
                assertArrayEquals(wav.readBytes(), audio.readBytes())
            }
        }
    }

    private fun temporaryDirectory(action: (File) -> Unit) {
        val root = Files.createTempDirectory("wave4-recording-test-").toFile()
        try {
            action(root)
        } finally {
            root.deleteRecursively()
        }
    }
}
