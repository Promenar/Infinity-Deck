package com.promenar.infinity.ui.chat
import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.theme.hierarchicalTransition

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.mount_title
import com.promenar.infinity.resources.resource_explorer_error_workspace_load_failed
import com.promenar.infinity.resources.resource_explorer_title
import com.promenar.infinity.resources.resource_explorer_unavailable_help
import com.promenar.infinity.resources.shared_loading
import com.promenar.infinity.resources.workspace_unavailable_reason
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.AttachFile
import com.promenar.infinity.ui.files.FileHostAction
import com.promenar.infinity.ui.files.FileHostActionScope
import com.promenar.infinity.ui.files.selectedItems
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.storage.IExternalFolderManager
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.data.workspace.SessionPrivateWorkspacePaths
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.FileSearchHit
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.promenar.infinity.ui.chat.components.ExternalFoldersPanel
import com.promenar.infinity.ui.chat.components.ResourceExplorerViewModel
import com.promenar.infinity.ui.chat.components.ResourceExplorerWorkspaceMode
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.common.InfinitySearchTopBar
import com.promenar.infinity.ui.canvas.ResourceShelf
import com.promenar.infinity.resources.file_change_open_diff_action
import com.promenar.infinity.ui.git.GitChangeMark
import com.promenar.infinity.ui.git.GitChangeRef
import com.promenar.infinity.ui.common.inspectorTopGap
import com.promenar.infinity.ui.files.FileFolderAction
import com.promenar.infinity.ui.files.FileManagerHostSpec
import com.promenar.infinity.ui.files.FileManagerLeading
import com.promenar.infinity.ui.files.FileManagerPane
import com.promenar.infinity.ui.files.state.FileManagerScope
import com.promenar.infinity.ui.files.state.FileManagerViewModel
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography

internal class ResourceExplorerPlatformServices(
    val fileManagerServices: FileManagerServices,
    val externalFolderManager: IExternalFolderManager?,
)

@Composable
internal expect fun rememberPlatformResourceExplorerViewModel(sessionId: String): ResourceExplorerViewModel

@Composable
internal expect fun rememberPlatformResourceExplorerServices(sessionId: String): ResourceExplorerPlatformServices

/** 画布提供工作区相对路径，文件产物也可能记录执行路径。只在本会话已有的位置中匹配。 */
internal fun artifactLocation(path: String, locations: List<FileLocation>): FileRef? {
    if (path.isBlank() || "://" in path) return null
    val normalized = try {
        ExternalFolderPaths.normalize(path)
    } catch (_: ExternalFolderException) { return null }
    SessionPrivateWorkspacePaths.relative(normalized)?.let { relative ->
        val private = locations.singleOrNull { it.kind == FileLocationKind.SESSION_WORKSPACE } ?: return null
        return if (private.accessLost || relative == "/") null else FileRef(private.id, relative)
    }
    if (normalized.startsWith("/mnt/")) {
        val alias = normalized.removePrefix("/mnt/").substringBefore('/')
        val location = locations.singleOrNull {
            (it.kind == FileLocationKind.EXTERNAL_FOLDER || it.kind == FileLocationKind.SFTP_REMOTE) && it.title == alias
        } ?: return null
        val relative = normalized.removePrefix("/mnt/$alias")
        return if (location.accessLost || relative.isEmpty()) null else FileRef(location.id, relative)
    }
    val match = locations.flatMap { location ->
        listOfNotNull(location.builtinExecutionPath, location.linuxExecutionPath, location.displayPath)
            .map { it.trimEnd('/') }
            .filter { it.isNotEmpty() && normalized.startsWith("$it/") }
            .map { it to location }
    }.maxByOrNull { it.first.length }
    val location = match?.second ?: locations.firstOrNull() ?: return null
    if (location.accessLost) return null
    val relative = normalized.removePrefix(match?.first.orEmpty()).trim('/')
    return if (relative.isEmpty()) null else FileRef(location.id, "/$relative")
}

