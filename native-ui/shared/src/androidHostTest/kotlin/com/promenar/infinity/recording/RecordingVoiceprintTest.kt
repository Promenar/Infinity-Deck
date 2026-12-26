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

    @Test fun narrowDisplayKeepsPhysicalSpacingAndPreservesTheOriginalPeaks() {
        val samples = MutableList(512) { .4f }.apply { this[13] = 1f }
        val profile = voiceprintProfile(samples, emptyList())
        val accents = profile.peakColumns(widthPx = 384f, density = 2.625f)
        assertTrue(accents.count { it } in 100..130)
        assertTrue(accents[13])
        assertEquals(samples, profile.levels.toList())
        assertTrue(profile.peakColumns(680f, 1f).all { it })
        assertTrue(profile.peakColumns(384f, 1f).count { it } in 290..300)
    }

    @Test fun evenOneDisplayColumnSeparatesSpeakersAndSilence() {
        val profile = voiceprintProfile(listOf(1f, .7f, .4f, 0f, .6f, 0f, .3f, .5f), turns)
        val accents = profile.peakColumns(widthPx = 1f, density = 3f)
        assertEquals(listOf(0, 2, 4, 7), accents.indices.filter { accents[it] })
        assertTrue(voiceprintProfile(emptyList(), emptyList()).peakColumns(1f, 3f).isEmpty())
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
