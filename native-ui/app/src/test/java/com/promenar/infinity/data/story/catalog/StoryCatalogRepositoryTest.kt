package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.interop.*
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.util.Base64
import java.nio.ByteBuffer
import java.util.zip.CRC32

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryCatalogRepositoryTest : StoryTestRoom() {
    @Test fun `角色人设和世界书可独立编辑搜索和快照化`() = runBlocking<Unit> {
        val card = catalog.saveCharacter(CharacterCardEntity("card", "旅人", tagsJson = """["奇幻"]""", createdAt = 1, updatedAt = 1))
        val copy = catalog.copyCharacter(card.id)
        catalog.saveCharacter(copy.copy(name = "游侠"))
        assertThat(catalog.observeCharacters("旅", setOf("奇幻")).first().map { it.id }).containsExactly(card.id)
        assertThat(catalog.getCharacter(copy.id)?.name).isEqualTo("游侠")
        catalog.deleteCharacter(copy.id)
        assertThat(catalog.getCharacter(copy.id)).isNull()

        val p1 = catalog.savePersona(PlayerPersonaEntity("p1", "小明", defaultSlot = 1, createdAt = 1, updatedAt = 1))
        val p2 = catalog.savePersona(p1.copy(id = "p2", name = "小红", defaultSlot = null))
        catalog.setDefaultPersona(p2.id)
        assertThat(catalog.getPersona(p1.id)?.defaultSlot).isNull()
        assertThat(catalog.getDefaultPersona()?.id).isEqualTo(p2.id)
        val book = catalog.saveLorebook(Lorebook(listOf(LorebookEntry("one", content = "地名")), name = "世界"))
        val room = manager.createRoom(StoryRoomDraft("房间", listOf(actor("旅人")), lorebookIds = listOf(book.id)))
        val binding = db.storyRoomDao().getLorebookBindings(room.sessionId).single()
        val entry = catalog.getLorebook(book.id)!!.entries.single()
        catalog.saveLoreEntry(book.id, entry.copy(content = "新地名"))
        assertThat(catalog.exportLorebook(book.id)).contains("新地名")
        assertThat(binding.bookSnapshotJson).contains("地名")
        assertThat(binding.bookSnapshotJson).doesNotContain("新地名")
        assertThat(catalog.refreshLorebookBinding(room.sessionId, binding.id).bindingRevision).isEqualTo(2L)
        catalog.deleteLoreEntry(book.id, entry.id)
        assertThat(catalog.getLorebook(book.id)?.entries).isEmpty()
        catalog.deleteLorebook(book.id)
        catalog.deletePersona(p2.id)
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.playerSnapshotJson).contains("小红")
        assertThat(db.storyRoomDao().getLorebookBindings(room.sessionId).single().sourceLorebookId).isNull()
    }

    @Test fun `酒馆 JSON 和 PNG 导入原子保存内嵌世界书 且默认导出剔除秘密`() = runBlocking<Unit> {
        val book = Lorebook(listOf(
            LorebookEntry("one", content = "公开词条"),
            LorebookEntry("two", content = "私密词条", visibleRoles = listOf("GM")),
        ), name = "内嵌")
        val card = ExportableCharacterCard("科考员", characterBook = book, secretNotes = "秘密种子")
        val json = SillyTavernCardCodec.encode(card, CardSpecVersion.V2, includeSecrets = true)
        val fromJson = catalog.importCharacterJson(json, importEmbeddedLorebook = true)
        assertThat(catalog.getLorebook(fromJson.lorebookId!!)?.entries).hasSize(2)
        val foreignMeta = "Comment\u0000秘密附注".toByteArray()
        val withoutEnd = ONE_PIXEL.copyOf(ONE_PIXEL.size - 12)
        val chunk = "tEXt".toByteArray() + foreignMeta
        val crc = CRC32().apply { update(chunk) }.value.toInt()
        val withMetadata = withoutEnd + ByteBuffer.allocate(foreignMeta.size + 12)
            .putInt(foreignMeta.size).put(chunk).putInt(crc).array() + ONE_PIXEL.takeLast(12).toByteArray()
        val png = SillyTavernPngCodec.writeCardToPng(withMetadata, card, includeSecrets = true)
        val fromPng = catalog.importCharacterPng(png)
        val avatar = File(fromPng.character.avatarPath!!).readBytes()
        assertThat(avatar.toList()).isEqualTo(ONE_PIXEL.toList())
        assertThat(SillyTavernPngCodec.readCardFromPng(catalog.exportCharacterPng(fromJson.character.id)).card.name)
            .isEqualTo(card.name)
        assertThat(runCatching { SillyTavernPngCodec.readCardFromPng(avatar) }.isFailure).isTrue()
        assertThat(catalog.exportCharacterJson(fromPng.character.id, CardSpecVersion.V2)).doesNotContain("秘密种子")
        val exported = SillyTavernPngCodec.readCardFromPng(catalog.exportCharacterPng(fromPng.character.id))
        assertThat(exported.card.secretNotes).isNull()
        assertThat(exported.card.characterBook?.entries?.map { it.content }).containsExactly("公开词条")
        assertThat(catalog.exportCharacterJson(fromPng.character.id, includeSecrets = true)).contains("私密词条")
    }

    @Test fun `客串席位和角色副本独立 且房间遵守演员和硬核视角约束`() = runBlocking<Unit> {
        val originalAvatar = assets.newFile("agent.img").also { it.writeBytes(ONE_PIXEL) }
        val agent = AgentEntity("agent", "老陈", model = "model-a", systemPrompt = "原始提示", temperature = 0.4,
            avatarPath = originalAvatar.absolutePath, createdAt = 1)
        db.agentDao().insert(agent)
        val copy = catalog.importCharacterFromAgent(agent)
        val guest = catalog.buildGuestParticipantSnapshot(agent)
        originalAvatar.writeText("原文件已换")
        assertThat(File(copy.avatarPath!!).readBytes().toList()).isEqualTo(ONE_PIXEL.toList())
        assertThat(File(guest.avatarPath!!).readBytes().toList()).isEqualTo(ONE_PIXEL.toList())
        assertThat(copy.systemPrompt).isEqualTo("原始提示")
        assertThat(guest.modelId).isEqualTo("model-a")
        assertThat(guest.samplingJson).contains("0.4")
        for (invalid in listOf(
            StoryRoomDraft("空", emptyList()),
            StoryRoomDraft("拥挤", List(13) { actor("角色$it") }),
            StoryRoomDraft("多 GM", listOf(actor("一", true), actor("二", true))),
            StoryRoomDraft("缺 GM", listOf(actor("甲")), scheduling = StoryScheduling.GM_LED),
            StoryRoomDraft("超上限", listOf(actor("甲")), maxAutoReplies = 9),
        )) assertThat(runCatching { manager.createRoom(invalid) }.isFailure).isTrue()
        val room = manager.createRoom(StoryRoomDraft("密室", listOf(guest), spoilerLocked = true, opening = "开场"))
        assertThat(db.storyRoomDao().getSession(room.sessionId)?.sessionMode).isEqualTo("theater")
        assertThat(room.headRevision).isEqualTo(1L)
        assertThat(db.storyArtifactDao().getStateVersion(room.sessionId, room.activeHeadMessageId!!)).isNotNull()
        val seat = db.storyRoomDao().getParticipants(room.sessionId).single()
        manager.editParticipant(room.sessionId, seat.id, guest.copy(prompt = "临时修改", modelId = "model-b"))
        assertThat(db.agentDao().getById(agent.id)?.systemPrompt).isEqualTo("原始提示")
        assertThat(runCatching { manager.setPerspective(room.sessionId, StoryPerspective.DIRECTOR) }.isFailure).isTrue()
        manager.concludeAndUnlock(room.sessionId)
        assertThat(manager.setPerspective(room.sessionId, StoryPerspective.DIRECTOR).perspectiveMode).isEqualTo("DIRECTOR")
        assertThat(manager.deleteRoom(room.sessionId)).isEqualTo(1)
        assertThat(db.storyRoomDao().getMessages(room.sessionId)).isEmpty()
    }

    @Test fun `席位退场重入和移除保留历史 创建失败回滚整房`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙"), actor("老陈", true)))
        val rooms = db.storyRoomDao()
        val seats = rooms.getParticipants(room.sessionId)
        val gm = seats.single { it.kind == "GM" }
        val removable = seats.first { it.displayName == "乙" }
        val history = message(room.sessionId, "乙的历史", room.activeHeadMessageId, "CHARACTER", removable.id)
        val settings = manager.updateSettings(room.sessionId, scheduling = StoryScheduling.GM_LED, maxAutoReplies = 8,
            allowBackstageActions = true, allowSelfStateWrite = true)
        assertThat(runCatching { manager.setParticipantPresence(room.sessionId, gm.id, false) }.isFailure).isTrue()
        manager.setParticipantPresence(room.sessionId, removable.id, false)
        manager.setParticipantPresence(room.sessionId, removable.id, true)
        manager.removeParticipant(room.sessionId, removable.id)
        assertThat(manager.getCast(room.sessionId).map { it.id }).doesNotContain(removable.id)
        assertThat(rooms.getMessage(room.sessionId, history.id)?.storyParticipantId).isEqualTo(removable.id)
        assertThat(runCatching { manager.setParticipantPresence(room.sessionId, removable.id, true) }.isFailure).isTrue()
        assertThat(rooms.getRoom(room.sessionId)!!.policyRevision).isGreaterThan(settings.policyRevision)

        val before = db.sessionDao().getTheaterSessions().map { it.id }
        assertThat(runCatching {
            manager.createRoom(StoryRoomDraft("回滚", listOf(actor("甲")), lorebookIds = listOf("缺失世界书")))
        }.isFailure).isTrue()
        assertThat(db.sessionDao().getTheaterSessions().map { it.id }).isEqualTo(before)
    }

    private companion object {
        val ONE_PIXEL: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR4nGNgYAAAAAMAAbitOmMAAAAASUVORK5CYII=",
        )
    }
}
