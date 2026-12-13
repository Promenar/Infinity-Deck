package com.promenar.infinity.ui.rag

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.desktop.DesktopRecordingRuntime
import com.promenar.infinity.desktop.DesktopWave3RagLibraryRuntime
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.PlatformPaths

internal actual fun legacyDocEditorViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 DocEditorViewModel.factory(fileOperationRepository, workspaceRepository, runtime, ...) 装配")

/** Desktop 装配工厂：接入 [DesktopWave3RagLibraryRuntime] 索引协调器与可选录音回写。 */
internal fun DocEditorViewModel.Companion.factory(
    fileOperationRepository: IFileOperationRepository,
    workspaceRepository: IWorkspaceRepository,
    runtime: DesktopWave3RagLibraryRuntime,
    paths: PlatformPaths? = null,
    recordingRuntime: DesktopRecordingRuntime? = null,
): ViewModelProvider.Factory = if (paths != null && recordingRuntime != null) {
    factoryWithRecordingSync(
        fileOperationRepository = fileOperationRepository,
        workspaceRepository = workspaceRepository,
        recordingsDir = paths.recordingsDir.canonicalFile,
        recordingController = recordingRuntime.controller,
        pendingIndexCoordinator = runtime.pendingDocumentIndexCoordinator,
    )
} else {
    factory(
        fileOperationRepository = fileOperationRepository,
        workspaceRepository = workspaceRepository,
        pendingIndexCoordinator = runtime.pendingDocumentIndexCoordinator,
    )
}
