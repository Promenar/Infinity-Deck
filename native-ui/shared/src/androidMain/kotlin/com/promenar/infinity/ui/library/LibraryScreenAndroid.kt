package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.recording.recordingIntent
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.rag.RagViewModel

/** Android 兼容入口：保持 4 参数主屏签名，对接 [InfinityApplication] 既有文件、挂载、传输、图谱与录音服务。 */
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
    val ragViewModel: RagViewModel = viewModel(factory = RagViewModel.factory(app))
    val askViewModel: LibraryAskViewModel = viewModel(factory = LibraryAskViewModel.factory(app))
    val collections = remember(app) { DatabaseDocumentCollections(app.database) }
    val kgHost = remember(app) { AndroidLibraryKgActionsHost(app) }
    val clearCache = resolveDefaultClearRemotePreviewCache()
    val startChatInWorkspace = resolveDefaultStartChatInWorkspace()
    val memoryFactory = defaultLibraryMemoryViewModelFactory()
    val kgFactory = defaultLibraryKnowledgeGraphViewModelFactory()
    val openRecording: (String?) -> Unit = remember(context) {
        { sessionId ->
            val intent = recordingIntent(context)
            if (sessionId != null) intent.putExtra("viewSession", sessionId)
            context.startActivity(intent)
        }
    }
    LibraryScreen(
        state = state,
        layout = layout,
        viewModel = viewModel,
        askViewModel = askViewModel,
        workspaceRootUuid = ragViewModel.workspaceRootUuid,
        collections = collections,
        fileManagerServices = app.fileManagerServices,
        externalFolderManager = app.externalFolderManager,
        sshHostStore = app.sshHostStore,
        workspaceDirectoryBrowser = app.workspaceDirectoryBrowser,
        onNavigateToSecondary = onNavigateToSecondary,
        onOpenSession = onOpenSession,
        kgHost = kgHost,
        onOpenRecording = openRecording,
        remoteTransfers = app.remoteTransferManager,
        remoteCacheStats = app.remotePreviewCache.stats,
        onClearRemotePreviewCache = clearCache,
        onStartChatInWorkspace = startChatInWorkspace,
        memoryViewModelFactory = memoryFactory,
        knowledgeGraphViewModelFactory = kgFactory,
        linuxFilesSlot = null,
    )
}
