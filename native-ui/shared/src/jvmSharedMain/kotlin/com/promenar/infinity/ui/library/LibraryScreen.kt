@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.data.library.ask.DefaultChunkLocator
import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.RemotePreviewCacheStats
import com.promenar.infinity.data.workspace.CreateFolderResult
import com.promenar.infinity.data.workspace.WorkspaceDirectoryBrowser
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.library.ChunkLocator
import com.promenar.infinity.domain.storage.IExternalFolderManager
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_action_new_project_confirm
import com.promenar.infinity.resources.explorer_action_new_project_created
import com.promenar.infinity.resources.explorer_action_new_project_hint
import com.promenar.infinity.resources.explorer_action_new_project_name
import com.promenar.infinity.resources.explorer_action_new_project_title
import com.promenar.infinity.resources.library_graph_confirm_message
import com.promenar.infinity.resources.library_graph_confirm_model_unknown
import com.promenar.infinity.resources.library_graph_confirm_start
import com.promenar.infinity.resources.library_graph_confirm_title
import com.promenar.infinity.resources.library_notice_clear_done
import com.promenar.infinity.resources.library_notice_clear_failed
import com.promenar.infinity.resources.library_notice_delete_failed
import com.promenar.infinity.resources.library_notice_graph_done
import com.promenar.infinity.resources.library_notice_graph_failed
import com.promenar.infinity.resources.library_notice_import_done
import com.promenar.infinity.resources.library_notice_import_failed
import com.promenar.infinity.resources.library_notice_note_done
import com.promenar.infinity.resources.library_notice_note_failed
import com.promenar.infinity.resources.library_notice_pin_removed
import com.promenar.infinity.resources.library_notice_rebuild_done
import com.promenar.infinity.resources.library_notice_rebuild_failed
import com.promenar.infinity.resources.library_notice_retry_done
import com.promenar.infinity.resources.library_notice_retry_failed
import com.promenar.infinity.resources.library_notice_with_reason
import com.promenar.infinity.resources.library_notice_workspace_action_failed
import com.promenar.infinity.resources.library_notice_workspace_deleted
import com.promenar.infinity.resources.library_notice_workspace_removed
import com.promenar.infinity.resources.library_notice_workspace_renamed
import com.promenar.infinity.resources.library_workspace_referenced_agents
import com.promenar.infinity.resources.library_workspace_referenced_sessions
import com.promenar.infinity.resources.library_workspace_referenced_sessions_agents
import com.promenar.infinity.resources.sftp_mount_notice_permission_updated
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.common.FocusDismissArea
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ReportInfinityNoticeHorizontalClearance
import com.promenar.infinity.ui.hub.HubListPaneWidth
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** 资料页的测试标签（与 UiTags 分开，避免与资源管理器组件的标签段冲突）。 */
object LibraryTags {
    const val SCREEN = "library_screen"
    const val NAV_COLUMN = "library_nav_column"
    const val STRIP = "library_strip"
    const val DIRECTORY = "library_directory"
    const val WORKSPACES = "library_merged_navigation"
    const val ASK_FIELD = "library_ask_field"
    const val CRUMB = "library_crumb"
    const val EXPAND = "library_expand"
    const val COLLECTION_STRIP = "library_collection_strip"
    const val COLLECTION_STRIP_SETTINGS = "library_collection_strip_settings"
    const val COLLECTION_STRIP_EXTRACT = "library_collection_strip_extract"
    fun navItem(key: String) = "library_nav_$key"
    fun page(key: String) = "library_page_$key"
}

/** 资料页的布局：外屏与窄窗口单页栈；内屏两列，可展开。 */
sealed interface LibraryLayout {
    data object Single : LibraryLayout

    /** [railWidth] 为导航轨（含安全区）宽度；[expansion] 0 为两列，1 为展开，由主标签页与导航轨共用。 */
    class TwoPane(val railWidth: Dp, val expansion: Animatable<Float, AnimationVector1D>) : LibraryLayout
}

