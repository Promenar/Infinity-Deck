package com.promenar.infinity.desktop.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.navigation.LibraryPageKeys
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.recording.RecordingDesktopEntry
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.library.LibraryLayout
import com.promenar.infinity.ui.library.LibraryScreen
import com.promenar.infinity.ui.rag.DocEditorScreen
import com.promenar.infinity.ui.rag.DocEditorViewModel
import com.promenar.infinity.ui.rag.KnowledgeGraphScreen
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import com.promenar.infinity.ui.rag.factory
import com.promenar.infinity.ui.remote.DesktopRemotePage
import com.promenar.infinity.ui.remote.RemoteSettingsLink
import com.promenar.infinity.ui.ssh.DesktopSshTerminalScreen
import com.promenar.infinity.ui.story.DesktopTheaterWorkspaceHost
import com.promenar.infinity.ui.sync.CrossDeviceSyncScreen
import com.promenar.infinity.ui.sync.DesktopSyncQrScannerCard
import com.promenar.infinity.ui.sync.RealtimeQrPairingDialog
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.net.URLDecoder

/** 跨工作区整页覆盖目的地（SSH 终端、知识图谱、资料文档详情、文档编辑器、远程面板）。 */
sealed interface DesktopFullPaneDestination {
    data class SshTerminal(val alias: String) : DesktopFullPaneDestination
    data class KnowledgeGraph(val query: String?) : DesktopFullPaneDestination
    data class LibraryDocument(val documentId: String) : DesktopFullPaneDestination
    data class DocEditor(val workspaceRootUuid: String, val docId: String) : DesktopFullPaneDestination
    data class RemotePage(val sessionId: String) : DesktopFullPaneDestination
}

/** 解析共享路由字符串中的整页目的地；若非整页路由则返回 null（由设置页或对话页处理）。 */
fun parseDesktopFullPaneRoute(route: String): DesktopFullPaneDestination? {
    val clean = route.trim()
    return when {
        clean.startsWith("ssh_terminal/") -> {
            val alias = decodeRoutePart(clean.removePrefix("ssh_terminal/"))
            DesktopFullPaneDestination.SshTerminal(alias)
        }
        clean == NavDestinations.KNOWLEDGE_GRAPH -> DesktopFullPaneDestination.KnowledgeGraph(null)
        clean.startsWith("knowledge_graph?") -> {
            val query = clean.substringAfter("query=", "").takeIf { it.isNotBlank() }?.let(::decodeRoutePart)
            DesktopFullPaneDestination.KnowledgeGraph(query)
        }
        clean.startsWith("library_document/") -> {
            val docId = decodeRoutePart(clean.removePrefix("library_document/"))
            DesktopFullPaneDestination.LibraryDocument(docId)
        }
        clean.startsWith("doc_editor/") -> {
            val rest = clean.removePrefix("doc_editor/")
            val parts = rest.split('/', limit = 2)
            if (parts.size == 2) {
                DesktopFullPaneDestination.DocEditor(
                    workspaceRootUuid = decodeRoutePart(parts[0]),
                    docId = decodeRoutePart(parts[1]),
                )
            } else null
        }
        else -> null
    }
}

private fun decodeRoutePart(raw: String): String =
    runCatching { URLDecoder.decode(raw, Charsets.UTF_8.name()) }.getOrDefault(raw)

/** 切换到资料库内的「长期记忆」根分区（供设置页“在资料中管理”回调）。 */
fun openDesktopLibraryMemoryRoot(mainTabsState: MainTabsState) {
    mainTabsState.openLibraryRoot(LibraryPageKeys.MEMORY)
}

/**
 * macOS 桌面端「剧场（Tab 2）」生产总装宿主：
 * 直接挂载真实 24 文件剧场总装 [DesktopTheaterWorkspaceHost]，并响应外部 ⌘K 房间直达切换。
 */
