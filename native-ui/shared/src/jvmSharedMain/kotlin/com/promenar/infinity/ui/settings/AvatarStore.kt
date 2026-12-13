package com.promenar.infinity.ui.settings

import com.promenar.infinity.platform.LegacyImageUri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

class AvatarStore private constructor(
    private val directory: File,
    private val mimeTypeOf: ((LegacyImageUri) -> String?)?,
    private val openUri: ((LegacyImageUri) -> InputStream?)?,
    private val decodeProbe: (File) -> Boolean,
) {
    constructor(directory: File) : this(directory, null, null, ::platformAvatarDecodes)

    internal constructor(
        directory: File,
        mimeTypeOf: (LegacyImageUri) -> String?,
        openInput: (LegacyImageUri) -> InputStream?,
    ) : this(directory, mimeTypeOf, openInput, ::platformAvatarDecodes)

    internal fun save(uri: LegacyImageUri, slot: String): String? = save(
        mimeType = { mimeTypeOf?.invoke(uri) },
        slot = slot,
        openInput = { openUri?.invoke(uri) },
    )

    fun save(mimeType: String?, slot: String, openInput: () -> InputStream?): String? =
        save({ mimeType }, slot, openInput)

    private fun save(mimeType: () -> String?, slot: String, openInput: () -> InputStream?): String? {
        if (!SAFE_SLOT.matches(slot)) return null
        var temporary: File? = null
        return try {
            val mimeType = mimeType()?.substringBefore(';')?.trim()?.lowercase()
            if (mimeType?.startsWith("image/") != true) return null
            if (!directory.exists() && !directory.mkdirs()) return null

            val staged = File.createTempFile(".$slot-", ".tmp", directory)
            temporary = staged
            val input = openInput() ?: return null
            input.use { source ->
                FileOutputStream(staged).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_AVATAR_BYTES) return null
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            if (
                staged.length() == 0L ||
                !hasSupportedImageSignature(staged) ||
                !decodeProbe(staged)
            ) return null
            val contentHash = staged.inputStream().use { source ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
            val target = File(directory, "$slot-$contentHash.img")
            Files.move(
                staged.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            cleanupSupersededFiles(slot = slot, current = target)
            target.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            temporary?.delete()
        }
    }

    /**
     * 头像文件名携带内容摘要，让图片加载器在每次内容变化后获得新的缓存身份。
     * 仅在新文件已经原子发布后清理同槽位旧版本，失败时仍保留原头像。
     */
    private fun cleanupSupersededFiles(slot: String, current: File) {
        val versionedPrefix = "$slot-"
        directory.listFiles()?.forEach { candidate ->
            if (
                candidate != current &&
                candidate.isFile &&
                (
                    candidate.name == "$slot.img" ||
                        (candidate.name.startsWith(versionedPrefix) && candidate.name.endsWith(".img"))
                    )
            ) {
                runCatching { Files.deleteIfExists(candidate.toPath()) }
            }
        }
    }

    private fun hasSupportedImageSignature(file: File): Boolean {
        val header = ByteArray(12)
        val count = file.inputStream().use { it.read(header) }
        return count >= 3 && (
            header.startsWith(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()), count) ||
                header.startsWith(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a), count) ||
                header.startsWith("GIF87a".toByteArray(), count) ||
                header.startsWith("GIF89a".toByteArray(), count) ||
                (count >= 12 && header.copyOfRange(0, 4).contentEquals("RIFF".toByteArray()) &&
                    header.copyOfRange(8, 12).contentEquals("WEBP".toByteArray()))
            )
    }

    /**
     * 先只读取尺寸阻止解压炸弹，再用采样解码验证载荷确实包含可读像素。
     */
    private fun ByteArray.startsWith(prefix: ByteArray, available: Int): Boolean =
        available >= prefix.size && copyOfRange(0, prefix.size).contentEquals(prefix)

    internal companion object {
        private val SAFE_SLOT = Regex("[A-Za-z0-9_-]{1,96}")
        private const val MAX_AVATAR_BYTES = 10L * 1024 * 1024
        const val MAX_AVATAR_DIMENSION = 8192
        const val MAX_AVATAR_PIXELS = 16_777_216L
        const val DECODE_PROBE_DIMENSION = 512
    }
}

internal expect fun platformAvatarDecodes(file: File): Boolean