/** 仓库只属于会话当前绑定的位置，外接目录及次级私有目录不继承它的变更。 */
internal fun repositoryLocationId(
    sessionId: String,
    mode: ResourceExplorerWorkspaceMode,
    locations: List<FileLocation>,
): String? = locations.singleOrNull { location ->
    !location.accessLost && !location.isSecondarySessionPrivate &&
        (location.sessionId == null || location.sessionId == sessionId) && when (mode) {
        ResourceExplorerWorkspaceMode.Private ->
            location.kind == FileLocationKind.SESSION_WORKSPACE && (location.id == "session:$sessionId" || (location.sessionId == sessionId && location.id == "desktop-session:$sessionId"))
        is ResourceExplorerWorkspaceMode.Directory ->
            (location.kind == FileLocationKind.PROJECT || location.kind == FileLocationKind.BRANCH_WORKTREE) &&
                (location.id == "workspace:${mode.workspaceId}" ||
                    (location.id.startsWith("desktop-workspace:") && location.sessionId == sessionId &&
                        (location.workspaceId == mode.workspaceId || location.kind == FileLocationKind.BRANCH_WORKTREE)))
        else -> false
    }
}?.id

internal fun repositoryFileRef(locationId: String?, path: String): FileRef? {
    if (locationId == null || path.any { it == '\\' || it.isISOControl() } || path.split('/').any { it.isEmpty() || it == "." || it == ".." }) return null
    return FileRef(locationId, "/$path")
}

