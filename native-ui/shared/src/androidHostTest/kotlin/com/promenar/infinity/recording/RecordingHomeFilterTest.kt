package com.promenar.infinity.recording

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingHomeFilterTest {
    private val item = RecordingSession(
        "one", 0L, "春季会议", RecordingPhase.Finished,
        audioBytes = 600_000L * 32, organized = "Friday 讨论纪要",
    )

    @Test fun searchUsesTitleAndManuscriptTogetherWithFilter() {
        assertTrue(RecordingHomeFilter.All.matches(item, "春季"))
        assertTrue(RecordingHomeFilter.Organized.matches(item, "friday"))
        assertFalse(RecordingHomeFilter.Pending.matches(item, "纪要"))
        assertFalse(RecordingHomeFilter.All.matches(item, "夏季"))
        assertTrue(RecordingHomeFilter.Pending.matches(item.copy(organized = " "), ""))
    }

    @Test fun tenMinutesIncludesExactBoundary() {
        assertTrue(RecordingHomeFilter.LongForm.matches(item, ""))
        assertFalse(RecordingHomeFilter.LongForm.matches(item.copy(audioBytes = item.audioBytes - 32), ""))
    }

    @Test fun newRecordingCannotDiscardUncommittedText() {
        assertFalse(canFollowActiveRecording(true, "改动", "原文"))
        assertFalse(canFollowActiveRecording(true, "", "原文"))
        assertTrue(canFollowActiveRecording(true, "原文", "原文"))
        assertTrue(canFollowActiveRecording(false, "改动", "原文"))
    }
}
