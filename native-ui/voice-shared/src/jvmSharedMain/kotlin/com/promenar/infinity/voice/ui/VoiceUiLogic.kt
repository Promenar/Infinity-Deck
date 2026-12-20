package com.promenar.infinity.voice.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.RecordingExportFormat
import com.promenar.infinity.recording.RecordingExportScope
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.voice.brand.VoiceOnboardingAiMode
import com.promenar.infinity.voice.importing.ExternalAudioImportPipeline
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import java.io.File
import java.util.Calendar
import java.util.TimeZone

@Composable
internal expect fun rememberFallbackVoicePlatformUiActions(dialogTitle: String): PlatformUiActions

/** 主舞台筛选芯片枚举（全部 / 已整理 / 待识别 / 已导入）。 */
public enum class VoiceSessionFilter {
    ALL,
    ORGANIZED,
    PENDING_TRANSCRIPT,
    IMPORTED,
}

/** 搜索命中分类，供匹配结果行展示元数据来源。 */
public enum class VoiceSearchMatchKind {
    NONE,
    TITLE,
    ORGANIZED,
    TRANSCRIPT,
}

/** 日期分组桶（今天 / 昨天 / 更早）。 */
public enum class VoiceDayBucket {
    TODAY,
    YESTERDAY,
    EARLIER,
}

@Immutable
public data class VoiceFilteredSession(
    val session: RecordingSession,
    val isImported: Boolean,
    val matchKind: VoiceSearchMatchKind,
)

/** 判断录音会话是否来自外部音视频导入。 */
public fun isImportedVoiceSession(
    session: RecordingSession,
    importedSessionIds: Set<String>,
): Boolean = session.id in importedSessionIds ||
    ExternalAudioImportFormats.isSupportedFileName(session.title)

/**
 * 纯逻辑会话筛选与全文检索过滤：
 * - 先按 [filter]（全部 / 已整理 / 待识别 / 已导入）过滤；
 * - 再对非空 [query] 匹配标题、整理稿与逐字稿分段（忽略大小写，标题优先级高于整理稿与逐字稿）；
 * - 按创建时间倒序输出稳定列表。
 */
public fun filterVoiceSessions(
    sessions: List<RecordingSession>,
    query: String,
    filter: VoiceSessionFilter,
    importedSessionIds: Set<String> = emptySet(),
): List<VoiceFilteredSession> {
    val normalizedQuery = query.trim()
    return sessions
        .asSequence()
        .sortedByDescending { it.createdAt }
        .mapNotNull { session ->
            val imported = isImportedVoiceSession(session, importedSessionIds)
            val passesFilter = when (filter) {
                VoiceSessionFilter.ALL -> true
                VoiceSessionFilter.ORGANIZED -> session.organized.isNotBlank()
                VoiceSessionFilter.PENDING_TRANSCRIPT ->
                    session.segments.isEmpty() && session.phase != RecordingPhase.Recording
                VoiceSessionFilter.IMPORTED -> imported
            }
            if (!passesFilter) return@mapNotNull null

            val matchKind = if (normalizedQuery.isEmpty()) {
                VoiceSearchMatchKind.NONE
            } else {
                when {
                    session.title.contains(normalizedQuery, ignoreCase = true) ->
                        VoiceSearchMatchKind.TITLE
                    session.organized.contains(normalizedQuery, ignoreCase = true) ->
                        VoiceSearchMatchKind.ORGANIZED
                    session.segments.any { it.text.contains(normalizedQuery, ignoreCase = true) } ->
                        VoiceSearchMatchKind.TRANSCRIPT
                    else -> return@mapNotNull null
                }
            }
            VoiceFilteredSession(
                session = session,
                isImported = imported,
                matchKind = matchKind,
            )
        }
        .toList()
}

/** 按本地时区自然日将时间切分为今天、昨天与更早。 */
public fun resolveVoiceDayBucket(
    sessionEpochMs: Long,
    nowEpochMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): VoiceDayBucket {
    val todayStart = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowEpochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val yesterdayStart = Calendar.getInstance(timeZone).apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis

    return when {
        sessionEpochMs >= todayStart -> VoiceDayBucket.TODAY
        sessionEpochMs >= yesterdayStart -> VoiceDayBucket.YESTERDAY
        else -> VoiceDayBucket.EARLIER
    }
}

