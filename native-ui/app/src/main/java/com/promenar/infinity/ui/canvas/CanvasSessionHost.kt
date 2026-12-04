package com.promenar.infinity.ui.canvas

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.promenar.infinity.R
import com.promenar.infinity.data.artifact.ArtifactCandidate
import com.promenar.infinity.data.artifact.ArtifactException
import com.promenar.infinity.data.artifact.ArtifactFileSnapshot
import com.promenar.infinity.data.artifact.ArtifactOrigin
import com.promenar.infinity.data.artifact.ArtifactSummary
import com.promenar.infinity.data.artifact.SessionArtifactRepository
import com.promenar.infinity.data.artifact.WorkspaceChangedFile
import com.promenar.infinity.data.artifact.isPathExcluded
import com.promenar.infinity.data.artifact.toArtifactSummary
import com.promenar.infinity.data.canvas.CanvasDocument
import com.promenar.infinity.data.canvas.CanvasKind
import com.promenar.infinity.data.canvas.CanvasMetadata
import com.promenar.infinity.data.canvas.CanvasStore
import com.promenar.infinity.data.canvas.CanvasWorkspaceSync
import com.promenar.infinity.data.canvas.canvasContentSha256
import com.promenar.infinity.data.workspace.WorkspaceDefaultFileDestination
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 会话产物异步字段的细粒度状态容器：每个异步变化字段持有独立的 Compose Snapshot 状态，
 * 避免通过 `staticCompositionLocalOf` 整体替换 `CanvasSessionAccess` 引发整棵会话树重组风暴。
 */
@Stable
internal class CanvasSessionState(
    canvases: List<CanvasMetadata> = emptyList(),
    loaded: Boolean = false,
    listFailed: Boolean = false,
    artifacts: List<ArtifactSummary> = canvases.map { it.toArtifactSummary() },
    candidates: List<ArtifactCandidate> = emptyList(),
    batchActionInProgress: Boolean = false,
) {
    var canvases: List<CanvasMetadata> by mutableStateOf(canvases)
    var loaded: Boolean by mutableStateOf(loaded)
    var listFailed: Boolean by mutableStateOf(listFailed)
    var artifacts: List<ArtifactSummary> by mutableStateOf(artifacts)
    var candidates: List<ArtifactCandidate> by mutableStateOf(candidates)
    var batchActionInProgress: Boolean by mutableStateOf(batchActionInProgress)
}

/**
 * 进程级会话产物内存快照，用于热态切回已访问会话时首帧直接回填画布与文件产物，
 * 消除空态闪烁与多轮异步回写跳变。
 */
internal data class CanvasSessionSnapshot(
    val canvases: List<CanvasMetadata>,
    val fileArtifacts: List<ArtifactSummary>? = null,
    val canvasesLoaded: Boolean = true,
) {
    val effectiveArtifacts: List<ArtifactSummary>
        get() = fileArtifacts ?: canvases.map { it.toArtifactSummary() }
}

/** 轻量线程安全 LRU 会话产物快照缓存（默认上限 32 个会话）。 */
internal class CanvasSessionMemoryCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val entries = object : LinkedHashMap<String, CanvasSessionSnapshot>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CanvasSessionSnapshot>?): Boolean =
            size > maxEntries
    }

    fun get(key: String): CanvasSessionSnapshot? = synchronized(lock) { entries[key] }

    fun put(key: String, snapshot: CanvasSessionSnapshot) = synchronized(lock) {
        entries[key] = snapshot
    }

    fun putCanvases(key: String, canvases: List<CanvasMetadata>) = synchronized(lock) {
        val current = entries[key]
        entries[key] = CanvasSessionSnapshot(
            canvases = canvases,
            fileArtifacts = current?.fileArtifacts,
            canvasesLoaded = true,
        )
    }

    fun putFileArtifacts(key: String, fileArtifacts: List<ArtifactSummary>?) = synchronized(lock) {
        val current = entries[key]
        if (current != null) {
            entries[key] = current.copy(fileArtifacts = fileArtifacts)
        } else if (fileArtifacts != null) {
            entries[key] = CanvasSessionSnapshot(
                canvases = emptyList(),
                fileArtifacts = fileArtifacts,
                canvasesLoaded = false,
            )
        }
    }

    fun remove(key: String) = synchronized(lock) {
        entries.remove(key)
    }

    fun clear() = synchronized(lock) {
        entries.clear()
    }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 32
        val shared = CanvasSessionMemoryCache()
    }
}

