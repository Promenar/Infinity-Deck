package com.promenar.infinity.ui.library

import java.math.BigDecimal
import java.math.RoundingMode

internal fun libraryGrouped(value: Int): String = libraryGrouped(value.toLong())

internal fun libraryGrouped(value: Long): String =
    value.toString().reversed().chunked(3).joinToString(",").reversed()

internal data class LibraryMetricValue(val digits: String, val unit: String = "")

/** 从完整值到紧凑值，按十进制四舍五入。进位到下一个数量级时一并替换单位。 */
internal fun libraryCountVariants(value: Int, chinese: Boolean): List<LibraryMetricValue> {
    val exact = LibraryMetricValue(libraryGrouped(value))
    val step = if (chinese) 4 else 3
    if (value < if (chinese) 10_000 else 1_000) return listOf(exact)
    val units = if (chinese) listOf("万", "亿") else listOf("K", "M", "B")
    val level = (value.toString().length - 1) / step
    val scaled = BigDecimal.valueOf(value.toLong(), level * step)
    val decimals = if (scaled < BigDecimal.TEN && !(chinese && level == 2)) 2 else 1
    val nextUnit = BigDecimal.TEN.pow(step)
    val compact = (decimals downTo 0).map { places ->
        val rounded = scaled.setScale(places, RoundingMode.HALF_UP).stripTrailingZeros()
        if (rounded >= nextUnit && level < units.size) {
            LibraryMetricValue("1", units[level])
        } else {
            LibraryMetricValue(rounded.toPlainString(), units[level - 1])
        }
    }
    return listOf(exact) + compact.distinct()
}
