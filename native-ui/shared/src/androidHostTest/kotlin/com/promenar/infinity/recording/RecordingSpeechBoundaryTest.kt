package com.promenar.infinity.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingSpeechBoundaryTest {
    @Test fun wordlessSpeechStillEndsAtAnAcousticPauseAndDoesNotRetriggerInSilence() {
        var probability = .95f
        val detector = RecordingSpeechBoundary { probability }
        repeat(3) { assertNull(detector.accept(ShortArray(640)).end) }

        // 起声确认后剩余 384 个样本，第 49 个静音块恰好凑满第 62 窗。
        probability = .05f
        repeat(48) { assertNull(detector.accept(ShortArray(640)).end) }
        assertEquals(640, detector.accept(ShortArray(640)).end)
        repeat(100) { assertEquals(RecordingSpeechWindow.None, detector.accept(ShortArray(640))) }
    }

    @Test fun shortUtterancesRequire62SilenceWindows() = assertAdaptiveEndpoints(3 to 62, 124 to 62)

    @Test fun mediumUtterancesRequire44SilenceWindows() = assertAdaptiveEndpoints(125 to 44, 467 to 44)

    @Test fun longUtterancesRequire34SilenceWindowsAndResetForTheNextUtterance() =
        assertAdaptiveEndpoints(468 to 34, 600 to 34, 3 to 62)

    private fun assertAdaptiveEndpoints(vararg utterances: Pair<Int, Int>) {
        var probability = .9f
        val detector = RecordingSpeechBoundary { probability }
        val window = ShortArray(RecordingSpeechBoundary.WINDOW_SAMPLES)
        for ((voicedWindows, silenceWindows) in utterances) {
            probability = .9f
            repeat(voicedWindows) { index ->
                val expected = if (index == 2) {
                    RecordingSpeechWindow(onset = -2 * window.size)
                } else {
                    RecordingSpeechWindow.None
                }
                assertEquals(expected, detector.accept(window))
            }
            probability = .05f
            repeat(silenceWindows - 1) { assertEquals(RecordingSpeechWindow.None, detector.accept(window)) }
            assertEquals(RecordingSpeechWindow(end = window.size), detector.accept(window))
        }
    }

    @Test fun shortGapAndSoftContinuationKeepTheSameUtterance() {
        var probability = .9f
        val detector = RecordingSpeechBoundary { probability }
        fun window() = detector.accept(ShortArray(RecordingSpeechBoundary.WINDOW_SAMPLES))
        repeat(2) { assertEquals(RecordingSpeechWindow.None, window()) }
        assertEquals(RecordingSpeechWindow(onset = -1024), window())
        // 气口停顿 8 窗（256ms）且低于 0.35 但高于 0.28 的轻声延续（0.32f）保持不断流。
        probability = .05f
        repeat(8) { assertEquals(RecordingSpeechWindow.None, window()) }
        probability = .32f
        assertEquals(RecordingSpeechWindow.None, window())
        probability = .05f
        repeat(61) { assertEquals(RecordingSpeechWindow.None, window()) }
        assertEquals(RecordingSpeechWindow(end = 512), window())
    }

    @Test fun classifierSeesEverySampleInOrderAcrossUnevenReads() {
        val seen = mutableListOf<Float>()
        val detector = RecordingSpeechBoundary { samples -> seen.addAll(samples.toList()); .1f }
        val expected = List(2_048) { it.toShort() }
        var start = 0
        for (size in listOf(1, 640, 8, 640, 640, 119)) {
            assertNull(detector.accept(expected.subList(start, start + size).toShortArray()).end)
            start += size
        }
        assertEquals(expected.map { it / 32768f }, seen)
    }

    @Test fun activityCanReportAnOnsetBeforeThisReadAndAnExactCut() {
        var probability = .9f
        val detector = RecordingSpeechBoundary { probability }
        val block = ShortArray(640)
        assertEquals(RecordingSpeechWindow(), detector.accept(block))
        assertEquals(RecordingSpeechWindow(), detector.accept(block))
        assertEquals(RecordingSpeechWindow(onset = -1_280), detector.accept(block))
        probability = .05f
        repeat(48) { assertEquals(RecordingSpeechWindow(), detector.accept(block)) }
        assertEquals(RecordingSpeechWindow(), detector.accept(ShortArray(100)))
        assertEquals(RecordingSpeechWindow(end = 540), detector.accept(block))
    }
}
