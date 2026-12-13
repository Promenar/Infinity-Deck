package com.promenar.infinity.recording

import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarization
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarizationConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationPyannoteModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.roundToLong

internal object DesktopSherpaSpeakerEngine {
    private const val RATE = RecordingCapturePolicy.SAMPLE_RATE
    private const val WINDOW_MS = 60_000L
    private const val MATCH = 0.62f
    private const val MIN_SAMPLE_MS = 1_200L
    private const val MAX_SAMPLE_MS = 15_000L

    private fun config(files: RecordingSpeakerModels) =
        SpeakerEmbeddingExtractorConfig.builder()
            .setModel(files.embedding.absolutePath)
            .setNumThreads(2)
            .build()

    suspend fun analyze(
        files: RecordingSpeakerModels,
        wav: File,
        durationMs: Long,
        people: List<RecordingVoicePerson>,
        onProgress: suspend (Float) -> Unit,
    ): RecordingSpeakerResult = withContext(Dispatchers.IO) {
        require(durationMs >= 0) { "录音时长不能为负数" }
        require(files.segmentation.isFile && files.segmentation.canRead()) { "无法读取说话人分离模型" }
        require(files.embedding.isFile && files.embedding.canRead()) { "无法读取声纹模型" }
        DesktopSherpaRuntime.verifyNativeBindings()
        val segmentation = OfflineSpeakerSegmentationModelConfig.builder()
            .setPyannote(OfflineSpeakerSegmentationPyannoteModelConfig.builder()
                .setModel(files.segmentation.absolutePath)
                .build())
            .setNumThreads(2)
            .build()
        val engine = OfflineSpeakerDiarization(OfflineSpeakerDiarizationConfig.builder()
            .setSegmentation(segmentation)
            .setEmbedding(config(files))
            .build())
        try {
            require(engine.getSampleRate() == RATE) { "说话人分离模型必须使用 16 kHz 采样率" }
            val embedding = SpeakerEmbeddingExtractor(config(files))
            try {
                val profiles = mutableListOf<List<Float>>()
                val counts = mutableListOf<Int>()
                val turns = mutableListOf<RecordingSpeakerTurn>()
                val coroutine = currentCoroutineContext()
                RandomAccessFile(wav, "r").use { file ->
                    val bytes = file.length() - RecordingStore.WAV_HEADER_BYTES
                    require(bytes >= 0 && durationMs <= bytes / 32L) { "录音文件短于声明的时长" }
                    var cursor = 0L
                    while (cursor < durationMs) {
                        coroutine.ensureActive()
                        val end = minOf(cursor + WINDOW_MS, durationMs)
                        val samples = readPcm(file, cursor, end)
                        // 每个窗口前后检查取消，原生推理只持有当前窗口的 PCM。
                        val found = engine.process(samples).sortedBy { it.start }
                        coroutine.ensureActive()
                        val mapped = mutableMapOf<Int, Int>()
                        for ((local, spans) in found.groupBy { it.speaker }) {
                            val longest = spans.maxBy { it.end - it.start }
                            val begin = (longest.start * RATE).toInt().coerceIn(0, samples.size)
                            val length = minOf((longest.end * RATE).toInt(), samples.size) - begin
                            val vector = if (length >= RATE * MIN_SAMPLE_MS / 1_000) {
                                embeddingVector(embedding, samples.copyOfRange(begin, begin + minOf(length, RATE * 8)))
                            } else emptyList()
                            val best = profiles.indices.filterNot(mapped.values::contains)
                                .maxByOrNull { recordingCosine(vector, profiles[it]) }
                                ?.takeIf { recordingCosine(vector, profiles[it]) >= MATCH }
                            val global = if (best == null) {
                                profiles += vector
                                counts += 1
                                profiles.lastIndex
                            } else {
                                val count = counts[best]
                                profiles[best] = profiles[best].zip(vector) { a, b -> (a * count + b) / (count + 1) }
                                counts[best] = count + 1
                                best
                            }
                            mapped[local] = global
                        }
                        found.forEach {
                            val start = cursor + (it.start * 1_000).roundToLong().coerceIn(0L, end - cursor)
                            val stop = cursor + (it.end * 1_000).roundToLong().coerceIn(0L, end - cursor)
                            if (stop > start) turns += RecordingSpeakerTurn(start, stop, mapped.getValue(it.speaker))
                        }
                        cursor = end
                        onProgress(cursor.toFloat() / durationMs)
                    }
                }
                val matched = mutableSetOf<String>()
                val speakers = profiles.mapIndexed { index, vector ->
                    val match = people.asSequence().filterNot { it.id in matched }.mapNotNull { person ->
                        person.samples.maxOfOrNull { recordingCosine(vector, it.embedding) }?.let { person to it }
                    }.maxByOrNull { it.second }?.takeIf { it.second >= MATCH }
                    match?.first?.id?.let(matched::add)
                    RecordingSpeaker(index, match?.first?.name.orEmpty(), match?.first?.id, match?.second)
                }
                RecordingSpeakerResult(turns, speakers)
            } finally {
                embedding.release()
            }
        } finally {
            engine.release()
        }
    }

    fun sample(
        files: RecordingSpeakerModels,
        wav: File,
        segment: RecordingSegment,
        title: String,
    ): RecordingVoiceSample {
        val end = minOf(segment.endMs, segment.startMs + MAX_SAMPLE_MS)
        require(end - segment.startMs >= MIN_SAMPLE_MS) { "声纹样本至少需要 1.2 秒" }
        val input = RandomAccessFile(wav, "r").use { readPcm(it, segment.startMs, end) }
        return sample(files, input, title)
    }

    fun sample(files: RecordingSpeakerModels, input: FloatArray, title: String): RecordingVoiceSample {
        val duration = input.size * 1_000L / RATE
        require(duration in MIN_SAMPLE_MS..MAX_SAMPLE_MS) { "声纹样本时长必须在 1.2 到 15 秒之间" }
        require(input.any { kotlin.math.abs(it) >= 0.025f }) { "声纹样本音量过低" }
        require(files.embedding.isFile && files.embedding.canRead()) { "无法读取声纹模型" }
        DesktopSherpaRuntime.verifyNativeBindings()
        val extractor = SpeakerEmbeddingExtractor(config(files))
        try {
            val vector = embeddingVector(extractor, input)
            check(vector.size == 192 && vector.all(Float::isFinite)) { "声纹模型返回的嵌入无效" }
            return RecordingVoiceSample(source = title.take(100), durationMs = duration, embedding = vector)
        } finally {
            extractor.release()
        }
    }

    private fun embeddingVector(extractor: SpeakerEmbeddingExtractor, samples: FloatArray): List<Float> {
        val stream = extractor.createStream()
        try {
            stream.acceptWaveform(samples, RATE)
            stream.inputFinished()
            return if (extractor.isReady(stream)) extractor.compute(stream).toList() else emptyList()
        } finally {
            stream.release()
        }
    }

    private fun readPcm(file: RandomAccessFile, start: Long, end: Long): FloatArray {
        require(start >= 0 && end >= start && end - start <= WINDOW_MS) { "录音读取窗口无效" }
        val bytes = ByteArray(((end - start) * 32L).toInt())
        file.seek(RecordingStore.WAV_HEADER_BYTES + start * 32L)
        file.readFully(bytes)
        return FloatArray(bytes.size / 2) { index ->
            val offset = index * 2
            ((bytes[offset].toInt() and 0xff) or (bytes[offset + 1].toInt() shl 8)).toShort() / 32768f
        }
    }
}
