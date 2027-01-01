package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.StoryPortraitMediaKind
import com.promenar.infinity.data.story.catalog.effectivePortraitOverrideManifest
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.catalog.manifest
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class StoryRoomBackdropItem(
    val path: String,
    val isPortrait: Boolean = true,
    val accentColor: String? = null,
    val label: String = "",
)

private const val MAX_BACKDROP_ITEMS = 4
private const val BACKDROP_CACHE_MAX_ENTRIES = 64
private val uriScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "apng", "bmp", "heic", "heif", "avif")

/** 进程内有界 LRU 64 剧场背景图解析缓存，避免反复概览刷新触发大量同步文件系统 IO 与 JSON 解析。 */
internal object StoryRoomBackdropCache {
    private val lock = Any()
    private val revision = AtomicLong(0L)
    private val entries = object : LinkedHashMap<BackdropCacheKey, List<StoryRoomBackdropItem>>(
        BACKDROP_CACHE_MAX_ENTRIES, 0.75f, true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<BackdropCacheKey, List<StoryRoomBackdropItem>>?,
        ): Boolean = size > BACKDROP_CACHE_MAX_ENTRIES
    }

    internal fun currentRevision(): Long = revision.get()

    internal fun get(key: BackdropCacheKey): List<StoryRoomBackdropItem>? = synchronized(lock) { entries[key] }

    internal fun put(key: BackdropCacheKey, value: List<StoryRoomBackdropItem>) {
        synchronized(lock) {
            if (key.revision == revision.get()) {
                entries[key] = value
            }
        }
    }

    internal fun invalidate() {
        revision.incrementAndGet()
        synchronized(lock) { entries.clear() }
    }

    internal fun size(): Int = synchronized(lock) { entries.size }
}

internal data class BackdropCacheKey(
    val revision: Long,
    val sessionId: String,
    val viewer: StoryReader,
    val hideAbsent: Boolean,
    val activeSceneBindingId: String?,
    val activeSceneViewId: String?,
    val castFingerprint: List<CastBackdropFingerprint>,
    val scenesFingerprint: List<SceneBackdropFingerprint>,
    val mediaMessagesFingerprint: List<MediaMessageBackdropFingerprint>,
)

internal data class CastBackdropFingerprint(
    val id: String,
    val presence: String,
    val sortIndex: Int,
    val displayName: String,
    val avatarPath: String?,
    val characterCardId: String?,
    val characterSnapshotJson: String,
    val updatedAt: Long,
)

internal data class SceneBackdropFingerprint(
    val id: String,
    val name: String,
    val sortIndex: Int,
    val manifestJson: String,
    val updatedAt: Long,
)

internal data class MediaMessageBackdropFingerprint(
    val id: String,
    val createdAt: Long,
    val visibleToJson: String?,
    val images: String?,
    val userImages: String?,
    val executionSteps: String?,
)

internal suspend fun resolveStoryRoomBackdrop(
    scope: StoryScope,
    scenes: List<SessionSceneAssetEntity> = emptyList(),
    activeSceneBindingId: String? = scope.room.activeSceneBindingId,
    activeSceneViewId: String? = null,
    loadCardPortrait: suspend (String) -> StoryPortraitManifest? = { null },
): List<StoryRoomBackdropItem> {
    val hideAbsent = scope.room.spoilerLocked && scope.viewer != StoryReader.Director
    val sortedCast = scope.participants.values
        .filter { it.kind != "GM" && (it.presence == "PRESENT" || (!hideAbsent && it.presence == "ABSENT")) }
        .sortedWith(compareBy<SessionParticipantEntity> { it.presence != "PRESENT" }
            .thenBy { it.sortIndex }.thenBy { it.id })
        .filter { it.isActiveOnBranch() }
    val roomScenes = scenes.filter { it.sessionId == scope.sessionId }.sortedWith(compareBy({ it.sortIndex }, { it.id }))
    val cacheKey = BackdropCacheKey(
        revision = StoryRoomBackdropCache.currentRevision(),
        sessionId = scope.sessionId,
        viewer = scope.viewer,
        hideAbsent = hideAbsent,
        activeSceneBindingId = activeSceneBindingId,
        activeSceneViewId = activeSceneViewId,
        castFingerprint = sortedCast.map {
            CastBackdropFingerprint(
                id = it.id,
                presence = it.presence,
                sortIndex = it.sortIndex,
                displayName = it.displayName,
                avatarPath = it.avatarPath,
                characterCardId = it.characterCardId,
                characterSnapshotJson = it.characterSnapshotJson,
                updatedAt = it.updatedAt,
            )
        },
        scenesFingerprint = roomScenes.map {
            SceneBackdropFingerprint(it.id, it.name, it.sortIndex, it.manifestJson, it.updatedAt)
        },
        mediaMessagesFingerprint = scope.activeChain.mapNotNull { msg ->
            if (msg.images == null && msg.userImages == null && msg.executionSteps == null) null
            else MediaMessageBackdropFingerprint(
                msg.id, msg.createdAt, msg.visibleToJson, msg.images, msg.userImages, msg.executionSteps,
            )
        },
    )
    StoryRoomBackdropCache.get(cacheKey)?.let { return it }

    val cast = sortedCast.map { it to it.snapshot() }
    var invokedCardLoader = false
    val seen = HashSet<String>(MAX_BACKDROP_ITEMS)
    val resolved = buildList(MAX_BACKDROP_ITEMS) {
        fun sceneItem(scene: SessionSceneAssetEntity, viewId: String? = null): StoryRoomBackdropItem? {
            val manifest = scene.manifest()
            val path = viewId?.let { manifest.resolveImagePath(it).localImagePath() }
                ?: manifest.allAssets().firstNotNullOfOrNull { it.backdropPath() } ?: return null
            return if (seen.add(path)) StoryRoomBackdropItem(path, isPortrait = false, label = scene.name) else null
        }
        roomScenes.firstOrNull { it.id == activeSceneBindingId }?.let { sceneItem(it, activeSceneViewId) }?.let(::add)
        for ((actor, snapshot) in cast) {
            val manifest = snapshot.portraitManifest
            val override = snapshot.effectivePortraitOverrideManifest()
            val path = if (override != null) override.overrideBackdropPath() else (manifest?.backdropPath()
                ?: actor.characterCardId
                    ?.takeIf { manifest?.default == null && manifest?.expressions.isNullOrEmpty() }
                    ?.let { cardId ->
                        invokedCardLoader = true
                        loadCardPortrait(cardId)?.backdropPath()
                    })
            if (path != null && seen.add(path)) {
                add(StoryRoomBackdropItem(path, accentColor = snapshot.avatarColor, label = actor.displayName))
                if (size == MAX_BACKDROP_ITEMS) return@buildList
            }
        }
        for (scene in roomScenes) {
            sceneItem(scene)?.let(::add)
            if (size == MAX_BACKDROP_ITEMS) return@buildList
        }
        for (candidate in scope.sceneImagePaths()) {
            val path = candidate.localImagePath() ?: continue
            if (seen.add(path)) {
                add(StoryRoomBackdropItem(path, isPortrait = false))
                if (size == MAX_BACKDROP_ITEMS) return@buildList
            }
        }
        for ((actor, snapshot) in cast) {
            val path = actor.avatarPath.localImagePath() ?: continue
            if (seen.add(path)) {
                add(StoryRoomBackdropItem(path, accentColor = snapshot.avatarColor, label = actor.displayName))
                if (size == MAX_BACKDROP_ITEMS) return@buildList
            }
        }
    }
    if (!invokedCardLoader || resolved.isNotEmpty()) {
        StoryRoomBackdropCache.put(cacheKey, resolved)
    }
    return resolved
}

