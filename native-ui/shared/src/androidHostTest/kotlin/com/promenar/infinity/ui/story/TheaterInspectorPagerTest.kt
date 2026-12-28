package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TheaterInspectorPagerTest {
    @Test
    fun `所有点按组合都保留来源并使目标成为正确方向的相邻页`() {
        val tabs = TheaterInspectorTab.entries
        for (from in tabs) for (to in tabs) {
            val route = theaterInspectorRoute(from, to)
            val direction = to.ordinal.compareTo(from.ordinal)
            assertThat(route[from.ordinal]).isEqualTo(from)
            assertThat(route[from.ordinal + direction]).isEqualTo(to)
            assertThat(route).containsExactlyElementsIn(tabs)
            if (kotlin.math.abs(to.ordinal - from.ordinal) <= 1) assertThat(route).isEqualTo(tabs)
        }
    }
}
