package com.promenar.infinity.data.story.catalog

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.interop.ExportableCharacterCard
import com.promenar.infinity.data.story.interop.SillyTavernPngCodec
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryPortraitCatalogTest : StoryTestRoom() {
    @Test fun `酒馆卡自动绑定立绘 头像与七组表情可独立编辑`() = runBlocking<Unit> {
        val json = Json.parseToJsonElement("""{"from_other_app":{"tag":"保留"}}""").jsonObject
        val png = SillyTavernPngCodec.writeCardToPng(portraitPng(),
            ExportableCharacterCard("信使", rawExtensionsJson = json))
        val card = catalog.importCharacterCard(png).character
        val default = card.portraitManifest().default!!
        assertThat(default.path).isNotEqualTo(card.avatarPath)
        assertThat(runCatching { SillyTavernPngCodec.readCardFromPng(File(default.path).readBytes()) }.isFailure).isTrue()
        val avatar = catalog.updateCharacterAvatar(card.id, portraitPng(48, 48, transparent = true))
        assertThat(avatar.avatarPath).isNotEqualTo(card.avatarPath)
        assertThat(avatar.portraitManifest().default).isEqualTo(default)
        val first = catalog.importPortraitAsset(portraitGif())
        val second = catalog.importPortraitAsset(portraitPng())
        StoryMood.entries.forEach { mood ->
            catalog.setCharacterExpressionPortrait(card.id, mood, first)
        }
        val result = catalog.setCharacterExpressionPortrait(card.id, StoryMood.HAPPY, second)
        assertThat(result.portraitManifest().configuredExpressionMoods()).containsExactlyElementsIn(
            StoryMood.entries.filter { it != StoryMood.NEUTRAL }.map { it.key },
        )
        assertThat(result.portraitManifest().resolveForMood("happy")).isEqualTo(second)
        assertThat(result.portraitManifest().resolveForMood("invalid")).isEqualTo(first)
        assertThat(Json.parseToJsonElement(result.rawExtensionsJson).jsonObject["from_other_app"]).isEqualTo(json["from_other_app"])
        StoryMood.entries.forEach { catalog.setCharacterExpressionPortrait(card.id, it, null) }
        assertThat(File(first.path).exists()).isFalse()
        assertThat(File(second.path).exists()).isFalse()
        val cleared = catalog.setCharacterDefaultPortrait(card.id, null)
        assertThat(File(default.path).exists()).isFalse()
        assertThat(cleared.avatarPath).isEqualTo(avatar.avatarPath)
        assertThat(File(cleared.avatarPath!!).isFile).isTrue()
    }

    @Test fun `酒馆卡事务失败时头像和立绘都回滚`() = runBlocking<Unit> {
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_card_import BEFORE INSERT ON character_cards BEGIN SELECT RAISE(ABORT, 'fixture'); END",
        )
        val png = SillyTavernPngCodec.writeCardToPng(portraitPng(), ExportableCharacterCard("信使"))
        assertThat(runCatching { catalog.importCharacterCard(png) }.isFailure).isTrue()
        assertThat(catalog.searchCharacters()).isEmpty()
        assertThat(File(assets.root, "avatars").list()).isEmpty()
        assertThat(File(assets.root, StoryPortraitStore.DIRECTORY).list()).isEmpty()
    }

    @Test fun `损坏清单不可覆盖有效文件 席位跳过库内历史越界引用`() = runBlocking<Unit> {
        val card = catalog.saveCharacter(CharacterCardEntity("card", "信使", createdAt = 1, updatedAt = 1))
        val image = catalog.importPortraitAsset(portraitGif())
        val stored = catalog.updateCharacterPortraitManifest(card.id, StoryPortraitManifest(image, mapOf("happy" to image)))
        val malformed = stored.copy(rawExtensionsJson = stored.rawExtensionsJson.replace("ANIMATED_IMAGE", "UNKNOWN_KIND"))
        assertThat(runCatching { catalog.saveCharacter(malformed) }.isFailure).isTrue()
        assertThat(catalog.getCharacter(card.id)?.portraitManifest()).isEqualTo(stored.portraitManifest())
        assertThat(File(image.path).isFile).isTrue()

        // 模拟升级前数据库已存入的同名第三方扩展。
        val outside = assets.newFile("foreign.png").apply { writeBytes(portraitPng()) }
        db.characterCardDao().save(stored.withPortraitManifest(StoryPortraitManifest(image,
            mapOf("happy" to StoryPortraitAsset(outside.absolutePath)))))
        val room = room(cast = listOf(catalog.buildCharacterParticipantSnapshot(card.id)))
        val seat = manager.getCast(room.sessionId).single()
        assertThat(seat.effectivePortraitManifest()).isEqualTo(StoryPortraitManifest(image))
        assertThat(seat.resolvePortrait("happy")).isEqualTo(image)
    }

    @Test fun `席位继承与换装写回按全库引用回收`() = runBlocking<Unit> {
        val card = catalog.saveCharacter(CharacterCardEntity("card", "信使", createdAt = 1, updatedAt = 1))
        val original = catalog.importPortraitAsset(portraitPng())
        val expression = catalog.importPortraitAsset(portraitGif())
        val override = catalog.importPortraitAsset(portraitPng(96, 96))
        catalog.updateCharacterPortraitManifest(card.id, StoryPortraitManifest(original, mapOf("happy" to expression)))
        val draft = catalog.buildCharacterParticipantSnapshot(card.id)
        val first = room("一", listOf(draft))
        val second = room("二")
        val seat1 = manager.getCast(first.sessionId).single()
        val seat2 = manager.addParticipant(second.sessionId, draft.copy(portraitManifest = null))
        assertThat(seat2.resolvePortrait()).isEqualTo(original)

        val patch = StoryParticipantPatch(roomPortraitOverride = override, roomPortraitOverrideLabel = "雨衣",
            updateRoomPortraitOverride = true)
        val changed = manager.updateParticipant(first.sessionId, seat1.id, patch)
        assertThat(changed.resolvePortrait()).isEqualTo(override)
        assertThat(changed.resolvePortrait("happy")).isEqualTo(expression)
        assertThat(changed.roomPortraitOverrideLabel()).isEqualTo("雨衣")
        assertThat(catalog.getCharacter(card.id)?.portraitManifest()?.default).isEqualTo(original)
        val clear = patch.copy(roomPortraitOverride = null, roomPortraitOverrideLabel = null)
        manager.updateParticipantInRoom(second.sessionId, seat2.id, patch)
        assertThat(manager.updateParticipantInRoom(first.sessionId, seat1.id, clear).resolvePortrait()).isEqualTo(original)
        assertThat(File(override.path).isFile).isTrue()

        val written = manager.updateParticipantInRoom(first.sessionId, seat1.id, patch, writeBackToLibrary = true)
        assertThat(written.roomPortraitOverride()).isNull()
        assertThat(written.roomPortraitOverrideLabel()).isNull()
        assertThat(written.effectivePortraitManifest().default).isEqualTo(override)
        assertThat(catalog.getCharacter(card.id)?.portraitManifest()).isEqualTo(
            StoryPortraitManifest(override, mapOf("happy" to expression)),
        )
        catalog.deleteCharacterCard(card.id)
        catalog.discardUnreferencedPortrait(expression)
        assertThat(File(expression.path).isFile).isTrue()
        assertThat(File(original.path).isFile).isTrue()
        manager.deleteRoom(second.sessionId)
        assertThat(File(original.path).exists()).isFalse()
        assertThat(File(override.path).isFile).isTrue()
        manager.deleteRoom(first.sessionId)
        assertThat(File(expression.path).exists()).isFalse()
        assertThat(File(override.path).exists()).isFalse()
    }

    @Test fun `全局展示模式实时更新并回退 房间覆盖随人设切换保留`() = runBlocking<Unit> {
        val room = room()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("portrait-mode-fixture", Context.MODE_PRIVATE)
        val defaults = StoryDefaultModelStore(prefs)
        val snapshots = StoryRoomSnapshotService(db, defaultModels = defaults.state)
            .observeRoomSnapshot(room.sessionId, StoryReader.Player)
        assertThat(snapshots.first()?.effectivePortraitDisplayMode).isEqualTo(StoryPortraitDisplayMode.AMBIENT)
        val ready = kotlinx.coroutines.CompletableDeferred<Unit>()
        val observed = async {
            withTimeout(5000) {
                snapshots.first {
                    ready.complete(Unit)
                    it?.effectivePortraitDisplayMode == StoryPortraitDisplayMode.INLINE_CARD
                }
            }
        }
        withTimeout(5000) { ready.await() }
        defaults.setPortraitDisplayMode(StoryPortraitDisplayMode.INLINE_CARD)
        assertThat(observed.await()?.effectivePortraitDisplayMode).isEqualTo(StoryPortraitDisplayMode.INLINE_CARD)
        assertThat(prefs.getString("theater_default_portrait_mode", null)).isEqualTo("inline_card")
        assertThat(catalog.updateRoomPortraitMode(room.sessionId, StoryPortraitDisplayMode.OFF).portraitDisplayModeOverride())
            .isEqualTo(StoryPortraitDisplayMode.OFF)
        assertThat(manager.switchRoomPlayerPersona(room.sessionId, null).portraitDisplayModeOverride())
            .isEqualTo(StoryPortraitDisplayMode.OFF)
        assertThat(snapshots.first()?.effectivePortraitDisplayMode).isEqualTo(StoryPortraitDisplayMode.OFF)
        catalog.updateRoomPortraitMode(room.sessionId, null)
        assertThat(snapshots.first()?.effectivePortraitDisplayMode).isEqualTo(StoryPortraitDisplayMode.INLINE_CARD)
    }
    @Test fun cardBackdropRoundTripsThroughDefaultsAndRoomSnapshots() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("card-backdrop-fixture", Context.MODE_PRIVATE)
        val mode = StoryPortraitDisplayMode.valueOf("CARD_BACKDROP")
        StoryDefaultModelStore(prefs).setPortraitDisplayMode(mode)
        val restored = StoryDefaultModelStore(prefs)
        assertThat(restored.state.value.portraitDisplayMode).isEqualTo(mode)
        assertThat(prefs.getString("theater_default_portrait_mode", null)).isEqualTo("card_backdrop")
        assertThat(StoryPortraitDisplayMode.fromKey("未知模式")).isEqualTo(StoryPortraitDisplayMode.AMBIENT)

        val room = room()
        catalog.updateRoomPortraitMode(room.sessionId, mode)
        val persisted = db.storyRoomDao().getRoom(room.sessionId)!!
        val snapshotJson = persisted.playerSnapshotJson
        assertThat(snapshotJson).contains("card_backdrop")
        assertThat(persisted.copy(playerSnapshotJson = snapshotJson).portraitDisplayModeOverride()).isEqualTo(mode)
        val snapshots = StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player)
        assertThat(snapshots.first()?.effectivePortraitDisplayMode).isEqualTo(mode)
        catalog.updateRoomPortraitMode(room.sessionId, null)
        assertThat(snapshots.first()?.effectivePortraitDisplayMode).isEqualTo(StoryPortraitDisplayMode.AMBIENT)
    }

}
