package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingBrandConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecordingUiDesktopHelpersTest {
    @Test
    fun desktopPermissionMessageReflectsInjectedBrandDisplayName() {
        val voiceBrand = RecordingBrandConfig(displayName = "Infinity Voice")
        val deniedZh = recordingDesktopPermissionMessage(
            code = recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED),
            isZh = true,
            brandConfig = voiceBrand,
        )
        val failedEn = recordingDesktopPermissionMessage(
            code = RecordingMessage.CAPTURE_FAILED.code,
            isZh = false,
            brandConfig = voiceBrand,
        )
        assertTrue(deniedZh?.contains("Infinity Voice") == true)
        assertTrue(failedEn?.contains("Infinity Voice") == true)
        assertNull(recordingDesktopPermissionMessage(code = 9999, isZh = true, brandConfig = voiceBrand))
    }

    @Test
    fun playbackSpeedFormatterMatchesSharedDesktopPresetLabels() {
        assertEquals("1×", formatRecordingPlaybackSpeed(1.0f))
        assertEquals("1.25×", formatRecordingPlaybackSpeed(1.25f))
        assertEquals(1.25f, nextRecordingPlaybackSpeed(1.0f))
    }
}