/** 会话资源管理器由统一文件组件承载。 */
@Composable
fun ResourceExplorerPage(
    onBack: (() -> Unit)?,
    onOpenGit: () -> Unit,
    gitRefreshKey: Int,
    sessionId: String,
    chatViewModel: ChatViewModel,
    initialFolderPath: String? = null,
    revealArtifact: Boolean = false,
    onOpenArtifacts: () -> Unit,
    gitChanges: Map<String, GitChangeRef>,
    gitStatus: com.promenar.infinity.data.git.GitStatus? = null,
    onOpenChange: (GitChangeRef) -> Unit,
    repositoryPath: String?,
    onFileConsumed: () -> Unit,
    viewModel: ResourceExplorerViewModel = rememberPlatformResourceExplorerViewModel(sessionId),
) {
    val platformServices = rememberPlatformResourceExplorerServices(sessionId)
    val controller: FileManagerViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        key = "resource-explorer-$sessionId",
        factory = FileManagerViewModel.factory(platformServices.fileManagerServices, FileManagerScope.Session(sessionId), null),
    )
    val fileState by controller.state.collectAsStateWithLifecycle()
    val workspaceMode by viewModel.workspaceMode.collectAsStateWithLifecycle()
    val workspaceRootUuid by viewModel.workspaceRootUuid.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    val chatState by chatViewModel.uiState.collectAsStateWithLifecycle()
    var managerOpen by rememberSaveable(sessionId) { mutableStateOf(false) }

    DisposableEffect(sessionId, viewModel) {
        viewModel.loadSession(sessionId)
        onDispose { viewModel.deactivateSession() }
    }
    val boundWorkspace = chatState.session?.takeIf { it.id == sessionId }?.let {
        Triple(it.workspaceId, it.branchPlanJson, it.worktreeDirectory)
    }
    val shownWorkspace = remember(sessionId) { arrayOfNulls<Triple<String?, String?, String?>>(1) }
    LaunchedEffect(boundWorkspace) {
        if (boundWorkspace == null) return@LaunchedEffect
        val previous = shownWorkspace[0]
        shownWorkspace[0] = boundWorkspace
        if (previous != null && previous != boundWorkspace) viewModel.onWorkspaceBindingChanged()
    }
    var lastGitRefreshKey by remember(sessionId) { mutableIntStateOf(gitRefreshKey) }
    LaunchedEffect(sessionId, gitRefreshKey) {
        if (gitRefreshKey > lastGitRefreshKey) {
            lastGitRefreshKey = gitRefreshKey
            controller.refresh()
        } else {
            lastGitRefreshKey = gitRefreshKey
        }
    }
    val notice = LocalInfinityNoticeController.current
    val unavailable = inspectorWords("原文件已移动或当前工作区不可用", "Source moved or workspace unavailable")
    val repositoryId = remember(sessionId, workspaceMode, fileState.locations) {
        repositoryLocationId(sessionId, workspaceMode, fileState.locations)
    }
    LaunchedEffect(sessionId, initialFolderPath, revealArtifact, repositoryPath, fileState.location?.id, fileState.locations, workspaceMode) {
        val path = (repositoryPath ?: initialFolderPath)?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (workspaceMode == ResourceExplorerWorkspaceMode.Resolving) return@LaunchedEffect
        if (workspaceMode is ResourceExplorerWorkspaceMode.Unavailable) {
            onFileConsumed()
            return@LaunchedEffect
        }
        val location = fileState.location ?: return@LaunchedEffect
        if (repositoryPath != null || revealArtifact) {
            val ref = if (repositoryPath != null) repositoryFileRef(repositoryId, path) else artifactLocation(path, fileState.locations)
            val item = ref?.let {
                try {
                    withContext(Dispatchers.IO) { platformServices.fileManagerServices.operations.stat(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) { null }
            }
            if (item != null && item.ref == ref && !item.isDirectory) {
                controller.reveal(FileSearchHit(item, item.ref.path.substringBeforeLast('/').ifEmpty { "/" }))
            } else notice?.show(InfinityNoticeSeverity.WARNING, unavailable, source = InfinityNoticeSource.FILES)
        } else controller.openLocation(location.id, path)
        onFileConsumed()
    }
    // 导入统一走文件组件“新建 → 从设备导入…”：写入会话空间的文档由工作区索引事件自动解析，这里不再另设导入入口。
    val externalLabel = stringResource(Res.string.mount_title)
    val externalManager = platformServices.externalFolderManager
    val actions = if (externalManager != null) {
        listOf(
            FileFolderAction("session-external-folders", Icons.Rounded.FolderOpen, externalLabel) { _, _ ->
                managerOpen = true
            },
        )
    } else {
        emptyList()
    }
    val drafts = (LocalConversationExtras.current as? TouchConversationTools)?.takeIf { it.sessionId == sessionId }
    drafts?.BindSelection { fileState.selectedItems() }
    val draftActions = if (drafts == null) emptyList() else listOf(
        FileHostAction(
            id = "chat_draft", icon = Icons.Rounded.AttachFile,
            label = inspectorWords("加入草稿", "Add to draft"),
            appliesTo = setOf(FileHostActionScope.FILE, FileHostActionScope.FOLDER, FileHostActionScope.MULTI),
            headerAction = true,
            onInvoke = { items ->
                drafts.add(items)
                controller.clearSelection()
            },
        ),
    )
    fun changeFor(item: com.promenar.infinity.domain.files.FileItem): GitChangeRef? =
        if (item.isDirectory || item.ref.locationId != repositoryId) null
        else gitChanges[item.ref.path.removePrefix("/")]
    val diffActions = if (gitChanges.isEmpty() || repositoryId == null) emptyList() else listOf(
        FileHostAction(
            id = "workspace_diff", icon = ChatPage.Git.hubIcon,
            label = stringResource(Res.string.file_change_open_diff_action),
            appliesTo = setOf(FileHostActionScope.FILE),
            prominent = true,
            visibleFor = { changeFor(it.single()) != null },
            onInvoke = { changeFor(it.single())?.let(onOpenChange) },
        ),
    )
    ResourceExplorerBody(
        workspaceMode = workspaceMode,
        isLoading = isLoading,
        hasLoadError = loadError != null,
        onRetryLoad = viewModel::retryLoadSession,
        unavailableHeader = { ResourceShelf(sessionId, onOpenArtifacts) },
        onBack = onBack,
        // 整页覆盖时避开完整系统安全区（含底部导航栏）；检视器与竖屏上滑抽屉由内层统一 56dp 页头承担 4dp 顶距。
        modifier = if (onBack == null) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val files = LocalWorkbenchFiles.current
        val linked = files?.linked?.takeIf { it.ref.locationId == repositoryId }
        androidx.compose.animation.AnimatedContent(
            targetState = linked,
            transitionSpec = { hierarchicalTransition { if (it == null) 0 else 1 } },
            label = "日志源码定位",
        ) { source ->
        if (source != null && files != null) {
            LinkedSource(source, { files.linked = null }, gitChanges[source.ref.path.removePrefix("/")]?.let { ref ->
                { onOpenChange(ref) }
            })
        } else FileManagerPane(
            controller = controller,
            host = resourceExplorerHost(onBack, onOpenGit, actions).copy(
                hostActions = draftActions + diffActions,
                folderHeader = { folder ->
                    androidx.compose.foundation.layout.Column {
                        ResourceShelf(sessionId, onOpenArtifacts)
                        if (folder.locationId == repositoryId && folder.path == "/") {
                            com.promenar.infinity.ui.git.WorkspaceSummary(gitStatus, ChatPage.Git, onOpenGit)
                        }
                    }
                },
                workspaceItemStatus = { item ->
                    changeFor(item)?.let { ref -> GitChangeMark(ref) { onOpenChange(ref) } }
                },
            ),
            modifier = Modifier.fillMaxSize(),
        )
        }
    }
    if (managerOpen && externalManager != null) {
        ExternalFoldersPanel(
            sessionId = sessionId,
            workspaceRootUuid = workspaceRootUuid,
            manager = externalManager,
            onReindex = null,
            managerOnly = true,
            onManagerDismiss = { managerOpen = false },
        )
    }
}

internal fun resourceExplorerHost(
    onBack: (() -> Unit)?,
    onOpenGit: () -> Unit,
    actions: List<FileFolderAction>,
): FileManagerHostSpec = FileManagerHostSpec(
    leading = onBack?.let { FileManagerLeading.Leave(it) } ?: FileManagerLeading.None,
    allowLocationSwitch = true,
    workspaceTree = true,
    onOpenGit = onOpenGit,
    folderActions = actions,
)

@Composable
internal fun ResourceExplorerBody(
    workspaceMode: ResourceExplorerWorkspaceMode,
    isLoading: Boolean,
    hasLoadError: Boolean,
    onRetryLoad: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    unavailableHeader: @Composable () -> Unit = {},
    filesContent: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize().testTag(UiTags.RESOURCE_EXPLORER_ROOT)) {
        if (onBack != null && (workspaceMode is ResourceExplorerWorkspaceMode.Unavailable ||
                workspaceMode == ResourceExplorerWorkspaceMode.Resolving)
        ) {
            InfinitySearchTopBar(title = stringResource(Res.string.resource_explorer_title), search = null, onBack = onBack)
        }
        when (workspaceMode) {
            is ResourceExplorerWorkspaceMode.Unavailable -> {
                unavailableHeader()
                WorkspaceUnavailableState(workspaceMode, onRetryLoad)
            }
            ResourceExplorerWorkspaceMode.Resolving -> ResourceExplorerSessionState(isLoading, onRetryLoad.takeIf { hasLoadError })
            else -> Box(Modifier.weight(1f).fillMaxWidth()) { filesContent() }
        }
    }
}

