package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.data.branch.BranchWorktreeWorkspaceResolver
import com.promenar.infinity.data.files.DefaultExplorerSearch
import com.promenar.infinity.data.files.DefaultFileLocationsSource
import com.promenar.infinity.data.files.DefaultFileManagerServices
import com.promenar.infinity.data.files.DefaultFileOperations
import com.promenar.infinity.data.files.DefaultPinnedFolderStore
import com.promenar.infinity.data.files.FileBackendHandle
import com.promenar.infinity.data.files.FileImportMetadata
import com.promenar.infinity.data.files.FileManagerPlatform
import com.promenar.infinity.data.files.FileMutationGuard
import com.promenar.infinity.data.files.LocationKey
import com.promenar.infinity.data.files.LocationTitles
import com.promenar.infinity.data.files.MountedBackend
import com.promenar.infinity.data.files.PreferencesPinPersistence
import com.promenar.infinity.data.files.StartupFileBackend
import com.promenar.infinity.data.files.WorkspaceGitInspector
import com.promenar.infinity.data.files.isSystemSession
import com.promenar.infinity.data.files.parseLocationId
import com.promenar.infinity.data.files.platformTransferWorkspaceBackend
import com.promenar.infinity.data.files.safeTransferRootName
import com.promenar.infinity.data.files.userSkillsBackend
import com.promenar.infinity.data.library.ask.RoomKnowledgeCitationRepository
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.rag.GraphExtractor
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.data.rag.KgBatchExtraction
import com.promenar.infinity.data.rag.KgEntityResolutionModel
import com.promenar.infinity.data.rag.KgEntityResolutionStore
import com.promenar.infinity.data.rag.KgExtractionBudget
import com.promenar.infinity.data.rag.KgExtractionSettings
import com.promenar.infinity.data.rag.KgModelLimits
import com.promenar.infinity.data.rag.KgRequestClient
import com.promenar.infinity.data.rag.PreferencesKgUsageStore
import com.promenar.infinity.data.remote.protocol.ProtocolFactory
import com.promenar.infinity.data.ssh.SftpChunkDirective
import com.promenar.infinity.data.ssh.SftpMountTransport
import com.promenar.infinity.data.ssh.SftpRuntimeMountTransport
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.ssh.sftpPartPath
import com.promenar.infinity.data.ssh.sftpResumableDownloadChunked
import com.promenar.infinity.data.ssh.sftpResumableUploadChunked
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.RemotePreviewCache
import com.promenar.infinity.data.storage.RemotePreviewKey
import com.promenar.infinity.data.storage.RemoteTransferJournal
import com.promenar.infinity.data.storage.SftpExternalFolderBackend
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.WorkspaceLibrary
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopMountSnapshots
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.ExternalMountOperationBindings
import com.promenar.infinity.domain.storage.IExternalFolderManager
import com.promenar.infinity.domain.storage.RemoteOverwritePolicy
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.domain.storage.TransferTraffic
import com.promenar.infinity.domain.storage.RemoteTransferDirection
import com.promenar.infinity.domain.storage.RemoteTransferReceipt
import com.promenar.infinity.domain.storage.RemoteTransferRequest
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.domain.storage.RemoteTransferSummary
import com.promenar.infinity.domain.storage.RemoteTransferTask
import com.promenar.infinity.domain.storage.SftpRemoteDirEntry
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.domain.storage.SftpRemoteProbeResult
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.LOCAL_RECORDING_MIME
import com.promenar.infinity.recording.hasRecordingSessions
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * macOS / Desktop 资料库工作台运行时：
 * 围绕 [DesktopAppGraph] 统一装配文件服务、本地/SFTP 挂载管理器、远程预览缓存、
 * 断点续传传输控制器、工作区库、引用仓储与图谱批量抽取宿主，并永久屏蔽 Linux 子系统挂载。
 */
