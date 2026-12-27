package com.promenar.infinity.data.story.studio

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.media.MediaTypeSniffer
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.production.ProductionWorkspaceFiles
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.domain.media.*
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TheaterStudioMediaSupportTest : StoryTestRoom() {
    @Test fun `参考图依次回退并对相同字节仅保存一次且不泄露本地路径`() = runBlocking<Unit> {
        val png = portraitPng()
        val local = assets.newFile("portrait.png").apply { writeBytes(png) }
        val missing = local.resolveSibling("missing.png")
        val fallback = assets.newFile("fallback.png").apply { writeBytes(portraitPng(80, 80)) }
        val manifest = StoryPortraitManifest(default = StoryPortraitAsset(fallback.path))
        val override = StoryPortraitManifest(expressions = mapOf(
            "happy" to StoryPortraitAsset(missing.path),
            "neutral" to StoryPortraitAsset("missing.mp4", StoryPortraitMediaKind.LOOP_VIDEO, posterPath = local.path),
        ))
        val participant = SessionParticipantEntity(
            "p1", "room", "CHARACTER", displayName = "甲", avatarPath = fallback.path,
            characterSnapshotJson = storySnapshotJson.encodeToString(StoryActorSnapshot(
                portraitManifest = manifest, roomPortraitOverrideManifest = override)),
            sortIndex = 0, createdAt = 1, updatedAt = 1,
        )
        val scene = SessionSceneAssetEntity("s1", "room", name = "车站",
            manifestJson = encodeStorySceneManifest(StorySceneManifest(default = StoryPortraitAsset(local.path))),
            createdAt = 1, updatedAt = 1)
        val workspace = TheaterTestWorkspace()
        workspace.seed("studio", "media/first.png", png)
        workspace.seed("other", "media/other.png", png)
        workspace.seed("studio", "media/video.mp4", theaterTestVideo)
        val result = TheaterReferenceBridge(workspace, workspace).prepare(
            "studio", listOf(participant, participant.copy(id = "p2", displayName = "乙")), mapOf("p1" to "happy"),
            listOf(scene, scene.copy(id = "missing", name = "缺图", manifestJson = "{}")),
            firstFrameWorkspacePath = "/media/first.png",
            extraWorkspacePaths = listOf("media/other.png", "media/video.mp4", local.absolutePath),
        )
        assertThat(workspace.saves.get()).isEqualTo(1)
        assertThat(result.items.map { it.role }).containsExactly("character", "character", "scene", "first_frame").inOrder()
        assertThat(result.items.take(3).map { it.workspacePath }.distinct()).hasSize(1)
        assertThat(result.items.last().workspacePath).isEqualTo("media/first.png")
        assertThat(result.warnings).isNotEmpty()
        assertThat(result.toString()).doesNotContain(assets.root.absolutePath)
        assertThat(result.items.all { it.mimeType == "image/png" }).isTrue()
        val invalidFirst = TheaterReferenceBridge(workspace, workspace).prepare(
            "studio", emptyList(), emptyMap(), emptyList(), "media/other.png",
        )
        assertThat(invalidFirst.items).isEmpty()
        assertThat(invalidFirst.warnings).hasSize(1)
    }

    @Test fun `席位立绘和头像回退保持各自身份`() = runBlocking<Unit> {
        val portrait = assets.newFile("seat.png").apply { writeBytes(portraitPng(70, 70)) }
        val avatar = assets.newFile("avatar.png").apply { writeBytes(portraitPng(80, 80)) }
        val participant = SessionParticipantEntity("p", "room", "CHARACTER", displayName = "甲", avatarPath = avatar.path,
            characterSnapshotJson = storySnapshotJson.encodeToString(StoryActorSnapshot(
                portraitManifest = StoryPortraitManifest(default = StoryPortraitAsset(portrait.path)))),
            sortIndex = 0, createdAt = 1, updatedAt = 1)
        val workspace = TheaterTestWorkspace()
        val references = TheaterReferenceBridge(workspace, workspace).prepare(
            "studio", listOf(participant, participant.copy(id = "other", displayName = "乙", characterSnapshotJson = "{}")),
            emptyMap(), emptyList(),
        )
        assertThat(workspace.read("studio", references.items[0].workspacePath)!!.contentEquals(portrait.readBytes())).isTrue()
        assertThat(workspace.read("studio", references.items[1].workspacePath)!!.contentEquals(avatar.readBytes())).isTrue()
    }

    @Test fun `任务文本包含画幅时长剧情风格和所有参考用途`() {
        val request = TheaterMediaDispatchRequest("r", "m", StoryStageMediaKind.VIDEO, "列车驶入", "9:16", 7,
            turnExcerpt = "角色等待列车")
        val refs = listOf(
            TheaterPreparedReference("甲", "character", "media/actor.png", "image/png"),
            TheaterPreparedReference("车站", "scene", "media/scene.png", "image/png"),
            TheaterPreparedReference("首帧", "first_frame", "media/frame.png", "image/png"),
            TheaterPreparedReference("光影", "reference", "media/light.png", "image/png"),
        )
        val task = buildStudioMediaTaskPrompt(request, "胶片写实", refs)
        listOf("视频", "9:16", "7 秒", "列车驶入", "角色等待列车", "胶片写实", "generate_video",
            "comfy_run_workflow", "yield_after_seconds 设为 0", "角色形象", "首帧").forEach {
            assertThat(task).contains(it)
        }
        refs.forEach { assertThat(task).contains(it.workspacePath) }
        assertThat(buildStudioMediaTaskPrompt(request.copy(kind = StoryStageMediaKind.IMAGE), "", emptyList()))
            .contains("generate_image")
    }

    @Test fun `媒体提取优先最新有效引用且兼容 Comfy 蛇形字段`() {
        val image = MediaRef("media/old.png", "image/png", MediaKind.IMAGE, 100)
        val video = MediaRef("media/video.mp4", "video/mp4", MediaKind.VIDEO, 100)
        val bad = image.copy(path = "/Users/local/private.png")
        val older = Message("old", MessageRole.ASSISTANT, "",
            executionSteps = listOf(ExecutionStep("old", "tool_result", media = listOf(image, video))))
        val newest = Message("new", MessageRole.ASSISTANT, "", executionSteps = listOf(
            ExecutionStep("comfy", "tool_result", toolName = "comfy_run_workflow", content =
                """{"media":[{"path":"media/new.png","kind":"IMAGE","mime_type":"image/png","size_bytes":42},{"path":"../bad.png","kind":"IMAGE","mime_type":"image/png","size_bytes":42}]}"""),
            ExecutionStep("bad", "tool_result", media = listOf(bad, video.copy(sizeBytes = 0))),
        ))
        val ignored = newest.copy(id = "user", role = MessageRole.USER,
            executionSteps = listOf(ExecutionStep("user", "tool_result", media = listOf(image.copy(path = "media/user.png")))))
        assertThat(extractProducedStageMedia(listOf(older, newest, ignored), StoryStageMediaKind.IMAGE)?.path)
            .isEqualTo("media/new.png")
        assertThat(extractProducedStageMedia(listOf(older, newest, ignored), StoryStageMediaKind.VIDEO)).isEqualTo(video)
        assertThat(extractProducedStageMedia(listOf(ignored), StoryStageMediaKind.IMAGE)).isNull()
    }

    @Test fun `完成插画可新建场景或追加视角且按需设置活动场景`() = runBlocking<Unit> {
        val room = room()
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(room.sessionId, "studio")
        val workspace = TheaterTestWorkspace()
        workspace.seed("studio", "media/stage.png", portraitPng())
        val store = StoryRunStore(db, StoryAccessPolicy(db)) { 100L }
        val payload = StoryStageMediaPayload("stage", StoryStageMediaKind.IMAGE, StoryStageMediaStatus.COMPLETED,
            "车站", studioSessionId = "studio", mediaPath = "media/stage.png")
        store.upsertStageMediaArtifact(room.sessionId, db.storyRoomDao().getRoom(room.sessionId)!!.activeHeadMessageId!!, payload)
        val scene = promoteStageMediaToScene(db, catalog, workspace, room.sessionId, payload.id, "车站", setAsActive = false)
        assertThat(scene.manifest().primaryImagePath()).isNotNull()
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.activeSceneBindingId).isNull()
        val appended = promoteStageMediaToScene(db, catalog, workspace, room.sessionId, payload.id,
            "车站", targetSceneId = scene.sourceSceneId, viewLabel = "侧面")
        assertThat(appended.id).isEqualTo(scene.id)
        assertThat(appended.manifest().default).isEqualTo(scene.manifest().default)
        assertThat(appended.manifest().views.single().label).isEqualTo("侧面")
        assertThat(catalog.getScene(scene.sourceSceneId!!)!!.manifest().views).hasSize(1)
        assertThat(db.storyRoomDao().getRoom(room.sessionId)?.activeSceneBindingId).isEqualTo(scene.id)
    }
}

