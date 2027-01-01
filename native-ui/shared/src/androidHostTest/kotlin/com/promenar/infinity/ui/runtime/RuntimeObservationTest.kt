package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.generation.GenerationInteractionStore
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.sync.engine.SyncUiSnapshot
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.jobs.BackgroundJobController
import com.promenar.infinity.domain.schedule.ScheduledTaskController
import com.promenar.infinity.domain.storage.*
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class RuntimeObservationTest {
    @Test fun unavailableSourceDoesNotCancelSiblingJobs() = runTest {
        var attempts = 0
        val result = flow {
            if (++attempts == 1) error("后台初始化中")
            emit(4)
        }.recoverSource(-1).toList()
        assertEquals(listOf(-1,4),result)
    }

    @Test fun transferEventsWithoutSummaryChanges() = runBlocking {
        val sessions = MutableStateFlow<Map<String, GenerationTaskSnapshot>>(emptyMap())
        val coordinator = mockk<GenerationCoordinator>()
        every { coordinator.sessions } returns sessions
        every { coordinator.activitySessions } returns sessions
        val transfers = mockk<RemoteTransferController>()
        val tasks = MutableStateFlow(emptyList<RemoteTransferTask>())
        val traffic = TransferTraffic()
        every { transfers.tasks } returns tasks
        every { transfers.traffic } returns traffic
        val sources = RuntimeSources(null, coordinator, GenerationInteractionStore(), mockk<SessionDao>(),
            mockk<BackgroundJobController>(), mockk<ScheduledTaskController>(),transfers,
            MutableStateFlow(SyncUiSnapshot()),
            MutableStateFlow(RealtimeSyncStatus(false,"","","",emptyList(), emptyList(),null, emptySet())),
            null, MutableStateFlow(VectorizationQueue.QueueState(emptyList(),null,false)))
        val inputs = flowOf(ActivityInputs(emptyList(), emptyList(), emptyMap(),emptySet()))
        val capture = com.promenar.infinity.recording.RecordingActivitySnapshot(activeId="test")
        val media = mockk<com.promenar.infinity.data.mediagen.queue.MediaGenerationDao>()
        every { media.observeRuntimeCount() } returns flowOf(2)
        val extended = RuntimeSources(null, coordinator, GenerationInteractionStore(), mockk<SessionDao>(),
            mockk<BackgroundJobController>(), mockk<ScheduledTaskController>(),transfers,
            sources.sync, sources.realtime,null,sources.queue, media = media, recording = flowOf(capture))
        assertEquals(3, extended.badges(inputs).first { it.active >= 3 }.active)
        verify(exactly=0) { media.observeRuntimeTasks() }
        val task = RemoteTransferTask("a",RemoteTransferDirection.UPLOAD,RemoteTransferState.QUEUED,"m","主机",
            "归档.zip","","","","",null,200,0,0,null,RemoteOverwritePolicy.REFUSE_DIFFERING,false,
            null,null,null,null,1,1)
        tasks.value=listOf(task)
        val pages = kotlinx.coroutines.channels.Channel<RuntimeFrame>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val collector = launch { RuntimeReader(sources).watch(inputs,MutableStateFlow(false)).collect { pages.send(it) } }
        try {
            withTimeout(10000) {
                assertEquals(RuntimePhase.WAITING,pages.receive().jobs.single().phase)
                assertEquals(0,sources.badges(inputs).first().active)
                tasks.value=listOf(task.copy(state=RemoteTransferState.PREFLIGHT))
                val next=pages.receiveAsFlow().first{it.jobs.single().phase==RuntimePhase.RUNNING}
                assertEquals(1,next.channels.first().meter.running)
                assertEquals(1,sources.badges(inputs).first().active)
                tasks.value=listOf(task.copy(state=RemoteTransferState.FAILED))
                assertNull(pages.receiveAsFlow().first{it.jobs.single().attention}.jobs.single().action)
                tasks.value=listOf(task.copy(state=RemoteTransferState.FAILED,canResume=true))
                assertEquals("重试",pages.receiveAsFlow().first{it.jobs.single().action!=null}.jobs.single().action)
            }
        } finally {
            collector.cancelAndJoin()
        }
        assertEquals(0,tasks.subscriptionCount.value)
    }
}
