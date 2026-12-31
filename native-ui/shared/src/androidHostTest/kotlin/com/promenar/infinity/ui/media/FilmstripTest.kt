package com.promenar.infinity.ui.media

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class FilmstripTest {
    @Test fun `循环定位选择最近的真实图副本且不越界`() {
        for (count in listOf(2, 3, 9, 30, 1000)) {
            val start = filmStart(count)
            assertThat(start % count).isEqualTo(0)
            assertThat(nearestFilmCell(start, count - 1, count) % count).isEqualTo(count - 1)
            for (first in listOf(0, start - 1, start, start + 1, Int.MAX_VALUE - 1)) {
                for (page in 0 until count) {
                    val target = nearestFilmCell(first, page, count)
                    assertThat(target).isIn(0 until Int.MAX_VALUE)
                    assertThat(target % count).isEqualTo(page)
                    if (first in count..(Int.MAX_VALUE - count)) {
                        assertThat(kotlin.math.abs(first - target)).isAtMost(count / 2)
                    }
                }
            }
        }
    }

    @Test fun `短组不循环且超宽和长图有界`() {
        assertThat(filmWidthFactor(Float.NaN)).isEqualTo(1.5f)
        assertThat(filmWidthFactor(0.01f)).isEqualTo(.76f)
        assertThat(filmWidthFactor(22f)).isEqualTo(1.65f)
        assertThat(filmStart(0)).isEqualTo(0)
        assertThat(filmStart(1)).isEqualTo(0)
    }
}
