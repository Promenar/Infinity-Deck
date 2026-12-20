package com.promenar.infinity.voice.ui

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.HostPlatformCapabilitiesProvider
import com.promenar.infinity.platform.voicePlatformCapabilities
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.RecordingExportFormat
import com.promenar.infinity.recording.RecordingExportScope
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.voice.brand.VoiceOnboardingAiMode
import java.io.File
import java.nio.file.Path
import java.util.Calendar
import java.util.TimeZone
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class VoiceP0UiLogicTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `会话筛选与搜索支持全部已整理待识别已导入四档并标注命中来源`() {
        val s1 = RecordingSession(
            id = "s-organized",
            createdAt = 3_000L,
            title = "Q4 端侧架构评审",
            phase = RecordingPhase.Finished,
            segments = listOf(RecordingSegment(0L, 1200L, "确定双端先上离线识别")),
            organized = "## 核心结论\n优先打通局域网单域同步",
        )
        val s2 = RecordingSession(
            id = "s-pending",
            createdAt = 4_000L,
            title = "未转写现场录音",
            phase = RecordingPhase.Finished,
            segments = emptyList(),
            organized = "",
        )
        val s3 = RecordingSession(
            id = "s-imported",
            createdAt = 5_000L,
            title = "客户电话回访",
            phase = RecordingPhase.Finished,
            segments = listOf(RecordingSegment(0L, 2000L, "需要支持 MP4 视频直接抽音轨")),
            organized = "",
        )
        val s4Active = RecordingSession(
            id = "s-active",
            createdAt = 6_000L,
            title = "正在录制中",
            phase = RecordingPhase.Recording,
            segments = emptyList(),
        )

        val allSessions = listOf(s1, s2, s3, s4Active)
        val importedIds = setOf("s-imported")

        // 1. 四档芯片筛选
        assertThat(
            filterVoiceSessions(allSessions, "", VoiceSessionFilter.ALL, importedIds).map { it.session.id },
        ).containsExactly("s-active", "s-imported", "s-pending", "s-organized").inOrder()

        assertThat(
            filterVoiceSessions(allSessions, "", VoiceSessionFilter.ORGANIZED, importedIds).map { it.session.id },
        ).containsExactly("s-organized")

        assertThat(
            filterVoiceSessions(allSessions, "", VoiceSessionFilter.PENDING_TRANSCRIPT, importedIds).map { it.session.id },
        ).containsExactly("s-pending")

        val importedHits = filterVoiceSessions(allSessions, "", VoiceSessionFilter.IMPORTED, importedIds)
        assertThat(importedHits.map { it.session.id }).containsExactly("s-imported")
        assertThat(importedHits.single().isImported).isTrue()

        // 2. 全文搜索命中分类（标题 > 整理稿 > 逐字稿）
        val titleHit = filterVoiceSessions(allSessions, "架构评审", VoiceSessionFilter.ALL, importedIds).single()
        assertThat(titleHit.session.id).isEqualTo("s-organized")
        assertThat(titleHit.matchKind).isEqualTo(VoiceSearchMatchKind.TITLE)

        val organizedHit = filterVoiceSessions(allSessions, "单域同步", VoiceSessionFilter.ALL, importedIds).single()
        assertThat(organizedHit.session.id).isEqualTo("s-organized")
        assertThat(organizedHit.matchKind).isEqualTo(VoiceSearchMatchKind.ORGANIZED)

        val transcriptHit = filterVoiceSessions(allSessions, "mp4 视频", VoiceSessionFilter.ALL, importedIds).single()
        assertThat(transcriptHit.session.id).isEqualTo("s-imported")
        assertThat(transcriptHit.matchKind).isEqualTo(VoiceSearchMatchKind.TRANSCRIPT)
    }

    @Test
    fun `自然日分组严格区分今天昨天与更早`() {
        val tz = TimeZone.getTimeZone("Asia/Shanghai")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 20, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayMorning = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 20, 8, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterdayLate = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 19, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val threeDaysAgo = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 17, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertThat(resolveVoiceDayBucket(todayMorning, now, tz)).isEqualTo(VoiceDayBucket.TODAY)
        assertThat(resolveVoiceDayBucket(yesterdayLate, now, tz)).isEqualTo(VoiceDayBucket.YESTERDAY)
        assertThat(resolveVoiceDayBucket(threeDaysAgo, now, tz)).isEqualTo(VoiceDayBucket.EARLIER)
    }

    @Test
    fun `外部音视频导入校验覆盖全部7种白名单后缀并派生干净默认会话标题`() {
        for (ext in listOf("mp3", "M4A", "wav", "aac", "FLAC", "mp4", "MOV")) {
            val sample = tempDir.resolve("2026_产品评审.$ext").toFile().apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            val result = validateVoiceImportCandidate(sample)
            assertThat(result).isInstanceOf(VoiceImportValidationResult.Valid::class.java)
            val valid = result as VoiceImportValidationResult.Valid
            assertThat(valid.extension).isEqualTo(ext.lowercase())
            assertThat(valid.defaultSessionTitle).isEqualTo("2026_产品评审")
            assertThat(valid.isVideoContainer).isEqualTo(ext.lowercase() in setOf("mp4", "mov"))
        }

        val badFile = tempDir.resolve("notes.pdf").toFile().apply { writeText("not media") }
        val unsupported = validateVoiceImportCandidate(badFile)
        assertThat(unsupported).isInstanceOf(VoiceImportValidationResult.UnsupportedFormat::class.java)

        val emptyWav = tempDir.resolve("empty.wav").toFile().apply { createNewFile() }
        val unreadable = validateVoiceImportCandidate(emptyWav)
        assertThat(unreadable).isInstanceOf(VoiceImportValidationResult.UnreadableOrEmpty::class.java)

        // Android SAF 临时文件名无原始可读标题时优先采用 displayName
        val safTemp = tempDir.resolve("import-cache-991.tmp").toFile().apply {
            writeBytes(byteArrayOf(9, 8, 7))
        }
        val safValid = validateVoiceImportCandidate(
            file = safTemp,
            displayName = "董事会纪要录屏.mov",
        ) as VoiceImportValidationResult.Valid
        assertThat(safValid.resolvedDisplayName).isEqualTo("董事会纪要录屏.mov")
        assertThat(safValid.defaultSessionTitle).isEqualTo("董事会纪要录屏")
        assertThat(safValid.isVideoContainer).isTrue()
    }

    @Test
    fun `VoiceAppCommand全10种命令分发状态机无死角收敛`() {
        val mediaFile = File(tempDir.toFile(), "clip.m4a")
        val sessions = setOf("s1", "s2")
        var state = VoiceUiCoordinatorState(
            destination = VoiceRootDestination.SETTINGS,
            settingsSubRoute = VoiceSettingsSubRoute.HOTWORD_LIBRARY,
        )

        // 1. StartNewRecording（无活跃录音时回到主舞台并发起新建录制）
        val (sAfterStart, effStart) = reduceVoiceAppCommand(
            state = state,
            command = VoiceAppCommand.StartNewRecording,
            activeRecordingId = null,
            activeRecordingPhase = null,
            availableSessionIds = sessions,
        )
        assertThat(sAfterStart.destination).isEqualTo(VoiceRootDestination.MAIN_STAGE)
        assertThat(sAfterStart.settingsSubRoute).isNull()
        assertThat(effStart).isEqualTo(VoiceCommandEffect.BeginCapture(null))
        state = sAfterStart

        // 2. ToggleRecording（录音中触发暂停，暂停态触发继续）
        val (_, effPause) = reduceVoiceAppCommand(
            state = state,
            command = VoiceAppCommand.ToggleRecording,
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = sessions,
        )
        assertThat(effPause).isEqualTo(VoiceCommandEffect.PauseCapture)

        val (_, effResume) = reduceVoiceAppCommand(
            state = state,
            command = VoiceAppCommand.ToggleRecording,
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Paused,
            availableSessionIds = sessions,
        )
        assertThat(effResume).isEqualTo(VoiceCommandEffect.BeginCapture("s1"))

        // 3. StopRecording
        val (_, effStop) = reduceVoiceAppCommand(
            state = state,
            command = VoiceAppCommand.StopRecording,
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = sessions,
        )
        assertThat(effStop).isEqualTo(VoiceCommandEffect.FinishCapture)

        // 4. OpenSession + 5. OpenExportCurrent
        val (sOpened, _) = reduceVoiceAppCommand(
            state = state,
            command = VoiceAppCommand.OpenSession("s2"),
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = sessions,
        )
        assertThat(sOpened.selectedSessionId).isEqualTo("s2")

        val (sExporting, _) = reduceVoiceAppCommand(
            state = sOpened,
            command = VoiceAppCommand.OpenExportCurrent,
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = sessions,
        )
        assertThat(sExporting.exportSessionId).isEqualTo("s2")

        // 正在录制的活跃会话禁止直接打开导出面板
        val (sActiveSelected, _) = reduceVoiceAppCommand(
            state = sExporting.copy(exportSessionId = null),
            command = VoiceAppCommand.OpenSession("s1"),
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = sessions,
        )
        val (sExportBlocked, _) = reduceVoiceAppCommand(
            state = sActiveSelected,
            command = VoiceAppCommand.OpenExportCurrent,
            activeRecordingId = "s1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = sessions,
        )
        assertThat(sExportBlocked.exportSessionId).isNull()

        // 6. OpenImportPicker + 7. ImportExternalFile
        val (sPicker, effPicker) = reduceVoiceAppCommand(
            state = sOpened,
            command = VoiceAppCommand.OpenImportPicker,
            activeRecordingId = null,
            activeRecordingPhase = null,
            availableSessionIds = sessions,
        )
        assertThat(sPicker.importSheet).isEqualTo(VoiceImportSheetRequest(null, null))
        assertThat(effPicker).isEqualTo(VoiceCommandEffect.LaunchSystemImportPicker)

        val (sDirectImport, effDirect) = reduceVoiceAppCommand(
            state = sPicker,
            command = VoiceAppCommand.ImportExternalFile(mediaFile, "访谈录音.m4a"),
            activeRecordingId = null,
            activeRecordingPhase = null,
            availableSessionIds = sessions,
        )
        assertThat(sDirectImport.importSheet).isEqualTo(VoiceImportSheetRequest(mediaFile, "访谈录音.m4a"))
        assertThat(effDirect).isEqualTo(VoiceCommandEffect.None)

        // 8. ToggleSidebar + 9. FocusSearch + 10. OpenSettings
        val (sCollapsed, _) = reduceVoiceAppCommand(
            state = sDirectImport,
            command = VoiceAppCommand.ToggleSidebar,
            activeRecordingId = null,
            activeRecordingPhase = null,
            availableSessionIds = sessions,
        )
        assertThat(sCollapsed.sidebarExpanded).isFalse()

        val (sSearch, _) = reduceVoiceAppCommand(
            state = sCollapsed,
            command = VoiceAppCommand.FocusSearch,
            activeRecordingId = null,
            activeRecordingPhase = null,
            availableSessionIds = sessions,
        )
        assertThat(sSearch.sidebarExpanded).isTrue()
        assertThat(sSearch.searchActive).isTrue()
        assertThat(sSearch.searchFocusToken).isEqualTo(1)
        assertThat(sSearch.importSheet).isNull()

        val (sSettings, _) = reduceVoiceAppCommand(
            state = sSearch,
            command = VoiceAppCommand.OpenSettings,
            activeRecordingId = null,
            activeRecordingPhase = null,
            availableSessionIds = sessions,
        )
        assertThat(sSettings.destination).isEqualTo(VoiceRootDestination.SETTINGS)
    }

    @Test
    fun `两步引导状态机与导出范围自动收敛以及平台能力提供器一致`() {
        var onboarding = VoiceOnboardingFlowState()

        // ASR 未就绪时点击普通继续不越步；点击跳过可进入第 2 步并记录跳过标记
        onboarding = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.ContinueWithInstalledAsr,
            asrState = RecordingAsrModelState.Missing,
        )
        assertThat(onboarding.step).isEqualTo(VoiceOnboardingStep.PREPARE_ENGINE)

        onboarding = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.MicrophonePermissionResult(granted = true),
            asrState = RecordingAsrModelState.Missing,
        )
        assertThat(onboarding.micPermissionGranted).isTrue()

        onboarding = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.SkipAsrDownload,
            asrState = RecordingAsrModelState.Missing,
        )
        assertThat(onboarding.step).isEqualTo(VoiceOnboardingStep.CHOOSE_AI_MODE)
        assertThat(onboarding.offlineDownloadSkipped).isTrue()

        // 返回第 1 步后若 ASR 已安装，正常继续会清除跳过标记
        onboarding = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.BackToStep1,
            asrState = RecordingAsrModelState.Installed,
        )
        assertThat(onboarding.step).isEqualTo(VoiceOnboardingStep.PREPARE_ENGINE)

        onboarding = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.ContinueWithInstalledAsr,
            asrState = RecordingAsrModelState.Installed,
        )
        assertThat(onboarding.step).isEqualTo(VoiceOnboardingStep.CHOOSE_AI_MODE)
        assertThat(onboarding.offlineDownloadSkipped).isFalse()

        onboarding = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.SelectAiMode(VoiceOnboardingAiMode.LOCAL_OFFLINE),
            asrState = RecordingAsrModelState.Installed,
        )
        assertThat(onboarding.selectedAiMode).isEqualTo(VoiceOnboardingAiMode.LOCAL_OFFLINE)

        // v0.1 引导仅允许端侧离线整理与纯离线转写，忽略云端 BYOK 选择事件
        val ignoredByok = reduceVoiceOnboardingEvent(
            state = onboarding,
            event = VoiceOnboardingEvent.SelectAiMode(VoiceOnboardingAiMode.CLOUD_BYOK),
            asrState = RecordingAsrModelState.Installed,
        )
        assertThat(ignoredByok.selectedAiMode).isEqualTo(VoiceOnboardingAiMode.LOCAL_OFFLINE)

        assertThat(VoiceSettingsSubRoute.entries).containsExactly(
            VoiceSettingsSubRoute.HOTWORD_LIBRARY,
            VoiceSettingsSubRoute.VOICE_LIBRARY,
            VoiceSettingsSubRoute.P1_OFFLINE_MODEL_CENTER,
            VoiceSettingsSubRoute.P1_LOCAL_BACKUP,
        ).inOrder()

        assertThat(mapOnboardingAiModeToRecordingMode(onboarding.selectedAiMode)).isEqualTo(RecordingMode.Local)
        assertThat(mapOnboardingAiModeToRecordingMode(VoiceOnboardingAiMode.CLOUD_BYOK)).isEqualTo(RecordingMode.Auto)
        assertThat(mapOnboardingAiModeToRecordingMode(VoiceOnboardingAiMode.TRANSCRIPT_ONLY)).isEqualTo(RecordingMode.Raw)

        // 导出范围收敛
        assertThat(
            resolveEffectiveVoiceExportScope(
                requestedScope = RecordingExportScope.ORGANIZED_AND_RAW,
                format = RecordingExportFormat.M4A,
                hasOrganized = true,
                hasRaw = true,
            ),
        ).isEqualTo(RecordingExportScope.RAW_ONLY)
        assertThat(
            resolveEffectiveVoiceExportScope(
                requestedScope = RecordingExportScope.ORGANIZED_ONLY,
                format = RecordingExportFormat.PDF,
                hasOrganized = false,
                hasRaw = true,
            ),
        ).isEqualTo(RecordingExportScope.RAW_ONLY)

        // 宿主平台能力提供器
        val caps = HostPlatformCapabilitiesProvider().capabilities()
        assertThat(caps).isEqualTo(voicePlatformCapabilities())
        assertThat(caps.supportsLocalGgufInference).isTrue()
    }
}
