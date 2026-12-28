package com.promenar.infinity.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class LibraryMetricNumbersTest {
    @Test
    fun `完整数字始终排在所有缩写之前`() {
        assertThat(libraryGrouped(0)).isEqualTo("0")
        assertThat(libraryGrouped(999)).isEqualTo("999")
        assertThat(libraryGrouped(999_999)).isEqualTo("999,999")
        assertThat(libraryGrouped(1_000_000)).isEqualTo("1,000,000")
        assertThat(libraryGrouped(Int.MAX_VALUE)).isEqualTo("2,147,483,647")
        assertThat(labels(12_468, true)).containsExactly("12,468", "1.25万", "1.2万", "1万").inOrder()
        assertThat(labels(128_650, true)).containsExactly("128,650", "12.9万", "13万").inOrder()
    }

    @Test
    fun `中文四舍五入跨百万与亿级不能留下万万`() {
        assertThat(labels(9_999, true)).containsExactly("9,999")
        assertThat(labels(10_000, true)).containsExactly("10,000", "1万").inOrder()
        assertThat(labels(999_999, true)).containsExactly("999,999", "100万").inOrder()
        assertThat(labels(1_000_000, true)).containsExactly("1,000,000", "100万").inOrder()
        assertThat(labels(99_999_999, true)).containsExactly("99,999,999", "1亿").inOrder()
        assertThat(labels(100_000_000, true)).containsExactly("100,000,000", "1亿").inOrder()
        assertThat(labels(Int.MAX_VALUE, true)[1]).isEqualTo("21.5亿")
    }

    @Test
    fun `英文按千进位切换数量级`() {
        assertThat(labels(999, false)).containsExactly("999")
        assertThat(labels(1_000, false)).containsExactly("1,000", "1K").inOrder()
        assertThat(labels(128_650, false)[1]).isEqualTo("128.7K")
        assertThat(labels(999_999, false)).containsExactly("999,999", "1M").inOrder()
        assertThat(labels(999_999_999, false)).containsExactly("999,999,999", "1B").inOrder()
        assertThat(labels(Int.MAX_VALUE, false)[1]).isEqualTo("2.15B")
    }

    private fun labels(value: Int, chinese: Boolean) =
        libraryCountVariants(value, chinese).map { it.digits + it.unit }
}
