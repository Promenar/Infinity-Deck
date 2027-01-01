package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.recording.recordingIntent
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** Android 兼容入口：保持 4 参数主屏签名，非首帧服务按需懒构造，避免首帧同步拉起冷单例。 */
@Composable
fun LibraryScreen(
    state: MainTabsState,
    layout: LibraryLayout,
    onNavigateToSecondary: (String) -> Unit,
    onOpenSession: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.factory(app))
    // 资料库主屏仅需全局知识库根 UUID，直接通过轻量 provisioner 在 IO 线程获取，不再实例化整套 RagViewModel。
    val workspaceRootUuid = remember(app) { MutableStateFlow<String?>(null) }
    LaunchedEffect(app) {
        val root = runCatching { app.globalKnowledgeWorkspaceProvisioner.ensureRoot() }.getOrNull()
        if (root != null) {
            workspaceRootUuid.value = root.uuid
        }
    }
    val askViewModel: LibraryAskViewModel = viewModel(factory = LibraryAskViewModel.factory(app))
    val collections = remember(app) { DatabaseDocumentCollections(app.database) }
    val lazyServices = remember(app) {
        object {
            val fileManagerServices by lazy { app.fileManagerServices }
            val externalFolderManager by lazy { app.externalFolderManager }
            val sshHostStore by lazy { app.sshHostStore }
            val workspaceDirectoryBrowser by lazy { app.workspaceDirectoryBrowser }
            val kgHost by lazy { AndroidLibraryKgActionsHost(app) }
            val remoteCacheStats by lazy { app.remotePreviewCache.stats }
            val memoryFactory by lazy { LongTermMemoryViewModel.factory(app) }
            val kgFactory by lazy { KnowledgeGraphViewModel.factory(app) }
        }
    }
    // 远程传输控制器首次构造会读取磁盘日志与缓存目录，延后至 IO 线程就绪以保持首帧零阻塞。
    val remoteTransfers by produceState<RemoteTransferController?>(initialValue = null, key1 = app) {
        value = withContext(Dispatchers.IO) { app.remoteTransferManager }
    }
    val clearCache = resolveDefaultClearRemotePreviewCache()
    val startChatInWorkspace = resolveDefaultStartChatInWorkspace()
    val openRecording: (String?) -> Unit = remember(context) {
        { sessionId ->
            val intent = recordingIntent(context)
            if (sessionId != null) intent.putExtra("viewSession", sessionId)
            context.startActivity(intent)
        }
    }
    LibraryScreenLazy(
        state = state,
        layout = layout,
        viewModel = viewModel,
        askViewModel = askViewModel,
        workspaceRootUuid = workspaceRootUuid,
        collections = collections,
        fileManagerServicesProvider = { lazyServices.fileManagerServices },
        externalFolderManagerProvider = { lazyServices.externalFolderManager },
        sshHostStoreProvider = { lazyServices.sshHostStore },
        workspaceDirectoryBrowserProvider = { lazyServices.workspaceDirectoryBrowser },
        onNavigateToSecondary = onNavigateToSecondary,
        onOpenSession = onOpenSession,
        kgHostProvider = { lazyServices.kgHost },
        onOpenRecording = openRecording,
        remoteTransfers = remoteTransfers,
        remoteCacheStatsProvider = { lazyServices.remoteCacheStats },
        onClearRemotePreviewCache = clearCache,
        onStartChatInWorkspace = startChatInWorkspace,
        memoryViewModelFactoryProvider = { lazyServices.memoryFactory },
        knowledgeGraphViewModelFactoryProvider = { lazyServices.kgFactory },
        linuxFilesSlot = null,
    )
}