/** 资料页的页面层级操作：内屏两列时根页面由左列决定，页内推入；外屏单列时空栈即资料首页。 */
@Stable
internal class LibraryNavigator(
    private val state: MainTabsState,
    val twoPane: Boolean,
    val combinedRail: Boolean = false,
) {
    val stack: List<String> get() = if (twoPane) twoPaneStack(state.libraryStack) else state.libraryStack
    val expanded: Boolean get() = twoPane && state.libraryExpanded

    val inlineSearch: Boolean get() = !twoPane || (combinedRail && expanded)

    fun selectWorkspace(tab: AppTab) = state.selectTab(tab)

    fun openRoot(key: String) = state.openLibraryRoot(key)

    fun push(key: String) {
        if (twoPane && state.libraryStack.isEmpty()) state.openLibraryRoot(LibraryPageKeys.OVERVIEW)
        state.pushLibrary(key)
    }

    /** 打开左列级别的分区：内屏替换根页面（左列高亮随之变化），外屏在首页上推入。 */
    fun openSection(key: String) = if (twoPane) openRoot(key) else push(key)

    fun back(): Boolean = state.popLibrary(keepRoot = twoPane)

    /** 回到当前层级中的第 [depth] 层（0 为根页面）。 */
    fun backTo(depth: Int) {
        while (stack.size > depth + 1 && back()) Unit
    }

    fun dropAsk() = state.dropLibraryFrom(LibraryPageKeys.ASK)

    fun toggleExpanded() = state.toggleLibraryExpanded()

    /** 系统返回：先弹出页内层级，再还原两列；都不需要时交给页签级处理。 */
    val handlesBack: Boolean get() = (if (twoPane) state.libraryStack.size > 1 else state.libraryStack.isNotEmpty()) || expanded

    fun handleBack() {
        if (!back()) state.collapseLibrary()
    }
}

