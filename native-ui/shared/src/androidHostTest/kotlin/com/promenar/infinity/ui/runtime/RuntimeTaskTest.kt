package com.promenar.infinity.ui.runtime

import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.recording.RecordingActivitySnapshot
import com.promenar.infinity.domain.runtime.WorkflowMonitor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RuntimeTaskTest {
    @Test fun uncertainRemoteCannotBeResubmitted() {
        fun row(s:MediaTaskState, f:MediaTaskFailure?=null, p:Float?=null) =
            mediaRuntimeRow("id",MediaGroup.VIDEO,"m",s,f,p,10L,false)!!.data
        val lost=row(MediaTaskState.FAILED,MediaTaskFailure.POLL)
        assertTrue(lost.unknown)
        assertNull(lost.action)
        assertTrue(row(MediaTaskState.RESULT_UNKNOWN).unknown)
        assertTrue(row(MediaTaskState.DOWNLOAD_FAILED).detail.contains("已生成"))
        assertNull(row(MediaTaskState.RUNNING).fraction)
        assertNull(row(MediaTaskState.DOWNLOADING,p=1f).fraction)
        assertFalse(row(MediaTaskState.FAILED,MediaTaskFailure.REMOTE).unknown)
        assertNull(mediaRuntimeRow("id",MediaGroup.VIDEO,"m",MediaTaskState.RUNNING,null,null,0L,true))
    }
    @Test fun independentOperationsDoNotCollide() {
        val rows = RecordingActivitySnapshot(activeId="r",organizingId="r",recognizingId="x").runtimeRows()
        assertEquals(3, rows.distinctBy{it.data.id}.size)
        assertTrue(rows.all{it.data.fraction==null})
        assertTrue(RecordingActivitySnapshot().runtimeRows().isEmpty())
    }
    @Test fun failedLinkOpensHistoryEvenAfterFiltering() {
        val state = RuntimePanelState().apply { source = RuntimeKind.RECORDING }
        val failure = RuntimeActivity("test", RuntimeKind.TRANSFER, "文件", "传输", "", "", RuntimePhase.FAILED)
        state.openTask(failure)
        assertNull(state.source)
        assertEquals(3, state.filter)
        assertEquals(failure.id, state.focus)
        state.openTask(failure.copy(phase = RuntimePhase.RUNNING))
        assertEquals(0, state.filter)
    }

    @Test fun nodeChangesAndExit() = runBlocking {
        val meter=WorkflowMonitor()
        val id=meter.start("s")
        val next=meter.start("s")
        meter.report(id,.5f)
        assertEquals(.5f,meter.rows.value.first{it.id==id}.fraction!!,.01f)
        meter.report(id,null)
        assertNull(meter.rows.value.first{it.id==id}.fraction)
        meter.finish(id,false)
        assertTrue(meter.rows.value.first{it.id==id}.failed)
        assertFalse(meter.rows.value.first{it.id==next}.finished)
        repeat(1200){meter.finish(meter.start("s"),true)}
        assertTrue(meter.rows.value.size<=101)
        assertTrue(meter.rows.value.any{it.id==next})
    }
}
