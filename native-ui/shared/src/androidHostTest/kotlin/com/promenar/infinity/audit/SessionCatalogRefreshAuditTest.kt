package com.promenar.infinity.audit

import androidx.lifecycle.viewModelScope
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.hub.SessionListViewModel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * AUD-09。jvmSharedMain 下的 ui/hub/SessionListViewModel.kt 与 ui/chat/ChatState.kt。
 * 冷启动刷新遇到两次有限的并发目录变化后，仍应把磁盘上已有的会话带入列表。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionCatalogRefreshAuditTest {
    @Test
    fun coldCatalogRefreshRecoversAfterTwoFiniteMembershipChanges() = runTest {
        val store = ChatStore()
        val original = Session(id = "existing", agentId = "agent", updatedAt = 1)
        val pending = ArrayDeque(listOf(
            Session(id = "new-first", agentId = "agent", updatedAt = 2),
            Session(id = "new-second", agentId = "agent", updatedAt = 3),
        ))
        val persisted = mutableListOf(original)
        val sessions = mockk<SessionRepository>()
        coEvery { sessions.getAllSummaries() } coAnswers {
            val snapshot = persisted.toList()
            pending.removeFirstOrNull()?.let { added ->
                // 模拟目录查询取得快照后恢复前，另一入口完成落盘及 Store 发布。
                persisted += added
                store.upsertSession(added)
            }
            snapshot
        }

        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = SessionListViewModel(store, sessions, mockk<AgentRepository>())
            try {
                viewModel.loadSessions()
                advanceUntilIdle()

                assertEquals(listOf("new-second", "new-first", "existing"), viewModel.sessions.value.map { it.id })
            } finally {
                viewModel.viewModelScope.cancel()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
