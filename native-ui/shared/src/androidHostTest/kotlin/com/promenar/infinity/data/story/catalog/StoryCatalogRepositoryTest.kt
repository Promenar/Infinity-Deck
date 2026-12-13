package com.promenar.infinity.data.story.catalog

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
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
    @Test fun `剧场默认模型可持久化并清除空白设置`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
        val store = StoryDefaultModelStore(preferences)
        store.setChatModelId("剧场聊天")
        store.setSpeechModelId("剧场语音")
        assertThat(store.state.value).isEqualTo(StoryDefaultModels("剧场聊天", "剧场语音"))
        assertThat(StoryDefaultModelStore(preferences).current()).isEqualTo(store.state.value)
        store.setChatModelId("  ")
        store.setSpeechModelId(null)
        assertThat(store.state.value).isEqualTo(StoryDefaultModels())
        assertThat(preferences.contains(StoryDefaultModelStore.KEY_DEFAULT_CHAT_MODEL)).isFalse()
        assertThat(preferences.contains(StoryDefaultModelStore.KEY_DEFAULT_SPEECH_MODEL)).isFalse()
    }

    @Test fun `剧场默认主持人模型可跨实例恢复并监听偏好变更`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
        val key = StoryDefaultModelStore.KEY_DEFAULT_HOST_MODEL
        val store = StoryDefaultModelStore(preferences)
        assertThat(store.current().hostModelId).isNull()

        store.setHostModelId("主持模型")
        assertThat(preferences.getString(key, null)).isEqualTo("主持模型")
        assertThat(store.state.value.hostModelId).isEqualTo("主持模型")
        val reopened = StoryDefaultModelStore(preferences)
        assertThat(reopened.current().hostModelId).isEqualTo("主持模型")

        preferences.edit().putString(key, "恢复的主持模型").apply()
        assertThat(store.state.value.hostModelId).isEqualTo("恢复的主持模型")
        assertThat(reopened.state.value.hostModelId).isEqualTo("恢复的主持模型")
        preferences.edit().putString(key, "  ").apply()
        assertThat(store.state.value.hostModelId).isNull()

        store.setHostModelId("  ")
        assertThat(preferences.contains(key)).isFalse()
        store.setHostModelId("主持模型")
        store.setHostModelId(null)
        assertThat(preferences.contains(key)).isFalse()
        assertThat(reopened.state.value.hostModelId).isNull()
        assertThat(StoryDefaultModelStore(preferences).current().hostModelId).isNull()
    }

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

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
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
        val portrait = fromPng.character.portraitManifest().default!!
        assertThat(portrait.path).isNotEqualTo(fromPng.character.avatarPath)
        assertThat(File(portrait.path).isFile).isTrue()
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

    @Test fun `开演前可移除席位 开演后只能暂离 创建失败回滚整房`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙"), actor("丙"), actor("主持", true)))
        val rooms = db.storyRoomDao()
        val seats = rooms.getParticipants(room.sessionId)
        val gm = seats.single { it.kind == "GM" }
        val removed = seats.first { it.displayName == "丙" }
        val active = seats.first { it.displayName == "乙" }
        val settings = manager.updateSettings(room.sessionId, scheduling = StoryScheduling.GM_LED)
        assertThat(runCatching { manager.setParticipantPresence(room.sessionId, gm.id, false) }.isFailure).isTrue()
        assertThat(manager.removeParticipant(room.sessionId, removed.id).snapshot().retired).isTrue()
        assertThat(manager.getCast(room.sessionId).map { it.id }).doesNotContain(removed.id)
        assertThat(runCatching { manager.setParticipantPresence(room.sessionId, removed.id, true) }.isFailure).isTrue()

        val history = message(room.sessionId, "乙的历史", room.activeHeadMessageId, "CHARACTER", active.id)
        val failure = runCatching { manager.removeParticipant(room.sessionId, active.id) }.exceptionOrNull()
        assertThat(failure?.message).contains("可将角色设为暂离")
        val absent = manager.setParticipantPresence(room.sessionId, active.id, false, "  前往港城  ")
        assertThat(absent.presence).isEqualTo("ABSENT")
        assertThat(absent.profile().absenceNote).isEqualTo("前往港城")
        assertThat(absent.profile().absenceUpdatedBy).isEqualTo("USER")
        val returned = manager.setParticipantPresence(room.sessionId, active.id, true)
        assertThat(returned.profile().absenceNote).isEmpty()
        assertThat(returned.profile().absenceUpdatedBy).isNull()
        assertThat(rooms.getMessage(room.sessionId, history.id)?.storyParticipantId).isEqualTo(active.id)
        assertThat(rooms.getRoom(room.sessionId)!!.policyRevision).isGreaterThan(settings.policyRevision)
        val solo = room()
        val only = manager.getCast(solo.sessionId).single()
        val lastSeatError = runCatching { manager.setParticipantPresence(solo.sessionId, only.id, false) }.exceptionOrNull()
        assertThat(lastSeatError?.message).contains("至少需保留 1 名在场演员")
        assertThat(manager.getCast(solo.sessionId).single().presence).isEqualTo("PRESENT")

        val before = db.sessionDao().getTheaterSessions().map { it.id }
        assertThat(runCatching {
            manager.createRoom(StoryRoomDraft("回滚", listOf(actor("甲")), lorebookIds = listOf("缺失世界书")))
        }.isFailure).isTrue()
        assertThat(db.sessionDao().getTheaterSessions().map { it.id }).isEqualTo(before)
    }

    @Test fun `房间补丁保留隐藏字段并按需写回资料库`() = runBlocking<Unit> {
        val card = catalog.saveCharacter(CharacterCardEntity(
            "card", "旅人", secretNotes = "角色秘密", createdAt = 1, updatedAt = 1,
        ))
        val persona = catalog.savePersona(PlayerPersonaEntity(
            "p", "玩家甲", secretNotes = "玩家秘密", defaultSlot = 1, createdAt = 1, updatedAt = 1,
        ))
        val room = room(cast = listOf(actor("旅人").copy(
            characterCardId = card.id, secretNotes = card.secretNotes, prompt = "原提示",
            postHistoryInstructions = "原附加指令",
        )))
        val id = manager.getCast(room.sessionId).single().id
        val edited = manager.updateParticipantInRoom(room.sessionId, id, StoryParticipantPatch(
            displayName = " 游侠 ", description = "公开设定", personality = "谨慎", scenario = "雾港",
            messageExamples = "你好", modelId = "角色模型", updateModelId = true,
        ))
        assertThat(edited.displayName).isEqualTo("游侠")
        assertThat(edited.secretNotes).isEqualTo("角色秘密")
        assertThat(edited.profile().systemPrompt).isEqualTo("原提示")
        assertThat(edited.profile().postHistoryInstructions).isEqualTo("原附加指令")
        assertThat(catalog.getCharacter(card.id)?.name).isEqualTo("旅人")

        val projection = StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player).first()!!
        val projected = projection.participants.single()
        assertThat(projected.profile().description).isEqualTo("公开设定")
        assertThat(projected.profile().personality).isEqualTo("谨慎")
        assertThat(projected.profile().scenario).isEqualTo("雾港")
        assertThat(projected.profile().messageExamples).isEqualTo("你好")
        assertThat(projected.secretNotes).isEmpty()
        assertThat(projected.promptOverride).isNull()
        assertThat(projected.profile().systemPrompt).isEmpty()
        assertThat(projected.profile().postHistoryInstructions).isEmpty()

        val synced = manager.updateParticipantInRoom(room.sessionId, id, StoryParticipantPatch(
            displayName = "新名字", systemPrompt = "新提示", updateModelId = true,
            speechModelId = "语音", updateSpeechModelId = true, voiceId = "音色", updateVoiceId = true,
        ), writeBackToLibrary = true)
        assertThat(synced.promptOverride).isEqualTo("新提示")
        assertThat(synced.profile().systemPrompt).isEqualTo("新提示")
        assertThat(synced.modelId).isNull()
        val libraryCard = catalog.getCharacter(card.id)!!
        assertThat(libraryCard.name).isEqualTo("新名字")
        assertThat(libraryCard.systemPrompt).isEqualTo("新提示")
        assertThat(libraryCard.secretNotes).isEqualTo("角色秘密")
        assertThat(libraryCard.speechModelId).isEqualTo("语音")
        assertThat(libraryCard.voiceId).isEqualTo("音色")
        assertThat(libraryCard.description).isEmpty()

        val local = manager.updateRoomPlayerPersona(room.sessionId, "房内玩家", "房内描述")
        assertThat(local.playerProfile()).isEqualTo(StoryPlayerProfile("房内玩家", "房内描述", "玩家秘密"))
        assertThat(catalog.getPersona(persona.id)?.name).isEqualTo("玩家甲")
        manager.updateRoomPlayerPersona(room.sessionId, "写回玩家", "新描述", writeBackToLibrary = true)
        assertThat(catalog.getPersona(persona.id)?.name).isEqualTo("写回玩家")
        assertThat(catalog.getPersona(persona.id)?.secretNotes).isEqualTo("玩家秘密")
        val secondAvatar = StoryAvatarStore(File(assets.root, "avatars")).saveImported(ONE_PIXEL)
        val second = catalog.savePersona(PlayerPersonaEntity(
            "p2", "玩家乙", avatarPath = secondAvatar, createdAt = 1, updatedAt = 1,
        ))
        val switched = manager.switchRoomPlayerPersona(room.sessionId, second.id)
        assertThat(switched.playerProfile().name).isEqualTo("玩家乙")
        assertThat(switched.playerAvatarPath).isEqualTo(secondAvatar)
        assertThat(manager.switchRoomPlayerPersona(room.sessionId, null).sourcePlayerPersonaId).isEqualTo(persona.id)
    }

    @Test fun `旧版全员暂离房间可在恢复在场时保留并热改旧快照`() = runBlocking<Unit> {
        val room = room()
        val seat = manager.getCast(room.sessionId).single()
        db.storyRoomDao().saveParticipant(seat.copy(
            presence = "ABSENT", secretNotes = "旧秘密",
            characterSnapshotJson = """{"description":"旧设定","systemPrompt":"旧提示"}""",
        ))
        val updated = manager.updateParticipantInRoom(
            room.sessionId, seat.id, StoryParticipantPatch(displayName = "新名字", present = true),
        )
        assertThat(updated.presence).isEqualTo("PRESENT")
        assertThat(updated.displayName).isEqualTo("新名字")
        assertThat(updated.profile().description).isEqualTo("旧设定")
        assertThat(updated.profile().systemPrompt).isEqualTo("旧提示")
        assertThat(updated.secretNotes).isEqualTo("旧秘密")
    }

    @Test fun `房间通用模型存入会话并可清除`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("房间", listOf(actor("甲")), modelId = "创建模型"))
        val rooms = db.storyRoomDao()
        assertThat(rooms.getSession(room.sessionId)?.modelId).isEqualTo("创建模型")
        val updated = manager.updateRoomModel(room.sessionId, "新模型")
        assertThat(updated.policyRevision).isEqualTo(room.policyRevision + 1)
        assertThat(rooms.getSession(room.sessionId)?.modelId).isEqualTo("新模型")
        val cleared = manager.updateRoomModel(room.sessionId, "  ")
        assertThat(cleared.policyRevision).isEqualTo(updated.policyRevision + 1)
        assertThat(rooms.getSession(room.sessionId)?.modelId).isNull()
    }

    @Test fun `多本世界书按视角统计词条并追踪来源和修订`() = runBlocking<Unit> {
        val first = catalog.saveLorebook(Lorebook(listOf(
            LorebookEntry("public", content = "公开地名"),
            LorebookEntry("secret", content = "秘密地名", visibleRoles = listOf("GM")),
        ), name = "雾港"))
        val second = catalog.saveLorebook(Lorebook(listOf(LorebookEntry("second", content = "天气")), name = "远洋"))
        val room = manager.createRoom(StoryRoomDraft(
            "地图", listOf(actor("主持", true), actor("甲")), lorebookIds = listOf(first.id, second.id),
            perspective = StoryPerspective.DIRECTOR, modelId = "房间模型",
        ))
        val id = room.sessionId
        val service = StoryRoomSnapshotService(db)
        suspend fun snapshot(viewer: StoryReader) = service.observeRoomSnapshot(id, viewer).first()!!
        val player = snapshot(StoryReader.Player)
        assertThat(player.hasStoryTurns).isFalse()
        assertThat(player.lorebookInfos.map { it.title }).containsExactly("雾港", "远洋").inOrder()
        assertThat(player.lorebookInfos.map { it.entryCount }).containsExactly(1, 1)
        assertThat(snapshot(StoryReader.Director).lorebookInfos.first().entryCount).isEqualTo(2)
        val binding = player.lorebookInfos.first()
        assertThat(binding.sourceExists).isTrue()
        catalog.refreshLorebookBinding(id, binding.bindingId)
        assertThat(snapshot(StoryReader.Player).lorebookInfos.first().bindingRevision).isEqualTo(2)
        catalog.deleteLorebook(first.id)
        assertThat(snapshot(StoryReader.Player).lorebookInfos.first().sourceExists).isFalse()

        manager.setParticipantPresence(id, manager.getCast(id).last().id, false, "出门")
        val overview = service.observeRoomsOverview().first().single()
        assertThat(overview.presentCount).isEqualTo(1)
        assertThat(overview.absentCount).isEqualTo(1)
        assertThat(overview.roomModelId).isEqualTo("房间模型")
        assertThat(overview.lorebooks.map { it.title }).containsExactly("雾港", "远洋").inOrder()
    }

    private companion object {
        val ONE_PIXEL: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR4nGNgYAAAAAMAAbitOmMAAAAASUVORK5CYII=",
        )
    }
}