@Composable
internal fun WorkspaceUnavailableState(
    mode: ResourceExplorerWorkspaceMode.Unavailable,
    onRetry: () -> Unit,
) {
    val reason = stringResource(Res.string.workspace_unavailable_reason, mode.reason)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.RESOURCE_EXPLORER_WORKSPACE_UNAVAILABLE)
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                stateDescription = reason
            }
            .padding(horizontal = InfinitySpacing.XLarge, vertical = InfinitySpacing.Medium),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        // 顶栏状态行只显示名称与警示色，原因在这里写明；无障碍即时播报原因。
        Text(
            text = reason,
            style = InfinityTypography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(Res.string.resource_explorer_unavailable_help),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InfinityRetryButton(
            onClick = onRetry,
            modifier = Modifier.testTag(UiTags.RESOURCE_EXPLORER_RETRY_LOAD),
        )
    }
}

@Composable
private fun ResourceExplorerSessionState(
    isLoading: Boolean,
    onRetry: (() -> Unit)? = null,
) {
    val message = stringResource(
        if (isLoading) Res.string.shared_loading
        else Res.string.resource_explorer_error_workspace_load_failed,
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(UiTags.RESOURCE_EXPLORER_SESSION_STATUS)
            .semantics {
                liveRegion = if (isLoading) LiveRegionMode.Polite else LiveRegionMode.Assertive
                stateDescription = message
            }
            .padding(InfinitySpacing.XXLarge),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isLoading) {
            InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(InfinitySpacing.Medium))
        }
        Text(
            text = message,
            style = InfinityTypography.bodyMedium,
            color = if (isLoading) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        if (!isLoading && onRetry != null) {
            Spacer(modifier = Modifier.height(InfinitySpacing.Medium))
            InfinityRetryButton(
                onClick = onRetry,
                modifier = Modifier.testTag(UiTags.RESOURCE_EXPLORER_RETRY_LOAD),
            )
        }
    }
}
