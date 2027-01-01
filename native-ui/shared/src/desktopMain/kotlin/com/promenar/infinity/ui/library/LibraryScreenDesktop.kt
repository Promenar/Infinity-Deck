package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.recording.RecordingDesktopEntry
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.memory.factory
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import com.promenar.infinity.ui.rag.RagWorkspaceProvisioner
import com.promenar.infinity.ui.rag.factory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * macOS / Desktop 资料库主工作台入口：
 * 完整承载四分组 Finder 导航、宽屏双栏工作台、问资料、长期记忆、知识图谱、
 * 本地/SFTP 远程挂载与断点续传传输管理；未提供外部录音路由时直接切换至共享离线录音页。
 */
@Composable
fun LibraryScreen(
    graph: DesktopAppGraph,
    state: MainTabsState,
    layout: LibraryLayout,
    onNavigateToSecondary: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenRecording: ((String?) -> Unit)? = null,
) {
    val runtime = rememberSharedOrCreateDesktopLibraryRuntime(graph)
    val noticeController = LocalInfinityNoticeController.current
    var recordingOpen by rememberSaveable { mutableStateOf(false) }
    var recordingDocId by rememberSaveable { mutableStateOf<String?>(null) }
    var recordingRevision by rememberSaveable { mutableIntStateOf(0) }

    val handleOpenRecording: (String?) -> Unit = remember(onOpenRecording) {
        { docId ->
            if (onOpenRecording != null) {
                onOpenRecording(docId)
            } else {
                recordingDocId = docId
                recordingRevision++
                recordingOpen = true
            }
        }
    }

    val viewModel: LibraryViewModel = viewModel(
        key = "desktop-library-vm",
        factory = LibraryViewModel.factory(runtime),
    )
    // 资料库主屏仅需全局知识库根 UUID，直接经轻量 RagWorkspaceProvisioner 在 IO 线程获取，避免整套实例化 RagViewModel。
    val workspaceRootUuid = remember(graph) { MutableStateFlow<String?>(null) }
    LaunchedEffect(graph) {
        val root = runCatching {
            RagWorkspaceProvisioner(
                filesDir = graph.platformPaths.filesDir,
                database = graph.database,
                workspaceRepository = graph.indexedWorkspace,
            ).ensureRoot()
        }.getOrNull()
        if (root != null) {
            workspaceRootUuid.value = root.uuid
        }
    }
    val askViewModel: LibraryAskViewModel = viewModel(
        key = "desktop-library-ask-vm",
        factory = LibraryAskViewModel.factory(runtime),
    )
    val collections = remember(graph) { DatabaseDocumentCollections(graph.database) }
    // 非首帧子页与弹窗依赖按需懒构造，避免首次切入资料页同步拉起图谱、缓存与 SSH 服务。
    val lazyServices = remember(graph, runtime) {
        object {
            val memoryFactory by lazy {
                LongTermMemoryViewModel.factory(graph.wave3, graph.database, graph.preferences)
            }
            val kgFactory by lazy {
                KnowledgeGraphViewModel.factory(graph.wave3, graph.database)
            }
        }
    }
    val remoteTransfers by produceState<RemoteTransferController?>(initialValue = null, key1 = runtime) {
        value = withContext(Dispatchers.IO) { runtime.remoteTransferController }
    }
    val clearCache: suspend () -> Unit = remember(runtime) {
        suspend { runtime.remotePreviewCache.clear() }
    }
    val startChat: suspend (String, String) -> String? = remember(runtime) {
        { workspaceId, title -> runtime.startChatInWorkspace(workspaceId, title) }
    }

    CompositionLocalProvider(LocalDesktopLibraryRuntime provides runtime) {
        if (recordingOpen) {
            RecordingDesktopEntry(
                runtime = graph.recordingRuntime,
                onBack = { recordingOpen = false },
                onQuickModels = { onNavigateToSecondary(NavDestinations.DEFAULT_MODELS) },
                onLocalModels = { onNavigateToSecondary(NavDestinations.LOCAL_MODELS) },
                incomingDocument = recordingDocId,
                incomingRevision = recordingRevision,
                onNotice = { message -> noticeController?.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.LIBRARY) },
            )
        } else {
            LibraryScreenLazy(
                state = state,
                layout = layout,
                viewModel = viewModel,
                askViewModel = askViewModel,
                workspaceRootUuid = workspaceRootUuid,
                collections = collections,
                fileManagerServicesProvider = { runtime.fileManagerServices },
                externalFolderManagerProvider = { runtime.externalFolderManager },
                sshHostStoreProvider = { graph.sshHostStore },
                workspaceDirectoryBrowserProvider = { graph.workspaceDirectoryBrowser },
                onNavigateToSecondary = onNavigateToSecondary,
                onOpenSession = onOpenSession,
                kgHostProvider = { runtime.kgActionsHost },
                onOpenRecording = handleOpenRecording,
                remoteTransfers = remoteTransfers,
                remoteCacheStatsProvider = { runtime.remotePreviewCache.stats },
                onClearRemotePreviewCache = clearCache,
                onStartChatInWorkspace = startChat,
                memoryViewModelFactoryProvider = { lazyServices.memoryFactory },
                knowledgeGraphViewModelFactoryProvider = { lazyServices.kgFactory },
                linuxFilesSlot = null,
            )
        }
    }
}
