package com.promenar.infinity.ui.media

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.jupiter.api.Test

class WorkspaceMediaTimelineTest {
    @Test
    fun `立体声采样跨过填充块并保留末段负峰值`() {
        val bytes = ByteBuffer.allocate(44 + 10 + 16).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(62).put("WAVEJUNK".toByteArray())
            .putInt(1).putShort(0).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(8000).putInt(32000).putShort(4).putShort(16)
            .put("data".toByteArray()).putInt(16)
            .putInt(0).putShort(16384).putShort(0).putInt(0).putShort(0).putShort(Short.MIN_VALUE).array()
        assertThat(readFilmPcm(ByteArrayInputStream(bytes), 2)).containsExactly(.5f, 1f).inOrder()
        assertThat(readFilmPcm(ByteArrayInputStream(bytes.copyOf(66)), 2)).isNull()
        bytes[30] = 3
        assertThat(readFilmPcm(ByteArrayInputStream(bytes), 2)).isNull()
    }

    @Test
    fun `无时长禁用定位且边界不越界`() {
        assertThat(filmSeekTarget(0L, .5f)).isNull()
        assertThat(filmSeekTarget(1234L, Float.NaN)).isNull()
        assertThat(filmSeekTarget(1234L, -.3f)).isEqualTo(0L)
        assertThat(filmSeekTarget(1234L, 1.2f)).isEqualTo(1234L)
        assertThat(filmSeekTarget(1234L, .5f)).isEqualTo(617L)
    }
}
