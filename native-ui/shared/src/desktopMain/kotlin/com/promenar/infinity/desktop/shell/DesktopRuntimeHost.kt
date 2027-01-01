package com.promenar.infinity.desktop.shell

import androidx.compose.runtime.Composable
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.navigation.LibraryPageKeys
import com.promenar.infinity.ui.library.LocalDesktopLibraryRuntime
import com.promenar.infinity.ui.runtime.Destination
import com.promenar.infinity.ui.runtime.RuntimeHost
import com.promenar.infinity.ui.runtime.RuntimeSources

@Composable
fun DesktopRuntimeHost(
    graph: DesktopAppGraph,
    enabled: Boolean,
    allowPreview: Boolean,
    onSession: (String) -> Unit,
    onSettings: (String) -> Unit,
    onLibrary: (String) -> Unit,
    onRecording: () -> Unit,
    content: @Composable () -> Unit,
) {
    val library = LocalDesktopLibraryRuntime.current
    if (library == null) { content(); return }
    RuntimeHost(
        key = graph, compact = false, enabled = enabled, allowPreview = allowPreview,
        load = {
            RuntimeSources(
                null, graph.generationCoordinator, graph.wave2S2.interactions,
                graph.database.sessionDao(), graph.backgroundJobManager, graph.scheduledTaskController,
                library.remoteTransferController, graph.syncSessionController.state,
                graph.realtimeSyncCoordinator.status, graph.localInferenceEngine, graph.wave3.vectorizationQueue.state,
                graph.realtimeSyncCoordinator, graph.database.mediaGenerationDao(), graph.recordingActivityMonitor.activity,
            )
        },
        navigate = { target, route ->
            when (target) {
                Destination.RECORDING -> onRecording()
                Destination.SESSION -> onSession(route)
                Destination.SETTINGS -> onSettings(route)
                Destination.TRANSFERS -> onLibrary(LibraryPageKeys.TRANSFERS)
                Destination.LIBRARY -> onLibrary(LibraryPageKeys.OVERVIEW)
            }
        },
        content = content,
    )
}
