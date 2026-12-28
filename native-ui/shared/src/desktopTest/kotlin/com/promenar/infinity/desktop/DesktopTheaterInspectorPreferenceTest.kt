package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.desktop.parity.desktopParityPaths
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.ui.story.SavedTheaterInspectorState
import com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore
import com.promenar.infinity.ui.story.TheaterInspectorTab
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopTheaterInspectorPreferenceTest {

    @TempDir
    lateinit var directory: Path

    @Test
    fun `桌面端剧场检视器展开态与页签落盘并在重新打开偏好文件后完整恢复`() {
        val prefsDir = directory.resolve("prefs").toFile()
        val firstPrefs = DesktopKeyValueStoreFactory(prefsDir).open(TheaterInspectorPreferenceStore.PREFS_NAME)
        val firstStore = TheaterInspectorPreferenceStore(firstPrefs)

        firstStore.record("room-alpha", open = true, tab = TheaterInspectorTab.CAST)
        firstStore.record("room-beta", open = false, tab = TheaterInspectorTab.SETTINGS)
        // 等待异步 apply 落盘，随后由新工厂实例从磁盘重新加载
        check(firstPrefs.edit().commit())

        val reopenedPrefs = DesktopKeyValueStoreFactory(prefsDir).open(TheaterInspectorPreferenceStore.PREFS_NAME)
        val reopenedStore = TheaterInspectorPreferenceStore(reopenedPrefs)

        assertThat(reopenedStore.read("room-alpha")).isEqualTo(
            SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.CAST),
        )
        assertThat(reopenedStore.read("room-beta")).isEqualTo(
            SavedTheaterInspectorState(open = false, tab = TheaterInspectorTab.SETTINGS),
        )
    }

    @Test
    fun `桌面应用图重启后保留剧场检视器状态并在删除房间时同步清理`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory.resolve("app").toFile())
        val roomId = DesktopAppGraph.createEphemeral(paths).use { graph ->
            val room = graph.storyRoomManager.createRoom(
                StoryRoomDraft(
                    title = "极寒纪元测试房",
                    participants = listOf(StoryParticipantDraft.host()),
                ),
            )
            graph.theaterInspectorPreferenceStore.record(
                roomId = room.sessionId,
                open = true,
                tab = TheaterInspectorTab.GRAPH,
            )
            graph.theaterInspectorPreferenceStore.recordHud(room.sessionId, listOf("shared:cold", "", "player:food"))
            room.sessionId
        }

        DesktopAppGraph.createEphemeral(paths).use { restarted ->
            assertThat(restarted.theaterInspectorPreferenceStore.read(roomId)).isEqualTo(
                SavedTheaterInspectorState(open = true, tab = TheaterInspectorTab.GRAPH),
            )

            assertThat(restarted.theaterInspectorPreferenceStore.readHud(roomId))
                .isEqualTo(listOf("shared:cold", "", "player:food"))
            restarted.storyRoomManager.deleteRoom(roomId)

            assertThat(restarted.theaterInspectorPreferenceStore.read(roomId)).isNull()
            assertThat(restarted.theaterInspectorPreferenceStore.readHud(roomId)).isNull()
        }
    }
}
