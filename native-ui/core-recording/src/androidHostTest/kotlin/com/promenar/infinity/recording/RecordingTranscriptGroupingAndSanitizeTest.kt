package com.promenar.infinity.recording

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingTranscriptGroupingAndSanitizeTest {
    private val firstLink = "[00:01](recording://seek/1000)"
    private val secondLink = "[00:02](recording://seek/2000)"

    @Test fun removesStandaloneSeekRowsAndPreservesInlineLinks() {
        val inline = "核对 $firstLink 中的内容"
        val bullet = "- $secondLink"
        val external = "[文档](https://example.org)"
        val markdown = "$firstLink\n正文\n  $firstLink\t$secondLink  \n$inline\n$bullet\n$external\n$secondLink"

        assertEquals("正文\n$inline\n$bullet\n$external", stripStandaloneRecordingSeekLines(markdown))
        assertEquals("", stripStandaloneRecordingSeekLines("$firstLink\n$secondLink"))
    }

    @Test fun preservesBacktickAndTildeFencesIncludingUnclosedFence() {
        val fenced = "```text\n$firstLink\n\n\n$secondLink\n```\n\n~~~\n$secondLink\n~~~"
        val unclosed = "```text\n$firstLink\n$secondLink"

        assertEquals(fenced, stripStandaloneRecordingSeekLines("$firstLink\n$fenced\n$secondLink"))
        assertEquals(unclosed, stripStandaloneRecordingSeekLines("$firstLink\n$unclosed"))
    }

    @Test fun collapsesOnlyBlankLinesAffectedBySeekRemovalAndIsIdempotent() {
        val markdown = "甲\n\n\n$firstLink\n\n$secondLink\n\n\n乙\n\n\n丙"
        val sanitized = stripStandaloneRecordingSeekLines(markdown)

        assertEquals("甲\n\n乙\n\n\n丙", sanitized)
        assertEquals(sanitized, stripStandaloneRecordingSeekLines(sanitized))
        assertEquals("甲\n\n\n乙", stripStandaloneRecordingSeekLines("甲\n\n\n乙"))
    }

    @Test fun sanitizesRecordingMarkdownAndExportDocumentsWithoutChangingRawText() {
        val organized = "结论\n\n$firstLink $secondLink\n\n下一步"
        val raw = "原始转写 $firstLink"
        val session = RecordingSession("id", 0, "会议", organized = organized,
            segments = listOf(RecordingSegment(1_000, 2_000, raw)))
        val exporter = RecordingExporter(cacheDir = { File(".") })

        assertEquals("# 会议\n\n## 整理稿\n\n结论\n\n下一步\n\n## 原始转写\n\n- 00:01 $raw",
            recordingMarkdown(session))
        val combined = exporter.buildDocument(session, RecordingExportScope.ORGANIZED_AND_RAW)
        assertEquals("结论\n\n下一步", combined.organizedMarkdown)
        assertEquals(listOf(RecordingExportLine("00:01", null, raw)), combined.rawSegments)
        val organizedOnly = exporter.buildDocument(session, RecordingExportScope.ORGANIZED_ONLY)
        assertEquals(combined.organizedMarkdown, organizedOnly.organizedMarkdown)
        assertTrue(organizedOnly.rawSegments.isEmpty())
        val rawOnly = exporter.buildDocument(session, RecordingExportScope.RAW_ONLY)
        assertNull(rawOnly.organizedMarkdown)
        assertEquals(combined.rawSegments, rawOnly.rawSegments)

        val linksOnly = session.copy(organized = firstLink)
        assertFalse(recordingMarkdown(linksOnly).contains("## 整理稿"))
        assertNull(exporter.buildDocument(linksOnly, RecordingExportScope.ORGANIZED_ONLY).organizedMarkdown)
        assertEquals(organized, session.organized)
    }

    @Test fun groupsEmptyAndSingleSegmentsWithoutDiscardingOversizedOrBlankSegments() {
        assertTrue(groupRecordingTranscriptParagraphs(emptyList(), true).isEmpty())
        val text = "长".repeat(141)
        val segment = RecordingSegment(100, 40_100, " $text ", 2)
        assertEquals(listOf(RecordingTranscriptParagraph(100, 40_100, 2, text, listOf(100L))),
            groupRecordingTranscriptParagraphs(listOf(segment), true))
        assertEquals(listOf(RecordingTranscriptParagraph(100, 40_100, null, text, listOf(100L))),
            groupRecordingTranscriptParagraphs(listOf(segment), false))
        assertEquals(listOf(RecordingTranscriptParagraph(10, 20, null, "", listOf(10L))),
            groupRecordingTranscriptParagraphs(listOf(RecordingSegment(10, 20, " \t ")), false))
    }

    @Test fun groupsChronologicallyAndSplitsAtGapAndSpeakerBoundaries() {
        val segments = listOf(
            RecordingSegment(0, 1_000, "第一句", 1),
            RecordingSegment(4_000, 5_000, "第二句", 1),
            RecordingSegment(8_001, 9_000, "第三句", 1),
            RecordingSegment(9_100, 10_000, "第四句", 2),
            RecordingSegment(10_100, 11_000, "第五句"),
        )

        val separated = groupRecordingTranscriptParagraphs(segments.reversed(), true)
        assertEquals(listOf(
            RecordingTranscriptParagraph(0, 5_000, 1, "第一句，第二句", listOf(0L, 4_000L)),
            RecordingTranscriptParagraph(8_001, 9_000, 1, "第三句", listOf(8_001L)),
            RecordingTranscriptParagraph(9_100, 10_000, 2, "第四句", listOf(9_100L)),
            RecordingTranscriptParagraph(10_100, 11_000, null, "第五句", listOf(10_100L)),
        ), separated)
        val combined = groupRecordingTranscriptParagraphs(segments, false)
        assertEquals(listOf("第一句，第二句", "第三句第四句第五句"), combined.map { it.text })
        assertTrue(combined.all { it.speakerId == null })
        assertEquals(segments.map { it.startMs }, combined.flatMap { it.segmentStartMsList })
    }

    @Test fun respectsInclusiveDurationAndJoinedCharacterLimits() {
        val durationSegments = listOf(
            RecordingSegment(0, 20_000, "甲"),
            RecordingSegment(20_000, 35_000, "乙"),
            RecordingSegment(35_000, 35_001, "丙"),
        )
        assertEquals(listOf("甲乙", "丙"), groupRecordingTranscriptParagraphs(durationSegments, false).map { it.text })

        val charSegments = listOf(
            RecordingSegment(0, 1_000, "a".repeat(137)),
            RecordingSegment(1_000, 2_000, "bc"),
            RecordingSegment(2_000, 3_000, "d"),
        )
        val grouped = groupRecordingTranscriptParagraphs(charSegments, false)
        assertEquals(listOf(140, 1), grouped.map { it.text.length })
        assertEquals("a".repeat(137) + " bc", grouped.first().text)
        assertEquals(listOf(0L, 1_000L), grouped.first().segmentStartMsList)
        assertEquals(listOf("甲乙", "丙"), groupRecordingTranscriptParagraphs(
            durationSegments, false, maxGapMs = 0, maxDurationMs = 50_000, maxChars = 2,
        ).map { it.text })
    }

    @Test fun overlappingSegmentsPreserveTheFullTimeRangeAndEveryStart() {
        val segments = listOf(
            RecordingSegment(0, 5_000, "甲", 1),
            RecordingSegment(1_000, 2_000, "乙", 1),
            RecordingSegment(5_000, 6_000, "丙", 1),
        )
        assertEquals(listOf(RecordingTranscriptParagraph(0, 6_000, 1, "甲乙丙", listOf(0L, 1_000L, 5_000L))),
            groupRecordingTranscriptParagraphs(segments, true, maxGapMs = 0))
    }

    @Test fun joinsTrimmedChineseAndEnglishTextAccordingToPunctuationAndPause() {
        assertEquals("内容", joinRecordingParagraphText(" \t ", " 内容 ", 0))
        assertEquals("内容", joinRecordingParagraphText(" 内容 ", " \t ", 0))
        assertEquals("", joinRecordingParagraphText(" ", " ", 1_000))
        for (punctuation in "，。！？；：、…") {
            assertEquals("甲${punctuation}乙", joinRecordingParagraphText("甲$punctuation", "乙", 700))
        }
        for (punctuation in "，。！？；：、….,!?;:）)】」』'\"") {
            assertEquals("甲${punctuation}乙", joinRecordingParagraphText("甲", "${punctuation}乙", 700))
        }
        for (punctuation in ".!?,;:") {
            assertEquals("Hello${punctuation} world", joinRecordingParagraphText("Hello$punctuation", "world", 0))
        }
        assertEquals("Hello!", joinRecordingParagraphText("Hello", "!", 1_000))
        assertEquals("Hello world", joinRecordingParagraphText(" Hello ", " world ", 0))
        assertEquals("v2 3D", joinRecordingParagraphText("v2", "3D", 0))
        assertEquals("甲乙", joinRecordingParagraphText("甲", "乙", 699))
        assertEquals("甲，乙", joinRecordingParagraphText("甲", "乙", 700))
        assertEquals("𠀀，乙", joinRecordingParagraphText("𠀀", "乙", 700))
        assertEquals("中文English", joinRecordingParagraphText("中文", "English", 0))
        assertEquals("English中文", joinRecordingParagraphText("English", "中文", 1_000))
    }

    @Test fun paragraphIndexUsesLastStartAtOrBeforePositionEvenInGaps() {
        val paragraphs = listOf(
            RecordingTranscriptParagraph(1_000, 2_000, null, "甲", listOf(1_000L)),
            RecordingTranscriptParagraph(4_000, 5_000, null, "乙", listOf(4_000L)),
            RecordingTranscriptParagraph(4_000, 6_000, null, "丙", listOf(4_000L)),
        )
        assertEquals(-1, recordingParagraphAt(emptyList(), 0))
        assertEquals(-1, recordingParagraphAt(paragraphs, 999))
        assertEquals(0, recordingParagraphAt(paragraphs, 1_000))
        assertEquals(0, recordingParagraphAt(paragraphs, 3_000))
        assertEquals(2, recordingParagraphAt(paragraphs, 4_000))
        assertEquals(2, recordingParagraphAt(paragraphs, 99_000))
    }

    @Test fun waveformSpansRequireSpeakerDistinctionAndTwoValidSpeakers() {
        val first = RecordingSegment(0, 3_000, "甲", 1)
        val second = RecordingSegment(3_000, 5_000, "乙", 2)
        val unknown = RecordingSegment(3_000, 5_000, "未知")
        assertTrue(buildRecordingWaveformSpeakerSpans(listOf(first, second), 5_000, false).isEmpty())
        assertTrue(buildRecordingWaveformSpeakerSpans(listOf(first, second), 0, true).isEmpty())
        assertTrue(buildRecordingWaveformSpeakerSpans(listOf(first, second), -1, true).isEmpty())
        assertTrue(buildRecordingWaveformSpeakerSpans(emptyList(), 5_000, true).isEmpty())
        assertTrue(buildRecordingWaveformSpeakerSpans(listOf(first, unknown), 5_000, true).isEmpty())
        assertTrue(buildRecordingWaveformSpeakerSpans(listOf(first, second.copy(startMs = 5_000)), 5_000, true).isEmpty())
    }

    @Test fun waveformSpansMergeNearbySameSpeakerAndClampDifferentSpeakerOverlap() {
        val segments = listOf(
            RecordingSegment(-500, 1_000, "甲", 1),
            RecordingSegment(500, 900, "重叠", 1),
            RecordingSegment(2_500, 3_000, "乙", 1),
            RecordingSegment(4_600, 6_000, "丙", 1),
            RecordingSegment(5_000, 5_500, "被覆盖", 2),
            RecordingSegment(5_800, 7_000, "丁", 2),
            RecordingSegment(7_500, 12_000, "戊", 2),
            RecordingSegment(10_000, 11_000, "超出范围", 3),
        )
        val spans = buildRecordingWaveformSpeakerSpans(segments.reversed(), 10_000, true)
        assertEquals(listOf(
            RecordingWaveformSpeakerSpan(0f, .3f, 1),
            RecordingWaveformSpeakerSpan(.46f, .6f, 1),
            RecordingWaveformSpeakerSpan(.6f, 1f, 2),
        ), spans)
        assertTrue(spans.all { it.startFraction in 0f..1f && it.endFraction in it.startFraction..1f })
        assertTrue(spans.zipWithNext().all { (left, right) -> left.endFraction <= right.startFraction })
        assertEquals(4, buildRecordingWaveformSpeakerSpans(segments, 10_000, true, mergeGapMs = 500).size)
    }

    @Test fun scrubPreviewClampsPositionForEmptyParagraphsAndInvalidDuration() {
        assertEquals(RecordingWaveformScrubPreview(0, 0f, null, "", false, -1),
            resolveRecordingWaveformScrubPreview(emptyList(), emptyList(), 5_000, -100, true))
        assertEquals(RecordingWaveformScrubPreview(5_000, 1f, null, "", false, -1),
            resolveRecordingWaveformScrubPreview(emptyList(), emptyList(), 5_000, 8_000, true))
        assertEquals(RecordingWaveformScrubPreview(0, 0f, null, "", false, -1),
            resolveRecordingWaveformScrubPreview(emptyList(), emptyList(), -1, 8_000, true))
    }

    @Test fun scrubPreviewReturnsShortTextAndResolvesSilenceToNextOrLastParagraph() {
        val segments = listOf(RecordingSegment(1_000, 2_000, "甲", 1), RecordingSegment(4_000, 5_000, "乙", 2))
        val paragraphs = groupRecordingTranscriptParagraphs(segments, true)
        fun preview(position: Long, speakers: Boolean = true) =
            resolveRecordingWaveformScrubPreview(segments, paragraphs, 10_000, position, speakers)

        assertEquals(RecordingWaveformScrubPreview(0, 0f, 1, "甲", true, 0), preview(-50))
        assertEquals(RecordingWaveformScrubPreview(1_500, .15f, 1, "甲", false, 0), preview(1_500))
        assertEquals(RecordingWaveformScrubPreview(2_000, .2f, 1, "甲", false, 0), preview(2_000))
        assertEquals(RecordingWaveformScrubPreview(3_000, .3f, 2, "乙", true, 1), preview(3_000))
        assertEquals(RecordingWaveformScrubPreview(4_000, .4f, 2, "乙", false, 1), preview(4_000))
        assertEquals(RecordingWaveformScrubPreview(10_000, 1f, 2, "乙", true, 1), preview(12_000))
        assertNull(preview(1_500, false).speakerId)
        assertNull(preview(3_000, false).speakerId)
    }

    @Test fun scrubPreviewPrefersLastOverlappingParagraphAndFallsBackToEarlierCoveringParagraph() {
        val segments = listOf(RecordingSegment(0, 5_000, "甲", 1), RecordingSegment(2_000, 3_000, "乙", 2))
        val paragraphs = groupRecordingTranscriptParagraphs(segments, true)
        fun preview(position: Long) = resolveRecordingWaveformScrubPreview(segments, paragraphs, 5_000, position, true)

        assertEquals(1, preview(2_000).paragraphIndex)
        assertEquals("乙", preview(3_000).text)
        assertEquals(0, preview(4_000).paragraphIndex)
        assertFalse(preview(4_000).isPauseGap)
    }

    @Test fun longScrubExcerptFollowsRawSegmentsIncludingRepeatedTextAndInternalPauses() {
        val repeated = "重复内容".repeat(8)
        val last = "最后一段".repeat(6)
        val segments = listOf(
            RecordingSegment(0, 1_000, repeated, 1),
            RecordingSegment(1_500, 2_500, repeated, 1),
            RecordingSegment(3_000, 4_000, last, 1),
        )
        val paragraphs = groupRecordingTranscriptParagraphs(segments, true)
        fun preview(position: Long) = resolveRecordingWaveformScrubPreview(segments.reversed(), paragraphs, 5_000, position, true)

        assertEquals(repeated + repeated + last, preview(500).text)
        assertEquals("…$repeated$last", preview(2_000).text)
        assertEquals("…$repeated$last", preview(2_750).text)
        assertFalse(preview(2_750).isPauseGap)
        assertEquals("…$last", preview(3_500).text)
        assertEquals(1, preview(3_500).speakerId)
        assertEquals(paragraphs.single().text, preview(4_500).text)
    }

    @Test fun longScrubExcerptFallsBackToProportionalPositionWhenRawTextIsUnavailable() {
        val text = "甲".repeat(40) + "乙".repeat(40) + "丙".repeat(40)
        val paragraph = RecordingTranscriptParagraph(0, 3_000, 1, text, listOf(0L))
        val preview = resolveRecordingWaveformScrubPreview(
            listOf(RecordingSegment(0, 3_000, "不匹配", 1)), listOf(paragraph), 3_000, 1_500, true,
        )
        assertEquals("…" + text.substring(60), preview.text)
        assertEquals("…" + text.substring(60),
            resolveRecordingWaveformScrubPreview(emptyList(), listOf(paragraph), 3_000, 1_500, true).text)
    }

    @Test fun reassignsSelectedSegmentsWhilePreservingSpeakerMetadataAndLegacyMoves() {
        val segments = listOf(
            RecordingSegment(0, 100, "甲", 1),
            RecordingSegment(100, 200, "乙", 1),
            RecordingSegment(200, 300, "丙", 1),
            RecordingSegment(200, 400, "丁", 2),
        )
        val speakers = listOf(RecordingSpeaker(1, "甲"), RecordingSpeaker(2, "乙"))
        val session = RecordingSession("id", 0, "会议", segments = segments, speakers = speakers)
        val moved = session.withSpeakerChange(1, 2, setOf(0L, 200L, 999L))

        assertEquals(listOf(segments[0].copy(speakerId = 2), segments[1], segments[2].copy(speakerId = 2), segments[3]), moved.segments)
        assertEquals(speakers, moved.speakers)
        assertTrue(moved.speakerAssignmentsEdited)
        assertEquals(segments, session.segments)
        assertEquals(segments, session.withSpeakerChange(1, 2, emptySet()).segments)
        assertEquals(speakers, session.withSpeakerChange(1, 2, setOf(0L, 100L, 200L)).speakers)
        assertEquals(session.withSpeakerChange(1, 2, setOf(100L)), session.withSpeakerChange(1, 2, 100L))
        val all = session.withSpeakerChange(1, 2)
        assertEquals(listOf(2, 2, 2, 2), all.segments.map { it.speakerId })
        assertEquals(listOf(speakers[1]), all.speakers)
        assertEquals(all, session.withSpeakerChange(1, 2, segmentStartMsSet = null))
        assertEquals(speakers, session.withSpeakerChange(1, 1).speakers)
    }
}
