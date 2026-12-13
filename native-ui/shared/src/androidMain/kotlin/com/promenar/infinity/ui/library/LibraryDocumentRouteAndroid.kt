package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.recording.recordingIntent
import com.promenar.infinity.ui.rag.RagViewModel

/** Android 兼容入口：保持 4 参数路由签名，自动对接 [InfinityApplication] 服务与原生录音页。 */
@Composable
fun LibraryDocumentRoute(
    documentId: String,
    onBack: () -> Unit,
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
    val memoryFactory = defaultLibraryMemoryViewModelFactory()
    val kgFactory = defaultLibraryKnowledgeGraphViewModelFactory()
    val openRecording: (String?) -> Unit = remember(context) {
        { sessionId ->
            val intent = recordingIntent(context)
            if (sessionId != null) intent.putExtra("viewSession", sessionId)
            context.startActivity(intent)
        }
    }
    LibraryDocumentRoute(
        documentId = documentId,
        viewModel = viewModel,
        askViewModel = askViewModel,
        workspaceRootUuid = ragViewModel.workspaceRootUuid,
        collections = collections,
        onBack = onBack,
        onNavigateToSecondary = onNavigateToSecondary,
        onOpenSession = onOpenSession,
        kgHost = kgHost,
        onOpenRecording = openRecording,
        fileManagerServices = app.fileManagerServices,
        memoryViewModelFactory = memoryFactory,
        knowledgeGraphViewModelFactory = kgFactory,
    )
}
