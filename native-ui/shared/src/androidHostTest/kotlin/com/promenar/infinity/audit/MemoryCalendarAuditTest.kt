package com.promenar.infinity.audit

import com.promenar.infinity.data.rag.MemoryTimeRange
import com.promenar.infinity.data.rag.parseRecallTimeRange
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * AUD-08。jvmSharedMain 下的 data/rag/MemoryTimeline.kt。
 * 回顾未写年份的 2 月 29 日时，应查找最近一次已发生的闰日，以会话时区的自然日为范围。
 */
class MemoryCalendarAuditTest {
    @Test
    fun yearlessLeapDayRecallsMostRecentPastLeapDay() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(2026, 12, 15, 12, 0, 0, 0, zone)
        val leapDay = LocalDate.of(2024, 2, 29)
        val expected = MemoryTimeRange(
            from = leapDay.atStartOfDay(zone).toInstant().toEpochMilli(),
            to = leapDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )

        assertEquals(expected, parseRecallTimeRange("2月29日我们讨论过什么", now))
    }
}
