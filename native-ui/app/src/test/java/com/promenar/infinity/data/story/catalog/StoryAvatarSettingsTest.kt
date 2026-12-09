package com.promenar.infinity.data.story.catalog

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryAvatarSettingsTest : StoryTestRoom() {
    private val rooms get() = db.storyRoomDao()
    private val avatarDirectory get() = File(assets.root, "avatars")
    private val store get() = StoryAvatarStore(avatarDirectory)

    @Test fun `保存和更换角色库头像同步房间并保留房内头像与主持人旧数据`() = runBlocking<Unit> {
        val card = catalog.saveCharacter(actor("演员").toCharacterCard(1))
        val inherited = characterRoom(card.id)
        val customized = characterRoom(card.id)
        val custom = store.saveImported(portraitPng())
        rooms.saveParticipant(seat(customized).copy(avatarPath = custom))
        val legacyHostRoom = room(cast = listOf(actor("演员"), actor("主持人", gm = true)))
        val host = manager.getCast(legacyHostRoom.sessionId).single { it.kind == "GM" }
        rooms.saveParticipant(host.copy(characterCardId = card.id))
        val revision = rooms.getRoom(inherited)!!.policyRevision

        val first = store.saveImported(portraitPng())
        val initial = CompletableDeferred<Unit>()
        val observed = async {
            withTimeout(5_000) {
                rooms.observeParticipants(inherited)
                    .onEach { if (it.single().avatarPath == null) initial.complete(Unit) }
                    .first { it.single().avatarPath == first }
            }
        }
        withTimeout(5_000) { initial.await() }
        catalog.saveCharacter(card.copy(avatarPath = first))
        assertThat(observed.await().single().avatarPath).isEqualTo(first)
        assertThat(seat(inherited).avatarPath).isEqualTo(first)
        assertThat(seat(customized).avatarPath).isEqualTo(custom)
        assertThat(rooms.getParticipants(legacyHostRoom.sessionId).single { it.id == host.id }.avatarPath).isNull()

        val second = catalog.updateCharacterAvatar(card.id, portraitPng()).avatarPath!!
        assertThat(seat(inherited).avatarPath).isEqualTo(second)
        assertThat(seat(customized).avatarPath).isEqualTo(custom)
        assertThat(File(first).exists()).isFalse()
        catalog.updateCharacterAvatar(card.id, null)
        assertThat(seat(inherited).avatarPath).isNull()
        assertThat(File(second).exists()).isFalse()
        assertThat(File(custom).isFile).isTrue()
        assertThat(rooms.getRoom(inherited)!!.policyRevision).isEqualTo(revision)
    }

    @Test fun `玩家身份头像同步只更新仍使用旧头像的房间`() = runBlocking<Unit> {
        val persona = catalog.savePersona(PlayerPersonaEntity(storyId(), "玩家", createdAt = 1, updatedAt = 1))
        suspend fun playerRoom() = manager.createRoom(StoryRoomDraft(
            "房间", listOf(actor("演员")), playerPersonaId = persona.id,
        ))
        val inherited = playerRoom()
        val custom = store.saveImported(portraitPng())
        val customized = playerRoom().copy(playerAvatarPath = custom)
        rooms.updateRoom(customized)
        val unrelated = room()

        val path = store.saveImported(portraitPng())
        val saved = catalog.savePersona(persona.copy(avatarPath = path))
        assertThat(rooms.getRoom(inherited.sessionId)!!.playerAvatarPath).isEqualTo(path)
        assertThat(rooms.getRoom(customized.sessionId)!!.playerAvatarPath).isEqualTo(custom)
        assertThat(rooms.getRoom(unrelated.sessionId)!!.playerAvatarPath).isNull()

        val updatedPath = catalog.updatePersonaAvatar(saved.id, portraitPng()).avatarPath!!
        assertThat(rooms.getRoom(inherited.sessionId)!!.playerAvatarPath).isEqualTo(updatedPath)
        assertThat(rooms.getRoom(customized.sessionId)!!.playerAvatarPath).isEqualTo(custom)
        assertThat(File(path).exists()).isFalse()

        catalog.updatePersonaAvatar(saved.id, null)
        assertThat(File(updatedPath).exists()).isFalse()
        assertThat(rooms.getRoom(inherited.sessionId)!!.playerAvatarPath).isNull()
        assertThat(rooms.getRoom(inherited.sessionId)!!.policyRevision).isEqualTo(inherited.policyRevision)
        assertThat(File(custom).isFile).isTrue()
    }

    @Test fun `房内补丁可设置与清空头像 写回只更新继承旧路径的席位`() = runBlocking<Unit> {
        val first = store.saveImported(portraitPng())
        val card = catalog.saveCharacter(actor("演员").toCharacterCard(1).copy(avatarPath = first))
        val room = characterRoom(card.id)
        val inherited = characterRoom(card.id)
        val customized = characterRoom(card.id)
        val custom = store.saveImported(portraitPng())
        val next = store.saveImported(portraitPng())
        manager.updateParticipant(customized, seat(customized).id,
            StoryParticipantPatch(avatarPath = custom, updateAvatarPath = true))
        val id = seat(room).id

        manager.updateParticipant(room, id, StoryParticipantPatch(avatarPath = next))
        assertThat(seat(room).avatarPath).isEqualTo(first)
        manager.updateParticipant(room, id, StoryParticipantPatch(avatarPath = next, updateAvatarPath = true),
            writeBackToLibrary = true)
        assertThat(seat(room).avatarPath).isEqualTo(next)
        assertThat(catalog.getCharacter(card.id)!!.avatarPath).isEqualTo(next)
        assertThat(seat(inherited).avatarPath).isEqualTo(next)
        assertThat(seat(customized).avatarPath).isEqualTo(custom)
        assertThat(File(first).exists()).isFalse()

        manager.updateParticipant(room, id, StoryParticipantPatch(avatarPath = "  ", updateAvatarPath = true))
        assertThat(seat(room).avatarPath).isNull()
        assertThat(File(next).isFile).isTrue()

        manager.updateParticipant(room, id, StoryParticipantPatch(updateAvatarPath = true), writeBackToLibrary = true)
        assertThat(catalog.getCharacter(card.id)!!.avatarPath).isNull()
        assertThat(seat(inherited).avatarPath).isNull()
        assertThat(seat(customized).avatarPath).isEqualTo(custom)
        assertThat(File(next).exists()).isFalse()
    }

    @Test fun `主持人拒绝头像补丁且取消编辑保留已有引用`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("演员"), actor("主持人", gm = true)))
        val host = manager.getCast(room.sessionId).single { it.kind == "GM" }
        val path = store.saveImported(portraitPng())
        for (patch in listOf(StoryParticipantPatch(avatarPath = path), StoryParticipantPatch(updateAvatarPath = true))) {
            val failure = runCatching { manager.updateParticipant(room.sessionId, host.id, patch) }.exceptionOrNull()
            assertThat((failure as StoryRoomValidationException).path).isEqualTo("/avatar_path")
        }
        val seat = manager.getCast(room.sessionId).single { it.kind == "CHARACTER" }
        manager.updateParticipant(room.sessionId, seat.id, StoryParticipantPatch(avatarPath = path, updateAvatarPath = true))
        catalog.discardUnreferencedAvatar(path)
        assertThat(File(path).isFile).isTrue()
        val cancelled = store.saveImported(portraitPng())
        catalog.discardUnreferencedAvatar(cancelled)
        assertThat(File(cancelled).exists()).isFalse()
        manager.updateParticipant(room.sessionId, seat.id, StoryParticipantPatch(updateAvatarPath = true))
        assertThat(File(path).exists()).isFalse()
    }

    @Test fun `变更的头像须指向受管文件并兼容原样保存历史路径`() = runBlocking<Unit> {
        val file = assets.newFile("外部头像.png").apply { writeBytes(portraitPng()) }
        val card = catalog.saveCharacter(actor("演员").toCharacterCard(1))
        val persona = PlayerPersonaEntity(storyId(), "玩家", file.path, createdAt = 1, updatedAt = 1)
        val room = characterRoom(card.id)
        assertThat(runCatching { catalog.saveCharacter(card.copy(avatarPath = file.path)) }
            .exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(runCatching { catalog.savePersona(persona) }
            .exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(runCatching {
            manager.updateParticipant(room, seat(room).id, StoryParticipantPatch(avatarPath = file.path, updateAvatarPath = true))
        }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(seat(room).avatarPath).isNull()
        assertThat(catalog.getCharacter(card.id)!!.avatarPath).isNull()

        db.playerPersonaDao().save(persona)
        assertThat(catalog.savePersona(persona.copy(name = "改名")).avatarPath).isEqualTo(file.path)
        catalog.updatePersonaAvatar(persona.id, null)
        assertThat(file.isFile).isTrue()
    }

    @Test fun `外层事务回滚保留原头像并清理两类新写入的头像`() = runBlocking<Unit> {
        val path = store.saveImported(portraitPng())
        val card = catalog.saveCharacter(actor("演员").toCharacterCard(1).copy(avatarPath = path))
        val persona = catalog.savePersona(PlayerPersonaEntity(storyId(), "玩家", path, createdAt = 1, updatedAt = 1))
        val room = characterRoom(card.id)
        val rollback = IllegalStateException("回滚")
        val update = runCatching {
            catalog.changePortraitReferences {
                val character = catalog.updateCharacterAvatar(card.id, portraitPng())
                val player = catalog.updatePersonaAvatar(persona.id, portraitPng())
                assertThat(File(character.avatarPath!!).isFile).isTrue()
                assertThat(File(player.avatarPath!!).isFile).isTrue()
                assertThat(File(path).isFile).isTrue()
                assertThat(seat(room).avatarPath).isEqualTo(character.avatarPath)
                throw rollback
            }
        }
        assertThat(update.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        assertThat(update.exceptionOrNull()).hasMessageThat().isEqualTo(rollback.message)
        assertThat(catalog.getCharacter(card.id)!!.avatarPath).isEqualTo(path)
        assertThat(catalog.getPersona(persona.id)!!.avatarPath).isEqualTo(path)
        assertThat(seat(room).avatarPath).isEqualTo(path)
        assertThat(avatarDirectory.listFiles()!!.map(File::getCanonicalPath)).containsExactly(path)
    }

    @Test fun `外部事务未接管头像回收时拒绝写入和清理`() = runBlocking<Unit> {
        val path = store.saveImported(portraitPng())
        val staged = store.saveImported(portraitPng())
        val card = catalog.saveCharacter(actor("演员").toCharacterCard(1).copy(avatarPath = path))
        val update = runCatching {
            db.withTransaction { withContext(Dispatchers.IO) { catalog.updateCharacterAvatar(card.id, portraitPng()) } }
        }
        assertThat(update.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        val discard = runCatching { db.withTransaction { catalog.discardUnreferencedAvatar(staged) } }
        assertThat(discard.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        assertThat(catalog.getCharacter(card.id)!!.avatarPath).isEqualTo(path)
        assertThat(avatarDirectory.listFiles()!!.map(File::getCanonicalPath)).containsExactly(path, staged)

        catalog.changePortraitReferences {
            catalog.discardUnreferencedAvatar(staged)
            assertThat(File(staged).isFile).isTrue()
        }
        assertThat(File(staged).exists()).isFalse()
    }

    private suspend fun characterRoom(cardId: String): String =
        room(cast = listOf(catalog.buildCharacterParticipantSnapshot(cardId))).sessionId

    private suspend fun seat(roomId: String) = manager.getCast(roomId).single()
}