internal data class CandidateBatchOutcome(
    val succeeded: Int,
    val failed: Int,
)

/**
 * 批量收录未收录候选文件，内置同步防重入保护。
 * 正在执行批量操作、缺少仓库或候选为空时返回 false。
 */
internal fun launchClaimAllCandidates(
    scope: CoroutineScope,
    sessionId: String,
    repository: SessionArtifactRepository?,
    state: CanvasSessionState,
    onComplete: (CandidateBatchOutcome) -> Unit,
): Boolean {
    if (state.batchActionInProgress) return false
    val repo = repository ?: return false
    val pending = state.candidates
    if (pending.isEmpty()) return false
    state.batchActionInProgress = true
    val paths = pending.map { it.path }
    scope.launch {
        var succeeded = 0
        var failed = 0
        val failedPaths = HashSet<String>()
        var batchExecuted = false
        try {
            val result = repo.claimCandidates(sessionId, paths)
            batchExecuted = true
            succeeded = result.succeeded
            failed = result.failed.size
            result.failed.forEach { (path, _) -> failedPaths.add(path) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = paths.size
            failedPaths.addAll(paths)
        } finally {
            if (batchExecuted) {
                val attempted = paths.toHashSet()
                state.candidates = state.candidates.filter { it.path !in attempted || it.path in failedPaths }
            }
            state.batchActionInProgress = false
        }
        onComplete(CandidateBatchOutcome(succeeded = succeeded, failed = failed))
    }
    return true
}

/**
 * 批量忽略未收录候选文件：先乐观清空当前候选列表，交由后端单次原子落盘，失败项在结束后回补并触发复核提示。
 */
internal fun launchIgnoreAllCandidates(
    scope: CoroutineScope,
    sessionId: String,
    repository: SessionArtifactRepository?,
    state: CanvasSessionState,
    onComplete: (CandidateBatchOutcome) -> Unit,
): Boolean {
    if (state.batchActionInProgress) return false
    val repo = repository ?: return false
    val pending = state.candidates
    if (pending.isEmpty()) return false
    state.batchActionInProgress = true
    val paths = pending.map { it.path }
    val pendingPaths = paths.toHashSet()
    state.candidates = state.candidates.filterNot { it.path in pendingPaths }
    scope.launch {
        var succeeded = 0
        var failed = 0
        val failedPaths = HashSet<String>()
        try {
            val result = repo.ignoreCandidates(sessionId, paths)
            succeeded = result.succeeded
            failed = result.failed.size
            result.failed.forEach { (path, _) -> failedPaths.add(path) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = paths.size
            failedPaths.addAll(paths)
        } finally {
            if (failedPaths.isNotEmpty()) {
                val restore = pending.filter { it.path in failedPaths }
                val existingPaths = state.candidates.mapTo(HashSet()) { it.path }
                state.candidates = restore.filterNot { it.path in existingPaths } + state.candidates
            }
            state.batchActionInProgress = false
        }
        onComplete(CandidateBatchOutcome(succeeded = succeeded, failed = failed))
    }
    return true
}

@Stable
internal class CanvasSessionAccess(
    val sessionId: String,
    val store: CanvasStore,
    private val state: CanvasSessionState,
    val open: (String) -> Unit,
    /** 打开产物列表：窄窗口为整页，宽窗口为检视器页签，由宿主决定。 */
    val openList: () -> Unit,
    /** 打开指定版本；不早于当前版本时按跟随最新打开。 */
    val openVersion: (String, Int) -> Unit = { id, _ -> open(id) },
    val copySource: (String, Int) -> Unit = { _, _ -> },
    val revealInWorkspace: (String) -> Unit = {},
    /** 当前主工作区登记 ID；为空表示主工作区就是会话私有空间。 */
    val primaryWorkspaceId: String? = null,
    /** 打开任一产物：画布进全屏或原型画板，文件进文件查看。 */
    val openArtifact: (ArtifactSummary) -> Unit = { open(it.id) },
    /** 打开文件产物的指定版本，版本为空时打开最新版。 */
    val openFile: (String, Int?) -> Unit = { _, _ -> },
    val claimCandidate: (ArtifactCandidate) -> Unit = {},
    val ignoreCandidate: (ArtifactCandidate) -> Unit = {},
    val claimAllCandidates: () -> Unit = {},
    val ignoreAllCandidates: () -> Unit = {},
) {
    val canvases: List<CanvasMetadata> get() = state.canvases
    val loaded: Boolean get() = state.loaded
    val listFailed: Boolean get() = state.listFailed
    /** 画布与文件快照合并后的产物，按更新时间倒序。 */
    val artifacts: List<ArtifactSummary> get() = state.artifacts
    /** 工作区里未收录的新文件。 */
    val candidates: List<ArtifactCandidate> get() = state.candidates
    /** 是否正在执行全部收录 / 全部忽略，供按钮防重入与状态呈现使用。 */
    val batchActionInProgress: Boolean get() = state.batchActionInProgress

    /** 兼容既有按快照值直接构造的辅助重载（主要用于测试与预览）。 */
    constructor(
        sessionId: String,
        store: CanvasStore,
        canvases: List<CanvasMetadata>,
        loaded: Boolean,
        open: (String) -> Unit,
        openList: () -> Unit,
        listFailed: Boolean = false,
        openVersion: (String, Int) -> Unit = { id, _ -> open(id) },
        copySource: (String, Int) -> Unit = { _, _ -> },
        revealInWorkspace: (String) -> Unit = {},
        primaryWorkspaceId: String? = null,
        artifacts: List<ArtifactSummary> = canvases.map { it.toArtifactSummary() },
        candidates: List<ArtifactCandidate> = emptyList(),
        openArtifact: (ArtifactSummary) -> Unit = { open(it.id) },
        openFile: (String, Int?) -> Unit = { _, _ -> },
        claimCandidate: (ArtifactCandidate) -> Unit = {},
        ignoreCandidate: (ArtifactCandidate) -> Unit = {},
        batchActionInProgress: Boolean = false,
        claimAllCandidates: () -> Unit = {},
        ignoreAllCandidates: () -> Unit = {},
    ) : this(
        sessionId = sessionId,
        store = store,
        state = CanvasSessionState(
            canvases = canvases,
            loaded = loaded,
            listFailed = listFailed,
            artifacts = artifacts,
            candidates = candidates,
            batchActionInProgress = batchActionInProgress,
        ),
        open = open,
        openList = openList,
        openVersion = openVersion,
        copySource = copySource,
        revealInWorkspace = revealInWorkspace,
        primaryWorkspaceId = primaryWorkspaceId,
        openArtifact = openArtifact,
        openFile = openFile,
        claimCandidate = claimCandidate,
        ignoreCandidate = ignoreCandidate,
        claimAllCandidates = claimAllCandidates,
        ignoreAllCandidates = ignoreAllCandidates,
    )
}

/**
 * 资源管理器只浏览当前主工作区：画布镜像的绑定与当前主工作区一致时才返回可定位路径。
 * 无绑定的旧画布按主工作区处理；落在会话私有空间而主工作区是登记项目时不提供定位。
 */
internal fun canvasRevealPath(metadata: CanvasMetadata, primaryWorkspaceId: String?): String? {
    if (metadata.workspaceSync == CanvasWorkspaceSync.MISSING) return null
    val path = metadata.workspacePath ?: return null
    val relative = listOf("/home/session/", "/workspace/", "/session/", "/").firstOrNull(path::startsWith)
        ?.let(path::removePrefix) ?: path
    val binding = metadata.workspaceDestination ?: return "/$relative"
    val inPrimary = when (binding.destination) {
        WorkspaceDefaultFileDestination.PRIMARY_WORKSPACE -> primaryWorkspaceId != null && binding.workspaceId == primaryWorkspaceId
        WorkspaceDefaultFileDestination.SESSION_PRIVATE -> primaryWorkspaceId == null
    }
    return "/$relative".takeIf { inPrimary }
}

internal val LocalCanvasSession = staticCompositionLocalOf<CanvasSessionAccess?> { null }

/** 过滤掉位于排除目录前缀下、已由其它面板托管的工作区文件改动。 */
internal fun filterWorkspaceChangesByExcludedPrefixes(
    changes: List<WorkspaceChangedFile>,
    excludedPathPrefixes: Set<String>,
): List<WorkspaceChangedFile> =
    if (excludedPathPrefixes.isEmpty()) changes
    else changes.filterNot { change -> isPathExcluded(change.path, excludedPathPrefixes) }

private class FileArtifactsRef(var value: List<ArtifactSummary>?)

private fun canvasSessionCacheKey(
    sessionId: String,
    store: CanvasStore,
    artifactRepository: SessionArtifactRepository?,
): String = "$sessionId@${System.identityHashCode(store)}:${System.identityHashCode(artifactRepository)}"

/** 会话切换会销毁所有页面；仅跟随最新时订阅当前版本，历史查看保持固定。 */
@Composable
fun CanvasSessionHost(
    sessionId: String,
    store: CanvasStore,
    onInsertText: (String) -> Unit,
    onOpenList: () -> Unit,
    onRevealInWorkspace: (String) -> Unit = {},
    primaryWorkspaceId: String? = null,
    /** 为空时产物只含画布。 */
    artifactRepository: SessionArtifactRepository? = null,
    /** 本会话工具调用新增或修改的工作区文件，用于找出未收录的候选。 */
    workspaceChanges: List<WorkspaceChangedFile> = emptyList(),
    /** 由其它面板托管、不应计入未收录候选的目录前缀（例如当前绑定的制作项目根目录）。 */
    excludedPathPrefixes: Set<String> = emptySet(),
    content: @Composable () -> Unit,
) = key(sessionId, store, artifactRepository) {
    val cacheKey = remember { canvasSessionCacheKey(sessionId, store, artifactRepository) }
    val initialSnapshot = remember { CanvasSessionMemoryCache.shared.get(cacheKey) }
    val storeCachedCanvases = remember { store.cachedMetadata(sessionId) }
    val repoCachedArtifacts = remember { artifactRepository?.cachedArtifacts(sessionId) }
    val initialCanvases = storeCachedCanvases ?: initialSnapshot?.canvases.orEmpty()
    val initialLoaded = storeCachedCanvases != null || initialSnapshot?.canvasesLoaded == true
    val initialFileArtifacts = repoCachedArtifacts ?: initialSnapshot?.fileArtifacts
    val initialArtifacts = initialFileArtifacts ?: initialCanvases.map { it.toArtifactSummary() }
    val sessionState = remember {
        CanvasSessionState(
            canvases = initialCanvases,
            loaded = initialLoaded,
            listFailed = false,
            artifacts = initialArtifacts,
            candidates = emptyList(),
            batchActionInProgress = false,
        )
    }
    val fileArtifactsRef = remember { FileArtifactsRef(initialFileArtifacts) }
    val openedIdState = remember { mutableStateOf<String?>(null) }
    val selectedVersionState = remember { mutableStateOf<Int?>(null) }
    val openedFileState = remember { mutableStateOf<Pair<String, Int?>?>(null) }
    val candidateRevisionState = remember { mutableIntStateOf(0) }
    val currentInsert by rememberUpdatedState(onInsertText)
    val currentOpenList by rememberUpdatedState(onOpenList)
    val currentReveal by rememberUpdatedState(onRevealInWorkspace)
    val clipboard = LocalClipboard.current
    val currentClipboard by rememberUpdatedState(clipboard)
    val context = LocalContext.current
    val currentContext by rememberUpdatedState(context)
    val resources = androidx.compose.ui.platform.LocalResources.current
    val currentResources by rememberUpdatedState(resources)
    val scope = rememberCoroutineScope()

    LaunchedEffect(sessionId, store) {
        try {
            store.observe(sessionId).collect { nextCanvases ->
                sessionState.canvases = nextCanvases
                sessionState.loaded = true
                sessionState.listFailed = false
                if (fileArtifactsRef.value == null) {
                    sessionState.artifacts = nextCanvases.map { it.toArtifactSummary() }
                }
                CanvasSessionMemoryCache.shared.putCanvases(cacheKey, nextCanvases)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            sessionState.listFailed = true
            sessionState.loaded = true
        }
    }
    LaunchedEffect(sessionId, artifactRepository) {
        val repository = artifactRepository ?: return@LaunchedEffect
        try {
            repository.observe(sessionId).collect { nextArtifacts ->
                fileArtifactsRef.value = nextArtifacts
                sessionState.artifacts = nextArtifacts
                CanvasSessionMemoryCache.shared.putFileArtifacts(cacheKey, nextArtifacts)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 文件产物失败时退回只列画布，画布列表自身的失败另有提示。
            fileArtifactsRef.value = null
            sessionState.artifacts = sessionState.canvases.map { it.toArtifactSummary() }
            CanvasSessionMemoryCache.shared.putFileArtifacts(cacheKey, null)
        }
    }
    LaunchedEffect(sessionId, artifactRepository, workspaceChanges, excludedPathPrefixes) {
        val repository = artifactRepository ?: return@LaunchedEffect
        val filteredChanges = filterWorkspaceChangesByExcludedPrefixes(workspaceChanges, excludedPathPrefixes)
        if (filteredChanges.isEmpty()) {
            sessionState.candidates = emptyList()
            return@LaunchedEffect
        }
        combine(
            snapshotFlow { sessionState.artifacts.mapNotNull { it.sourcePath } }.distinctUntilChanged(),
            snapshotFlow { candidateRevisionState.intValue },
        ) { _, _ -> Unit }
            .collectLatest {
                sessionState.candidates = try {
                    repository.candidates(sessionId, filteredChanges, excludedPathPrefixes)
                        .filterNot { candidate -> isPathExcluded(candidate.path, excludedPathPrefixes) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
            }
    }
    val access = remember(sessionId, store, artifactRepository, primaryWorkspaceId) {
        fun reportFailure(failure: Exception) {
            val detail = (failure as? ArtifactException)?.message ?: failure.message.orEmpty()
            Toast.makeText(
                currentContext,
                currentResources.getString(R.string.artifact_action_failed, detail),
                Toast.LENGTH_SHORT,
            ).show()
        }

        fun reportBatchPartialFailure(outcome: CandidateBatchOutcome) {
            Toast.makeText(
                currentContext,
                currentResources.getString(
                    R.string.artifact_candidates_batch_partial_failed,
                    outcome.succeeded,
                    outcome.failed,
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }

        CanvasSessionAccess(
            sessionId = sessionId,
            store = store,
            state = sessionState,
            open = { id ->
                selectedVersionState.value = null
                openedIdState.value = id
            },
            openList = { currentOpenList() },
            openVersion = { id, version ->
                val current = sessionState.canvases.find { it.id == id }?.currentVersion
                selectedVersionState.value = version.takeIf { current != null && it < current }
                openedIdState.value = id
            },
            copySource = { id, version ->
                scope.launch {
                    val snapshot = try {
                        store.read(sessionId, id, version)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    snapshot?.let {
                        currentClipboard.setClipEntry(
                            ClipEntry(android.content.ClipData.newPlainText(it.metadata.title, prototypeSource(it))),
                        )
                    }
                }
            },
            revealInWorkspace = { path -> currentReveal(path) },
            primaryWorkspaceId = primaryWorkspaceId,
            openArtifact = { artifact ->
                if (artifact.origin == ArtifactOrigin.CANVAS) {
                    selectedVersionState.value = null
                    openedIdState.value = artifact.id
                } else {
                    openedFileState.value = artifact.id to null
                }
            },
            openFile = { id, version -> openedFileState.value = id to version },
            claimCandidate = { candidate ->
                if (!sessionState.batchActionInProgress) {
                    scope.launch {
                        try {
                            artifactRepository?.publishFile(
                                sessionId,
                                candidate.path,
                                origin = ArtifactOrigin.CLAIMED,
                                messageId = null,
                            )
                            candidateRevisionState.intValue++
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            reportFailure(failure)
                        }
                    }
                }
            },
            ignoreCandidate = { candidate ->
                if (!sessionState.batchActionInProgress) {
                    sessionState.candidates = sessionState.candidates - candidate
                    scope.launch {
                        try {
                            artifactRepository?.ignoreCandidate(sessionId, candidate.path)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            reportFailure(failure)
                        }
                        candidateRevisionState.intValue++
                    }
                }
            },
            claimAllCandidates = {
                launchClaimAllCandidates(scope, sessionId, artifactRepository, sessionState) { outcome ->
                    candidateRevisionState.intValue++
                    if (outcome.failed > 0) reportBatchPartialFailure(outcome)
                }
            },
            ignoreAllCandidates = {
                launchIgnoreAllCandidates(scope, sessionId, artifactRepository, sessionState) { outcome ->
                    candidateRevisionState.intValue++
                    if (outcome.failed > 0) reportBatchPartialFailure(outcome)
                }
            },
        )
    }
    val canvasOverlayOpen = openedIdState.value != null || openedFileState.value != null
    CompositionLocalProvider(
        LocalCanvasSession provides access,
        com.promenar.infinity.ui.common.motion.LocalMotionPaused provides
            (canvasOverlayOpen || com.promenar.infinity.ui.common.motion.LocalMotionPaused.current),
    ) { content() }
    openedIdState.value?.let { id ->
        CanvasFullscreenDialogHost(
            sessionId = sessionId,
            id = id,
            store = store,
            sessionState = sessionState,
            selectedVersion = selectedVersionState.value,
            onSelectVersion = { selectedVersionState.value = it },
            onClose = { openedIdState.value = null },
            onInsertText = { text ->
                if (selectedVersionState.value == null && openedIdState.value == id) currentInsert(text)
            },
        )
    }
    openedFileState.value?.let { (id, version) ->
        FileArtifactViewerHost(
            sessionId = sessionId,
            id = id,
            version = version,
            artifactRepository = artifactRepository,
            onClose = { openedFileState.value = null },
        )
    }
}

/** 全屏交互画布关闭后待延迟执行的缩略图刷新请求，避免与全屏交互 WebView 并存争抢 GPU 与显存。 */
internal data class DeferredCanvasThumbnailPrewarm(
    val sessionId: String,
    val canvasId: String,
    val version: Int,
    val isDark: Boolean,
    val html: String,
    val contentSha256: String,
)

/**
 * 全屏画布打开期间的缩略图延迟调度器：
 * - 若当前 `(sessionId, canvasId, version, isDark, sha)` 或其 16 位磁盘槽位键已命中内存缓存，则无需刷新；
 * - 若未命中（例如新建或工作区外部修改导致内容 SHA 变化），先暂存最新请求，待全屏关闭销毁交互 WebView 后再触发一次预热。
 */
internal class DeferredCanvasThumbnailPrewarmScheduler(
    private val hasCachedThumbnail: (CanvasThumbnailKey) -> Boolean,
    private val prewarm: (DeferredCanvasThumbnailPrewarm) -> Unit,
) {
    private var pending: DeferredCanvasThumbnailPrewarm? = null

    fun recordLoaded(request: DeferredCanvasThumbnailPrewarm) {
        val exactKey = CanvasThumbnailKey(
            sessionId = request.sessionId,
            canvasId = request.canvasId,
            version = request.version,
            isDark = request.isDark,
            contentSha256 = request.contentSha256,
        )
        val shortKey = exactKey.copy(contentSha256 = thumbnailShortSha16(request.contentSha256))
        pending = if (hasCachedThumbnail(exactKey) || hasCachedThumbnail(shortKey)) null else request
    }

    fun flushOnClose(): Boolean {
        val next = pending ?: return false
        pending = null
        prewarm(next)
        return true
    }

    fun hasPending(): Boolean = pending != null
}

@Composable
private fun CanvasFullscreenDialogHost(
    sessionId: String,
    id: String,
    store: CanvasStore,
    sessionState: CanvasSessionState,
    selectedVersion: Int?,
    onSelectVersion: (Int?) -> Unit,
    onClose: () -> Unit,
    onInsertText: (String) -> Unit,
) {
    val loadError = stringResource(R.string.canvas_load_error)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val thumbnailController = LocalCanvasThumbnailController.current
    val isDark = rememberRichContentPalette().isDark
    val metadata = sessionState.canvases.find { it.id == id }
    val latestRevisionKey = metadata?.currentVersion.takeIf { selectedVersion == null }
    var document by remember(id, selectedVersion, latestRevisionKey) { mutableStateOf<CanvasDocument?>(null) }
    var error by remember(id, selectedVersion, latestRevisionKey) { mutableStateOf<String?>(null) }
    val deferredThumbnailPrewarm = remember(thumbnailController) {
        DeferredCanvasThumbnailPrewarmScheduler(
            hasCachedThumbnail = { key -> thumbnailController?.peek(key) != null },
            prewarm = { req ->
                thumbnailController?.prewarm(
                    sessionId = req.sessionId,
                    canvasId = req.canvasId,
                    version = req.version,
                    isDark = req.isDark,
                    html = req.html,
                    contentSha256 = req.contentSha256,
                )
            },
        )
    }
    DisposableEffect(deferredThumbnailPrewarm) {
        onDispose {
            // 全屏交互 WebView 释放后再按需补刷缩略图，避免全屏打开瞬间拉起第 2 个离屏 WebView 导致显存翻倍。
            deferredThumbnailPrewarm.flushOnClose()
        }
    }
    LaunchedEffect(id, selectedVersion, latestRevisionKey, sessionState.loaded) {
        if (!sessionState.loaded) return@LaunchedEffect
        try {
            // 跟随最新时先导入工作区里的外部修改；查看历史版本只读私有快照。
            val loaded = if (selectedVersion == null) store.syncFromWorkspace(sessionId, id) else store.read(sessionId, id, selectedVersion)
            document = loaded
            if (loaded == null) {
                error = loadError
            } else if (thumbnailController != null) {
                val contentSha256 = withContext(Dispatchers.Default) { canvasContentSha256(loaded.html) }
                deferredThumbnailPrewarm.recordLoaded(
                    DeferredCanvasThumbnailPrewarm(
                        sessionId = sessionId,
                        canvasId = id,
                        version = loaded.version,
                        isDark = isDark,
                        html = loaded.html,
                        contentSha256 = contentSha256,
                    ),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = loadError
        }
    }
    val prototype = (metadata ?: document?.metadata)?.kind == CanvasKind.PROTOTYPE
    InfinityFullscreenDialog(onDismissRequest = onClose) {
        if (prototype) PrototypeBoardContent(
            document = document,
            metadata = metadata,
            selectedVersion = selectedVersion,
            onSelectVersion = onSelectVersion,
            onCopy = {
                document?.let { snapshot ->
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipEntry(android.content.ClipData.newPlainText(snapshot.metadata.title, prototypeSource(snapshot))),
                        )
                    }
                }
            },
            onClose = onClose,
            onInsertText = onInsertText,
            modifier = Modifier.fillMaxSize(),
            error = error,
        ) else CanvasFullscreenContent(
            document = document,
            metadata = metadata,
            selectedVersion = selectedVersion,
            onSelectVersion = onSelectVersion,
            onCopy = {
                document?.let { snapshot ->
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipEntry(android.content.ClipData.newPlainText(snapshot.metadata.title, snapshot.html)),
                        )
                    }
                }
            },
            onClose = onClose,
            onInsertText = onInsertText,
            modifier = Modifier.fillMaxSize(),
            error = error,
        )
    }
}

@Composable
private fun FileArtifactViewerHost(
    sessionId: String,
    id: String,
    version: Int?,
    artifactRepository: SessionArtifactRepository?,
    onClose: () -> Unit,
) {
    var snapshot by remember(id, version) { mutableStateOf<ArtifactFileSnapshot?>(null) }
    var failed by remember(id, version) { mutableStateOf(false) }
    LaunchedEffect(id, version, artifactRepository) {
        snapshot = try {
            artifactRepository?.readFile(sessionId, id, version)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        failed = snapshot == null
    }
    val image = snapshot?.let { fileArtifactPreview(it.summary.kind, it.summary.fileName ?: it.file.name, it.file.length()) } == FileArtifactPreview.IMAGE
    // 图片查看器自带全屏窗口；其它预览放进全屏对话框。
    if (image) FileArtifactViewer(snapshot = snapshot, error = failed, onClose = onClose)
    else InfinityFullscreenDialog(onDismissRequest = onClose) {
        FileArtifactViewer(snapshot = snapshot, error = failed, onClose = onClose)
    }
}

/** 复制原型源码：各屏按顺序拼接，屏前注明 ID 与标题。 */
internal fun prototypeSource(document: CanvasDocument): String =
    if (document.screens.isEmpty()) document.html
    else document.screens.joinToString("\n\n") { screen -> "<!-- screen: ${screen.id} · ${screen.title} -->\n${screen.html}" }  // wrap-check: allow 复制的源码注释，非界面文本
