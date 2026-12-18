package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioMetadata
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class RecordingM1cUiHelpersTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun playbackSpeedCyclesThroughPresetsAndFormatsCompactLabels() {
        val sequence = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val expectedLabels = listOf("0.75×", "1×", "1.25×", "1.5×", "2×")
        var current = sequence.first()
        sequence.forEachIndexed { index, expected ->
            assertEquals(expected, current)
            assertEquals(expectedLabels[index], formatRecordingPlaybackSpeed(current))
            current = nextRecordingPlaybackSpeed(current)
        }
        assertEquals(0.75f, current)
        assertEquals("0.75×", formatRecordingPlaybackSpeed(0.25f))
        assertEquals("2×", formatRecordingPlaybackSpeed(3.0f))
    }

    @Test
    fun messageCodesAreStableUniqueAndMappedToComposeResources() {
        val backendCodes = RecordingMessage.entries.map { it.code }
        val uiCodes = RecordingUiMessage.entries.map(::recordingUiMessageCode)
        assertTrue(backendCodes.all { it > 0 })
        assertTrue(uiCodes.all { it < 0 })
        assertEquals(backendCodes.size, backendCodes.toSet().size)
        assertEquals(uiCodes.size, uiCodes.toSet().size)
        assertTrue(backendCodes.toSet().intersect(uiCodes.toSet()).isEmpty())

        RecordingMessage.entries.forEach { message ->
            assertNotNull(recordingMessageResource(message.code), "缺少后端消息资源映射: $message")
        }
        RecordingUiMessage.entries.forEach { message ->
            assertNotNull(recordingUiMessageResource(recordingUiMessageCode(message)), "缺少界面消息资源映射: $message")
        }
    }

    @Test
    fun audioExportStateReflectsWavArchiveAvailabilityAndRollbackGuard() {
        val wavFile = File(tempDir, "audio.wav").apply { writeBytes(ByteArray(1_044)) }
        val m4aFile = File(tempDir, "audio.m4a").apply { writeBytes(ByteArray(320)) }
        val archiveInfo = RecordingArchiveInfo(
            format = RecordingAudioFormat.M4A_AAC_LC,
            audioRevision = 1L,
            pcmFrameCount = 500L,
            encodedBytes = 320L,
            sha256 = "abc",
            createdAtEpochMs = 1_000L,
            targetBitrate = 48_000,
            verificationVersion = 1,
        )

        val bothSession = RecordingSession(
            id = "s-both",
            createdAt = 1_000L,
            title = "both",
            phase = RecordingPhase.Finished,
            audioBytes = 1_000L,
            audio = RecordingAudioMetadata(
                audioRevision = 1L,
                availability = RecordingAudioAvailability.PCM_AND_ARCHIVE,
                archive = archiveInfo,
            ),
        )
        val both = recordingAudioExportState(
            bothSession,
            RecordingAudioExportAvailability(wavFile, m4aFile, canExportWav = true, canExportM4a = true),
        )
        assertTrue(both.canExportWav)
        assertTrue(both.canExportM4a)
        assertFalse(both.archiveOnly)
        assertEquals(1_044L, both.wavBytes)
        assertEquals(320L, both.m4aBytes)

        val archiveOnly = recordingAudioExportState(
            bothSession.copy(
                audio = bothSession.audio.copy(availability = RecordingAudioAvailability.ARCHIVE_ONLY),
            ),
            RecordingAudioExportAvailability(wavFile = null, m4aFile = m4aFile, canExportWav = true, canExportM4a = true),
        )
        assertTrue(archiveOnly.canExportWav)
        assertTrue(archiveOnly.canExportM4a)
        assertTrue(archiveOnly.archiveOnly)
        assertEquals(1_044L, archiveOnly.wavBytes)
        assertEquals(320L, archiveOnly.m4aBytes)

        val rollback = recordingAudioExportState(
            bothSession.copy(captureRollbackPending = true),
            RecordingAudioExportAvailability(wavFile, m4aFile, canExportWav = true, canExportM4a = true),
        )
        assertFalse(rollback.canExportWav)
        assertFalse(rollback.canExportM4a)
    }
}
