package com.promenar.infinity.data.backup.voice

import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.file.Path

/**
 * 解压前逐项核对 ZIP 中央目录与本地条目头。
 *
 * `java.util.zip` 不暴露 Unix 节点类型，因此直接读取外部属性与 ASi Unix 扩展字段拒绝符号链接；
 * 同时拒绝重复路径、加密条目、多卷归档、ZIP64 与中央目录 / 本地头不一致的归档。
 */
internal object VoiceZipGuard {
    private const val EOCD_SIGNATURE = 0x06054b50L
    private const val CENTRAL_SIGNATURE = 0x02014b50L
    private const val LOCAL_SIGNATURE = 0x04034b50L
    private const val EOCD_SIZE = 22
    private const val CENTRAL_HEADER_SIZE = 46
    private const val LOCAL_HEADER_SIZE = 30
    private const val MAX_COMMENT = 0xffff
    private const val MAX_CENTRAL_BYTES = 16L * 1024 * 1024
    private const val ASI_UNIX_EXTRA = 0x756e
    private const val TYPE_MASK = 0xf000
    private const val TYPE_REGULAR = 0x8000
    private const val TYPE_SYMLINK = 0xa000

    /** 返回中央目录中的全部条目名；任一检查失败即抛出 [VoiceBackupException]。 */
    fun inspect(path: Path, maxEntries: Int): Set<String> = RandomAccessFile(path.toFile(), "r").use { file ->
        val length = file.length()
        if (length < EOCD_SIZE || length >= Int.MAX_VALUE) throw invalid("ZIP 归档大小无效")
        val tailSize = minOf(length, (EOCD_SIZE + MAX_COMMENT).toLong()).toInt()
        val tail = ByteArray(tailSize)
        file.seek(length - tailSize)
        file.readFully(tail)
        var eocd = -1
        for (offset in tailSize - EOCD_SIZE downTo 0) {
            if (u32(tail, offset) == EOCD_SIGNATURE && offset + EOCD_SIZE + u16(tail, offset + 20) == tailSize) {
                eocd = offset
                break
            }
        }
        if (eocd < 0) throw invalid("ZIP 中央目录缺失")
        val count = u16(tail, eocd + 10)
        val centralSize = u32(tail, eocd + 12)
        val centralOffset = u32(tail, eocd + 16)
        val eocdOffset = length - tailSize + eocd
        if (u16(tail, eocd + 4) != 0 || u16(tail, eocd + 6) != 0 || u16(tail, eocd + 8) != count ||
            count > maxEntries + 1 || centralOffset + centralSize != eocdOffset || centralSize > MAX_CENTRAL_BYTES
        ) {
            throw invalid("ZIP 中央目录结构无效或条目过多")
        }
        val central = ByteArray(centralSize.toInt())
        file.seek(centralOffset)
        file.readFully(central)

        val names = LinkedHashSet<String>()
        val localOffsets = HashSet<Long>()
        var offset = 0
        repeat(count) {
            if (offset + CENTRAL_HEADER_SIZE > central.size || u32(central, offset) != CENTRAL_SIGNATURE) {
                throw invalid("ZIP 中央目录条目无效")
            }
            val flags = u16(central, offset + 8)
            val nameSize = u16(central, offset + 28)
            val extraSize = u16(central, offset + 30)
            val commentSize = u16(central, offset + 32)
            val external = u32(central, offset + 38)
            val local = u32(central, offset + 42)
            val next = offset + CENTRAL_HEADER_SIZE + nameSize + extraSize + commentSize
            if (next > central.size || u16(central, offset + 34) != 0) throw invalid("ZIP 中央目录条目越界")
            if ((flags and 0x0001) != 0) throw invalid("归档包含加密条目")
            val mode = ((external ushr 16) and TYPE_MASK.toLong()).toInt()
            if (mode != 0 && mode != TYPE_REGULAR) throw unsafe("归档包含符号链接或非普通文件条目")
            val nameStart = offset + CENTRAL_HEADER_SIZE
            val nameBytes = central.copyOfRange(nameStart, nameStart + nameSize)
            val name = decodeName(nameBytes)
            if (!names.add(name)) throw invalid("归档包含重复路径")
            checkExtra(central, nameStart + nameSize, extraSize)

            if (local + LOCAL_HEADER_SIZE > centralOffset || !localOffsets.add(local)) throw invalid("ZIP 本地条目头无效")
            val header = ByteArray(LOCAL_HEADER_SIZE)
            file.seek(local)
            file.readFully(header)
            if (u32(header, 0) != LOCAL_SIGNATURE) throw invalid("ZIP 本地条目头无效")
            val localNameSize = u16(header, 26)
            val localExtraSize = u16(header, 28)
            if (localNameSize != nameSize || local + LOCAL_HEADER_SIZE + localNameSize + localExtraSize > centralOffset) {
                throw invalid("ZIP 本地条目与中央目录不一致")
            }
            val localTail = ByteArray(localNameSize + localExtraSize)
            file.readFully(localTail)
            if (!localTail.copyOfRange(0, localNameSize).contentEquals(nameBytes)) {
                throw invalid("ZIP 本地条目与中央目录路径不一致")
            }
            // ASi Unix 扩展可在未设置外部属性时携带符号链接类型。
            checkExtra(localTail, localNameSize, localExtraSize)
            offset = next
        }
        if (offset != central.size) throw invalid("ZIP 中央目录长度不一致")
        names
    }

    private fun checkExtra(bytes: ByteArray, start: Int, size: Int) {
        var position = start
        val end = start + size
        while (position < end) {
            if (position + 4 > end) throw invalid("ZIP 扩展属性无效")
            val id = u16(bytes, position)
            val length = u16(bytes, position + 2)
            if (position + 4 + length > end) throw invalid("ZIP 扩展属性越界")
            if (id == ASI_UNIX_EXTRA && length >= 6 && (u16(bytes, position + 8) and TYPE_MASK) == TYPE_SYMLINK) {
                throw unsafe("归档包含符号链接条目")
            }
            position += 4 + length
        }
    }

    private fun decodeName(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (error: CharacterCodingException) {
        throw VoiceBackupException(VoiceBackupError.UNSAFE_ENTRY, "归档条目名不是合法 UTF-8", error)
    }

    private fun u16(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 2 > bytes.size) throw invalid("ZIP 结构越界")
        return (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)
    }

    private fun u32(bytes: ByteArray, offset: Int): Long =
        u16(bytes, offset).toLong() or (u16(bytes, offset + 2).toLong() shl 16)

    private fun invalid(message: String) = VoiceBackupException(VoiceBackupError.INVALID_ARCHIVE, message)

    private fun unsafe(message: String) = VoiceBackupException(VoiceBackupError.UNSAFE_ENTRY, message)
}
