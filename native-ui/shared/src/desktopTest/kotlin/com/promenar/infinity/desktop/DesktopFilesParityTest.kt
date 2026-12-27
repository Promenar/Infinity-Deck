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
