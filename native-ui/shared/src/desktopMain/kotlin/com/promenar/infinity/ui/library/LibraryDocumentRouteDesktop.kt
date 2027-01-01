package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.recording.RecordingDesktopEntry
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.memory.factory
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import com.promenar.infinity.ui.rag.RagViewModel
import com.promenar.infinity.ui.rag.factory

/**
 * macOS / Desktop 独立资料文档路由入口：
 * 直连 [DesktopAppGraph] 与 [DesktopLibraryRuntime]；未提供外部录音回调时自动切换至共享离线录音工作台。
 */
@Composable
fun LibraryDocumentRoute(
    graph: DesktopAppGraph,
    documentId: String,
    onBack: () -> Unit,
    onNavigateToSecondary: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenRecording: ((String?) -> Unit)? = null,
) {
    val runtime = rememberSharedOrCreateDesktopLibraryRuntime(graph)
    val noticeController = LocalInfinityNoticeController.current
    var recordingOpen by rememberSaveable(documentId) { mutableStateOf(false) }
    var recordingDocId by rememberSaveable(documentId) { mutableStateOf<String?>(null) }
    var recordingRevision by rememberSaveable(documentId) { mutableIntStateOf(0) }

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
        key = "desktop-library-doc-vm",
        factory = LibraryViewModel.factory(runtime),
    )
    val ragViewModel: RagViewModel = viewModel(
        key = "desktop-library-doc-rag-vm",
        factory = RagViewModel.factory(
            runtime = graph.wave3,
            database = graph.database,
            workspaceRepository = graph.indexedWorkspace,
            fileOperationRepository = graph.fileOperationRepository,
            preferences = graph.preferences,
            filesDir = graph.platformPaths.filesDir,
        ),
    )
    val askViewModel: LibraryAskViewModel = viewModel(
        key = "desktop-library-doc-ask-vm",
        factory = LibraryAskViewModel.factory(runtime),
    )
    val collections = remember(graph) { DatabaseDocumentCollections(graph.database) }
    val memoryFactory = remember(graph) {
        LongTermMemoryViewModel.factory(graph.wave3, graph.database, graph.preferences)
    }
    val kgFactory = remember(graph) {
        KnowledgeGraphViewModel.factory(graph.wave3, graph.database)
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
                onNotice = { message -> noticeController?.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.DOCUMENT) },
            )
        } else {
            LibraryDocumentRoute(
                documentId = documentId,
                viewModel = viewModel,
                askViewModel = askViewModel,
                workspaceRootUuid = ragViewModel.workspaceRootUuid,
                collections = collections,
                onBack = onBack,
                onNavigateToSecondary = onNavigateToSecondary,
                onOpenSession = onOpenSession,
                kgHost = runtime.kgActionsHost,
                onOpenRecording = handleOpenRecording,
                fileManagerServices = runtime.fileManagerServices,
                memoryViewModelFactory = memoryFactory,
                knowledgeGraphViewModelFactory = kgFactory,
            )
        }
    }
}
