package com.promenar.infinity.ui.workspace

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.sync.realtime.domain.isUnboundWorkspacePath
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.projectStorageKind
import com.promenar.infinity.resources.library_archived_workspaces_count
import com.promenar.infinity.resources.library_archived_workspaces_empty
import com.promenar.infinity.resources.library_page_archived_workspaces
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.resources.agent_reach_title
import com.promenar.infinity.resources.desktop_storage_local_disk
import com.promenar.infinity.resources.common_retry
import com.promenar.infinity.resources.mount_operation_error
import com.promenar.infinity.resources.workspace_kind_private
import com.promenar.infinity.resources.workspace_picker_create
import com.promenar.infinity.resources.workspace_picker_folder_empty
import com.promenar.infinity.resources.workspace_picker_folder_name
import com.promenar.infinity.resources.workspace_picker_grant
import com.promenar.infinity.resources.workspace_picker_linux_builtin_session
import com.promenar.infinity.resources.workspace_picker_linux_home
import com.promenar.infinity.resources.workspace_picker_linux_home_desc
import com.promenar.infinity.resources.workspace_picker_linux_home_name
import com.promenar.infinity.resources.workspace_picker_linux_not_ready
import com.promenar.infinity.resources.workspace_picker_linux_root
import com.promenar.infinity.resources.workspace_picker_load_failed
import com.promenar.infinity.resources.workspace_picker_new_folder
import com.promenar.infinity.resources.workspace_picker_new_project
import com.promenar.infinity.resources.workspace_picker_private_desc
import com.promenar.infinity.resources.workspace_picker_private_desc_linux
import com.promenar.infinity.resources.workspace_picker_project_name
import com.promenar.infinity.resources.workspace_picker_projects_empty
import com.promenar.infinity.resources.workspace_picker_register_failed
import com.promenar.infinity.resources.workspace_picker_root
import com.promenar.infinity.resources.workspace_picker_shared_folder
import com.promenar.infinity.resources.workspace_picker_shared_folder_desc
import com.promenar.infinity.resources.workspace_picker_shared_permission_title
import com.promenar.infinity.resources.workspace_picker_shared_volume
import com.promenar.infinity.resources.workspace_picker_shared_volume_desc
import com.promenar.infinity.resources.workspace_picker_shared_volume_named
import com.promenar.infinity.resources.workspace_picker_title
import com.promenar.infinity.resources.workspace_picker_use_folder
import com.promenar.infinity.resources.workspace_picker_use_named
import com.promenar.infinity.ui.common.FolderBreadcrumbsBar
import com.promenar.infinity.ui.common.FolderCrumb
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityNavigationHeader
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.breakableIdentifier
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.hierarchicalTransition
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 选择器中可进入或选定的一个目录（跨端模型，解耦尚未上浮的 S3 `WorkspaceFolder`）。 */
data class WorkspacePickerFolder(val name: String, val path: File)

/** Linux 主目录入口可用状态（跨端模型，解耦尚未上浮的 S3 `LinuxHomeAvailability`）。 */
enum class WorkspaceLinuxHomeAvailability { UNSUPPORTED, NOT_READY, READY }

/** 选择器内新建项目或子目录的结果（跨端模型，解耦尚未上浮的 S3 `CreateFolderResult`）。 */
sealed interface WorkspaceCreateFolderResult {
    data class Created(val folder: WorkspacePickerFolder) : WorkspaceCreateFolderResult
    data class Rejected(val error: WorkspaceFolderNameError) : WorkspaceCreateFolderResult
}

/** 工作区选择器的跨端数据源宿主；Android 由默认宿主桥接 `WorkspaceDirectoryBrowser` 与 `WorkspaceDao`，Desktop 通过 [LocalWorkspacePickerHost] 或入参提供。 */
interface WorkspacePickerHost {
    val registeredWorkspaces: Flow<List<WorkspaceEntity>>
    val sharedSupported: Boolean
    fun hasSharedPermission(): Boolean
    fun sharedRoots(): List<File>
    suspend fun linuxHomeAvailability(): WorkspaceLinuxHomeAvailability = WorkspaceLinuxHomeAvailability.UNSUPPORTED
    suspend fun linuxRoots(): List<WorkspacePickerFolder> = emptyList()
    suspend fun listLinux(directory: String): List<WorkspacePickerFolder> = emptyList()
    suspend fun createLinuxFolder(parent: String, rawName: String): WorkspaceCreateFolderResult =
        WorkspaceCreateFolderResult.Rejected(WorkspaceFolderNameError.INVALID)
    suspend fun registerLinux(directory: String, displayName: String? = null): WorkspaceEntity =
        throw ExternalFolderException("UNSUPPORTED", "当前平台不支持 Linux 主目录")
    suspend fun listProjects(): List<WorkspacePickerFolder>
    suspend fun createProject(rawName: String): WorkspaceCreateFolderResult
    suspend fun registerProject(name: String): WorkspaceEntity
    suspend fun listShared(directory: File): List<WorkspacePickerFolder>
    suspend fun createSharedFolder(parent: File, rawName: String): WorkspaceCreateFolderResult
    suspend fun registerShared(directory: File): WorkspaceEntity
    /** 请求共享存储权限；失败时返回错误提示，否则返回 null。 */
    fun requestSharedPermission(fallbackError: String): String? = null
}

val LocalWorkspacePickerHost = staticCompositionLocalOf<WorkspacePickerHost?> { null }

@Composable
internal expect fun rememberDefaultWorkspacePickerHost(): WorkspacePickerHost?

@Composable
internal expect fun WorkspacePickerPermissionResumeEffect(onResume: () -> Unit)

