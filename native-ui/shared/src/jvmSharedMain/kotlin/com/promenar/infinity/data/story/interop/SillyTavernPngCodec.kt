package com.promenar.infinity.data.story.interop

import com.promenar.infinity.data.story.lore.StoryJson
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Inflater

object SillyTavernPngCodec {
    /** 仅探测角色卡关键字，命中即返回，不解压图像或角色卡内容，也不关闭调用方的流。 */
    fun hasCharacterCardChunk(png: InputStream): Boolean {
        val input = DataInputStream(png)
        try {
            val signature = ByteArray(SIGNATURE.size).also(input::readFully)
            if (!signature.contentEquals(SIGNATURE)) return false
            var bytes = SIGNATURE.size.toLong()
            repeat(MAX_CHUNKS) { index ->
                val length = input.readInt().toLong() and 0xffff_ffffL
                bytes += 12L + length
                if (bytes > MAX_PNG_BYTES) return false
                val typeBytes = ByteArray(4).also(input::readFully)
                val type = typeBytes.toString(Charsets.US_ASCII)
                if (!type.all { it in 'A'..'Z' || it in 'a'..'z' } || type[2] !in 'A'..'Z') return false
                if (index == 0 && type != "IHDR") return false
                if (type == "IHDR" && (index != 0 || length != 13L)) return false
                if (type == "IEND") return false

                var remaining = length + 4L
                if (type in TEXT_TYPES) {
                    val chunk = ChunkInput(input, length.toInt(), typeBytes)
                    val prefix = chunk.keywordPrefix()
                    if (prefix.lastOrNull() == 0.toByte()) {
                        val key = prefix.decodeToString(0, prefix.size - 1)
                        if (key == "ccv3" || key == "chara") return true
                    }
                    remaining = chunk.remaining + 4L
                }
                while (remaining > 0L) {
                    val skipped = input.skip(remaining)
                    if (skipped > 0L) {
                        remaining -= skipped
                    } else {
                        if (input.read() == -1) return false
                        remaining--
                    }
                }
            }
        } catch (_: IOException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        return false
    }

    fun hasCharacterCardChunk(file: File): Boolean = try {
        file.isFile && file.inputStream().use { hasCharacterCardChunk(it) }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun readCardFromPng(png: ByteArray): ImportedCharacterCard = readCardFromPng(ByteArrayInputStream(png))

    fun readCardFromPng(png: InputStream): ImportedCharacterCard {
        val candidates = mutableMapOf<String, Candidate>()
        scan(png, null) { key, type, source ->
            val previous = candidates[key]
            candidates[key] = if (previous != null) Candidate(warning = "$key 出现重复文本块。") else {
                try {
                    val expected = if (key == "ccv3") CardSpecVersion.V3 else CardSpecVersion.V2
                    val card = SillyTavernCardCodec.decode(decodeCardText(readText(type, source)))
                    require(card.specVersion == expected) { "角色卡版本与 PNG 文本键不符。" }
                    Candidate(card = card)
                } catch (e: IllegalArgumentException) {
                    Candidate(warning = "$key 无效：${e.message}")
                }
            }
        }
        val warnings = candidates.values.mapNotNull { it.warning }
        val chosen = candidates["ccv3"]?.card ?: candidates["chara"]?.card
        require(chosen != null) { warnings.joinToString(" ").ifEmpty { "PNG 没有可用的角色卡文本块。" } }
        return chosen.copy(diagnostics = ImportDiagnostics(warnings + chosen.diagnostics.warnings))
    }

    fun writeCardToPng(
        png: ByteArray,
        card: ExportableCharacterCard,
        includeSecrets: Boolean = false,
        includeAppOverrides: Boolean = false,
    ): ByteArray = ByteArrayOutputStream().also {
        writeCardToPng(ByteArrayInputStream(png), it, card, includeSecrets, includeAppOverrides)
    }.toByteArray()

    /**
     * 逐块验证并写入，不关闭调用方的流。流式写入遇到无效 PNG 或 I/O 失败时目标流可能已有前缀，
     * 调用方应以成功返回为发布条件。ByteArray 重载只会在验证成功后返回完整 PNG。
     */
    fun writeCardToPng(
        png: InputStream,
        output: OutputStream,
        card: ExportableCharacterCard,
        includeSecrets: Boolean = false,
        includeAppOverrides: Boolean = false,
    ) {
        val replacements = listOf("ccv3" to CardSpecVersion.V3, "chara" to CardSpecVersion.V2).map { (key, spec) ->
            val json = SillyTavernCardCodec.encode(card, spec, includeSecrets, includeAppOverrides)
            val encoded = Base64.getEncoder().encode(json.toByteArray(Charsets.UTF_8))
            "$key\u0000".toByteArray(Charsets.US_ASCII) + encoded
        }
        scan(png, PngOutput(output), replacements) { _, _, _ -> }
    }

    fun stripCardMetadata(png: ByteArray): ByteArray = ByteArrayOutputStream().also {
        stripCardMetadata(ByteArrayInputStream(png), it)
    }.toByteArray()

    fun stripCardMetadata(png: InputStream, output: OutputStream) {
        scan(png, PngOutput(output)) { _, _, _ -> }
    }

    private fun scan(
        png: InputStream,
        output: PngOutput?,
        replacements: List<ByteArray> = emptyList(),
        onCard: (String, String, ChunkInput) -> Unit,
    ) {
        val input = DataInputStream(png.buffered())
        val scratch = ByteArray(8192)
        try {
            val signature = ByteArray(SIGNATURE.size).also(input::readFully)
            require(signature.contentEquals(SIGNATURE)) { "PNG 签名无效。" }
            output?.signature(signature)
            var bytes = SIGNATURE.size.toLong()
            var chunks = 0
            var header: ImageHeader? = null
            var paletteSize = 0
            var dataStarted = false
            var dataClosed = false
            var transparencySeen = false
            var scanlines: Scanlines? = null
            Zlib("PNG 图像数据").use { imageData ->
                while (true) {
                    require(++chunks <= MAX_CHUNKS) { "PNG 块数超过 2048。" }
                    val length = input.readInt().toLong() and 0xffff_ffffL
                    bytes += 12 + length
                    require(bytes <= MAX_PNG_BYTES) { "PNG 大小超过 32 MiB。" }
                    val typeBytes = ByteArray(4).also(input::readFully)
                    val type = typeBytes.toString(Charsets.US_ASCII)
                    require(type.all { it in 'A'..'Z' || it in 'a'..'z' } && type[2] in 'A'..'Z') {
                        "PNG 块类型无效。"
                    }
                    require(chunks != 1 || type == "IHDR") { "PNG 的首块须为 IHDR。" }
                    if (dataStarted && type != "IDAT") dataClosed = true

                    val chunk = ChunkInput(input, length.toInt(), typeBytes)
                    val prefix = when (type) {
                        "IHDR" -> {
                            require(chunks == 1 && length == 13L) { "PNG 的 IHDR 位置或长度无效。" }
                            chunk.exact(13).also { header = ImageHeader.parse(it) }
                        }
                        "PLTE" -> {
                            val info = requireNotNull(header)
                            require(!dataStarted && !transparencySeen && paletteSize == 0 && info.color !in listOf(0, 4) &&
                                length in 3L..768L && length % 3L == 0L) { "PNG 调色板无效。" }
                            paletteSize = length.toInt() / 3
                            require(info.color != 3 || paletteSize <= (1 shl info.depth)) { "PNG 调色板超出索引位深。" }
                            EMPTY_BYTES
                        }
                        "tRNS" -> {
                            val color = requireNotNull(header).color
                            val validLength = when (color) {
                                0 -> length == 2L
                                2 -> length == 6L
                                3 -> length in 1L..paletteSize.toLong()
                                else -> false
                            }
                            require(!dataStarted && !transparencySeen && validLength) { "PNG 透明度块无效。" }
                            transparencySeen = true
                            EMPTY_BYTES
                        }
                        "IDAT" -> {
                            require(!dataClosed && (header?.color != 3 || paletteSize != 0)) { "PNG 图像数据块位置无效。" }
                            if (!dataStarted) scanlines = Scanlines(requireNotNull(header), paletteSize)
                            dataStarted = true
                            EMPTY_BYTES
                        }
                        "IEND" -> {
                            require(dataStarted && length == 0L) { "PNG 缺少图像数据或 IEND 长度无效。" }
                            require(imageData.finished && scanlines?.finished == true) { "PNG 图像数据不完整。" }
                            val crc = chunk.checkCrc()
                            require(input.read() == -1) { "PNG 的 IEND 后存在多余数据。" }
                            if (output != null) {
                                replacements.forEach(output::text)
                                output.begin(0, typeBytes)
                                output.end(crc)
                            }
                            return
                        }
                        "tEXt", "zTXt", "iTXt" -> chunk.keywordPrefix()
                        else -> {
                            require(type[0] in 'a'..'z') { "PNG 含有无法识别的关键块。" }
                            EMPTY_BYTES
                        }
                    }
                    val key = if (type in TEXT_TYPES && prefix.lastOrNull() == 0.toByte()) {
                        prefix.decodeToString(0, prefix.size - 1)
                    } else null
                    val isCard = key == "ccv3" || key == "chara"
                    val sink = output.takeUnless { isCard }
                    sink?.begin(length.toInt(), typeBytes)
                    sink?.write(prefix, prefix.size)
                    if (isCard) onCard(requireNotNull(key), type, chunk)
                    while (chunk.remaining > 0) {
                        val count = chunk.read(scratch)
                        if (type == "IDAT") imageData.feed(scratch, count, requireNotNull(scanlines)::accept)
                        sink?.write(scratch, count)
                    }
                    val crc = chunk.checkCrc()
                    sink?.end(crc)
                }
            }
        } catch (_: EOFException) {
            throw IllegalArgumentException("PNG 在块结束前被截断。")
        }
    }

    private fun readText(type: String, chunk: ChunkInput): ByteArray = when (type) {
        "tEXt" -> readPayload(chunk, false, MAX_TEXT_BYTES)
        "zTXt" -> {
            require(chunk.read() == 0) { "zTXt 压缩方法无效。" }
            readPayload(chunk, true, MAX_TEXT_BYTES)
        }
        else -> {
            val flag = chunk.read()
            require(flag in 0..1 && chunk.read() == 0) { "iTXt 压缩标志或方法无效。" }
            val language = chunk.terminated(MAX_TEXT_BYTES)
            require(validLanguage(language)) { "iTXt 语言标签无效。" }
            val translated = chunk.terminated(MAX_TEXT_BYTES - language.size)
            StoryJson.decodeUtf8(translated)
            val payload = readPayload(chunk, flag == 1, MAX_TEXT_BYTES - language.size - translated.size)
            StoryJson.decodeUtf8(payload)
            payload
        }
    }

    private fun validLanguage(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        var subtagSize = 0
        var first = true
        for (byte in bytes) {
            when (val char = byte.toInt().toChar()) {
                '-' -> {
                    if (subtagSize !in 1..8) return false
                    subtagSize = 0
                    first = false
                }
                in 'A'..'Z', in 'a'..'z' -> subtagSize++
                in '0'..'9' -> if (first) return false else subtagSize++
                else -> return false
            }
            if (subtagSize > 8) return false
        }
        return subtagSize in 1..8
    }

    private fun readPayload(chunk: ChunkInput, compressed: Boolean, limit: Int): ByteArray {
        if (!compressed) {
            require(chunk.remaining <= limit) { "角色卡文本大小超过 2 MiB。" }
            return chunk.exact(chunk.remaining)
        }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        Zlib("角色卡文本").use { zlib ->
            while (chunk.remaining > 0) {
                val count = chunk.read(buffer)
                zlib.feed(buffer, count) { data, written ->
                    require(written <= limit - output.size()) { "角色卡文本解压后大小超过 2 MiB。" }
                    output.write(data, 0, written)
                }
            }
            require(zlib.finished) { "角色卡压缩文本被截断。" }
        }
        return output.toByteArray()
    }

    private fun decodeCardText(text: ByteArray): String {
        val last = text.lastIndex
        val padding = when {
            last < 0 || text[last] != '='.code.toByte() -> 0
            last > 0 && text[last - 1] == '='.code.toByte() -> 2
            else -> 1
        }
        require((text.size - padding).toLong() * 6 / 8 <= StoryJson.MAX_BYTES) { "Base64 解码后的 JSON 大小超过 1 MiB。" }
        val json = try {
            Base64.getDecoder().decode(text)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("角色卡文本不是有效的 Base64。")
        }
        return StoryJson.decodeUtf8(json)
    }

    private data class Candidate(val card: ImportedCharacterCard? = null, val warning: String? = null)

    private class ChunkInput(private val input: DataInputStream, length: Int, type: ByteArray) {
        var remaining: Int = length
            private set
        private val crc = CRC32().apply { update(type) }

        fun read(): Int {
            if (remaining == 0) return -1
            val byte = input.readUnsignedByte()
            remaining--
            crc.update(byte)
            return byte
        }

        fun read(buffer: ByteArray): Int {
            val count = minOf(remaining, buffer.size)
            input.readFully(buffer, 0, count)
            remaining -= count
            crc.update(buffer, 0, count)
            return count
        }

        fun exact(length: Int): ByteArray {
            require(length <= remaining)
            return ByteArray(length).also { read(it) }
        }

        fun keywordPrefix(): ByteArray {
            val prefix = ByteArrayOutputStream(80)
            repeat(minOf(remaining, 80)) {
                val byte = read()
                prefix.write(byte)
                if (byte == 0) return prefix.toByteArray()
            }
            return prefix.toByteArray()
        }

        fun terminated(maxBytes: Int): ByteArray {
            val bytes = ByteArrayOutputStream()
            while (remaining > 0) {
                val byte = read()
                if (byte == 0) return bytes.toByteArray()
                require(bytes.size() < maxBytes) { "iTXt 文本头大小超过 2 MiB。" }
                bytes.write(byte)
            }
            throw IllegalArgumentException("iTXt 缺少 NUL 分隔符。")
        }

        fun checkCrc(): Int {
            check(remaining == 0)
            val actual = input.readInt()
            require(crc.value.toInt() == actual) { "PNG 块的 CRC32 校验失败。" }
            return actual
        }
    }

    private class PngOutput(output: OutputStream) {
        private val data = DataOutputStream(output)
        private var bytes = SIGNATURE.size.toLong()
        private var chunks = 0

        fun signature(signature: ByteArray) = data.write(signature)

        fun begin(length: Int, type: ByteArray) {
            bytes += 12L + length
            require(++chunks <= MAX_CHUNKS && bytes <= MAX_PNG_BYTES) { "重封包后的 PNG 超出大小或块数限制。" }
            data.writeInt(length)
            data.write(type)
        }

        fun write(buffer: ByteArray, length: Int) = data.write(buffer, 0, length)
        fun end(crc: Int) = data.writeInt(crc)

        fun text(payload: ByteArray) {
            val type = "tEXt".toByteArray(Charsets.US_ASCII)
            begin(payload.size, type)
            write(payload, payload.size)
            end(CRC32().apply { update(type); update(payload) }.value.toInt())
        }
    }

    private class Zlib(private val name: String) : AutoCloseable {
        private val inflater = Inflater()
        private val buffer = ByteArray(8192)
        val finished: Boolean get() = inflater.finished()

        fun feed(data: ByteArray, size: Int, receive: (ByteArray, Int) -> Unit) {
            if (size == 0) return
            require(!finished) { "$name 的压缩流之后存在多余数据。" }
            inflater.setInput(data, 0, size)
            while (true) {
                val count = try {
                    inflater.inflate(buffer)
                } catch (_: DataFormatException) {
                    throw IllegalArgumentException("$name 的 zlib 数据无效。")
                }
                if (count > 0) receive(buffer, count)
                if (finished) {
                    require(inflater.remaining == 0) { "$name 的压缩流之后存在多余数据。" }
                    return
                }
                require(!inflater.needsDictionary()) { "$name 不允许预置压缩字典。" }
                if (count == 0) {
                    require(inflater.needsInput()) { "$name 的 zlib 数据停滞。" }
                    return
                }
            }
        }

        override fun close() = inflater.end()
    }

    private data class ImageHeader(val width: Int, val height: Int, val depth: Int, val color: Int, val interlaced: Boolean) {
        val bitsPerPixel: Int get() = depth * when (color) {
            2 -> 3
            4 -> 2
            6 -> 4
            else -> 1
        }

        companion object {
            fun parse(bytes: ByteArray): ImageHeader = DataInputStream(ByteArrayInputStream(bytes)).let { input ->
                val width = input.readInt()
                val height = input.readInt()
                val depth = input.readUnsignedByte()
                val color = input.readUnsignedByte()
                val compression = input.readUnsignedByte()
                val filter = input.readUnsignedByte()
                val interlace = input.readUnsignedByte()
                val validDepth = when (color) {
                    0 -> depth in listOf(1, 2, 4, 8, 16)
                    2, 4, 6 -> depth == 8 || depth == 16
                    3 -> depth in listOf(1, 2, 4, 8)
                    else -> false
                }
                require(width > 0 && height > 0 && width.toLong() * height <= 40_960_000L &&
                    validDepth && compression == 0 && filter == 0 && interlace in 0..1) { "PNG 的 IHDR 参数或像素数无效。" }
                ImageHeader(width, height, depth, color, interlace == 1)
            }
        }
    }

    private class Scanlines(header: ImageHeader, paletteSize: Int) {
        private data class Pass(val x: Int, val y: Int, val dx: Int, val dy: Int)
        private data class Rows(val width: Int, val count: Int, val bytes: Int)

        private val passes = (if (header.interlaced) ADAM7 else listOf(Pass(0, 0, 1, 1))).mapNotNull { pass ->
            val width = (header.width - pass.x + pass.dx - 1) / pass.dx
            val height = (header.height - pass.y + pass.dy - 1) / pass.dy
            if (width > 0 && height > 0) Rows(width, height, ((width.toLong() * header.bitsPerPixel + 7) / 8).toInt()) else null
        }
        private var pass = 0
        private var row = 0
        private var bytesLeft = 0
        private val indexed = if (header.color == 3 && paletteSize < (1 shl header.depth)) {
            PaletteValidation(header.depth, paletteSize)
        } else null
        val finished: Boolean get() = pass == passes.size

        fun accept(data: ByteArray, count: Int) {
            var offset = 0
            while (offset < count) {
                require(!finished) { "PNG 解压后的图像数据超出 IHDR 声明。" }
                if (bytesLeft == 0) {
                    val filter = data[offset++].toInt()
                    require(filter in 0..4) { "PNG 行过滤器无效。" }
                    val rows = passes[pass]
                    bytesLeft = rows.bytes
                    indexed?.beginRow(filter, rows.width, rows.bytes, rows.count > 1)
                }
                val consumed = minOf(bytesLeft, count - offset)
                indexed?.validate(data, offset, consumed)
                bytesLeft -= consumed
                offset += consumed
                if (bytesLeft == 0 && ++row == passes[pass].count) {
                    pass++
                    row = 0
                    indexed?.endPass()
                }
            }
        }

        companion object {
            private val ADAM7 = listOf(
                Pass(0, 0, 8, 8), Pass(4, 0, 8, 8), Pass(0, 4, 4, 8), Pass(2, 0, 4, 4),
                Pass(0, 2, 2, 4), Pass(1, 0, 2, 2), Pass(0, 1, 1, 2),
            )
        }
    }

    /** 索引色逐行还原像素，只保存一行压缩前的索引字节。 */
    private class PaletteValidation(private val depth: Int, private val paletteSize: Int) {
        private val pixelsPerByte = 8 / depth
        private val mask = (1 shl depth) - 1
        private var priorRow: ByteArray? = null
        private var position = 0
        private var width = 0
        private var filter = 0
        private var left = 0
        private var upperLeft = 0

        fun beginRow(filter: Int, width: Int, bytes: Int, multipleRows: Boolean) {
            if (multipleRows && priorRow == null) priorRow = ByteArray(bytes)
            this.filter = filter
            this.width = width
            position = 0
            left = 0
            upperLeft = 0
        }

        fun validate(data: ByteArray, start: Int, length: Int) {
            val previous = priorRow
            for (index in start until start + length) {
                val above = (previous?.get(position)?.toInt() ?: 0) and 255
                val predictor = when (filter) {
                    1 -> left
                    2 -> above
                    3 -> (left + above) / 2
                    4 -> paeth(left, above, upperLeft)
                    else -> 0
                }
                val sample = (data[index].toInt() + predictor) and 255
                val pixels = minOf(pixelsPerByte, width - position * pixelsPerByte)
                for (pixel in 0 until pixels) {
                    val shift = 8 - (pixel + 1) * depth
                    require(((sample ushr shift) and mask) < paletteSize) { "PNG 像素引用了不存在的调色板索引。" }
                }
                previous?.set(position, sample.toByte())
                position++
                upperLeft = above
                left = sample
            }
        }

        fun endPass() {
            priorRow = null
        }

        private fun paeth(left: Int, above: Int, upperLeft: Int): Int {
            val estimate = left + above - upperLeft
            val dl = kotlin.math.abs(estimate - left)
            val da = kotlin.math.abs(estimate - above)
            val dul = kotlin.math.abs(estimate - upperLeft)
            return when {
                dl <= da && dl <= dul -> left
                da <= dul -> above
                else -> upperLeft
            }
        }
    }

    private val SIGNATURE = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
    private val EMPTY_BYTES = ByteArray(0)
    private val TEXT_TYPES = setOf("tEXt", "zTXt", "iTXt")
    private const val MAX_PNG_BYTES = 32L shl 20
    private const val MAX_CHUNKS = 2048
    private const val MAX_TEXT_BYTES = 2 shl 20
}
