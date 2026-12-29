package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.jobs.BackgroundJobRecord
import kotlinx.serialization.json.Json
import org.junit.Test

class ExecutionHistoryTest {
    @Test fun onlyConfirmedTerminalIdentitiesAreHidden() {
        val rows = ExecutionStatus.entries.map { ExecutionRecord("id-$it", "标题", "命令", it, 100) }
        val removed = clearedExecutions(emptySet(), rows)
        check(removed.isNotEmpty() && removed.none { "id-" in it })
        check(visibleExecutions(rows, removed) == rows.filterNot { it.clearable })
        val newer = rows.first().copy(id = "new", status = ExecutionStatus.DONE)
        val active = newer.copy(id = "id-DONE", status = ExecutionStatus.RUNNING)
        check(visibleExecutions(listOf(newer, active), removed) == listOf(newer, active))
        check(visibleExecutions(listOf(active.copy(status = ExecutionStatus.UNKNOWN)), removed).isEmpty())
        check(clearedExecutions(removed, listOf(newer)).containsAll(removed))
    }

    @Test fun attachedFlagsAndQuotedValuesStayPrivate() {
        for (flag in listOf("-u", "-U ", "-u'", "--user=")) {
            check(executionText("curl " + flag + "user:fixture") == null)
        }
        check(executionText("git status -u") == "git status -u")
    }

    @Test fun jobOriginSurvivesRestartAndOldRecordsRemainReadable() {
        val old = BackgroundJobRecord("j", "s", "w", "SHELL", "pwd", startedAtMillis = 1,
            maxRuntimeMinutes = 2, onExit = "none", logWorkspacePath = null, runDirectory = "dir")
        val codec = BackgroundJobRecord.serializer()
        check(Json.decodeFromString(codec, Json.encodeToString(codec, old)).job().originStepId == null)
        val encoded = Json.encodeToString(codec, old.copy(originStepId = "step"))
        check(Json.decodeFromString(codec, encoded).job().originStepId == "step")
    }
}