class DesktopLibraryRuntime(
    val graph: DesktopAppGraph,
) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    internal val sshRuntime: SshRuntime by lazy { graph.wave2S2.ssh }
    private val remotePreviewCacheLazy = lazy { RemotePreviewCache(graph.paths.cachesDir) }
    val remotePreviewCache: RemotePreviewCache by remotePreviewCacheLazy
    private val internalMountsLazy = lazy { DesktopLibraryExternalFolderManager(graph, sshRuntime) }
    private val internalMounts: DesktopLibraryExternalFolderManager by internalMountsLazy
    val externalFolderManager: IExternalFolderManager
        get() = internalMounts
    private val internalTransfersLazy = lazy {
        DesktopLibraryTransferController(
            graph = graph,
            sshRuntime = sshRuntime,
            previewCache = remotePreviewCache,
        )
    }
    private val internalTransfers: DesktopLibraryTransferController by internalTransfersLazy
    val remoteTransferController: RemoteTransferController
        get() = internalTransfers

    val fileManagerServices: DefaultFileManagerServices by lazy { createFileManagerServices() }
    val workspaceLibrary: WorkspaceLibrary by lazy {
        WorkspaceLibrary(
            workspaceDao = graph.database.workspaceDao(),
            resolveWorkspace = graph.sessionWorkspaceResolver::resolveWorkspace,
            backendFor = graph.sessionWorkspaceResolver::backend,
            knowledge = graph.indexedWorkspace,
            indexEvents = graph.indexEvents,
            projectsRoot = graph.sessionWorkspaceResolver.projectsRoot,
            onRemoved = { wsId -> fileManagerServices.pins.unpinLocation("workspace:$wsId") },
        )
    }
    val citations: RoomKnowledgeCitationRepository by lazy { RoomKnowledgeCitationRepository(graph.database) }
    val kgActionsHost: LibraryKgActionsHost by lazy { DesktopLibraryKgActionsHost(graph) }

    suspend fun removeExternalMount(mountId: String) {
        externalFolderManager.remove(mountId)
        fileManagerServices.pins.unpinLocation("external:$mountId")
    }

    suspend fun setMountReadOnly(mountId: String, readOnly: Boolean) {
        externalFolderManager.setMountReadOnly(mountId, readOnly)
    }

    suspend fun startChatInWorkspace(workspaceId: String, title: String): String? = withContext(Dispatchers.IO) {
        val agent = graph.database.agentDao().getAll()
            .firstOrNull { it.id != "__system__" }
            ?: return@withContext null
        val sessionId = UUID.randomUUID().toString()
        val session = Session(
            id = sessionId,
            agentId = agent.id,
            title = title,
            workspaceId = workspaceId,
        )
        graph.sessionRepository.create(session)
        sessionId
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        if (internalTransfersLazy.isInitialized()) {
            runCatching { internalTransfersLazy.value.close() }
        }
        if (remotePreviewCacheLazy.isInitialized()) {
            runCatching { remotePreviewCacheLazy.value.close() }
        }
    }

    private fun createFileManagerServices(): DefaultFileManagerServices {
        val isZh = Locale.getDefault().language.equals("zh", ignoreCase = true)
        val workspaceGit = WorkspaceGitInspector(graph.gitStatusCache)
        val skillsRoot = graph.platformPaths.filesDir.resolve("agent_skills")
        val locations = DefaultFileLocationsSource(
            sessions = graph.database.sessionDao().observeAll(),
            workspaces = graph.database.workspaceDao().observeAll(),
            // macOS 桌面端永久禁用本地 Linux 运行时入口
            linuxReady = flowOf(false),
            mounts = externalFolderManager::observeMounts,
            resolveSession = graph::resolveS2Workspace,
            resolveWorkspace = graph.sessionWorkspaceResolver::resolveWorkspace,
            mountAvailable = { mount -> mount.sourceType != "saf_tree" },
            gitStatus = { graph.gitStatusCache.status(it) },
            workspaceGitStatus = { workspaceGit.status(it) },
            invalidateGitStatus = graph.gitStatusCache::invalidateAll,
            cachedGitStatus = { graph.gitStatusCache.cachedStatus(it) },
            cachedWorkspaceGitStatus = { workspaceGit.cachedStatus(it) },
            titles = LocationTitles(
                library = if (isZh) "知识库" else "Library",
                sessions = if (isZh) "会话文件" else "Session files",
                linux = "Linux",
                skills = if (isZh) "用户技能" else "User skills",
            ),
            agentWorkspaceIds = graph.database.agentDao().observeAll().map { agents ->
                agents.mapNotNull { it.defaultWorkspaceId }
            },
            resolveSessionDirectory = { id ->
                val session = graph.database.sessionDao().getById(id)
                if (session == null) {
                    null
                } else {
                    val path = session.workspacePath?.takeIf(String::isNotBlank)
                        ?: session.workspaceRootUuid?.let { rootUuid ->
                            graph.database.fileEntryDao().getActiveByUuid(rootUuid, rootUuid)?.physicalRootPath
                        }
                    val directory = path?.let(::File)
                        ?: graph.paths.workspacesDir.resolve(Sha256Utils.hash(id))
                    directory.absoluteFile.parentFile?.canonicalFile?.resolve(directory.name)
                }
            },
            userSkillsPath = { skillsRoot.path },
            includeLinuxExecutionPaths = false,
            projectsRootPath = {
                runCatching { graph.sessionWorkspaceResolver.projectsRoot.canonicalPath }
                    .getOrDefault(graph.sessionWorkspaceResolver.projectsRoot.path)
            },
        )
        val backends = DesktopLibraryFileBackends(graph, internalMounts, skillsRoot)
        val guard = FileMutationGuard(graph.sessionExecutionGate) { sessionId ->
            graph.wave2S2.generationCoordinator.isSessionBusy(sessionId) ||
                graph.chatService.sessions.value.any { it.id == sessionId && it.isGenerating } ||
                graph.wave2S2.store.getSession(sessionId)?.approvalRequest != null ||
                graph.database.sessionDao().getById(sessionId)?.approvalRequest != null ||
                graph.directoryWorkspaceBusyChecks.isBusy(sessionId)
        }
        val operations = DefaultFileOperations(
            platform = DesktopLibraryFileManagerPlatform(graph.paths.cachesDir),
            resolve = backends::resolve,
            sessions = { graph.database.sessionDao().getAll() },
            repository = graph.indexedWorkspace,
            tasks = graph.database.vectorizationTaskDao(),
            indexEvents = graph.wave3.pendingDocumentIndexCoordinator,
            guard = guard,
            pendingTargets = graph.wave3.pendingDocumentIndexCoordinator::snapshot,
            database = graph.database,
            liveTasks = { graph.wave3.vectorizationQueue.state.value.queue },
            onFilesDeleted = { ids ->
                if (hasRecordingSessions(graph.platformPaths.recordingsDir.canonicalFile, ids)) {
                    runCatching { graph.recordingRuntime.controller.deleteForDocuments(ids) }
                }
            },
            remotePreviewCache = remotePreviewCache,
            remoteHostIdentity = internalMounts::hostIdentityFor,
            hasPrivateFiles = { session ->
                val rootId = session.workspaceRootUuid
                if (rootId == null) {
                    false
                } else {
                    val rootEntry = runCatching { graph.indexedWorkspace.getByUuid(rootId, rootId) }.getOrNull()
                    val dir = rootEntry?.physicalRootPath?.let(::File)
                    dir != null && dir.isDirectory && (dir.list()?.isNotEmpty() == true)
                }
            },
            roomWrites = createLibraryRoomWrites(),
        )
        val pins = DefaultPinnedFolderStore(
            persistence = PreferencesPinPersistence(graph.preferences.open("infinity_settings")),
            validLocations = locations.observePinnableLocationIds(),
        )
        val remoteInvalidations = graph.database.invalidationTracker
            .createFlow("sync_cas_refs", "workspaces", "workspace_files", "sessions", emitInitialState = false)
            .map { Unit }
        return DefaultFileManagerServices(
            locations = locations,
            operations = operations,
            pins = pins,
            explorerSearch = DefaultExplorerSearch(operations),
            remoteInvalidations = remoteInvalidations,
        )
    }

    /** 解析资料库录音文档对应的本机原始音频文件（校验规范 UUID、录音会话存在性与非符号链接常规文件）。 */
    internal fun recordingAudioFile(documentId: String): File? {
        if (!isValidRecordingUuid(documentId)) return null
        if (!hasRecordingSessions(graph.platformPaths.recordingsDir.canonicalFile, listOf(documentId))) return null
        val file = graph.recordingRuntime.recordingStore.audio(documentId)
        val parent = file.parentFile ?: return null
        return file.takeIf {
            runCatching { DesktopWorkspaceAccess.root(parent.path) }.isSuccess &&
                Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS)
        }
    }

    /** 资料库编辑保存录音整理稿后同步回写桌面录音控制器，保持整理稿、标题与哈希一致。 */
    internal suspend fun onRecordingDocumentSaved(
        documentId: String,
        content: String,
        newHash: String,
    ) {
        if (!isValidRecordingUuid(documentId)) return
        if (!hasRecordingSessions(graph.platformPaths.recordingsDir.canonicalFile, listOf(documentId))) return
        graph.recordingRuntime.controller.syncFromLibraryDocument(documentId, content, newHash)
    }

    private fun createLibraryRoomWrites(): IFileOperationRepository =
        object : IFileOperationRepository by graph.fileOperationRepository {
            override suspend fun writeFileAtomicExact(
                workspaceRootUuid: String,
                uuid: String,
                newContent: String,
                sessionId: String,
                expectedHash: String,
            ): WriteResult {
                val libraryRootUuid = runCatching { graph.ensureLibraryRoot().uuid }.getOrNull()
                val isRecording = workspaceRootUuid == libraryRootUuid &&
                    graph.indexedWorkspace.getByUuid(workspaceRootUuid, uuid)
                        ?.let { !it.isDirectory && it.mimeType == LOCAL_RECORDING_MIME } == true
                suspend fun performWrite(): WriteResult {
                    val result = graph.fileOperationRepository.writeFileAtomicExact(
                        workspaceRootUuid = workspaceRootUuid,
                        uuid = uuid,
                        newContent = newContent,
                        sessionId = sessionId,
                        expectedHash = expectedHash,
                    )
                    if (result is WriteResult.Success && isRecording) {
                        onRecordingDocumentSaved(uuid, newContent, result.newHash)
                    }
                    return result
                }
                return if (isRecording) {
                    com.promenar.infinity.recording.recordingLibraryDocumentLock(uuid).withLock {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { performWrite() }
                    }
                } else {
                    performWrite()
                }
            }
        }

    private fun isValidRecordingUuid(id: String): Boolean =
        runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)
}

internal val LocalDesktopLibraryRuntime = staticCompositionLocalOf<DesktopLibraryRuntime?> { null }

@Composable
internal fun rememberSharedOrCreateDesktopLibraryRuntime(graph: DesktopAppGraph): DesktopLibraryRuntime {
    val shared = LocalDesktopLibraryRuntime.current
    return if (shared != null && shared.graph === graph) shared else rememberDesktopLibraryRuntime(graph)
}

@Composable
fun rememberDesktopLibraryRuntime(graph: DesktopAppGraph): DesktopLibraryRuntime {
    val runtime = remember(graph) { DesktopLibraryRuntime(graph) }
    DisposableEffect(runtime) {
        onDispose { runtime.close() }
    }
    return runtime
}

