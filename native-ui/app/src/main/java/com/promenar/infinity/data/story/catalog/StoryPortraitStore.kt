package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.story.interop.SillyTavernPngCodec
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class StoryPortraitStore(
    directory: File,
    private val videoInspector: VideoInspector = AndroidPortraitVideoInspector,
    private val imageCodec: ImageCodec = AndroidPortraitImageCodec,
) {
    private val paths = StoryPortraitPaths(directory)

    fun interface VideoInspector {
        fun inspect(file: File): VideoInspection
    }

    data class VideoInspection(val width: Int, val height: Int, val durationMs: Long, val posterPng: ByteArray)

    interface ImageCodec {
        fun normalize(bytes: ByteArray, maxEdge: Int): EncodedImage
        fun cropAvatar(bytes: ByteArray, centerXFraction: Float, centerYFraction: Float, cropScale: Float): ByteArray
    }

    data class EncodedImage(val png: ByteArray, val width: Int, val height: Int, val hasAlpha: Boolean)

    suspend fun importAsset(bytes: ByteArray, coverBytes: ByteArray? = null): StoryPortraitAsset =
        publish { writeAsset(bytes, coverBytes) }

    suspend fun importAssetFromFile(file: File, coverBytes: ByteArray? = null): StoryPortraitAsset = publish {
        val path = file.toPath()
        require(Files.isRegularFile(path, NOFOLLOW_LINKS)) { "立绘输入不是普通文件" }
        require(Files.size(path) in 1..MAX_VIDEO_BYTES.toLong()) { "立绘文件超出大小限制" }
        writeAsset(Files.newInputStream(path, NOFOLLOW_LINKS).use { readLimited(it, MAX_VIDEO_BYTES) }, coverBytes)
    }

    private suspend fun <T> publish(block: () -> T): T {
        currentCoroutineContext().ensureActive()
        return withContext(NonCancellable) { withContext(Dispatchers.IO) { block() } }
    }

    private fun writeAsset(bytes: ByteArray, coverBytes: ByteArray?): StoryPortraitAsset {
        require(bytes.size in 1..MAX_VIDEO_BYTES) { "立绘文件超出大小限制" }
        val type = StoryPortraitContainer.detect(bytes)
        require(bytes.size <= limitForExtension(type.extension)) { "立绘文件超出大小限制" }
        require(coverBytes == null || type.animation != null) { "自定义封面仅适用于动图" }
        val id = UUID.randomUUID().toString()
        if (type.video) return writeVideo(bytes, id, type.extension)
        val animated = type.animation
        if (animated != null) {
            validateDimensions(animated.width, animated.height)
            val poster = coverBytes?.let {
                require(it.size in 1..MAX_IMAGE_BYTES) { "动图封面大小无效" }
                imageCodec.normalize(it, 1024).also { image -> validateEncoded(image, 1024) }
            }
            val file = write(id, type.extension, bytes)
            try {
                return StoryPortraitAsset(file.toString(), StoryPortraitMediaKind.ANIMATED_IMAGE,
                    animated.hasAlpha, posterPath = poster?.let { write(id, "png", it.png).toString() },
                    width = animated.width, height = animated.height)
            } catch (error: Throwable) {
                runCatching { Files.deleteIfExists(file) }.onFailure(error::addSuppressed)
                throw error
            }
        }
        val source = if (type.extension == "png") SillyTavernPngCodec.stripCardMetadata(bytes) else bytes
        val image = imageCodec.normalize(source, 2048)
        validateEncoded(image, 2048)
        return StoryPortraitAsset(write(id, "png", image.png).toString(), hasAlpha = image.hasAlpha,
            width = image.width, height = image.height)
    }

    private fun writeVideo(bytes: ByteArray, id: String, extension: String): StoryPortraitAsset {
        val file = write(id, extension, bytes)
        try {
            val video = videoInspector.inspect(file.toFile())
            validateDimensions(video.width, video.height)
            require(video.durationMs in 1..20_000L) { "循环视频须在 20 秒以内" }
            require(video.posterPng.size in 1..MAX_IMAGE_BYTES) { "视频海报大小无效" }
            val poster = imageCodec.normalize(video.posterPng, 1024)
            validateEncoded(poster, 1024)
            return StoryPortraitAsset(file.toString(), StoryPortraitMediaKind.LOOP_VIDEO,
                posterPath = write(id, "png", poster.png).toString(), width = video.width,
                height = video.height, durationMs = video.durationMs)
        } catch (error: Throwable) {
            runCatching { Files.deleteIfExists(file) }.onFailure(error::addSuppressed)
            throw error
        }
    }

    suspend fun renderFaceFirstAvatarPng(
        sourcePath: String,
        centerXFraction: Float = 0.5f,
        centerYFraction: Float = 0.25f,
        cropScale: Float = 1f,
    ): ByteArray = withContext(Dispatchers.IO) {
        require(centerXFraction.isFinite() && centerYFraction.isFinite() && cropScale.isFinite() && cropScale > 0f)
        val file = paths.requireFile(sourcePath)
        val extension = file.extension()
        val bytes = if (extension in VIDEO_EXTENSIONS) {
            val poster = file.resolveSibling(file.fileName.toString().substringBeforeLast('.') + ".png")
            if (Files.exists(poster, NOFOLLOW_LINKS)) readImage(paths.requireFile(poster.toString()))
            else videoInspector.inspect(file.toFile()).posterPng
        } else if (extension in setOf("gif", "webp")) {
            val poster = file.resolveSibling(file.fileName.toString().substringBeforeLast('.') + ".png")
            readImage(if (Files.exists(poster, NOFOLLOW_LINKS)) paths.requireFile(poster.toString()) else file)
        } else readImage(file)
        imageCodec.cropAvatar(bytes, centerXFraction, centerYFraction, cropScale)
    }

    internal suspend fun availableManifest(manifest: StoryPortraitManifest): StoryPortraitManifest = withContext(Dispatchers.IO) {
        fun readable(path: String) = runCatching { paths.requireFile(path) }.isSuccess
        fun available(asset: StoryPortraitAsset): StoryPortraitAsset? =
            asset.takeIf { readable(it.path) }?.let { it.copy(posterPath = it.posterPath?.takeIf(::readable)) }
        manifest.copy(default = manifest.default?.let(::available), expressions = manifest.expressions.mapNotNull { (mood, asset) ->
            available(asset)?.let { mood to it }
        }.toMap())
    }

    internal suspend fun validatePaths(pathsToCheck: Collection<String>) = withContext(Dispatchers.IO) {
        pathsToCheck.forEach { paths.requireFile(it) }
    }

    internal fun managedIdentity(raw: String): Path? = runCatching { paths.candidate(raw) }.getOrNull()

    internal suspend fun managedFiles(): Set<String> = withContext(Dispatchers.IO) {
        val root = paths.root()
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) return@withContext emptySet()
        Files.newDirectoryStream(root).use { stream ->
            stream.filter { StoryPortraitPaths.isManagedName(it.fileName.toString()) && Files.isRegularFile(it, NOFOLLOW_LINKS) }
                .mapTo(linkedSetOf()) { it.toString() }
        }
    }

    internal suspend fun discard(path: String) = withContext(Dispatchers.IO + NonCancellable) {
        paths.candidate(path)?.let { Files.deleteIfExists(it) }
    }

    private fun readImage(file: Path): ByteArray =
        Files.newInputStream(file, NOFOLLOW_LINKS).use { readLimited(it, MAX_IMAGE_BYTES) }

    private fun write(id: String, extension: String, bytes: ByteArray): Path {
        val file = paths.root(create = true).resolve("$id.$extension")
        val output = Files.newOutputStream(file, CREATE_NEW, WRITE, NOFOLLOW_LINKS)
        try {
            output.use { it.write(bytes) }
        } catch (error: Throwable) {
            runCatching { Files.deleteIfExists(file) }.onFailure(error::addSuppressed)
            throw error
        }
        return file
    }

    private fun validateEncoded(image: EncodedImage, maxEdge: Int) {
        require(image.width in 1..maxEdge && image.height in 1..maxEdge)
        require(image.png.size in 1..MAX_IMAGE_BYTES && StoryPortraitContainer.detect(image.png).extension == "png")
    }

    companion object {
        const val DIRECTORY = "story_portraits"
        internal fun directoryIn(filesDirectory: File): File = File(filesDirectory, DIRECTORY)

        internal const val MAX_IMAGE_BYTES = 16 * 1024 * 1024
        internal const val MAX_VIDEO_BYTES = 24 * 1024 * 1024
        internal val VIDEO_EXTENSIONS = setOf("mp4", "webm")
        internal val FILE_EXTENSIONS = setOf("png", "webp", "gif") + VIDEO_EXTENSIONS

        internal fun limitForExtension(extension: String): Int =
            if (extension in VIDEO_EXTENSIONS) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES

        internal fun validateDimensions(width: Int, height: Int) {
            require(width in 1..8192 && height in 1..8192 && width.toLong() * height <= 16_777_216) {
                "立绘尺寸超出安全限制"
            }
        }

        private fun readLimited(input: InputStream, limit: Int): ByteArray {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(count <= limit - output.size()) { "立绘文件超出大小限制" }
                output.write(buffer, 0, count)
            }
            require(output.size() > 0) { "立绘文件为空" }
            return output.toByteArray()
        }
    }
}

