package com.promenar.infinity.data.story.catalog

internal object StoryPortraitContainer {
    data class Animation(val width: Int, val height: Int, val hasAlpha: Boolean, val durationMs: Long)
    data class Format(val extension: String, val video: Boolean = false, val animation: Animation? = null)

    fun detect(bytes: ByteArray): Format = with(bytes) {
        when {
            size >= 33 && prefix(0, pngSignature) -> Format("png")
            prefix(0, jpegSignature) -> Format("jpg")
            tag(0, "GIF87a") || tag(0, "GIF89a") -> Format("gif", animation = gif())
            tag(0, "RIFF") && tag(8, "WEBP") -> Format("webp", animation = webp())
            size >= 16 && tag(4, "ftyp") -> Format("mp4", video = true)
            prefix(0, ebmlSignature) -> Format("webm", video = true)
            else -> throw IllegalArgumentException("不支持的立绘媒体格式")
        }
    }

    private fun ByteArray.gif(): Animation {
        require(size >= 14) { "GIF 头部不完整" }
        var cursor = 13 + colorTableBytes(u8(10))
        var alpha = false
        var frames = 0
        var durationMs = 0L
        var delayMs = 100L
        fun readByte(): Int {
            require(cursor < size) { "GIF 数据不完整" }
            return u8(cursor++)
        }
        fun skip(count: Int) {
            require(count <= size - cursor) { "GIF 数据块越界" }
            cursor += count
        }
        fun skipSubBlocks() {
            while (true) {
                val count = readByte()
                if (count == 0) return
                skip(count)
            }
        }
        while (true) {
            when (readByte()) {
                0x3b -> {
                    require(frames > 0) { "GIF 缺少图像帧" }
                    return Animation(le(6, 2), le(8, 2), alpha, durationMs)
                }
                0x21 -> if (readByte() == 0xf9) {
                    require(readByte() == 4)
                    alpha = readByte() and 1 != 0 || alpha
                    delayMs = (readByte() + 256L * readByte()) * 10L
                    if (delayMs <= 10L) delayMs = 100L
                    skip(1)
                    require(readByte() == 0)
                } else skipSubBlocks()
                0x2c -> {
                    skip(8)
                    skip(colorTableBytes(readByte()))
                    require(readByte() in 2..8) { "GIF LZW 参数无效" }
                    skipSubBlocks()
                    frames++
                    durationMs += delayMs
                    delayMs = 100L
                }
                else -> throw IllegalArgumentException("GIF 数据块标记无效")
            }
        }
    }

    private fun ByteArray.webp(): Animation? {
        require(le(4, 4).toUInt().toLong() + 8L == size.toLong()) { "WebP 容器长度无效" }
        var cursor = 12
        var flags = 0
        var width = 0
        var height = 0
        var animChunk = false
        var durationMs = 0L
        while (cursor < size) {
            require(size - cursor >= 8) { "WebP 数据块头部不完整" }
            val length = le(cursor + 4, 4)
            val body = cursor + 8
            require(length in 0..size - body && (length and 1) <= size - body - length) { "WebP 数据块越界" }
            when {
                tag(cursor, "VP8X") -> {
                    require(cursor == 12 && length == 10)
                    flags = u8(body)
                    width = 1 + le(body + 4, 3)
                    height = 1 + le(body + 7, 3)
                }
                tag(cursor, "ANIM") -> {
                    require(length == 6)
                    animChunk = true
                }
                tag(cursor, "ANMF") -> {
                    require(length >= 16) { "WebP 动画帧头部不完整" }
                    durationMs += le(body + 12, 3).coerceAtLeast(1)
                }
            }
            cursor = body + length + (length and 1)
        }
        return if (animChunk || flags and 0x02 != 0) Animation(width, height, flags and 0x10 != 0, durationMs) else null
    }

    private fun colorTableBytes(flags: Int): Int = if (flags and 0x80 != 0) 3 shl ((flags and 7) + 1) else 0

    private fun ByteArray.u8(offset: Int): Int = this[offset].toInt() and 255

    private fun ByteArray.le(offset: Int, count: Int): Int =
        (0 until count).fold(0) { value, index -> value or (u8(offset + index) shl (8 * index)) }

    private fun ByteArray.tag(offset: Int, value: String): Boolean =
        size >= offset + value.length && value.indices.all { u8(offset + it) == value[it].code }

    private fun ByteArray.prefix(offset: Int, value: ByteArray): Boolean =
        size >= offset + value.size && value.indices.all { this[offset + it] == value[it] }

    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
    private val jpegSignature = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())
    private val ebmlSignature = byteArrayOf(0x1a, 0x45, 0xdf.toByte(), 0xa3.toByte())
}
