package com.promenar.infinity.data.backup

import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.READ
import java.nio.file.Path

/** 行偏移索引驻留内存，文本载荷只在访问当前行时解码。 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
internal class BackupDatabaseRows private constructor(private val rows: List<Row>) : AbstractList<JsonObject>() {
    private data class Row(val path: Path, val offset: Long, val length: Int)
    override val size get() = rows.size
    override fun get(index: Int): JsonObject {
        val row = rows[index]
        return readAt(row) { input -> Json.decodeFromStream(BackupStreams.limited(input, row.length.toLong())) }
    }

    private fun <T> readAt(row: Row, read: (DataInputStream) -> T): T =
        FileChannel.open(row.path, READ, NOFOLLOW_LINKS).use { channel ->
            channel.position(row.offset)
            read(DataInputStream(Channels.newInputStream(channel)))
        }

    override fun iterator(): Iterator<JsonObject> = object : Iterator<JsonObject> {
        private var index = 0
        private var windowEnd = 0
        private var windowOffset = 0L
        private var buffer = ByteArray(0)

        override fun hasNext(): Boolean = index < size

        override fun next(): JsonObject {
            if (!hasNext()) throw NoSuchElementException()
            val row = rows[index]
            if (row.length > SHARD_BYTES) return get(index++)
            if (index >= windowEnd) {
                windowOffset = row.offset
                windowEnd = index + 1
                while (windowEnd < size) {
                    val next = rows[windowEnd]
                    if (next.path != row.path || next.offset + next.length - windowOffset > SHARD_BYTES) break
                    windowEnd++
                }
                val last = rows[windowEnd - 1]
                val length = (last.offset + last.length - windowOffset).toInt()
                if (buffer.size < length) buffer = ByteArray(minOf(SHARD_BYTES, maxOf(length, buffer.size * 2)))
                readAt(row) { it.readFully(buffer, 0, length) }
            }
            index++
            // 每次只解码当前行。按分片读取后关闭句柄，调用方提前停止也不会留下打开的文件。
            return Json.decodeFromStream(ByteArrayInputStream(buffer, (row.offset - windowOffset).toInt(), row.length))
        }
    }

    companion object {
        private const val SHARD_BYTES = 1024 * 1024

        fun read(blobs: List<BackupBlob>): BackupDatabaseRows {
            val rows = mutableListOf<Row>()
            blobs.forEach { blob ->
                val path = (blob as? BackupBlob.File)?.path ?: throw BackupValidationException("数据库行必须来自暂存文件")
                blob.open().use { input ->
                    val buffer = ByteArray(BackupStreams.BUFFER_BYTES)
                    var offset = 0L
                    var start = 0L
                    try {
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            for (index in 0 until count) {
                                if (buffer[index] == 10.toByte()) {
                                    val length = offset + index - start
                                    if (length <= 0 || length > BackupPackageLimits.MAX_ENTRY_BYTES) throw BackupValidationException("数据库行长度无效")
                                    rows += Row(path, start, length.toInt())
                                    start = offset + index + 1
                                }
                            }
                            offset += count
                        }
                        if (offset != start) throw BackupValidationException("数据库行未完整结束")
                    } finally { buffer.fill(0) }
                }
            }
            return BackupDatabaseRows(rows)
        }
        fun join(shards: Iterable<BackupDatabaseRows>): BackupDatabaseRows =
            BackupDatabaseRows(shards.flatMap { it.rows })

        fun write(
            rows: Sequence<JsonObject>,
            directory: Path,
            table: String,
            layer: BackupLayer,
            reserve: (Long) -> Unit = {},
        ): List<BackupSourceEntry> = writePartitioned(rows, directory, table, listOf(layer), reserve) { layer }

        fun writePartitioned(
            rows: Sequence<JsonObject>,
            directory: Path,
            table: String,
            layers: Collection<BackupLayer>,
            reserve: (Long) -> Unit = {},
            layerOf: (JsonObject) -> BackupLayer?,
        ): List<BackupSourceEntry> {
            val writers = layers.associateWith { RowWriter(directory, table, it) }
            var writeFailure: Throwable? = null
            try {
                // 空表也写出分片，接收端据此区分空表和缺失的表。
                rows.forEach { row ->
                    writers[layerOf(row)]?.let { writer ->
                        val bytes = row.toString().encodeToByteArray()
                        try {
                            val size = bytes.size + 1L
                            if (size > BackupPackageLimits.MAX_ENTRY_BYTES) throw BackupValidationException(
                                "数据库单行超过条目上限", reason = BackupFailureReason.CAPACITY_EXCEEDED,
                            )
                            reserve(size)
                            writer.write(bytes)
                        } finally { bytes.fill(0) }
                    }
                }
                return writers.values.flatMap { it.entries() }
            } catch (error: Throwable) {
                writeFailure = error
                throw error
            } finally {
                var failure = writeFailure
                writers.values.forEach { writer ->
                    try { writer.close() } catch (error: Throwable) {
                        if (failure == null) failure = error else failure?.addSuppressed(error)
                    }
                }
                if (writeFailure == null) failure?.let { throw it }
            }
        }

        private class RowWriter(private val directory: Path, private val table: String, private val layer: BackupLayer) {
            private val entries = mutableListOf<BackupSourceEntry>()
            private var output: OutputStream? = null
            private var size = 0L

            private fun newShard(reserve: Long) {
                output?.close()
                BackupStreams.requireSpace(directory, reserve)
                val path = Files.createTempFile(directory, "rows-", ".jsonl")
                val subpath = layer.ordinal.toString() + entries.size.toString().padStart(5, '0')
                entries += BackupSourceEntry("database/$table/$subpath.jsonl", layer, BackupBlob.File(path))
                output = Files.newOutputStream(path).buffered(BackupStreams.BUFFER_BYTES)
                size = 0
            }

            fun write(bytes: ByteArray) {
                val length = bytes.size + 1L
                if (output == null || size > 0 && size + length > SHARD_BYTES) newShard(maxOf(length, SHARD_BYTES.toLong()))
                checkNotNull(output).apply { write(bytes); write(10) }
                size += length
            }

            fun entries(): List<BackupSourceEntry> {
                if (entries.isEmpty()) newShard(0)
                return entries
            }

            fun close() = output?.close()
        }
        fun select(rows: List<JsonObject>, predicate: (JsonObject) -> Boolean): List<JsonObject> {
            val indices = rows.asSequence().mapIndexedNotNull { index, row -> index.takeIf { predicate(row) } }.toList().toIntArray()
            if (indices.size == rows.size) return rows
            if (rows is BackupDatabaseRows) return BackupDatabaseRows(indices.map { rows.rows[it] })
            return object : AbstractList<JsonObject>() {
                override val size get() = indices.size
                override fun get(index: Int) = rows[indices[index]]
                override fun iterator(): Iterator<JsonObject> = sequence {
                    val source = rows.iterator()
                    var position = 0
                    for (index in indices) {
                        while (position < index) { source.next(); position++ }
                        yield(source.next())
                        position++
                    }
                }.iterator()
            }
        }

        fun concat(first: List<JsonObject>, second: List<JsonObject>): List<JsonObject> = object : AbstractList<JsonObject>() {
            override val size get() = first.size + second.size
            override fun get(index: Int) = if (index < first.size) first[index] else second[index - first.size]
            override fun iterator() = (first.asSequence() + second.asSequence()).iterator()
        }

        fun map(rows: List<JsonObject>, transform: (JsonObject) -> JsonObject): List<JsonObject> = object : AbstractList<JsonObject>() {
            override val size get() = rows.size
            override fun get(index: Int) = transform(rows[index])
            override fun iterator() = rows.asSequence().map(transform).iterator()
        }
    }
}
