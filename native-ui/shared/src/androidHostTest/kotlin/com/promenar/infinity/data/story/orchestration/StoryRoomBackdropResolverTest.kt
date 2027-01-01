package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.StoryActorSnapshot
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.StoryPortraitMediaKind
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoryRoomBackdropResolverTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun `一至六个角色按席位排序且最多取四张`() = runBlocking {
        val portraits = (1..6).map { image("actor-$it") }
        val actors = portraits.mapIndexed { index, path -> actor("actor-$index", index, path) }
        for (count in 1..actors.size) {
            val result = resolveStoryRoomBackdrop(scope(actors.take(count).reversed()))
            assertEquals(portraits.take(count).take(4), result.map { it.path })
            assertEquals(actors.take(count).take(4).map { it.displayName }, result.map { it.label })
        }
    }

    @Test fun `席位序号相同按 ID 排序且跨来源去重`() = runBlocking {
        val first = image("first")
        val second = image("second")
        val alias = File(files.newFolder("alias"), "../first.png").path
        val result = resolveStoryRoomBackdrop(scope(
            listOf(actor("c", 1, second), actor("b", 0, alias), actor("a", 0, first)),
            listOf(message("duplicate", 1, images = alias)),
        ))
        assertEquals(listOf(first, second), result.map { it.path })
        assertEquals(listOf("a", "c"), result.map { it.label })
    }

    @Test fun `席位覆盖 中性 默认 其余表情依次回退且每席只取一张`() = runBlocking {
        val override = StoryPortraitAsset(image("override"))
        val neutral = StoryPortraitAsset(image("neutral"))
        val default = StoryPortraitAsset(image("default"))
        val happy = StoryPortraitAsset(image("happy"))
        val sad = StoryPortraitAsset(image("sad"))
        val expressions = linkedMapOf(StoryMood.SAD.key to sad, StoryMood.HAPPY.key to happy, StoryMood.NEUTRAL.key to neutral)
        val manifest = StoryPortraitManifest(default, expressions)
        val noNeutral = manifest.copy(expressions = expressions - StoryMood.NEUTRAL.key)
        val seat = actor("actor", 0)
        val snapshots = listOf(
            StoryActorSnapshot(roomPortraitOverride = override, portraitManifest = manifest),
            StoryActorSnapshot(roomPortraitOverride = StoryPortraitAsset(missing("override")), portraitManifest = manifest),
            StoryActorSnapshot(portraitManifest = noNeutral),
            StoryActorSnapshot(portraitManifest = noNeutral.copy(default = StoryPortraitAsset(missing("default")))),
        )
        val actual = snapshots.map { snapshot ->
            val candidate = seat.copy(characterSnapshotJson = storySnapshotJson.encodeToString(snapshot.copy(avatarColor = "#123456")))
            resolveStoryRoomBackdrop(scope(listOf(candidate))).singleOrNull()
        }
        assertEquals(listOf(override, null, default, happy).map { asset ->
            asset?.let { StoryRoomBackdropItem(it.path, accentColor = "#123456", label = "actor") }
        }, actual)
    }

    @Test fun `覆盖包背景仅在覆盖槽内跳过损坏文件并支持单情绪槽`() = runBlocking {
        val original = StoryPortraitAsset(image("library-original"))
        val happy = StoryPortraitAsset(image("room-happy"))
        val pack = StoryPortraitManifest(default = StoryPortraitAsset(missing("room-default")),
            expressions = linkedMapOf("neutral" to StoryPortraitAsset(missing("room-neutral")), "happy" to happy))
        val seat = actor("actor", 0).copy(characterSnapshotJson = storySnapshotJson.encodeToString(
            StoryActorSnapshot(portraitManifest = StoryPortraitManifest(original), roomPortraitOverrideManifest = pack),
        ))
        assertEquals(listOf(happy.path), resolveStoryRoomBackdrop(scope(listOf(seat))).map { it.path })
        val single = seat.copy(characterSnapshotJson = storySnapshotJson.encodeToString(
            StoryActorSnapshot(portraitManifest = StoryPortraitManifest(original),
                roomPortraitOverrideManifest = StoryPortraitManifest(expressions = mapOf("happy" to happy))),
        ))
        assertEquals(listOf(happy.path), resolveStoryRoomBackdrop(scope(listOf(single))).map { it.path })
    }

    @Test fun `视频只取海报而动图在海报不可用时保留原图`() = runBlocking {
        val video = files.newFile("loop.mp4").path
        val cover = image("video-cover")
        val animation = files.newFile("animation.gif").canonicalPath
        val animationCover = image("animation-cover")
        val loop = StoryPortraitAsset(video, StoryPortraitMediaKind.LOOP_VIDEO, posterPath = cover)
        val animated = StoryPortraitAsset(animation, StoryPortraitMediaKind.ANIMATED_IMAGE, posterPath = animationCover)
        val variants = listOf(
            loop to cover,
            loop.copy(posterPath = null) to null,
            loop.copy(posterPath = missing("loop-cover")) to null,
            loop.copy(posterPath = video) to null,
            animated to animationCover,
            animated.copy(posterPath = null) to animation,
            animated.copy(posterPath = missing("animation-cover")) to animation,
            StoryPortraitAsset(missing("static")) to null,
        )
        for ((portrait, expected) in variants) {
            val candidate = actor("actor", 0, manifest = StoryPortraitManifest(default = portrait))
            assertEquals(listOfNotNull(expected), resolveStoryRoomBackdrop(scope(listOf(candidate))).map { it.path })
        }
    }

    @Test fun `只有未配置立绘且获准的席位可查询角色卡`() = runBlocking {
        val card = image("card")
        val override = StoryPortraitAsset(image("override"))
        val empty = actor("empty", 0, manifest = StoryPortraitManifest()).copy(characterCardId = "empty-card")
        val missing = actor("missing", 1, missing("seat-portrait")).copy(characterCardId = "missing-card")
        val overridden = actor("overridden", 2, override = override).copy(characterCardId = "override-card")
        val absent = actor("absent", 3, present = false).copy(characterCardId = "absent-card")
        val queried = mutableListOf<String>()
        val result = resolveStoryRoomBackdrop(scope(listOf(absent, overridden, missing, empty), locked = true)) {
            queried += it
            StoryPortraitManifest(default = StoryPortraitAsset(card))
        }
        assertEquals(listOf("empty-card"), queried)
        assertEquals(listOf(card, override.path), result.map { it.path })
    }

    @Test fun `锁定时只投影在场立绘 公开插图和在场头像`() = runBlocking {
        val present = image("present")
        val gm = image("gm")
        val scene = image("public")
        val avatar = image("present-avatar")
        val cast = listOf(
            actor("gm", 0, gm, avatar = image("gm-avatar"), gm = true),
            actor("present", 2, present, avatar = avatar),
            actor("absent", 1, image("absent"), present = false, avatar = image("absent-avatar")),
            actor("retired", 3, image("retired"), retired = true),
        )
        val messages = listOf(
            message("public", 1, images = scene),
            message("private", 2, images = image("private"), audience = """["GM"]"""),
        )
        for (viewer in listOf(StoryReader.Player, StoryReader.Gm)) {
            val result = resolveStoryRoomBackdrop(scope(cast, messages, locked = true, viewer = viewer))
            assertEquals(listOf(present, scene, avatar), result.map { it.path })
            assertFalse(result[1].isPortrait)
        }
    }

    @Test fun `未锁定时按在场 缺席 插图 头像的优先级补齐`() = runBlocking {
        val present = image("present")
        val earlyAbsent = image("early-absent")
        val lateAbsent = image("late-absent")
        val scene = image("scene")
        val presentAvatar = image("present-avatar")
        val absentAvatar = image("absent-avatar")
        val presentSeat = actor("present", 3, present, avatar = presentAvatar)
        val absent = actor("early", 1, earlyAbsent, present = false, avatar = absentAvatar)
        val late = actor("late", 2, lateAbsent, present = false)
        val retired = actor("retired", 0, image("retired"), present = false, retired = true)
        val messages = listOf(message("public", 1, images = scene))
        val full = resolveStoryRoomBackdrop(scope(listOf(late, presentSeat, retired, absent), messages))
        assertEquals(listOf(present, earlyAbsent, lateAbsent, scene), full.map { it.path })
        assertFalse(full.last().isPortrait)
        assertEquals(listOf(present, earlyAbsent, scene, presentAvatar),
            resolveStoryRoomBackdrop(scope(listOf(presentSeat, absent), messages)).map { it.path })
        assertEquals(listOf(present, earlyAbsent, presentAvatar, absentAvatar),
            resolveStoryRoomBackdrop(scope(listOf(presentSeat, absent))).map { it.path })
    }

    @Test fun `只有导演可以取合法私密插图并跳过损坏的授权`() = runBlocking {
        val absent = image("absent")
        val private = image("private")
        val public = image("public")
        val cast = listOf(actor("gm", 0, gm = true), actor("absent", 1, absent, present = false))
        val messages = listOf(
            message("public", 1, images = public),
            message("private", 2, images = private, audience = """["GM"]"""),
            message("invalid", 3, images = image("invalid-audience"), audience = "broken"),
        )
        val director = scope(cast, messages, locked = true, viewer = StoryReader.Director)
        assertEquals(listOf(absent, private, public), resolveStoryRoomBackdrop(director).map { it.path })
        val gm = scope(cast, messages, viewer = StoryReader.Gm)
        assertEquals(listOf(absent, public), resolveStoryRoomBackdrop(gm).map { it.path })
    }

    @Test fun `从三个附件字段取本机图片并按消息时间倒序`() = runBlocking {
        val newest = image("newest")
        val user = files.newFile("user.JPG").canonicalPath
        val step = image("step")
        val old = image("old")
        val video = files.newFile("video.mp4").path
        val folder = files.newFolder("folder.png").path
        val messages = listOf(
            message("old", 1, images = old),
            message("newest", 3, images = Json.encodeToString(listOf(
                "HTTP://example.org/image.png", "https://example.org/image.png", "data:image/png;base64,abcd",
                "content://photos/photo.png", missing("stale"), video, folder, newest,
            )), userImages = Json.encodeToString(listOf(user)),
                steps = """[{"media":[{"path":"$video","kind":"VIDEO"},{"path":"$step","kind":"IMAGE"}]}]"""),
            message("malformed", 2, images = "[broken", userImages = "[", steps = "["),
        )
        val result = resolveStoryRoomBackdrop(scope(emptyList(), messages))
        assertEquals(listOf(newest, user, step, old).map { StoryRoomBackdropItem(it, isPortrait = false) }, result)
    }

    @Test fun `以方括号开头的旧版相对图片路径仍可读取`() = runBlocking<Unit> {
        val file = Files.createTempFile(File(".").toPath(), "[backdrop-", ".png")
        try {
            val message = message("legacy", 1, images = file.fileName.toString())
            assertEquals(listOf(StoryRoomBackdropItem(file.toFile().canonicalPath, isPortrait = false)),
                resolveStoryRoomBackdrop(scope(emptyList(), listOf(message))))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test fun `进程级LRU缓存命中相同作用域并在失效后重新解析`() = runBlocking {
        StoryRoomBackdropCache.invalidate()
        val cardPortrait = image("lru-card")
        val seat = actor("empty-lru", 0, manifest = StoryPortraitManifest()).copy(characterCardId = "lru-card-id")
        val testScope = scope(listOf(seat))
        var loadCalls = 0
        val first = resolveStoryRoomBackdrop(testScope) {
            loadCalls++
            StoryPortraitManifest(default = StoryPortraitAsset(cardPortrait))
        }
        val second = resolveStoryRoomBackdrop(testScope) {
            loadCalls++
            StoryPortraitManifest(default = StoryPortraitAsset(cardPortrait))
        }
        assertEquals(first, second)
        assertEquals(listOf(cardPortrait), first.map { it.path })
        assertEquals(1, loadCalls)

        StoryRoomBackdropCache.invalidate()
        val third = resolveStoryRoomBackdrop(testScope) {
            loadCalls++
            StoryPortraitManifest(default = StoryPortraitAsset(cardPortrait))
        }
        assertEquals(first, third)
        assertEquals(2, loadCalls)
    }

    private fun image(name: String) = files.newFile("$name.png").canonicalPath
    private fun missing(name: String) = File(files.root, "missing-$name.png").path

    private fun actor(
        id: String, sortIndex: Int, path: String? = null, present: Boolean = true, gm: Boolean = false,
        avatar: String? = null, retired: Boolean = false,
        manifest: StoryPortraitManifest? = path?.let { StoryPortraitManifest(StoryPortraitAsset(it)) },
        override: StoryPortraitAsset? = null,
    ) = SessionParticipantEntity(
        id, "room", if (gm) "GM" else "CHARACTER", displayName = id, avatarPath = avatar,
        characterSnapshotJson = storySnapshotJson.encodeToString(StoryActorSnapshot(
            retired = retired, portraitManifest = manifest, roomPortraitOverride = override,
        )),
        presence = if (present) "PRESENT" else "ABSENT",
        sortIndex = sortIndex, createdAt = 1, updatedAt = 1,
    )

    private fun message(
        id: String, time: Long, images: String? = null, userImages: String? = null, steps: String? = null,
        audience: String? = null,
    ) = MessageEntity(id, "room", "assistant", "", images = images, userImages = userImages, executionSteps = steps,
        visibleToJson = audience, createdAt = time)

    private fun scope(
        cast: List<SessionParticipantEntity>, messages: List<MessageEntity> = emptyList(),
        locked: Boolean = false, viewer: StoryReader = StoryReader.Player,
    ) = StoryScope(
        StoryRoomEntity("room", playerSnapshotJson = "{}", perspectiveMode = "PLAYER", spoilerLocked = locked,
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 1),
        messages, cast, viewer, StoryReader.Player, null, StoryAccessPolicy.AudiencePolicy(cast.map { it.id }.toSet()),
    )
}