private class DesktopLibraryFileManagerPlatform(
    override val cacheDir: File,
) : FileManagerPlatform {
    override fun importMetadata(uri: String): FileImportMetadata {
        val file = sourcePath(uri)
        return FileImportMetadata(file.fileName.toString(), Files.size(file))
    }

    override fun openImport(uri: String): InputStream =
        Channels.newInputStream(FileChannel.open(sourcePath(uri), READ, NOFOLLOW_LINKS))

    override fun share(file: File, name: String?): String = file.toURI().toASCIIString()

    private fun sourcePath(raw: String): Path {
        val trimmed = raw.trim()
        val path = if (trimmed.startsWith("file:", ignoreCase = true)) {
            val uri = try {
                URI(trimmed)
            } catch (error: Exception) {
                throw IOException("本地文件 URI 格式无效", error)
            }
            if (uri.isOpaque || !uri.scheme.equals("file", ignoreCase = true) || uri.authority != null) {
                throw IOException("仅支持本地文件")
            }
            try {
                Path.of(uri).toAbsolutePath().normalize()
            } catch (error: Exception) {
                throw IOException("本地文件路径解析失败", error)
            }
        } else {
            File(trimmed).toPath().toAbsolutePath().normalize()
        }
        var current = requireNotNull(path.root)
        for (part in path) {
            current = current.resolve(part)
            val attributes = Files.readAttributes(current, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (attributes.isSymbolicLink) throw IOException("本地文件路径经过符号链接")
        }
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw IOException("本地文件不存在")
        return path
    }
}

private class DesktopLibraryFileBackends(
    private val graph: DesktopAppGraph,
    private val mounts: DesktopLibraryExternalFolderManager,
    private val skillsRoot: File,
) {
    suspend fun resolve(locationId: String): FileBackendHandle = when (val key = parseLocationId(locationId)) {
        LocationKey.Library -> room(locationId, "__infinity_rag_workspace__", graph.ensureLibraryRoot().uuid)
        is LocationKey.Session -> {
            val session = graph.database.sessionDao().getById(key.id)?.takeUnless(::isSystemSession)
                ?: throw FileOpException(FileOpCode.NOT_FOUND)
            room(locationId, session.id, graph.ensurePrivateRoot(session.id).uuid)
        }
        is LocationKey.Workspace -> {
            val sessions = graph.database.sessionDao().getAll().filterNot(::isSystemSession)
            val branch = key.id.removePrefix(BranchWorktreeWorkspaceResolver.ID_PREFIX)
                .takeIf { key.id.startsWith(BranchWorktreeWorkspaceResolver.ID_PREFIX) }
            val resolved = if (branch != null) graph.resolveS2Workspace(branch)
            else graph.sessionWorkspaceResolver.resolveWorkspace(key.id)
            val directory = when (resolved) {
                is SessionWorkspace.Directory -> resolved
                is SessionWorkspace.Unavailable -> {
                    val code = when (resolved.code) {
                        "NOT_FOUND" -> FileOpCode.NOT_FOUND
                        "ACCESS_DENIED", "PERMISSION_LOST" -> FileOpCode.PERMISSION_LOST
                        "INVALID_PATH" -> FileOpCode.INVALID_NAME
                        "UNSUPPORTED" -> FileOpCode.UNSUPPORTED
                        else -> FileOpCode.IO
                    }
                    throw FileOpException(code, message = resolved.reason)
                }
                SessionWorkspace.Private -> throw FileOpException(FileOpCode.NOT_FOUND, message = "工作区登记已删除")
            }
            if (directory.workspace.id != key.id) throw FileOpException(FileOpCode.NOT_FOUND)
            val owners = sessions.filter { session ->
                session.id == branch || (branch == null && session.workspaceId == key.id && session.worktreeDirectory == null)
            }.map { it.id }.sorted()
            val backend = StartupFileBackend(graph.sessionWorkspaceResolver.backend(directory), owners) { directory.root }
            FileBackendHandle(
                locationId = locationId,
                backend = backend,
                sessionIds = owners,
                writable = true,
                physicalRoot = directory.root,
                rootName = directory.root.name,
            )
        }
        is LocationKey.External -> {
            val record = graph.database.externalMountDao().get(key.id)
                ?: throw FileOpException(FileOpCode.NOT_FOUND)
            val mount = mounts.visible(record.scopeKey).singleOrNull { it.id == key.id }
                ?: throw FileOpException(FileOpCode.NOT_FOUND)
            if (mount.unavailableReason != null && !mount.isSftpRemoteSource) {
                throw FileOpException(FileOpCode.PERMISSION_LOST)
            }
            val backend = mounts.backend(mount.sessionId, mapOf(mount.alias to mount.id))
            val physical = when (mount.sourceType) {
                ExternalMountPaths.WORKSPACE_SOURCE ->
                    (graph.sessionWorkspaceResolver.resolveWorkspace(mount.sourceId) as? SessionWorkspace.Directory)?.root
                ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE ->
                    graph.indexedWorkspace.getByUuid(mount.sourceId, mount.sourceId)?.physicalRootPath?.let(::File)
                "real_path" -> runCatching { DesktopWorkspaceAccess.root(mount.sourceId) }.getOrNull()
                else -> null
            }
            val sessionIds = if (ExternalMountPaths.isLibraryScope(mount.sessionId)) emptyList() else listOf(mount.sessionId)
            val writable = !mount.readOnly && mount.sourceType != ExternalMountPaths.KNOWLEDGE_BASE_SOURCE
            FileBackendHandle(
                locationId = locationId,
                backend = MountedBackend(backend, mount),
                sessionIds = sessionIds,
                writable = writable,
                mount = mount,
                physicalRoot = physical,
                rootName = mount.alias.substringAfterLast('/'),
            )
        }
        LocationKey.UserSkills -> FileBackendHandle(
            locationId = locationId,
            backend = userSkillsBackend(skillsRoot),
            sessionIds = emptyList(),
            writable = false,
        )
        LocationKey.LinuxHome, LocationKey.LinuxRoot -> throw FileOpException(FileOpCode.NOT_FOUND)
        LocationKey.Sessions -> throw FileOpException(FileOpCode.READ_ONLY)
        null -> throw FileOpException(FileOpCode.NOT_FOUND)
    }

    private suspend fun room(locationId: String, sessionId: String, root: String): FileBackendHandle {
        val backend = platformTransferWorkspaceBackend(
            workspace = graph.indexedWorkspace,
            root = root,
            events = graph.wave3.pendingDocumentIndexCoordinator,
        )
        return FileBackendHandle(
            locationId = locationId,
            backend = backend,
            sessionIds = listOf(sessionId),
            writable = true,
            roomRoot = root,
            roomSession = sessionId,
            roomBackend = backend,
            physicalRoot = graph.indexedWorkspace.getByUuid(root, root)?.physicalRootPath?.let(::File),
            rootName = graph.database.sessionDao().getById(sessionId)?.title?.let(::safeTransferRootName) ?: "工作区",
        )
    }
}

private class DesktopLibraryKgActionsHost(
    private val graph: DesktopAppGraph,
) : LibraryKgActionsHost {
    override val database: InfinityDatabase get() = graph.database

    private fun loadConfig() = RagConfigPersistence(
        graph.preferences.open(RagConfigPersistence.PREFERENCES_NAME),
    ).loadFullConfig()

    private fun extractionSettings() = KgExtractionSettings.resolve(
        loadConfig(),
        graph.providerManager.summaryModelId.value,
        graph.providerManager.getMainConfiguredModelId(),
    )

    private fun createRequestClient(): KgRequestClient = KgRequestClient(
        router = graph.providerRouter,
        protocolFactory = { route ->
            val provider = route.config
            ProtocolFactory.create(
                provider.protocolType,
                provider.baseUrl,
                provider.apiKey,
                route.remoteModelId,
                provider.serviceAccountJson,
                provider.projectId,
                provider.location,
                localEngine = if (AppBuildInfo.localInferenceAvailable) graph.localInferenceEngine else null,
                useBuiltInProxy = provider.useBuiltInProxy,
                providerId = route.providerId,
            )
        },
        usageStore = PreferencesKgUsageStore(graph.preferences.open("kg_usage")),
    )

    override fun createBatchExtraction(): KgBatchExtraction {
        val config = loadConfig()
        val extraction = extractionSettings()
        val extractor = GraphExtractor(
            requestClient = createRequestClient(),
            graphStore = GraphStore(graph.database),
            modelId = extraction.modelId,
            systemPrompt = extraction.systemPrompt,
            chunkSize = config.kgWindowChars.coerceIn(2000, 128000),
            timeoutMs = config.kgExtractionTimeoutSeconds.coerceIn(5, 300) * 1000L,
            checkpointRoot = graph.platformPaths.cacheDir.resolve("kg_extraction_checkpoint"),
            budgetRoot = graph.platformPaths.filesDir.resolve("kg_extraction_budgets"),
            budget = KgExtractionBudget.from(config),
            concurrency = config.kgConcurrency.coerceIn(1, 8),
            gleaningPasses = config.kgGleaningPasses.coerceIn(0, 2),
            modelLimits = {
                graph.currentProviderModelsWithLocal()
                    .firstOrNull { it.id == extraction.modelId }
                    ?.let { KgModelLimits(it.maxOutputTokens, it.contextLength) }
            },
        )
        return KgBatchExtraction(
            database = graph.database,
            extractor = extractor,
            queue = graph.wave3.vectorizationQueue,
            config = config,
        )
    }

    override fun createEntityResolution(): KgEntityResolutionStore =
        KgEntityResolutionStore(graph.database, KgEntityResolutionModel(createRequestClient()))

    override fun kgModelId(): String? = extractionSettings().modelId

    override fun kgModelLabel(): String? {
        val id = kgModelId() ?: return null
        return graph.currentProviderModelsWithLocal()
            .firstOrNull { it.id == id }
            ?.name
            ?.takeIf { it.isNotBlank() }
            ?: id.substringAfter("::", id)
    }

    override fun kgRequestMaxOutputTokens(): Int =
        loadConfig().kgRequestMaxOutputTokens.coerceIn(128, 65536)
}

private class DesktopLibraryExternalFolderManager(
    private val graph: DesktopAppGraph,
    private val sshRuntime: SshRuntime,
) : IExternalFolderManager {
    private val dao = graph.database.externalMountDao()
    private val snapshots = DesktopMountSnapshots(graph.database, graph.indexedWorkspace)
    private val mutex get() = graph.wave2S2.mounts.mountMutex

    private data class ResolvedTarget(
        val mount: ExternalMount,
        val relativePath: String,
        val backend: ExternalFolderBackend,
    )

    override fun observeMounts(sessionId: String): Flow<List<ExternalMount>> =
        dao.observeVisible(sessionId).map { rows -> rows.map { it.toModel() } }

    suspend fun visible(sessionId: String): List<ExternalMount> = withContext(Dispatchers.IO) {
        dao.visible(sessionId).map { it.toModel() }
    }

    suspend fun hostIdentityFor(mount: ExternalMount): String? {
        if (!mount.isSftpRemoteSource) return null
        val spec = SftpRemoteMountSpec.decode(mount.sourceId) ?: return null
        return runCatching { sshRuntime.sftpMountHostIdentityDigest(spec.hostAlias) }.getOrNull()
    }

    override suspend fun addSaf(alias: String, sessionId: String, treeUri: String, grantFlags: Int): ExternalMount =
        throw ExternalFolderException("UNSUPPORTED", "SAF 仅在 Android 平台使用")

    override suspend fun reauthorize(mountId: String, treeUri: String, grantFlags: Int) {
        throw ExternalFolderException("UNSUPPORTED", "SAF 仅在 Android 平台使用")
    }

    override suspend fun addRealPath(alias: String, sessionId: String, source: String): ExternalMount =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                requireValidScope(sessionId)
                val cleanAlias = ExternalMountPaths.validateAlias(alias)
                val canonical = DesktopWorkspaceAccess.root(source)
                val backend = DesktopExternalFolderBackend(canonical)
                val stat = backend.stat("/")
                if (stat == null || !stat.isDirectory) {
                    throw ExternalFolderException("INVALID_PATH", "目标目录不存在或不可访问")
                }
                ensureAliasAvailable(sessionId, cleanAlias, excludeId = null)
                val entity = ExternalMountEntity(
                    id = UUID.randomUUID().toString(),
                    alias = cleanAlias,
                    sourceType = "real_path",
                    sourceId = canonical.path,
                    scopeKey = sessionId,
                    readOnly = false,
                    createdAt = System.currentTimeMillis(),
                )
                dao.insert(entity)
                entity.toModel()
            }
        }

    override suspend fun addSftpRemote(
        alias: String,
        sessionId: String,
        spec: SftpRemoteMountSpec,
        readOnly: Boolean,
    ): ExternalMount = withContext(Dispatchers.IO) {
        mutex.withLock {
            requireValidScope(sessionId)
            val cleanAlias = ExternalMountPaths.validateAlias(alias)
            val normalized = spec.copy(libraryMountId = null).normalized()
            if (graph.sshHostStore.find(normalized.hostAlias) == null) {
                throw ExternalFolderException("NOT_FOUND", "SSH 主机配置不存在：${normalized.hostAlias}")
            }
            ensureAliasAvailable(sessionId, cleanAlias, excludeId = null)
            val entity = ExternalMountEntity(
                id = UUID.randomUUID().toString(),
                alias = cleanAlias,
                sourceType = ExternalMountPaths.SFTP_REMOTE_SOURCE,
                sourceId = SftpRemoteMountSpec.encode(normalized),
                scopeKey = sessionId,
                readOnly = readOnly,
                createdAt = System.currentTimeMillis(),
            )
            dao.insert(entity)
            entity.toModel()
        }
    }

    override suspend fun setMountReadOnly(mountId: String, readOnly: Boolean): ExternalMount =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = dao.get(mountId)
                    ?: throw ExternalFolderException("NOT_FOUND", "挂载点不存在")
                if (existing.sourceType != ExternalMountPaths.SFTP_REMOTE_SOURCE) {
                    throw ExternalFolderException("UNSUPPORTED", "该来源的挂载权限由其授权管理")
                }
                val updated = existing.copy(readOnly = readOnly)
                dao.update(updated)
                updated.toModel()
            }
        }

    override suspend fun updateSftpRemote(
        mountId: String,
        alias: String,
        spec: SftpRemoteMountSpec,
        readOnly: Boolean,
    ): ExternalMount = withContext(Dispatchers.IO) {
        mutex.withLock {
            val existing = dao.get(mountId)
                ?: throw ExternalFolderException("NOT_FOUND", "挂载点不存在")
            if (existing.sourceType != ExternalMountPaths.SFTP_REMOTE_SOURCE) {
                throw ExternalFolderException("UNSUPPORTED", "仅支持编辑 SFTP 远程挂载")
            }
            val cleanAlias = ExternalMountPaths.validateAlias(alias)
            val normalized = spec.copy(libraryMountId = null).normalized()
            if (graph.sshHostStore.find(normalized.hostAlias) == null) {
                throw ExternalFolderException("NOT_FOUND", "SSH 主机配置不存在：${normalized.hostAlias}")
            }
            ensureAliasAvailable(existing.scopeKey, cleanAlias, excludeId = mountId)
            val updated = existing.copy(
                alias = cleanAlias,
                sourceId = SftpRemoteMountSpec.encode(normalized),
                readOnly = readOnly,
                unavailableReason = null,
            )
            dao.update(updated)
            updated.toModel()
        }
    }

    override suspend fun probeSftpRemote(hostAlias: String, remotePath: String): SftpRemoteProbeResult =
        withContext(Dispatchers.IO) {
            sshRuntime.sftpMountProbe("library:probe", hostAlias, remotePath)
        }

    override suspend fun browseSftpDirectories(hostAlias: String, remotePath: String): List<SftpRemoteDirEntry> =
        withContext(Dispatchers.IO) {
            sshRuntime.browseSftpMountDirectories("library:browse", hostAlias, remotePath)
        }

    override suspend fun remove(mountId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            dao.delete(mountId)
        }
    }

    override suspend fun refresh(sessionId: String) {
        withContext(Dispatchers.IO) {
            dao.visible(sessionId)
        }
    }

    override suspend fun list(sessionId: String, virtualPath: String): List<ExternalFolderEntry> =
        withContext(Dispatchers.IO) {
            val normalized = ExternalFolderPaths.normalize(virtualPath)
            if (normalized == "/mnt") {
                return@withContext visible(sessionId).map {
                    ExternalFolderEntry("/mnt/${it.alias}", it.alias, true, 0L, it.createdAt)
                }
            }
            val target = resolveTarget(sessionId, normalized, writing = false)
            target.backend.list(target.relativePath).map { entry ->
                entry.copy(path = ExternalMountPaths.virtualPath(target.mount, entry.path))
            }
        }

    override suspend fun read(sessionId: String, virtualPath: String, maxBytes: Long): ByteArray =
        withContext(Dispatchers.IO) {
            val target = resolveTarget(sessionId, virtualPath, writing = false)
            target.backend.read(target.relativePath, maxBytes)
        }

    override suspend fun importSnapshot(sessionId: String, workspaceRootUuid: String, virtualPath: String): String =
        withContext(Dispatchers.IO) {
            val target = resolveTarget(sessionId, virtualPath, writing = false)
            snapshots.create(target.mount, target.relativePath, target.backend, workspaceRootUuid, 16L * 1024 * 1024)
        }

    override suspend fun snapshotChanged(sessionId: String, virtualPath: String): Boolean =
        withContext(Dispatchers.IO) {
            val target = resolveTarget(sessionId, virtualPath, writing = false)
            snapshots.changed(target.mount, target.relativePath, target.backend)
        }

    fun backend(sessionId: String, mountIds: Map<String, String> = emptyMap()): ExternalFolderBackend =
        object : ExternalFolderBackend {
            private suspend fun <T> bound(block: suspend () -> T): T =
                withContext(ExternalMountOperationBindings(mountIds)) { block() }

            override suspend fun stat(path: String): ExternalFolderEntry? = bound {
                val target = resolveTarget(sessionId, path, writing = false)
                target.backend.stat(target.relativePath)?.copy(path = path)
            }

            override suspend fun list(path: String): List<ExternalFolderEntry> = bound {
                this@DesktopLibraryExternalFolderManager.list(sessionId, path)
            }

            override suspend fun read(path: String, maxBytes: Long): ByteArray = bound {
                this@DesktopLibraryExternalFolderManager.read(sessionId, path, maxBytes)
            }

            override suspend fun <T> readStream(
                path: String,
                maxBytes: Long,
                consume: suspend (InputStream) -> T,
            ): T = bound {
                val target = resolveTarget(sessionId, path, writing = false)
                target.backend.readStream(target.relativePath, maxBytes, consume)
            }

            override suspend fun availableBytes(path: String): Long? = bound {
                val target = resolveTarget(sessionId, path, writing = false)
                target.backend.availableBytes(target.relativePath)
            }

            override suspend fun write(
                path: String,
                content: ByteArray,
                expectedSha256: String?,
                createOnly: Boolean,
            ): ExternalFolderEntry = bound {
                val target = resolveTarget(sessionId, path, writing = true)
                target.backend.write(target.relativePath, content, expectedSha256, createOnly).copy(path = path)
            }

            override suspend fun writeStream(
                path: String,
                expectedSize: Long,
                createOnly: Boolean,
                produce: suspend (OutputStream) -> Unit,
            ): ExternalFolderEntry = bound {
                val target = resolveTarget(sessionId, path, writing = true)
                target.backend.writeStream(target.relativePath, expectedSize, createOnly, produce).copy(path = path)
            }

            override suspend fun createDirectory(path: String): ExternalFolderEntry = bound {
                val target = resolveTarget(sessionId, path, writing = true)
                target.backend.createDirectory(target.relativePath).copy(path = path)
            }

            override suspend fun delete(path: String, expectedSha256: String?) = bound {
                val target = resolveTarget(sessionId, path, writing = true)
                target.backend.delete(target.relativePath, expectedSha256)
            }

            override suspend fun deleteForTransfer(
                path: String,
                expected: ExternalFolderEntry,
                expectedSha256: String?,
            ) = bound {
                val target = resolveTarget(sessionId, path, writing = true)
                target.backend.deleteForTransfer(
                    target.relativePath,
                    expected.copy(path = target.relativePath),
                    expectedSha256,
                )
            }

            override suspend fun copy(sourcePath: String, targetPath: String) = bound {
                val source = resolveTarget(sessionId, sourcePath, writing = false)
                val dest = resolveTarget(sessionId, targetPath, writing = true)
                if (source.mount.id != dest.mount.id) {
                    throw ExternalFolderException("CONFLICT", "复制目标必须属于同一挂载")
                }
                source.backend.copy(source.relativePath, dest.relativePath)
            }

            override suspend fun move(sourcePath: String, targetPath: String) = bound {
                val source = resolveTarget(sessionId, sourcePath, writing = true)
                val dest = resolveTarget(sessionId, targetPath, writing = true)
                if (source.mount.id != dest.mount.id) {
                    throw ExternalFolderException("CONFLICT", "移动目标必须属于同一挂载")
                }
                source.backend.move(source.relativePath, dest.relativePath)
            }

            override suspend fun validateTree(path: String) = bound {
                val target = resolveTarget(sessionId, path, writing = false)
                target.backend.validateTree(target.relativePath)
            }
        }

    private suspend fun requireValidScope(sessionId: String) {
        if (ExternalMountPaths.isLibraryScope(sessionId)) return
        if (graph.database.sessionDao().getById(sessionId) == null) {
            throw ExternalFolderException("NOT_FOUND", "会话不存在")
        }
    }

    private suspend fun ensureAliasAvailable(scopeKey: String, alias: String, excludeId: String?) {
        val conflict = dao.visible(scopeKey).any { it.alias == alias && it.id != excludeId }
        if (conflict) {
            throw ExternalFolderException("ALIAS_CONFLICT", "挂载名称已存在：$alias")
        }
    }

    private suspend fun resolveTarget(sessionId: String, raw: String, writing: Boolean): ResolvedTarget {
        val normalized = ExternalFolderPaths.normalize(raw)
        val parsed = ExternalMountPaths.parse(normalized)
            ?: throw ExternalFolderException("INVALID_PATH", "缺少挂载别名路径")
        val mount = visible(sessionId).singleOrNull { it.alias == parsed.first }
            ?: throw ExternalFolderException("NOT_FOUND", "未找到指定挂载")
        if (mount.unavailableReason != null) {
            throw ExternalFolderException("UNAVAILABLE", mount.unavailableReason)
        }
        val pinned = currentCoroutineContext()[ExternalMountOperationBindings]?.mountIds
        if (!pinned.isNullOrEmpty() && pinned[mount.alias] != mount.id) {
            throw ExternalFolderException("CONFLICT", "挂载身份已变更")
        }
        if (writing && mount.readOnly) {
            throw ExternalFolderException("READ_ONLY", "当前挂载为只读")
        }
        val backend = when (mount.sourceType) {
            ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE ->
                graph.wave2S2.mounts.knowledgeBackend(sessionId, mount, parsed.second, writing)
            "real_path" -> DesktopExternalFolderBackend(DesktopWorkspaceAccess.root(mount.sourceId))
            ExternalMountPaths.WORKSPACE_SOURCE -> {
                val resolved = graph.sessionWorkspaceResolver.resolveWorkspace(mount.sourceId) as? SessionWorkspace.Directory
                    ?: throw ExternalFolderException("UNAVAILABLE", "目标工作区不可用")
                graph.sessionWorkspaceResolver.backend(resolved)
            }
            ExternalMountPaths.SFTP_REMOTE_SOURCE -> {
                val spec = SftpRemoteMountSpec.decode(mount.sourceId)
                    ?: throw ExternalFolderException("INVALID_MOUNT_SPEC", "远程挂载配置无效")
                val owner = if (ExternalMountPaths.isLibraryScope(sessionId)) "library:files" else "agent:$sessionId"
                SftpExternalFolderBackend(
                    mount = mount,
                    spec = spec,
                    stagingDirectory = graph.paths.cachesDir.resolve("sftp-staging"),
                ) {
                    val host = sshRuntime.hostSnapshot(spec.hostAlias)
                    SftpRuntimeMountTransport(sshRuntime, owner, spec.hostAlias, host)
                }
            }
            else -> throw ExternalFolderException("UNSUPPORTED", "当前桌面端暂不支持此挂载来源：${mount.sourceType}")
        }
        return ResolvedTarget(mount, parsed.second, backend)
    }

    private fun ExternalMountEntity.toModel(): ExternalMount = ExternalMount(
        id = id,
        alias = alias,
        sourceType = sourceType,
        sourceId = sourceId,
        sessionId = scopeKey,
        createdAt = createdAt,
        unavailableReason = unavailableReason,
        readOnly = readOnly,
    )
}

