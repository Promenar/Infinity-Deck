package com.promenar.infinity.ui.memory

import androidx.lifecycle.viewModelScope
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.dao.AgentDao
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.memory.LongTermMemoryRepository
import com.promenar.infinity.platform.KeyValueStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LongTermMemoryViewModelTest {
    @Test fun `远端修改和清除记忆开关会即时更新当前实例`() = runTest {
        val changes = MutableSharedFlow<String?>(extraBufferCapacity = 1)
        val settings = mockk<KeyValueStore>()
        val agents = mockk<AgentDao>()
        val sessions = mockk<SessionDao>()
        val repository = mockk<LongTermMemoryRepository>()
        var persisted: Boolean? = null
        every { settings.getBoolean(LongTermMemoryPreferences.KEY, true) } answers { persisted ?: true }
        every { settings.observeKeys() } returns changes
        every { agents.observeAll() } returns flowOf(emptyList())
        every { repository.observeAll() } returns flowOf(emptyList())
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = LongTermMemoryViewModel(repository, agents, sessions, settings)
        try {
            runCurrent()
            assertThat(viewModel.enabled.value).isTrue()

            persisted = false
            changes.tryEmit("其它设置")
            runCurrent()
            assertThat(viewModel.enabled.value).isTrue()
            changes.tryEmit(LongTermMemoryPreferences.KEY)
            runCurrent()
            assertThat(viewModel.enabled.value).isFalse()

            persisted = null
            changes.tryEmit(null)
            runCurrent()
            assertThat(viewModel.enabled.value).isTrue()
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