/** 选择器当前所在层级：起始页、项目根、某个共享卷内的目录或 Linux 环境内的目录。 */
sealed interface WorkspacePickerPage {
    data object Home : WorkspacePickerPage
    data object Projects : WorkspacePickerPage
    data object Archived : WorkspacePickerPage
    data class Shared(val volume: File, val path: File) : WorkspacePickerPage
    /** [path] 为容器内目录；null 为可选起点（`/root`、`/home` 等）列表。 */
    data class Linux(val path: String?) : WorkspacePickerPage
}

/** 页面层级：首页为 0，项目、存储卷根与 Linux 起点列表为 1，目录按路径段数递增。 */
internal val WorkspacePickerPage.depth: Int
    get() = when (this) {
        WorkspacePickerPage.Home -> 0
        WorkspacePickerPage.Projects, WorkspacePickerPage.Archived -> 1
        is WorkspacePickerPage.Shared -> 1 + path.path.removePrefix(volume.path).split('/').count(String::isNotEmpty)
        is WorkspacePickerPage.Linux -> 1 + linuxSegments(path).size
    }

private fun linuxSegments(path: String?): List<String> = path.orEmpty().split('/').filter(String::isNotEmpty)

private const val LINUX_CRUMB_PREFIX = "linux:"

data class WorkspacePickerUiState(
    val page: WorkspacePickerPage = WorkspacePickerPage.Home,
    val registered: List<WorkspaceEntity> = emptyList(),
    val currentWorkspaceId: String? = null,
    /** 为 true 时列出“本会话文件夹”，[currentWorkspaceId] 为 null 即表示当前使用它。 */
    val showPrivate: Boolean = false,
    /** “本会话文件夹”一行的标题；为 null 时显示“本会话文件夹”。 */
    val privateTitle: String? = null,
    val sharedSupported: Boolean = false,
    val sharedPermission: Boolean = false,
    val sharedRoots: List<File> = emptyList(),
    val folders: List<WorkspacePickerFolder> = emptyList(),
    val loading: Boolean = false,
    val loadError: String? = null,
    val selectedProject: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    /** 侧载渠道才有 Linux 主目录；未就绪时入口可见但不可选。 */
    val linuxHome: WorkspaceLinuxHomeAvailability = WorkspaceLinuxHomeAvailability.UNSUPPORTED,
    /** 会话保存的运行模式；内置模式下 Linux 中的文件夹灰显，null 表示不针对具体会话。 */
    val runMode: SessionRunMode? = null,
    /** 只浏览共享存储卷（挂载外部文件夹选路径）：首页只列存储卷，不列工作区登记、项目与 Linux。 */
    val sharedOnly: Boolean = false,
    /** 会话生成进行中或有待审批时为 true：除当前工作区外的行与“使用此文件夹”停用。 */
    val switchLocked: Boolean = false,
) {
    // 仅按已有登记记录分组，工作区标识、目录及显示名均沿用原值。
    private val groupedProjects = registered.asSequence()
        .filter { !sharedOnly && it.kind == WorkspaceEntity.KIND_PROJECT }
        .partition { projectStorageKind(it.location) == FileLocationStorageKind.RETAINED_SESSION }
    internal val archives get() = groupedProjects.first
    internal val projects get() = groupedProjects.second
    internal val currentArchive get() = archives.firstOrNull { it.id == currentWorkspaceId }

    // 仅去掉已登记并以原名列入归档页的目录，未登记的真实文件夹仍可选。
    internal val visibleFolders: List<WorkspacePickerFolder> = if (page == WorkspacePickerPage.Projects && archives.isNotEmpty()) {
        val names = archives.mapTo(hashSetOf()) { it.location }
        folders.filterNot { it.name in names }
    } else folders

    /** 行是否可点：登记进行中全部停用；切换受阻时只保留当前工作区一行。 */
    fun pickable(selected: Boolean = false): Boolean = !busy && (!switchLocked || selected)
}

/** Linux 主目录；选中它时沿用“Linux 主目录”显示名，其它目录取目录名。 */
private const val LINUX_HOME_DIRECTORY = "/root"

/** 本会话文件夹在 Linux 中的挂载点。 */
private const val LINUX_SESSION_DIRECTORY = "/home/session"

/** 选定后由 [WorkspacePickerHost] 登记；共享卷之下的路径段转成面包屑，根级“位置”回到起始页。 */
internal fun WorkspacePickerPage.crumbs(
    volumeLabel: (File) -> String,
    projectsLabel: String,
    linuxLabel: String = "Linux",
    archiveLabel: String = "归档工作区",
): List<FolderCrumb> = when (this) {
    WorkspacePickerPage.Home -> emptyList()
    is WorkspacePickerPage.Linux -> {
        val segments = linuxSegments(path)
        listOf(FolderCrumb(LINUX_CRUMB_PREFIX, linuxLabel)) + segments.mapIndexed { index, name ->
            FolderCrumb(LINUX_CRUMB_PREFIX + "/" + segments.take(index + 1).joinToString("/"), name)
        }
    }
    WorkspacePickerPage.Projects -> listOf(FolderCrumb("projects", projectsLabel))
    WorkspacePickerPage.Archived -> listOf(FolderCrumb("archives", archiveLabel))
    is WorkspacePickerPage.Shared -> {
        val relative = volume.toPath().relativize(path.toPath()).toString()
        val segments = relative.split('/').filter(String::isNotEmpty)
        listOf(FolderCrumb(volume.path, volumeLabel(volume))) + segments.mapIndexed { index, name ->
            FolderCrumb(File(volume, segments.take(index + 1).joinToString("/")).path, name)
        }
    }
}

/**
 * 深层目录只显示首级、省略号与当前目录，保证当前所在目录在窄屏上可见；
 * 省略号指向当前目录的上一级，其余层级可经返回按钮逐级回到。
 */
