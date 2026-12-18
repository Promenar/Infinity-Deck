package com.promenar.infinity.recording

import com.promenar.infinity.data.library.LibraryExtractedDocumentReader
import com.promenar.infinity.data.library.LibraryExtractedText
import com.promenar.infinity.data.library.LibraryTextReader
import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.dao.KgNodeDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.KgNodeEntity
import com.promenar.infinity.recording.contracts.RecordingCloudTarget
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidate
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateCategory
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateSource
import com.promenar.infinity.recording.contracts.RecordingHotwordKnowledgeSource
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingTextProcessingGateway
import com.promenar.infinity.recording.contracts.RecordingTextResult
import com.promenar.infinity.recording.host.InfinityRecordingHotwordDocumentReader
import com.promenar.infinity.recording.host.InfinityRecordingHotwordKnowledgeSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.charset.Charset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class InfinityRecordingHotwordSourceGatewayTest {
    @TempDir
    lateinit var directory: File

    private val reader = InfinityRecordingHotwordDocumentReader()

    @Test
    fun `纯文本支持编码探测和字符预算`() = runBlocking {
        for (extension in listOf("txt", "md", "markdown", "csv", "tsv", "json")) {
            val file = directory.resolve("terms.$extension").apply { writeText("\uFEFF星海项目") }
            assertEquals("星海", reader.readText(file, 2))
        }
        val gb = directory.resolve("terms.TXT").apply {
            writeBytes("光明园区".toByteArray(Charset.forName("GB18030")))
        }
        assertEquals("光明园区", reader.readText(gb))
        val utf16 = directory.resolve("utf16.txt").apply { writeText("热词列表", Charsets.UTF_16) }
        assertEquals("热词列表", reader.readText(utf16))
    }

    @Test
    fun `HTML 提取可见文字且 Word 复用文档解析`() = runBlocking {
        val html = directory.resolve("meeting.HTM").apply {
            writeText("<h1>星海项目</h1><p>RAG &amp; API</p><script>ignored</script><style>ignored</style>")
        }
        assertEquals("星海项目\nRAG & API", reader.readText(html))
        assertEquals("星海", reader.readText(html, 2))

        val docx = directory.resolve("meeting.docx")
        XWPFDocument().use { document ->
            document.createParagraph().createRun().setText("光明园区项目")
            docx.outputStream().use(document::write)
        }
        assertEquals("光明园区", reader.readText(docx, 4))
    }

    @Test
    fun `拒绝空文本二进制不支持格式及超限文档`() = runBlocking {
        val empty = directory.resolve("empty.txt").apply { writeText(" \n") }
        val binary = directory.resolve("binary.txt").apply { writeText("文本\u0000后续") }
        val unsupported = directory.resolve("image.png").apply { writeText("文本") }
        for (file in listOf(empty, binary, unsupported)) {
            assertTrue(runCatching { reader.readText(file) }.exceptionOrNull() is IOException, file.name)
        }
        for ((extension, limitMiB) in listOf("pdf" to 100, "docx" to 50, "doc" to 50, "html" to 32)) {
            val file = directory.resolve("oversize.$extension")
            RandomAccessFile(file, "rw").use { it.setLength(limitMiB * 1024L * 1024 + 1) }
            assertTrue(runCatching { reader.readText(file) }.exceptionOrNull() is IOException, extension)
        }
    }

    @Test
    fun `资料列表按原顺序过滤并限制一百篇和填充实体数`() = runBlocking {
        val root = root()
        val dao = mockk<FileEntryDao>()
        val kg = mockk<KgNodeDao>()
        val entries = listOf(entry("image", "image.png"), entry("folder", "folder.txt").copy(isDirectory = true)) +
            (1..101).map { entry("doc-$it", "会议$it.MD") }
        every { dao.observeLibraryFiles(root.uuid) } returns flowOf(entries)
        coEvery { kg.getLibraryDocumentEntityNames(any()) } returns emptyList()
        coEvery { kg.getLibraryDocumentEntityNames("doc-1") } returns listOf("星海项目", "光明园区")
        val source = source(dao, kg)
        val documents = source.listDocuments()

        assertEquals(100, documents.size)
        assertEquals("doc-1", documents.first().id)
        assertEquals("doc-100", documents.last().id)
        assertEquals("MD", documents.first().fileTypeLabel)
        assertEquals(2, documents.first().kgEntityCount)
        assertEquals("含 2 个图谱实体", documents.first().subtitle)
        assertEquals("", documents.last().subtitle)
        coVerify(exactly = 0) { kg.getLibraryDocumentEntityNames("doc-101") }
    }

    @Test
    fun `图谱实体按类型映射并过滤无效词和同名词`() = runBlocking {
        val kg = mockk<KgNodeDao>()
        val nodes = listOf(
            node("张明", "person"),
            node("星海集团", "organization"),
            node("光明园区", "location"),
            node("星海项目", "project"),
            node("RAG", "concept"),
            node("rag", "item"),
            node("启动仪式", "event"),
            node("12345", "concept"),
            node("无效。", "concept"),
            node("甲".repeat(RecordingHotwordPolicy.MAX_LENGTH + 1), "concept"),
            node("bad\u0000name", "person"),
            node("   ", "unknown"),
        )
        coEvery { kg.getAll() } returns nodes
        coEvery { kg.getByDocIds(listOf("doc-1")) } returns listOf(nodes.first())
        val source = source(mockk(), kg)

        val candidates = source.loadGraphEntities()
        assertEquals(listOf("张明", "星海集团", "光明园区", "星海项目", "RAG", "启动仪式"), candidates.map { it.text })
        assertEquals(
            listOf(
                RecordingHotwordCandidateCategory.PERSON_ORG,
                RecordingHotwordCandidateCategory.PERSON_ORG,
                RecordingHotwordCandidateCategory.PLACE_PROJECT,
                RecordingHotwordCandidateCategory.PLACE_PROJECT,
                RecordingHotwordCandidateCategory.TERM_ACRONYM,
                RecordingHotwordCandidateCategory.GENERAL,
            ),
            candidates.map { it.category },
        )
        assertTrue(candidates.all { it.selected && !it.alreadyExists && it.source == RecordingHotwordCandidateSource.KNOWLEDGE_GRAPH })
        assertEquals(candidates, source.loadGraphEntities(emptyList()))
        assertEquals(listOf("张明"), source.loadGraphEntities(listOf("doc-1")).map { it.text })
    }

    @Test
    fun `资料正文按选择顺序合并跳过失败并保留取消语义`() = runBlocking {
        val dao = mockk<FileEntryDao>()
        val entries = listOf(entry("a", "a.txt"), entry("b", "b.pdf"), entry("c", "c.docx"), entry("d", "d.html"))
        coEvery { dao.getActiveByUuid("root", any()) } coAnswers {
            entries.firstOrNull { it.uuid == secondArg<String>() }
        }
        mockkConstructor(LibraryTextReader::class, LibraryExtractedDocumentReader::class)
        try {
            coEvery { anyConstructed<LibraryTextReader>().read("root", "a", any()) } returns LibraryExtractedText("RAG", false)
            coEvery { anyConstructed<LibraryExtractedDocumentReader>().read(entries[1], any()) } throws IOException("解析失败")
            coEvery { anyConstructed<LibraryExtractedDocumentReader>().read(entries[2], any()) } returns LibraryExtractedText("星海项目", false)
            coEvery { anyConstructed<LibraryTextReader>().read("root", "d", any()) } returns
                LibraryExtractedText("<p>光明园区</p><script>ignored</script>", false)
            val source = source(dao, mockk())
            assertEquals("星海项目\n\nRAG", source.readDocumentsText(listOf("c", "b", "a", "a")))
            assertEquals("RAG\n\n星", source.readDocumentsText(listOf("a", "b", "c"), 6))
            assertEquals("光明园区", source.readDocumentsText(listOf("d")))
            assertTrue(runCatching { source.readDocumentsText(listOf("b", "missing")) }.exceptionOrNull() is IOException)
            coEvery { anyConstructed<LibraryTextReader>().read("root", "a", any()) } throws CancellationException("取消")
            assertTrue(runCatching { source.readDocumentsText(listOf("a", "c")) }.exceptionOrNull() is CancellationException)
        } finally {
            unmockkConstructor(LibraryTextReader::class, LibraryExtractedDocumentReader::class)
        }
    }

    @Test
    fun `模型显示云端优先并复用 AI 提取的输入预算`() = runBlocking {
        val gateway = mockk<RecordingTextProcessingGateway>()
        val cloud = RecordingCloudTarget("cloud", "云端模型", "cloud-model")
        val local = RecordingLocalTarget("本地模型", "local-model")
        every { gateway.currentCloudTarget() } returns cloud
        every { gateway.currentLocalTarget() } returns local
        coEvery { gateway.process(any(), any()) } returns RecordingTextResult(
            """[{"text":"RAG","category":"term_acronym"}]""", cloud.modelId,
        )
        val model = RecordingModel(gateway, { "说话人 $it" })
        assertEquals("云端模型", model.aiExtractionTargetLabel())
        val result = model.extractHotwords("RAG 技术资料", emptyList(), "会议", maxInputChars = 3)
        assertTrue(result.usedAi)
        assertTrue(result.truncatedInput)
        assertEquals("会议", result.sourceLabel)
        assertEquals("RAG", result.candidates.single().text)
        coVerify { gateway.process(match { it.input == "RAG" && it.cloudTarget == cloud }, any()) }
        every { gateway.currentCloudTarget() } returns null
        assertEquals("本地模型", model.aiExtractionTargetLabel())
        every { gateway.currentLocalTarget() } returns null
        assertNull(model.aiExtractionTargetLabel())
    }

    @Test
    fun `控制器合并图谱与正文并将已有热词取消选中`() = runBlocking {
        val knowledge = mockk<RecordingHotwordKnowledgeSource>()
        val graph = listOf("RAG", "星海项目").map { word ->
            RecordingHotwordCandidate(word, source = RecordingHotwordCandidateSource.KNOWLEDGE_GRAPH)
        }
        coEvery { knowledge.loadGraphEntities(null) } returns graph
        coEvery { knowledge.loadGraphEntities(listOf("doc")) } returns graph
        coEvery { knowledge.readDocumentsText(listOf("doc"), 80_000) } returns "rag\n光明园区"
        val store = RecordingHotwordStore(directory.resolve("hotwords.json"))
        store.write(listOf(RecordingHotword("existing", "rag", enabled = false)))
        val job = Job(coroutineContext[Job])
        try {
            val controller = controller(CoroutineScope(coroutineContext + job), store, knowledge)
            assertTrue(controller.hasKnowledgeHotwordSource)
            assertTrue(controller.canReadHotwordFiles)
            assertEquals(2, controller.countKnowledgeGraphEntitiesForHotwords())
            val graphResult = controller.loadKnowledgeGraphHotwords()
            assertTrue(graphResult.candidates.first().alreadyExists)
            assertFalse(graphResult.candidates.first().selected)
            val (raw, result) = controller.extractKnowledgeDocumentsHotwords(listOf("doc"), "会议")
            assertEquals("rag\n光明园区", raw)
            assertEquals("会议", result.sourceLabel)
            assertEquals(listOf("RAG", "星海项目", "光明园区"), result.candidates.map { it.text })
            assertEquals(RecordingHotwordCandidateSource.KNOWLEDGE_GRAPH, result.candidates.first().source)
            assertTrue(result.candidates.first().alreadyExists)
            assertFalse(result.candidates.first().selected)
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `候选导入在容量边界去重并持久化选中词条`() = runBlocking {
        val store = RecordingHotwordStore(directory.resolve("hotwords.json"))
        val previous = (1 until RecordingHotwordPolicy.MAX_LIBRARY).map { RecordingHotword("$it", "旧词$it") }
        store.write(previous)
        val job = Job(coroutineContext[Job])
        try {
            val controller = controller(CoroutineScope(coroutineContext + job), store)
            assertFalse(controller.hasKnowledgeHotwordSource)
            val result = controller.importHotwordCandidates(listOf(
                RecordingHotwordCandidate("未选中", selected = false),
                RecordingHotwordCandidate("已存在标记", alreadyExists = true, selected = true),
                RecordingHotwordCandidate("旧词1"),
                RecordingHotwordCandidate(" "),
                RecordingHotwordCandidate(" RAG ", " 检索增强 "),
                RecordingHotwordCandidate("rag"),
                RecordingHotwordCandidate("容量超限"),
            ))
            assertEquals(RecordingHotwordImport(1, 2, 2), result)
            val saved = store.read()
            assertEquals(RecordingHotwordPolicy.MAX_LIBRARY, saved.size)
            assertEquals(previous, saved.dropLast(1))
            assertEquals("RAG", saved.last().text)
            assertEquals("检索增强", saved.last().spoken)
            assertEquals(saved, controller.hotwords.value)
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `候选写盘失败时保留既有热词文件与内存快照`() = runBlocking {
        val store = RecordingHotwordStore(directory.resolve("hotwords.json"))
        val previous = listOf(RecordingHotword("existing", "既有词"))
        store.write(previous)
        val job = Job(coroutineContext[Job])
        try {
            val controller = controller(CoroutineScope(coroutineContext + job), store)
            // 占据原子写入的临时文件位置，模拟写盘失败。
            assertTrue(directory.resolve("hotwords.json.new").mkdir())
            assertNull(controller.importHotwordCandidates(listOf(RecordingHotwordCandidate("新增词"))))
            assertEquals(previous, store.read())
            assertEquals(previous, controller.hotwords.value)
        } finally {
            job.cancelAndJoin()
        }
    }

    private suspend fun controller(
        scope: CoroutineScope,
        store: RecordingHotwordStore,
        knowledge: RecordingHotwordKnowledgeSource? = null,
    ): RecordingController {
        val asr = mockk<RecordingAsrModelManager> {
            every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            every { spec } returns RecordingAsrPackage.CURRENT
        }
        val refine = mockk<RecordingRefineModelManager> {
            every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
            every { spec } returns RecordingRefinePackage.CURRENT
        }
        val speakers = mockk<RecordingSpeakerModelManager> {
            every { state } returns MutableStateFlow<RecordingAsrModelState>(RecordingAsrModelState.Missing)
        }
        return RecordingController(
            store = RecordingStore(directory.resolve("recordings")),
            recommendedModel = mockk(),
            model = mockk(),
            asr = asr,
            refine = refine,
            speakerModels = speakers,
            hotwordStore = store,
            voiceStore = RecordingVoiceStore(directory.resolve("voiceprints.json")),
            io = scope,
            decoderFactory = RecordingDecoderFactory { error("不应创建解码器") },
            recordAudio = { _, _, _, _, _, _, _ -> error("不应启动录音") },
            publishDocument = { _, _ -> error("不应发布录音") },
            refinerFactory = RecordingRefinerFactory { _, _ -> error("不应调用精修模型") },
            speakerEngine = mockk(),
            platform = RecordingControllerPlatform(
                defaultTitle = { "录音 $it" },
                enrollmentTitle = { "声纹录入" },
                assessHardware = { error("无需评估硬件") },
            ),
            organizationEnabled = false,
            hotwordDocumentReader = reader,
            hotwordKnowledgeSource = knowledge,
        ).also { withTimeout(5_000) { it.state.first { state -> state.ready } } }
    }

    private fun source(dao: FileEntryDao, kg: KgNodeDao) =
        InfinityRecordingHotwordKnowledgeSource({ dao }, { kg }, { root() }, { directory })

    private fun root() = entry("root", "root").copy(parentUuid = null, materializedPath = "/", isDirectory = true)

    private fun entry(id: String, name: String) = FileEntry(
        uuid = id, workspaceRootUuid = "root", parentUuid = "root", name = name,
        hash = "hash-$id", physicalRootPath = directory.absolutePath, materializedPath = "/$name",
        createdAt = 1, updatedAt = 1,
    )

    private fun node(name: String, type: String) = KgNodeEntity(id = "$type:$name", name = name, type = type, createdAt = 1)
}
