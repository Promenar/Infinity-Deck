package com.promenar.infinity.recording

import android.app.Application
import android.content.Context
import android.content.res.AssetManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.recording.contracts.RecordingDigest
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.UUID

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class RecordingRichSummaryTest {
    private val fence = "~~~".replace('~', '`')
    private val chart = """{"tooltip":{},"series":[{"type":"bar","data":[2,3]}]}"""
    private val rich = "${fence}echarts\n$chart\n$fence\n\n" +
        "${fence}mermaid\nflowchart TD\nA --> B[Very lengthy English technical labels]\n$fence\n\n" +
        "\$\$\\mathrm{LengthyEnglishEquation} = x + y\$\$"

    @Test fun 富格式中的代码公式与链接目标不干扰语言判定() {
        assertTrue(recordingLanguageMatches(RecordingLanguage.Chinese, "会议结论\n\n$rich\n\n[核对记录](https://example.org/LongEnglishUrl)\n`veryLongCode`"))
        assertTrue(recordingLanguageMatches(RecordingLanguage.Japanese, "会議の概要です\n\n$rich"))
        assertFalse(recordingLanguageMatches(RecordingLanguage.Chinese, "This is an English recording summary."))
        assertTrue(recordingLanguageMatches(RecordingLanguage.English, "`EnglishOnly`"))
    }

    @Test fun 只将非法图表围栏降级并闭合最后的围栏() {
        val valid = "${fence}echarts\n$chart\n$fence"
        assertEquals(valid, sanitizeRecordingRichMarkdown(valid))
        assertEquals("${fence}text\n{\"series\":[],}\n$fence", sanitizeRecordingRichMarkdown("${fence}echarts\n{\"series\":[],}"))
        assertEquals("${fence}text\n[]\n$fence", sanitizeRecordingRichMarkdown("${fence}echarts\n[]\n$fence"))
        assertEquals("${fence}text\n{\"series\":invalid}\n$fence", sanitizeRecordingRichMarkdown("${fence}echarts\n{\"series\":invalid}\n$fence"))
        assertEquals("甲\n${fence}mermaid\nflowchart TD\n$fence", sanitizeRecordingRichMarkdown("甲\n${fence}mermaid\nflowchart TD"))
    }

    @Test fun 解析仅移除文档外层标题并保留围栏内文字() {
        val organized = "$rich\n\n${fence}text\n## 原始转写\n$fence\n\n正文结尾"
        val full = "\n# 编辑后标题\n\n## 整理稿 \n\n$organized\n\n## 原始转写 \t\n\n- 原文"
        assertEquals(ParsedRecordingMarkdown("编辑后标题", organized), parseRecordingMarkdown(full.replace("\n", "\r\n"), "旧标题"))
        assertEquals(ParsedRecordingMarkdown("旧标题", "正文"), parseRecordingMarkdown("#  \n\n正文", "旧标题"))
        assertEquals(ParsedRecordingMarkdown("旧标题", "无标题正文"), parseRecordingMarkdown("无标题正文", "旧标题"))
    }

    @Test fun 正文分块净化孤立时间戳链接并保留代码围栏内容() {
        val body = """
            ## 纪要
            [00:12](recording://seek/12000)
            - 第一条结论（[00:12](recording://seek/12000)）
            ```markdown
            [00:34](recording://seek/34000)
            ```
        """.trimIndent()
        val blocks = splitRecordingBodyBlocks(body)
        assertEquals(1, blocks.size)
        val chunk = (blocks.single() as RecordingBodyBlock.MarkdownChunk).markdown
        assertTrue(chunk.contains("第一条结论（[00:12](recording://seek/12000)）"))
        assertTrue(chunk.contains("```markdown\n[00:34](recording://seek/34000)\n```"))
        assertFalse(chunk.lines().any { it.trim() == "[00:12](recording://seek/12000)" && !chunk.substringBefore(it).contains("```markdown") })
        assertTrue(splitRecordingBodyBlocks("   \n[00:12](recording://seek/12000)\n").isEmpty())
    }

    @Test fun 外部编辑保存后可基于资料库最新版本重新发布() = runBlocking<Unit> {
        val root = Files.createTempDirectory("recording-rich-").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val session = RecordingSession(UUID.randomUUID().toString(), 1, "原题", phase = RecordingPhase.Finished,
                mode = RecordingMode.Raw, segments = listOf(RecordingSegment(0, 100, "原始内容")),
                organized = "旧稿", documentHash = "旧版本")
            val store = RecordingStore(File(root, "sessions"))
            store.write(session)
            val asr = mockk<RecordingAsrModelManager>(relaxed = true) {
                every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            }
            val refine = mockk<RecordingRefineModelManager>(relaxed = true) {
                every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            }
            val speakerModels = mockk<RecordingSpeakerModelManager>(relaxed = true) {
                every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            }
            val recommendedModel = mockk<RecordingModelInstaller>(relaxed = true) {
                every { state } returns MutableStateFlow<ModelDownloader.DownloadState?>(null)
                every { installed() } returns false
            }
            val model = mockk<RecordingModel>(relaxed = true) {
                every { cloud() } returns null
                every { local() } returns null
            }
            val hardware = mockk<RecordingHardwareAssessment>(relaxed = true) {
                every { capability } returns RecordingRefineCapability.STREAMING_ONLY
                every { defaultEnabled } returns false
            }
            val controller = RecordingController(
                store = store,
                recommendedModel = recommendedModel,
                model = model,
                asr = asr,
                refine = refine,
                speakerModels = speakerModels,
                hotwordStore = RecordingHotwordStore(File(root, "hotwords.json")),
                voiceStore = RecordingVoiceStore(File(root, "voices.json")),
                io = scope,
                decoderFactory = RecordingDecoderFactory { error("不应启动识别") },
                recordAudio = mockk(relaxed = true),
                publishDocument = { _, _ -> RecordingDocument("/录音.md", "旧版本") },
                refinerFactory = RecordingRefinerFactory { _, _ -> error("不应启动精修") },
                speakerEngine = mockk(relaxed = true),
                platform = RecordingControllerPlatform(
                    defaultTitle = { "录音 $it" },
                    enrollmentTitle = { "声纹样本" },
                    assessHardware = { hardware },
                ),
                organizationEnabled = false,
            )
            withTimeout(5000) { controller.state.first { it.ready } }
            controller.syncFromLibraryDocument(session.id, "# 正文标题\n\n## 整理稿\n\n新稿\n\n## 原始转写\n忽略", "外部版本")
            controller.syncFromLibraryDocument(session.id, "# 正文标题\n\n## 整理稿\n\n新稿", "外部版本", "重命名")
            val updated = controller.state.value.sessions.single()
            assertEquals("重命名", updated.title)
            assertEquals("新稿", updated.organized)
            assertEquals("外部版本", updated.documentHash)
            assertNull(updated.pendingDocumentHash)
            assertTrue(updated.manualEdit)
            assertEquals(updated.segments.size, updated.organizedThrough)
            assertEquals(updated, store.restore().single())

            val backend = object : RecordingLibraryBackend {
                override suspend fun find(id: String): RecordingDocument? =
                    if (id == session.id) RecordingDocument("/录音.md", "当前资料库版本") else null

                override suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument =
                    error("已存在文档应走 update")

                override suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument {
                    assertEquals("当前资料库版本", base.hash)
                    return RecordingDocument(base.path, RecordingDigest.sha256Hex(content.toByteArray()))
                }

                override suspend fun confirm(id: String) = Unit
            }
            var prepared: Pair<String?, String>? = null
            val published = RecordingLibrary { backend }.publish(updated.copy(organized = "再次发布")) { base, target ->
                prepared = base to target
            }
            assertEquals("当前资料库版本" to published.hash, prepared)
            assertEquals("/录音.md", published.path)
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            root.deleteRecursively()
        }
    }

    @Test fun 导出范围和格式估算保持单文件() {
        val nativeUiRoot = generateSequence(File(requireNotNull(System.getProperty("user.dir"))).absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(it, it.resolve("native-ui")) }
            .first { it.resolve("core-export-html/src/androidMain/assets").isDirectory }
        val assets = mockk<AssetManager>()
        every { assets.open(any()) } answers {
            val rel = firstArg<String>()
            (listOf(
                nativeUiRoot.resolve("core-export-html/src/androidMain/assets/$rel"),
                nativeUiRoot.resolve("shared/src/androidMain/assets/$rel"),
            ).firstOrNull { it.isFile } ?: throw java.io.FileNotFoundException(rel))
                .inputStream()
        }
        val context = mockk<Context>()
        every { context.applicationContext } returns context
        every { context.assets } returns assets
        val exporter = RecordingExporter(context)
        val session = RecordingSession("id", 1, "会议", audioBytes = 32_000, organized = rich,
            segments = listOf(RecordingSegment(0, 1000, "原始内容")))
        for (scope in RecordingExportScope.entries) {
            val document = exporter.buildDocument(session, scope, 2)
            assertEquals(1000L, document.durationMs)
            assertEquals(2L, document.exportedAt)
            assertEquals(scope != RecordingExportScope.RAW_ONLY, document.organizedMarkdown != null)
            assertEquals(scope != RecordingExportScope.ORGANIZED_ONLY, document.rawSegments.isNotEmpty())
            for (format in SessionExportFormat.entries) {
                val estimate = exporter.estimate(session, format, scope)
                assertEquals(1, estimate.primaryFileCount)
                assertFalse(estimate.attachmentArchive)
                assertTrue(estimate.approxBytes > 0)
                assertEquals(format == SessionExportFormat.PDF, estimate.approxPages != null)
            }
        }
    }
}
