package com.promenar.infinity.ui.rag

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.recording.recordingSessionsDirectory

/** Android 兼容工厂：从 [InfinityApplication] 装配文档编辑仓库与录音回写回调。 */
internal actual fun legacyDocEditorViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    val recordingsDir = app.recordingSessionsDirectory()
    return DocEditorViewModel.factoryWithRecordingSync(
        fileOperationRepository = app.fileOperationRepository,
        workspaceRepository = app.workspaceRepository,
        recordingsDir = recordingsDir,
        recordingController = app.recordings,
        pendingIndexCoordinator = app.pendingDocumentIndexCoordinator,
    )
}
