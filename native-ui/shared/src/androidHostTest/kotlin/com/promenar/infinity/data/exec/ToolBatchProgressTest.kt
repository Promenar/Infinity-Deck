package com.promenar.infinity.data.exec

import org.junit.Assert.*
import org.junit.Test

class ToolBatchProgressTest {
    @Test fun unknownAndSingleWorkNeverOpenATrack() {
        val store = ToolLiveOutputStore()
        val output = store.open("run")
        for (n in listOf(-1, 0, 1, Int.MAX_VALUE)) {
            assertNull(output.beginBatch("s", "owner", ToolBatchKind.SEARCH, n))
        }
        assertNull(output.beginBatch("s", null, ToolBatchKind.SEARCH, 18))
        assertNull(store.batch("run", "s", "owner"))
    }

    @Test fun receiptsHaveStableIdentityAndScopeAcrossRetries() {
        val store = ToolLiveOutputStore()
        val output = store.open("run")
        val batch = output.beginBatch("s", "owner", ToolBatchKind.SEARCH, 1024)!!
        batch.report(42, BatchItem.FAILED)
        batch.report(42, BatchItem.DONE)
        batch.report(42, BatchItem.ACTIVE, 1)
        batch.report(42, BatchItem.FAILED)
        batch.report(42, BatchItem.DONE, 1)
        batch.report(42, BatchItem.DONE, 1)
        batch.report(64, BatchItem.SKIPPED)
        batch.report(-1, BatchItem.DONE)
        batch.report(1024, BatchItem.DONE)
        assertTrue(store.activeKeys.value.isEmpty())
        assertNull(store.batch("run", "s2", "owner"))
        assertNull(store.batch("run", "s", "other"))
        val items = store.batch("run", "s", "owner")!!.items
        assertEquals(1024, items.size)
        assertEquals(BatchItem.DONE, items[42])
        assertEquals(1, items.count { it == BatchItem.DONE })
        assertEquals(BatchItem.SKIPPED, items[64])
        assertEquals(BatchItem.PENDING, items[63])
        val other = store.open("run")
        assertNull(store.batch("run", "s", "owner"))
        other.beginBatch("s", "owner", ToolBatchKind.SEARCH, 3)
        store.close("run", output)
        batch.report(1, BatchItem.DONE)
        assertEquals(List(3) { BatchItem.PENDING }, store.batch("run", "s", "owner")!!.items)
        store.close("run", other)
        assertNull(store.batch("run", "s", "owner"))
    }
}
