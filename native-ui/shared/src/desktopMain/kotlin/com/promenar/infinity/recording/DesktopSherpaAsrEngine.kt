package com.promenar.infinity.recording

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.LibraryLoader
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarizationConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.util.Locale

private const val RATE = RecordingCapturePolicy.SAMPLE_RATE
// X-ASR 每个 encoder 步长为 48 帧，每帧 10 ms。
private const val X_ASR_DECODE_STEP_MS = 480L

internal data class DesktopSherpaRuntimeInfo(val platform: String, val nativeLibraries: List<String>)

internal object DesktopSherpaRuntime {
    private val verified by lazy {
        check(System.getProperty("os.name").lowercase(Locale.ROOT).startsWith("mac") &&
            System.getProperty("os.arch").lowercase(Locale.ROOT) in setOf("aarch64", "arm64")) {
            "Sherpa-ONNX 桌面原生库需要 macOS arm64 JVM"
        }
        val platform = "osx-aarch64"
        val libraries = listOf("libonnxruntime.dylib", "libsherpa-onnx-jni.dylib")
        val loader = LibraryLoader::class.java
        libraries.forEach { library ->
            check(loader.classLoader.getResource("sherpa-onnx/native/$platform/$library") != null) {
                "缺少 Sherpa-ONNX 原生资源：$library"
            }
        }

        // Java API 的原生加载入口为包级方法，直接调用可避免用空模型初始化推理器。
        val loadLibrary = loader.getDeclaredMethod("loadLibrary").apply { isAccessible = true }
        try {
            loadLibrary.invoke(null)
        } catch (failure: InvocationTargetException) {
            throw failure.targetException
        }

        val feature = featureConfig()
        val online = onlineConfig(File("."), threads = 2, hotwordsFile = null)
        val offline = offlineConfig(File("."), threads = 2)
        val vad = vadConfig(File("silero_vad.onnx"))
        val speaker = OfflineSpeakerDiarizationConfig.builder().build()
        check(feature.sampleRate == RATE && feature.featureDim == 80 &&
            online.modelConfig != null && offline.modelConfig != null &&
            vad.sampleRate == RATE && vad.sileroVadModelConfig != null &&
            speaker.segmentation != null && speaker.embedding != null) {
            "Sherpa-ONNX Java Builder 配置校验失败"
        }
        DesktopSherpaRuntimeInfo(platform, libraries)
    }

    fun verifyNativeBindings(): DesktopSherpaRuntimeInfo = verified
}