public fun groupVoiceSessionsByDayBucket(
    items: List<VoiceFilteredSession>,
    nowEpochMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): Map<VoiceDayBucket, List<VoiceFilteredSession>> {
    val grouped = linkedMapOf<VoiceDayBucket, MutableList<VoiceFilteredSession>>()
    for (item in items) {
        val bucket = resolveVoiceDayBucket(item.session.createdAt, nowEpochMs, timeZone)
        grouped.getOrPut(bucket) { mutableListOf() }.add(item)
    }
    return grouped
}

/** 外部音视频导入候选校验结果。 */
public sealed interface VoiceImportValidationResult {
    public data class Valid(
        val file: File,
        val resolvedDisplayName: String,
        val defaultSessionTitle: String,
        val extension: String,
        val isVideoContainer: Boolean,
        val fileSizeBytes: Long,
    ) : VoiceImportValidationResult

    public data class UnsupportedFormat(
        val resolvedDisplayName: String,
        val extension: String,
    ) : VoiceImportValidationResult

    public data class UnreadableOrEmpty(
        val resolvedDisplayName: String,
    ) : VoiceImportValidationResult
}

public val VOICE_IMPORT_FORMAT_LABELS: List<String> = listOf(
    "MP3",
    "M4A",
    "WAV",
    "AAC",
    "FLAC",
    "MP4",
    "MOV",
)

/**
 * 校验外部音视频导入文件后缀、可读性与默认显示名/会话标题。
 *
 * 当 [requirePhysicalFile] 为 `false` 时仅校验文件名与后缀规则，便于纯内存单元测试与拖放预检。
 */
public fun validateVoiceImportCandidate(
    file: File,
    displayName: String? = null,
    requirePhysicalFile: Boolean = true,
): VoiceImportValidationResult {
    val cleanDisplay = displayName?.trim()?.takeIf(String::isNotEmpty)
        ?: file.name.trim().ifEmpty { "audio" }
    val ext = ExternalAudioImportFormats.extractExtension(cleanDisplay)
        .ifEmpty { ExternalAudioImportFormats.extractExtension(file.name) }

    if (!ExternalAudioImportFormats.isSupportedExtension(ext)) {
        return VoiceImportValidationResult.UnsupportedFormat(
            resolvedDisplayName = cleanDisplay,
            extension = ext,
        )
    }

    if (requirePhysicalFile && (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L)) {
        return VoiceImportValidationResult.UnreadableOrEmpty(resolvedDisplayName = cleanDisplay)
    }

    val titleSource = File(cleanDisplay)
    val defaultTitle = ExternalAudioImportPipeline.resolveDefaultTitle(sourceFile = titleSource)
    return VoiceImportValidationResult.Valid(
        file = file,
        resolvedDisplayName = cleanDisplay,
        defaultSessionTitle = defaultTitle,
        extension = ext,
        isVideoContainer = ExternalAudioImportFormats.isVideoContainer(fileName = cleanDisplay),
        fileSizeBytes = if (file.isFile) file.length() else 0L,
    )
}

/** 导出格式与会话内容状态的有效范围收敛逻辑。 */
public fun isAudioExportFormat(format: RecordingExportFormat): Boolean =
    format == RecordingExportFormat.WAV || format == RecordingExportFormat.M4A

public fun resolveEffectiveVoiceExportScope(
    requestedScope: RecordingExportScope,
    format: RecordingExportFormat,
    hasOrganized: Boolean,
    hasRaw: Boolean,
): RecordingExportScope {
    if (isAudioExportFormat(format)) return RecordingExportScope.RAW_ONLY
    return when (requestedScope) {
        RecordingExportScope.ORGANIZED_ONLY ->
            if (hasOrganized) RecordingExportScope.ORGANIZED_ONLY else RecordingExportScope.RAW_ONLY
        RecordingExportScope.RAW_ONLY ->
            if (hasRaw) RecordingExportScope.RAW_ONLY else RecordingExportScope.ORGANIZED_ONLY
        RecordingExportScope.ORGANIZED_AND_RAW -> when {
            hasOrganized && hasRaw -> RecordingExportScope.ORGANIZED_AND_RAW
            hasOrganized -> RecordingExportScope.ORGANIZED_ONLY
            else -> RecordingExportScope.RAW_ONLY
        }
    }
}