@Composable
fun DesktopTheaterHost(
    graph: DesktopAppGraph,
    initialRoomId: String? = null,
    selectedRoomRequest: Pair<String, Int>? = null,
    onOpenDefaultModels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeRoomId = selectedRoomRequest?.first ?: initialRoomId
    val roomRevision = selectedRoomRequest?.second ?: 0
    key(graph.paths.dataDir.path, roomRevision) {
        DesktopTheaterWorkspaceHost(
            graph = graph,
            initialRoomId = activeRoomId,
            onOpenDefaultModels = onOpenDefaultModels,
            modifier = modifier,
        )
    }
}

/**
 * macOS 桌面端「资料（Tab 3）」生产总装宿主：
 * 宽屏以 `LibraryLayout.TwoPane(railWidth = 0.dp, expansion)` 承载 4 大 Finder 分组、问资料 RAG、
 * 知识图谱、长期记忆、片段、SFTP 挂载与传输管理；窄窗口退化为单页栈；录音入口无缝直达共享离线录音工作台。
 */
@Composable
fun DesktopLibraryHost(
    graph: DesktopAppGraph,
    mainTabsState: MainTabsState,
    onNavigateToSecondary: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenRecording: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalDesktopReduceMotion.current
    val libraryExpansion = remember(mainTabsState) { Animatable(if (mainTabsState.libraryExpanded) 1f else 0f) }
    LaunchedEffect(mainTabsState.libraryExpanded, reduceMotion) {
        val target = if (mainTabsState.libraryExpanded) 1f else 0f
        if (reduceMotion) {
            libraryExpansion.snapTo(target)
        } else {
            libraryExpansion.animateTo(
                targetValue = target,
                animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
            )
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = if (maxWidth >= 700.dp && maxHeight >= 480.dp) {
            LibraryLayout.TwoPane(railWidth = 0.dp, expansion = libraryExpansion)
        } else {
            LibraryLayout.Single
        }
        LibraryScreen(
            graph = graph,
            state = mainTabsState,
            layout = layout,
            onNavigateToSecondary = onNavigateToSecondary,
            onOpenSession = onOpenSession,
            onOpenRecording = onOpenRecording,
        )
    }
}

/**
 * macOS 桌面端「离线录音（⌘5 / 资料页录音入口）」生产总装宿主：
 * 直接挂载真实 10 屏共享 [RecordingDesktopEntry]，连接 [DesktopAppGraph.recordingRuntime]。
 */
@Composable
fun DesktopRecordingHost(
    graph: DesktopAppGraph,
    incomingDocumentId: String? = null,
    incomingRevision: Int = 0,
    onBack: () -> Unit = {},
    onOpenDefaultModels: () -> Unit = {},
) {
    val noticeController = LocalInfinityNoticeController.current
    RecordingDesktopEntry(
        runtime = graph.recordingRuntime,
        onBack = onBack,
        onQuickModels = onOpenDefaultModels,
        onLocalModels = onOpenDefaultModels,
        incomingDocument = incomingDocumentId,
        incomingRevision = incomingRevision,
        onNotice = { message -> noticeController?.show(InfinityNoticeSeverity.INFO, message) },
    )
}

/**
 * macOS 桌面端「跨设备同步（`--workspace sync` / ⌘K 直达入口）」生产总装宿主：
 * 直接挂载真实共享 [CrossDeviceSyncScreen]，连接 [DesktopAppGraph.syncSessionController]。
 */
@Composable
fun DesktopCrossDeviceSyncHost(
    graph: DesktopAppGraph,
    onBack: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxSize()) {
            CrossDeviceSyncScreen(
                controller = graph.syncSessionController,
                onNavigateBack = onBack,
                realtimeCoordinator = graph.realtimeSyncCoordinator,
                scannerContent = { invalidHint, onQrScanned ->
                    DesktopSyncQrScannerCard(
                        invalidCodeHint = invalidHint,
                        onQrScanned = onQrScanned,
                    )
                },
                onRequestHotspotSend = null,
            )
        }
    }
}

