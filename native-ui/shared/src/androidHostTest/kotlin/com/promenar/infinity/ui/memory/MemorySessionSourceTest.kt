package com.promenar.infinity.ui.memory

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.agent.AgentMemoryPolicy
import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.generation.BuiltinToolPreferences
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.memory.LongTermMemorySource
import com.promenar.infinity.data.memory.RoomLongTermMemoryAccess
import com.promenar.infinity.data.memory.RoomLongTermMemoryRepository
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.toEntity
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class MemorySessionSourceTest {
    private lateinit var db: InfinityDatabase
    private lateinit var settings: KeyValueStore
    private lateinit var source: MemorySessionSource
    private val session = Session("s", "a", title = "对话")

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("memory-session-source-test", 0)
        prefs.edit().clear().commit()
        settings = prefs.asKeyValueStore(LongTermMemoryPreferences.PREFERENCES_NAME)
        db = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java).build()
        source = MemorySessionSource(db, settings)
        runBlocking {
            db.agentDao().insert(AgentEntity("a", "记录员", createdAt = 1, retrievalConfig =
                AgentRetrievalConfig(memoryPolicy = AgentMemoryPolicy(activeMemoryDefault = ActiveMemoryMode.ISOLATED))))
            db.sessionDao().insert(session.toEntity())
        }
    }

    @After fun close() = db.close()

    @Test fun 会话覆盖智能体默认且工具关闭不改变归属() = runBlocking<Unit> {
        db.sessionDao().insert(session.copy(id = "b", ragOptions = RagOptions(activeMemoryMode = ActiveMemoryMode.SHARED)).toEntity())
        db.sessionDao().insert(session.copy(id = "off", options = SessionOptions(toolsEnabled = false)).toEntity())
        db.sessionDao().insert(session.toEntity().copy(id = "bad", ragOptions = "{"))
        db.sessionDao().insert(session.toEntity().copy(id = "room", sessionMode = "theater"))
        val sessions = source.observeSessions().first().associateBy { it.id }
        assertThat(sessions.keys).containsExactly("s", "b", "off")
        assertThat(sessions.getValue("s").isolated).isTrue()
        assertThat(sessions.getValue("s").agent).isEqualTo("记录员")
        assertThat(source.resolve("s")).isEqualTo(MemoryVisibility(true, "s", true))
        assertThat(source.resolve("b")).isEqualTo(MemoryVisibility(true, null, true))
        assertThat(source.resolve("off")).isEqualTo(MemoryVisibility(false, "off", false))
        listOf("room", "bad", "missing").forEach { assertThat(source.resolve(it).enabled).isFalse() }
    }

    @Test fun 读取工具关闭保留正文回退而总开关与实时开关关闭不注入() = runBlocking<Unit> {
        settings.edit().putStringSet(BuiltinToolPreferences.KNOWN_KEY, LongTermMemoryPreferences.TOOL_IDS)
            .putStringSet(BuiltinToolPreferences.ENABLED_KEY, emptySet()).commit()
        assertThat(source.resolve("s")).isEqualTo(MemoryVisibility(true, "s", false))
        val access = RoomLongTermMemoryAccess(db, settings) { session.copy(options = SessionOptions(toolsEnabled = false)) }
        assertThat(MemorySessionSource(db, settings, access).resolve("s").enabled).isFalse()
        LongTermMemoryPreferences.setEnabled(settings, false)
        assertThat(source.observeSessions().first().single().visibility.enabled).isFalse()
    }

    @Test fun 回溯仅展示同会话的原消息和前后发言且不泄露工具或思考() = runBlocking<Unit> {
        val memory = RoomLongTermMemoryRepository(db).save(
            LongTermMemoryKind.USER, "偏好", "简洁", source = LongTermMemorySource("a", "s", "origin")
        ).memory
        val dao = db.messageDao()
        fun row(id: String, role: String, text: String) = MessageEntity(id, "s", role, text, createdAt = 10)
        dao.insertAll(listOf(
            row("old", "user", "早前内容"), row("q", "user", "先说结论"),
            row("t", "tool", "回执"), row("origin", "assistant", "好的").copy(reasoning = "思考"),
            row("sys", "system", "内部消息"), row("next", "user", "谢谢"), row("later", "user", "以后"),
        ))
        val turns = source.trace(memory)
        assertThat(turns.map { it.text }).containsExactly("先说结论", "好的", "谢谢").inOrder()
        assertThat(turns.single { it.original }.text).isEqualTo("好的")
        assertThat(source.trace(memory.copy(sourceSessionId = "other"))).isEmpty()
        assertThat(source.trace(memory.copy(sourceMessageId = "q"))).isEmpty()
        dao.deleteById("origin")
        assertThat(source.trace(memory)).isEmpty()
    }
}
