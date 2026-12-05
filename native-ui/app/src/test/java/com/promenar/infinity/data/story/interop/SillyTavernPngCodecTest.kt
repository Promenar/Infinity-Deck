package com.promenar.infinity.data.story.interop

import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SillyTavernPngCodecTest {
    @Test fun `读取独立构造的V2 tEXt 和V3 iTXt zTXt 金样`() {
        val v2 = text("chara", card("2", "青羽"))
        assertEquals("青羽", codec.readCardFromPng(png(v2)).card.name)
        for (block in listOf(
            text("ccv3", card("3", "旅人")),
            international("ccv3", card("3", "旅人"), false),
            international("ccv3", card("3", "旅人"), true),
            chunk("zTXt", "ccv3\u0000\u0000".toByteArray() + deflate(card("3", "旅人"))),
        )) {
            val result = codec.readCardFromPng(png(v2, block))
            assertEquals(CardSpecVersion.V3, result.specVersion)
            assertEquals("旅人", result.card.name)
        }
    }

    @Test fun `损坏或同名重复的V3回退V2并带诊断`() {
        val v2 = text("chara", card("2", "可用"))
        val validV3 = text("ccv3", card("3", "新卡"))
        for (blocks in listOf(
            listOf(text("ccv3", "%%%".toByteArray())),
            listOf(validV3, validV3),
            listOf(text("ccv3", card("2", "错版本"))),
            listOf(chunk("iTXt", "ccv3\u0000\u0002\u0000en\u0000name\u0000".toByteArray() + card("3", "错误"))),
            listOf(chunk("iTXt", "ccv3\u0000\u0000\u0000en\u0000".toByteArray() + byteArrayOf(0xc0.toByte(), 0) + card("3", "译名无效"))),
            listOf(chunk("iTXt", "ccv3\u0000\u0000\u0000en US\u0000name\u0000".toByteArray() + card("3", "语言无效"))),
        )) {
            val result = codec.readCardFromPng(png(v2, *blocks.toTypedArray()))
            assertEquals("可用", result.card.name)
            assertTrue(result.diagnostics.warnings.any { "ccv3" in it })
        }
        assertThrows(IllegalArgumentException::class.java) { codec.readCardFromPng(png(v2, v2)) }
        val result = codec.readCardFromPng(png(v2, v2, validV3))
        assertEquals("新卡", result.card.name)
        assertTrue(result.diagnostics.warnings.any { "chara" in it })
    }

    @Test fun `PNG签名 CRC 无符号长度和图像分块顺序均校验`() {
        val good = png(text("chara", card("2", "旧卡")))
        val badCrc = good.copyOf().apply { this[lastIndex] = 1 }
        val unsignedLength = good.copyOf().apply { this[8] = 0x80.toByte() }
        val badSignature = good.copyOf().apply { this[0] = 0 }
        val noIdat = signature + header() + chunk("IEND", byteArrayOf())
        val badIdat = signature + header() + chunk("IDAT", deflate(byteArrayOf(5, 0))) + chunk("IEND", byteArrayOf())
        val oversized = signature + header(6401, 6400) + image + chunk("IEND", byteArrayOf())
        val split = signature + header() + image + text("Title", "标题".toByteArray()) + image + chunk("IEND", byteArrayOf())
        for (invalid in listOf(badCrc, unsignedLength, badSignature, noIdat, badIdat, oversized, split, good + 0.toByte(), good.dropLast(1).toByteArray())) {
            assertThrows(IllegalArgumentException::class.java) { codec.stripCardMetadata(invalid) }
        }
    }

    @Test fun `验证索引色的实际调色板范围和分块里的Adam7扫描行`() {
        val palette = chunk("PLTE", byteArrayOf(0, 0, 0, -1, -1, -1))
        val end = chunk("IEND", byteArrayOf())
        fun indexed(vararg rows: Byte): ByteArray =
            signature + header(2, 2, color = 3) + palette + chunk("IDAT", deflate(rows)) + end
        val valid = indexed(1, 1, -1, 2, 0, 1)
        val invalid = indexed(1, 1, 1, 2, 0, 1)
        assertArrayEquals(valid, codec.stripCardMetadata(valid))
        assertThrows(IllegalArgumentException::class.java) { codec.stripCardMetadata(invalid) }

        val data = deflate(byteArrayOf(0, 1, 0, 3, 0, 7, 9, 0, 2, 0, 8, 0, 4, 5, 6))
        val interlaced = signature + header(3, 3, interlaced = true) +
            chunk("IDAT", data.copyOfRange(0, 4)) + chunk("IDAT", data.copyOfRange(4, data.size)) + end
        assertArrayEquals(interlaced, codec.stripCardMetadata(interlaced))
    }

    @Test fun `受限解压和Base64超限只使目标键失效`() {
        val v2 = text("chara", card("2", "回退"))
        val bomb = chunk("zTXt", "ccv3\u0000\u0000".toByteArray() + deflate(ByteArray((2 shl 20) + 1) { 'A'.code.toByte() }))
        val base64 = text("ccv3", Base64.getEncoder().encode(ByteArray((1 shl 20) + 1)))
        for (invalid in listOf(bomb, base64)) {
            val result = codec.readCardFromPng(png(invalid, v2))
            assertEquals("回退", result.card.name)
            assertTrue(result.diagnostics.warnings.any { "大小" in it })
        }
    }

    @Test fun `PNG重封包保留其他块 剥离全部角色元数据且默认不包含私密设定`() {
        val foreign = chunk("zTXt", "Comment\u0000\u0000".toByteArray() + deflate("author".toByteArray()))
        val base = png(foreign)
        val input = png(text("chara", card("2", "旧卡")), foreign, international("ccv3", card("3", "还旧"), true))
        val output = ByteArrayOutputStream()
        val book = Lorebook(listOf(LorebookEntry("secret", content = "私密档案", visibleRoles = listOf("GM"))))
        val card = ExportableCharacterCard("新卡", characterBook = book, secretNotes = "密文")
        codec.writeCardToPng(ByteArrayInputStream(input), output, card)
        val exported = output.toByteArray()
        val parsed = codec.readCardFromPng(exported)
        assertEquals(CardSpecVersion.V3, parsed.specVersion)
        assertEquals("新卡", parsed.card.name)
        assertNull(parsed.card.secretNotes)
        assertEquals(emptyList<LorebookEntry>(), parsed.card.characterBook?.entries)
        val withSecrets = codec.writeCardToPng(input, card, includeSecrets = true)
        assertEquals(book, codec.readCardFromPng(withSecrets).card.characterBook)
        val withoutV3 = removeTestChunk(exported, "ccv3")
        assertEquals(CardSpecVersion.V2, codec.readCardFromPng(withoutV3).specVersion)
        assertNull(codec.readCardFromPng(withoutV3).card.secretNotes)
        assertEquals(emptyList<LorebookEntry>(), codec.readCardFromPng(withoutV3).card.characterBook?.entries)
        assertArrayEquals(base, codec.stripCardMetadata(exported))
        assertArrayEquals(base, codec.stripCardMetadata(input))
        assertThrows(IllegalArgumentException::class.java) { codec.readCardFromPng(base) }
    }

    @Test fun `块数与整文件字节上限严格执行`() {
        val filler = text("Title", byteArrayOf())
        assertArrayEquals(png(*Array(2045) { filler }), codec.stripCardMetadata(png(*Array(2045) { filler })))
        assertThrows(IllegalArgumentException::class.java) { codec.stripCardMetadata(png(*Array(2046) { filler })) }
        val announced = byteArrayOf(2, 0, 0, 0, 't'.code.toByte(), 'E'.code.toByte(), 'X'.code.toByte(), 't'.code.toByte())
        assertThrows(IllegalArgumentException::class.java) { codec.stripCardMetadata(signature + header() + announced) }
    }

    private fun removeTestChunk(png: ByteArray, keyword: String): ByteArray {
        val buffer = java.nio.ByteBuffer.wrap(png).apply { position(8) }
        while (buffer.hasRemaining()) {
            val start = buffer.position()
            val length = buffer.getInt()
            val kind = buffer.getInt()
            if (kind == 0x74455874 && String(png, buffer.position(), length).startsWith("$keyword\u0000")) {
                return png.copyOfRange(0, start) + png.copyOfRange(start + length + 12, png.size)
            }
            buffer.position(start + length + 12)
        }
        error("缺少测试目标块")
    }

    private fun png(vararg metadata: ByteArray) = signature + header() + metadata.fold(ByteArray(0), ByteArray::plus) + image + chunk("IEND", byteArrayOf())
    private fun header(w: Int = 1, h: Int = 1, color: Byte = 0, interlaced: Boolean = false) = chunk("IHDR", bytes {
        writeInt(w)
        writeInt(h)
        write(byteArrayOf(8, color, 0, 0, if (interlaced) 1 else 0))
    })
    private fun text(key: String, payload: ByteArray) = chunk("tEXt", "$key\u0000".toByteArray() + payload)
    private fun international(key: String, payload: ByteArray, compressed: Boolean): ByteArray {
        val value = if (compressed) deflate(payload) else payload
        return chunk("iTXt", "$key\u0000".toByteArray() + byteArrayOf(if (compressed) 1 else 0, 0) + "zh-Hans\u0000译名\u0000".toByteArray() + value)
    }

    private fun card(version: String, name: String) = Base64.getEncoder().encode(
        """{"spec":"chara_card_v$version","spec_version":"$version.0","data":{"name":"$name"}}""".toByteArray(),
    )
    private fun chunk(kind: String, data: ByteArray) = bytes {
        val checked = kind.toByteArray() + data
        writeInt(data.size)
        write(checked)
        writeInt(CRC32().apply { update(checked) }.value.toInt())
    }

    private fun deflate(bytes: ByteArray) = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(bytes) } }.toByteArray()
    private fun bytes(write: DataOutputStream.() -> Unit) = ByteArrayOutputStream().also { DataOutputStream(it).use(write) }.toByteArray()
    private val signature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
    private val image = chunk("IDAT", deflate(byteArrayOf(0, 42)))
    private val codec = SillyTavernPngCodec
}
