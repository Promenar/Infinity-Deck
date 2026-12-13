package com.promenar.infinity.recording

import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarization
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarizationConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationPyannoteModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig

internal object RecordingSpeakerAnalysisAndroid : RecordingSpeakerEngine by RecordingSpeakerAnalysis(::openDiarizer, ::openEmbedder)

private fun config(files: RecordingSpeakerModels) =
    SpeakerEmbeddingExtractorConfig(model = files.embedding.absolutePath, numThreads = 2)

private fun openDiarizer(files: RecordingSpeakerModels): RecordingDiarizer {
    val engine = OfflineSpeakerDiarization(config = OfflineSpeakerDiarizationConfig(
        segmentation = OfflineSpeakerSegmentationModelConfig(
            pyannote = OfflineSpeakerSegmentationPyannoteModelConfig(model = files.segmentation.absolutePath),
            numThreads = 2,
        ),
        embedding = config(files),
    ))
    return object : RecordingDiarizer {
        override val sampleRate: Int get() = engine.sampleRate()
        override fun process(samples: FloatArray): List<RecordingDiarizationSpan> =
            engine.process(samples).map { RecordingDiarizationSpan(it.start, it.end, it.speaker) }

        override fun close() = engine.release()
    }
}

private fun openEmbedder(files: RecordingSpeakerModels): RecordingEmbedder {
    val extractor = SpeakerEmbeddingExtractor(config = config(files))
    return object : RecordingEmbedder {
        override fun vector(samples: FloatArray): List<Float> {
            val stream = extractor.createStream()
            try {
                stream.acceptWaveform(samples, SPEAKER_RATE)
                stream.inputFinished()
                return if (extractor.isReady(stream)) extractor.compute(stream).toList() else emptyList()
            } finally {
                stream.release()
            }
        }

        override fun close() = extractor.release()
    }
}
