package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryTestRoom
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRoomPortraitOverrideTest : StoryTestRoom() {
    @Test fun `多情绪槽独立编辑旧接口同步默认并完整清空`() = runBlocking<Unit> {
        val room = room()
        val id = manager.getCast(room.sessionId).single().id
        val default = catalog.importPortraitAsset(portraitPng())
        val happy = catalog.importPortraitAsset(portraitPng(80, 80))
        val sad = catalog.importPortraitAsset(portraitPng(96, 96))
        manager.setRoomPortraitOverride(room.sessionId, id, StoryMood.HAPPY, happy, "换装")
        var seat = manager.setRoomPortraitOverride(room.sessionId, id, StoryMood.SAD, sad)
        assertThat(seat.resolvePortrait("unknown")).isEqualTo(happy)
        assertThat(seat.effectiveExpressionMoods()).containsExactly("happy", "sad")
        seat = manager.updateParticipant(room.sessionId, id, StoryParticipantPatch(
            roomPortraitOverride = default, updateRoomPortraitOverride = true))
        assertThat(seat.effectivePortraitOverrideManifest()!!.expressions).hasSize(2)
        assertThat(seat.roomPortraitOverride()).isEqualTo(default)
        seat = manager.clearRoomPortraitOverride(room.sessionId, id, StoryMood.HAPPY)
        assertThat(seat.resolvePortrait("happy")).isEqualTo(default)
        assertThat(File(happy.path).exists()).isFalse()
        seat = manager.clearRoomPortraitOverride(room.sessionId, id)
        assertThat(seat.effectivePortraitOverrideManifest()).isNull()
        assertThat(seat.roomPortraitOverrideLabel()).isNull()
        assertThat(File(default.path).exists()).isFalse()
        assertThat(File(sad.path).exists()).isFalse()
    }

    @Test fun `克隆共享覆盖引用删除任一房间仍保留文件`() = runBlocking<Unit> {
        val room = room()
        val id = manager.getCast(room.sessionId).single().id
        val happy = catalog.importPortraitAsset(portraitPng())
        manager.setRoomPortraitOverride(room.sessionId, id, StoryMood.HAPPY, happy)
        val copied = manager.cloneRoomAsDraft(room.sessionId)
        val without = manager.cloneRoomAsDraft(room.sessionId, includePortraitOverrides = false)
        assertThat(manager.getCast(without.sessionId).single().effectivePortraitOverrideManifest()).isNull()
        manager.deleteRoom(room.sessionId)
        catalog.collectUnusedPortraits(setOf(happy.path))
        assertThat(File(happy.path).isFile).isTrue()
        assertThat(manager.getCast(copied.sessionId).single().resolvePortrait("happy")).isEqualTo(happy)
        manager.deleteRoom(copied.sessionId)
        assertThat(File(happy.path).exists()).isFalse()
    }

    @Test fun `最后情绪槽清除标签且主持人与非法文件更新无副作用`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("主持人", true)))
        val cast = manager.getCast(room.sessionId)
        val seat = cast.first { it.kind == "CHARACTER" }
        val gm = cast.first { it.kind == "GM" }
        val portrait = catalog.importPortraitAsset(portraitPng())
        assertThat(runCatching { manager.setRoomPortraitOverride(room.sessionId, gm.id, asset = portrait) }.isFailure).isTrue()
        val updated = manager.setRoomPortraitOverride(room.sessionId, seat.id, StoryMood.NEUTRAL, portrait, "雨衣")
        assertThat(updated.resolvePortrait("angry")).isEqualTo(portrait)
        val before = db.storyRoomDao().getRoom(room.sessionId)!!
        assertThat(runCatching { manager.setRoomPortraitOverride(room.sessionId, seat.id, asset = StoryPortraitAsset("missing.png")) }.isFailure).isTrue()
        assertThat(db.storyRoomDao().getRoom(room.sessionId)).isEqualTo(before)
        val cleared = manager.clearRoomPortraitOverride(room.sessionId, seat.id, StoryMood.NEUTRAL)
        assertThat(cleared.snapshot().roomPortraitOverride).isNull()
        assertThat(cleared.snapshot().roomPortraitOverrideManifest).isNull()
        assertThat(cleared.roomPortraitOverrideLabel()).isNull()
    }
}
