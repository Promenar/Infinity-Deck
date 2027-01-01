package com.promenar.infinity.recording

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingFooterTest {
    // 测量结果已含图标、内边距和两态最大文字宽度。
    private fun at(width: Int) = recordingFooterLayout(width.dp, 180.dp, 110.dp, 90.dp)

    @Test fun reserveSaveFirstThenDiscardThenPauseAndResume() {
        assertEquals(RecordingFooterLayout.AllLabels, at(398))
        assertEquals(RecordingFooterLayout.ToggleIcon, at(397))
        assertEquals(RecordingFooterLayout.ToggleIcon, at(336))
        assertEquals(RecordingFooterLayout.TwoIcons, at(335))
        assertEquals(RecordingFooterLayout.TwoIcons, at(294))
        assertEquals(RecordingFooterLayout.ShortSave, at(293))
    }
}
