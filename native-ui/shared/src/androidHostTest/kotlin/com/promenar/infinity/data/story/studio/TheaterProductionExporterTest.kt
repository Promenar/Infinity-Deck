package com.promenar.infinity.data.story.studio

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.production.*
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TheaterProductionExporterTest : StoryTestRoom() {
    @Test fun `导出全部制作映射且重复导出不产生版本候选或文档副本`() = runBlocking<Unit> {
        val portrait = catalog.importPortraitAsset(portraitPng())
        val costume = catalog.importPortraitAsset(portraitPng(72, 72))
        val book = catalog.saveLorebook(Lorebook(listOf(
            LorebookEntry("public", "铁路", "列车每晚八点发车"),
            LorebookEntry("hidden", "谜底", "玩家不可见的世界书内容", visibleRoles = listOf("GM")),
        ), name = "车站设定"))
        val room = manager.createRoom(StoryRoomDraft("夜行列车", listOf(
            StoryParticipantDraft("乘客", description = "蓝衣乘客", portraitManifest = StoryPortraitManifest(default = portrait)),
            actor("退场"), StoryParticipantDraft.host(),
        ), lorebookIds = listOf(book.id), opening = "暮色笼罩站台",
            spoilerLocked = true,
            roomConfig = StoryRoomConfig(studio = StoryRoomStudioConfig(styleAnchor = "暖色胶片", defaultAspectRatio = "9:16")),
            scenario = StoryRoomScenario(premise = "夜间旅客寻找失物", hiddenTruth = "隐藏剧情谜底")))
        val participants = db.storyRoomDao().getParticipants(room.sessionId)
        val actor = participants.single { it.displayName == "乘客" }
        val retired = participants.single { it.displayName == "退场" }
        db.storyRoomDao().updateParticipantPortraitSnapshot(retired.id,
            storySnapshotJson.encodeToString(retired.snapshot().copy(retired = true)), 2)
        manager.setRoomPortraitOverride(room.sessionId, actor.id, asset = costume)

        val source = catalog.createSceneAsset(StorySceneAssetDraft("站台", atmosphere = "夜色"))
        catalog.importSceneImage(source.id, portraitPng(90, 90))
        catalog.importSceneImage(source.id, portraitPng(96, 96), "entrance", "入口")
        val sourceWithViews = catalog.importSceneImage(source.id, portraitPng(100, 100), "side", "侧面")
        val binding = catalog.bindSceneToRoom(room.sessionId, source.id)

        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(room.sessionId, "studio")
        val anchor = db.storyRoomDao().getRoom(room.sessionId)!!.activeHeadMessageId!!
        val dialogue = message(room.sessionId, "我要寻找失物", anchor)
        val gm = participants.single { it.kind == "GM" }
        message(room.sessionId, "主持人私密消息", dialogue.id, author = "GM", seat = gm.id, audience = listOf("GM"))
        message(room.sessionId, "非当前分支", anchor, makeHead = false)

        val files = TheaterTestWorkspace()
        files.seed("studio", "media/still.png", portraitPng(110, 110))
        files.seed("studio", "media/clip.mp4", theaterTestVideo)
        files.seed("studio", "media/poster.png", portraitPng(120, 120))
        val store = StoryRunStore(db, StoryAccessPolicy(db)) { 10L }
        val still = StoryStageMediaPayload("still", StoryStageMediaKind.IMAGE, StoryStageMediaStatus.COMPLETED,
            "站台远景", studioSessionId = "studio", mediaPath = "media/still.png", sceneBindingId = binding.id, participantIds = listOf(actor.id))
        val video = still.copy(id = "video", kind = StoryStageMediaKind.VIDEO, prompt = "列车驶入",
            mediaPath = "media/clip.mp4", posterPath = "media/poster.png", durationSeconds = 8)
        store.upsertStageMediaArtifact(room.sessionId, anchor, still)
        store.upsertStageMediaArtifact(room.sessionId, dialogue.id, video)
        store.upsertStageMediaArtifact(room.sessionId, dialogue.id, still.copy(id = "unselected", selected = false))
        store.upsertStageMediaArtifact(room.sessionId, dialogue.id, still.copy(id = "running", status = StoryStageMediaStatus.RUNNING))

        val repo = ProductionRepository(db, files, now = { 100L }, newId = { "project" })
        try {
            val exporter = TheaterProductionExporter(db, repo, files, files, clock = { 100L })
            val request = TheaterProductionExportRequest(room.sessionId, "studio")
            val exported = exporter.export(request)
            assertThat(exported.productionId).isEqualTo("project")
            assertThat(exported.characterAssetCount).isEqualTo(1)
            assertThat(exported.locationAssetCount).isEqualTo(1)
            assertThat(exported.styleAssetCount).isEqualTo(1)
            assertThat(exported.keyframeShotCount).isEqualTo(1)
            assertThat(exported.videoTakeCount).isEqualTo(1)
            assertThat(exported.documentCount).isEqualTo(2)

            val initial = repo.get("studio")!!
            val production = initial.production
            assertThat(production.aspectRatio).isEqualTo("9:16")
            assertThat(production.experimental).isFalse()
            val character = production.assets.single { it.kind == AssetKind.CHARACTER }
            val charPath = character.currentVersionPath()!!
            assertThat(charPath).startsWith("${exported.rootPath}/assets/char-")
            assertThat(files.read("studio", charPath)!!.contentEquals(File(costume.path).readBytes())).isTrue()
            assertThat(character.looks.single().sheetPath).isEqualTo(charPath)
            val location = production.assets.single { it.kind == AssetKind.LOCATION }
            assertThat(location.referenceViews.map { it.name }).containsExactly("入口", "侧面")
            assertThat(location.currentVersionPath()).startsWith("${exported.rootPath}/assets/loc-")
            assertThat(files.read("studio", location.currentVersionPath()!!)!!
                .contentEquals(File(sourceWithViews.manifest().primaryImagePath()!!).readBytes())).isTrue()
            assertThat(location.referenceViews.all { files.read("studio", it.path!!) != null }).isTrue()
            assertThat(production.assets.single { it.kind == AssetKind.STYLE }.description).isEqualTo("暖色胶片")

            val episode = production.seasons.single().episodes.single()
            assertThat(episode.id).isEqualTo("S1E01")
            val scene = episode.scenes.single()
            assertThat(scene.code).isEqualTo("SC01")
            val keyframe = scene.shots.single { it.takes.isEmpty() }
            assertThat(keyframe.preview).isEqualTo(PreviewKind.KEYFRAME)
            assertThat(keyframe.inputs.single().role).isEqualTo(InputRole.FIRST_FRAME)
            assertThat(keyframe.locationAssetId).isEqualTo(location.id)
            assertThat(keyframe.appearances.single().characterAssetId).isEqualTo(character.id)
            assertThat(keyframe.previewPath).startsWith("${exported.rootPath}/S1E01/keyframes/")
            val videoShot = scene.shots.single { it.takes.isNotEmpty() }
            assertThat(videoShot.durationSeconds).isEqualTo(8.0)
            assertThat(videoShot.inputs.single().role).isEqualTo(InputRole.REFERENCE)
            assertThat(videoShot.takes.single().path).startsWith("${exported.rootPath}/S1E01/takes/")
            assertThat(files.read("studio", videoShot.takes.single().path)!!.contentEquals(theaterTestVideo)).isTrue()

            val world = files.read("studio", production.bible.single().path)!!.decodeToString()
            assertThat(world).contains("夜间旅客寻找失物")
            assertThat(world).contains("列车每晚八点发车")
            assertThat(world).doesNotContain("玩家不可见")
            assertThat(world).doesNotContain("隐藏剧情谜底")
            val script = files.read("studio", episode.scriptPath!!)!!.decodeToString()
            assertThat(script).contains("暮色笼罩站台")
            assertThat(script).contains("我要寻找失物")
            assertThat(script).doesNotContain("主持人私密消息")
            assertThat(script).doesNotContain("非当前分支")

            assertThat(exporter.export(request)).isEqualTo(exported)
            val repeated = repo.get("studio")!!
            assertThat(repeated.revision).isEqualTo(initial.revision)
            assertThat(repeated.production).isEqualTo(production)

            // 用户锁定角色造型与视频候选后，重新导出仍更新未锁定的风格。
            val lockedCharacter = repo.apply("studio", repeated.revision, ProductionUserAction.Review(
                ReviewTarget.assetLook(character.id, "theater"), ReviewKind.APPROVE, null))
            val locked = repo.apply("studio", lockedCharacter.revision, ProductionUserAction.Review(
                ReviewTarget.take(episode.id, videoShot.code, videoShot.takes.single().id), ReviewKind.APPROVE, null))
            val lockedAsset = locked.production.assets.single { it.id == character.id }
            val lockedShot = locked.production.seasons.single().episodes.single().scenes.single().shots.single { it.code == videoShot.code }
            assertThat(lockedAsset.looks.single().locked).isTrue()
            assertThat(lockedShot.status).isEqualTo(ShotStatus.LOCKED)
            files.seed("studio", "media/new.mp4", theaterTestVideo + byteArrayOf(0))
            store.upsertStageMediaArtifact(room.sessionId, dialogue.id, video.copy(mediaPath = "media/new.mp4", prompt = "新视频"))
            catalog.updateStudioConfig(room.sessionId, StoryRoomStudioConfig(styleAnchor = "冷色胶片", defaultAspectRatio = "9:16"))
            val result = exporter.export(request)
            assertThat(result.characterAssetCount).isEqualTo(0)
            assertThat(result.videoTakeCount).isEqualTo(0)
            val after = repo.get("studio")!!.production
            assertThat(after.assets.single { it.id == character.id }).isEqualTo(lockedAsset)
            assertThat(after.seasons.single().episodes.single().scenes.single().shots.single { it.code == videoShot.code }).isEqualTo(lockedShot)
            assertThat(after.assets.single { it.kind == AssetKind.STYLE }.description).isEqualTo("冷色胶片")
        } finally {
            repo.shutdown()
        }
    }

    @Test fun `按显式选择导出并拒绝跨画室写入`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val actor = db.storyRoomDao().getParticipants(room.sessionId).first()
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(room.sessionId, "studio")
        val files = TheaterTestWorkspace()
        val repo = ProductionRepository(db, files)
        try {
            val exporter = TheaterProductionExporter(db, repo, files, files)
            val request = TheaterProductionExportRequest(room.sessionId, "studio", includeParticipantIds = setOf(actor.id),
                includeSceneBindingIds = emptySet(), includeStageMediaIds = emptySet(), includeLorebooks = false, includeScript = false)
            assertThat(runCatching { exporter.export(request.copy(studioSessionId = "other")) }.isFailure).isTrue()
            val result = exporter.export(request)
            assertThat(result.characterAssetCount).isEqualTo(1)
            assertThat(result.documentCount).isEqualTo(0)
            val production = repo.get("studio")!!.production
            assertThat(production.assets.single().name).isEqualTo(actor.displayName)
            assertThat(production.seasons).isEmpty()
        } finally {
            repo.shutdown()
        }
    }
}
