package com.promenar.infinity.data.sync.realtime

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.sync.realtime.ChatStoreRemoteSyncBridge.Companion.remoteChatChanges
import com.promenar.infinity.ui.chat.ChatStore
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class ChatStoreRemoteSyncBridgeBaselineTest {
    private lateinit var db: InfinityDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            InfinityDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `远端游标流首帧只建立基线不触发冗余重载且游标前进时正常触发`() = runBlocking {
        // 预先存在既有远端同步游标，模拟冷启动后新建 ChatViewModel 订阅数据库游标。
        db.executeBoundSql(
            """INSERT INTO sync_peer_cursors
               (peer_id, lane, remote_epoch, applied_seq, local_epoch, acked_seq, updated_at_ms)
               VALUES (?, ?, ?, ?, ?, ?, ?)""",
            arrayOf("peer-1", SyncLane.DATA.code, "epoch-1", 42L, "local-1", 0L, 1_000L),
        )
        val emitted = Channel<Set<SyncDomain>>(Channel.UNLIMITED)
        val collector = launch {
            db.remoteChatChanges().collect { emitted.send(it) }
        }
        try {
            // 首帧基线不应触发任何远端重载事件。
            assertThat(withTimeoutOrNull(300L) { emitted.receive() }).isNull()

            // 远端游标真正前进后，立刻触发对应变更通知。
            db.withTransaction {
                db.executeBoundSql(
                    "UPDATE sync_peer_cursors SET applied_seq = ?, updated_at_ms = ? WHERE peer_id = ? AND lane = ?",
                    arrayOf(43L, 2_000L, "peer-1", SyncLane.DATA.code),
                )
            }
            val domains = withTimeout(5_000L) { emitted.receive() }
            assertThat(domains).contains(SyncDomain.SESSION)
            assertThat(domains).contains(SyncDomain.MESSAGE)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `桥接启动后超过180ms不因既有游标触发全量getAll`() = runBlocking {
        db.executeBoundSql(
            """INSERT INTO sync_peer_cursors
               (peer_id, lane, remote_epoch, applied_seq, local_epoch, acked_seq, updated_at_ms)
               VALUES (?, ?, ?, ?, ?, ?, ?)""",
            arrayOf("peer-existing", SyncLane.DATA.code, "epoch-a", 10L, "local-a", 0L, 1_000L),
        )
        val summaryReads = AtomicInteger(0)
        val repo = object : ISessionRepository {
            override suspend fun getAll(): List<Session> {
                summaryReads.incrementAndGet()
                return emptyList()
            }
            override suspend fun getById(id: String): Session? = null
            override suspend fun create(session: Session) = Unit
            override suspend fun updatePartial(id: String, updates: Map<String, Any?>) = Unit
            override suspend fun delete(id: String) = Unit
        }
        val bridge = ChatStoreRemoteSyncBridge(
            database = db,
            sessionRepository = repo,
            chatStore = ChatStore(),
            isSessionBusy = { false },
        )
        val job = launch { bridge.startFromDatabase(this) }
        try {
            delay(350L)
            assertThat(summaryReads.get()).isEqualTo(0)
        } finally {
            job.cancel()
        }
    }
}
