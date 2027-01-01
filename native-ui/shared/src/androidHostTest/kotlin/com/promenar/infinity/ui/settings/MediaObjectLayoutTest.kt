package com.promenar.infinity.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaObjectLayoutTest {
    private val ids = listOf("model/1", "model/2")

    @Test
    fun `窄窗从目录进入并保留选择，宽窗首次显示首项`() {
        assertNull(mediaObjectId(ids, null, null, wide = false))
        assertEquals(ids.first(), mediaObjectId(ids, null, null, wide = true))
        assertEquals(ids.last(), mediaObjectId(ids, ids.last(), null, wide = false))
        assertEquals(ids.last(), mediaObjectId(ids.reversed(), ids.last(), null, wide = true))
    }

    @Test
    fun `对象移除后宽窗重新定位，窄窗返回目录，深链不静默替换对象`() {
        assertEquals(ids.first(), mediaObjectId(ids, "gone", null, wide = true))
        assertNull(mediaObjectId(ids, "gone", null, wide = false))
        assertNull(mediaObjectId(emptyList(), null, null, wide = true))
        assertEquals("gone", mediaObjectId(ids, "gone", "gone", wide = true))
        assertEquals("gone", mediaObjectId(emptyList(), "gone", "gone", wide = false))
    }

    @Test
    fun `桌面数据就绪时按页面检查而非随选中检查，移动版仍按原路由恢复`() {
        assertFalse(mediaProbeOnEntry(desktop = true, loaded = false, directHost = false))
        assertTrue(mediaProbeOnEntry(desktop = true, loaded = true, directHost = false))
        assertTrue(mediaProbeOnEntry(desktop = true, loaded = true, directHost = true))
        assertFalse(mediaProbeOnEntry(desktop = false, loaded = true, directHost = true))
        assertTrue(mediaProbeOnEntry(desktop = false, loaded = false, directHost = false))
    }

    @Test
    fun `两个媒体模型的编辑草稿独立，后台更新不会覆盖其他对象`() {
        val drafts = MediaModelDrafts()
        val a = drafts.forModel("a", null, "voice")
        a.editing = true
        a.voice = "draft"
        a.tariff = MediaTariffDraft(currency = "USD")
        val b = drafts.forModel("b", null, "voice")
        assertFalse(b.editing)
        assertEquals("voice", b.voice)
        assertEquals("CNY", b.tariff.currency)
        assertEquals("draft", drafts.forModel("a", null, "voice").voice)
        assertEquals("USD", drafts.forModel("a", null, "updated").tariff.currency)
        assertEquals("updated", drafts.forModel("a", null, "updated").voice)
    }
}
