package com.promenar.infinity.recording

internal data class RecordingTranscriptParagraph(
    val startMs: Long,
    val endMs: Long,
    val speakerId: Int?,
    val text: String,
    val segmentStartMsList: List<Long>,
)

internal fun groupRecordingTranscriptParagraphs(
    segments: List<RecordingSegment>,
    distinguishSpeakers: Boolean,
    maxGapMs: Long = 3_000L,
    maxDurationMs: Long = 35_000L,
    maxChars: Int = 140,
): List<RecordingTranscriptParagraph> {
    if (segments.isEmpty()) return emptyList()
    val ordered = segments.sortedBy { it.startMs }
    val first = ordered.first()
    var startMs = first.startMs
    var endMs = first.endMs
    var speakerId = first.speakerId.takeIf { distinguishSpeakers }
    var text = first.text.trim()
    var segmentStarts = mutableListOf(first.startMs)

    return buildList {
        for (next in ordered.drop(1)) {
            val gapMs = (next.startMs - endMs).coerceAtLeast(0L)
            val spanMs = (next.endMs - startMs).coerceAtLeast(0L)
            val joined = joinRecordingParagraphText(text, next.text, gapMs)
            if ((!distinguishSpeakers || speakerId == next.speakerId) &&
                gapMs <= maxGapMs && spanMs <= maxDurationMs && joined.length <= maxChars
            ) {
                endMs = maxOf(endMs, next.endMs)
                text = joined
                segmentStarts += next.startMs
            } else {
                add(RecordingTranscriptParagraph(startMs, endMs, speakerId, text, segmentStarts))
                startMs = next.startMs
                endMs = next.endMs
                speakerId = next.speakerId.takeIf { distinguishSpeakers }
                text = next.text.trim()
                segmentStarts = mutableListOf(next.startMs)
            }
        }
        add(RecordingTranscriptParagraph(startMs, endMs, speakerId, text, segmentStarts))
    }
}

private const val CJK_PARAGRAPH_PUNCTUATION = "，。！？；：、…"
private const val ASCII_PARAGRAPH_PUNCTUATION = ".!?,;:"
private const val PARAGRAPH_CLOSING_PUNCTUATION = CJK_PARAGRAPH_PUNCTUATION + ASCII_PARAGRAPH_PUNCTUATION + "）)】」』'\""

private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9'

internal fun joinRecordingParagraphText(left: String, right: String, gapMs: Long): String {
    val trimmedLeft = left.trim()
    val trimmedRight = right.trim()
    if (trimmedLeft.isEmpty()) return trimmedRight
    if (trimmedRight.isEmpty()) return trimmedLeft
    val last = trimmedLeft.last()
    val first = trimmedRight.first()
    return when {
        last in CJK_PARAGRAPH_PUNCTUATION || first in PARAGRAPH_CLOSING_PUNCTUATION -> trimmedLeft + trimmedRight
        last in ASCII_PARAGRAPH_PUNCTUATION || (last.isAsciiLetterOrDigit() && first.isAsciiLetterOrDigit()) ->
            "$trimmedLeft $trimmedRight"
        gapMs >= 700L && Character.UnicodeScript.of(trimmedLeft.codePointBefore(trimmedLeft.length)) == Character.UnicodeScript.HAN ->
            "$trimmedLeft，$trimmedRight"
        else -> trimmedLeft + trimmedRight
    }
}

internal fun recordingParagraphAt(paragraphs: List<RecordingTranscriptParagraph>, positionMs: Long): Int =
    paragraphs.indexOfLast { it.startMs <= positionMs }

internal data class RecordingWaveformSpeakerSpan(
    val startFraction: Float,
    val endFraction: Float,
    val speakerId: Int,
)