internal object DesktopSherpaAsrEngine {
    fun createDecoder(
        directory: File,
        vadModel: File,
        hotwords: List<RecordingHotword> = emptyList(),
        threads: Int = 2,
    ): RecordingDecoder {
        require(threads > 0) { "识别线程数必须大于零" }
        listOf("encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt")
            .forEach { requireModelFile(directory.resolve(it)) }
        requireModelFile(vadModel)
        val vocabulary = directory.resolve("tokens.txt").useLines { recordingTokenCharacters(it) }
        val phrases = recordingRecognizerHotwords(hotwords, vocabulary)
        if (phrases.isNotEmpty()) requireModelFile(directory.resolve("bpe.vocab"))
        DesktopSherpaRuntime.verifyNativeBindings()

        val hotwordsFile = if (phrases.isEmpty()) null else Files.createTempFile("infinity-asr-", ".txt").toFile()
        try {
            hotwordsFile?.writeText(phrases.joinToString(separator = "\n", postfix = "\n"))
            val recognizer = OnlineRecognizer(onlineConfig(directory, threads, hotwordsFile))
            try {
                val vad = Vad(vadConfig(vadModel))
                try {
                    val stream = recognizer.createStream()
                    try {
                        return RecordingReplacingDecoder(DesktopSherpaDecoder(recognizer, vad, stream, hotwordsFile), hotwords)
                    } catch (failure: Throwable) {
                        runCatching { stream.release() }.onFailure(failure::addSuppressed)
                        throw failure
                    }
                } catch (failure: Throwable) {
                    runCatching { vad.release() }.onFailure(failure::addSuppressed)
                    throw failure
                }
            } catch (failure: Throwable) {
                runCatching { recognizer.release() }.onFailure(failure::addSuppressed)
                throw failure
            }
        } catch (failure: Throwable) {
            runCatching { hotwordsFile?.let { Files.deleteIfExists(it.toPath()) } }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    fun createRefiner(
        directory: File,
        hotwords: List<RecordingHotword> = emptyList(),
        threads: Int = 2,
    ): RecordingRefiner {
        require(threads > 0) { "精修线程数必须大于零" }
        listOf("model.int8.onnx", "tokens.txt").forEach { requireModelFile(directory.resolve(it)) }
        DesktopSherpaRuntime.verifyNativeBindings()
        val recognizer = OfflineRecognizer(offlineConfig(directory, threads))
        return object : RecordingRefiner {
            private var closed = false

            override fun refine(pcm: ShortArray): String? {
                check(!closed) { "离线精修器已关闭" }
                if (pcm.isEmpty()) return null
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(FloatArray(pcm.size) { pcm[it] / 32768f }, RATE)
                    recognizer.decode(stream)
                    return sanitizeSenseVoiceOutput(recognizer.getResult(stream).text, hotwords)
                } finally {
                    stream.release()
                }
            }

            override fun close() {
                if (closed) return
                closed = true
                recognizer.release()
            }
        }
    }
}

private fun requireModelFile(file: File) {
    require(file.isFile && file.canRead()) { "无法读取 Sherpa-ONNX 模型文件：$file" }
}

private fun featureConfig() = FeatureConfig.builder().setSampleRate(RATE).setFeatureDim(80).build()

private fun onlineConfig(directory: File, threads: Int, hotwordsFile: File?): OnlineRecognizerConfig {
    val model = OnlineModelConfig.builder()
        .setTransducer(OnlineTransducerModelConfig.builder()
            .setEncoder(directory.resolve("encoder.int8.onnx").absolutePath)
            .setDecoder(directory.resolve("decoder.onnx").absolutePath)
            .setJoiner(directory.resolve("joiner.int8.onnx").absolutePath)
            .build())
        .setTokens(directory.resolve("tokens.txt").absolutePath)
        .setNumThreads(threads)
        .setModelType("zipformer2")
    val config = OnlineRecognizerConfig.builder()
        .setFeatureConfig(featureConfig())
        .setEnableEndpoint(false)
        .setMaxActivePaths(4)
    if (hotwordsFile == null) {
        config.setDecodingMethod("greedy_search")
    } else {
        model.setModelingUnit("bpe").setBpeVocab(directory.resolve("bpe.vocab").absolutePath)
        config.setDecodingMethod("modified_beam_search")
            .setHotwordsFile(hotwordsFile.absolutePath)
            .setHotwordsScore(2.5f)
    }
    return config.setOnlineModelConfig(model.build()).build()
}

private fun offlineConfig(directory: File, threads: Int): OfflineRecognizerConfig =
    OfflineRecognizerConfig.builder()
        .setFeatureConfig(featureConfig())
        .setOfflineModelConfig(OfflineModelConfig.builder()
            .setSenseVoice(OfflineSenseVoiceModelConfig.builder()
                .setModel(directory.resolve("model.int8.onnx").absolutePath)
                .setLanguage("auto")
                .setInverseTextNormalization(true)
                .build())
            .setTokens(directory.resolve("tokens.txt").absolutePath)
            .setNumThreads(threads)
            .build())
        .build()

private fun vadConfig(model: File): VadModelConfig = VadModelConfig.builder()
    .setSampleRate(RATE)
    .setSileroVadModelConfig(SileroVadModelConfig.builder()
        .setModel(model.absolutePath)
        .setWindowSize(RecordingSpeechBoundary.WINDOW_SAMPLES)
        .build())
    .build()

private class DesktopSherpaDecoder(
    private val recognizer: OnlineRecognizer,
    private val vad: Vad,
    private var stream: OnlineStream,
    private val hotwordsFile: File?,
) : RecordingDecoder {
    private val boundary = RecordingSpeechBoundary(vad::compute)
    private var closed = false
    private var text = ""
    private val tail = FloatArray(RATE * RecordingCapturePolicy.TAIL_SILENCE_SECONDS)
    private var inputFinished = false
    private var acceptedSamples = 0L
    private var streamStart = 0L
    private var decodedMs = 0L
    private var lead: RecordingUtteranceLead? = null
    private var lastToken: Long? = null

    override fun speechWindow(pcm: ShortArray): RecordingSpeechWindow {
        checkOpen()
        return boundary.accept(pcm)
    }

    override fun accept(pcm: ShortArray): RecordingRecognition {
        checkOpen()
        lead?.append(pcm)
        acceptedSamples += pcm.size
        return decode(pcm)
    }

    override fun restartAtOnset(onset: Int, pcm: ShortArray): RecordingRecognition {
        checkOpen()
        val history = lead ?: return accept(pcm)
        lead = null
        // 停顿里偶发的早期伪文本不能阻止对真实起声重新解码。
        val replay = history.replayFrom(onset, lastToken)
        if (replay != null) {
            startStream(streamStart + replay.start)
            decode(replay.pcm)
        }
        return accept(pcm)
    }

    private fun decode(pcm: ShortArray): RecordingRecognition {
        val audio = FloatArray(pcm.size) { pcm[it] / 32768f }
        stream.acceptWaveform(audio, RATE)
        var decoded = false
        while (recognizer.isReady(stream)) {
            recognizer.decode(stream)
            decodedMs += X_ASR_DECODE_STEP_MS
            decoded = true
        }
        if (decoded) {
            val result = recognizer.getResult(stream)
            text = result.text
            lastToken = if (text.isBlank()) null else recordingLastTokenSample(result.timestamps)
        }
        return RecordingRecognition(text, decodedMs)
    }
    override fun reset() {
        checkOpen()
        if (inputFinished) {
            startStream(acceptedSamples)
        } else {
            // 连续说话到达段落上限时，保留尚未解码的音频。
            recognizer.reset(stream)
        }
        lead = null
        text = ""
    }
    override fun nextUtterance() {
        checkOpen()
        startStream(acceptedSamples)
        lead = RecordingUtteranceLead()
    }
    private fun startStream(start: Long) {
        val previous = stream
        stream = recognizer.createStream()
        previous.release()
        streamStart = start
        decodedMs = start * 1_000 / RATE
        inputFinished = false
        text = ""
        lastToken = null
    }
    override fun finish(): String {
        checkOpen()
        if (inputFinished) return text
        inputFinished = true
        if (acceptedSamples == streamStart) return ""
        stream.acceptWaveform(tail, RATE)
        stream.inputFinished()
        while (recognizer.isReady(stream)) recognizer.decode(stream)
        text = recognizer.getResult(stream).text.ifBlank { text }
        return text
    }

    private fun checkOpen() = check(!closed) { "流式识别器已关闭" }

    override fun close() {
        if (closed) return
        closed = true
        AutoCloseable { hotwordsFile?.let { Files.deleteIfExists(it.toPath()) } }.use {
            AutoCloseable { recognizer.release() }.use {
                AutoCloseable { vad.release() }.use { stream.release() }
            }
        }
    }
}
