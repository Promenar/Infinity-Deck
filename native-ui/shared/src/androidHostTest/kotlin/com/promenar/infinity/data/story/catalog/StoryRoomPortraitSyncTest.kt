package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRoomPortraitSyncTest : StoryTestRoom() {
    private val dao get() = db.storyRoomDao()

    @Test fun `资料库逐槽同步多个房间且保留偏离槽换装及未知字段`() = runBlocking<Unit> {
        val card = blankCard()
        val first = linkedRoom(card.id)
        val second = linkedRoom(card.id)
        val initial = catalog.importPortraitAsset(portraitPng())
        val replacement = catalog.importPortraitAsset(portraitGif())
        val separate = catalog.importPortraitAsset(portraitPng(80, 80))
        val override = catalog.importPortraitAsset(portraitPng(96, 96))
        val unknown = Json.parseToJsonElement("""{"literal":[1,null,"备注"]}""")
        val secondSeat = seat(second)
        val snapshot = secondSeat.snapshot().copy(
            description = "房间人设", absenceNote = "出门", absenceUpdatedBy = "USER",
            portraitManifest = StoryPortraitManifest(expressions = mapOf("sad" to separate)),
            roomPortraitOverride = override, roomPortraitOverrideLabel = "雨衣",
        )
        val secondOriginal = secondSeat.copy(presence = "ABSENT", secretNotes = "私注",
            characterSnapshotJson = JsonObject(storySnapshotJson.encodeToJsonElement(snapshot).jsonObject +
                ("future" to unknown)).toString())
        dao.saveParticipant(secondOriginal)
        val roomRows = listOf(first, second).associateWith { dao.getRoom(it) }

        val allInitial = StoryPortraitManifest(initial, StoryMood.entries.associate { it.key to initial })
        val saved = catalog.saveCharacter(card.withPortraitManifest(allInitial))
        assertThat(seat(first).effectivePortraitManifest()).isEqualTo(allInitial)
        assertThat(seat(second).effectivePortraitManifest()).isEqualTo(
            allInitial.copy(expressions = allInitial.expressions + ("sad" to separate)),
        )
        assertThat(seat(second).resolvePortrait()).isEqualTo(override)

        catalog.setCharacterDefaultPortrait(card.id, replacement)
        catalog.setCharacterExpressionPortrait(card.id, StoryMood.HAPPY, replacement)
        catalog.setCharacterExpressionPortrait(card.id, StoryMood.SAD, null)
        assertThat(seat(first).resolvePortrait()).isEqualTo(initial)
        assertThat(seat(first).effectivePortraitManifest().default).isEqualTo(replacement)
        assertThat(seat(second).effectivePortraitManifest().expressions["sad"]).isEqualTo(separate)
        assertThat(seat(second).effectivePortraitManifest().expressions["happy"]).isEqualTo(replacement)

        catalog.saveCharacter(saved.withPortraitManifest(StoryPortraitManifest()))
        assertThat(seat(first).effectivePortraitManifest()).isEqualTo(StoryPortraitManifest())
        val finalSeat = seat(second)
        assertThat(finalSeat.effectivePortraitManifest())
            .isEqualTo(StoryPortraitManifest(expressions = mapOf("sad" to separate)))
        assertThat(finalSeat.copy(characterSnapshotJson = secondOriginal.characterSnapshotJson,
            updatedAt = secondOriginal.updatedAt)).isEqualTo(secondOriginal)
        val finalJson = storySnapshotJson.parseToJsonElement(finalSeat.characterSnapshotJson).jsonObject
        val originalJson = storySnapshotJson.parseToJsonElement(secondOriginal.characterSnapshotJson).jsonObject
        assertThat(finalJson - "portraitManifest").isEqualTo(originalJson - "portraitManifest")
        assertThat(finalJson.getValue("portraitManifest").jsonObject).doesNotContainKey("default")
        assertThat(finalJson.getValue("portraitManifest").jsonObject.getValue("expressions").jsonObject.keys)
            .containsExactly("sad")
        roomRows.forEach { (id, row) -> assertThat(dao.getRoom(id)).isEqualTo(row) }
        assertThat(File(initial.path).exists()).isFalse()
        assertThat(File(replacement.path).exists()).isFalse()
        assertThat(File(separate.path).isFile).isTrue()
        assertThat(File(override.path).isFile).isTrue()
    }

    @Test fun `席位写入失败回滚资料库且另一个房间引用阻止回收`() = runBlocking<Unit> {
        val card = blankCard()
        val initial = catalog.importPortraitAsset(portraitPng())
        val replacement = catalog.importPortraitAsset(portraitGif())
        catalog.setCharacterDefaultPortrait(card.id, initial)
        val linked = linkedRoom(card.id)
        val independent = room().sessionId
        manager.updateParticipant(independent, seat(independent).id, StoryParticipantPatch(
            roomPortraitOverride = initial, updateRoomPortraitOverride = true,
        ))
        val beforeCard = catalog.getCharacter(card.id)
        val beforeSeat = seat(linked)
        db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER fail_portrait_sync
            BEFORE UPDATE OF character_snapshot_json ON session_participants
            BEGIN SELECT RAISE(ABORT, 'fixture'); END""")
        assertThat(runCatching { catalog.setCharacterDefaultPortrait(card.id, replacement) }.isFailure).isTrue()
        assertThat(catalog.getCharacter(card.id)).isEqualTo(beforeCard)
        assertThat(seat(linked)).isEqualTo(beforeSeat)
        assertThat(File(initial.path).isFile).isTrue()

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_portrait_sync")
        catalog.setCharacterDefaultPortrait(card.id, replacement)
        assertThat(seat(linked).resolvePortrait()).isEqualTo(replacement)
        assertThat(seat(independent).resolvePortrait()).isEqualTo(initial)
        assertThat(File(initial.path).isFile).isTrue()
        manager.deleteRoom(independent)
        assertThat(File(initial.path).exists()).isFalse()
    }

    @Test fun `资料库修改只同步变化槽并保留损坏快照原文`() = runBlocking<Unit> {
        val card = blankCard()
        val valid = linkedRoom(card.id)
        val broken = linkedRoom(card.id)
        val ambiguous = linkedRoom(card.id)
        val raw = """{ "description": { "invalid": true }, "future": [1] }"""
        val brokenRow = seat(broken).copy(characterSnapshotJson = raw)
        dao.saveParticipant(brokenRow)
        val ambiguousRow = seat(ambiguous).copy(characterSnapshotJson = """{"future":1,"future":2}""")
        dao.saveParticipant(ambiguousRow)
        val outside = StoryPortraitAsset(assets.newFile("outside.png").apply { writeBytes(portraitPng()) }.absolutePath)
        db.characterCardDao().save(card.withPortraitManifest(StoryPortraitManifest(outside, mapOf("sad" to outside))))
        val validAsset = catalog.importPortraitAsset(portraitPng())
        val saved = catalog.setCharacterExpressionPortrait(card.id, StoryMood.HAPPY, validAsset)
        assertThat(seat(valid).effectivePortraitManifest()).isEqualTo(
            StoryPortraitManifest(expressions = mapOf("happy" to validAsset)),
        )
        val before = seat(valid)
        val manifest = saved.portraitManifest()
        catalog.saveCharacter(saved.withPortraitManifest(manifest.copy(expressions = manifest.expressions +
            ("nervous" to outside))))
        assertThat(seat(valid)).isEqualTo(before)
        assertThat(seat(broken)).isEqualTo(brokenRow)
        assertThat(seat(ambiguous)).isEqualTo(ambiguousRow)
    }

    @Test fun `房间概览首读回填合法缺槽且保持在场备注头像与主持人数据`() = runBlocking<Unit> {
        val card = blankCard()
        val roomId = linkedRoom(card.id)
        val customRoom = linkedRoom(card.id)
        val gmRoom = room(cast = listOf(actor("另一个角色"), actor("主持", gm = true))).sessionId
        val image = catalog.importPortraitAsset(portraitPng())
        val separate = catalog.importPortraitAsset(portraitPng(80, 80))
        val override = catalog.importPortraitAsset(portraitPng(96, 96))
        val missing = catalog.importPortraitAsset(portraitGif())
        assertThat(File(missing.path).delete()).isTrue()
        val outside = StoryPortraitAsset(assets.newFile("outside.png").apply { writeBytes(portraitPng()) }.absolutePath)
        val library = StoryPortraitManifest(image, mapOf("happy" to image, "nervous" to image, "angry" to missing,
            "sad" to outside, "external" to image))
        db.characterCardDao().save(card.withPortraitManifest(library))
        val beforeRoom = dao.getRoom(roomId)
        val gm = dao.getParticipants(gmRoom).single { it.kind == "GM" }.copy(characterCardId = card.id)
        dao.saveParticipant(gm)
        val avatar = catalog.updateCharacterAvatar(card.id, portraitPng(48, 48)).avatarPath
        val legacy = seat(roomId).copy(presence = "ABSENT", secretNotes = "旧备注", characterSnapshotJson =
            """{"absenceNote":"旅行","portraitManifest":{"expressions":{"happy":${storySnapshotJson.encodeToString(separate)}}},"future":42}""")
        dao.saveParticipant(legacy)
        val customSeat = seat(customRoom)
        val customSnapshot = customSeat.snapshot().copy(
            portraitManifest = StoryPortraitManifest(default = separate),
            roomPortraitOverride = override,
            roomPortraitOverrideLabel = "雨衣",
        )
        dao.saveParticipant(customSeat.copy(characterSnapshotJson = storySnapshotJson.encodeToString(customSnapshot)))

        val service = StoryRoomSnapshotService(db, catalog = catalog)
        service.observeRoomsOverview().first()
        service.awaitPortraitBackfillForTesting()
        assertThat(seat(roomId).effectivePortraitManifest()).isEqualTo(
            StoryPortraitManifest(image, mapOf("happy" to separate, "nervous" to image)),
        )
        val filled = seat(roomId)
        assertThat(filled.avatarPath).isEqualTo(avatar)
        assertThat(filled.copy(characterSnapshotJson = legacy.characterSnapshotJson, updatedAt = legacy.updatedAt)).isEqualTo(legacy)
        assertThat(storySnapshotJson.parseToJsonElement(filled.characterSnapshotJson).jsonObject["future"]).isEqualTo(JsonPrimitive(42))
        assertThat(dao.getRoom(roomId)).isEqualTo(beforeRoom)
        assertThat(dao.getParticipants(gmRoom).single { it.id == gm.id }).isEqualTo(gm)
        assertThat(seat(customRoom).snapshot()).isEqualTo(customSnapshot.copy(
            portraitManifest = StoryPortraitManifest(separate, mapOf("happy" to image, "nervous" to image)),
        ))
        assertThat(catalog.syncMissingRoomPortraitsFromLibrary()).isEqualTo(0)
        assertThat(seat(roomId)).isEqualTo(filled)
    }

    @Test fun `房间快照首帧读取历史空快照的继承立绘`() = runBlocking<Unit> {
        val card = blankCard()
        val room = linkedRoom(card.id)
        val image = catalog.importPortraitAsset(portraitPng())
        db.characterCardDao().save(card.withPortraitManifest(StoryPortraitManifest(image)))
        val service = StoryRoomSnapshotService(db, catalog = catalog)
        val snapshots = service.observeRoomSnapshot(room, StoryReader.Player)
        val first = snapshots.first()
        assertThat(first).isNotNull()
        service.awaitPortraitBackfillForTesting()
        val hydrated = withTimeout(5000) {
            snapshots.first { it?.participants?.single()?.resolvePortrait() == image }
        }
        assertThat(hydrated?.participants?.single()?.resolvePortrait()).isEqualTo(image)
        val ready = CompletableDeferred<Unit>()
        val cleared = async {
            withTimeout(5000) {
                snapshots.first { snapshot ->
                    val actor = snapshot?.participants?.single() ?: return@first false
                    if (actor.resolvePortrait() == image) ready.complete(Unit)
                    actor.resolvePortrait() == null
                }
            }
        }
        withTimeout(5000) { ready.await() }
        catalog.setCharacterDefaultPortrait(card.id, null)
        assertThat(cleared.await()?.participants?.single()?.resolvePortrait()).isNull()
    }

    @Test fun `回填失败和取消可重试且并发首读共享一次成功结果`() = runBlocking<Unit> {
        val card = blankCard()
        val first = linkedRoom(card.id)
        val second = linkedRoom(card.id)
        val image = catalog.importPortraitAsset(portraitPng())
        db.characterCardDao().save(card.withPortraitManifest(StoryPortraitManifest(image)))
        val attempts = AtomicInteger()
        val repo = StoryCatalogRepository(db, File(assets.root, "avatars"), clock = {
            val attempt = attempts.incrementAndGet()
            if (attempt == 2) throw CancellationException("fixture")
            attempt.toLong()
        })
        db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER fail_portrait_backfill
            BEFORE UPDATE OF character_snapshot_json ON session_participants
            BEGIN SELECT RAISE(ABORT, 'fixture'); END""")
        assertThat(runCatching { repo.ensureRoomPortraitsBackfilled() }.isFailure).isTrue()
        assertThat(seat(first).resolvePortrait()).isNull()
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_portrait_backfill")
        assertThat(runCatching { repo.ensureRoomPortraitsBackfilled() }.exceptionOrNull())
            .isInstanceOf(CancellationException::class.java)
        assertThat(seat(first).resolvePortrait()).isNull()

        withTimeout(5000) {
            List(8) { async(Dispatchers.Default) { repo.ensureRoomPortraitsBackfilled() } }.awaitAll()
        }
        assertThat(seat(first).resolvePortrait()).isEqualTo(image)
        assertThat(seat(second).resolvePortrait()).isEqualTo(image)
        repo.ensureRoomPortraitsBackfilled()
        assertThat(attempts.get()).isEqualTo(3)
        assertThat(repo.syncMissingRoomPortraitsFromLibrary()).isEqualTo(0)
    }

    @Test fun `历史席位快照缺少portraitManifest字段时仍能从资料库自动回填立绘`() = runBlocking<Unit> {
        val card = blankCard()
        val room = linkedRoom(card.id)
        val originalSeat = seat(room)
        // 移除快照中的 portraitManifest 键，模拟早期版本遗留的 portraitManifest == null 席位。
        val strippedJson = JsonObject(
            storySnapshotJson.parseToJsonElement(originalSeat.characterSnapshotJson).jsonObject - "portraitManifest",
        ).toString()
        dao.saveParticipant(originalSeat.copy(characterSnapshotJson = strippedJson))
        assertThat(seat(room).snapshot().portraitManifest).isNull()

        val image = catalog.importPortraitAsset(portraitPng())
        db.characterCardDao().save(card.withPortraitManifest(StoryPortraitManifest(image)))
        val updated = catalog.syncMissingRoomPortraitsFromLibrary()
        assertThat(updated).isEqualTo(1)
        assertThat(seat(room).resolvePortrait()).isEqualTo(image)
    }

    private suspend fun blankCard() = catalog.saveCharacter(CharacterCardEntity("card", "信使", createdAt = 1, updatedAt = 1))

    private suspend fun linkedRoom(cardId: String): String =
        room(cast = listOf(catalog.buildCharacterParticipantSnapshot(cardId))).sessionId

    private suspend fun seat(roomId: String): SessionParticipantEntity = dao.getParticipants(roomId).single()
}
