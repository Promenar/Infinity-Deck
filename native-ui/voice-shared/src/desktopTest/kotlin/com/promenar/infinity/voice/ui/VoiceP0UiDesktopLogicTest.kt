package com.promenar.infinity.voice.ui

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.HostPlatformCapabilitiesProvider
import com.promenar.infinity.platform.PlatformCapabilitiesRegistry
import com.promenar.infinity.platform.voicePlatformCapabilities
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.RecordingPhase
import java.io.File
import java.nio.file.Path
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class VoiceP0UiDesktopLogicTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `桌面端平台能力提供器默认开启本地GGUF与WKWebView且命令状态机幂等`() {
        PlatformCapabilitiesRegistry.resetForTesting()
        val caps = HostPlatformCapabilitiesProvider().capabilities()
        assertThat(caps).isEqualTo(voicePlatformCapabilities())
        assertThat(caps.isDesktop).isTrue()
        assertThat(caps.supportsLocalGgufInference).isTrue()
        assertThat(caps.supportsWkWebViewBrowser).isTrue()
        assertThat(caps.supportsNativeMacWindowChrome).isTrue()

        val droppedMov = tempDir.resolve("screen_capture.mov").toFile().apply {
            writeBytes(byteArrayOf(0x1, 0x2, 0x3))
        }
        val validated = validateVoiceImportCandidate(droppedMov)
        assertThat(validated).isInstanceOf(VoiceImportValidationResult.Valid::class.java)

        val (afterDrop, effect) = reduceVoiceAppCommand(
            state = VoiceUiCoordinatorState(sidebarExpanded = false),
            command = VoiceAppCommand.ImportExternalFile(File(droppedMov.path), "录屏复盘.mov"),
            activeRecordingId = "rec-1",
            activeRecordingPhase = RecordingPhase.Recording,
            availableSessionIds = setOf("rec-1"),
        )
        assertThat(effect).isEqualTo(VoiceCommandEffect.None)
        assertThat(afterDrop.importSheet?.displayName).isEqualTo("录屏复盘.mov")

        val step2 = reduceVoiceOnboardingEvent(
            state = VoiceOnboardingFlowState(),
            event = VoiceOnboardingEvent.ContinueWithInstalledAsr,
            asrState = RecordingAsrModelState.Installed,
        )
        assertThat(step2.step).isEqualTo(VoiceOnboardingStep.CHOOSE_AI_MODE)
    }
}
