package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.generation.GenerationInteractionStore
import com.promenar.infinity.data.local.db.dao.RuntimeSessionLabel
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.local.inference.*
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.sync.engine.*
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.domain.generation.*
import com.promenar.infinity.domain.jobs.*
import com.promenar.infinity.domain.runtime.*
import com.promenar.infinity.domain.schedule.*
import com.promenar.infinity.domain.storage.*
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.ui.runtime.RuntimePhase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun fraction(done: Long, total: Long): Float? =
    if (done < 0 || total <= 0) null else (done.toDouble() / total).coerceIn(0.0, 1.0).toFloat()

/** 每个请求独占一个有界时间窗。计数回退或暂停过久时丢弃基线。 */
internal class MetricWindow {
    private var time = 0L
    private var value: Long? = null
    var points = emptyList<Float?>()
        private set
    fun push(current: Long?, now: Long): List<Float?> {
        val previous = value
        val dt = now - time
        if (dt > 2500 || dt <= 0) points = emptyList()
        val rate = if (previous != null && current != null && current >= previous && dt in 1..2500)
            (current - previous) * 1000f / dt else null
        value = current
        time = now
        points = (points + rate).takeLast(30)
        return points
    }
}

internal fun GenerationTaskSnapshot.phaseForCenter() = when (phase) {
    GenerationPhase.WAITING_APPROVAL, GenerationPhase.WAITING_INPUT -> APPROVAL
    GenerationPhase.QUEUED -> WAITING
    GenerationPhase.FAILED, GenerationPhase.PERSISTENCE_FAILED -> FAILED
    GenerationPhase.CANCELLED -> CANCELLED
    GenerationPhase.COMPLETED -> DONE
    else -> if (retry != null) WAITING else RUNNING
}

internal fun GenerationTaskSnapshot.stageName() = when (phase) {
    GenerationPhase.WAITING_INPUT -> "待回答"
    GenerationPhase.WAITING_APPROVAL -> "待审批"
    GenerationPhase.QUEUED -> "排队中"
    GenerationPhase.FAILED -> "失败"
    GenerationPhase.PERSISTENCE_FAILED -> "保存失败"
    GenerationPhase.COMPLETED -> "已完成"
    GenerationPhase.CANCELLED -> "已取消"
    else -> if (retry != null) "等待重试" else when (phase) {
        GenerationPhase.THINKING -> "思考中"
        GenerationPhase.STREAMING -> "生成中"
        GenerationPhase.POST_PROCESSING -> "整理中"
        GenerationPhase.EXECUTING_TOOLS -> "执行工具"
        GenerationPhase.CONNECTING -> "连接中"
        else -> "准备中"
    }
}

internal fun RemoteTransferTask.stage() = when (state) {
    RemoteTransferState.PAUSED -> PAUSED
    RemoteTransferState.QUEUED -> WAITING
    RemoteTransferState.FAILED -> FAILED
    RemoteTransferState.CANCELLED -> CANCELLED
    RemoteTransferState.SUCCEEDED -> DONE
    else -> RUNNING
}

internal fun LocalInferenceOperation.operationName() = when (kind) {
    LocalOperationKind.GENERATE -> "本地生成"
    LocalOperationKind.EMBED -> "向量嵌入"
    LocalOperationKind.RERANK -> "本地重排"
    LocalOperationKind.LOAD -> "加载模型"
    LocalOperationKind.UNLOAD -> "卸载模型"
    LocalOperationKind.PREPARE -> "准备模型"
}

internal fun BackgroundJob.stage() = when (state) {
    BackgroundJobState.RUNNING -> RUNNING
    BackgroundJobState.STOPPED -> CANCELLED
    BackgroundJobState.EXITED -> if (exitCode == 0) DONE else FAILED
    else -> FAILED
}

internal fun SyncUiSnapshot.stage() = when (session) {
    is SyncSessionState.Transfer, is SyncSessionState.Validating, SyncSessionState.Preparing, SyncSessionState.Connecting -> RUNNING
    is SyncSessionState.Failed -> FAILED
    SyncSessionState.Cancelled -> CANCELLED
    SyncSessionState.ReadyToRestart, is SyncSessionState.Pairing -> APPROVAL
    SyncSessionState.Completed -> DONE
    else -> WAITING
}

internal class RuntimeSources(
    val context: LegacyContext?,
    val coordinator: GenerationCoordinator,
    val interactions: GenerationInteractionStore,
    val sessions: SessionDao,
    val jobs: BackgroundJobController,
    val schedules: ScheduledTaskController,
    val transfers: RemoteTransferController,
    val sync: StateFlow<SyncUiSnapshot>,
    val realtime: StateFlow<RealtimeSyncStatus>,
    val engine: LocalInferenceEngine?,
    val queue: StateFlow<VectorizationQueue.QueueState>,
    val devices: com.promenar.infinity.data.sync.realtime.RealtimeSyncCoordinator? = null,
    val media: com.promenar.infinity.data.mediagen.queue.MediaGenerationDao? = null,
    val recording: Flow<com.promenar.infinity.recording.RecordingActivitySnapshot> = emptyFlow(),

)

