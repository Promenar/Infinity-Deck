package com.promenar.infinity.desktop

import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.agent.KnowledgeFileAccess
import com.promenar.infinity.data.document.DocumentTextDecoding
import com.promenar.infinity.data.document.external.ExternalDocument
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.model.DocumentScope
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.domain.files.FilePreview
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.LOCAL_RECORDING_MIME
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.ui.chat.DesktopSessionFileManagerServices
import com.promenar.infinity.ui.chat.resolveDesktopDraftFile
import com.promenar.infinity.ui.chat.resolveDesktopResourceExplorerServices
import com.promenar.infinity.ui.document.external.DesktopExternalDocumentTargets
import com.promenar.infinity.ui.document.external.ExternalDocumentLibrarySaveResult
import com.promenar.infinity.ui.document.external.desktopExternalDocumentViewModelFactory
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopFilesParityTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `外部文档保存到真实 Room 索引资料库且目录查询与去重命名同源`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val targets = DesktopExternalDocumentTargets(graph)
            val root = graph.ensureLibraryRoot()
            assertEquals(root.uuid, targets.knowledgeRootUuid())
            assertTrue(targets.folderExists(root.uuid))
            assertFalse(targets.folderExists("missing-folder"))
            assertFalse(targets.folderExists("/工作"))

            val folder = graph.indexedWorkspace.createDirectoryInWorkspace(
                workspaceRootUuid = root.uuid,
                uuid = UUID.randomUUID().toString(),
                name = "工作",
                parentUuid = root.uuid,
                materializedPath = "/工作",
            )
            val rootFolders = targets.folders(root.uuid)
            assertEquals(1, rootFolders.size)
            assertEquals(folder.uuid, rootFolders.single().uuid)
            assertEquals("工作", rootFolders.single().name)
            assertEquals("/工作", rootFolders.single().path)
            assertTrue(targets.folderExists(folder.uuid))

            val firstDoc = stagedDocument("# 周报\n\n第一版正文", "周报.md")
            val saved = targets.saveToKnowledgeDirectory(firstDoc, folder.uuid)
                as ExternalDocumentLibrarySaveResult.Saved
            assertEquals("周报.md", saved.name)
            assertEquals("/工作/周报.md", saved.path)

            val roomEntry = graph.indexedWorkspace.getByUuid(root.uuid, saved.documentId)
            assertNotNull(roomEntry)
            assertEquals("/工作/周报.md", roomEntry?.materializedPath)
            assertEquals(firstDoc.sha256, roomEntry?.hash)
            assertEquals(
                "# 周报\n\n第一版正文",
                File(root.physicalRootPath, "工作/周报.md").readText(),
            )
            assertTrue(
                graph.database.vectorizationTaskDao()
                    .getByWorkspaceFiles(root.uuid, listOf(saved.documentId))
                    .isNotEmpty(),
            )

            DesktopLibraryRuntime(graph).use { runtime ->
                val listed = runtime.fileManagerServices.operations.list("kb", "/工作")
                assertTrue(listed.any { it.name == "周报.md" && it.ref == FileRef("kb", "/工作/周报.md") })
            }

            // 同名同内容复用已有文档，不重复建档
            val reused = targets.saveToKnowledgeDirectory(
                stagedDocument("# 周报\n\n第一版正文", "周报.md"),
                folder.uuid,
            ) as ExternalDocumentLibrarySaveResult.Saved
            assertEquals(saved.documentId, reused.documentId)
            assertEquals(saved.path, reused.path)

            // 同名异内容追加序号，保留两份文档
            val renamed = targets.saveToKnowledgeDirectory(
                stagedDocument("# 周报\n\n第二版正文", "周报.md"),
                folder.uuid,
            ) as ExternalDocumentLibrarySaveResult.Saved
            assertNotEquals(saved.documentId, renamed.documentId)
            assertEquals("周报 (1).md", renamed.name)
            assertEquals("/工作/周报 (1).md", renamed.path)
            assertNotNull(graph.indexedWorkspace.getByUuid(root.uuid, renamed.documentId))

            val missingResult = targets.saveToKnowledgeDirectory(firstDoc, "missing-folder")
            assertTrue(missingResult is ExternalDocumentLibrarySaveResult.Failed)

            // sessions() 过滤系统资料库会话，只保留可见用户会话
            graph.agentRepository.create(Agent("ext-agent", "文档助手"))
            graph.sessionRepository.create(Session("ext-session", "ext-agent", title = "项目讨论"))
            val choices = targets.sessions()
            assertTrue(choices.any { it.sessionId == "ext-session" })
            assertFalse(choices.any { it.sessionId == "__infinity_rag_workspace__" })

            // 默认 ViewModel 工厂直连 graph.composerDocumentInbox 与 documentWorkspaceSaver
            assertNotNull(desktopExternalDocumentViewModelFactory(graph))
        }
    }

    @Test
    fun `资料库运行时共用主应用 SessionExecutionGate 串行写屏障`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val sessionId = "gated-session"
            graph.database.sessionDao().insert(SessionEntity(sessionId, "agent", title = "串行会话", createdAt = 1, updatedAt = 1))
            graph.ensurePrivateRoot(sessionId)

            DesktopLibraryRuntime(graph).use { runtime ->
                val entered = CompletableDeferred<Unit>()
                val release = CompletableDeferred<Unit>()
                val holder = launch(Dispatchers.IO) {
                    graph.sessionExecutionGate.withSessionMutation(sessionId) {
                        entered.complete(Unit)
                        release.await()
                    }
                }
                withTimeout(5_000) { entered.await() }

                val writeJob = async(Dispatchers.IO) {
                    runtime.fileManagerServices.operations.createTextFile(
                        FileRef("session:$sessionId", "/"),
                        "gated.txt",
                        "guarded-content",
                    )
                }
                try {
                    assertNull(withTimeoutOrNull(200) { writeJob.await() })
                } finally {
                    release.complete(Unit)
                }
                holder.join()

                val created = withTimeout(5_000) { writeJob.await() }
                assertEquals("gated.txt", created.name)
                assertEquals(FileRef("session:$sessionId", "/gated.txt"), created.ref)
            }
        }
    }

    @Test
    fun `资料库录音音频解析、挂载预览与编辑保存同步回写录音控制器`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val root = graph.ensureLibraryRoot()
            val recordingId = UUID.randomUUID().toString()
            val initialMarkdown = "# 初始标题\n\n## 整理稿\n\n初始整理内容\n\n## 原始转写\n\n原始片段"
            val initialBytes = initialMarkdown.encodeToByteArray()
            val entry = graph.indexedWorkspace.createFileInWorkspaceStreaming(
                workspaceRootUuid = root.uuid,
                uuid = recordingId,
                name = "访谈.md",
                mimeType = LOCAL_RECORDING_MIME,
                parentUuid = root.uuid,
                materializedPath = "/访谈.md",
                maxBytes = initialBytes.size.toLong(),
            ) { it.write(initialBytes) }

            val recordingSession = RecordingSession(
                id = recordingId,
                createdAt = 1_000L,
                title = "初始标题",
                phase = RecordingPhase.Finished,
                mode = RecordingMode.Raw,
                segments = listOf(RecordingSegment(0L, 1_000L, "原始片段")),
                organized = "初始整理内容",
                documentId = recordingId,
                documentHash = entry.hash,
            )
            graph.recordingRuntime.recordingStore.write(recordingSession)
            val audioFile = graph.recordingRuntime.recordingStore.audio(recordingId)
            Files.createDirectories(audioFile.parentFile.toPath())
            Files.write(audioFile.toPath(), byteArrayOf(0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00))
            withTimeout(5_000) { graph.recordingRuntime.controller.state.first { it.ready } }
            graph.recordingRuntime.controller.reloadFromDisk()

            graph.agentRepository.create(
                Agent(
                    id = "rec-agent",
                    name = "录音助手",
                    retrievalConfig = AgentRetrievalConfig(knowledgeFileAccess = KnowledgeFileAccess.ALWAYS),
                ),
            )
            graph.sessionRepository.create(
                Session(
                    id = "rec-session",
                    agentId = "rec-agent",
                    title = "录音复核",
                    ragOptions = RagOptions(documentScope = DocumentScope.ALL_INDEXED),
                ),
            )
            val kbMount = graph.wave2S2.mounts.visible("rec-session").single()

            DesktopLibraryRuntime(graph).use { runtime ->
                assertEquals(audioFile.canonicalFile, runtime.recordingAudioFile(recordingId)?.canonicalFile)
                assertNull(runtime.recordingAudioFile("not-a-uuid"))
                assertNull(runtime.recordingAudioFile("../escape"))
                assertNull(runtime.recordingAudioFile(UUID.randomUUID().toString()))

                // 挂载知识库可直接通过资料库文件服务预览录音音频
                val audioPreview = runtime.fileManagerServices.operations.preview(
                    FileRef("external:${kbMount.id}", "/访谈.wav"),
                )
                assertTrue(audioPreview is FilePreview.Audio)

                // 通过资料库文件服务编辑保存录音整理稿后自动回写录音控制器
                val updatedMarkdown = "# 修订后标题\n\n## 整理稿\n\n更新后的整理稿\n\n## 原始转写\n\n原始片段"
                val savedItem = runtime.fileManagerServices.operations.saveTextFile(
                    FileRef("kb", "/访谈.md"),
                    updatedMarkdown,
                    entry.hash,
                )
                assertEquals("访谈.md", savedItem.name)

                val synced = graph.recordingRuntime.controller.state.value.sessions.single { it.id == recordingId }
                assertEquals("修订后标题", synced.title)
                assertEquals("更新后的整理稿", synced.organized)
                assertEquals(Sha256Utils.hash(updatedMarkdown), synced.documentHash)
                assertTrue(synced.manualEdit)
                assertEquals(synced.organized, graph.recordingRuntime.recordingStore.readSession(recordingId)?.organized)

                // 图谱宿主客户端正常构建
                assertNotNull(runtime.kgActionsHost.createBatchExtraction())
                assertNotNull(runtime.kgActionsHost.createEntityResolution())
            }
        }
    }

    @Test
    fun `会话资源管理器优先复合同源资料库服务且拖放解析覆盖工作区与挂载`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val workspaceDir = Files.createDirectory(temporary.resolve("project-ws")).toRealPath().toFile()
            val codeFile = workspaceDir.resolve("Main.kt").apply { writeText("fun main() = Unit") }
            val workspace = WorkspaceEntity("ws-shared", WorkspaceEntity.KIND_SHARED, "演示项目", workspaceDir.path, 1)
            graph.database.workspaceDao().insert(workspace)

            val sessionId = "explorer-session"
            graph.agentRepository.create(Agent("exp-agent", "资源助手"))
            graph.sessionRepository.create(Session(sessionId, "exp-agent", title = "会话A", workspaceId = workspace.id))
            val privateRoot = graph.ensurePrivateRoot(sessionId)
            val privateNote = File(privateRoot.physicalRootPath, "note.md").apply { writeText("私有笔记") }

            val mountedDir = Files.createDirectory(temporary.resolve("extra-mount")).toRealPath().toFile()
            val mountedFile = mountedDir.resolve("ref.txt").apply { writeText("外部参考") }

            DesktopLibraryRuntime(graph).use { runtime ->
                val shared = resolveDesktopResourceExplorerServices(runtime, graph, sessionId)
                assertSame(runtime.fileManagerServices, shared.fileManagerServices)
                assertSame(runtime.externalFolderManager, shared.externalFolderManager)

                val fallback = resolveDesktopResourceExplorerServices(null, graph, sessionId)
                assertTrue(fallback.fileManagerServices is DesktopSessionFileManagerServices)
                assertNull(fallback.externalFolderManager)

                val mount = runtime.externalFolderManager.addRealPath("参考", sessionId, mountedDir.path)

                val wsResolved = resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/Main.kt"), runtime)
                assertEquals(codeFile.canonicalFile, wsResolved?.first)
                assertEquals(workspaceDir.canonicalFile, wsResolved?.second?.canonicalFile)

                val privateResolved = resolveDesktopDraftFile(graph, sessionId, FileRef("session:$sessionId", "/note.md"), runtime)
                assertEquals(privateNote.canonicalFile, privateResolved?.first)
                assertEquals(workspaceDir.canonicalFile, privateResolved?.second?.canonicalFile)

                val mountResolved = resolveDesktopDraftFile(graph, sessionId, FileRef("external:${mount.id}", "/ref.txt"), runtime)
                assertEquals(mountedFile.canonicalFile, mountResolved?.first)
                assertEquals(workspaceDir.canonicalFile, mountResolved?.second?.canonicalFile)

                // 跨会话位置与未授权全局位置一律拒绝
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("session:other-session", "/note.md"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("kb", "/anything.md"), runtime))
            }
        }
    }

    @Test
    fun `外部文档超长文件名碰撞按 UTF-8 字节安全截断且落盘无覆盖无乱码`() = runBlocking<Unit> {
        val validMaxChinese = "测".repeat(84) + ".md"
        assertEquals(255, validMaxChinese.toByteArray(Charsets.UTF_8).size)
        assertEquals(validMaxChinese, DesktopExternalDocumentTargets.normalizeLibraryDocumentName(validMaxChinese))
        assertNull(DesktopExternalDocumentTargets.normalizeLibraryDocumentName("测".repeat(85) + ".md"))
        assertNull(DesktopExternalDocumentTargets.normalizeLibraryDocumentName("a".repeat(253) + ".md"))

        val chineseCollision = DesktopExternalDocumentTargets.collisionDocumentName("中".repeat(83) + ".md", 1)
        assertTrue(chineseCollision.toByteArray(Charsets.UTF_8).size <= 255)
        assertEquals("中".repeat(82) + " (1).md", chineseCollision)

        val asciiCollision = DesktopExternalDocumentTargets.collisionDocumentName("a".repeat(251) + ".md", 10)
        assertEquals(255, asciiCollision.toByteArray(Charsets.UTF_8).size)
        assertEquals("a".repeat(247) + " (10).md", asciiCollision)

        val surrogateCollision = DesktopExternalDocumentTargets.collisionDocumentName("𠀀".repeat(63) + ".md", 1)
        assertEquals(255, surrogateCollision.toByteArray(Charsets.UTF_8).size)
        assertEquals("𠀀".repeat(62) + " (1).md", surrogateCollision)

        val surrogateMidBoundary = DesktopExternalDocumentTargets.collisionDocumentName("𠀀".repeat(63) + ".md", 10)
        assertEquals(252, surrogateMidBoundary.toByteArray(Charsets.UTF_8).size)
        assertEquals("𠀀".repeat(61) + " (10).md", surrogateMidBoundary)

        val extremeExtCollision = DesktopExternalDocumentTargets.collisionDocumentName("a." + "b".repeat(252), 1)
        assertTrue(extremeExtCollision.toByteArray(Charsets.UTF_8).size <= 255)
        assertNotNull(DesktopExternalDocumentTargets.normalizeLibraryDocumentName(extremeExtCollision))

        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val targets = DesktopExternalDocumentTargets(graph)
            val root = graph.ensureLibraryRoot()
            val folder = graph.indexedWorkspace.createDirectoryInWorkspace(
                workspaceRootUuid = root.uuid,
                uuid = UUID.randomUUID().toString(),
                name = "长名",
                parentUuid = root.uuid,
                materializedPath = "/长名",
            )

            // 252 UTF-8 字节中文长文件名发生同名异内容冲突
            val longChineseName = "文".repeat(83) + ".md"
            assertEquals(252, longChineseName.toByteArray(Charsets.UTF_8).size)
            val zhFirst = targets.saveToKnowledgeDirectory(
                stagedDocument("# 中文长名第一版", longChineseName),
                folder.uuid,
            ) as ExternalDocumentLibrarySaveResult.Saved
            val zhSecond = targets.saveToKnowledgeDirectory(
                stagedDocument("# 中文长名第二版", longChineseName),
                folder.uuid,
            ) as ExternalDocumentLibrarySaveResult.Saved

            assertEquals(longChineseName, zhFirst.name)
            assertNotEquals(zhFirst.documentId, zhSecond.documentId)
            assertNotEquals(zhFirst.name, zhSecond.name)
            assertTrue(zhSecond.name.toByteArray(Charsets.UTF_8).size <= 255)
            assertEquals("文".repeat(82) + " (1).md", zhSecond.name)
            assertEquals("# 中文长名第一版", File(root.physicalRootPath, "长名/${zhFirst.name}").readText())
            assertEquals("# 中文长名第二版", File(root.physicalRootPath, "长名/${zhSecond.name}").readText())

            // 254 UTF-8 字节 ASCII 长文件名发生同名异内容冲突
            val longAsciiName = "a".repeat(251) + ".md"
            assertEquals(254, longAsciiName.toByteArray(Charsets.UTF_8).size)
            val asciiFirst = targets.saveToKnowledgeDirectory(
                stagedDocument("# ASCII first", longAsciiName),
                folder.uuid,
            ) as ExternalDocumentLibrarySaveResult.Saved
            val asciiSecond = targets.saveToKnowledgeDirectory(
                stagedDocument("# ASCII second", longAsciiName),
                folder.uuid,
            ) as ExternalDocumentLibrarySaveResult.Saved

            assertEquals(longAsciiName, asciiFirst.name)
            assertNotEquals(asciiFirst.documentId, asciiSecond.documentId)
            assertTrue(asciiSecond.name.toByteArray(Charsets.UTF_8).size <= 255)
            assertEquals("a".repeat(248) + " (1).md", asciiSecond.name)
            assertEquals("# ASCII first", File(root.physicalRootPath, "长名/${asciiFirst.name}").readText())
            assertEquals("# ASCII second", File(root.physicalRootPath, "长名/${asciiSecond.name}").readText())
        }
    }

    @Test
    fun `外部文档摘要不匹配不落盘不触发索引且并发同内容保存干净复用`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val targets = DesktopExternalDocumentTargets(graph)
            val root = graph.ensureLibraryRoot()
            val folder = graph.indexedWorkspace.createDirectoryInWorkspace(
                workspaceRootUuid = root.uuid,
                uuid = UUID.randomUUID().toString(),
                name = "校验",
                parentUuid = root.uuid,
                materializedPath = "/校验",
            )

            val validDoc = stagedDocument("# 实际正文\n\n摘要校验测试", "坏摘要.md")
            val mismatched = validDoc.copy(sha256 = "0".repeat(64))
            val failed = targets.saveToKnowledgeDirectory(mismatched, folder.uuid)
            assertTrue(failed is ExternalDocumentLibrarySaveResult.Failed)

            assertNull(graph.indexedWorkspace.getByMaterializedPath(root.uuid, "/校验/坏摘要.md"))
            assertNull(
                graph.database.fileEntryDao().getAnyStateByMaterializedPathForLifecycle(root.uuid, "/校验/坏摘要.md"),
            )
            assertTrue(graph.indexedWorkspace.observeChildren(root.uuid, folder.uuid).first().isEmpty())
            assertTrue(graph.database.vectorizationTaskDao().observeLibraryTasks(root.uuid).first().isEmpty())
            assertTrue(graph.wave3.pendingDocumentIndexCoordinator.snapshot().isEmpty())
            assertTrue(File(root.physicalRootPath, "校验").listFiles().orEmpty().isEmpty())

            // 并发同名同内容保存时干净复用单一条目，不生成多余副本
            val sameDocs = List(4) { stagedDocument("# 并发同内容正文", "并发文档.md") }
            val results = sameDocs.map { doc ->
                async(Dispatchers.IO) { targets.saveToKnowledgeDirectory(doc, folder.uuid) }
            }.awaitAll()
            val savedResults = results.map { it as ExternalDocumentLibrarySaveResult.Saved }
            assertEquals(1, savedResults.map { it.documentId }.distinct().size)
            assertTrue(savedResults.all { it.path == "/校验/并发文档.md" })
            assertEquals(1, graph.indexedWorkspace.observeChildren(root.uuid, folder.uuid).first().size)
        }
    }

    @Test
    fun `resolveDesktopDraftFile 逐段校验符号链接拦截中间目录和叶文件链接`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val workspaceDir = Files.createDirectory(temporary.resolve("symlink-ws")).toRealPath().toFile()
            val outsideDir = Files.createDirectory(temporary.resolve("symlink-outside")).toRealPath().toFile()
            val outsideFile = outsideDir.resolve("secret.txt").apply { writeText("机密") }

            val nestedDir = workspaceDir.resolve("docs/nested").apply { mkdirs() }
            val nestedFile = nestedDir.resolve("guide.md").apply { writeText("正常文档") }
            val realDir = workspaceDir.resolve("real-dir").apply { mkdirs() }
            val insideFile = realDir.resolve("inside.md").apply { writeText("根内文档") }

            Files.createSymbolicLink(workspaceDir.resolve("link-out-dir").toPath(), outsideDir.toPath())
            Files.createSymbolicLink(workspaceDir.resolve("link-in-dir").toPath(), realDir.toPath())
            Files.createSymbolicLink(workspaceDir.resolve("leaf-out.md").toPath(), outsideFile.toPath())
            Files.createSymbolicLink(workspaceDir.resolve("leaf-in.md").toPath(), insideFile.toPath())

            val workspace = WorkspaceEntity("ws-symlink", WorkspaceEntity.KIND_SHARED, "链接检查", workspaceDir.path, 1)
            graph.database.workspaceDao().insert(workspace)
            val sessionId = "symlink-session"
            graph.agentRepository.create(Agent("sym-agent", "安全助手"))
            graph.sessionRepository.create(Session(sessionId, "sym-agent", title = "安全会话", workspaceId = workspace.id))

            DesktopLibraryRuntime(graph).use { runtime ->
                val ok = resolveDesktopDraftFile(
                    graph,
                    sessionId,
                    FileRef("workspace:${workspace.id}", "/docs/nested/guide.md"),
                    runtime,
                )
                assertEquals(nestedFile.canonicalFile, ok?.first)
                assertEquals(workspaceDir.canonicalFile, ok?.second?.canonicalFile)

                // 真实目录本身允许拖入草稿以粘贴工作区目录路径
                val okDir = resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/docs/nested"), runtime)
                assertEquals(nestedFile.parentFile.canonicalFile, okDir?.first)
                assertEquals(workspaceDir.canonicalFile, okDir?.second?.canonicalFile)

                // 符号链接目录本身及其子路径（指向根外与根内）均拒绝
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/link-out-dir"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/link-in-dir"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/link-out-dir/secret.txt"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/link-in-dir/inside.md"), runtime))

                // 叶文件符号链接（指向根外与根内）均拒绝
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/leaf-out.md"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/leaf-in.md"), runtime))

                // 含 `.` / `..` 路径段均拒绝
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/docs/../docs/nested/guide.md"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/./docs/nested/guide.md"), runtime))
                assertNull(resolveDesktopDraftFile(graph, sessionId, FileRef("workspace:${workspace.id}", "/../symlink-outside/secret.txt"), runtime))
            }
        }
    }

    private fun stagedDocument(text: String, name: String): ExternalDocument {
        val bytes = text.encodeToByteArray()
        val dir = Files.createTempDirectory(temporary, "staged-ext-").toFile()
        val file = File(dir, name).apply { writeBytes(bytes) }
        return ExternalDocument(
            id = UUID.randomUUID().toString(),
            displayName = name,
            file = file,
            sizeBytes = bytes.size.toLong(),
            sha256 = DocumentTextDecoding.sha256(bytes),
            text = text,
        )
    }

    private fun paths() = DesktopAppPaths.fromBaseDir(temporary.toRealPath().toFile())
}
