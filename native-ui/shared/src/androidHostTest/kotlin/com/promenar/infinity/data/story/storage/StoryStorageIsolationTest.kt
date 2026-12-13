package com.promenar.infinity.data.story.storage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.rag.ConversationReach
import com.promenar.infinity.data.rag.ConversationReachStats
import com.promenar.infinity.data.rag.GraphRetrievalStore
import com.promenar.infinity.data.rag.KgRetrievalScope
import com.promenar.infinity.data.rag.RetrievalScopeResolver
import com.promenar.infinity.data.rag.conversationFts
import com.promenar.infinity.data.rag.conversationRows
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryStorageIsolationTest {
    @Test fun `剧场会话及其误入共享表的记忆不进入单智能体查询`() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java).allowMainThreadQueries().build()
        try {
            val sessions = db.sessionDao()
            val vectors = db.vectorDao()
            for (id in listOf("legacy", "single", "theater")) {
                sessions.insert(SessionEntity(id = id, agentId = "same-agent", title = "needle", isPinned = 1, createdAt = 1, updatedAt = 1))
                db.messageDao().insert(MessageEntity(id, id, "assistant", "needle", createdAt = 1))
                vectors.insert(VectorEntity(
                    id = id, sessionId = id, content = "needle", embedding = byteArrayOf(7),
                    metadata = """{"type":"memory"}""", createdAt = 1, updatedAt = 1,
                ))
            }
            db.openHelper.writableDatabase.execSQL("UPDATE sessions SET session_mode = id WHERE id != 'legacy'")

            vectors.insert(VectorEntity(
                id = "misfiled", sessionId = "single", content = "needle", embedding = byteArrayOf(7),
                metadata = """{"type":"memory"}""", startMessageId = "theater", createdAt = 1,
            ))
            vectors.insert(VectorEntity(
                id = "misfiled-document", docId = "theater-doc", sessionId = "single", content = "needle",
                embedding = byteArrayOf(7), metadata = """{"type":"memory"}""", endMessageId = "theater", createdAt = 1,
            ))
            assertThat(vectors.getLibraryFragmentSession("misfiled")).isNull()
            assertThat(vectors.getMemoryByUserMessage("single", "theater")).isEmpty()
            assertThat(vectors.getLibraryDocumentChunks("theater-doc")).isEmpty()
            assertThat(sessions.getAll().map { it.id }).containsExactly("legacy", "single")
            assertThat(sessions.observeAll().first().map { it.id }).containsExactly("legacy", "single")
            assertThat(sessions.observePinned().first().map { it.id }).containsExactly("legacy", "single")
            assertThat(sessions.getByAgentId("same-agent").map { it.id }).containsExactly("legacy", "single")
            assertThat(sessions.searchSessions("needle").map { it.id }).containsExactly("legacy", "single")
            assertThat(sessions.getTheaterSessions().map { it.id }).containsExactly("theater")
            assertThat(sessions.observeTheaterSessions().first().map { it.id }).containsExactly("theater")
            assertThat(sessions.getAllForBackup().map { it.id }).containsExactly("legacy", "single", "theater")
            assertThat(sessions.getById("theater")).isNull()
            assertThat(db.messageDao().searchHistory("legacy", "%needle%", null, 10, emptyList())).hasSize(1)
            assertThat(db.messageDao().searchHistory("theater", "%needle%", null, 10, emptyList())).isEmpty()
            assertThat(db.messageDao().countHistoryMatches("theater", "%needle%", null, emptyList())).isEqualTo(0)
            val resolver = RetrievalScopeResolver(db)
            val expectedByReach = mapOf(
                ConversationReach.Session("legacy") to listOf("legacy"),
                ConversationReach.Session("theater") to emptyList(),
                ConversationReach.Agent("same-agent") to listOf("legacy", "single"),
                ConversationReach.SharedAgents("other", emptySet()) to listOf("legacy", "single"),
            )
            for ((reach, ids) in expectedByReach) {
                assertThat(vectors.conversationRows(reach, "memory").map { it.id }).containsExactlyElementsIn(ids)
                assertThat(vectors.conversationFts(reach, "needle").map { it.id }).containsExactlyElementsIn(ids)
                assertThat(resolver.stats(reach)).isEqualTo(ConversationReachStats(ids.size, if (ids.isEmpty()) 0 else 1))
            }
            assertThat(vectors.searchFts("needle").map { it.id }).containsExactly("legacy", "single")
            assertThat(vectors.searchFtsBySession("needle", "theater")).isEmpty()
            assertThat(vectors.searchFtsExcludeDocs("needle").map { it.id }).containsExactly("legacy", "single")
            assertThat(vectors.getAll().map { it.id }).containsExactly("legacy", "single")

            val sqlite = db.openHelper.writableDatabase
            sqlite.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES ('scope','work','回归',1)")
            for (id in listOf("legacy", "single", "theater")) {
                sqlite.execSQL(
                    "INSERT INTO kg_nodes(id,name,type,created_at,normalized_name,collection_id) VALUES (?, ?, 'PERSON', 1, ?, 'scope')",
                    arrayOf(id, id, id),
                )
                sqlite.execSQL(
                    """INSERT INTO kg_evidence(id,node_id,source_type,session_id,content_hash,task_id,created_at,workspace_document)
                       VALUES (?, ?, 'session', ?, '', ?, 1, 0)""",
                    arrayOf(id, id, id, id),
                )
            }
            val graph = GraphRetrievalStore(db)
            val scope = KgRetrievalScope("legacy", collectionId = "scope")
            assertThat(graph.retrieve("legacy", scope).seedCount).isEqualTo(1)
            assertThat(graph.retrieve("single", scope).seedCount).isEqualTo(1)
            assertThat(graph.retrieve("theater", scope).seedCount).isEqualTo(0)
        } finally {
            db.close()
        }
    }
}
