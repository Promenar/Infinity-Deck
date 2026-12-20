package com.promenar.infinity.voice.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.promenar.infinity.recording.RecordingExportFormat
import com.promenar.infinity.recording.RecordingExportResult
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingUiPlayback
import java.io.File

public sealed interface VoiceAppCommand {
    public data object StartNewRecording : VoiceAppCommand
    public data object ToggleRecording : VoiceAppCommand
    public data object StopRecording : VoiceAppCommand
    public data class OpenSession(val sessionId: String) : VoiceAppCommand
    public data object OpenImportPicker : VoiceAppCommand
    public data class ImportExternalFile(val file: File, val displayName: String? = null) : VoiceAppCommand
    public data object OpenExportCurrent : VoiceAppCommand
    public data object FocusSearch : VoiceAppCommand
    public data object ToggleSidebar : VoiceAppCommand
    public data object OpenSettings : VoiceAppCommand
}

@Immutable
public data class VoiceExportDeliveryRequest(
    val session: RecordingSession,
    val format: RecordingExportFormat,
    val result: RecordingExportResult,
    val shareDirectly: Boolean = false,
)

@Stable
public data class VoicePlatformHost(
    val playback: RecordingUiPlayback,
    val onBeginCapture: (String?) -> Unit,
    val onFinishCapture: () -> Unit,
    val onDiscardCapture: () -> Unit,
    val onPickImportMediaFile: ((File, String?) -> Unit) -> Unit = {},
    val onDeliverExportedFile: (VoiceExportDeliveryRequest) -> Unit = {},
    val onOpenSystemMicrophoneSettings: (() -> Unit)? = null,
    val onAddQuickTile: (() -> Unit)? = null,
    val onPinShortcut: (() -> Unit)? = null,
    val onRequestMicrophonePermission: ((Boolean) -> Unit) -> Unit = { it(true) },
    val isDesktopWindow: Boolean = false,
    val onPickLocalModelFile: ((File, String?) -> Unit) -> Unit = {},
    val onSaveBackupArchive: (stagedFile: File, suggestedFileName: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    val onPickBackupArchiveFile: ((File, String?) -> Unit) -> Unit = {},
)