internal fun List<FolderCrumb>.collapsedForDisplay(): List<FolderCrumb> =
    if (size <= 3) this else listOf(first(), this[size - 2].copy(name = "…"), last())

/** 点击 id 为 [crumbId] 的面包屑（null 为根级“位置”）后所在的页面。 */
internal fun WorkspacePickerPage.navigateToCrumb(crumbId: String?): WorkspacePickerPage = when {
    crumbId == null || this == WorkspacePickerPage.Home -> WorkspacePickerPage.Home
    this is WorkspacePickerPage.Linux && crumbId.startsWith(LINUX_CRUMB_PREFIX) ->
        WorkspacePickerPage.Linux(crumbId.removePrefix(LINUX_CRUMB_PREFIX).ifEmpty { null })
    this is WorkspacePickerPage.Shared -> {
        val target = File(crumbId)
        if (target.toPath().startsWith(volume.toPath())) copy(path = target) else this
    }
    else -> this
}

internal fun WorkspacePickerPage.parent(): WorkspacePickerPage = when (this) {
    WorkspacePickerPage.Home, WorkspacePickerPage.Projects, WorkspacePickerPage.Archived -> WorkspacePickerPage.Home
    is WorkspacePickerPage.Shared -> if (path == volume) WorkspacePickerPage.Home else copy(path = path.parentFile ?: volume)
    // 起点目录（如 /home）的上一级回到起点列表，而不是不可选的 `/`。
    is WorkspacePickerPage.Linux -> when {
        path == null -> WorkspacePickerPage.Home
        linuxSegments(path).size <= 1 -> WorkspacePickerPage.Linux(null)
        else -> WorkspacePickerPage.Linux(path.substringBeforeLast('/'))
    }
}

@Composable
internal fun sharedVolumeLabel(roots: List<File>, volume: File): String =
    if (roots.indexOf(volume) <= 0) stringResource(
        if (LocalPlatformCapabilities.current.isDesktop) Res.string.desktop_storage_local_disk
        else Res.string.workspace_picker_shared_volume,
    )
    else stringResource(Res.string.workspace_picker_shared_volume_named, volume.name)