// =====================================================================
// 两步极简引导状态机
// =====================================================================

public enum class VoiceOnboardingStep {
    PREPARE_ENGINE,
    CHOOSE_AI_MODE,
}

@Immutable
public data class VoiceOnboardingFlowState(
    val step: VoiceOnboardingStep = VoiceOnboardingStep.PREPARE_ENGINE,
    val micPermissionGranted: Boolean = false,
    val micPermissionDenied: Boolean = false,
    val offlineDownloadSkipped: Boolean = false,
    val selectedAiMode: VoiceOnboardingAiMode = VoiceOnboardingAiMode.TRANSCRIPT_ONLY,
)

public sealed interface VoiceOnboardingEvent {
    public data class MicrophonePermissionResult(val granted: Boolean) : VoiceOnboardingEvent
    public data object ContinueWithInstalledAsr : VoiceOnboardingEvent
    public data object SkipAsrDownload : VoiceOnboardingEvent
    public data object BackToStep1 : VoiceOnboardingEvent
    public data class SelectAiMode(val mode: VoiceOnboardingAiMode) : VoiceOnboardingEvent
}

public fun canContinueFromOnboardingStep1(asrState: RecordingAsrModelState): Boolean =
    asrState is RecordingAsrModelState.Installed

public fun reduceVoiceOnboardingEvent(
    state: VoiceOnboardingFlowState,
    event: VoiceOnboardingEvent,
    asrState: RecordingAsrModelState,
): VoiceOnboardingFlowState = when (event) {
    is VoiceOnboardingEvent.MicrophonePermissionResult -> state.copy(
        micPermissionGranted = event.granted,
        micPermissionDenied = !event.granted,
    )
    VoiceOnboardingEvent.ContinueWithInstalledAsr ->
        if (canContinueFromOnboardingStep1(asrState)) {
            state.copy(
                step = VoiceOnboardingStep.CHOOSE_AI_MODE,
                offlineDownloadSkipped = false,
            )
        } else {
            state
        }
    VoiceOnboardingEvent.SkipAsrDownload -> state.copy(
        step = VoiceOnboardingStep.CHOOSE_AI_MODE,
        offlineDownloadSkipped = true,
    )
    VoiceOnboardingEvent.BackToStep1 -> state.copy(
        step = VoiceOnboardingStep.PREPARE_ENGINE,
    )
    is VoiceOnboardingEvent.SelectAiMode ->
        if (
            event.mode == VoiceOnboardingAiMode.UNCONFIGURED ||
            event.mode == VoiceOnboardingAiMode.CLOUD_BYOK
        ) {
            state
        } else {
            state.copy(selectedAiMode = event.mode)
        }
}

public fun mapOnboardingAiModeToRecordingMode(mode: VoiceOnboardingAiMode): RecordingMode = when (mode) {
    VoiceOnboardingAiMode.LOCAL_OFFLINE -> RecordingMode.Local
    VoiceOnboardingAiMode.CLOUD_BYOK -> RecordingMode.Auto
    VoiceOnboardingAiMode.TRANSCRIPT_ONLY,
    VoiceOnboardingAiMode.UNCONFIGURED,
    -> RecordingMode.Raw
}

// =====================================================================
// 顶层路由与 VoiceAppCommand 分发纯状态机
// =====================================================================

public enum class VoiceRootDestination {
    MAIN_STAGE,
    SETTINGS,
}

public enum class VoiceSettingsSubRoute {
    HOTWORD_LIBRARY,
    VOICE_LIBRARY,
    P1_OFFLINE_MODEL_CENTER,
    P1_LOCAL_BACKUP,
}

@Immutable
public data class VoiceImportSheetRequest(
    val file: File? = null,
    val displayName: String? = null,
)

@Immutable
public data class VoiceUiCoordinatorState(
    val destination: VoiceRootDestination = VoiceRootDestination.MAIN_STAGE,
    val settingsSubRoute: VoiceSettingsSubRoute? = null,
    val selectedSessionId: String? = null,
    val sidebarExpanded: Boolean = true,
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchFocusToken: Int = 0,
    val importSheet: VoiceImportSheetRequest? = null,
    val exportSessionId: String? = null,
)

