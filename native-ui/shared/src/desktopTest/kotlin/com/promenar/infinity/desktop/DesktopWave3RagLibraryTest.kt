package com.promenar.infinity.desktop

import com.promenar.infinity.data.document.DesktopPdfExtractor
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.memory.RoomLongTermMemoryRepository
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.rag.ExtractedEdge
import com.promenar.infinity.data.rag.ExtractedNode
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.data.rag.KgAliasMerge
import com.promenar.infinity.data.rag.KgCollectionRepository
import com.promenar.infinity.data.rag.PdfExtractor
import com.promenar.infinity.data.rag.RagImageCodec
import com.promenar.infinity.data.rag.RecursiveCharacterTextSplitter
import com.promenar.infinity.data.rag.TrigramTextSplitter
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.repository.KnowledgeGraphRepository
import com.promenar.infinity.data.repository.VectorRepository
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.domain.files.FileGraphState
import com.promenar.infinity.domain.library.AskScope
import com.promenar.infinity.domain.model.SearchFilters
import com.promenar.infinity.domain.model.VectorChunk
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.content.TextContent
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.StringWriter
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave3RagLibraryTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun pdfBoxExtractsAllPagesAndStopsAfterFirstPageWhenRequested() = runBlocking {
        val pdf = ByteArrayOutputStream()
        PDDocument().use { document ->
            listOf("Alpha on page one", "Beta on page two", "Gamma on page three").forEach { text ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, 12f)
                    content.newLineAtOffset(50f, 700f)
                    content.showText(text)
                    content.endText()
                }
            }
            document.save(pdf)
        }
        val bytes = pdf.toByteArray()
        val file = temporary.resolve("three-pages.pdf").toFile().apply { writeBytes(bytes) }
        val all = DesktopPdfExtractor.extractText(file)
        assertEquals(listOf("Alpha on page one", "Beta on page two", "Gamma on page three"), all.lines().filter(String::isNotBlank))
        assertEquals(PdfExtractor.PdfResult(3, all), PdfExtractor.extract { bytes.inputStream() }.getOrThrow())

        val first = StringWriter()
        var completed = 0
        val total = DesktopPdfExtractor.writePages(file, first) {
            completed++
            false
        }
        assertEquals(3, total)
        assertEquals(1, completed)
        assertEquals("Alpha on page one", first.toString().trim())
    }

    @Test
    fun skikoDecodesAndReencodesImage() = runBlocking {
        val png = ByteArrayOutputStream()
        assertTrue(ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", png))
        val bitmap = RagImageCodec.decode(png.toByteArray())
        try {
            assertEquals(1, bitmap.width)
            assertEquals(1, bitmap.height)
            val jpeg = RagImageCodec.encode(bitmap, "image/jpeg", 85)
            assertTrue(jpeg.copyOfRange(0, 2).contentEquals(byteArrayOf(0xff.toByte(), 0xd8.toByte())))
        } finally {
            RagImageCodec.release(bitmap)
        }
    }

    @Test
    fun splitTextVectorsMemoriesAndSettingsSurviveDatabaseReopen() = runBlocking {
        val dbFile = temporary.resolve("rag.sqlite").toFile()
        val prefsDir = temporary.resolve("preferences").toFile()
        val paragraphs = "Alpha vector evidence.\n\nBeta memory evidence."
        val recursive = RecursiveCharacterTextSplitter(chunkSize = 25, chunkOverlap = 0).splitText(paragraphs)
        val trigrams = TrigramTextSplitter(chunkSize = 12, chunkOverlap = 0).splitText("甲记录第一段。乙记录第二段。丙记录第三段。")
        assertEquals(listOf("Alpha vector evidence.", "Beta memory evidence."), recursive)
        assertTrue(trigrams.size >= 2)
        assertTrue(trigrams.joinToString("").contains("丙记录第三段"))

        val settings = DesktopKeyValueStoreFactory(prefsDir).open(LongTermMemoryPreferences.PREFERENCES_NAME)
        LongTermMemoryPreferences.setEnabled(settings, false)
        assertFalse(LongTermMemoryPreferences.isEnabled(DesktopKeyValueStoreFactory(prefsDir).open("infinity_settings")))

        val http = embeddingTransport()
        try {
            val embedding = EmbeddingClient("https://embedding.example.test", "fixture", "test-embed", http)
            val memoryId = DesktopDatabaseFactory.open(dbFile).use { handle ->
                val database = handle.database
                val vectors = VectorRepository(database.vectorDao(), embedding)
                vectors.index("test-document", (recursive + trigrams).mapIndexed { index, text -> VectorChunk(index, text) })
                RoomLongTermMemoryRepository(database)
                    .save(LongTermMemoryKind.PROJECT, "迁移结论", "资料库需要保留长期记忆").memory.id
            }
            DesktopDatabaseFactory.open(dbFile).use { handle ->
                val database = handle.database
                val vectors = VectorRepository(database.vectorDao(), embedding)
                val hits = vectors.search("Alpha", 20, SearchFilters(documentIds = listOf("test-document"), minScore = 0.99))
                assertEquals((recursive + trigrams).toSet(), hits.map { it.chunkText }.toSet())
                val memories = RoomLongTermMemoryRepository(database)
                assertEquals("资料库需要保留长期记忆", memories.get(memoryId)?.content)
                assertEquals(listOf(memoryId), memories.getAllForOwner(null).map { it.id })
            }
        } finally {
            http.close()
        }
    }

    @Test
    fun graphRepositoryReadsMergedEntitiesRelationshipsAndSharedState() = runBlocking {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val database = handle.database
            val graph = GraphStore(database)
            val collection = KgCollectionRepository.sessionCollectionId("graph-fixture")
            KgCollectionRepository(database).ensureSessionCollectionIfNeeded("graph-fixture", collection)
            val merged = KgAliasMerge.merge(
                listOf(
                    ExtractedNode("Atlas", "person", """{"aliases":["A. Atlas"]}"""),
                    ExtractedNode("A. Atlas", "person"),
                    ExtractedNode("Observatory", "place"),
                ),
                listOf(ExtractedEdge("A. Atlas", "Observatory", "visits")),
            )
            assertEquals(setOf("Atlas", "Observatory"), merged.nodes.map { it.name }.toSet())
            val ids = merged.nodes.associate { it.name to graph.upsertNode(it.name, it.type, it.metadata, collectionId = collection) }
            val edge = merged.edges.single()
            graph.createEdge(ids.getValue(edge.source), ids.getValue(edge.target), edge.relation, collectionId = collection)
            val alias = graph.upsertNode("A. Atlas", "person", collectionId = collection)
            assertEquals(ids.getValue("Atlas"), alias)

            val repository = KnowledgeGraphRepository(database.kgNodeDao(), database.kgEdgeDao())
            assertEquals(ids.values.toSet(), repository.getAllNodes().map { it.id }.toSet())
            val relation = repository.getAllEdges().single()
            assertEquals("visits", relation.relation)
            assertEquals(ids.getValue("Atlas"), relation.sourceId)
            assertEquals(ids.getValue("Observatory"), relation.targetId)
            val graphState = com.promenar.infinity.data.files.platformGraphState
            assertEquals(FileGraphState.EXTRACTED, graphState.state(10L, 10L, null))
            assertEquals(FileGraphState.NOT_EXTRACTED, graphState.state(9L, 10L, null))
            assertEquals(FileGraphState.PARTIAL, graphState.state(null, 10L, "kg.budget.calls"))
            assertTrue(graphState.isGraphIssue(VectorizationQueue.KG_CONFIRMATION_REQUIRED))
        }
    }

    @Test
    fun runtimeIndexesDocumentsAndCloseJoinsAnActiveIndexTask() = runBlocking {
        val paths = DesktopPlatformPaths(DesktopAppPaths.fromBaseDir(temporary.toFile()))
        val prefs = DesktopKeyValueStoreFactory(paths.prefsDir)
        prefs.open("infinity_settings").edit().putString("preset_embedding_model", MODEL_ID).apply()
        val blocked = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val http = embeddingTransport { text ->
            if ("cancel fixture" in text) {
                blocked.complete(Unit)
                try { awaitCancellation() } finally { finished.complete(Unit) }
            }
        }
        try {
            ProviderManager.create(prefs, InMemoryEphemeralSecretStore()).use { providers ->
                DesktopDatabaseFactory.openInMemory().use { handle ->
                    val database = handle.database
                    val directory = temporary.resolve("library").toFile().apply { mkdir() }
                    val root = FileEntry("library-root", "library-root", null, "Library", "library-identity",
                        isDirectory = true, physicalRootPath = directory.path, materializedPath = "/", createdAt = 1L, updatedAt = 1L)
                    database.fileEntryDao().insert(root)
                    val runtime = DesktopWave3RagLibraryRuntime.create(
                        database, paths, prefs, providers, fixtureRouter(), SessionExecutionGate(),
                        ensureLibraryRoot = { root }, visibleMounts = { emptyList() }, httpClient = http,
                    )
                    runtime.use {
                        val file = addDocument(database, root, "guide", "Library indexing keeps the guide searchable.")
                        runtime.libraryDocumentIndexer.enqueue(root.uuid, file)
                        withTimeout(10_000L) {
                            while (database.fileEntryDao().getActiveByUuid(root.uuid, file.uuid)?.vectorizedAt == null) delay(25)
                        }
                        assertEquals(file.uuid, runtime.vectorRepository.search("guide", 3, SearchFilters()).first().documentId)
                        assertTrue(runtime.libraryAskService.keywordSearch("guide", AskScope.AllIndexed, 5).any { it.documentId == file.uuid })
                        assertEquals("Library indexing keeps the guide searchable.", runtime.libraryKnowledgeSource.body(file.uuid)?.text)
                        // memorySearchPort 动态委托到当前 MemoryManager，配置热切换时始终读最新实例。
                        assertNotNull(runtime.memorySearchPort)
                        assertNotNull(runtime.memoryManager)
                        assertTrue(runtime.longTermMemoryPort === runtime.longTermMemoryAccess)
                        assertTrue(runtime.graphStatePort.isGraphIssue(VectorizationQueue.KG_CONFIRMATION_REQUIRED))
                        runtime.workspaceIndexCleaner.clear(root.uuid, file.uuid, true)
                        assertTrue(database.vectorDao().getByDocIds(listOf(file.uuid)).isEmpty())

                        val pending = addDocument(database, root, "pending", "cancel fixture")
                        runtime.libraryDocumentIndexer.enqueue(root.uuid, pending)
                        withTimeout(10_000L) { blocked.await() }
                        runtime.close()
                        assertTrue(finished.isCompleted)
                        assertFalse(runtime.vectorizationQueue.state.value.isProcessing)
                        assertNull(database.fileEntryDao().getActiveByUuid(root.uuid, pending.uuid)?.vectorizedAt)
                        assertNotNull(database.vectorizationTaskDao().getByWorkspaceFile(root.uuid, pending.uuid,
                            VectorizationQueue.TYPE_DOCUMENT_REFERENCE))
                    }
                    assertNotNull(database.fileEntryDao().getActiveByUuid(root.uuid, root.uuid))
                }
            }
        } finally {
            http.close()
        }
    }

    private suspend fun addDocument(database: InfinityDatabase, root: FileEntry, id: String, content: String): FileEntry {
        val file = java.io.File(root.physicalRootPath, "$id.txt").apply { writeText(content) }
        val entry = FileEntry(id, root.uuid, root.uuid, file.name, Sha256Utils.hashFile(file),
            mimeType = "text/plain", sizeBytes = file.length(), physicalRootPath = root.physicalRootPath,
            materializedPath = "/${file.name}", createdAt = 2L, updatedAt = 2L)
        database.fileEntryDao().insert(entry)
        return entry
    }

    private fun embeddingTransport(beforeResponse: suspend (String) -> Unit = {}): HttpClient = HttpClient(MockEngine { request ->
        val body = (request.body as TextContent).text
        beforeResponse(body)
        val count = Json.parseToJsonElement(body).jsonObject.getValue("input").jsonArray.size
        val rows = (0 until count).joinToString(",") { """{"index":$it,"embedding":[1.0,0.0,0.0]}""" }
        respondOk("""{"data":[$rows],"usage":{"total_tokens":1}}""")
    }) { install(HttpTimeout) }

    private fun fixtureRouter() = object : ProviderRequestRouter {
        private val config = UnifiedProviderConfig(
            ProtocolType.OpenAI_ChatCompletions, "https://embedding.example.test", "fixture", "test-embed",
        )

        override fun resolve(modelId: String): ProviderResolution =
            ProviderResolution.Success(ResolvedProviderModel(modelId, "test-embed", "fixture", "Fixture", config))

        override fun createClient(resolved: ResolvedProviderModel): UnifiedLlmClient =
            error("测试只允许使用进程内嵌入响应")
    }

    private companion object {
        const val MODEL_ID = "fixture::test-embed"
    }
}