/** 资料库跨端主入口：显式注入全部视图模型与存储/图谱/远程服务，Android 与 Desktop 各自提供轻量兼容装配壳。 */
@Composable
fun LibraryScreen(
    state: MainTabsState,
    layout: LibraryLayout,
    viewModel: LibraryViewModel,
    askViewModel: LibraryAskViewModel,
    workspaceRootUuid: StateFlow<String?>,
    collections: LibraryDocumentCollections,
    fileManagerServices: FileManagerServices,
    externalFolderManager: IExternalFolderManager,
    sshHostStore: SshHostStore,
    workspaceDirectoryBrowser: WorkspaceDirectoryBrowser,
    onNavigateToSecondary: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    kgHost: LibraryKgActionsHost? = null,
    onOpenRecording: ((String?) -> Unit)? = null,
    remoteTransfers: RemoteTransferController? = null,
    remoteCacheStats: StateFlow<RemotePreviewCacheStats>? = null,
    onClearRemotePreviewCache: (suspend () -> Unit)? = null,
    onStartChatInWorkspace: (suspend (workspaceId: String, title: String) -> String?)? = null,
    memoryViewModelFactory: ViewModelProvider.Factory? = null,
    knowledgeGraphViewModelFactory: ViewModelProvider.Factory? = null,
    linuxFilesSlot: (@Composable () -> Unit)? = null,
) {
    var mountsOpen by rememberSaveable { mutableStateOf(false) }
    var newProjectOpen by rememberSaveable { mutableStateOf(false) }
    var sftpAddOpen by rememberSaveable { mutableStateOf(false) }
    var editingSftpMountId by rememberSaveable { mutableStateOf<String?>(null) }
    val noticeController = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    val libraryMounts by remember(externalFolderManager) {
        externalFolderManager.observeMounts(ExternalMountPaths.LIBRARY_SCOPE)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    LibraryScreenContent(
        state = state,
        layout = layout,
        viewModel = viewModel,
        askViewModel = askViewModel,
        workspaceRootUuid = workspaceRootUuid,
        collections = collections,
        onNavigateToSecondary = onNavigateToSecondary,
        onOpenSession = onOpenSession,
        onNewProject = { newProjectOpen = true },
        onManageMounts = { mountsOpen = true },
        onAddRemoteMount = {
            editingSftpMountId = null
            sftpAddOpen = true
        },
        onEditSftpMount = { mountId ->
            sftpAddOpen = false
            editingSftpMountId = mountId
        },
        remoteTransfers = remoteTransfers,
        remoteCacheStats = remoteCacheStats,
        fileManagerServices = fileManagerServices,
        kgHost = kgHost,
        onOpenRecording = onOpenRecording,
        onClearRemotePreviewCache = onClearRemotePreviewCache,
        onStartChatInWorkspace = onStartChatInWorkspace,
        memoryViewModelFactory = memoryViewModelFactory,
        knowledgeGraphViewModelFactory = knowledgeGraphViewModelFactory,
        linuxFilesSlot = linuxFilesSlot,
    )
    if (newProjectOpen) {
        val twoPane = layout is LibraryLayout.TwoPane
        val projectNavigator = remember(state, twoPane) { LibraryNavigator(state, twoPane) }
        var projectName by rememberSaveable { mutableStateOf("") }
        InfinityConfirmDialog(
            title = stringResource(Res.string.explorer_action_new_project_title),
            message = "",
            confirmText = stringResource(Res.string.explorer_action_new_project_confirm),
            confirmEnabled = projectName.isNotBlank(),
            onCancel = { newProjectOpen = false },
            onConfirm = {
                val raw = projectName.trim()
                newProjectOpen = false
                scope.launch {
                    try {
                        when (val created = workspaceDirectoryBrowser.createProject(raw)) {
                            is CreateFolderResult.Created -> {
                                val entity = workspaceDirectoryBrowser.registerProject(created.folder.name)
                                noticeController?.show(
                                    InfinityNoticeSeverity.SUCCESS,
                                    getString(Res.string.explorer_action_new_project_created, entity.displayName),
                                    source = InfinityNoticeSource.LIBRARY,
                                )
                                projectNavigator.openSection(LibraryPageKeys.browse(FileRef("workspace:${entity.id}", "/")))
                            }
                            is CreateFolderResult.Rejected -> {
                                noticeController?.show(
                                    InfinityNoticeSeverity.WARNING,
                                    created.error.name,
                                    source = InfinityNoticeSource.LIBRARY,
                                )
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        noticeController?.show(InfinityNoticeSeverity.ERROR, error.message ?: raw, source = InfinityNoticeSource.LIBRARY)
                    }
                }
            },
        ) {
            InfinityTextField(
                value = projectName,
                onValueChange = { projectName = it },
                label = { Text(stringResource(Res.string.explorer_action_new_project_name)) },
                placeholder = { Text(stringResource(Res.string.explorer_action_new_project_hint)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (mountsOpen) {
        LibraryMountsSheet(
            manager = externalFolderManager,
            onDismiss = { mountsOpen = false },
        )
    }
    val editingMount = editingSftpMountId?.let { id -> libraryMounts.firstOrNull { it.id == id } }
    if (sftpAddOpen || editingMount != null) {
        val twoPane = layout is LibraryLayout.TwoPane
        val mountNavigator = remember(state, twoPane) { LibraryNavigator(state, twoPane) }
        val removeAction: (() -> Unit)? = if (editingMount != null) {
            {
                val locationId = "external:${editingMount.id}"
                viewModel.removeExternalMount(editingMount.id) {
                    val current = mountNavigator.stack.lastOrNull()?.let(LibraryPageKeys::parse)
                    if (current is LibraryPage.Browse && current.ref.locationId == locationId) {
                        if (!mountNavigator.back()) mountNavigator.openRoot(LibraryPageKeys.OVERVIEW)
                    }
                }
            }
        } else {
            null
        }
        SftpMountSheet(
            sshHostStore = sshHostStore,
            externalFolderManager = externalFolderManager,
            editingMount = editingMount,
            existingAliases = libraryMounts.map { it.alias },
            onOpenSshSettings = { onNavigateToSecondary(NavDestinations.SSH_CONFIG) },
            onRemove = removeAction,
            onDismiss = {
                sftpAddOpen = false
                editingSftpMountId = null
            },
        )
    }
}

/**
 * 资料页本体：两列或单页栈、问资料、提示与图谱用量确认。数据全部来自传入的 ViewModel，
 * 视觉实验室用假数据构造同样的 ViewModel 复用本页。[workspaceRootUuid] 为存储空间根目录，文档页的编辑入口用它。
 */
@Composable
internal fun LibraryScreenContent(
    state: MainTabsState,
    layout: LibraryLayout,
    viewModel: LibraryViewModel,
    askViewModel: LibraryAskViewModel,
    workspaceRootUuid: StateFlow<String?>,
    collections: LibraryDocumentCollections,
    onNavigateToSecondary: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onNewProject: (() -> Unit)? = null,
    onManageMounts: () -> Unit,
    onAddRemoteMount: () -> Unit = {},
    onEditSftpMount: (String) -> Unit = {},
    remoteTransfers: RemoteTransferController? = null,
    remoteCacheStats: StateFlow<RemotePreviewCacheStats>? = null,
    fileManagerServices: FileManagerServices? = null,
    kgHost: LibraryKgActionsHost? = null,
    onOpenRecording: ((String?) -> Unit)? = null,
    onClearRemotePreviewCache: (suspend () -> Unit)? = null,
    onStartChatInWorkspace: (suspend (workspaceId: String, title: String) -> String?)? = null,
    memoryViewModelFactory: ViewModelProvider.Factory? = null,
    knowledgeGraphViewModelFactory: ViewModelProvider.Factory? = null,
    linuxFilesSlot: (@Composable () -> Unit)? = null,
) {
    val twoPane = layout is LibraryLayout.TwoPane
    val combinedRail = twoPane && !LocalPlatformCapabilities.current.isDesktop
    val navigator = remember(state, twoPane, combinedRail) { LibraryNavigator(state, twoPane, combinedRail) }
    val locationActions = rememberLibraryLocationActions(viewModel, navigator, onEditSftpMount = onEditSftpMount)
    val askState by askViewModel.state.collectAsStateWithLifecycle()
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    val launchImportFiles = rememberLibraryImportPicker { uris ->
        viewModel.importToLibrary(uris)
    }
    val addMenu: @Composable () -> Unit = {
        LibraryAddMenu(
            onRecord = { onOpenRecording?.invoke(null) },
            onImport = launchImportFiles,
            onNote = { noteOpen = true },
            onNewProject = onNewProject,
            onManageDeviceStorage = onManageMounts,
            onAddRemoteHost = onAddRemoteMount,
        )
    }
    // 外屏的“文件”中转页在两列里没有对应导航项；展开折叠屏时去掉它，左列才能高亮当前位置。
    LaunchedEffect(twoPane) { if (twoPane) state.normalizeLibraryForTwoPane() }

    // 问资料：有查询时压上结果页；结果页被弹出（返回或点路径条上级）即清空查询与结果。
    val askInStack = LibraryPageKeys.ASK in navigator.stack
    val ask = remember(askViewModel, navigator) {
        val focusOnEnter = mutableStateOf(false)
        LibraryAsk(
            onQueryChange = { text ->
                askViewModel.onQueryChange(text)
                when (libraryAskNavigation(!navigator.inlineSearch, text, LibraryPageKeys.ASK in navigator.stack)) {
                    LibraryAskNavigation.OPEN -> navigator.push(LibraryPageKeys.ASK)
                    LibraryAskNavigation.CLOSE -> navigator.dropAsk()
                    LibraryAskNavigation.STAY -> Unit
                }
            },
            onSearch = {
                if (askViewModel.state.value.query.isNotBlank()) {
                    if (LibraryPageKeys.ASK !in navigator.stack) navigator.push(LibraryPageKeys.ASK)
                    askViewModel.submit()
                }
            },
            onOpen = {
                // 手机与合并栏在结果页内输入，桌面沿用常驻目录输入框。
                if (!navigator.inlineSearch) {
                    state.collapseLibrary()
                    focusOnEnter.value = true
                } else if (LibraryPageKeys.ASK !in navigator.stack) {
                    focusOnEnter.value = true
                    navigator.push(LibraryPageKeys.ASK)
                } else if (navigator.combinedRail) {
                    navigator.backTo(navigator.stack.indexOf(LibraryPageKeys.ASK))
                    focusOnEnter.value = true
                }
            },
            focusOnEnter = focusOnEnter,
        )
    }
    LaunchedEffect(askInStack) {
        if (!askInStack && askViewModel.state.value.query.isNotEmpty()) askViewModel.clear()
    }

    BackHandler(enabled = navigator.handlesBack) { navigator.handleBack() }
    LibraryNoticeEffect(viewModel)
    LibraryGraphConfirmDialog(viewModel)
    LibraryLocationActionDialogHost(locationActions)
    if (noteOpen) {
        LibraryNoteDialog(
            onDismiss = { noteOpen = false },
            onSave = { name, text ->
                noteOpen = false
                viewModel.saveNote(name, text)
            },
        )
    }

    val selectedDay = rememberSaveable { mutableStateOf<Long?>(null) }
    val host = LibraryPageHost(
        selectedLibraryDay = selectedDay,
        selectedTimeline = rememberLibraryDayTimeline(viewModel, selectedDay.value),
        viewModel = viewModel,
        workspaceRootUuid = workspaceRootUuid,
        collections = collections,
        navigator = navigator,
        askViewModel = askViewModel,
        askQuery = askState.query,
        ask = ask,
        onNavigateToSecondary = onNavigateToSecondary,
        onOpenSession = onOpenSession,
        chunkLocator = DefaultChunkLocator,
        onManageMounts = onManageMounts,
        onAddRemoteMount = onAddRemoteMount,
        onEditSftpMount = onEditSftpMount,
        remoteTransfers = remoteTransfers,
        remoteCacheStats = remoteCacheStats,
        locationActions = locationActions,
        fileManagerServices = fileManagerServices,
        kgHost = kgHost,
        onOpenRecording = onOpenRecording,
        onClearRemotePreviewCache = onClearRemotePreviewCache,
        onStartChatInWorkspace = onStartChatInWorkspace,
        memoryViewModelFactory = memoryViewModelFactory,
        knowledgeGraphViewModelFactory = knowledgeGraphViewModelFactory,
        linuxFilesSlot = linuxFilesSlot,
    )

    LibrarySurface(Modifier.testTag(LibraryTags.SCREEN)) {
        FocusDismissArea(Modifier.fillMaxSize()) { area ->
            Box(area) {
                when (layout) {
                    LibraryLayout.Single -> LibrarySingleLayout(host, addMenu)
                    is LibraryLayout.TwoPane -> LibraryTwoPaneLayout(host, layout, addMenu)
                }
            }
        }
    }
}

/**
 * 资料页的整页外壳：铺满底色并提供内容色。页头标题与点按反馈都取内容色绘制，
 * 裸 Box 下内容色默认黑色，在深色主题里看不见。视觉实验室的资料版本复用同一外壳。
 */
@Composable
internal fun LibrarySurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize(), content = content)
}

/**
 * 问资料输入的回调集合，左列、外屏首页与结果页共用。
 * [onOpen] 在外屏首页输入框获得焦点时进入结果页；[focusOnEnter] 让结果页的输入框接过焦点，键盘不收起。
 */
@Stable
internal class LibraryAsk(
    val onQueryChange: (String) -> Unit,
    val onSearch: () -> Unit,
    val onOpen: () -> Unit = {},
    val focusOnEnter: MutableState<Boolean> = mutableStateOf(false),
)

internal enum class LibraryAskNavigation { OPEN, CLOSE, STAY }

/**
 * 输入变化时结果页是否开合。[twoPane] 表示输入框常驻左列，结果页随输入在右列开合；
 * 外屏的输入框就在结果页里，输入期间换页会让输入框离开组合、键盘收起并打断输入法组字，
 * 所以外屏只在输入框获得焦点时进入结果页，清空文字也留在结果页，返回才离开。
 */
internal fun libraryAskNavigation(twoPane: Boolean, text: String, askInStack: Boolean): LibraryAskNavigation = when {
    !twoPane -> LibraryAskNavigation.STAY
    text.isNotBlank() && !askInStack -> LibraryAskNavigation.OPEN
    text.isBlank() && askInStack -> LibraryAskNavigation.CLOSE
    else -> LibraryAskNavigation.STAY
}

/** 各页面需要的依赖与回调。 */
@Stable
internal class LibraryPageHost(
    val selectedLibraryDay: MutableState<Long?> = mutableStateOf(null),
    val selectedTimeline: StateFlow<LibraryTimeline?>? = null,
    val viewModel: LibraryViewModel,
    /** 存储空间根目录 uuid；未就绪为 null，文档页此时不显示编辑入口。 */
    val workspaceRootUuid: StateFlow<String?>,
    /** 文档页的所属合集与合集归属。 */
    val collections: LibraryDocumentCollections,
    val askViewModel: LibraryAskViewModel,
    val navigator: LibraryNavigator,
    val askQuery: String,
    val ask: LibraryAsk,
    val onNavigateToSecondary: (String) -> Unit,
    val onOpenSession: (String) -> Unit,
    /** 在正文中定位分块；来自数据层的默认实现。 */
    val chunkLocator: ChunkLocator,
    /** 从对话引用打开的文档页要定位的段落；资料页内导航为 null。 */
    val locateRequest: DocumentLocateRequest? = null,
    /** 打开资料页级本机挂载目录的管理面板。 */
    val onManageMounts: () -> Unit = {},
    /** 打开添加 SFTP 远程目录面板。 */
    val onAddRemoteMount: () -> Unit = {},
    /** 打开编辑已有 SFTP 远程目录面板。 */
    val onEditSftpMount: (String) -> Unit = {},
    /** 全局远程传输队列控制器。 */
    val remoteTransfers: RemoteTransferController? = null,
    /** 全局远程预览 LRU 缓存统计流。 */
    val remoteCacheStats: StateFlow<RemotePreviewCacheStats>? = null,
    /** 资料页位置与快捷固定管理动作（长按菜单与目录页右上角共用）。 */
    val locationActions: LibraryLocationActions? = null,
    /** 跨端资源管理器文件服务（未传时由平台默认桥接兜底）。 */
    val fileManagerServices: FileManagerServices? = null,
    /** 跨端图谱批量抽取与合集设置宿主（未传时由平台默认桥接兜底）。 */
    val kgHost: LibraryKgActionsHost? = null,
    /** 录音入口槽位回调：sessionId 为 null 时打开录音页，非 null 时回放对应录音文档。 */
    val onOpenRecording: ((String?) -> Unit)? = null,
    /** 清理远程预览缓存的挂起动作（未传时由平台默认桥接兜底）。 */
    val onClearRemotePreviewCache: (suspend () -> Unit)? = null,
    /** 在当前工作区发起新对话并返回新会话 ID（未传时由平台默认桥接兜底）。 */
    val onStartChatInWorkspace: (suspend (workspaceId: String, title: String) -> String?)? = null,
    /** 资料库内嵌长期记忆页的 ViewModel 工厂。 */
    val memoryViewModelFactory: ViewModelProvider.Factory? = null,
    /** 资料库内嵌知识图谱页的 ViewModel 工厂。 */
    val knowledgeGraphViewModelFactory: ViewModelProvider.Factory? = null,
    /** 可选 Linux 文件视图槽位（仅在 `supportsLocalLinuxRuntime` 为真时生效）。 */
    val linuxFilesSlot: (@Composable () -> Unit)? = null,
)

@Composable
private fun LibrarySingleLayout(host: LibraryPageHost, addMenu: @Composable () -> Unit) {
    val stack = host.navigator.stack
    // 与设置页、首页的二级页面相同的视差推入；空栈即资料首页。
    InfinityPageStack(
        pages = stack,
        popped = stack.takeIf { it.isNotEmpty() }?.dropLast(1),
        onPop = { host.navigator.back() },
        modifier = Modifier.fillMaxSize(),
    ) { pages ->
        val key = pages.lastOrNull()
        if (key == null) {
            LibraryHome(host, addMenu)
        } else {
            LibraryPageContent(
                page = LibraryPageKeys.parse(key),
                host = host,
                leading = LibraryLeading.Back(onBack = { host.navigator.back() }),
                trail = null,
            )
        }
    }
}

@Composable
private fun LibraryTwoPaneLayout(host: LibraryPageHost, layout: LibraryLayout.TwoPane, addMenu: @Composable () -> Unit) {
    val navigator = host.navigator
    val expansion = layout.expansion
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val listStart = layout.railWidth
        val twoPaneContentStart = layout.railWidth + HubListPaneWidth
        val stripWidth = libraryExpandedInset(desktop = !navigator.combinedRail, railWidth = layout.railWidth)
        val shift = twoPaneContentStart - stripWidth

        // 左列：随导航轨一起左移推出，展开后不再参与布局与无障碍。
        if (expansion.value < 1f) {
            Box(
                Modifier
                    .width(HubListPaneWidth)
                    .fillMaxHeight()
                    .offset { IntOffset((listStart - shift * expansion.value).roundToPx(), 0) }
                    .graphicsLayer { alpha = 1f - expansion.value },
            ) {
                LibraryNavColumn(host, addMenu)
            }
        }
        // 展开后的图标条：直接切换分区并保持展开。
        if (expansion.value > 0f) {
            Box(
                Modifier
                    .width(stripWidth)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = expansion.value },
            ) {
                if (navigator.combinedRail) LibraryMergedStrip(host) else LibraryStrip(host)
            }
        }
        val contentStart = lerp(twoPaneContentStart.value, stripWidth.value, expansion.value).dp
        ReportInfinityNoticeHorizontalClearance(startOffset = contentStart, enabled = true)
        val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        Box(
            Modifier
                .offset { IntOffset(contentStart.roundToPx(), 0) }
                .width((windowWidth - contentStart).coerceAtLeast(0.dp))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.background)
                .drawWithContent {
                    drawContent()
                    drawLine(divider, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 1.dp.toPx())
                },
        ) {
            val stack = navigator.stack
            // 右列内前进、后退用视差推入，左列切换分区时同级叠化，与设置页两列一致。
            InfinityPageStack(
                pages = stack,
                popped = stack.takeIf { it.size > 1 }?.dropLast(1),
                onPop = { navigator.back() },
                modifier = Modifier.fillMaxSize(),
            ) { pages ->
                if (pages.isEmpty()) return@InfinityPageStack
                LibraryPageContent(
                    page = LibraryPageKeys.parse(pages.last()),
                    host = host,
                    leading = LibraryLeading.Expand(expanded = navigator.expanded, onToggle = navigator::toggleExpanded),
                    trail = pages.takeIf { it.size > 1 }?.let { keys -> LibraryTrail(keys, onGo = navigator::backTo) },
                    actions = {
                        if (expansion.value > 0f && pages.last() == LibraryPageKeys.OVERVIEW) {
                            Row(
                                Modifier.graphicsLayer { alpha = expansion.value },
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            ) {
                                LibraryDashboardTools(host, phone = false)
                                addMenu()
                            }
                        }
                    },
                )
            }
        }
    }
}

/** 页头最左侧：内屏为展开 / 还原，外屏为离开本页。 */
internal sealed interface LibraryLeading {
    data class Expand(val expanded: Boolean, val onToggle: () -> Unit) : LibraryLeading
    data class Back(val onBack: () -> Unit) : LibraryLeading
}

/** 内屏右列的页面层级：[keys] 自根页面到当前页，[onGo] 回到某一层。 */
internal data class LibraryTrail(val keys: List<String>, val onGo: (Int) -> Unit)

/** 抽取知识图谱前的用量确认：模型、窗口数、调用次数与输出上限。 */
@Composable
private fun LibraryGraphConfirmDialog(viewModel: LibraryViewModel) {
    val request by viewModel.graphRequest.collectAsStateWithLifecycle()
    val current = request ?: return
    val estimate = current.estimate
    val model = estimate.modelDisplayName ?: stringResource(Res.string.library_graph_confirm_model_unknown)
    InfinityConfirmDialog(
        title = stringResource(Res.string.library_graph_confirm_title),
        message = stringResource(
            Res.string.library_graph_confirm_message,
            model,
            estimate.calls,
        ),
        confirmText = stringResource(Res.string.library_graph_confirm_start),
        onConfirm = viewModel::confirmGraphExtraction,
        onCancel = viewModel::dismissGraphExtraction,
    )
}

@Composable
private fun LibraryNoticeEffect(viewModel: LibraryViewModel) {
    val noticeController = LocalInfinityNoticeController.current
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val doneTexts = mapOf(
        LibraryNotice.Kind.RETRY to stringResource(Res.string.library_notice_retry_done),
        LibraryNotice.Kind.REBUILD to stringResource(Res.string.library_notice_rebuild_done),
        LibraryNotice.Kind.GRAPH to stringResource(Res.string.library_notice_graph_done),
        LibraryNotice.Kind.IMPORT to stringResource(Res.string.library_notice_import_done),
        LibraryNotice.Kind.NOTE to stringResource(Res.string.library_notice_note_done),
        LibraryNotice.Kind.CLEAR_FRAGMENTS to stringResource(Res.string.library_notice_clear_done),
        LibraryNotice.Kind.WORKSPACE_RENAMED to stringResource(Res.string.library_notice_workspace_renamed),
        LibraryNotice.Kind.WORKSPACE_DELETED to stringResource(Res.string.library_notice_workspace_deleted),
        LibraryNotice.Kind.WORKSPACE_REMOVED to stringResource(Res.string.library_notice_workspace_removed),
        LibraryNotice.Kind.PIN_REMOVED to stringResource(Res.string.library_notice_pin_removed),
        LibraryNotice.Kind.SFTP_PERMISSION_UPDATED to stringResource(Res.string.sftp_mount_notice_permission_updated),
    )
    val failedTexts = mapOf(
        LibraryNotice.Kind.RETRY to stringResource(Res.string.library_notice_retry_failed),
        LibraryNotice.Kind.REBUILD to stringResource(Res.string.library_notice_rebuild_failed),
        LibraryNotice.Kind.GRAPH to stringResource(Res.string.library_notice_graph_failed),
        LibraryNotice.Kind.IMPORT to stringResource(Res.string.library_notice_import_failed),
        LibraryNotice.Kind.NOTE to stringResource(Res.string.library_notice_note_failed),
        LibraryNotice.Kind.CLEAR_FRAGMENTS to stringResource(Res.string.library_notice_clear_failed),
        LibraryNotice.Kind.DELETE_FRAGMENT to stringResource(Res.string.library_notice_delete_failed),
        LibraryNotice.Kind.WORKSPACE_RENAMED to stringResource(Res.string.library_notice_workspace_action_failed),
        LibraryNotice.Kind.WORKSPACE_DELETED to stringResource(Res.string.library_notice_workspace_action_failed),
        LibraryNotice.Kind.WORKSPACE_REMOVED to stringResource(Res.string.library_notice_workspace_action_failed),
        LibraryNotice.Kind.PIN_REMOVED to stringResource(Res.string.library_notice_workspace_action_failed),
        LibraryNotice.Kind.SFTP_PERMISSION_UPDATED to stringResource(Res.string.library_notice_workspace_action_failed),
    )
    LaunchedEffect(notice) {
        val current = notice ?: return@LaunchedEffect
        viewModel.consumeNotice()
        val text = when (current) {
            is LibraryNotice.ActionDone -> doneTexts[current.kind]
            is LibraryNotice.ActionFailed -> {
                val base = failedTexts[current.kind]
                val reason = current.reason?.takeIf { it.isNotBlank() }
                if (base != null && reason != null) {
                    getString(Res.string.library_notice_with_reason, base, reason)
                } else {
                    base
                }
            }
            is LibraryNotice.WorkspaceReferenced -> when {
                current.sessions > 0 && current.agents > 0 -> getString(
                    Res.string.library_workspace_referenced_sessions_agents,
                    current.sessions,
                    current.agents,
                )
                current.sessions > 0 -> getString(Res.string.library_workspace_referenced_sessions, current.sessions)
                else -> getString(Res.string.library_workspace_referenced_agents, current.agents)
            }
        } ?: return@LaunchedEffect
        val severity = when (current) {
            is LibraryNotice.ActionDone -> InfinityNoticeSeverity.SUCCESS
            is LibraryNotice.WorkspaceReferenced -> InfinityNoticeSeverity.WARNING
            is LibraryNotice.ActionFailed -> InfinityNoticeSeverity.ERROR
        }
        noticeController?.show(severity = severity, message = text, source = InfinityNoticeSource.LIBRARY)
    }
}