internal fun buildRecordingWaveformSpeakerSpans(
    segments: List<RecordingSegment>,
    durationMs: Long,
    distinguishSpeakers: Boolean,
    mergeGapMs: Long = 1_500L,
): List<RecordingWaveformSpeakerSpan> {
    if (!distinguishSpeakers || durationMs <= 0L) return emptyList()
    val turns = segments.mapNotNull { segment ->
        val speakerId = segment.speakerId ?: return@mapNotNull null
        val start = segment.startMs.coerceIn(0L, durationMs)
        val end = segment.endMs.coerceIn(0L, durationMs)
        if (end > start) RecordingSpeakerTurn(start, end, speakerId) else null
    }.sortedBy { it.startMs }
    if (turns.map { it.speakerId }.distinct().size < 2) return emptyList()

    val merged = mutableListOf<RecordingSpeakerTurn>()
    for (turn in turns) {
        val previous = merged.lastOrNull()
        if (previous == null) {
            merged += turn
        } else if (previous.speakerId == turn.speakerId && turn.startMs - previous.endMs <= mergeGapMs) {
            merged[merged.lastIndex] = previous.copy(endMs = maxOf(previous.endMs, turn.endMs))
        } else {
            val start = maxOf(previous.endMs, turn.startMs)
            if (turn.endMs > start) merged += turn.copy(startMs = start)
        }
    }
    return merged.map { turn ->
        RecordingWaveformSpeakerSpan(
            (turn.startMs.toFloat() / durationMs).coerceIn(0f, 1f),
            (turn.endMs.toFloat() / durationMs).coerceIn(0f, 1f),
            turn.speakerId,
        )
    }
}

internal data class RecordingWaveformScrubPreview(
    val positionMs: Long,
    val fraction: Float,
    val speakerId: Int?,
    val text: String,
    val isPauseGap: Boolean,
    val paragraphIndex: Int,
)

internal fun resolveRecordingWaveformScrubPreview(
    segments: List<RecordingSegment>,
    paragraphs: List<RecordingTranscriptParagraph>,
    durationMs: Long,
    positionMs: Long,
    distinguishSpeakers: Boolean,
): RecordingWaveformScrubPreview {
    val clampedMs = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
    val fraction = if (durationMs > 0L) (clampedMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    if (paragraphs.isEmpty()) {
        return RecordingWaveformScrubPreview(clampedMs, fraction, null, "", isPauseGap = false, paragraphIndex = -1)
    }

    val coveringIndex = paragraphs.indexOfLast { clampedMs in it.startMs..it.endMs }
    val isPauseGap = coveringIndex < 0
    val index = if (isPauseGap) {
        paragraphs.indexOfFirst { it.startMs > clampedMs }.takeIf { it >= 0 } ?: paragraphs.lastIndex
    } else coveringIndex
    val paragraph = paragraphs[index]
    val text = if (isPauseGap || paragraph.text.length <= 80) paragraph.text
    else focusedRecordingParagraphText(segments, paragraph, clampedMs)
    return RecordingWaveformScrubPreview(
        clampedMs, fraction, paragraph.speakerId.takeIf { distinguishSpeakers }, text, isPauseGap, index,
    )
}

private fun focusedRecordingParagraphText(
    segments: List<RecordingSegment>,
    paragraph: RecordingTranscriptParagraph,
    positionMs: Long,
): String {
    val starts = paragraph.segmentStartMsList.toSet()
    val matching = segments.filter { it.startMs in starts }.sortedBy { it.startMs }
    val focusIndex = matching.indexOfLast { positionMs in it.startMs..it.endMs }.takeIf { it >= 0 }
        ?: matching.indexOfLast { it.startMs <= positionMs }

    // 按原始段落顺序定位文本，避免重复说出的内容始终跳回第一次出现的位置。
    var offset = 0
    var start = -1
    for (index in 0..focusIndex) {
        val rawText = matching[index].text.trim()
        if (rawText.isEmpty()) continue
        val found = paragraph.text.indexOf(rawText, offset)
        if (index == focusIndex) start = found
        if (found >= 0) offset = found + rawText.length
    }
    if (start < 0) {
        val progress = (positionMs - paragraph.startMs).toDouble() / (paragraph.endMs - paragraph.startMs).coerceAtLeast(1L)
        start = (progress * paragraph.text.length).toInt()
    }
    start = start.coerceIn(0, paragraph.text.lastIndex)
    // 按比例定位时保留完整的补充平面字符。
    if (start > 0 && Character.isLowSurrogate(paragraph.text[start]) && Character.isHighSurrogate(paragraph.text[start - 1])) {
        start--
    }
    return if (start > 0) "…${paragraph.text.substring(start)}" else paragraph.text
}
