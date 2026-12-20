package com.promenar.infinity.voice.ui

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.voice.models.VoiceLocalLlmCandidateState
import com.promenar.infinity.voice.models.VoiceModelCardId
import com.promenar.infinity.voice.models.VoiceModelCardState
import com.promenar.infinity.voice.models.VoiceModelCenterState
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.util.Calendar
import java.util.TimeZone
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class VoiceModelCenterAndBackupLogicTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `字节格式化与下载进度百分比符合等宽紧凑展示预期`() {
        assertThat(formatVoiceByteSize(-10L)).isEqualTo("0 B")
        assertThat(formatVoiceByteSize(0L)).isEqualTo("0 B")
        assertThat(formatVoiceByteSize(512L)).isEqualTo("512 B")
        assertThat(formatVoiceByteSize(1024L)).isEqualTo("1.0 KB")
        assertThat(formatVoiceByteSize(256L * 1024L)).isEqualTo("256 KB")
        assertThat(formatVoiceByteSize(30L * 1024L * 1024L)).isEqualTo("30.0 MB")
        assertThat(formatVoiceByteSize(169L * 1024L * 1024L)).isEqualTo("169 MB")
        assertThat(formatVoiceByteSize((1.42 * 1024 * 1024 * 1024).toLong())).isEqualTo("1.42 GB")

        assertThat(computeVoiceDownloadPercent(0L, 0L)).isEqualTo(0)
        assertThat(computeVoiceDownloadPercent(147L, 237L)).isEqualTo(62)
        assertThat(computeVoiceDownloadPercent(300L, 237L)).isEqualTo(100)
        assertThat(computeVoiceDownloadFraction(118L, 236L)).isWithin(0.001f).of(0.5f)
    }

    @Test
    fun `模型中心状态汇总与第4卡候选模型优先级解析准确`() {
        val asrReady = makeCard(
            id = VoiceModelCardId.REALTIME_ASR,
            state = RecordingModelAssetState.Installed,
            installedBytes = 169L * 1024L * 1024L,
        )
        val refineDownloading = makeCard(
            id = VoiceModelCardId.OFFLINE_REFINE,
            state = RecordingModelAssetState.Downloading(100L, 200L),
            installedBytes = 0L,
        )
        val speakerReady = makeCard(
            id = VoiceModelCardId.SPEAKER_DIARIZATION,
            state = RecordingModelAssetState.Installed,
            installedBytes = 30L * 1024L * 1024L,
        )
        val llmReady = makeCard(
            id = VoiceModelCardId.LOCAL_SUMMARY_LLM,
            state = RecordingModelAssetState.Installed,
            installedBytes = 1_300L * 1024L * 1024L,
        )

        val lightCandidate = VoiceLocalLlmCandidateState(
            id = "light",
            displayName = "轻量模型",
            fileName = "light.gguf",
            quantization = "Q4_K_M",
            expectedBytes = 500L * 1024L * 1024L,
            installedBytes = 0L,
            isRecommended = true,
            isInstalled = false,
            isSelectedDefault = false,
            assetState = RecordingModelAssetState.Missing,
        )
        val balancedCandidate = VoiceLocalLlmCandidateState(
            id = "balanced",
            displayName = "均衡模型",
            fileName = "balanced.gguf",
            quantization = "Q4_K_M",
            expectedBytes = 1_300L * 1024L * 1024L,
            installedBytes = 1_300L * 1024L * 1024L,
            isRecommended = true,
            isInstalled = true,
            isSelectedDefault = true,
            assetState = RecordingModelAssetState.Installed,
        )

        val state = VoiceModelCenterState(
            realtimeAsr = asrReady,
            offlineRefine = refineDownloading,
            speakerDiarization = speakerReady,
            localSummaryLlm = llmReady,
            localLlmCandidates = listOf(lightCandidate, balancedCandidate),
            selectedLocalLlmFileName = "balanced.gguf",
            totalInstalledBytes = asrReady.installedBytes + speakerReady.installedBytes + llmReady.installedBytes,
        )

        val summary = summarizeVoiceModelCenter(state)
        assertThat(summary.readyCount).isEqualTo(3)
        assertThat(summary.totalCount).isEqualTo(4)
        assertThat(summary.hasActiveDownload).isTrue()
        assertThat(summary.totalInstalledBytes).isEqualTo(state.totalInstalledBytes)
        assertThat(resolveActiveLocalLlmCandidate(state)?.id).isEqualTo("balanced")

        // 当某个非默认候选正在下载时优先呈现该下载项进度
        val downloadingState = state.copy(
            localLlmCandidates = listOf(
                lightCandidate.copy(assetState = RecordingModelAssetState.Downloading(100L, 500L)),
                balancedCandidate,
            ),
        )
        assertThat(resolveActiveLocalLlmCandidate(downloadingState)?.id).isEqualTo("light")
    }

    @Test
    fun `备份口令校验覆盖空值长度不足与确认不一致`() {
        assertThat(validateExportBackupPassword("", "")).isEqualTo(VoiceBackupPasswordError.EMPTY)
        assertThat(validateExportBackupPassword("12345", "12345")).isEqualTo(VoiceBackupPasswordError.TOO_SHORT)
        assertThat(validateExportBackupPassword("123456", "654321")).isEqualTo(VoiceBackupPasswordError.MISMATCH)
        assertThat(validateExportBackupPassword("Voice#2026", "Voice#2026")).isNull()

        assertThat(validateRestoreBackupPassword("")).isEqualTo(VoiceBackupPasswordError.EMPTY)
        assertThat(validateRestoreBackupPassword("pass")).isNull()
    }

    @Test
    fun `本地GGUF校验拦截非法后缀损坏文件头与视觉投影器并放行纯文本GGUF`() {
        val wrongExt = tempDir.resolve("weights.bin").toFile().apply { writeBytes(buildMinimalGgufBytes()) }
        assertThat(validateLocalGgufFile(wrongExt))
            .isInstanceOf(VoiceLocalGgufValidationResult.InvalidExtension::class.java)

        val projectorByName = tempDir.resolve("qwen-mmproj-f16.gguf").toFile().apply {
            writeBytes(buildMinimalGgufBytes())
        }
        assertThat(validateLocalGgufFile(projectorByName))
            .isInstanceOf(VoiceLocalGgufValidationResult.ProjectorNotAllowed::class.java)

        val projectorByMetadata = tempDir.resolve("renamed-vision.gguf").toFile().apply {
            writeBytes(buildClipProjectorGgufBytes())
        }
        assertThat(validateLocalGgufFile(projectorByMetadata))
            .isInstanceOf(VoiceLocalGgufValidationResult.ProjectorNotAllowed::class.java)

        val badHeader = tempDir.resolve("corrupted.gguf").toFile().apply {
            writeText("NOT_A_GGUF_PAYLOAD")
        }
        assertThat(validateLocalGgufFile(badHeader))
            .isInstanceOf(VoiceLocalGgufValidationResult.InvalidHeader::class.java)

        val emptyFile = tempDir.resolve("empty.gguf").toFile().apply { createNewFile() }
        assertThat(validateLocalGgufFile(emptyFile))
            .isInstanceOf(VoiceLocalGgufValidationResult.UnreadableOrEmpty::class.java)

        val validTextGguf = tempDir.resolve("qwen3-4b-q4_k_m.gguf").toFile().apply {
            writeBytes(buildMinimalGgufBytes())
        }
        val validResult = validateLocalGgufFile(validTextGguf)
        assertThat(validResult).isInstanceOf(VoiceLocalGgufValidationResult.Valid::class.java)
        assertThat((validResult as VoiceLocalGgufValidationResult.Valid).cleanFileName)
            .isEqualTo("qwen3-4b-q4_k_m.gguf")
    }

    @Test
    fun `备份文件扩展名自动区分ivb恢复与iwb导入并生成稳定建议文件名`() {
        assertThat(resolveVoiceBackupArchiveKind("backup-2026.ivb"))
            .isEqualTo(VoiceBackupArchiveKind.VOICE_IVB)
        assertThat(resolveVoiceBackupArchiveKind("/Users/demo/ARCHIVE.IVB"))
            .isEqualTo(VoiceBackupArchiveKind.VOICE_IVB)
        assertThat(resolveVoiceBackupArchiveKind("infinity-deck-export.iwb"))
            .isEqualTo(VoiceBackupArchiveKind.DECK_IWB)
        assertThat(resolveVoiceBackupArchiveKind("C:\\temp\\LEGACY.IWB"))
            .isEqualTo(VoiceBackupArchiveKind.DECK_IWB)
        assertThat(resolveVoiceBackupArchiveKind("archive.zip")).isNull()
        assertThat(resolveVoiceBackupArchiveKind("no_extension")).isNull()

        val utc = TimeZone.getTimeZone("UTC")
        val epoch = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 20, 9, 45, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertThat(buildSuggestedVoiceBackupFileName(epoch, utc))
            .isEqualTo("infinity-voice-backup-20261220-0945.ivb")
        assertThat(formatVoiceBackupTimestamp(epoch, utc))
            .isEqualTo("2026-12-20 09:45")
    }

    @Test
    fun `设置子页路由全部指向正式页面且零占位残留`() {
        val destinations = VoiceSettingsSubRoute.entries.map(::resolveVoiceSettingsDestination)
        assertThat(destinations).containsExactly(
            VoiceSettingsSubRouteDestination.HOTWORD_LIBRARY,
            VoiceSettingsSubRouteDestination.VOICE_LIBRARY,
            VoiceSettingsSubRouteDestination.OFFLINE_MODEL_CENTER,
            VoiceSettingsSubRouteDestination.LOCAL_BACKUP,
        ).inOrder()
        assertThat(destinations.distinct()).hasSize(VoiceSettingsSubRoute.entries.size)
        // 确认旧占位页面类已彻底从源码移除
        val pendingExists = runCatching {
            Class.forName("com.promenar.infinity.voice.ui.VoiceP1PendingScreenKt")
        }.isSuccess
        assertThat(pendingExists).isFalse()
    }

    private fun makeCard(
        id: VoiceModelCardId,
        state: RecordingModelAssetState,
        installedBytes: Long,
    ): VoiceModelCardState = VoiceModelCardState(
        id = id,
        title = id.name,
        modelIdentifier = "test-${id.name}",
        assetState = state,
        installedBytes = installedBytes,
        expectedBytes = 100L * 1024L * 1024L,
        canDownload = state is RecordingModelAssetState.Missing || state is RecordingModelAssetState.Failed,
        canPause = state is RecordingModelAssetState.Downloading,
        canDelete = state is RecordingModelAssetState.Installed,
    )

    private fun buildMinimalGgufBytes(): ByteArray {
        val bytes = ByteArray(128)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("GGUF".encodeToByteArray())
            putInt(3)
            putLong(0L)
            putLong(0L)
        }
        return bytes
    }

    private fun buildClipProjectorGgufBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeLeInt(value: Int) {
            out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array())
        }
        fun writeLeLong(value: Long) {
            out.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(value).array())
        }
        fun writeGgufString(text: String) {
            val utf8 = text.encodeToByteArray()
            writeLeLong(utf8.size.toLong())
            out.write(utf8)
        }
        out.write("GGUF".encodeToByteArray())
        writeLeInt(3) // version
        writeLeLong(0L) // tensor count
        writeLeLong(1L) // kv count
        writeGgufString("general.architecture")
        writeLeInt(8) // GGUF string type
        writeGgufString("clip")
        return out.toByteArray()
    }
}