internal class StoryPortraitPaths(private val directory: File) {
    private val location = directory.absoluteFile.let {
        requireNotNull(it.parentFile).canonicalFile.toPath().resolve(it.name)
    }
    private val originalLocation = directory.toPath().toAbsolutePath().normalize()

    fun root(create: Boolean = false): Path {
        if (create) Files.createDirectories(location)
        require(!Files.isSymbolicLink(location) &&
            (!Files.exists(location, NOFOLLOW_LINKS) || Files.isDirectory(location, NOFOLLOW_LINKS))) {
            "立绘目录不安全"
        }
        return location
    }

    fun candidate(raw: String): Path? {
        val path = runCatching { File(raw).toPath() }.getOrNull() ?: return null
        if (!path.isAbsolute || path.any { it.toString() == ".." || it.toString() == "." }) return null
        if (path.parent != originalLocation && path.parent != location) return null
        if (!isManagedName(path.fileName.toString())) return null
        val file = root().resolve(path.fileName)
        require(!Files.isSymbolicLink(file)) { "立绘路径包含符号链接" }
        return file
    }

    fun requireFile(raw: String): Path {
        val file = requireNotNull(candidate(raw)) { "立绘路径不属于受管目录" }
        require(Files.isRegularFile(file, NOFOLLOW_LINKS)) { "受管立绘文件不存在" }
        require(Files.size(file) in 1..StoryPortraitStore.limitForExtension(file.extension()).toLong()) {
            "立绘文件超出大小限制"
        }
        return file
    }

    companion object {
        private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

        fun isManagedName(value: String): Boolean =
            uuid.matches(value.substringBeforeLast('.')) &&
                value.substringAfterLast('.', "") in StoryPortraitStore.FILE_EXTENSIONS
    }
}

internal fun Path.extension(): String = fileName.toString().substringAfterLast('.')
