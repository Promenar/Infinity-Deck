package com.promenar.infinity.data.story.studio

import com.promenar.infinity.data.media.MediaTypeSniffer
import com.promenar.infinity.data.story.agent.workspaceVirtualPath
import com.promenar.infinity.data.workspace.LinuxSessionPaths
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.domain.media.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TheaterPreparedReference(
    val label: String,
    val role: String,
    val workspacePath: String,
    val mimeType: String,
)

data class TheaterPreparedReferences(
    val items: List<TheaterPreparedReference>,
    val warnings: List<String> = emptyList(),
)

class TheaterReferenceBridge(
    private val mediaStore: WorkspaceMediaStore,
    private val mediaResolver: WorkspaceMediaResolver,
) {
    suspend fun prepare(
        studioSessionId: String,
        participants: List<SessionParticipantEntity>,
        actorMoods: Map<String, String>,
        scenes: List<SessionSceneAssetEntity>,
        firstFrameWorkspacePath: String? = null,
        extraWorkspacePaths: List<String> = emptyList(),
    ): TheaterPreparedReferences = withContext(Dispatchers.IO) {
        val items = mutableListOf<TheaterPreparedReference>()
        val warnings = mutableListOf<String>()
        val saved = mutableMapOf<String, MediaRef>()

        suspend fun addLocal(label: String, role: String, paths: List<String>) {
            for (path in paths) {
                val image = readTheaterLocalImage(path)
                if (image == null) {
                    warnings += "${label}：参考图缺失或不可读"
                    continue
                }
                val hash = theaterSha256(image.bytes)
                val ref = saved[hash] ?: theaterReadOrNull {
                    val extension = MediaTypeSniffer.extension(image.mimeType, null)
                    val target = "media/theater-references/${UUID.randomUUID()}.$extension"
                    // 当前媒体来源契约以 DOWNLOAD 表示从已有文件引入的媒体。
                    val stored = mediaStore.save(
                        studioSessionId, MediaPayload.Bytes(image.bytes), MediaOrigin.DOWNLOAD,
                        mimeTypeHint = image.mimeType, targetPath = target,
                    )
                    require(stored.kind == MediaKind.IMAGE)
                    // 内置真实路径模式也只向剧场交付可解析的便携路径。
                    val portable = theaterVirtualPath(stored.path) ?: target.also {
                        val resolved = mediaResolver.resolve(studioSessionId, it) as? MediaResolution.Available
                        require(resolved?.ref?.kind == MediaKind.IMAGE)
                    }
                    stored.copy(path = portable)
                }?.also { saved[hash] = it }
                if (ref != null) {
                    items += TheaterPreparedReference(label, role, ref.path, ref.mimeType)
                    return
                }
                warnings += "${label}：参考图无法保存到画室"
            }
            if (paths.isEmpty()) warnings += "${label}：缺少参考图"
        }

        for (participant in participants.distinctBy { it.id }) {
            addLocal(participant.displayName, "character", participant.theaterPortraitPaths(actorMoods[participant.id]))
        }
        for (scene in scenes.distinctBy { it.id }) {
            val manifest = scene.manifest()
            val primary = manifest.default ?: manifest.views.firstOrNull()?.asset
            addLocal(scene.name, "scene", primary?.theaterImagePaths().orEmpty())
            for (view in manifest.views) {
                if (manifest.default == null && view == manifest.views.firstOrNull()) continue
                addLocal("${scene.name} · ${view.label}", "scene", view.asset.theaterImagePaths())
            }
        }

        suspend fun addWorkspace(label: String, role: String, raw: String) {
            val image = readTheaterWorkspaceMedia(mediaResolver, studioSessionId, raw, MediaKind.IMAGE)
            if (image == null) {
                warnings += "${label}：工作区图片缺失或不可读"
                return
            }
            items += TheaterPreparedReference(label, role, image.path, image.mimeType)
        }

        firstFrameWorkspacePath?.let { addWorkspace("首帧", "first_frame", it) }
        extraWorkspacePaths.distinct().forEachIndexed { index, path ->
            addWorkspace("参考图 ${index + 1}", "reference", path)
        }
        TheaterPreparedReferences(items, warnings.distinct())
    }
}

