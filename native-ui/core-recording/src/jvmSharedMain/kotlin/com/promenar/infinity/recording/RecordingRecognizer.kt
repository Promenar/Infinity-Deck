package com.promenar.infinity.recording

import java.io.File

data class RecordingDecoderRequest(
    val directory: File?,
    val hotwords: List<RecordingHotword>,
    val vocabulary: Set<Char>,
)

fun interface RecordingDecoderFactory {
    fun create(request: RecordingDecoderRequest): RecordingDecoder
}
