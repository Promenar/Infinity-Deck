package com.promenar.infinity.recording

import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import com.promenar.infinity.platform.DesktopPlatformAssets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

@EnabledOnOs(OS.MAC)
class Sherpa204UpgradeTest {
    @TempDir lateinit var directory: Path

    @BeforeEach
    fun requireArm64() {
        assumeTrue(System.getProperty("os.arch") in setOf("aarch64", "arm64"))
    }

    @Test
    fun `加载 Sherpa 2_0_4 原生库并构造 Java Builder 配置`() {
        val runtime = DesktopSherpaRuntime.verifyNativeBindings()
        assertEquals("osx-aarch64", runtime.platform)
        assertEquals(listOf("libonnxruntime.dylib", "libsherpa-onnx-jni.dylib"), runtime.nativeLibraries)
    }

    @Test
    fun `随包 Silero VAD 可加载并对静音进行推理`() {
        DesktopSherpaRuntime.verifyNativeBindings()
        val assets = DesktopPlatformAssets()
        val model = directory.resolve("silero_vad.onnx")
        assets.open("asr/silero_vad.onnx").use { Files.copy(it, model) }
        val config = VadModelConfig.builder()
            .setSampleRate(RecordingCapturePolicy.SAMPLE_RATE)
            .setSileroVadModelConfig(SileroVadModelConfig.builder()
                .setModel(model.toAbsolutePath().toString())
                .setWindowSize(RecordingSpeechBoundary.WINDOW_SAMPLES)
                .build())
            .build()
        val vad = Vad(config)
        try {
            val silence = FloatArray(RecordingSpeechBoundary.WINDOW_SAMPLES)
            repeat(8) {
                val probability = vad.compute(silence)
                assertTrue(probability.isFinite() && probability in 0f..1f, "无效的 VAD 概率：$probability")
                assertTrue(probability < 0.5f, "静音被判定为语音：$probability")
            }
        } finally {
            vad.release()
        }
    }
}
