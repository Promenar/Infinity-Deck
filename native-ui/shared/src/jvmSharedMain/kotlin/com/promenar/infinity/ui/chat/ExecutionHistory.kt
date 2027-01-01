package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.*
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.subagent.SubagentBatch
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.schedule.ScheduledTask
import com.promenar.infinity.ui.chat.components.AgentActivityState
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val historyLock = Mutex()

/** 本机仅记录已清空的身份摘要，不复制命令、输出或会话内容。 */
private fun MessageDigest.fingerprint(id: String) =
    digest(id.toByteArray()).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

internal fun clearedExecutions(previous: Set<String>, confirmed: List<ExecutionRecord>): Set<String> {
    val digest = MessageDigest.getInstance("SHA-256")
    return previous + confirmed.filter { it.clearable }.map { digest.fingerprint(it.id) }
}

internal fun visibleExecutions(rows: List<ExecutionRecord>, removed: Set<String>): List<ExecutionRecord> {
    if (removed.isEmpty()) return rows
    val digest = MessageDigest.getInstance("SHA-256")
    return rows.filterNot { (it.clearable || it.status == ExecutionStatus.UNKNOWN) && digest.fingerprint(it.id) in removed }
}

internal data class ExecutionHistory(
    val rows: List<ExecutionRecord>,
    val loading: Boolean,
    val clear: (List<ExecutionRecord>) -> Unit,
)

private data class Inputs(
    val messages: List<Message>,
    val jobs: List<BackgroundJob>,
    val schedules: List<ScheduledTask>,
    val generating: Boolean,
    val live: Set<String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun rememberExecutionHistory(
    sessionId: String?, visible: Boolean, messages: List<Message>, activity: AgentActivityState?,
    generating: Boolean, live: Set<String>,
    mode: ExecutionProjectionMode = ExecutionProjectionMode.FULL,
): ExecutionHistory = key(sessionId) {
    val access = activity?.access?.takeIf { it.sessionId == sessionId }
    val prefs = access?.executionPreferences
    val dao = access?.executionLedger
    val runs = access?.executionRuns
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val error = inspectorWords("无法读取或清空执行历史", "Could not read or clear execution history")
    val updated by rememberUpdatedState(Inputs(messages, activity?.jobs.orEmpty(), activity?.schedules.orEmpty(), generating, live))
    var rows by remember { mutableStateOf<List<ExecutionRecord>?>(null) }
    var rowsMode by remember { mutableStateOf<ExecutionProjectionMode?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    val storeKey = "session.$sessionId"
    LaunchedEffect(visible, mode, dao, prefs, runs, revision) {
        if (!visible || sessionId == null) {
            rows = null
            rowsMode = null
            return@LaunchedEffect
        }
        // SUMMARY -> FULL 升级期间保留已有摘要行，待后台全量投影算完后原地原子替换，避免闪空与抖动。
        val preservingSummary = rows != null &&
            rowsMode == ExecutionProjectionMode.SUMMARY &&
            mode == ExecutionProjectionMode.FULL
        if (rowsMode != mode && !preservingSummary) {
            rows = null
            rowsMode = null
        }
        try {
            val hidden = withContext(Dispatchers.IO) { prefs?.getStringSet(storeKey).orEmpty() }
            val entries = dao?.observeSessionExecutions(sessionId) ?: flowOf(emptyList())
            val changes = snapshotFlow { updated }.conflate()
            val batches = if (runs == null) flowOf(emptyList<SubagentBatch>()) else changes
                .map { executionBatchSteps(it.messages) }.distinctUntilChanged().flatMapLatest { steps ->
                    if (steps.isEmpty()) flowOf(emptyList())
                    else combine(steps.map { runs.observe(sessionId, it) }) { results ->
                        results.filterNotNull().filter { it.sessionId == sessionId }
                    }
                }
            combine(changes, entries, batches) { input, ledger, children ->
                val history = projectExecutions(
                    messages = input.messages,
                    jobs = input.jobs.filter { it.sessionId == sessionId },
                    schedules = input.schedules.filter { it.sessionId == sessionId },
                    generating = input.generating,
                    ledger = ledger,
                    activeKeys = input.live,
                    mode = mode,
                )
                val agents = projectSubagentExecutions(input.messages, children, input.live)
                visibleExecutions(if (agents.isEmpty()) history else (history + agents).sortedByDescending { it.start }, hidden)
            }.flowOn(Dispatchers.Default).collect {
                rows = it
                rowsMode = mode
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            rows = emptyList()
            rowsMode = mode
            notice?.show(InfinityNoticeSeverity.INFO, error, source = InfinityNoticeSource.COMMAND)
        }
    }
    ExecutionHistory(rows.orEmpty(), rows == null) { confirmed ->
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    historyLock.withLock {
                        val store = checkNotNull(prefs)
                        val next = clearedExecutions(store.getStringSet(storeKey).orEmpty(), confirmed)
                        store.edit(commit = true) { putStringSet(storeKey, next) }
                    }
                }
                revision++
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                notice?.show(InfinityNoticeSeverity.INFO, error, source = InfinityNoticeSource.COMMAND)
            }
        }
    }
}