/** 桌面端悬浮监控窗与顶层唤起的局域网实时同步二维码配对弹窗（复用摄像头与图片识别卡片）。 */
@Composable
fun DesktopRealtimeQrPairingDialog(
    graph: DesktopAppGraph,
    onDismiss: () -> Unit,
) {
    RealtimeQrPairingDialog(
        coordinator = graph.realtimeSyncCoordinator,
        scannerContent = { invalidHint, onQrScanned ->
            DesktopSyncQrScannerCard(
                invalidCodeHint = invalidHint,
                onQrScanned = onQrScanned,
            )
        },
        onDismiss = onDismiss,
    )
}

/**
 * 桌面端跨工作区整页覆盖路由宿主（SSH 终端、交互式知识图谱、独立资料文档页、文档编辑器、远程面板）。
 */
@Composable
fun DesktopFullPaneOverlayHost(
    graph: DesktopAppGraph,
    destination: DesktopFullPaneDestination,
    onBack: () -> Unit,
    onOpenSettingsRoute: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenRecording: (String?) -> Unit,
) {
    val graphKey = graph.paths.dataDir.path
    when (destination) {
        is DesktopFullPaneDestination.SshTerminal -> DesktopSshTerminalScreen(
            graph = graph,
            alias = destination.alias,
            onBack = onBack,
            sshRuntime = graph.wave2S2.ssh,
            toolLiveOutputStore = graph.wave2S2.live,
            mountUserPromptHost = false,
        )

        is DesktopFullPaneDestination.KnowledgeGraph -> {
            val kgViewModel: KnowledgeGraphViewModel = viewModel(
                key = "desktop-kg-overlay-$graphKey",
                factory = remember(graph) { KnowledgeGraphViewModel.factory(graph.wave3, graph.database) },
            )
            KnowledgeGraphScreen(
                viewModel = kgViewModel,
                initialQuery = destination.query,
                onNavigateBack = onBack,
                onOpenSession = { sid ->
                    onBack()
                    onOpenSession(sid)
                },
            )
        }

        is DesktopFullPaneDestination.LibraryDocument -> com.promenar.infinity.ui.library.LibraryDocumentRoute(
            graph = graph,
            documentId = destination.documentId,
            onBack = onBack,
            onNavigateToSecondary = { route ->
                onBack()
                onOpenSettingsRoute(route)
            },
            onOpenSession = { sid ->
                onBack()
                onOpenSession(sid)
            },
            onOpenRecording = { docId ->
                onBack()
                onOpenRecording(docId)
            },
        )

        is DesktopFullPaneDestination.DocEditor -> {
            val docEditorViewModel: DocEditorViewModel = viewModel(
                key = "desktop-doc-editor-$graphKey-${destination.workspaceRootUuid}-${destination.docId}",
                factory = remember(graph) {
                    DocEditorViewModel.factory(
                        fileOperationRepository = graph.fileOperationRepository,
                        workspaceRepository = graph.indexedWorkspace,
                        runtime = graph.wave3,
                        paths = graph.platformPaths,
                        recordingRuntime = graph.recordingRuntime,
                    )
                },
            )
            DocEditorScreen(
                workspaceRootUuid = destination.workspaceRootUuid,
                docId = destination.docId,
                viewModel = docEditorViewModel,
                onNavigateBack = onBack,
            )
        }

        is DesktopFullPaneDestination.RemotePage -> DesktopRemotePage(
            graph = graph,
            sessionId = destination.sessionId,
            onBack = onBack,
            onOpenSettings = { link ->
                onBack()
                when (link) {
                    RemoteSettingsLink.BACKGROUND -> onOpenSettingsRoute(NavDestinations.BACKGROUND_ACTIVITY)
                    RemoteSettingsLink.LINUX,
                    RemoteSettingsLink.TERMUX,
                    RemoteSettingsLink.BUILT_IN_PROXY,
                    -> onOpenSettingsRoute(NavDestinations.SSH_CONFIG)
                }
            },
            onOpenBackgroundJobs = {
                onBack()
                onOpenSettingsRoute(NavDestinations.BACKGROUND_ACTIVITY)
            },
            sshRuntime = graph.wave2S2.ssh,
            toolLiveOutputStore = graph.wave2S2.live,
        )
    }
}
