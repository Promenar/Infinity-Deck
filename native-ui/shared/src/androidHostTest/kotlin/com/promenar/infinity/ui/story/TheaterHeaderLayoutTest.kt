package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TheaterHeaderLayoutTest {
    @Test fun compactMetricsShareThePortraitHeight() {
        assertThat(theaterHeaderLayout(true, true, 1f).height).isEqualTo(112)
        assertThat(theaterHeaderLayout(true, true, 1.3f).height).isEqualTo(131)
        assertThat(theaterHeaderLayout(true, false, 1f).height).isLessThan(112)
    }

    @Test fun wideLayoutKeepsReadingsOverTheTimeline() {
        val data = theaterHeaderLayout(true, true, 1f)
        assertThat(data.reserved(0f)).isEqualTo(64f)
        assertThat(data.reserved(.5f)).isEqualTo(88f)
        assertThat(data.reserved(1f)).isEqualTo(112f)
        assertThat(theaterHeaderLayout(false, true, 1f).reserved(1f)).isEqualTo(64f)
        assertThat(theaterHeaderLayout(false, false, 1f).reserved(1f)).isEqualTo(0f)
        assertThat(theaterHeaderLayout(true, false, 1f).reserved(0f)).isEqualTo(0f)
    }
}