/**
 * 可复用的工作区选择器：列出已登记的工作区，并可逐级浏览 Infinity Deck 项目文件夹与（仅侧载渠道的）共享存储卷。
 * 选定目录后登记并回调 [onPicked]；未授权时共享存储一栏显示授权引导。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WorkspacePickerSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    onPicked: (WorkspaceEntity) -> Unit,
    currentWorkspaceId: String? = null,
    /** 非 null 时可选回本会话文件夹。 */
    onPickPrivate: (() -> Unit)? = null,
    /** 智能体默认工作区等非会话场景下，“本会话文件夹”一行的标题。 */
    privateTitle: String? = null,
    /** 会话保存的运行模式；智能体默认工作区等非会话场景为 null。 */
    runMode: SessionRunMode? = null,
    /** 从会话打开时的会话状态：首页顶部显示标签、可达范围链接与切换说明；非会话场景为 null。 */
    switchStatus: WorkspaceSwitchStatus? = null,
    /** 非 null 时点击“可达范围”在同一底部弹层内切页展示，避免双 Large Sheet 堆叠。 */
    reachPageContent: (@Composable (onBack: () -> Unit) -> Unit)? = null,
    /** 可选跨端数据源宿主；默认读取 [LocalWorkspacePickerHost] 或平台默认宿主。 */
    host: WorkspacePickerHost? = null,
) {
    if (!show) return
    val resolvedHost = host ?: LocalWorkspacePickerHost.current ?: rememberDefaultWorkspacePickerHost() ?: return
    val capabilities = LocalPlatformCapabilities.current
    val registered by resolvedHost.registeredWorkspaces.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var page by remember { mutableStateOf<WorkspacePickerPage>(WorkspacePickerPage.Home) }
    var showingReach by remember { mutableStateOf(false) }
    var permission by remember(resolvedHost) { mutableStateOf(resolvedHost.hasSharedPermission()) }
    var roots by remember(resolvedHost) { mutableStateOf(resolvedHost.sharedRoots()) }
    var folders by remember { mutableStateOf<List<WorkspacePickerFolder>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var selectedProject by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<WorkspaceFolderNameError?>(null) }
    var linuxHome by remember { mutableStateOf(WorkspaceLinuxHomeAvailability.UNSUPPORTED) }
    LaunchedEffect(resolvedHost, capabilities.supportsLocalLinuxRuntime) {
        linuxHome = if (capabilities.supportsLocalLinuxRuntime) {
            resolvedHost.linuxHomeAvailability()
        } else {
            WorkspaceLinuxHomeAvailability.UNSUPPORTED
        }
    }
    val linuxHomeName = stringResource(Res.string.workspace_picker_linux_home_name)
    val mountOperationError = stringResource(Res.string.mount_operation_error)

    WorkspacePickerPermissionResumeEffect {
        permission = resolvedHost.hasSharedPermission()
        roots = resolvedHost.sharedRoots()
    }

    LaunchedEffect(page, reload, permission) {
        folders = emptyList()
        loadError = null
        val current = page
        if (current == WorkspacePickerPage.Home || current == WorkspacePickerPage.Archived) return@LaunchedEffect
        loading = true
        try {
            folders = when (current) {
                WorkspacePickerPage.Projects -> resolvedHost.listProjects()
                is WorkspacePickerPage.Shared -> resolvedHost.listShared(current.path)
                is WorkspacePickerPage.Linux -> current.path?.let { resolvedHost.listLinux(it) } ?: resolvedHost.linuxRoots()
                WorkspacePickerPage.Home, WorkspacePickerPage.Archived -> emptyList()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            loadError = failure.message ?: failure.javaClass.simpleName
        } finally {
            loading = false
        }
    }

    fun register(action: suspend () -> WorkspaceEntity) {
        busy = true
        error = null
        scope.launch {
            try {
                onPicked(action())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = (failure as? ExternalFolderException)?.message ?: failure.message ?: failure.javaClass.simpleName
            } finally {
                busy = false
            }
        }
    }

    val state = WorkspacePickerUiState(
        page = page, registered = registered, currentWorkspaceId = currentWorkspaceId, showPrivate = onPickPrivate != null,
        privateTitle = privateTitle,
        sharedSupported = resolvedHost.sharedSupported, sharedPermission = permission, sharedRoots = roots,
        folders = folders, loading = loading, loadError = loadError, selectedProject = selectedProject,
        busy = busy, error = error, linuxHome = linuxHome, runMode = runMode,
        switchLocked = switchStatus?.busy == true,
    )

    val effectiveSwitchStatus = if (switchStatus != null && reachPageContent != null) {
        switchStatus.copy(onOpenReach = { showingReach = true })
    } else {
        switchStatus
    }

    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = if (showingReach) null else stringResource(Res.string.workspace_picker_title),
        height = InfinitySheetHeight.Large,
        dismissEnabled = !busy,
    ) {
        // 系统返回优先退出可达范围子页或逐级回到上一层目录，回到首页后再关闭面板。
        BackHandler(enabled = (showingReach || page != WorkspacePickerPage.Home) && !busy) {
            if (showingReach) {
                showingReach = false
            } else {
                page = page.parent()
                selectedProject = null
                error = null
            }
        }
        AnimatedContent(
            targetState = showingReach,
            transitionSpec = { hierarchicalTransition { if (it) 1 else 0 } },
            modifier = Modifier.fillMaxSize(),
            label = "workspace_picker_reach_page",
        ) { inReach ->
            if (inReach && reachPageContent != null) {
                Column(Modifier.fillMaxSize()) {
                    InfinityNavigationHeader(
                        title = stringResource(Res.string.agent_reach_title),
                        onBack = { showingReach = false },
                        depth = 1,
                        titleStyle = MaterialTheme.typography.titleLarge,
                        backButtonTag = "workspace_picker_reach_back",
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        reachPageContent { showingReach = false }
                    }
                }
            } else {
                WorkspacePickerContent(
                    state = state,
                    switchStatus = effectiveSwitchStatus,
                    onNavigate = { next ->
                        page = next
                        selectedProject = null
                        error = null
                    },
                    onPickRegistered = onPicked,
                    onPickPrivate = { onPickPrivate?.invoke() },
                    onPickLinuxHome = { onPicked(it) },
                    onSelectProject = { selectedProject = it },
                    onCreate = {
                        createError = null
                        creating = true
                    },
                    onUseFolder = {
                        when (val current = page) {
                            WorkspacePickerPage.Projects -> selectedProject?.let { name -> register { resolvedHost.registerProject(name) } }
                            is WorkspacePickerPage.Shared -> register { resolvedHost.registerShared(current.path) }
                            is WorkspacePickerPage.Linux -> current.path?.let { path ->
                                register { resolvedHost.registerLinux(path, linuxHomeName.takeIf { path == LINUX_HOME_DIRECTORY }) }
                            }
                            WorkspacePickerPage.Home, WorkspacePickerPage.Archived -> Unit
                        }
                    },
                    onGrantPermission = {
                        resolvedHost.requestSharedPermission(mountOperationError)?.let { error = it }
                    },
                    onRetry = { reload++ },
                )
            }
        }
    }

    if (creating) {
        val project = page == WorkspacePickerPage.Projects
        WorkspaceNameDialog(
            title = stringResource(if (project) Res.string.workspace_picker_new_project else Res.string.workspace_picker_new_folder),
            label = stringResource(if (project) Res.string.workspace_picker_project_name else Res.string.workspace_picker_folder_name),
            confirmLabel = stringResource(Res.string.workspace_picker_create),
            error = createError?.let { folderNameErrorText(it, project) },
            busy = busy,
            onValueChange = { createError = null },
            onDismiss = { creating = false },
            onConfirm = { name ->
                val current = page
                busy = true
                scope.launch {
                    try {
                        val result = when (current) {
                            WorkspacePickerPage.Projects -> resolvedHost.createProject(name)
                            is WorkspacePickerPage.Shared -> resolvedHost.createSharedFolder(current.path, name)
                            is WorkspacePickerPage.Linux -> current.path?.let { resolvedHost.createLinuxFolder(it, name) }
                            WorkspacePickerPage.Home, WorkspacePickerPage.Archived -> null
                        }
                        when (result) {
                            is WorkspaceCreateFolderResult.Created -> {
                                creating = false
                                reload++
                                if (current == WorkspacePickerPage.Projects) selectedProject = result.folder.name
                                else if (current is WorkspacePickerPage.Shared) page = current.copy(path = result.folder.path)
                                else if (current is WorkspacePickerPage.Linux) page = WorkspacePickerPage.Linux(result.folder.path.path)
                            }
                            is WorkspaceCreateFolderResult.Rejected -> createError = result.error
                            null -> creating = false
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        creating = false
                        error = failure.message ?: failure.javaClass.simpleName
                    } finally {
                        busy = false
                    }
                }
            },
        )
    }
}

/** 选择器的无状态内容，供截图预览与 [WorkspacePickerSheet] 共用。 */
@Composable
fun WorkspacePickerContent(
    state: WorkspacePickerUiState,
    modifier: Modifier = Modifier,
    onNavigate: (WorkspacePickerPage) -> Unit = {},
    onPickRegistered: (WorkspaceEntity) -> Unit = {},
    onPickPrivate: () -> Unit = {},
    onPickLinuxHome: (WorkspaceEntity) -> Unit = {},
    onSelectProject: (String) -> Unit = {},
    onCreate: () -> Unit = {},
    onUseFolder: () -> Unit = {},
    onGrantPermission: () -> Unit = {},
    onRetry: () -> Unit = {},
    /** 面包屑首段名称，null 时为“工作区”。 */
    rootTitle: String? = null,
    /** 非 null 时首页也显示页头，返回按钮离开选择器（嵌在其它面板中使用时）。 */
    onExitRoot: (() -> Unit)? = null,
    /** 从会话打开时的会话状态，显示在首页顶部。 */
    switchStatus: WorkspaceSwitchStatus? = null,
) = Column(modifier.fillMaxSize()) {
    val page = state.page
    val projectsLabel = stringResource(Res.string.workspace_picker_shared_folder)
    val volumeLabels = state.sharedRoots.associateWith { sharedVolumeLabel(state.sharedRoots, it) }
    if (page != WorkspacePickerPage.Home || onExitRoot != null) {
        val crumbs = page.crumbs(
            { volumeLabels[it] ?: it.name }, projectsLabel, stringResource(Res.string.workspace_picker_linux_root),
            stringResource(Res.string.library_page_archived_workspaces),
        ).collapsedForDisplay()
        FolderBreadcrumbsBar(
            folderStack = crumbs,
            rootTitle = rootTitle ?: stringResource(Res.string.workspace_picker_root),
            onNavigateBack = { onNavigate(page.parent()) },
            onNavigateToCrumb = { index -> onNavigate(page.navigateToCrumb(crumbs.getOrNull(index - 1)?.id)) },
            modifier = Modifier.testTag("workspace_picker_breadcrumbs"),
            backButtonTag = "workspace_picker_back",
            onExitRoot = onExitRoot,
            actions = {
                // 与返回按钮对称地放在页头右侧，不再单独占一行；Linux 起点列表的父目录是不可选的 `/`，首页没有当前目录，都不提供新建。
                if (page != WorkspacePickerPage.Home && page != WorkspacePickerPage.Archived &&
                        (page !is WorkspacePickerPage.Linux || page.path != null)
                    ) {
                    Spacer(Modifier.width(InfinitySpacing.Small))
                    InfinityIconButton(
                        icon = Icons.Rounded.CreateNewFolder,
                        contentDescription = stringResource(
                            if (page == WorkspacePickerPage.Projects) Res.string.workspace_picker_new_project else Res.string.workspace_picker_new_folder,
                        ),
                        onClick = onCreate,
                        variant = InfinityIconButtonVariant.Surface,
                        enabled = !state.busy && !state.loading && state.loadError == null,
                        modifier = Modifier.size(40.dp).testTag("workspace_picker_create"),
                    )
                }
            },
        )
    }
    if (page == WorkspacePickerPage.Home && switchStatus != null) WorkspaceSessionBar(switchStatus, state.runMode)
    AnimatedVisibility(
        visible = page != WorkspacePickerPage.Home && (state.loading || state.busy),
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) { InfinityLinearProgressIndicator(Modifier.fillMaxWidth()) }
    // 进入子目录与返回上级按层级方向横向切换；离场页保留自己的列表快照。
    AnimatedContent(
        targetState = state,
        contentKey = { it.page },
        transitionSpec = { hierarchicalTransition { it.page.depth } },
        modifier = Modifier.weight(1f).fillMaxWidth(),
        label = "workspace_picker_page",
    ) { state ->
        val page = state.page
        // 列表各项等高：起始页按完整数据算出最高档，惰性列表屏幕外的行也按同一高度排版。
        val rowLines = if (page == WorkspacePickerPage.Home) homeRowLines(state) else null
        CompositionLocalProvider(LocalWorkspaceRowLines provides rowLines) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("workspace_picker_list"),
                contentPadding = PaddingValues(bottom = InfinitySpacing.Large),
            ) {
                when (page) {
                    WorkspacePickerPage.Home -> homeItems(state, volumeLabels, onNavigate, onPickRegistered, onPickPrivate, onPickLinuxHome, onGrantPermission)
                    WorkspacePickerPage.Archived -> {
                        if (state.archives.isEmpty()) {
                            item(key = "archives_empty") {
                                Text(
                                    stringResource(Res.string.library_archived_workspaces_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(InfinitySpacing.Medium),
                                )
                            }
                        }
                        items(state.archives, key = { "registered:" + it.id }) { workspace ->
                            RegisteredRow(state, workspace, onPickRegistered)
                        }
                    }
                    WorkspacePickerPage.Projects -> folderItems(state, onRetry, emptyText = Res.string.workspace_picker_projects_empty) { folder ->
                        InfinitySettingsItem(
                            title = folder.name,
                            singleLineTitle = true,
                            onClick = { onSelectProject(folder.name) },
                            role = Role.RadioButton,
                            selected = state.selectedProject == folder.name,
                            horizontalPadding = InfinitySpacing.Medium,
                            leadingContent = { Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                            trailingContent = if (state.selectedProject == folder.name) ({
                                Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                            }) else null,
                            modifier = Modifier.testTag("workspace_picker_project_${folder.name}"),
                        )
                    }
                    is WorkspacePickerPage.Shared -> folderItems(state, onRetry, emptyText = Res.string.workspace_picker_folder_empty) { folder ->
                        InfinitySettingsItem(
                            title = folder.name,
                            singleLineTitle = true,
                            onClick = { onNavigate(page.copy(path = folder.path)) },
                            showChevron = true,
                            horizontalPadding = InfinitySpacing.Medium,
                            leadingContent = { Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                        )
                    }
                    is WorkspacePickerPage.Linux -> folderItems(state, onRetry, emptyText = Res.string.workspace_picker_folder_empty) { folder ->
                        val path = folder.path.path
                        InfinitySettingsItem(
                            // 起点列表显示完整路径（/root、/home），子目录只显示名称。
                            title = if (page.path == null) path else folder.name,
                            singleLineTitle = true,
                            onClick = { onNavigate(WorkspacePickerPage.Linux(path)) },
                            showChevron = true,
                            horizontalPadding = InfinitySpacing.Medium,
                            leadingContent = {
                                Icon(if (path == LINUX_HOME_DIRECTORY) Icons.Rounded.Home else Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                            },
                            modifier = Modifier.testTag("workspace_picker_linux_folder_$path"),
                        )
                    }
                }
            }
        }
    }
    if (page != WorkspacePickerPage.Home && page != WorkspacePickerPage.Archived) {
        val ready = when (page) {
            WorkspacePickerPage.Projects -> state.selectedProject != null
            is WorkspacePickerPage.Linux -> page.path != null
            else -> true
        }
        Column(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Small), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
            state.error?.let {
                Text(
                    stringResource(Res.string.workspace_picker_register_failed, it),
                    style = MaterialTheme.typography.bodySmall.forReading(),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            InfinityButton(
                text = state.selectedProject?.takeIf { page is WorkspacePickerPage.Projects }
                    ?.let { stringResource(Res.string.workspace_picker_use_named, it) }
                    ?: stringResource(Res.string.workspace_picker_use_folder),
                onClick = onUseFolder,
                variant = InfinityButtonVariant.Primary,
                enabled = ready && state.pickable() && state.loadError == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag("workspace_picker_use"),
            )
        }
    }
}

private fun LazyListScope.homeItems(
    state: WorkspacePickerUiState,
    volumeLabels: Map<File, String>,
    onNavigate: (WorkspacePickerPage) -> Unit,
    onPickRegistered: (WorkspaceEntity) -> Unit,
    onPickPrivate: () -> Unit,
    onPickLinuxHome: (WorkspaceEntity) -> Unit,
    onGrantPermission: () -> Unit,
) {
    if (state.sharedOnly) {
        sharedVolumeItems(state, volumeLabels, onNavigate)
        return
    }
    val shared = state.registered.filter { it.kind == WorkspaceEntity.KIND_SHARED && !isUnboundWorkspacePath(it.location) }
    // 应用内存储：本会话文件夹与共享文件夹。
    item(key = "app_header") { WorkspaceStorageHeader(null, Modifier.padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.XSmall)) }
    if (state.showPrivate) {
        item(key = "private") {
            WorkspaceOptionRow(
                title = state.privateTitle ?: stringResource(Res.string.workspace_kind_private),
                subtitle = if (state.runMode == SessionRunMode.LINUX) {
                    monospaceArgument(Res.string.workspace_picker_private_desc_linux, LINUX_SESSION_DIRECTORY)
                } else AnnotatedString(stringResource(Res.string.workspace_picker_private_desc)),
                tagsKind = null,
                selected = state.currentWorkspaceId == null,
                enabled = state.pickable(selected = state.currentWorkspaceId == null),
                onClick = onPickPrivate,
                leading = { WorkspaceKindIcon(null) },
                modifier = Modifier.testTag("workspace_picker_private"),
            )
        }
    }
    items(state.projects, key = { "registered:" + it.id }) { workspace -> RegisteredRow(state, workspace, onPickRegistered) }
    if (state.archives.isNotEmpty()) {
        item(key = "archives") {
            val count = pluralStringResource(Res.plurals.library_archived_workspaces_count, state.archives.size, state.archives.size)
            val current = state.currentArchive
            WorkspaceOptionRow(
                title = stringResource(Res.string.library_page_archived_workspaces),
                subtitle = AnnotatedString(count),
                tagsKind = null,
                showTags = false,
                currentChild = current?.displayName,
                enabled = state.pickable(selected = current != null),
                onClick = { onNavigate(WorkspacePickerPage.Archived) },
                leading = { Icon(Icons.Rounded.Inventory2, null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.testTag("workspace_picker_archives"),
            )
        }
    }
    item(key = "projects") {
        WorkspaceOptionRow(
            title = stringResource(Res.string.workspace_picker_shared_folder),
            subtitle = AnnotatedString(stringResource(Res.string.workspace_picker_shared_folder_desc)),
            tagsKind = WorkspaceEntity.KIND_PROJECT,
            onClick = { onNavigate(WorkspacePickerPage.Projects) },
            enabled = state.pickable(),
            leading = { Icon(Icons.Rounded.FolderOpen, null, tint = MaterialTheme.colorScheme.primary) },
            modifier = Modifier.testTag("workspace_picker_projects"),
        )
    }
    linuxItems(state, onNavigate, onPickLinuxHome)
    if (!state.sharedSupported && shared.isEmpty()) return
    item(key = "shared_header") { WorkspaceStorageHeader(WorkspaceEntity.KIND_SHARED, Modifier.padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.XSmall)) }
    items(shared, key = { "registered:" + it.id }) { workspace -> RegisteredRow(state, workspace, onPickRegistered) }
    if (!state.sharedSupported) return
    if (!state.sharedPermission) {
        item(key = "shared_permission") {
            InfinitySettingsItem(
                title = stringResource(Res.string.workspace_picker_shared_permission_title),
                onClick = onGrantPermission,
                horizontalPadding = InfinitySpacing.Medium,
                leadingContent = { Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = {
                    Text(
                        stringResource(Res.string.workspace_picker_grant),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                modifier = Modifier.testTag("workspace_picker_shared_permission"),
            )
        }
    } else {
        sharedVolumeItems(state, volumeLabels, onNavigate)
    }
}

private fun LazyListScope.sharedVolumeItems(
    state: WorkspacePickerUiState,
    volumeLabels: Map<File, String>,
    onNavigate: (WorkspacePickerPage) -> Unit,
) {
    items(state.sharedRoots, key = { "volume:" + it.path }) { volume ->
        WorkspaceOptionRow(
            title = volumeLabels[volume] ?: volume.name,
            subtitle = AnnotatedString(stringResource(Res.string.workspace_picker_shared_volume_desc)),
            tagsKind = WorkspaceEntity.KIND_SHARED,
            // 挂载选路径时不涉及工作区的备份与留存，标签不适用。
            showTags = !state.sharedOnly,
            onClick = { onNavigate(WorkspacePickerPage.Shared(volume, volume)) },
            enabled = state.pickable(),
            leading = {
                Icon(
                    if (LocalPlatformCapabilities.current.isDesktop) Icons.Rounded.Storage else Icons.Rounded.SdStorage,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            modifier = Modifier.testTag("workspace_picker_volume"),
        )
    }
}

/**
 * Linux 环境：当前会话已绑定的 Linux 目录排在前面显示为已选，下方“主目录”入口逐级浏览环境内可选目录。
 * 登记按环境代次去重，重置后旧登记不可用，因此不列出其它历史登记。内置模式会话中该入口灰显并说明原因，不隐藏。
 */
private fun LazyListScope.linuxItems(
    state: WorkspacePickerUiState,
    onNavigate: (WorkspacePickerPage) -> Unit,
    onPickCurrent: (WorkspaceEntity) -> Unit,
) {
    if (state.linuxHome == WorkspaceLinuxHomeAvailability.UNSUPPORTED) return
    val ready = state.linuxHome == WorkspaceLinuxHomeAvailability.READY
    val builtinSession = state.runMode == SessionRunMode.BUILTIN
    item(key = "linux_header") { WorkspaceStorageHeader(WorkspaceEntity.KIND_LINUX_HOME, Modifier.padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.XSmall)) }
    state.registered.firstOrNull { it.kind == WorkspaceEntity.KIND_LINUX_HOME && it.id == state.currentWorkspaceId }?.let { current ->
        item(key = "linux_current") {
            WorkspaceOptionRow(
                title = current.displayName,
                subtitle = workspaceLocationText(current.kind, current.location).takeIf { it != current.displayName }
                    ?.let { AnnotatedString(it.breakableIdentifier()) },
                tagsKind = WorkspaceEntity.KIND_LINUX_HOME,
                selected = true,
                enabled = state.pickable(selected = true),
                onClick = { onPickCurrent(current) },
                leading = { WorkspaceKindIcon(WorkspaceEntity.KIND_LINUX_HOME) },
                modifier = Modifier.testTag("workspace_picker_linux_current"),
            )
        }
    }
    item(key = "linux_browse") {
        WorkspaceOptionRow(
            title = stringResource(Res.string.workspace_picker_linux_home),
            subtitle = when {
                builtinSession -> AnnotatedString(stringResource(Res.string.workspace_picker_linux_builtin_session))
                !ready -> AnnotatedString(stringResource(Res.string.workspace_picker_linux_not_ready))
                else -> monospaceArgument(Res.string.workspace_picker_linux_home_desc, LINUX_HOME_DIRECTORY)
            },
            tagsKind = WorkspaceEntity.KIND_LINUX_HOME,
            showTags = !builtinSession,
            showChevron = !builtinSession,
            onClick = { onNavigate(WorkspacePickerPage.Linux(null)) },
            enabled = ready && !builtinSession && state.pickable(),
            leading = { Icon(Icons.Rounded.Home, null, tint = MaterialTheme.colorScheme.primary) },
            modifier = Modifier.testTag("workspace_picker_linux_home"),
        )
    }
}

@Composable
private fun RegisteredRow(state: WorkspacePickerUiState, workspace: WorkspaceEntity, onPick: (WorkspaceEntity) -> Unit) =
    WorkspaceOptionRow(
        title = workspace.displayName,
        // 共享文件夹只在显示名与目录名不同时补目录名；手机存储的路径本身就是有用信息。
        subtitle = when {
            workspace.kind == WorkspaceEntity.KIND_SHARED -> compactSharedPath(workspace.location)
            workspace.displayName != workspace.location -> workspace.location
            else -> null
        }?.let { AnnotatedString(it.breakableIdentifier()) },
        tagsKind = workspace.kind,
        selected = workspace.id == state.currentWorkspaceId,
        enabled = state.pickable(selected = workspace.id == state.currentWorkspaceId),
        onClick = { onPick(workspace) },
        leading = { WorkspaceKindIcon(workspace.kind) },
        modifier = Modifier.testTag("workspace_picker_registered_${workspace.id}"),
    )

/** 格式串中的路径参数用等宽字体显示。 */
@Composable
private fun monospaceArgument(template: StringResource, path: String): AnnotatedString {
    val text = stringResource(template, path)
    val start = text.indexOf(path)
    return buildAnnotatedString {
        append(text)
        if (start >= 0) addStyle(SpanStyle(fontFamily = InfinityMonospace), start, start + path.length)
    }
}

/** 起始页一行带哪些附加行：说明一行、标签一排。 */
private data class WorkspaceRowLines(val subtitle: Boolean, val tags: Boolean)

/** 同一列表的最高档；为 null 时各行只按自身内容取最小高度。 */
private val LocalWorkspaceRowLines = staticCompositionLocalOf<WorkspaceRowLines?> { null }

/**
 * 起始页列表的最高档。“共享文件夹”入口始终带说明与标签，因此常规起始页取满档；
 * 仅选挂载路径时只列存储卷，带说明、不带标签。
 */
private fun homeRowLines(state: WorkspacePickerUiState): WorkspaceRowLines =
    if (state.sharedOnly) WorkspaceRowLines(subtitle = state.sharedRoots.isNotEmpty(), tags = false)
    else WorkspaceRowLines(subtitle = true, tags = true)

/**
 * 行最小高度：上下内边距 12dp×2 + 标题一行，有说明加 2dp 行距与说明一行，有标签加 6dp 间距与标签一排（标签文字一行 + 上下 2dp）。
 * 默认字号下依次为 64（下限）、66、72、92dp；行高随字号实算。
 */
@Composable
private fun workspaceRowMinHeight(lines: WorkspaceRowLines): Dp {
    val typography = MaterialTheme.typography
    return with(LocalDensity.current) {
        var height = InfinitySpacing.RowTwoLineVertical * 2 + typography.bodyLarge.lineHeight.toDp()
        if (lines.subtitle) height += InfinitySpacing.RowTwoLineGap + typography.bodySmall.lineHeight.toDp()
        if (lines.tags) height += (InfinitySpacing.Small - 2.dp) + typography.labelSmall.lineHeight.toDp() + 4.dp
        maxOf(InfinitySpacing.RowTwoLineHeight, height)
    }
}

/**
 * 起始页的一行：标题、说明与两条标签（进不进备份、何时消失）。
 * [selected] 非 null 为单选行，选中时带勾；为 null 为入口行，可用时带箭头。
 */
@Composable
private fun WorkspaceOptionRow(
    title: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    tagsKind: String?,
    modifier: Modifier = Modifier,
    subtitle: AnnotatedString? = null,
    showTags: Boolean = true,
    showChevron: Boolean = true,
    selected: Boolean? = null,
    currentChild: String? = null,
    enabled: Boolean = true,
) {
    val haptics = LocalInfinityHaptics.current
    // 列表各项等高：取自身与同列表最高档中的较高者，内容在行内垂直居中。
    val listLines = LocalWorkspaceRowLines.current
    val minHeight = workspaceRowMinHeight(
        WorkspaceRowLines(
            subtitle = subtitle != null || listLines?.subtitle == true,
            tags = showTags || listLines?.tags == true,
        ),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (selected != null || currentChild != null) this.selected = selected == true || currentChild != null }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = InfinityIndication,
                enabled = enabled,
                role = if (selected != null) Role.RadioButton else Role.Button,
            ) {
                selected?.let(haptics::select)
                onClick()
            }
            .alpha(if (enabled) 1f else 0.38f)
            .heightIn(min = minHeight)
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.RowTwoLineVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.size(InfinitySpacing.RowIconSize), contentAlignment = Alignment.Center) { leading() }
        }
        Column(Modifier.weight(1f)) {
            // 列表各项等高：标题、说明与标签均严格单行横滑，避免折行撑高个别行。
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (subtitle != null) {
                Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (currentChild != null) {
                InfinityScrollingLine(Modifier.fillMaxWidth().padding(top = InfinitySpacing.XSmall)) {
                    Text(currentChild, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                }
            }
            if (showTags) {
                InfinityTagScrollRow(
                    modifier = Modifier.padding(top = InfinitySpacing.Small - 2.dp),
                    spacing = InfinitySpacing.XSmall,
                ) {
                    workspaceKindTags(tagsKind).forEach { tag ->
                        WorkspaceTagChip(stringResource(tag.label), tag.tone)
                    }
                }
            }
        }
        if (selected == true || currentChild != null) {
            Icon(Icons.Rounded.Check, null, Modifier.padding(start = InfinitySpacing.Medium).size(20.dp), MaterialTheme.colorScheme.primary)
        }
        if (selected == null && showChevron) {
            Icon(
                Icons.Rounded.ChevronRight, null,
                Modifier.padding(start = InfinitySpacing.Medium).size(18.dp),
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun LazyListScope.folderItems(
    state: WorkspacePickerUiState,
    onRetry: () -> Unit,
    emptyText: StringResource,
    row: @Composable (WorkspacePickerFolder) -> Unit,
) {
    val loadError = state.loadError
    when {
        loadError != null -> item(key = "error") {
            Column(Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.Medium)) {
                Text(
                    stringResource(Res.string.workspace_picker_load_failed, loadError),
                    style = MaterialTheme.typography.bodyMedium.forReading(),
                    color = MaterialTheme.colorScheme.error,
                )
                InfinityRetryButton(
                    onClick = onRetry,
                    text = stringResource(Res.string.common_retry),
                    modifier = Modifier.padding(top = InfinitySpacing.Small),
                )
            }
        }
        !state.loading && state.visibleFolders.isEmpty() -> item(key = "empty") {
            Text(
                stringResource(emptyText),
                style = MaterialTheme.typography.bodyMedium.forReading(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = InfinitySpacing.Medium),
            )
        }
        else -> items(state.visibleFolders, key = { it.path.path }) { row(it) }
    }
}

@Composable
internal fun WorkspaceKindIcon(kind: String?) {
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    Icon(
        imageVector = when (kind) {
            WorkspaceEntity.KIND_PROJECT -> Icons.Rounded.Folder
            WorkspaceEntity.KIND_SHARED -> if (isDesktop) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid
            WorkspaceEntity.KIND_LINUX_HOME -> Icons.Rounded.Terminal
            else -> Icons.Rounded.ChatBubbleOutline
        },
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
    )
}
