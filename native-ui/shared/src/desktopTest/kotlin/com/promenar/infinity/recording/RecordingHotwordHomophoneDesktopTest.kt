package com.promenar.infinity.recording

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RecordingHotwordHomophoneDesktopTest {
    @Test
    fun sharedPinyinResourceSupportsDesktopRefinement() {
        assertEquals(listOf("gui"), RecordingChinesePinyin.readings('硅'))
        val hotwords = RecordingHotwordPolicy.import("硅基流动、厦门", emptyList()).first
        assertEquals("硅基流动，厦门", sanitizeSenseVoiceOutput("<|zh|>归机流东，夏门", hotwords))
    }
}
