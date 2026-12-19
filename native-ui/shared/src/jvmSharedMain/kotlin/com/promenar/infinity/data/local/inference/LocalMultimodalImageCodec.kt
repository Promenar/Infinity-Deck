package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.remote.protocol.ImageInput
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.util.Base64

internal expect object LocalMultimodalImageCodec {
    fun normalizeForMtmd(bytes: ByteArray, mimeType: String, maxDimension: Int = 1536): ByteArray?
}

private const val MAX_LOCAL_IMAGE_BYTES = 50 * 1024 * 1024

/** 只读取内联图片与本地文件，避免离线推理隐式请求网络。 */
internal fun decodeImageInputBytes(input: ImageInput): ByteArray? {
    return try {
        val source = (input.base64 ?: input.url)?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (source.startsWith("file:", ignoreCase = true)) {
            val file = File(URI(source))
            if (!file.isFile || file.length() !in 1L..MAX_LOCAL_IMAGE_BYTES.toLong()) return null
            return file.inputStream().use { stream ->
                val result = ByteArrayOutputStream()
                val buffer = ByteArray(65536)
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    if (result.size() + count > MAX_LOCAL_IMAGE_BYTES) return null
                    result.write(buffer, 0, count)
                }
                result.toByteArray().takeIf { it.isNotEmpty() }
            }
        }
        val encoded = if (source.startsWith("data:", ignoreCase = true)) {
            val header = source.substringBefore(',')
            if (!header.startsWith("data:image/", ignoreCase = true) ||
                !header.endsWith(";base64", ignoreCase = true) || ',' !in source
            ) return null
            source.substringAfter(',')
        } else {
            if (':' in source) return null
            source
        }
        if (encoded.length > MAX_LOCAL_IMAGE_BYTES * 2) return null
        Base64.getDecoder().decode(encoded.filterNot(Char::isWhitespace))
            .takeIf { it.size in 1..MAX_LOCAL_IMAGE_BYTES }
    } catch (_: Exception) {
        null
    }
}

private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

internal fun isMtmdJpegOrPng(bytes: ByteArray): Boolean =
    (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) ||
        (bytes.size >= pngSignature.size && pngSignature.indices.all { bytes[it] == pngSignature[it] })
