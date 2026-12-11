package com.promenar.infinity.data.backup

import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupDatabaseRowsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `顺序读取跨分片单行和空分片且支持独立迭代及随机访问`() {
        val root = temporary.root.toPath()
        val blank = BackupDatabaseRows.write(emptySequence(), root, "messages", BackupLayer.KNOWLEDGE)
        val rows = List(6) { index ->
            JsonObject(mapOf("id" to JsonPrimitive(index), "body" to JsonPrimitive("历史😀".repeat(if (index == 3) 140_000 else 30_000))))
        }
        val written = BackupDatabaseRows.write(rows.asSequence(), root, "messages", BackupLayer.SESSIONS)
        assertThat(written.size).isGreaterThan(1)
        val indexed = BackupDatabaseRows.read((blank + written).map { it.blob })
        val first = indexed.iterator()
        val second = indexed.iterator()
        assertThat(first.next()).isEqualTo(rows[0])
        assertThat(indexed[3]).isEqualTo(rows[3])
        assertThat(first.next()).isEqualTo(rows[1])
        assertThat(second.next()).isEqualTo(rows[0])
        assertThat(indexed.map { it.getValue("id") }).containsExactlyElementsIn(rows.map { it.getValue("id") }).inOrder()
        assertThat(BackupDatabaseRows.select(indexed) { it == rows[1] || it == rows[4] })
            .containsExactly(rows[1], rows[4]).inOrder()
    }

    @Test
    fun `可兼容大于当前分片目标的旧包并拒绝截断行`() {
        val file = temporary.newFile("legacy.jsonl").toPath()
        val content = JsonObject(mapOf("body" to JsonPrimitive("a".repeat(250_000)))).toString()
        Files.writeString(file, "$content\n".repeat(6))
        val rows = BackupDatabaseRows.read(listOf(BackupBlob.File(file)))
        assertThat(rows.asSequence().count()).isEqualTo(6)
        assertThat(rows.last().toString()).isEqualTo(content)
        Files.writeString(file, content)
        assertThrows(BackupValidationException::class.java) { BackupDatabaseRows.read(listOf(BackupBlob.File(file))) }
    }
}