public sealed interface VoiceCommandEffect {
    public data object None : VoiceCommandEffect
    public data class BeginCapture(val sessionId: String?) : VoiceCommandEffect
    public data object PauseCapture : VoiceCommandEffect
    public data object FinishCapture : VoiceCommandEffect
    public data object LaunchSystemImportPicker : VoiceCommandEffect
}

public fun reduceVoiceAppCommand(
    state: VoiceUiCoordinatorState,
    command: VoiceAppCommand,
    activeRecordingId: String?,
    activeRecordingPhase: RecordingPhase?,
    availableSessionIds: Set<String>,
): Pair<VoiceUiCoordinatorState, VoiceCommandEffect> = when (command) {
    VoiceAppCommand.StartNewRecording -> {
        val base = state.copy(
            destination = VoiceRootDestination.MAIN_STAGE,
            settingsSubRoute = null,
            importSheet = null,
            exportSessionId = null,
        )
        when {
            activeRecordingId == null -> base to VoiceCommandEffect.BeginCapture(null)
            activeRecordingPhase == RecordingPhase.Paused ->
                base.copy(selectedSessionId = activeRecordingId) to VoiceCommandEffect.BeginCapture(activeRecordingId)
            else ->
                base.copy(selectedSessionId = activeRecordingId) to VoiceCommandEffect.None
        }
    }

    VoiceAppCommand.ToggleRecording -> {
        when {
            activeRecordingId == null ->
                state.copy(
                    destination = VoiceRootDestination.MAIN_STAGE,
                    settingsSubRoute = null,
                    importSheet = null,
                    exportSessionId = null,
                ) to VoiceCommandEffect.BeginCapture(null)
            activeRecordingPhase == RecordingPhase.Paused ->
                state to VoiceCommandEffect.BeginCapture(activeRecordingId)
            else ->
                state to VoiceCommandEffect.PauseCapture
        }
    }

    VoiceAppCommand.StopRecording -> {
        if (activeRecordingId != null) {
            state to VoiceCommandEffect.FinishCapture
        } else {
            state to VoiceCommandEffect.None
        }
    }

    is VoiceAppCommand.OpenSession -> {
        state.copy(
            destination = VoiceRootDestination.MAIN_STAGE,
            settingsSubRoute = null,
            selectedSessionId = command.sessionId,
            importSheet = null,
            exportSessionId = null,
        ) to VoiceCommandEffect.None
    }

    VoiceAppCommand.OpenImportPicker -> {
        state.copy(
            destination = VoiceRootDestination.MAIN_STAGE,
            settingsSubRoute = null,
            exportSessionId = null,
            importSheet = VoiceImportSheetRequest(file = null, displayName = null),
        ) to VoiceCommandEffect.LaunchSystemImportPicker
    }

    is VoiceAppCommand.ImportExternalFile -> {
        state.copy(
            destination = VoiceRootDestination.MAIN_STAGE,
            settingsSubRoute = null,
            exportSessionId = null,
            importSheet = VoiceImportSheetRequest(
                file = command.file,
                displayName = command.displayName,
            ),
        ) to VoiceCommandEffect.None
    }

    VoiceAppCommand.OpenExportCurrent -> {
        val targetId = state.selectedSessionId
        if (targetId != null && targetId != activeRecordingId && targetId in availableSessionIds) {
            state.copy(
                destination = VoiceRootDestination.MAIN_STAGE,
                settingsSubRoute = null,
                importSheet = null,
                exportSessionId = targetId,
            ) to VoiceCommandEffect.None
        } else {
            state to VoiceCommandEffect.None
        }
    }

    VoiceAppCommand.FocusSearch -> {
        state.copy(
            destination = VoiceRootDestination.MAIN_STAGE,
            settingsSubRoute = null,
            importSheet = null,
            exportSessionId = null,
            sidebarExpanded = true,
            searchActive = true,
            searchFocusToken = state.searchFocusToken + 1,
        ) to VoiceCommandEffect.None
    }

    VoiceAppCommand.ToggleSidebar -> {
        state.copy(sidebarExpanded = !state.sidebarExpanded) to VoiceCommandEffect.None
    }

    VoiceAppCommand.OpenSettings -> {
        state.copy(
            destination = VoiceRootDestination.SETTINGS,
            settingsSubRoute = null,
            importSheet = null,
            exportSessionId = null,
        ) to VoiceCommandEffect.None
    }
}