private fun StoryPortraitManifest.overrideBackdropPath(): String? =
    (listOfNotNull(expressions[StoryMood.NEUTRAL.key], default) + expressions.values)
        .firstNotNullOfOrNull { it.backdropPath() }

private fun StoryPortraitManifest.backdropPath(): String? =
    expressions[StoryMood.NEUTRAL.key]?.backdropPath() ?: default?.backdropPath()
        ?: StoryMood.entries.asSequence().filterNot { it == StoryMood.NEUTRAL }
            .firstNotNullOfOrNull { expressions[it.key]?.backdropPath() }

private fun StoryPortraitAsset.backdropPath(): String? = when (mediaKind) {
    StoryPortraitMediaKind.LOOP_VIDEO -> posterPath.localImagePath()
    StoryPortraitMediaKind.ANIMATED_IMAGE -> posterPath.localImagePath() ?: path.localImagePath()
    StoryPortraitMediaKind.STATIC_IMAGE -> path.localImagePath()
}

private fun StoryScope.sceneImagePaths(): Sequence<String> = activeChain.asReversed().asSequence()
    .filter { it.images != null || it.userImages != null || it.executionSteps != null }
    .filter { (viewer == StoryReader.Director || it.visibleToJson == null) &&
        knows(it, viewer) && access.isVisibleToReader(it.visibleToJson, viewer) }
    .sortedByDescending { it.createdAt }
    .flatMap { it.imagePaths() }

private fun MessageEntity.imagePaths(): Sequence<String> = sequence {
    yieldAll(images.attachmentImagePaths())
    yieldAll(userImages.attachmentImagePaths())
    val steps = executionSteps?.parseBackdropJson() as? JsonArray ?: return@sequence
    for (element in steps) {
        val step = element as? JsonObject ?: continue
        val media = step["media"] as? JsonArray
        for (item in media.orEmpty()) {
            val ref = item as? JsonObject ?: continue
            if (ref["kind"].stringValue() == "IMAGE") ref["path"].stringValue()?.let { yield(it) }
        }
        if (step["type"].stringValue() == "tool_result") step["data"].stringValue()?.let { yield(it) }
    }
}

private fun String?.attachmentImagePaths(): Sequence<String> {
    val payload = this ?: return emptySequence()
    // images 有直接保存字符串的旧记录，userImages 使用 JSON 数组。
    return when (payload.trimStart().firstOrNull()) {
        '[' -> (payload.parseBackdropJson() as? JsonArray)?.asSequence()?.mapNotNull { it.stringValue() }
            ?: sequenceOf(payload)
        '"' -> sequenceOf(payload.parseBackdropJson().stringValue() ?: payload)
        else -> sequenceOf(payload)
    }
}

private fun String.parseBackdropJson(): JsonElement? = try {
    Json.parseToJsonElement(this)
} catch (_: IllegalArgumentException) {
    null
}

private fun JsonElement?.stringValue(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun String?.localImagePath(): String? {
    val path = this ?: return null
    if (uriScheme.containsMatchIn(path.trimStart()) || !path.hasImageExtension()) return null
    val file = File(path)
    return try {
        if (!file.isFile) return null
        val normalized = try {
            file.canonicalPath
        } catch (_: IOException) {
            path
        }
        normalized.takeIf { it.hasImageExtension() }
    } catch (_: SecurityException) {
        null
    }
}

private fun String.hasImageExtension(): Boolean = substringAfterLast('.', "").lowercase() in imageExtensions
