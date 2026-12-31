package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.DatabaseBackupPayload
import com.promenar.infinity.data.backup.PortraitBackupFiles
import com.promenar.infinity.data.backup.StoryBackupPolicy
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.resolveStoryRoomBackdrop
import com.promenar.infinity.data.sync.realtime.domain.sanitizeCatalogPaths
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StorySceneCatalogTest : StoryTestRoom() {
    @Test fun `场景库编辑多视图并在解除来源后保留房间图片`() = runBlocking<Unit> {
        val source = catalog.createSceneAsset(StorySceneAssetDraft(" 车站 ", tags = listOf("夜", "夜")))
        val first = catalog.importSceneImage(source.id, png)
        val second = catalog.importSceneImage(source.id, portraitPng(80, 80), "entrance", "入口")
        assertThat(catalog.listScenes().single().name).isEqualTo("车站")
        assertThat(catalog.observeScenes().first().single().manifest()).isEqualTo(second.manifest())
        assertThat(second.manifest().views.single().label).isEqualTo("入口")
        val room = this@StorySceneCatalogTest.room()
        val binding = catalog.bindSceneToRoom(room.sessionId, source.id)
        assertThat(catalog.countBoundRooms(source.id)).isEqualTo(1)
        assertThat(catalog.countBoundRoomsBySceneIds(listOf(source.id, "missing", source.id)))
            .containsExactly(source.id, 1, "missing", 0)
        assertThat(catalog.countBoundRoomsBySceneIds(emptyList())).isEmpty()
        assertThat(catalog.bindSceneToRoom(room.sessionId, source.id).id).isEqualTo(binding.id)
        val replaced = catalog.importSceneImage(source.id, portraitPng(96, 96), "entrance", "正门")
        assertThat(replaced.manifest().views.single().label).isEqualTo("正门")
        catalog.deleteSceneView(source.id, "entrance")
        catalog.deleteSceneAsset(source.id)
        val retained = db.storySceneAssetDao().getRoomScene(binding.id)!!
        assertThat(retained.sourceSceneId).isNull()
        assertThat(retained.manifest()).isEqualTo(second.manifest())
        assertThat(File(first.manifest().primaryImagePath()!!).isFile).isTrue()
        catalog.sweepOrphanStoryMedia()
        assertThat(retained.manifest().allPaths().all { File(it).isFile }).isTrue()
    }

    @Test fun `房间活动场景切换跨房校验删除回退与回写资料库`() = runBlocking<Unit> {
        val a = catalog.createSceneAsset(StorySceneAssetDraft("餐车"))
        val b = catalog.createSceneAsset(StorySceneAssetDraft("站台"))
        val room = this@StorySceneCatalogTest.room()
        val other = this@StorySceneCatalogTest.room("另一间")
        catalog.initializeRoomScenes(room.sessionId, StoryRoomDraft("房间", listOf(actor("甲")),
            sceneAssetIds = listOf(a.id, b.id), activeSceneAssetId = b.id))
        val bindings = catalog.listRoomScenes(room.sessionId)
        val first = bindings[0]
        val second = bindings[1]
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.activeSceneBindingId).isEqualTo(second.id)
        assertThat(runCatching { catalog.setActiveRoomScene(other.sessionId, first.id) }.isFailure).isTrue()
        catalog.updateRoomScene(room.sessionId, second.id, StoryRoomScenePatch(name = "雪中站台", writeBackToLibrary = true))
        assertThat(catalog.getScene(b.id)?.name).isEqualTo("雪中站台")
        catalog.unbindSceneFromRoom(room.sessionId, second.id)
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.activeSceneBindingId).isEqualTo(first.id)
        catalog.unbindSceneFromRoom(room.sessionId, first.id)
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.activeSceneBindingId).isNull()
    }

    @Test fun `画室只接受普通会话并随普通会话删除解除绑定`() = runBlocking<Unit> {
        val room = this@StorySceneCatalogTest.room()
        val other = this@StorySceneCatalogTest.room("另一个剧场")
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", createdAt = 1, updatedAt = 1))
        assertThat(runCatching { catalog.bindStudioSession(room.sessionId, "missing") }.isFailure).isTrue()
        assertThat(runCatching { catalog.bindStudioSession(room.sessionId, other.sessionId) }.isFailure).isTrue()
        catalog.bindStudioSession(room.sessionId, "studio")
        catalog.bindStudioSession(other.sessionId, "studio")
        assertThat(catalog.observeBoundStudioSessionIds().first()).containsExactly("studio")
        catalog.updateStudioConfig(room.sessionId, StoryRoomStudioConfig(StoryStudioTriggerMode.HOST_SUGGEST,
            " " + "风".repeat(600), "invalid", 100))
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player).first()!!
        assertThat(snapshot.studioSessionTitle).isEqualTo("画室")
        assertThat(snapshot.studioAgentId).isEqualTo("agent")
        assertThat(snapshot.studioConfig.styleAnchor).hasLength(500)
        assertThat(snapshot.studioConfig.defaultAspectRatio).isEqualTo("16:9")
        assertThat(snapshot.studioConfig.defaultVideoDurationSeconds).isEqualTo(15)
        db.sessionDeletionDao().deleteSession("studio")
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.studioSessionId).isNull()
        assertThat(db.storyRoomDao().getRoom(other.sessionId)?.studioSessionId).isNull()
        db.sessionDao().insert(SessionEntity("second-studio", "agent", "画室二", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(room.sessionId, "second-studio")
        db.sessionDao().deleteById("second-studio")
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.studioSessionId).isNull()
    }

    @Test fun `舞台媒体与建议可编解码更新选择关闭及删除`() = runBlocking<Unit> {
        val room = this@StorySceneCatalogTest.room()
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(room.sessionId, "studio")
        val anchor = db.storyRoomDao().getRoom(room.sessionId)!!.activeHeadMessageId!!
        val store = StoryRunStore(db, StoryAccessPolicy(db)) { 100L }
        val first = StoryStageMediaPayload("media1", StoryStageMediaKind.IMAGE, StoryStageMediaStatus.QUEUED, "夜景", studioSessionId = "studio")
        val second = first.copy(id = "media2", kind = StoryStageMediaKind.VIDEO, durationSeconds = 5, selected = false)
        assertThat(StoryStageMediaCodec.decode(StoryStageMediaCodec.encode(second))).isEqualTo(second)
        assertThat(StoryStageMediaCodec.decode("broken")).isNull()
        store.upsertStageMediaArtifact(room.sessionId, anchor, first)
        store.upsertStageMediaArtifact(room.sessionId, anchor, second)
        store.upsertStageMediaArtifact(room.sessionId, anchor, first.copy(status = StoryStageMediaStatus.COMPLETED, mediaPath = "stage/image.png"))
        store.selectStageMediaCandidate(room.sessionId, second.id)
        val suggestion = StoryMediaSuggestionPayload("suggestion", StoryStageMediaKind.IMAGE, "插画", "车站")
        assertThat(StoryMediaSuggestionCodec.decode(StoryMediaSuggestionCodec.encode(suggestion))).isEqualTo(suggestion)
        store.upsertMediaSuggestionArtifact(room.sessionId, anchor, suggestion)
        store.dismissMediaSuggestionArtifact(room.sessionId, suggestion.id)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player).first()!!
        assertThat(snapshot.stageMediaByAnchor.getValue(anchor).filter { it.selected }.map { it.id }).containsExactly(second.id)
        assertThat(snapshot.allStageMedia.single { it.id == first.id }.status).isEqualTo(StoryStageMediaStatus.COMPLETED)
        assertThat(snapshot.mediaSuggestionsByAnchor.getValue(anchor).dismissed).isTrue()
        assertThat(store.deleteStageMediaArtifact(room.sessionId, first.id)).isEqualTo(1)
        assertThat(store.deleteStageMediaArtifact(room.sessionId, first.id)).isEqualTo(0)
    }

    @Test fun `大厅封面活动场景优先且相同图片去重`() = runBlocking<Unit> {
        val a = catalog.createSceneAsset(StorySceneAssetDraft("甲场景"))
        val b = catalog.createSceneAsset(StorySceneAssetDraft("乙场景"))
        val first = catalog.importSceneImage(a.id, png)
        val second = catalog.importSceneImage(b.id, portraitPng(80, 80))
        val room = this@StorySceneCatalogTest.room()
        val one = catalog.bindSceneToRoom(room.sessionId, a.id)
        val two = catalog.bindSceneToRoom(room.sessionId, b.id)
        catalog.setActiveRoomScene(room.sessionId, two.id)
        val scope = StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        val items = resolveStoryRoomBackdrop(scope, listOf(one, two, one.copy(id = "duplicate")))
        assertThat(items.first().label).isEqualTo("乙场景")
        assertThat(items.first().path).isEqualTo(File(second.manifest().primaryImagePath()!!).canonicalPath)
        assertThat(items.first().isPortrait).isFalse()
        assertThat(items.map { it.path }).containsExactly(File(second.manifest().primaryImagePath()!!).canonicalPath,
            File(first.manifest().primaryImagePath()!!).canonicalPath).inOrder()
    }

    @Test fun `备份校验活动绑定归属及场景多视图文件匿名恢复`() {
        val root = assets.newFolder("source").toPath()
        val restored = assets.newFolder("restored").toPath()
        val image = Files.write(root.resolve("${UUID.randomUUID()}.png"), png)
        val manifest = StorySceneManifest(StoryPortraitAsset(image.toString()),
            listOf(StorySceneViewSlot("other", "侧面", StoryPortraitAsset(image.toString()))))
        fun row(vararg values: Pair<String, String>) = JsonObject(values.associate { it.first to JsonPrimitive(it.second) })
        val payload = DatabaseBackupPayload(22, mapOf(
            "sessions" to listOf(row("id" to "room", "session_mode" to "theater"), row("id" to "studio", "session_mode" to "single")),
            "story_rooms" to listOf(row("session_id" to "room", "studio_session_id" to "studio", "active_scene_binding_id" to "binding")),
            "story_scene_assets" to listOf(row("id" to "scene", "manifest_json" to encodeStorySceneManifest(manifest))),
            "session_scene_assets" to listOf(row("id" to "binding", "session_id" to "room", "source_scene_id" to "scene",
                "manifest_json" to encodeStorySceneManifest(manifest))),
        ))
        StoryBackupPolicy.validate(payload)
        val old = StoryBackupPolicy.upgradeStudio(payload.copy(tables = mapOf(
            "sessions" to listOf(row("id" to "room", "session_mode" to "theater")),
            "story_rooms" to listOf(row("session_id" to "room")),
        )))
        assertThat(old.tables.getValue("story_scene_assets")).isEmpty()
        assertThat(old.tables.getValue("story_rooms").single()["studio_session_id"]).isEqualTo(JsonNull)
        StoryBackupPolicy.validate(old)
        val bad = payload.copy(tables = payload.tables + ("story_rooms" to listOf(row("session_id" to "room", "active_scene_binding_id" to "missing"))))
        assertThat(runCatching { StoryBackupPolicy.validate(bad) }.isFailure).isTrue()
        val invalidStudio = payload.copy(tables = payload.tables + ("story_rooms" to listOf(
            row("session_id" to "room", "studio_session_id" to "room"),
        )))
        assertThat(runCatching { StoryBackupPolicy.validate(invalidStudio) }.isFailure).isTrue()
        assertThat(PortraitBackupFiles.referencedFiles(payload, root)).containsExactly(image.toRealPath())
        val capture = PortraitBackupFiles.snapshot(payload, root, 10000, 10) { path, _, _ ->
            Files.readAllBytes(path).let { bytes -> bytes to MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } }
        }
        assertThat(capture.files).hasSize(1)
        assertThat(capture.payload.tables.toString()).doesNotContain(root.toString())
        val plan = PortraitBackupFiles.planRestore(capture.payload, capture.files.mapValues { BackupBlob.Bytes(it.value) }, restored, true)
        val global = plan.payload.tables.getValue("story_scene_assets").single().getValue("manifest_json").jsonPrimitive.content
        val binding = plan.payload.tables.getValue("session_scene_assets").single().getValue("manifest_json").jsonPrimitive.content
        assertThat(decodeStorySceneManifest(global)).isEqualTo(decodeStorySceneManifest(binding))
        assertThat(decodeStorySceneManifest(global).allPaths().single()).startsWith(restored.toFile().canonicalPath)
        assertThat(plan.files).hasSize(1)
    }

    @Test fun `场景同步清洗本机路径并保留便携多视图`() {
        val manifest = StorySceneManifest(
            default = StoryPortraitAsset("/local/scene.png"),
            views = listOf(
                StorySceneViewSlot("bad", "本地", StoryPortraitAsset("/local/view.png")),
                StorySceneViewSlot("ok", "入口", StoryPortraitAsset("scenes/view.png", posterPath = "/local/poster.png")),
            ),
        )
        val sanitized = sanitizeCatalogPaths(buildJsonObject { put("manifestJson", encodeStorySceneManifest(manifest)) })
        val decoded = decodeStorySceneManifest(sanitized.getValue("manifestJson").jsonPrimitive.content)
        assertThat(decoded.default).isNull()
        assertThat(decoded.views.map { it.id }).containsExactly("ok")
        assertThat(decoded.views.single().asset.posterPath).isNull()
        assertThat(decoded.primaryImagePath()).isEqualTo("scenes/view.png")
        assertThat(storySnapshotJson.decodeFromString<StoryRoomConfig>("{}").studio).isEqualTo(StoryRoomStudioConfig())
    }

    private val png: ByteArray get() = portraitPng()
}
