package com.promenar.infinity.data.story.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.promenar.infinity.data.story.interop.SillyTavernPngCodec
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class StoryAvatarStore(private val directory: File) {
    /** 文件名由应用生成，输入 PNG 只保留显示图片所需的数据块。 */
    suspend fun saveImported(png: ByteArray): String = withContext(Dispatchers.IO) {
        write(sanitizePng(png), "png")
    }

    suspend fun saveImage(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        require(bytes.size in 1..MAX_AVATAR_BYTES) { "头像文件超出大小限制" }
        write(normalizeImage(bytes), "png")
    }

    fun sanitizePng(png: ByteArray): ByteArray {
        require(png.size in 33..MAX_AVATAR_BYTES) { "PNG 大小超出剧场头像限制" }
        val dimensions = ByteBuffer.wrap(png, 16, 8)
        val width = dimensions.int
        val height = dimensions.int
        require(width in 1..4096 && height in 1..4096 && width.toLong() * height <= 8_388_608) {
            "PNG 尺寸超出剧场头像限制"
        }
        val validated = SillyTavernPngCodec.stripCardMetadata(png)
        val chunks = ByteBuffer.wrap(validated)
        val output = ByteArrayOutputStream()
        output.write(validated, 0, 8)
        chunks.position(8)
        while (chunks.hasRemaining()) {
            val start = chunks.position()
            val size = chunks.int
            val type = ByteArray(4).also(chunks::get).toString(Charsets.US_ASCII)
            if (type in IMAGE_CHUNKS) output.write(validated, start, size + 12)
            chunks.position(start + size + 12)
        }
        return output.toByteArray()
    }

    suspend fun copyLocal(path: String?): String? = withContext(Dispatchers.IO) {
        val source = path?.let(::File) ?: return@withContext null
        if (!source.isFile) return@withContext null
        require(source.length() in 1..MAX_AVATAR_BYTES.toLong()) { "头像文件超出大小限制" }
        val bytes = source.inputStream().use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                require(count <= MAX_AVATAR_BYTES - output.size()) { "头像文件超出大小限制" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        write(normalizeImage(bytes), "png")
    }

    suspend fun readAsPng(path: String): ByteArray = withContext(Dispatchers.IO) {
        val file = managedFile(path)
        require(Files.isRegularFile(file, NOFOLLOW_LINKS))
        require(Files.size(file) in 1..MAX_AVATAR_BYTES.toLong())
        val bytes = Files.newInputStream(file, NOFOLLOW_LINKS).use { it.readBytes() }
        normalizeImage(bytes)
    }

    private fun normalizeImage(bytes: ByteArray): ByteArray =
        if (bytes.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] }) {
            sanitizePng(bytes)
        } else {
            encodeBitmap(bytes)
        }

    private fun encodeBitmap(bytes: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192 &&
            bounds.outWidth.toLong() * bounds.outHeight <= 16_777_216) { "头像尺寸无效" }
        val options = BitmapFactory.Options().apply {
            inSampleSize = if (bounds.outWidth > 4096 || bounds.outHeight > 4096 ||
                bounds.outWidth.toLong() * bounds.outHeight > 8_388_608
            ) 2 else 1
        }
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "头像无法解码" }
        return try {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "头像无法编码为 PNG" }
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun requireFile(path: String) = withContext(Dispatchers.IO) {
        val file = managedFile(path)
        require(Files.isRegularFile(file, NOFOLLOW_LINKS) && Files.size(file) in 1..MAX_AVATAR_BYTES.toLong()) {
            "受管头像文件无效"
        }
    }

    suspend fun managedIdentity(path: String): Path? = withContext(Dispatchers.IO) {
        runCatching { managedFile(path) }.getOrNull()
    }

    suspend fun discard(path: String) = withContext(Dispatchers.IO + NonCancellable) {
        val file = managedFile(path)
        if (Files.isRegularFile(file, NOFOLLOW_LINKS)) Files.deleteIfExists(file)
    }

    private val originalDirectory = directory.toPath().toAbsolutePath().normalize()
    private val location = directory.absoluteFile.let { requireNotNull(it.parentFile).canonicalFile.toPath().resolve(it.name) }

    private fun root(create: Boolean = false): Path {
        if (create) Files.createDirectories(location)
        require(!Files.isSymbolicLink(location) &&
            (!Files.exists(location, NOFOLLOW_LINKS) || Files.isDirectory(location, NOFOLLOW_LINKS))) {
            "头像目录不安全"
        }
        return location
    }

    private fun managedFile(path: String): Path {
        val file = File(path).toPath()
        require(file.isAbsolute && file.none { it.toString() == "." || it.toString() == ".." } &&
            (file.parent == location || file.parent == originalDirectory) && MANAGED_NAME.matches(file.fileName.toString())) {
            "头像路径不属于受管目录"
        }
        return root().resolve(file.fileName).also { require(!Files.isSymbolicLink(it)) { "头像路径包含符号链接" } }
    }

    private fun write(bytes: ByteArray, suffix: String): String {
        val file = root(create = true).resolve("${UUID.randomUUID()}.$suffix")
        val output = Files.newOutputStream(file, CREATE_NEW, WRITE, NOFOLLOW_LINKS)
        try {
            output.use { it.write(bytes) }
        } catch (error: Exception) {
            runCatching { Files.deleteIfExists(file) }
            throw error
        }
        return file.toString()
    }

    private companion object {
        const val MAX_AVATAR_BYTES = 32 * 1024 * 1024
        val MANAGED_NAME = Regex("[0-9a-f-]{36}\\.[a-z]{3,4}")
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
        val IMAGE_CHUNKS = setOf("IHDR", "PLTE", "IDAT", "IEND", "tRNS", "sRGB", "gAMA", "cHRM", "sBIT", "pHYs")
    }
}
