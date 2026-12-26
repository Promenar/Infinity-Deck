package com.promenar.infinity.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingVoiceprintTest {
    private val turns = listOf(
        RecordingWaveformSpeakerSpan(0f, .25f, 0),
        RecordingWaveformSpeakerSpan(.25f, .50f, 1),
        RecordingWaveformSpeakerSpan(.75f, 1f, 0),
    )

    @Test fun playbackUsesHalfOpenIntervalsAndLeavesGapsUnassigned() {
        val view = voiceprintProfile(List(8) { 1f }, turns)
        assertEquals(listOf(0, 0, 1, 1, -1, -1, 0, 0), view.speakers.toList())
        assertEquals(1, view.speakerAt(.25f))
        assertEquals(-1, view.speakerAt(.5f))
        assertEquals(0, view.speakerAt(1f))
    }

    @Test fun noInventedPeaksWhenMissingSilentOrBetweenTwoSpeakers() {
        val empty = voiceprintProfile(emptyList(), emptyList())
        assertEquals(0, empty.levels.size)
        assertEquals(-1, empty.speakerAt(.5f))
        val view = voiceprintProfile(listOf(-1f, 1f, .2f, 0f, 0f, Float.NaN, 1.2f, 0f), turns)
        assertEquals(listOf(0f, 1f, .2f, 0f, 0f, 0f, 1f, 0f), view.levels.toList())
        assertEquals(0f, view.silk[3], 0f)
        assertEquals(0f, view.silk[5], 0f)
        assertEquals(.2f, view.silk[2], .0001f)
        assertTrue(view.silk.all { it in 0f..1f })
    }

    @Test fun liveTimelineAnchorsRecentSamplesAtTheRightAndClipsSpeakerHistory() {
        val view = voiceprintProfile(List(3) { .8f }, turns, liveDurationMs = 1000)
        assertEquals(160, view.levels.size)
        assertTrue(view.levels.take(157).all { it == 0f })
        assertEquals(listOf(0, 0, 0), view.speakers.takeLast(3))
        assertEquals(-1, view.speakers[156])
        val long = voiceprintProfile(List(160) { .9f }, turns, liveDurationMs = 32000)
        assertEquals(-1, long.speakers[0])
        assertEquals(0, long.speakers[80])
        assertEquals(0, long.speakers[159])
    }
}
