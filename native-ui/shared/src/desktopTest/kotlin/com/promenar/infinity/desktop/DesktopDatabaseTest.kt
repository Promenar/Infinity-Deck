package com.promenar.infinity.desktop

import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.keychain.KeychainEntryEntity
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V43_IDENTITY_HASH
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.columnExists
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.local.db.execSql
import com.promenar.infinity.data.local.db.queryForSingleLong
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.tableExists
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DesktopDatabaseTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun `文件库按 v41 打开并启用外键和 WAL`() = runBlocking<Unit> {
        val file = directory.resolve("子目录/infinity.db")
        DesktopDatabaseFactory.open(file).use { handle ->
            assertThat(handle.dbFile).isEqualTo(file.canonicalFile)
            assertVersion43(handle.database)
            assertThat(handle.database.queryString("PRAGMA journal_mode")).isEqualTo("wal")
            assertThat(handle.database.queryLong("PRAGMA foreign_keys")).isEqualTo(1L)
            assertThat(handle.database.queryLong("PRAGMA busy_timeout")).isEqualTo(5000L)
        }
        assertThat(file.isFile).isTrue()
    }

    @Test
    fun `核心 DAO 写入更新删除及 FTS4 检索`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            assertThat(handle.dbFile).isNull()
            val db = handle.database
            assertThat(db.queryLong("PRAGMA foreign_keys")).isEqualTo(1L)

            val agent = agent("agent")
            val session = SessionEntity("session", agent.id, title = "普通会话", createdAt = 1, updatedAt = 1)
            val original = message("message", session.id)
            db.agentDao().insert(agent)
            db.sessionDao().insert(session)
            db.messageDao().insert(original)
            assertThat(db.agentDao().getById(agent.id)).isEqualTo(agent)
            assertThat(db.sessionDao().getById(session.id)).isEqualTo(session)
            assertThat(db.messageDao().getById(original.id)).isEqualTo(original)
            db.messageDao().update(original.copy(content = "已编辑"))
            assertThat(db.messageDao().getById(original.id)?.content).isEqualTo("已编辑")

            val missingParent = runCatching { db.messageDao().insert(message("孤立消息", "不存在的会话")) }
            assertThat(missingParent.exceptionOrNull()).isInstanceOf(SQLiteException::class.java)

            val theater = session.copy(id = "theater", title = "剧场房间")
            val room = StoryRoomEntity(
                sessionId = theater.id,
                playerSnapshotJson = "{}",
                perspectiveMode = "DIRECTOR",
                schedulingMode = "MANUAL",
                createdAt = 1,
                updatedAt = 1,
            )
            val narration = message("narration", theater.id).copy(storyAuthorKind = "NARRATOR")
            db.storyRoomDao().createRoom(theater, room)
            db.storyRoomDao().insertMessage(narration)
            val artifact = StoryArtifactEntity(
                id = "artifact", sessionId = theater.id, anchorMessageId = narration.id,
                kind = "MEMORY", scopeKey = "room", itemKey = "first", payloadJson = "{}", createdAt = 1,
            )
            db.storyArtifactDao().insertArtifact(artifact)
            assertThat(db.storyRoomDao().getRoom(theater.id)).isEqualTo(room)
            assertThat(db.storyArtifactDao().getArtifacts(theater.id, "MEMORY")).containsExactly(artifact)
            assertThat(db.storyRoomDao().deleteRoom(theater.id)).isEqualTo(1)
            assertThat(db.storyRoomDao().getRoom(theater.id)).isNull()
            assertThat(db.storyRoomDao().getMessage(theater.id, narration.id)).isNull()
            assertThat(db.storyArtifactDao().getArtifacts(theater.id, "MEMORY")).isEmpty()

            val keychain = KeychainEntryEntity(
                id = "login", category = "WEB_LOGIN", name = "演示站点", url = null,
                username = null, note = null, createdAt = 1, updatedAt = 1, origin = "USER",
                addedBySessionId = null, keyType = null, fingerprintSha256 = null, publicKey = null,
            )
            db.keychainDao().insert(keychain)
            assertThat(db.keychainDao().find(keychain.id)).isEqualTo(keychain)
            assertThat(db.keychainDao().update(keychain.copy(name = "已重命名"))).isEqualTo(1)
            assertThat(db.keychainDao().find(keychain.id)?.name).isEqualTo("已重命名")
            assertThat(db.keychainDao().delete(keychain.id)).isEqualTo(1)
            assertThat(db.keychainDao().find(keychain.id)).isNull()

            val sequences = db.workspaceSeqDao()
            assertThat(sequences.getNextSeqForDate("2026-12-13")).isEqualTo(1)
            assertThat(sequences.getNextSeqForDate("2026-12-13")).isEqualTo(2)
            assertThat(sequences.getSeq("2026-12-13")).isEqualTo(2)

            val vector = VectorEntity(
                id = "vector", sessionId = session.id, content = "river marker",
                embedding = byteArrayOf(1, 2, 3, 4), createdAt = 1,
            )
            db.vectorDao().insert(vector)
            assertThat(db.vectorDao().getById(vector.id)?.embedding).isEqualTo(vector.embedding)
            assertThat(db.vectorDao().searchFts("river").map { it.id }).containsExactly(vector.id)
            db.vectorDao().insert(vector.copy(content = "mountain marker"))
            assertThat(db.vectorDao().searchFts("river")).isEmpty()
            assertThat(db.vectorDao().searchFts("mountain").map { it.id }).containsExactly(vector.id)
            db.vectorDao().deleteById(vector.id)
            assertThat(db.vectorDao().searchFts("mountain")).isEmpty()

            db.sessionDao().deleteById(session.id)
            assertThat(db.sessionDao().getById(session.id)).isNull()
            assertThat(db.messageDao().getById(original.id)).isNull()
            db.agentDao().deleteById(agent.id)
            assertThat(db.agentDao().getById(agent.id)).isNull()
        }
    }

    @Test
    fun `嵌套事务一起提交`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            db.runInDatabaseTransaction {
                db.agentDao().insert(agent("outer"))
                db.runInDatabaseTransaction { db.agentDao().insert(agent("inner")) }
            }
            assertThat(db.agentDao().getAll().map { it.id }).containsExactly("outer", "inner")
        }
    }

    @Test
    fun `内层失败向外传播时回滚全部写入`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val expected = IllegalStateException("内层事务中止")
            val failure = runCatching {
                db.runInDatabaseTransaction {
                    db.agentDao().insert(agent("outer"))
                    db.runInDatabaseTransaction {
                        db.agentDao().insert(agent("inner"))
                        throw expected
                    }
                }
            }.exceptionOrNull()
            assertThat(failure).isInstanceOf(IllegalStateException::class.java)
            assertThat(failure).hasMessageThat().isEqualTo("内层事务中止")
            assertThat(db.agentDao().getAll()).isEmpty()
        }
    }

    @Test
    fun `外层捕获内层异常后仍可继续写入并整体回滚`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val innerFailure = IllegalArgumentException("内层事务中止")
            val outerFailure = IllegalStateException("外层事务中止")
            val failure = runCatching {
                db.runInDatabaseTransaction {
                    db.agentDao().insert(agent("outer"))
                    val caught = runCatching {
                        db.runInDatabaseTransaction {
                            db.agentDao().insert(agent("inner"))
                            throw innerFailure
                        }
                    }.exceptionOrNull()
                    assertThat(caught).isInstanceOf(IllegalArgumentException::class.java)
                    assertThat(caught).hasMessageThat().isEqualTo("内层事务中止")
                    assertThat(db.agentDao().getById("inner")).isNull()
                    assertThat(db.agentDao().getById("outer")).isNotNull()
                    db.agentDao().insert(agent("later"))
                    throw outerFailure
                }
            }.exceptionOrNull()
            assertThat(failure).isInstanceOf(IllegalStateException::class.java)
            assertThat(failure).hasMessageThat().isEqualTo("外层事务中止")
            assertThat(db.agentDao().getAll()).isEmpty()
        }
    }

    @Test
    fun `取消协程时回滚已写行及内层事务`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val written = CompletableDeferred<Unit>()
            val writer = launch {
                db.runInDatabaseTransaction {
                    db.agentDao().insert(agent("outer"))
                    db.runInDatabaseTransaction { db.agentDao().insert(agent("inner")) }
                    written.complete(Unit)
                    awaitCancellation()
                }
            }
            withTimeout(10_000) { written.await() }
            writer.cancelAndJoin()
            assertThat(writer.isCancelled).isTrue()
            assertThat(db.agentDao().getAll()).isEmpty()
        }
    }

    @Test
    fun `WAL 读写并行且并发分配序号不重叠`() = runBlocking<Unit> {
        DesktopDatabaseFactory.open(directory.resolve("wal.db")).use { handle ->
            val db = handle.database
            db.agentDao().insert(agent("committed"))
            val written = CompletableDeferred<Unit>()
            val canCommit = CompletableDeferred<Unit>()
            withTimeout(15_000) {
                val writer = async(Dispatchers.IO) {
                    db.runInDatabaseTransaction {
                        db.agentDao().insert(agent("uncommitted"))
                        written.complete(Unit)
                        canCommit.await()
                    }
                }
                try {
                    written.await()
                    assertThat(db.agentDao().getAll().map { it.id }).containsExactly("committed")
                } finally {
                    canCommit.complete(Unit)
                }
                writer.await()
                assertThat(db.agentDao().getById("uncommitted")).isNotNull()

                val date = "2026-12-13"
                val allocated = coroutineScope {
                    val reads = (1..24).map {
                        async(Dispatchers.IO) { db.workspaceSeqDao().getSeq(date) }
                    }
                    val writes = (1..40).map {
                        async(Dispatchers.IO) { db.workspaceSeqDao().getNextSeqForDate(date) }
                    }
                    reads.awaitAll().filterNotNull().forEach { assertThat(it in 1..40).isTrue() }
                    writes.awaitAll()
                }
                assertThat(allocated).containsExactlyElementsIn((1..40).toList())
                assertThat(db.workspaceSeqDao().getSeq(date)).isEqualTo(40)
            }
        }
    }

    @Test
    fun `同路径二次打开被拒绝且关闭后可读回数据`() = runBlocking<Unit> {
        val file = directory.resolve("locked.db")
        val handle = DesktopDatabaseFactory.open(file)
        handle.use {
            handle.database.agentDao().insert(agent("persistent"))
            val failure = assertThrows<IllegalStateException> {
                DesktopDatabaseFactory.open(directory.resolve("./locked.db")).close()
            }
            assertThat(failure).hasMessageThat().contains("数据库文件已被其他实例占用")
        }
        handle.close()
        DesktopDatabaseFactory.open(file).use { reopened ->
            assertThat(reopened.database.agentDao().getById("persistent")).isEqualTo(agent("persistent"))
        }
    }

    @Test
    fun `锁文件打开失败后路径可重新使用`() {
        val file = directory.resolve("retry.db")
        val lock = Files.createDirectory(directory.resolve("retry.db.lock").toPath())
        assertThrows<IOException> { DesktopDatabaseFactory.open(file).close() }
        Files.delete(lock)
        DesktopDatabaseFactory.open(file).use { handle ->
            assertThat(handle.dbFile).isEqualTo(file.canonicalFile)
        }
    }

    @Test
    fun `Bundled SQLite 将导出的 v39 数据迁至 v41 并回填资源`() = runBlocking<Unit> {
        val file = directory.resolve("upgrade.db")
        createVersion39File(file)
        DesktopDatabaseFactory.open(file).use { handle ->
            val db = handle.database
            assertVersion43(db)
            assertThat(db.sessionDao().getById("legacy-session")?.title).isEqualTo("旧会话")
            assertThat(db.messageDao().getById("legacy-message")?.content).isEqualTo("保留旧消息")
            assertThat(db.workspaceSeqDao().getSeq("2026-12-12")).isEqualTo(7)
            db.useReaderConnection { reader ->
                reader.usePrepared("SELECT COUNT(*) FROM resources WHERE scheme = 'project' AND locator = 'demo'") { row ->
                    assertThat(row.step()).isTrue()
                    assertThat(row.getLong(0)).isEqualTo(1L)
                }
                reader.usePrepared("SELECT canonical_scheme FROM session_resource_bindings WHERE session_id = 'legacy-session' AND slot = 'primary'") { row ->
                    assertThat(row.step()).isTrue()
                    assertThat(row.getText(0)).isEqualTo("project")
                }
            }
        }
    }

    private fun createVersion39File(file: File) {
        val schemaPath = "/com.promenar.infinity.data.local.db.InfinityDatabase/39.json"
        val schema = checkNotNull(javaClass.getResourceAsStream(schemaPath)) { "缺少 v39 导出的 Room 结构" }
            .bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject.getValue("database").jsonObject }
        BundledSQLiteDriver().open(file.path).use { connection ->
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                connection.execSql(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray.orEmpty().forEach { index ->
                    connection.execSql(index.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
                entity["contentSyncTriggers"]?.jsonArray.orEmpty().forEach { sql ->
                    connection.execSql(sql.jsonPrimitive.content)
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { connection.execSql(it.jsonPrimitive.content) }
            connection.execSql("INSERT INTO workspaces (id, kind, display_name, location, created_at) VALUES ('legacy-project', 'project', '旧项目', 'demo', 1)")
            connection.execSql("""INSERT INTO sessions (id, agent_id, title, unread, is_pinned, created_at, updated_at, workspace_id)
                VALUES ('legacy-session', 'legacy-agent', '旧会话', 0, 0, 1, 1, 'legacy-project')""")
            connection.execSql("""INSERT INTO messages (id, session_id, role, content, created_at)
                VALUES ('legacy-message', 'legacy-session', 'user', '保留旧消息', 1)""")
            connection.execSql("INSERT INTO workspace_seq (date_key, last_seq) VALUES ('2026-12-12', 7)")
            connection.execSql("PRAGMA user_version = 39")
            assertThat(connection.queryForSingleLong("PRAGMA user_version")).isEqualTo(39L)
            assertThat(connection.tableExists("story_rooms")).isFalse()
            assertThat(connection.tableExists("resources")).isFalse()
            assertThat(connection.columnExists("messages", "story_author_kind")).isFalse()
        }
    }

    private suspend fun assertVersion43(db: InfinityDatabase) {
        assertThat(db.queryLong("PRAGMA user_version")).isEqualTo(43L)
        assertThat(db.queryString("SELECT identity_hash FROM room_master_table WHERE id = 42"))
            .isEqualTo(INFINITY_SCHEMA_V43_IDENTITY_HASH)
    }

    private suspend fun InfinityDatabase.queryLong(sql: String): Long? =
        useWriterConnection { connection ->
            connection.usePrepared(sql) { if (it.step()) it.getLong(0) else null }
        }

    private suspend fun InfinityDatabase.queryString(sql: String): String? =
        useWriterConnection { connection ->
            connection.usePrepared(sql) { if (it.step()) it.getText(0) else null }
        }

    private fun agent(id: String) = AgentEntity(id = id, name = "助手 $id", createdAt = 1)

    private fun message(id: String, sessionId: String) =
        MessageEntity(id = id, sessionId = sessionId, role = "user", content = "测试消息", createdAt = 1)
}