internal data class ActivityInputs(
    val jobs: List<BackgroundJob>,
    val schedules: List<ScheduledTask>,
    val pending: Map<String,RuntimeSessionLabel>,
    val prompts: Set<String>,
    val unavailable: List<String> = emptyList(),
    val activities: List<RuntimeRow> = emptyList(),
)

internal data class Badge(val active: Int = 0, val pending: Int = 0, val failure: Boolean = false)

private val emptyRuntime = MutableStateFlow(LocalInferenceRuntime())
/** 隔离尚未就绪的模块，单个后台服务故障不能中断导航。 */
internal fun <T> Flow<T>.recoverSource(empty:T):Flow<T> = retryWhen { failure, attempt ->
    if (failure !is Exception || failure is CancellationException) return@retryWhen false
    emit(empty)
    if (attempt >= 2) return@retryWhen false
    delay(1000L shl attempt.toInt())
    true
}.catch { if(it !is Exception || it is CancellationException) throw it }

private fun <T> Flow<T>.optional(): Flow<T?> = map<T,T?> { it }.recoverSource(null)

internal fun RuntimeSources.withActivities(inputs: Flow<ActivityInputs>) = combine(
    inputs,
    (media?.runtimeMedia() ?: flowOf(emptyList())).optional(),
    recording.distinctUntilChanged().map { it.runtimeRows() }.onStart { emit(emptyList()) }.optional(),
    com.promenar.infinity.domain.runtime.WorkflowMonitor.shared.rows,
) { data, tasks, audio, runs ->
    data.copy(activities = tasks.orEmpty() + audio.orEmpty() + runs.map { it.row() },
        unavailable = data.unavailable + listOfNotNull(if (tasks == null) "媒体" else null, if (audio == null) "录音" else null))
}.flowOn(Dispatchers.IO)

internal fun RuntimeSources.inputs() = combine(
    jobs.observe(null).optional(), schedules.observe(null).optional(), interactions.pendingBySession,
) { j,s,i -> ActivityInputs(j.orEmpty(),s.orEmpty(),emptyMap(),i.keys,
        listOfNotNull(if(j==null)"后台作业" else null,if(s==null)"定时计划" else null)) }.flowOn(Dispatchers.IO)

/** 收起时只监听小型状态事件。速率、堆采样和曲线没有后台时钟。 */
internal fun RuntimeSources.badges(inputs: Flow<ActivityInputs>): Flow<Badge> {
    val tasks = combine(coordinator.activitySessions, inputs) { map, a ->
        val running = map.values.count { it.phaseForCenter() == RUNNING && it.sessionId !in a.prompts }
        Badge(running + a.jobs.count { it.state == BackgroundJobState.RUNNING })
    }.distinctUntilChanged()
    val fileCounts = transfers.tasks.map { files -> files.count { it.stage()==RUNNING } }.distinctUntilChanged()
    val transport = combine(fileCounts, sync, realtime) { files, s, r ->
        val busy = r.syncingPeerIds.isNotEmpty() || r.sendingPeerIds.isNotEmpty() || r.receivingPeerIds.isNotEmpty()
        Badge(files + (if (s.stage()==RUNNING) 1 else 0) + (if (busy) 1 else 0))
    }.distinctUntilChanged()
    val local = combine(engine?.runtime ?: emptyRuntime, queue) { e,q ->
        val indexing = q.isProcessing && q.currentTask != null
        val active = e.owner != null && !(indexing && e.owner.kind == LocalOperationKind.EMBED)
        Badge((if (active) 1 else 0)+(if(indexing) 1 else 0))
    }.distinctUntilChanged()
    val recordingCount = recording.distinctUntilChanged().map { it.runtimeRows().size }
        .onStart { emit(0) }.recoverSource(0).distinctUntilChanged()
    val mediaCount = media?.observeRuntimeCount()?.recoverSource(0)?.distinctUntilChanged() ?: flowOf(0)
    val workflowCount = com.promenar.infinity.domain.runtime.WorkflowMonitor.shared.rows
        .map { rows -> rows.count { !it.finished } }.distinctUntilChanged()
    val extra = combine(recordingCount, mediaCount, workflowCount) { audio, video, workflows ->
        audio + video + workflows
    }
    return combine(tasks,transport,local,extra) { a,b,c,more ->
        Badge(a.active+b.active+c.active+more)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)
}

private val clockFormat = DateTimeFormatter.ofPattern("MM/dd HH:mm")
internal fun timeLabel(ms: Long?): String = if (ms == null || ms <= 0) "" else
    clockFormat.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
internal fun decimal(value: Float?) = value?.let { String.format(Locale.ROOT,"%.1f",it) } ?: "—"
internal fun mib(bytes: Long) = decimal(bytes/1048576f) + " MiB"

internal data class RuntimeRow(val data: RuntimeActivity, val at: Long, val session: String? = null)
internal data class RuntimeFrame(
    val rows: List<RuntimeRow> = emptyList(),
    val channels: List<RuntimeChannel> = emptyList(),
    val process: RuntimeChannel? = null,
) {
    val jobs = rows.map { it.data }.filterNot { it.ended }
    val history = rows.map { it.data }.filter { it.ended }
}
