package com.promenar.infinity.ui.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RealtimeLastSyncedDisplayTest {

    @Test
    fun `上次同步时间按同步中、未同步、刚刚、分钟、小时与天数准确分档`() {
        val now = 1_800_000_000_000L
        assertEquals(RealtimeLastSyncedBucket.Syncing, resolveRealtimeLastSyncedBucket(null, now, isSyncing = true))
        assertEquals(RealtimeLastSyncedBucket.Never, resolveRealtimeLastSyncedBucket(null, now, isSyncing = false))
        assertEquals(RealtimeLastSyncedBucket.Never, resolveRealtimeLastSyncedBucket(0L, now, isSyncing = false))
        assertEquals(
            RealtimeLastSyncedBucket.JustNow,
            resolveRealtimeLastSyncedBucket(now - 45_000L, now, isSyncing = false),
        )
        assertEquals(
            RealtimeLastSyncedBucket.Minutes(12),
            resolveRealtimeLastSyncedBucket(now - 12 * 60_000L, now, isSyncing = false),
        )
        assertEquals(
            RealtimeLastSyncedBucket.Hours(23),
            resolveRealtimeLastSyncedBucket(now - 23 * 3_600_000L, now, isSyncing = false),
        )
        assertEquals(
            RealtimeLastSyncedBucket.Days(1),
            resolveRealtimeLastSyncedBucket(now - 24 * 3_600_000L, now, isSyncing = false),
        )
        assertEquals(
            RealtimeLastSyncedBucket.Days(3),
            resolveRealtimeLastSyncedBucket(now - 72 * 3_600_000L, now, isSyncing = false),
        )
    }
}
