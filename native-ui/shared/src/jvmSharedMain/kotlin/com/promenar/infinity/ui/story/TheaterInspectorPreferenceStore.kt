package com.promenar.infinity.ui.story

import com.promenar.infinity.platform.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 剧场宽屏（折叠屏内屏、平板、桌面窗口）右侧检视器的按房间持久化状态：
 * - 仅在宽屏检视器模式（`wideInspectorMode == true`）下读写；
 * - 竖屏/外屏的 93% 上滑抽屉不自动按此展开，收起竖屏抽屉也不会覆盖宽屏常驻偏好；
 * - 记录每个剧场房间的开合态与上次停留页签，支持切房间、退出再进、切主标签页与重启应用后恢复，并在删除房间时清理。
 */
internal data class SavedTheaterInspectorState(
    val open: Boolean,
    val tab: TheaterInspectorTab = TheaterInspectorTab.STATE,
)

internal class TheaterInspectorPreferenceStore(
    private val preferences: KeyValueStore,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }
    private var cache: LinkedHashMap<String, StoredInspectorEntry>? = null

    fun read(roomId: String): SavedTheaterInspectorState? {
        if (roomId.isBlank()) return null
        synchronized(lock) {
            val entry = entriesLocked()[roomId] ?: return null
            return SavedTheaterInspectorState(
                open = entry.open,
                tab = resolveTab(entry.tab) ?: TheaterInspectorTab.STATE,
            )
        }
    }

    /**
     * 记录宽屏检视器的开合与页签变化：
     * - 展开时保存 `open = true` 与当前页签；
     * - 收起时保存 `open = false`，同时保留收起前的页签供下次点右缘条展开时沿用。
     */
    fun record(roomId: String, open: Boolean, tab: TheaterInspectorTab?) {
        if (roomId.isBlank()) return
        synchronized(lock) {
            val map = entriesLocked()
            val previous = map.remove(roomId)
            val resolvedTab = tab?.name ?: previous?.tab?.takeIf { resolveTab(it) != null }
            map[roomId] = StoredInspectorEntry(open = open, tab = resolvedTab, hud = previous?.hud)
            trimToLimit(map)
            persistLocked(map)
        }
    }

    /** 只存字段身份，空槽保持关闭。旧版无此项时自动选取，不将读数写入偏好。 */
    fun readHud(roomId: String): List<String>? = synchronized(lock) {
        if (roomId.isBlank()) null else entriesLocked()[roomId]?.hud?.toList()
    }

    fun recordHud(roomId: String, pins: List<String>?) {
        if (roomId.isBlank()) return
        synchronized(lock) {
            val map = entriesLocked()
            val previous = map.remove(roomId)
            map[roomId] = StoredInspectorEntry(
                open = previous?.open ?: false,
                tab = previous?.tab,
                hud = pins?.let(::normalizedTheaterHudSlots),
            )
            trimToLimit(map)
            persistLocked(map)
        }
    }

    fun deleteRoom(roomId: String) {
        if (roomId.isBlank()) return
        synchronized(lock) {
            val map = entriesLocked()
            if (map.remove(roomId) != null) {
                persistLocked(map)
            }
        }
    }

    private fun entriesLocked(): LinkedHashMap<String, StoredInspectorEntry> {
        cache?.let { return it }
        val loaded = LinkedHashMap<String, StoredInspectorEntry>()
        val raw = preferences.getString(KEY_ROOM_STATES, null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<StoredRoomRecord>>(raw) }.getOrNull().orEmpty()
            parsed.forEach { item ->
                if (item.roomId.isNotBlank()) {
                    val safeTab = item.tab?.takeIf { resolveTab(it) != null }
                    loaded[item.roomId] = StoredInspectorEntry(open = item.open, tab = safeTab, hud = item.hud?.let(::normalizedTheaterHudSlots))
                }
            }
            trimToLimit(loaded)
        }
        cache = loaded
        return loaded
    }

    private fun resolveTab(raw: String?): TheaterInspectorTab? =
        raw?.let { name -> TheaterInspectorTab.entries.firstOrNull { it.name == name } }

    private fun trimToLimit(map: LinkedHashMap<String, StoredInspectorEntry>) {
        val limit = maxEntries.coerceAtLeast(1)
        while (map.size > limit) {
            val oldest = map.entries.iterator().next().key
            map.remove(oldest)
        }
    }

    private fun persistLocked(map: LinkedHashMap<String, StoredInspectorEntry>) {
        val payload = map.entries.map { (id, entry) ->
            StoredRoomRecord(roomId = id, open = entry.open, tab = entry.tab, hud = entry.hud)
        }
        preferences.edit().putString(KEY_ROOM_STATES, json.encodeToString(payload)).apply()
    }

    @Serializable
    private data class StoredRoomRecord(
        val roomId: String,
        val open: Boolean,
        val tab: String? = null,
        val hud: List<String>? = null,
    )

    private data class StoredInspectorEntry(
        val open: Boolean,
        val tab: String?,
        val hud: List<String>?,
    )

    companion object {
        const val PREFS_NAME = "infinity_ui_state"
        const val KEY_ROOM_STATES = "theater_inspector_room_states"
        const val DEFAULT_MAX_ENTRIES = 200
    }
}
