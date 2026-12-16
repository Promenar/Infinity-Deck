package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.skills.InMemoryPreferences
import com.promenar.infinity.platform.asKeyValueStore
import org.junit.Test

class TheaterInspectorPreferenceStoreTest {

    private fun testStore(prefs: InMemoryPreferences, maxEntries: Int = TheaterInspectorPreferenceStore.DEFAULT_MAX_ENTRIES) =
        TheaterInspectorPreferenceStore(
            preferences = prefs.asKeyValueStore(TheaterInspectorPreferenceStore.PREFS_NAME),
            maxEntries = maxEntries,
        )

    @Test
    fun `按各自剧场房间独立持久化展开状态与页签并跨实例恢复`() {
        val prefs = InMemoryPreferences()
        val store = testStore(prefs)

        store.record("room-a", open = true, tab = TheaterInspectorTab.CAST)
        store.record("room-b", open = false, tab = TheaterInspectorTab.GRAPH)
        store.record("room-c", open = true, tab = TheaterInspectorTab.SETTINGS)

        val reloaded = testStore(prefs)
        assertThat(reloaded.read("room-a")).isEqualTo(SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.CAST))
        assertThat(reloaded.read("room-b")).isEqualTo(SavedTheaterInspectorState(open = false, tab = TheaterInspectorTab.GRAPH))
        assertThat(reloaded.read("room-c")).isEqualTo(SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.SETTINGS))
        assertThat(reloaded.read("room-unknown")).isNull()
        assertThat(reloaded.read("   ")).isNull()
    }

    @Test
    fun `收起剧场检视器后保留上次页签且下次进入不自动展开`() {
        val prefs = InMemoryPreferences()
        val store = testStore(prefs)

        store.record("room-a", open = true, tab = TheaterInspectorTab.GRAPH)
        store.record("room-a", open = false, tab = null)

        val reloaded = testStore(prefs)
        assertThat(reloaded.read("room-a")).isEqualTo(SavedTheaterInspectorState(open = false, tab = TheaterInspectorTab.GRAPH))
    }

    @Test
    fun `删除剧场房间时清理对应的检视器持久化状态`() {
        val prefs = InMemoryPreferences()
        val store = testStore(prefs)

        store.record("room-a", open = true, tab = TheaterInspectorTab.CAST)
        store.record("room-b", open = true, tab = TheaterInspectorTab.STATE)
        store.deleteRoom("room-a")

        val reloaded = testStore(prefs)
        assertThat(reloaded.read("room-a")).isNull()
        assertThat(reloaded.read("room-b")).isEqualTo(SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.STATE))
    }

    @Test
    fun `损坏JSON与未知页签安全降级且按容量上限淘汰最旧房间`() {
        val prefs = InMemoryPreferences()
        prefs.edit().putString(TheaterInspectorPreferenceStore.KEY_ROOM_STATES, "{broken").apply()
        val recovered = testStore(prefs, maxEntries = 2)
        assertThat(recovered.read("room-a")).isNull()

        prefs.edit().putString(
            TheaterInspectorPreferenceStore.KEY_ROOM_STATES,
            """[{"roomId":"legacy","open":true,"tab":"UNKNOWN_TAB"}]""",
        ).apply()
        val fallback = testStore(prefs, maxEntries = 2)
        assertThat(fallback.read("legacy")).isEqualTo(SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.STATE))

        fallback.record("r1", open = true, tab = TheaterInspectorTab.CAST)
        fallback.record("r2", open = true, tab = TheaterInspectorTab.GRAPH)
        fallback.record("r3", open = true, tab = TheaterInspectorTab.SETTINGS)

        val reloaded = testStore(prefs, maxEntries = 2)
        assertThat(reloaded.read("legacy")).isNull()
        assertThat(reloaded.read("r1")).isNull()
        assertThat(reloaded.read("r2")).isEqualTo(SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.GRAPH))
        assertThat(reloaded.read("r3")).isEqualTo(SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.SETTINGS))
    }
}
