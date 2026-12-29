package com.promenar.infinity.ui.common

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class InfinitySequenceTest {
    @Test
    fun `按可用内容宽度和字体缩放决定侧栏，字号缩小不挤占正文`() {
        assertThat(sequenceRailWidth(639.dp, 0.85f)).isEqualTo(0.dp)
        assertThat(sequenceRailWidth(640.dp, 1f)).isEqualTo(174.dp)
        assertThat(sequenceRailWidth(780.dp, 1.25f)).isEqualTo(0.dp)
        assertThat(sequenceRailWidth(800.dp, 1.25f)).isEqualTo(217.5.dp)
    }
}
