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

    @Test
    fun `舞台读数与检视器分别更新且跨实例保留空位和自动模式`() {
        val prefs = InMemoryPreferences()
        val store = testStore(prefs)
        val slots = listOf("shared:one", "", "player:focus")
        store.record("a", true, TheaterInspectorTab.CAST)
        store.recordHud("a", slots)
        store.record("a", false, null)
        store.recordHud("b", listOf("", "", ""))
        val restored = testStore(prefs)
        assertThat(restored.readHud("a")).isEqualTo(slots)
        assertThat(restored.read("a")).isEqualTo(SavedTheaterInspectorState(false, TheaterInspectorTab.CAST))
        assertThat(restored.readHud("b")).isEqualTo(listOf("", "", ""))
        assertThat(restored.readHud("c")).isNull()
        restored.recordHud("a", null)
        val reset = testStore(prefs)
        assertThat(reset.readHud("a")).isNull()
        assertThat(reset.read("a")?.tab).isEqualTo(TheaterInspectorTab.CAST)
        reset.deleteRoom("b")
        assertThat(testStore(prefs).readHud("b")).isNull()
    }

    @Test
    fun `旧配置与失效读数不会改变房间页签或交叉污染`() {
        val prefs = InMemoryPreferences()
        prefs.edit().putString(
            TheaterInspectorPreferenceStore.KEY_ROOM_STATES,
            """[{"roomId":"a","open":true,"tab":"CAST"}]""",
        ).apply()
        val store = testStore(prefs, maxEntries = 2)
        assertThat(store.readHud("a")).isNull()
        store.recordHud("a", listOf("k", "k", "", "overflow"))
        store.recordHud(" ", listOf("x"))
        assertThat(testStore(prefs).readHud("a")).isEqualTo(listOf("k", "", ""))
        assertThat(store.readHud(" ")).isNull()
        store.record("b", false, null)
        store.recordHud("c", listOf("y"))
        assertThat(testStore(prefs).readHud("a")).isNull()
        assertThat(testStore(prefs).readHud("c")).isEqualTo(listOf("y", "", ""))
    }
}
