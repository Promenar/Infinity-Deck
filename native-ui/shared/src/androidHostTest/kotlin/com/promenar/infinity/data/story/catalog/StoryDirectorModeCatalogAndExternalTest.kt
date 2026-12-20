package com.promenar.infinity.data.story.catalog

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.external.StoryExternalTestLibrary
import com.promenar.infinity.data.story.orchestration.StoryExternalStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotFingerprint
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryDirectorModeCatalogAndExternalTest : StoryTestRoom() {
    @Test fun `旧配置保留角色扮演默认值且场景关联映射清理无效项`() {
        val legacy = Json.decodeFromString<StoryRoomConfig>("{}")
        assertEquals(StoryParticipationMode.ROLEPLAY, legacy.participationMode)
        assertEquals(StoryNarrativeStyle.RPG_DIALOGUE, legacy.narrativeStyle)
        assertTrue(legacy.sceneCastMap.isEmpty())
        assertEquals(mapOf("scene" to listOf("seat")), legacy.copy(sceneCastMap = mapOf(
            "" to listOf("seat"), "scene" to listOf("seat", "", "seat", " "), "empty" to listOf(" "),
        )).normalized().sceneCastMap)
    }

    @Test fun `导演建房忽略默认及内联人设并固定全局视角`() = runBlocking<Unit> {
        val persona = catalog.savePersona(PlayerPersonaEntity("default", "默认玩家", description = "公开人设",
            secretNotes = "私密人设", defaultSlot = 1, createdAt = 1, updatedAt = 1))
        val config = StoryRoomConfig(participationMode = StoryParticipationMode.DIRECTOR,
            narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE)
        val draft = StoryRoomDraft("群像", listOf(actor("甲")), perspective = StoryPerspective.PLAYER,
            spoilerLocked = true, roomConfig = config)
        val directorRoom = manager.createRoom(draft)
        val inlineRoom = manager.createRoom(draft.copy(
            inlinePlayerPersona = StoryInlinePlayerDraft("内联玩家", saveToLibrary = true),
        ))
        for (room in listOf(directorRoom, inlineRoom)) {
            assertTrue(room.isDirectorParticipation())
            assertEquals(StoryParticipationMode.DIRECTOR, room.participationMode())
            assertEquals(StoryNarrativeStyle.NOVEL_ENSEMBLE, room.narrativeStyle())
            assertEquals("DIRECTOR", room.perspectiveMode)
            assertFalse(room.spoilerLocked)
            assertNull(room.sourcePlayerPersonaId)
            assertNull(room.playerAvatarPath)
            assertEquals(StoryPlayerProfile("", "", ""), room.playerProfile())
            val error = runCatching { manager.setPerspective(room.sessionId, StoryPerspective.PLAYER) }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
            assertEquals("导演模式固定为全局导演视角，不支持切换为玩家视角", error?.message)
            assertTrue(runCatching { manager.setSpoilerLock(room.sessionId, true) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(runCatching {
                manager.switchRoomPlayerPersona(room.sessionId, persona.id)
            }.exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals(listOf(persona.id), db.playerPersonaDao().getAll().map { it.id })
    }

    @Test fun `草稿切换导演模式清除玩家且开演后不能改变参与模式`() = runBlocking<Unit> {
        val persona = catalog.savePersona(PlayerPersonaEntity("default", "默认玩家", description = "描述",
            secretNotes = "备注", defaultSlot = 1, createdAt = 1, updatedAt = 1))
        val draft = manager.createRoom(StoryRoomDraft("草稿", listOf(actor("甲")), spoilerLocked = true))
        assertEquals(persona.id, draft.sourcePlayerPersonaId)
        val id = draft.sessionId
        val director = manager.updateRoomConfig(id, participationMode = StoryParticipationMode.DIRECTOR,
            narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE)
        assertEquals("DIRECTOR", director.perspectiveMode)
        assertFalse(director.spoilerLocked)
        assertNull(director.sourcePlayerPersonaId)
        assertNull(director.playerAvatarPath)
        assertEquals(StoryPlayerProfile("", "", ""), director.playerProfile())
        assertEquals(StoryNarrativeStyle.NOVEL_ENSEMBLE, director.narrativeStyle())
        assertEquals(draft.policyRevision + 1, director.policyRevision)
        // 直接保存导演输入，独立验证根消息也能标记开演，作者入口由编排工作包覆盖。
        val input = db.storyRoomDao().getMessages(id).single().copy(
            id = storyId(), content = "镜头转向车站", storyAuthorKind = "DIRECTOR",
        )
        assertTrue(hasStartedStoryTurns(listOf(input)))
        db.messageDao().insert(input)
        val error = runCatching {
            manager.updateRoomConfig(id, participationMode = StoryParticipationMode.ROLEPLAY)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("开演"))
        assertEquals(director, db.storyRoomDao().getRoom(id))
        val style = manager.updateRoomConfig(id, narrativeStyle = StoryNarrativeStyle.RPG_DIALOGUE)
        assertEquals(StoryParticipationMode.DIRECTOR, style.participationMode())
        assertEquals(StoryNarrativeStyle.RPG_DIALOGUE, style.narrativeStyle())
        val roleplay = room(title = "角色扮演")
        message(roleplay.sessionId, "出发", roleplay.activeHeadMessageId)
        assertTrue(runCatching {
            manager.updateRoomConfig(roleplay.sessionId, participationMode = StoryParticipationMode.DIRECTOR)
        }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun `切场景同步角色在场状态并克隆有效的房间关联`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙"), actor("退休角色"), actor("主持", gm = true)))
        val id = room.sessionId
        val cast = manager.getCast(id)
        val (a, b, retired, gm) = cast
        val first = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("站台")).id)
        val second = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("餐车")).id)
        val third = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("大厅")).id)
        val other = this@StoryDirectorModeCatalogAndExternalTest.room(title = "另一房间")
        val foreignSeat = manager.getCast(other.sessionId).single()
        val foreignScene = catalog.bindSceneToRoom(other.sessionId, first.sourceSceneId!!)
        val before = db.storyRoomDao().getRoom(id)!!
        for ((binding, seats) in listOf(first.id to listOf(gm.id), first.id to listOf(foreignSeat.id),
            foreignScene.id to listOf(a.id))) {
            assertTrue(runCatching { manager.updateSceneCast(id, binding, seats) }.exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals(before, db.storyRoomDao().getRoom(id))
        val assigned = manager.updateSceneCast(id, first.id, listOf(a.id, retired.id, a.id))
        assertEquals(listOf(a.id, retired.id), assigned.playerSnapshot().roomConfig.sceneCastMap[first.id])
        assertEquals(before.policyRevision + 1, assigned.policyRevision)
        manager.updateSceneCast(id, second.id, listOf(b.id))
        manager.updateSceneCast(id, third.id, listOf(retired.id))
        manager.removeParticipant(id, retired.id)
        assertTrue(runCatching {
            manager.updateSceneCast(id, third.id, listOf(retired.id))
        }.exceptionOrNull() is IllegalArgumentException)

        val synced = manager.setActiveScene(id, first.id)
        assertEquals(first.id, synced.activeSceneBindingId)
        val active = manager.getCast(id).associateBy { it.id }
        assertEquals("PRESENT", active[a.id]?.presence)
        assertEquals("ABSENT", active[b.id]?.presence)
        assertEquals("SCENE_SYNC", active[b.id]?.snapshot()?.absenceUpdatedBy)
        assertEquals(synced.policyRevision, active[b.id]?.snapshot()?.presenceRevision)
        assertEquals(gm, active[gm.id])
        assertEquals("ABSENT", db.storyRoomDao().getParticipants(id).first { it.id == retired.id }.presence)

        val switched = manager.setActiveScene(id, second.id, syncCast = false)
        assertEquals(second.id, switched.activeSceneBindingId)
        assertEquals(active, manager.getCast(id).associateBy { it.id })
        manager.setActiveScene(id, third.id)
        assertEquals(active, manager.getCast(id).associateBy { it.id })
        manager.setActiveScene(id, second.id)
        val secondCast = manager.getCast(id).associateBy { it.id }
        assertEquals("ABSENT", secondCast[a.id]?.presence)
        assertEquals("PRESENT", secondCast[b.id]?.presence)
        assertEquals(gm, secondCast[gm.id])

        val clone = manager.cloneRoomAsDraft(id)
        val clonedScenes = catalog.listRoomScenes(clone.sessionId).associateBy { it.sourceSceneId }
        val clonedCast = manager.getCast(clone.sessionId).associateBy { it.displayName }
        val newFirst = clonedScenes.getValue(first.sourceSceneId).id
        val newSecond = clonedScenes.getValue(second.sourceSceneId).id
        assertEquals(newSecond, clone.activeSceneBindingId)
        assertEquals(mapOf(newFirst to listOf(clonedCast.getValue("甲").id),
            newSecond to listOf(clonedCast.getValue("乙").id)), clone.playerSnapshot().roomConfig.sceneCastMap)
        assertEquals("ABSENT", clonedCast.getValue("甲").presence)
        assertEquals("PRESENT", clonedCast.getValue("乙").presence)
        assertNotEquals(first.id, newFirst)
        assertNotEquals(a.id, clonedCast.getValue("甲").id)

        assertEquals(1, catalog.unbindSceneFromRoom(id, second.id))
        val remaining = db.storyRoomDao().getRoom(id)!!.playerSnapshot().roomConfig.sceneCastMap
        assertFalse(second.id in remaining)
        val cleared = manager.updateSceneCast(id, first.id, emptyList())
        assertFalse(first.id in cleared.playerSnapshot().roomConfig.sceneCastMap)
        assertTrue(manager.updateSceneCast(id, third.id, emptyList()).playerSnapshot().roomConfig.sceneCastMap.isEmpty())
    }

    @Test fun `仅主持参考覆盖整夹公开挂载并校验检索范围及来源新鲜度`() = runBlocking<Unit> {
        val fixtures = StoryExternalTestLibrary(db)
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 公开正文")
        fixtures.chunk(fixtures.future, "anchor 主持参考正文")
        fixtures.relation(fixtures.first, "公开角色")
        fixtures.relation(fixtures.future, "主持参考角色")
        val service = StoryExternalKnowledgeService(db)
        val config = StoryExternalKnowledgeConfig(enabled = true, graphEnabled = true,
            collections = listOf(StoryExternalCollectionMount(fixtures.work)), folderIds = listOf(fixtures.folder),
            documentIds = listOf(fixtures.future), gmOnlyDocumentIds = listOf(fixtures.future, fixtures.future))
        val room = manager.createRoom(StoryRoomDraft("资料隔离", listOf(actor("甲"), actor("主持", gm = true)),
            roomConfig = StoryRoomConfig(externalKnowledge = config)))
        val mounted = room.playerSnapshot().roomConfig.externalKnowledge
        assertEquals(listOf(fixtures.future), mounted.gmOnlyDocumentIds)
        assertEquals(3, mounted.totalMountCount())
        val character = manager.getCast(room.sessionId).first { it.kind == "CHARACTER" }
        suspend fun search(speaker: StoryReader, audience: List<String>? = null, allow: Boolean = true,
            knowledge: StoryExternalKnowledgeConfig = mounted) = service.retrieve(
            room.sessionId, knowledge, "anchor", null, null, speaker, audience, allow, 8_000, String::length,
        )
        suspend fun isCurrent(knowledge: StoryExternalKnowledgeConfig, result: com.promenar.infinity.data.story.external.StoryExternalResult) =
            withContext(Dispatchers.IO) { service.sourcesAreCurrent(knowledge, result) }
        // 旁白使用玩家轨道，公开主持回复也只能读取公开资料。
        for (speaker in listOf(StoryReader.Character(character.id), StoryReader.Player, StoryReader.Gm)) {
            val result = search(speaker)
            assertEquals(listOf(fixtures.first), result.snippets.map { it.documentId })
            assertEquals(listOf("公开角色"), result.graphPaths.map { it.nodes.last().label })
            assertTrue(result.backstageSnippets.isEmpty())
            assertTrue(result.backstageGraphPaths.isEmpty())
            assertTrue(isCurrent(mounted, result))
        }
        assertTrue(search(StoryReader.Gm, listOf("GM"), allow = false).backstageSnippets.isEmpty())
        assertTrue(search(StoryReader.Gm, listOf("GM", "PLAYER")).backstageSnippets.isEmpty())
        val privateResult = search(StoryReader.Gm, listOf("GM"))
        assertEquals(listOf(fixtures.future), privateResult.backstageSnippets.map { it.documentId })
        assertEquals(listOf("主持参考角色"), privateResult.backstageGraphPaths.map { it.nodes.last().label })
        assertTrue(isCurrent(mounted, privateResult))
        val publicConfig = mounted.copy(gmOnlyDocumentIds = emptyList())
        assertFalse(isCurrent(publicConfig, privateResult))
        assertFalse(isCurrent(mounted, search(StoryReader.Player, knowledge = publicConfig)))
        assertEquals(publicConfig, mounted.forViewer(director = false, spoilerLocked = false))
        assertEquals(mounted, mounted.forViewer(director = true, spoilerLocked = false))
        val edited = manager.updateExternalKnowledge(room.sessionId, publicConfig.copy(graphEnabled = false), false)
            .playerSnapshot().roomConfig.externalKnowledge
        assertEquals(mounted.gmOnlyDocumentIds, edited.gmOnlyDocumentIds)
        assertFalse(edited.graphEnabled)
        assertEquals("仅主持参考", service.inspectRoomMounts(mounted, true, false)
            .single { it.id == fixtures.future }.statusMessage)
        val privateOnly = mounted.copy(collections = emptyList(), folderIds = emptyList(), documentIds = emptyList())
        assertEquals(1, privateOnly.totalMountCount())
        assertTrue(service.inspectRoomMounts(privateOnly, false, false).isEmpty())
        assertFalse(privateOnly.isEmpty())
        assertEquals(listOf(fixtures.future), search(StoryReader.Gm, listOf("GM"), knowledge = privateOnly)
            .backstageSnippets.map { it.documentId })
        val noPublic = search(StoryReader.Player, knowledge = privateOnly)
        assertTrue(noPublic.snippets.isEmpty())
        assertTrue(noPublic.backstageSnippets.isEmpty())
        assertNotEquals(StoryExternalStatus.SOURCE_UNAVAILABLE, noPublic.status)
        assertTrue(privateOnly.forViewer(director = false, spoilerLocked = false).isEmpty())

        val folderOnly = privateOnly.copy(gmOnlyDocumentIds = emptyList(), gmOnlyFolderIds = listOf(fixtures.folder))
        assertFalse(folderOnly.isEmpty())
        assertEquals(1, folderOnly.totalMountCount())
        val folderResult = search(StoryReader.Gm, listOf("GM"), knowledge = folderOnly)
        assertEquals(setOf(fixtures.first, fixtures.future), folderResult.backstageSnippets.map { it.documentId }.toSet())
        assertTrue(isCurrent(folderOnly, folderResult))
        val folderOverlap = search(StoryReader.Player, knowledge = folderOnly.copy(folderIds = listOf(fixtures.folder)))
        assertTrue(folderOverlap.snippets.isEmpty())
        assertTrue(folderOnly.forViewer(director = false, spoilerLocked = false).gmOnlyFolderIds.isEmpty())
        assertFalse(service.inspectRoomMounts(folderOnly, true, false).single().title.isBlank())
        assertTrue(runCatching { service.validate(folderOnly.copy(gmOnlyFolderIds = listOf(fixtures.first))) }.isFailure)

        val fingerprint = StoryRoomSnapshotFingerprint(db)
        suspend fun digest(knowledge: StoryExternalKnowledgeConfig) = withContext(Dispatchers.IO) {
            db.withTransaction { fingerprint.roomRows(room.sessionId, knowledge) }
        }
        val documentDigest = digest(privateOnly)
        val folderDigest = digest(folderOnly)
        db.fileEntryDao().update(fixtures.file(fixtures.future, "第2章.md", parent = fixtures.folder).copy(hash = "changed"))
        assertFalse(isCurrent(mounted, privateResult))
        assertNotEquals(documentDigest, digest(privateOnly))
        assertNotEquals(folderDigest, digest(folderOnly))
    }
}
