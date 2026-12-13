package com.promenar.infinity.data.story.catalog

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal const val STORY_PORTRAIT_EXTENSION = "infinity_portrait"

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
        require(Files.size(file) in 1..limitForExtension(file.extension()).toLong()) {
            "立绘文件超出大小限制"
        }
        return file
    }

    companion object {
        internal const val MAX_IMAGE_BYTES = 16 * 1024 * 1024
        internal const val MAX_VIDEO_BYTES = 24 * 1024 * 1024
        internal val VIDEO_EXTENSIONS = setOf("mp4", "webm")
        internal val FILE_EXTENSIONS = setOf("png", "webp", "gif") + VIDEO_EXTENSIONS

        internal fun limitForExtension(extension: String): Int =
            if (extension in VIDEO_EXTENSIONS) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES

        private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

        fun isManagedName(value: String): Boolean =
            uuid.matches(value.substringBeforeLast('.')) &&
                value.substringAfterLast('.', "") in FILE_EXTENSIONS
    }
}

internal fun Path.extension(): String = fileName.toString().substringAfterLast('.')
