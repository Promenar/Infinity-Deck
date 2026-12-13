package com.promenar.infinity.recording

import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarization
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarizationConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationPyannoteModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig

internal object DesktopSherpaSpeakerEngine : RecordingSpeakerEngine by RecordingSpeakerAnalysis(::openDiarizer, ::openEmbedder)

private fun config(files: RecordingSpeakerModels) =
    SpeakerEmbeddingExtractorConfig.builder()
        .setModel(files.embedding.absolutePath)
        .setNumThreads(2)
        .build()

private fun openDiarizer(files: RecordingSpeakerModels): RecordingDiarizer {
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
    return object : RecordingDiarizer {
        override val sampleRate: Int get() = engine.getSampleRate()
        override fun process(samples: FloatArray): List<RecordingDiarizationSpan> =
            engine.process(samples).map { RecordingDiarizationSpan(it.start, it.end, it.speaker) }

        override fun close() = engine.release()
    }
}

private fun openEmbedder(files: RecordingSpeakerModels): RecordingEmbedder {
    DesktopSherpaRuntime.verifyNativeBindings()
    val extractor = SpeakerEmbeddingExtractor(config(files))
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
