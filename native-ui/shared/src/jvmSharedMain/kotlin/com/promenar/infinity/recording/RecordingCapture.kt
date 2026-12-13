package com.promenar.infinity.recording

import java.io.RandomAccessFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal typealias PlatformRecordingCapture = suspend (
    RecordingStore, RecordingSession, () -> CaptureCommand, WithRecordingDecoder,
    suspend () -> Unit, RecordingWaveformSampler, suspend (CaptureFrame) -> Unit,
) -> CaptureCommand

internal fun recordingCaptureFrom(createSource: () -> RecordingAudioSource): PlatformRecordingCapture =
    { store, session, command, decoder, started, waveform, frame ->
        withContext(Dispatchers.IO) {
            val source = createSource()
            try {
                RandomAccessFile(store.audio(session.id), "rw").use { audio ->
                    recordPcmAudio(
                        source, audio, session.audioBytes, RecordingStore.MAX_AUDIO_BYTES,
                        command = command, withDecoder = decoder, onCaptureStarted = started,
                        waveform = waveform, onFrame = frame,
                    )
                }
            } finally {
                (source as? AutoCloseable)?.close()
            }
        }
    }
