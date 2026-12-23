package com.promenar.infinity.desktop

import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.agent.KnowledgeFileAccess
import com.promenar.infinity.data.knowledge.KnowledgeAccessPreview
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.model.DocumentScope
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.model.json
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.LOCAL_RECORDING_MIME
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.skills.MountedWorkspaceSkill
import com.promenar.infinity.ui.chat.manager.skills.RequestKnowledgeAccessSkill
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopKnowledgeAccessTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `同步会话的知识库访问工具按智能体档位与工具开关下发`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val session = seedSession(graph)
            val runtime = graph.wave2S2
            assertTrue(graph.skillRegistry.getSkill(REQUEST) is RequestKnowledgeAccessSkill)
            for (resolver in listOf(runtime.sessionToolResolver, runtime.mainChatToolResolver)) {
                assertTrue(resolver.resolveForExecution(session).any { it.function.name == REQUEST })
                assertFalse(resolver.resolveForExecution(session.copy(options = SessionOptions(toolsEnabled = false)))
                    .any { it.function.name == REQUEST })
            }
            setAccess(graph, KnowledgeFileAccess.OFF)
            assertFalse(runtime.sessionToolResolver.resolveForExecution(session).any { it.function.name == REQUEST })
            assertFalse(runtime.mainChatToolResolver.resolveForExecution(session).any { it.function.name == REQUEST })
        }
    }

    @Test
    fun `规划预览与实际审批目标一致且批准后文件工具和资料库均能读取`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val root = graph.ensureLibraryRoot()
            seedDocument(graph, root)
            val session = seedSession(graph)
            val preview = graph.wave2S2.knowledgeAccessPlanner.preview(session.id)
            assertTrue(preview.allowed, preview.reason)
            assertEquals(root.uuid, preview.knowledgeBases.single().rootUuid)
            assertEquals("/mnt/knowledge", preview.knowledgeBases.single().path)
            assertTrue(graph.wave2S2.mounts.visible(session.id).isEmpty())
            val receipt = approval(graph, session, requestArgs())
            assertEquals(preview, json.decodeFromString<KnowledgeAccessPreview>(receipt))
            val denied = execute(graph, session, REQUEST, requestArgs())
            assertEquals("error", denied.status)
            assertTrue(graph.wave2S2.mounts.visible(session.id).isEmpty())
            val granted = execute(graph, session, REQUEST, requestArgs(), receipt)
            success(granted)
            assertEquals(receipt, granted.data)
            val mount = graph.wave2S2.mounts.visible(session.id).single()
            assertEquals(ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, mount.sourceType)
            assertTrue(mount.readOnly)
            assertEquals(root.uuid, mount.sourceId)

            assertTrue(graph.skillRegistry.getSkill("list_files") is MountedWorkspaceSkill)
            assertTrue(graph.skillRegistry.getSkill("read_file") is MountedWorkspaceSkill)
            val mountsList = execute(graph, session, "list_files", pathArgs("/mnt"))
            success(mountsList)
            assertTrue("/mnt/knowledge" in mountsList.content, mountsList.content)
            val listed = execute(graph, session, "list_files", pathArgs("/mnt/knowledge"))
            success(listed)
            assertTrue(DOCUMENT_PATH in listed.content, listed.content)
            val read = execute(graph, session, "read_file", pathArgs(DOCUMENT_PATH))
            success(read)
            assertTrue(ORIGINAL in read.content, read.content)
            DesktopLibraryRuntime(graph).use { library ->
                assertEquals(ORIGINAL, library.externalFolderManager.read(session.id, DOCUMENT_PATH).decodeToString())
            }

            // 已持久化的挂载在会话权限改变后立即失去读取能力。
            setAccess(graph, KnowledgeFileAccess.OFF)
            assertError("ACCESS_DENIED", execute(graph, session, "read_file", pathArgs(DOCUMENT_PATH)))
            assertEquals(mount.id, graph.wave2S2.mounts.visible(session.id).single().id)
        }
    }

    @Test
    fun `只读拒绝文档修改而读写升级保留身份并支持创建写入移动删除`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val root = graph.ensureLibraryRoot()
            val original = seedDocument(graph, root)
            val session = seedSession(graph)
            val mounts = graph.wave2S2.mounts
            grant(graph, session)
            val readOnly = mounts.visible(session.id).single()
            val writeArgs = buildJsonObject {
                put("path", DOCUMENT_PATH)
                put("content", UPDATED)
                put("expectedHash", original.hash)
            }
            assertError("READ_ONLY", execute(graph, session, "write_file", writeArgs))
            assertError("READ_ONLY", execute(graph, session, "delete_file", pathArgs(DOCUMENT_PATH)))
            assertFalse(mounts.isKnowledgePathWritable(session.id, DOCUMENT_PATH))
            assertEquals(ORIGINAL, mounts.read(session.id, DOCUMENT_PATH, 1024).decodeToString())

            grant(graph, session, "read_write")
            val writable = mounts.visible(session.id).single()
            assertEquals(readOnly.id, writable.id)
            assertEquals(readOnly.alias, writable.alias)
            assertFalse(writable.readOnly)
            assertEquals(ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE, writable.sourceType)
            assertTrue(mounts.isKnowledgePathWritable(session.id, DOCUMENT_PATH))
            success(execute(graph, session, "write_file", writeArgs))
            assertError("CONFLICT", execute(graph, session, "write_file", writeArgs))
            val updatedHash = Sha256Utils.hash(UPDATED)
            assertEquals(updatedHash, graph.indexedWorkspace.getByUuid(root.uuid, original.uuid)?.hash)
            DesktopLibraryRuntime(graph).use { library ->
                assertEquals(UPDATED, library.externalFolderManager.read(session.id, DOCUMENT_PATH).decodeToString())
            }
            success(execute(graph, session, "create_directory", buildJsonObject {
                put("parentPath", "/mnt/knowledge")
                put("name", "归档")
            }))
            success(execute(graph, session, "create_file", buildJsonObject {
                put("parentPath", "/mnt/knowledge/归档")
                put("name", "新增.md")
                put("content", "新建文档")
            }))
            val other = Files.createDirectory(temporary.resolve("other")).toRealPath()
            mounts.addRealPath("other", session.id, other.toString())
            assertError("UNSUPPORTED", execute(graph, session, "move_file", buildJsonObject {
                put("path", DOCUMENT_PATH)
                put("newParentPath", "/mnt/other")
            }))
            assertFalse(Files.exists(other.resolve("guide.md")))
            val movedPath = "/mnt/knowledge/归档/已移动.md"
            success(execute(graph, session, "move_file", buildJsonObject {
                put("path", DOCUMENT_PATH)
                put("newParentPath", "/mnt/knowledge/归档")
                put("newName", "已移动.md")
                put("expectedHash", updatedHash)
            }))
            assertNull(graph.indexedWorkspace.getByMaterializedPath(root.uuid, "/guide.md"))
            assertEquals(original.uuid, graph.indexedWorkspace.getByMaterializedPath(root.uuid, "/归档/已移动.md")?.uuid)
            assertEquals(UPDATED, mounts.read(session.id, movedPath, 1024).decodeToString())
            success(execute(graph, session, "delete_file", buildJsonObject {
                put("path", movedPath)
                put("expectedHash", updatedHash)
            }))
            assertNull(graph.indexedWorkspace.getByUuid(root.uuid, original.uuid))
            assertFalse(Files.exists(Path.of(root.physicalRootPath, "归档", "已移动.md")))
            grant(graph, session)
            assertTrue(mounts.visible(session.id).single { it.id == readOnly.id }.readOnly)
        }
    }

    @Test
    fun `篡改审批收据或挂载身份变化拒绝执行同轮拒绝后不再挂载`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            seedDocument(graph, graph.ensureLibraryRoot())
            val session = seedSession(graph)
            val args = requestArgs()
            val receipt = approval(graph, session, args)
            val preview = json.decodeFromString<KnowledgeAccessPreview>(receipt)
            val modified = listOf(
                preview.copy(sessionId = "another-session"),
                preview.copy(accessMode = "read_write"),
                preview.copy(knowledgeBases = preview.knowledgeBases.map { it.copy(alias = "tampered", path = "/mnt/tampered") }),
            )
            for (changed in modified) {
                assertError("APPROVAL_TARGET_CHANGED", execute(graph, session, REQUEST, args, json.encodeToString(changed)))
            }
            assertTrue(graph.wave2S2.mounts.visible(session.id).isEmpty())
            grant(graph, session)
            val upgrade = approval(graph, session, requestArgs("read_write"))
            val mounts = graph.wave2S2.mounts
            mounts.remove(mounts.visible(session.id).single().id)
            grant(graph, session)
            assertError("APPROVAL_TARGET_CHANGED", execute(graph, session, REQUEST, requestArgs("read_write"), upgrade))
            mounts.remove(mounts.visible(session.id).single().id)

            graph.messageRepository.insert(Message("denied", MessageRole.TOOL, "用户未授权", name = REQUEST, createdAt = 3), session.id)
            val rejected = execute(graph, session, REQUEST, args, approval(graph, session, args))
            assertEquals("error", rejected.status)
            assertEquals("用户未授权", rejected.content)
            assertTrue(mounts.visible(session.id).isEmpty())
        }
    }

    @Test
    fun `ALWAYS仅在新建会话事件自动挂载且录音整理稿可在只读档版本化写入`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val root = graph.ensureLibraryRoot()
            val recordingBytes = "录音整理稿".encodeToByteArray()
            val recording = graph.indexedWorkspace.createFileInWorkspaceStreaming(
                root.uuid, "01234567-89ab-4def-8123-456789abcdef", "录音.md", LOCAL_RECORDING_MIME, root.uuid, "/录音.md", recordingBytes.size.toLong(),
            ) { it.write(recordingBytes) }
            val session = seedSession(graph, KnowledgeFileAccess.ALWAYS)
            val mounts = graph.wave2S2.mounts
            val mount = mounts.visible(session.id).single()
            assertTrue(mount.readOnly)
            assertFalse(graph.wave2S2.sessionToolResolver.resolveForExecution(session).any { it.function.name == REQUEST })
            assertTrue(mounts.requireKnowledgeMutation(session.id, "/mnt/knowledge/录音.md", recordingEdit = true))
            assertFalse(mounts.isKnowledgePathWritable(session.id, "/mnt/knowledge/录音.wav"))
            val audio = graph.recordingRuntime.recordingStore.audio(recording.uuid)
            Files.createDirectories(audio.parentFile.toPath())
            val audioBytes = byteArrayOf(1, 2, 3, 4)
            Files.write(audio.toPath(), audioBytes)
            assertTrue(mounts.read(session.id, "/mnt/knowledge/录音.wav", 1024).contentEquals(audioBytes))
            assertError("READ_ONLY", execute(graph, session, "delete_file", pathArgs("/mnt/knowledge/录音.wav")))
            success(execute(graph, session, "write_file", buildJsonObject {
                put("path", "/mnt/knowledge/录音.md")
                put("expectedHash", recording.hash)
                put("content", "更新整理稿")
            }))
            assertEquals(Sha256Utils.hash("更新整理稿"), graph.indexedWorkspace.getByUuid(root.uuid, recording.uuid)?.hash)
            assertError("READ_ONLY", execute(graph, session, "delete_file", pathArgs("/mnt/knowledge/录音.md")))
            mounts.remove(mount.id)
            graph.sessionRepository.create(session)
            assertTrue(mounts.visible(session.id).isEmpty())
        }
    }

    @Test
    fun `直接授权拒绝普通会话根与资料库范围并且批次复核失败无部分挂载`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val root = graph.ensureLibraryRoot()
            seedDocument(graph, root)
            val session = seedSession(graph)
            val mounts = graph.wave2S2.mounts
            val sessionRoot = requireNotNull(session.workspaceRootUuid)
            val failure = runCatching { mounts.addKnowledgeBase("invalid", session.id, sessionRoot) }.exceptionOrNull()
            assertEquals("UNAVAILABLE", (failure as? ExternalFolderException)?.code)
            val libraryFailure = runCatching {
                mounts.addKnowledgeBase("invalid", ExternalMountPaths.LIBRARY_SCOPE, root.uuid)
            }.exceptionOrNull()
            assertEquals("INVALID_SESSION", (libraryFailure as? ExternalFolderException)?.code)
            val preview = graph.wave2S2.knowledgeAccessPlanner.preview(session.id)
            val target = preview.knowledgeBases.single()
            val change = runCatching { mounts.grantKnowledgeBaseAccess(session.id, listOf(target, target)) }.exceptionOrNull()
            assertEquals("APPROVAL_TARGET_CHANGED", (change as? ExternalFolderException)?.code)
            assertTrue(mounts.visible(session.id).isEmpty())
        }
    }

    @Test
    fun `批次第二项写入失败时回滚此前升级并可用原审批重新执行`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            seedDocument(graph, graph.ensureLibraryRoot())
            val session = seedSession(graph)
            grant(graph, session)
            val mounts = graph.wave2S2.mounts
            val before = mounts.visible(session.id).single()
            graph.database.sessionDao().insert(SessionEntity("second-kb", "__system__", "第二知识库", createdAt = 1, updatedAt = 1))
            seedDocument(graph, graph.ensurePrivateRoot("second-kb"))
            val args = requestArgs("read_write")
            val receipt = approval(graph, session, args)
            assertEquals(2, json.decodeFromString<KnowledgeAccessPreview>(receipt).knowledgeBases.size)
            graph.database.executeBoundSql("""
                CREATE TRIGGER reject_second_knowledge_mount BEFORE INSERT ON external_mounts
                WHEN NEW.alias = '第二知识库'
                BEGIN SELECT RAISE(ABORT, 'test mount failure'); END
            """.trimIndent())
            try {
                assertEquals("error", execute(graph, session, REQUEST, args, receipt).status)
                assertEquals(listOf(before), mounts.visible(session.id))
            } finally {
                graph.database.executeBoundSql("DROP TRIGGER reject_second_knowledge_mount")
            }
            success(execute(graph, session, REQUEST, args, receipt))
            assertEquals(2, mounts.visible(session.id).size)
            assertTrue(mounts.visible(session.id).all { !it.readOnly })
        }
    }

    @Test
    fun `备份恢复仅含根目录身份标记的知识库可正常挂载并读取`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val restoredDir = temporary.toRealPath().resolve("restored-kb-root")
            Files.createDirectories(restoredDir)
            val attrs = Files.readAttributes(restoredDir, java.nio.file.attribute.BasicFileAttributes::class.java, java.nio.file.LinkOption.NOFOLLOW_LINKS)
            val nonce = java.util.UUID.randomUUID().toString()
            Files.writeString(restoredDir.resolve(".infinity_root_identity"), PersistentFileIdentity.marker(nonce, attrs.fileKey()))
            val rootHash = PersistentFileIdentity.encode(nonce, attrs.fileKey())
            val rootUuid = "restored-kb-root-uuid"
            graph.database.sessionDao().insert(SessionEntity(
                id = "__infinity_rag_workspace__", agentId = "__system__", title = "RAG Workspace",
                workspaceRootUuid = rootUuid, createdAt = 1, updatedAt = 1,
            ))
            val rootEntry = FileEntry(
                uuid = rootUuid, workspaceRootUuid = rootUuid, parentUuid = null,
                name = "RAG Workspace", hash = rootHash, mimeType = "inode/directory",
                isDirectory = true, sizeBytes = 0, physicalRootPath = restoredDir.toString(),
                materializedPath = "/", createdAt = 1, updatedAt = 1,
            )
            graph.database.fileEntryDao().insert(rootEntry)
            val novelText = "帝国暗面第一章正文"
            Files.writeString(restoredDir.resolve("chapter1.md"), novelText)
            val docEntry = FileEntry(
                uuid = "doc-restored-1", workspaceRootUuid = rootUuid, parentUuid = rootUuid,
                name = "chapter1.md", hash = Sha256Utils.hash(novelText), mimeType = "text/markdown",
                isDirectory = false, sizeBytes = novelText.toByteArray().size.toLong(),
                physicalRootPath = restoredDir.toString(), materializedPath = "/chapter1.md",
                vectorizedAt = 1, createdAt = 1, updatedAt = 1,
            )
            graph.database.fileEntryDao().insert(docEntry)
            graph.database.vectorDao().insert(VectorEntity(
                id = "vec-restored-1", docId = docEntry.uuid, fileUuid = docEntry.uuid,
                content = novelText, embedding = ByteArray(12), createdAt = 1,
            ))
            val session = seedSession(graph)
            grant(graph, session)
            val readResult = execute(graph, session, "read_file", pathArgs("/mnt/knowledge/chapter1.md"))
            success(readResult)
            assertTrue(readResult.content.contains(novelText))
        }
    }

    private fun paths() = DesktopAppPaths.fromBaseDir(temporary.toRealPath().toFile())

    private suspend fun seedSession(graph: DesktopAppGraph, access: KnowledgeFileAccess = KnowledgeFileAccess.ON_REQUEST): Session {
        graph.agentRepository.create(Agent("knowledge-agent", "资料助手", retrievalConfig = AgentRetrievalConfig(knowledgeFileAccess = access)))
        graph.sessionRepository.create(Session(
            "knowledge-session", "knowledge-agent", runMode = SessionRunMode.LINUX,
            ragOptions = RagOptions(documentScope = DocumentScope.ALL_INDEXED),
        ))
        graph.messageRepository.insert(Message("user", MessageRole.USER, "读取资料", createdAt = 1), "knowledge-session")
        graph.messageRepository.insert(Message("assistant", MessageRole.ASSISTANT, "", createdAt = 2), "knowledge-session")
        return graph.wave2S2.prepareSession("knowledge-session")
    }

    private suspend fun setAccess(graph: DesktopAppGraph, access: KnowledgeFileAccess) {
        val agent = requireNotNull(graph.agentRepository.getById("knowledge-agent"))
        graph.agentRepository.update(agent.copy(retrievalConfig = AgentRetrievalConfig(knowledgeFileAccess = access)))
    }

    private suspend fun seedDocument(graph: DesktopAppGraph, root: FileEntry): FileEntry {
        val document = graph.indexedWorkspace.createFileInWorkspace(root.uuid, "${root.uuid}-document", "guide.md", ORIGINAL, root.uuid, "/guide.md")
        // 授权目录需要至少一条有效索引。独立的已索引文档保留在根中，
        // 因而编辑测试目标导致其向量失效时，知识库仍属于可见范围。
        val anchorText = "资料库索引夹具"
        val anchorPath = Path.of(root.physicalRootPath, "indexed.md")
        Files.writeString(anchorPath, anchorText)
        val anchor = FileEntry(
            uuid = "${root.uuid}-indexed", workspaceRootUuid = root.uuid, parentUuid = root.uuid,
            name = "indexed.md", hash = Sha256Utils.hash(anchorText), mimeType = "text/markdown",
            sizeBytes = Files.size(anchorPath), physicalRootPath = root.physicalRootPath, materializedPath = "/indexed.md",
            vectorizedAt = 1, createdAt = 1, updatedAt = 1,
        )
        graph.database.fileEntryDao().insert(anchor)
        graph.database.vectorDao().insert(VectorEntity(
            id = "vector-${anchor.uuid}", docId = anchor.uuid, fileUuid = anchor.uuid,
            content = anchorText, embedding = ByteArray(12), createdAt = 1,
        ))
        return document
    }

    private fun requestArgs(mode: String = "read_only") = buildJsonObject {
        put("reason", "核对资料原文")
        put("mode", mode)
    }

    private fun pathArgs(path: String) = buildJsonObject { put("path", path) }

    private suspend fun approval(graph: DesktopAppGraph, session: Session, args: JsonObject): String {
        val tool = graph.wave2S2.sessionToolResolver.resolveForExecution(session).single { it.function.name == REQUEST }
        return requireNotNull(graph.wave2S2.approvalTarget(session, tool, args.toString()))
    }

    private suspend fun grant(graph: DesktopAppGraph, session: Session, mode: String = "read_only") {
        val args = requestArgs(mode)
        success(execute(graph, session, REQUEST, args, approval(graph, session, args)))
    }

    private suspend fun execute(graph: DesktopAppGraph, session: Session, name: String, args: JsonObject, receipt: String? = null): ToolResult =
        requireNotNull(graph.skillRegistry.getSkill(name)).execute(args, object : SkillExecutionContext {
            override val sessionId = session.id
            override val agentId = session.agentId
            override val assistantMessageId = "assistant"
            override val workspacePath = session.workspacePath
            override val workspaceRootUuid = requireNotNull(session.workspaceRootUuid)
            override val approvedExecutionTarget = receipt
            override val isApprovalBoundExecution = receipt != null
        })

    private fun success(result: ToolResult) = assertEquals("success", result.status, result.content)

    private fun assertError(code: String, result: ToolResult) {
        assertEquals("error", result.status, result.content)
        assertTrue(result.content.contains(code), result.content)
    }

    private companion object {
        const val REQUEST = "request_knowledge_access"
        const val DOCUMENT_PATH = "/mnt/knowledge/guide.md"
        const val ORIGINAL = "真实知识库文档：部署指南"
        const val UPDATED = "已更新的部署指南"
    }
}
