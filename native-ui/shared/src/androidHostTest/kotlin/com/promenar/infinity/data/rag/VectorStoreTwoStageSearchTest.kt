package com.promenar.infinity.data.rag

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class VectorStoreTwoStageSearchTest {
    private lateinit var db: InfinityDatabase
    private lateinit var store: VectorStore
    private val executedSql = CopyOnWriteArrayList<String>()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            InfinityDatabase::class.java,
        ).setQueryCallback(
            object : RoomDatabase.QueryCallback {
                override fun onQuery(sqlQuery: String, bindArgs: List<Any?>) {
                    executedSql += sqlQuery
                }
            },
            Executor { it.run() },
        ).build()
        store = VectorStore(
            vectorDao = db.vectorDao(),
            kgNodeDao = db.kgNodeDao(),
            kgEdgeDao = db.kgEdgeDao(),
            kgEvidenceDao = db.kgEvidenceDao(),
            database = db,
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `getFirstStoredDimension使用LIMIT1且不拉取全表`() = runBlocking {
        assertThat(store.getFirstStoredDimension()).isNull()
        store.addVectors(
            listOf(
                VectorRecord(
                    id = "dim-1",
                    docId = "doc-1",
                    content = "测试文本",
                    embedding = floatArrayOf(1f, 0f, 0f, 0f),
                    metadata = """{"type":"document"}""",
                    createdAt = 1L,
                ),
                VectorRecord(
                    id = "dim-2",
                    docId = "doc-1",
                    content = "第二条",
                    embedding = floatArrayOf(0f, 1f, 0f, 0f),
                    metadata = """{"type":"document"}""",
                    createdAt = 2L,
                ),
            ),
        )
        executedSql.clear()
        val dim = store.getFirstStoredDimension()
        assertThat(dim).isEqualTo(4)
        assertThat(executedSql.any { it.contains("SELECT embedding FROM vectors") && it.contains("LIMIT 1") }).isTrue()
        assertThat(executedSql.none { it.startsWith("SELECT * FROM vectors WHERE") }).isTrue()
    }

    @Test
    fun `两阶段文档检索仅粗排embedding并按TopK精准回表`() = runBlocking {
        val records = listOf(
            VectorRecord("v-best", docId = "d1", content = "最匹配", embedding = floatArrayOf(1f, 0f, 0f), metadata = """{"type":"document"}""", createdAt = 1L),
            VectorRecord("v-second", docId = "d1", content = "次匹配", embedding = floatArrayOf(0.9f, 0.4359f, 0f), metadata = """{"type":"document"}""", createdAt = 2L),
            VectorRecord("v-third", docId = "d2", content = "第三名", embedding = floatArrayOf(0.75f, 0.6614f, 0f), metadata = """{"type":"document"}""", createdAt = 3L),
            VectorRecord("v-low", docId = "d2", content = "低于阈值", embedding = floatArrayOf(0.1f, 0.995f, 0f), metadata = """{"type":"document"}""", createdAt = 4L),
            VectorRecord("v-mismatch", docId = "d2", content = "维度不匹配", embedding = floatArrayOf(1f, 0f), metadata = """{"type":"document"}""", createdAt = 5L),
        )
        store.addVectors(records)
        // 写入一条 stale 向量验证被过滤。
        db.vectorDao().insert(
            VectorEntity(
                id = "v-stale",
                docId = "d1",
                content = "陈旧向量",
                embedding = toBlob(floatArrayOf(1f, 0f, 0f)),
                metadata = """{"type":"document"}""",
                createdAt = 1L,
                stale = true,
            ),
        )

        executedSql.clear()
        var warned = false
        val results = store.searchDocuments(
            queryEmbedding = floatArrayOf(1f, 0f, 0f),
            reach = DocumentReach.All,
            limit = 2,
            threshold = 0.5f,
            onWarning = { warned = true },
        )

        assertThat(warned).isTrue()
        assertThat(results.map { it.id }).containsExactly("v-best", "v-second").inOrder()
        assertThat(results.map { it.content }).containsExactly("最匹配", "次匹配").inOrder()
        assertThat(executedSql.any { it.contains("SELECT id, embedding FROM vectors") }).isTrue()
        assertThat(executedSql.any { it.contains("SELECT * FROM vectors WHERE id IN") }).isTrue()
        assertThat(executedSql.none { it.contains("SELECT * FROM vectors WHERE") && !it.contains("WHERE id IN") }).isTrue()
    }

    @Test
    fun `两阶段对话记忆检索严格遵守excludedMessageIds并保持排序一致`() = runBlocking {
        db.agentDao().insert(AgentEntity("agent-1", "助手", createdAt = 1L))
        db.sessionDao().insert(SessionEntity("s-1", "agent-1", createdAt = 1L, updatedAt = 1L))
        db.messageDao().insertAll(
            listOf(
                MessageEntity("u-1", "s-1", "user", "问题1", createdAt = 1L),
                MessageEntity("a-1", "s-1", "assistant", "回答1", createdAt = 2L),
                MessageEntity("u-2", "s-1", "user", "问题2", createdAt = 3L),
                MessageEntity("a-2", "s-1", "assistant", "回答2", createdAt = 4L),
            ),
        )
        store.addVectors(
            listOf(
                VectorRecord(
                    id = "mem-1",
                    sessionId = "s-1",
                    content = "被排除回合记忆",
                    embedding = floatArrayOf(1f, 0f, 0f),
                    metadata = """{"type":"memory"}""",
                    startMessageId = "u-1",
                    endMessageId = "a-1",
                    createdAt = 1L,
                ),
                VectorRecord(
                    id = "mem-2",
                    sessionId = "s-1",
                    content = "保留回合记忆",
                    embedding = floatArrayOf(0.85f, 0.5268f, 0f),
                    metadata = """{"type":"memory"}""",
                    startMessageId = "u-2",
                    endMessageId = "a-2",
                    createdAt = 2L,
                ),
            ),
        )

        executedSql.clear()
        val results = store.searchConversation(
            queryEmbedding = floatArrayOf(1f, 0f, 0f),
            reach = ConversationReach.Session("s-1"),
            type = "memory",
            limit = 5,
            threshold = 0.5f,
            excludedMessageIds = setOf("a-1"),
        )

        assertThat(results.map { it.id }).containsExactly("mem-2")
        assertThat(executedSql.any { it.contains("SELECT id, embedding, start_message_id, end_message_id FROM vectors") }).isTrue()
        assertThat(executedSql.any { it.contains("SELECT * FROM vectors WHERE id IN") }).isTrue()
    }

    private fun toBlob(values: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(values.size * 4)
        buffer.asFloatBuffer().put(values)
        return buffer.array()
    }
}