/** 复用同一个内存工作区模拟媒体保存、会话隔离及制作文件条件写入。 */
internal class TheaterTestWorkspace : WorkspaceMediaStore, WorkspaceMediaResolver, ProductionWorkspaceFiles {
    private val bytes = ConcurrentHashMap<Pair<String, String>, ByteArray>()
    val saves = AtomicInteger()
    val linuxSessions = ConcurrentHashMap.newKeySet<String>()
    private fun normalizedPath(sessionId: String, path: String): String =
        if (sessionId in linuxSessions) {
            com.promenar.infinity.data.workspace.LinuxSessionPaths.normalize(path, "/home/session").removePrefix("/")
        } else path.removePrefix("/")

    fun seed(sessionId: String, path: String, content: ByteArray) {
        bytes[sessionId to normalizedPath(sessionId, path)] = content
    }
    override suspend fun productionPath(sessionId: String, path: String) = path
    override suspend fun resolve(sessionId: String, path: String): MediaResolution {
        val normalized = normalizedPath(sessionId, path)
        val content = bytes[sessionId to normalized]
            ?: return MediaResolution.Unavailable(path, MediaUnavailableReason.NOT_FOUND)
        val type = MediaTypeSniffer.sniff(content, normalized)
        return MediaResolution.Available(MediaRef(normalized, type.mimeType, type.kind, content.size.toLong(),
            theaterSha256(content)), MediaSource.ContentUri("$sessionId/$normalized"))
    }
    override suspend fun open(resolution: MediaResolution.Available): InputStream {
        val key = (resolution.source as MediaSource.ContentUri).uri
        return bytes.getValue(key.substringBefore('/') to key.substringAfter('/')).inputStream()
    }
    override suspend fun save(sessionId: String, payload: MediaPayload, origin: MediaOrigin,
        mimeTypeHint: String?, suggestedName: String?, targetPath: String?): MediaRef {
        val content = (payload as MediaPayload.Bytes).bytes
        val path = targetPath ?: "media/saved-${saves.get()}.png"
        saves.incrementAndGet()
        seed(sessionId, path, content)
        return (resolve(sessionId, path) as MediaResolution.Available).ref
    }
    override suspend fun read(sessionId: String, path: String): ByteArray? = bytes[sessionId to normalizedPath(sessionId, path)]
    override suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?) {
        synchronized(this.bytes) {
            val key = sessionId to normalizedPath(sessionId, path)
            check(this.bytes[key]?.let(::theaterSha256) == expectedSha256)
            this.bytes[key] = bytes
        }
    }
    override suspend fun isImageOrVideo(sessionId: String, path: String): Boolean {
        val ref = (resolve(sessionId, path) as? MediaResolution.Available)?.ref ?: return false
        return ref.kind in setOf(MediaKind.IMAGE, MediaKind.VIDEO)
    }
}

internal val theaterTestVideo = byteArrayOf(0, 0, 0, 24) + "ftypmp42".toByteArray() +
    byteArrayOf(0, 0, 0, 0) + "mp42isom".toByteArray()
