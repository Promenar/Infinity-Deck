package com.promenar.infinity.recording

import java.io.File

internal data class RecordingDecoderRequest(
    val directory: File?,
    val hotwords: List<RecordingHotword>,
    val vocabulary: Set<Char>,
)

internal fun interface RecordingDecoderFactory {
    fun create(request: RecordingDecoderRequest): RecordingDecoder
}