/**
 * macOS / Desktop SFTP 断点续传传输控制器：
 * 使用 [RemoteTransferJournal] 持久化检查点，支持上传、下载与远程预览缓存三类任务，
 * 并在校验 SHA-256 后原子发布。
 */
private class DesktopLibraryTransferController(
    private val graph: DesktopAppGraph,
    private val sshRuntime: SshRuntime,
    private val previewCache: RemotePreviewCache,
) : RemoteTransferController, AutoCloseable {
    private val journal: RemoteTransferJournal = RemoteTransferJournal(graph.platformPaths.noBackupFilesDir).also {
        Files.createDirectories(it.directory.toPath())
    }
    private val closed = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val records = runCatching { journal.load() }
        .getOrDefault(emptyList())
        .associateByTo(linkedMapOf()) { it.task.id }
    private val taskStates = ConcurrentHashMap<String, RemoteTransferState>().apply {
        records.forEach { (id, rec) -> put(id, rec.task.state) }
    }
    private val jobs = mutableMapOf<String, Job>()
    private val mutableTasks = MutableStateFlow<List<RemoteTransferTask>>(emptyList())
    override val tasks: StateFlow<List<RemoteTransferTask>> = mutableTasks.asStateFlow()
    override val traffic = TransferTraffic()
    private val mutableSummary = MutableStateFlow(RemoteTransferSummary(0, 0, 0, 0, 0))
    override val summary: StateFlow<RemoteTransferSummary> = mutableSummary.asStateFlow()

    init {
        publishSnapshot()
        scope.launch { lock.withLock { scheduleLocked() } }
    }

    override suspend fun enqueueUpload(request: RemoteTransferRequest): RemoteTransferTask =
        enqueue(RemoteTransferDirection.UPLOAD, request)

    override suspend fun enqueueDownload(request: RemoteTransferRequest): RemoteTransferTask =
        enqueue(RemoteTransferDirection.DOWNLOAD, request)

    override suspend fun enqueuePreviewCache(request: RemoteTransferRequest): RemoteTransferTask =
        enqueue(RemoteTransferDirection.PREVIEW_CACHE, request)

    override suspend fun pause(taskId: String) = mutateTasks(setOf(taskId)) { record ->
        when (record.task.state) {
            RemoteTransferState.QUEUED -> record.withState(RemoteTransferState.PAUSED)
            RemoteTransferState.PREFLIGHT,
            RemoteTransferState.TRANSFERRING,
            RemoteTransferState.VERIFYING -> record.withState(RemoteTransferState.PAUSING)
            else -> record
        }
    }

    override suspend fun pauseAll() = mutateTasks(null) { record ->
        when (record.task.state) {
            RemoteTransferState.QUEUED -> record.withState(RemoteTransferState.PAUSED)
            RemoteTransferState.PREFLIGHT,
            RemoteTransferState.TRANSFERRING,
            RemoteTransferState.VERIFYING -> record.withState(RemoteTransferState.PAUSING)
            else -> record
        }
    }

    override suspend fun resume(taskId: String) = mutateTasks(setOf(taskId), ::resumeRecord)

    override suspend fun resumeAll() = mutateTasks(null, ::resumeRecord)

    override suspend fun cancel(taskId: String) = mutateTasks(setOf(taskId)) { record ->
        when (record.task.state) {
            RemoteTransferState.QUEUED,
            RemoteTransferState.PAUSED,
            RemoteTransferState.FAILED -> record.copy(
                task = record.task.copy(
                    state = RemoteTransferState.CANCELLED,
                    canResume = false,
                    bytesPerSecond = 0,
                    etaSeconds = null,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            RemoteTransferState.PREFLIGHT,
            RemoteTransferState.TRANSFERRING,
            RemoteTransferState.VERIFYING,
            RemoteTransferState.PAUSING -> record.withState(RemoteTransferState.CANCELLING)
            else -> record
        }
    }

    override suspend fun retry(taskId: String) = mutateTasks(setOf(taskId)) { record ->
        if (record.task.state == RemoteTransferState.FAILED || record.task.state == RemoteTransferState.CANCELLED) {
            record.copy(
                task = record.task.copy(
                    state = RemoteTransferState.QUEUED,
                    canResume = true,
                    errorCode = null,
                    errorMessage = null,
                    bytesPerSecond = 0,
                    etaSeconds = null,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } else {
            record
        }
    }

    override suspend fun remove(taskId: String, expected: RemoteTransferTask?) = withContext(Dispatchers.IO) {
        lock.withLock {
            val existing = records[taskId] ?: return@withLock
            if (expected != null && existing.task != expected) return@withLock
            if (existing.task.state in TERMINAL_STATES) {
                records.remove(taskId)
                cleanupLocalPartFile(taskId)
                persistLocked()
            }
        }
    }

    override suspend fun clearFinished(selection: List<RemoteTransferTask>?) = withContext(Dispatchers.IO) {
        val accepted = selection?.associateBy { it.id }
        lock.withLock {
            val iterator = records.entries.iterator()
            var changed = false
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (accepted != null && accepted[entry.key] != entry.value.task) continue
                if (entry.value.task.state == RemoteTransferState.SUCCEEDED ||
                    entry.value.task.state == RemoteTransferState.CANCELLED
                ) {
                    cleanupLocalPartFile(entry.key)
                    iterator.remove()
                    changed = true
                }
            }
            if (changed) persistLocked()
        }
    }

    override suspend fun awaitTask(taskId: String, waitMs: Long): RemoteTransferTask? {
        val done = withTimeoutOrNull(waitMs.coerceAtLeast(0L)) {
            tasks.first { list ->
                val found = list.firstOrNull { it.id == taskId }
                found == null || found.state in TERMINAL_STATES
            }.firstOrNull { it.id == taskId }
        }
        return done ?: tasks.value.firstOrNull { it.id == taskId }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        scope.cancel()
    }

    private suspend fun enqueue(
        direction: RemoteTransferDirection,
        request: RemoteTransferRequest,
    ): RemoteTransferTask = withContext(Dispatchers.IO) {
        val remote = SftpRemoteMountSpec(request.hostAlias, request.remoteFullPath).normalized().rootPath
        val name = remote.substringAfterLast('/')
        ExternalFolderPaths.validateName(name)
        if (name.startsWith(".infinity-part-")) throw SshFailure("INVALID_REMOTE_PATH")
        if (direction == RemoteTransferDirection.UPLOAD && request.overwritePolicy == RemoteOverwritePolicy.ALLOW_OVERWRITE) {
            throw SshFailure("UNSUPPORTED_OVERWRITE")
        }
        val local = if (direction == RemoteTransferDirection.PREVIEW_CACHE) {
            null
        } else {
            validateLocalPath(request.localPath)
        }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val task = RemoteTransferTask(
            id = id,
            direction = direction,
            state = RemoteTransferState.QUEUED,
            mountId = request.mountId,
            hostAlias = request.hostAlias,
            fileName = name,
            sourceLabel = request.sourceLabel,
            targetLabel = request.targetLabel,
            mountVirtualPath = request.mountVirtualPath,
            remoteFullPath = remote,
            localTargetPath = if (direction == RemoteTransferDirection.DOWNLOAD) local else null,
            bytesTotal = request.authorization?.bytesTotal ?: 0L,
            bytesTransferred = 0L,
            bytesPerSecond = 0L,
            etaSeconds = null,
            overwritePolicy = request.overwritePolicy,
            canResume = true,
            receipt = null,
            errorCode = null,
            errorMessage = null,
            sessionId = request.sessionId,
            createdAt = now,
            updatedAt = now,
        )
        lock.withLock {
            records[id] = RemoteTransferJournal.Record(
                task = task,
                localSourcePath = if (direction == RemoteTransferDirection.UPLOAD) local else null,
                hostIdentity = request.authorization?.hostIdentity,
                mountRoot = request.authorization?.mountRoot,
                hostId = request.authorization?.hostId,
                mountSource = request.authorization?.mountSource,
                workspace = request.authorization?.workspace,
                remoteSourceRevision = request.authorization?.remoteSourceRevision,
                resourceTarget = request.resourceTarget,
            )
            persistLocked()
            scheduleLocked()
        }
        task
    }

    private suspend fun mutateTasks(
        ids: Set<String>?,
        transform: (RemoteTransferJournal.Record) -> RemoteTransferJournal.Record,
    ) = withContext(Dispatchers.IO) {
        lock.withLock {
            var changed = false
            for ((id, current) in records.toList()) {
                if (ids != null && id !in ids) continue
                val next = transform(current)
                if (next != current) {
                    records[id] = next
                    changed = true
                }
            }
            if (changed) {
                persistLocked()
                scheduleLocked()
            }
        }
    }

    private fun resumeRecord(record: RemoteTransferJournal.Record): RemoteTransferJournal.Record =
        if (record.task.state == RemoteTransferState.PAUSED && record.task.canResume) {
            record.copy(
                task = record.task.copy(
                    state = RemoteTransferState.QUEUED,
                    errorCode = null,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } else {
            record
        }

    private fun scheduleLocked() {
        if (closed.get()) return
        val running = jobs.values.count { it.isActive }
        var available = MAX_CONCURRENT - running
        if (available <= 0) return
        val queued = records.values
            .filter { it.task.state == RemoteTransferState.QUEUED && jobs[it.task.id]?.isActive != true }
            .sortedBy { it.task.createdAt }
        for (record in queued) {
            if (available <= 0) break
            val id = record.task.id
            jobs[id] = scope.launch { executeTask(id) }
            available--
        }
    }

    private suspend fun executeTask(taskId: String) {
        try {
            val initial = lock.withLock {
                val current = records[taskId] ?: return
                if (current.task.state != RemoteTransferState.QUEUED) return
                val next = current.withState(RemoteTransferState.PREFLIGHT)
                records[taskId] = next
                persistLocked()
                next
            }
            when (initial.task.direction) {
                RemoteTransferDirection.UPLOAD -> runUpload(initial)
                RemoteTransferDirection.DOWNLOAD -> runDownload(initial)
                RemoteTransferDirection.PREVIEW_CACHE -> runPreviewCache(initial)
            }
        } catch (cancelled: CancellationException) {
            val userCancelled = !closed.get() && (
                taskStates[taskId] == RemoteTransferState.CANCELLING ||
                    taskStates[taskId] == RemoteTransferState.CANCELLED
                )
            if (userCancelled) {
                handleCancelled(taskId)
            } else {
                // 宿主关闭或协程外部取消时保留检查点并转为可续传暂停态，避免误删断点临时文件。
                withContext(NonCancellable) {
                    val transferred = lock.withLock { records[taskId]?.task?.bytesTransferred ?: 0L }
                    markPaused(taskId, transferred)
                }
                throw cancelled
            }
        } catch (error: Exception) {
            InfinityLogger.logError("[Library] Desktop 远程传输失败", error)
            val code = (error as? SshFailure)?.code ?: (error as? ExternalFolderException)?.code ?: "TRANSFER_FAILED"
            updateRecord(taskId) { current ->
                current.copy(
                    task = current.task.copy(
                        state = RemoteTransferState.FAILED,
                        bytesPerSecond = 0L,
                        etaSeconds = null,
                        errorCode = code,
                        errorMessage = error.message ?: code,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    jobs.remove(taskId)
                    scheduleLocked()
                }
            }
        }
    }

    private suspend fun runUpload(record: RemoteTransferJournal.Record) {
        val task = record.task
        val sourcePath = record.localSourcePath ?: throw SshFailure("INVALID_LOCAL_PATH")
        val sourceFile = File(sourcePath)
        if (!Files.isRegularFile(sourceFile.toPath(), NOFOLLOW_LINKS)) {
            throw SshFailure("LOCAL_FILE_MISSING")
        }
        val totalBytes = sourceFile.length()
        val sha256 = Sha256Utils.hashFile(sourceFile)
        val (transport, hostIdentity, readOnly) = resolveEndpoint(task)
        if (readOnly) throw SshFailure("READ_ONLY")

        val existing = transport.stat(task.remoteFullPath)
        if (existing != null) {
            if (!existing.isRegular || existing.isSymlink) throw SshFailure("TARGET_CONFLICT")
            val remoteCheck = transport.sha256(task.remoteFullPath)
            if (remoteCheck.sha256.equals(sha256, ignoreCase = true)) {
                if (!enterPhase(task.id) { it.withState(RemoteTransferState.COMMITTING) }) return
                markSucceeded(
                    taskId = task.id,
                    totalBytes = totalBytes,
                    receipt = RemoteTransferReceipt(
                        mountPath = task.mountVirtualPath,
                        remotePath = task.remoteFullPath,
                        sizeBytes = totalBytes,
                        sha256 = sha256,
                        verificationMethod = remoteCheck.verificationMethod,
                        transferId = task.id,
                        deduplicated = true,
                    ),
                )
                return
            }
            throw SshFailure("TARGET_CONFLICT")
        }

        val partPath = sftpPartPath(task.remoteFullPath, task.id)
        val existingPart = transport.stat(partPath)
        val resumeOffset = if (existingPart != null && existingPart.isRegular && existingPart.size in 0L..totalBytes) {
            existingPart.size
        } else {
            if (existingPart != null) runCatching { transport.removeFile(partPath) }
            transport.createTemporary(partPath)
            0L
        }

        if (!enterPhase(task.id) { current ->
            current.copy(
                ownsTemporary = true,
                hostIdentity = hostIdentity,
                task = current.task.copy(
                    state = RemoteTransferState.TRANSFERRING,
                    bytesTotal = totalBytes,
                    bytesTransferred = resumeOffset,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }) return

        val tracker = SpeedTracker(resumeOffset, totalBytes)
        val count = traffic.track(task.direction, resumeOffset)
        val result = transport.sftpResumableUploadChunked(
            temporary = partPath,
            source = sourceFile,
            size = totalBytes,
            offset = resumeOffset,
            directive = { directiveFor(task.id) },
            checkpoint = { confirmed ->
                count(confirmed)
                val (bps, eta) = tracker.sample(confirmed)
                updateRecord(task.id) { current ->
                    current.copy(
                        task = current.task.copy(
                            bytesTotal = totalBytes,
                            bytesTransferred = confirmed,
                            bytesPerSecond = bps,
                            etaSeconds = eta,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
            },
        )
        if (result.paused) {
            markPaused(task.id, result.confirmedBytes)
            return
        }

        if (!enterPhase(task.id) { it.withState(RemoteTransferState.VERIFYING) }) return
        if (!enterPhase(task.id) { it.withState(RemoteTransferState.COMMITTING) }) return
        val publishReceipt = transport.publish(partPath, task.remoteFullPath, sha256)
        markSucceeded(
            taskId = task.id,
            totalBytes = totalBytes,
            receipt = RemoteTransferReceipt(
                mountPath = task.mountVirtualPath,
                remotePath = task.remoteFullPath,
                sizeBytes = totalBytes,
                sha256 = publishReceipt.checksum.sha256,
                verificationMethod = publishReceipt.checksum.verificationMethod,
                transferId = task.id,
                deduplicated = publishReceipt.alreadyExistedSameHash,
            ),
        )
    }

    private suspend fun runDownload(record: RemoteTransferJournal.Record) {
        val task = record.task
        val targetPath = task.localTargetPath ?: throw SshFailure("INVALID_LOCAL_PATH")
        val targetFile = File(targetPath)
        val (transport, hostIdentity, _) = resolveEndpoint(task)
        val remoteStat = transport.stat(task.remoteFullPath) ?: throw SshFailure("NOT_FOUND")
        if (!remoteStat.isRegular || remoteStat.isSymlink) throw SshFailure("UNSUPPORTED_FILE_TYPE")
        val totalBytes = remoteStat.size
        val partFile = localPartFile(task.id)
        val resumeOffset = if (partFile.isFile && partFile.length() in 0L..totalBytes) {
            partFile.length()
        } else {
            partFile.delete()
            0L
        }

        if (!enterPhase(task.id) { current ->
            current.copy(
                hostIdentity = hostIdentity,
                task = current.task.copy(
                    state = RemoteTransferState.TRANSFERRING,
                    bytesTotal = totalBytes,
                    bytesTransferred = resumeOffset,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }) return

        val tracker = SpeedTracker(resumeOffset, totalBytes)
        val count = traffic.track(task.direction, resumeOffset)
        val result = transport.sftpResumableDownloadChunked(
            source = task.remoteFullPath,
            temporary = partFile,
            size = totalBytes,
            offset = resumeOffset,
            directive = { directiveFor(task.id) },
            checkpoint = { confirmed ->
                count(confirmed)
                val (bps, eta) = tracker.sample(confirmed)
                updateRecord(task.id) { current ->
                    current.copy(
                        task = current.task.copy(
                            bytesTotal = totalBytes,
                            bytesTransferred = confirmed,
                            bytesPerSecond = bps,
                            etaSeconds = eta,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
            },
        )
        if (result.paused) {
            markPaused(task.id, result.confirmedBytes)
            return
        }

        if (!enterPhase(task.id) { it.withState(RemoteTransferState.VERIFYING) }) return
        val localSha = Sha256Utils.hashFile(partFile)
        val verificationMethod = runCatching {
            val remoteCheck = transport.sha256(task.remoteFullPath)
            if (!remoteCheck.sha256.equals(localSha, ignoreCase = true)) {
                throw SshFailure("CHECKSUM_MISMATCH")
            }
            remoteCheck.verificationMethod
        }.getOrElse { failure ->
            if (failure is SshFailure && failure.code == "CHECKSUM_MISMATCH") throw failure
            "local_sha256"
        }

        if (!enterPhase(task.id) { it.withState(RemoteTransferState.COMMITTING) }) return
        if (targetFile.exists() && task.overwritePolicy == RemoteOverwritePolicy.REFUSE_DIFFERING) {
            val existingSha = Sha256Utils.hashFile(targetFile)
            if (!existingSha.equals(localSha, ignoreCase = true)) {
                throw SshFailure("TARGET_CONFLICT")
            }
            partFile.delete()
        } else {
            targetFile.parentFile?.let { Files.createDirectories(it.toPath()) }
            try {
                Files.move(partFile.toPath(), targetFile.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: IOException) {
                Files.move(partFile.toPath(), targetFile.toPath(), REPLACE_EXISTING)
            }
        }

        markSucceeded(
            taskId = task.id,
            totalBytes = totalBytes,
            receipt = RemoteTransferReceipt(
                mountPath = task.mountVirtualPath,
                remotePath = task.remoteFullPath,
                sizeBytes = totalBytes,
                sha256 = localSha,
                verificationMethod = verificationMethod,
                transferId = task.id,
            ),
        )
    }

    private suspend fun runPreviewCache(record: RemoteTransferJournal.Record) {
        val task = record.task
        val (transport, hostIdentity, _) = resolveEndpoint(task)
        val remoteStat = transport.stat(task.remoteFullPath) ?: throw SshFailure("NOT_FOUND")
        if (!remoteStat.isRegular || remoteStat.isSymlink) throw SshFailure("UNSUPPORTED_FILE_TYPE")
        val totalBytes = remoteStat.size
        val epoch = previewCache.generationToken()
        val partFile = localPartFile(task.id)
        val resumeOffset = if (partFile.isFile && partFile.length() in 0L..totalBytes) {
            partFile.length()
        } else {
            partFile.delete()
            0L
        }

        if (!enterPhase(task.id) { current ->
            current.copy(
                hostIdentity = hostIdentity,
                task = current.task.copy(
                    state = RemoteTransferState.TRANSFERRING,
                    bytesTotal = totalBytes,
                    bytesTransferred = resumeOffset,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }) return

        val tracker = SpeedTracker(resumeOffset, totalBytes)
        val count = traffic.track(task.direction, resumeOffset)
        val result = transport.sftpResumableDownloadChunked(
            source = task.remoteFullPath,
            temporary = partFile,
            size = totalBytes,
            offset = resumeOffset,
            directive = { directiveFor(task.id) },
            checkpoint = { confirmed ->
                count(confirmed)
                val (bps, eta) = tracker.sample(confirmed)
                updateRecord(task.id) { current ->
                    current.copy(
                        task = current.task.copy(
                            bytesTotal = totalBytes,
                            bytesTransferred = confirmed,
                            bytesPerSecond = bps,
                            etaSeconds = eta,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
            },
        )
        if (result.paused) {
            markPaused(task.id, result.confirmedBytes)
            return
        }

        if (!enterPhase(task.id) { it.withState(RemoteTransferState.VERIFYING) }) return
        val localSha = Sha256Utils.hashFile(partFile)
        val key = RemotePreviewKey(
            hostIdentityDigest = hostIdentity,
            canonicalRemotePath = task.remoteFullPath,
            sizeBytes = totalBytes,
            modifiedAtMillis = remoteStat.modifiedAtMillis,
        )
        if (!enterPhase(task.id) { it.withState(RemoteTransferState.COMMITTING) }) return
        val deduplicated = previewCache.publishVerified(key, partFile, localSha, epoch)
            ?: throw SshFailure("PREVIEW_CACHE_REJECTED")
        partFile.delete()
        markSucceeded(
            taskId = task.id,
            totalBytes = totalBytes,
            receipt = RemoteTransferReceipt(
                mountPath = task.mountVirtualPath,
                remotePath = task.remoteFullPath,
                sizeBytes = totalBytes,
                sha256 = localSha,
                verificationMethod = "local_sha256",
                transferId = task.id,
                deduplicated = deduplicated,
            ),
        )
    }

    private suspend fun resolveEndpoint(task: RemoteTransferTask): Triple<SftpMountTransport, String, Boolean> {
        val mount = graph.database.externalMountDao().get(task.mountId)
            ?: throw SshFailure("MOUNT_NOT_FOUND")
        if (mount.sourceType != ExternalMountPaths.SFTP_REMOTE_SOURCE) throw SshFailure("INVALID_MOUNT_SPEC")
        val spec = SftpRemoteMountSpec.decode(mount.sourceId) ?: throw SshFailure("INVALID_MOUNT_SPEC")
        val host = sshRuntime.hostSnapshot(spec.hostAlias)
        val digest = sshRuntime.sftpMountHostIdentityDigest(spec.hostAlias)
        val owner = task.sessionId?.let { "transfer:$it" } ?: "library:transfer"
        val transport = SftpRuntimeMountTransport(sshRuntime, owner, spec.hostAlias, host)
        return Triple(transport, digest, mount.readOnly)
    }

    private fun directiveFor(taskId: String): SftpChunkDirective = when (taskStates[taskId]) {
        RemoteTransferState.PAUSING, RemoteTransferState.PAUSED -> SftpChunkDirective.PAUSE
        RemoteTransferState.CANCELLING, RemoteTransferState.CANCELLED -> SftpChunkDirective.CANCEL
        else -> SftpChunkDirective.CONTINUE
    }

    private suspend fun markPaused(taskId: String, transferred: Long) {
        updateRecord(taskId) { current ->
            current.copy(
                task = current.task.copy(
                    state = RemoteTransferState.PAUSED,
                    canResume = true,
                    bytesTransferred = transferred,
                    bytesPerSecond = 0L,
                    etaSeconds = null,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun markSucceeded(
        taskId: String,
        totalBytes: Long,
        receipt: RemoteTransferReceipt,
    ) {
        updateRecord(taskId) { current ->
            current.copy(
                ownsTemporary = false,
                verifiedSha256 = receipt.sha256,
                verificationMethod = receipt.verificationMethod,
                task = current.task.copy(
                    state = RemoteTransferState.SUCCEEDED,
                    bytesTotal = totalBytes,
                    bytesTransferred = totalBytes,
                    bytesPerSecond = 0L,
                    etaSeconds = 0L,
                    canResume = false,
                    receipt = receipt,
                    errorCode = null,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun handleCancelled(taskId: String) {
        withContext(NonCancellable) {
            val current = lock.withLock { records[taskId] } ?: return@withContext
            if (current.ownsTemporary && current.task.direction == RemoteTransferDirection.UPLOAD) {
                runCatching {
                    val (transport, _, _) = resolveEndpoint(current.task)
                    transport.removeFile(sftpPartPath(current.task.remoteFullPath, current.task.id))
                }
            }
            cleanupLocalPartFile(taskId)
            updateRecord(taskId) { record ->
                record.copy(
                    ownsTemporary = false,
                    task = record.task.copy(
                        state = RemoteTransferState.CANCELLED,
                        canResume = false,
                        bytesPerSecond = 0L,
                        etaSeconds = null,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    /** 在同一把锁内读取指令与推进阶段，避免预检或校验结束时覆盖用户的暂停、取消。 */
    private suspend fun enterPhase(
        taskId: String,
        next: (RemoteTransferJournal.Record) -> RemoteTransferJournal.Record,
    ): Boolean {
        val state = lock.withLock {
            val current = records[taskId] ?: return false
            val record = transferPhaseChange(current.task.state, next(current))
            records[taskId] = record
            persistLocked()
            record.task.state
        }
        if (state == RemoteTransferState.CANCELLING) throw CancellationException("传输已取消")
        return state != RemoteTransferState.PAUSED
    }

    private suspend fun updateRecord(
        taskId: String,
        transform: (RemoteTransferJournal.Record) -> RemoteTransferJournal.Record,
    ) {
        lock.withLock {
            val current = records[taskId] ?: return
            records[taskId] = transform(current)
            persistLocked()
        }
    }

    private fun persistLocked() {
        runCatching { journal.save(records.values) }
            .onFailure { InfinityLogger.logError("[Library] 保存远程传输日志失败", it) }
        publishSnapshot()
    }

    private fun publishSnapshot() {
        taskStates.keys.retainAll(records.keys)
        for ((id, rec) in records) {
            taskStates[id] = rec.task.state
        }
        val list = records.values
            .filterNot { it.hidden }
            .map { it.task }
            .sortedByDescending { it.createdAt }
        mutableTasks.value = list
        var active = 0
        var paused = 0
        var completed = 0
        var failed = 0
        var bps = 0L
        for (item in list) {
            when (item.state) {
                RemoteTransferState.QUEUED,
                RemoteTransferState.PREFLIGHT,
                RemoteTransferState.TRANSFERRING,
                RemoteTransferState.VERIFYING,
                RemoteTransferState.COMMITTING,
                RemoteTransferState.PAUSING,
                RemoteTransferState.CANCELLING,
                RemoteTransferState.RECONCILING -> {
                    active++
                    bps += item.bytesPerSecond.coerceAtLeast(0L)
                }
                RemoteTransferState.PAUSED -> paused++
                RemoteTransferState.SUCCEEDED -> completed++
                RemoteTransferState.FAILED -> failed++
                RemoteTransferState.CANCELLED -> Unit
            }
        }
        mutableSummary.value = RemoteTransferSummary(active, paused, completed, failed, bps)
    }

    private fun localPartFile(taskId: String): File = File(journal.directory, "$taskId.part")

    private fun cleanupLocalPartFile(taskId: String) {
        runCatching { Files.deleteIfExists(localPartFile(taskId).toPath()) }
    }

    private fun validateLocalPath(raw: String?): String {
        val path = raw?.trim().orEmpty()
        if (path.isEmpty()) throw SshFailure("INVALID_LOCAL_PATH")
        return File(path).absolutePath
    }

    private fun RemoteTransferJournal.Record.withState(state: RemoteTransferState): RemoteTransferJournal.Record =
        copy(
            task = task.copy(
                state = state,
                updatedAt = System.currentTimeMillis(),
            ),
        )

    private class SpeedTracker(startBytes: Long, private val totalBytes: Long) {
        private val startedAtNanos = System.nanoTime()
        private val baseBytes = startBytes

        fun sample(currentBytes: Long): Pair<Long, Long?> {
            val elapsedSec = ((System.nanoTime() - startedAtNanos) / 1_000_000_000.0).coerceAtLeast(0.05)
            val delta = (currentBytes - baseBytes).coerceAtLeast(0L)
            val bps = (delta / elapsedSec).toLong().coerceAtLeast(0L)
            val remaining = (totalBytes - currentBytes).coerceAtLeast(0L)
            val eta = if (bps > 0L) (remaining + bps - 1L) / bps else null
            return bps to eta
        }
    }

    private companion object {
        const val MAX_CONCURRENT = 2
        val TERMINAL_STATES = setOf(
            RemoteTransferState.SUCCEEDED,
            RemoteTransferState.FAILED,
            RemoteTransferState.CANCELLED,
        )
    }
}

/** 保留本次探测到的断点与临时文件归属，速率只在分块传输时有效。 */
internal fun transferPhaseChange(
    prior: RemoteTransferState,
    next: RemoteTransferJournal.Record,
): RemoteTransferJournal.Record {
    val state = when (prior) {
        RemoteTransferState.PAUSING, RemoteTransferState.PAUSED -> RemoteTransferState.PAUSED
        RemoteTransferState.CANCELLING, RemoteTransferState.CANCELLED -> RemoteTransferState.CANCELLING
        else -> next.task.state
    }
    return next.copy(task = next.task.copy(
        state = state,
        canResume = state == RemoteTransferState.PAUSED || next.task.canResume,
        bytesPerSecond = 0L,
        etaSeconds = null,
    ))
}