/** 按当前情绪、默认表情与默认图依次尝试，同一文件只需读取一次。 */
internal fun SessionParticipantEntity.theaterPortraitPaths(mood: String? = null): List<String> {
    val key = mood?.trim()?.lowercase(Locale.ROOT)
    fun StoryPortraitManifest.candidates() =
        listOfNotNull(key?.let { expressions[it] }, expressions["neutral"], default).flatMap { it.theaterImagePaths() }
    return (effectivePortraitOverrideManifest()?.candidates().orEmpty() +
        effectivePortraitManifest().candidates() + listOfNotNull(avatarPath)).distinct().filter(String::isNotBlank)
}

internal fun StoryPortraitAsset.theaterImagePaths(): List<String> =
    when (mediaKind) {
        StoryPortraitMediaKind.STATIC_IMAGE -> listOf(path)
        StoryPortraitMediaKind.ANIMATED_IMAGE -> listOfNotNull(posterPath, path)
        StoryPortraitMediaKind.LOOP_VIDEO -> listOfNotNull(posterPath)
    }.distinct().filter(String::isNotBlank)

internal data class TheaterMediaBytes(val bytes: ByteArray, val mimeType: String, val path: String = "")

internal inline fun <T> theaterReadOrNull(block: () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

internal fun theaterStoredMediaPath(raw: String): String =
    LinuxSessionPaths.restoreMediaPath(raw).let { if (it.startsWith("/media/")) it.removePrefix("/") else it }

internal fun theaterVirtualPath(raw: String): String? = theaterReadOrNull { workspaceVirtualPath(raw) }

internal fun theaterSha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

internal fun InputStream.readTheaterBytes(limit: Long): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        var count = read(buffer)
        if (count < 0) break
        if (count == 0) {
            val byte = read()
            if (byte < 0) break
            buffer[0] = byte.toByte()
            count = 1
        }
        require(output.size().toLong() + count <= limit) { "媒体文件超出大小限制" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray().also { require(it.isNotEmpty()) { "媒体文件为空" } }
}

internal fun readTheaterLocalImage(raw: String): TheaterMediaBytes? = theaterReadOrNull {
    val path = Paths.get(raw)
    require(path.isAbsolute && Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.isReadable(path))
    val bytes = Files.newInputStream(path, NOFOLLOW_LINKS).use {
        it.readTheaterBytes(StoryPortraitStore.MAX_IMAGE_BYTES.toLong())
    }
    val type = MediaTypeSniffer.sniff(bytes.copyOf(minOf(bytes.size, 65536)), null)
    require(type.kind == MediaKind.IMAGE)
    TheaterMediaBytes(bytes, type.mimeType)
}

internal suspend fun readTheaterWorkspaceMedia(
    resolver: WorkspaceMediaResolver,
    sessionId: String,
    raw: String,
    kind: MediaKind,
): TheaterMediaBytes? = withContext(Dispatchers.IO) {
    theaterReadOrNull {
        val path = requireNotNull(theaterVirtualPath(raw))
        val resolution = resolver.resolve(sessionId, path) as? MediaResolution.Available ?: return@withContext null
        require(resolution.ref.kind == kind && resolution.ref.sizeBytes in 1..MAX_WORKSPACE_MEDIA_BYTES)
        val bytes = resolver.open(resolution).use { it.readTheaterBytes(MAX_WORKSPACE_MEDIA_BYTES) }
        val type = MediaTypeSniffer.sniff(bytes.copyOf(minOf(bytes.size, 65536)), null)
        require(type.kind == kind)
        TheaterMediaBytes(bytes, type.mimeType, theaterVirtualPath(resolution.ref.path) ?: path)
    }
}
