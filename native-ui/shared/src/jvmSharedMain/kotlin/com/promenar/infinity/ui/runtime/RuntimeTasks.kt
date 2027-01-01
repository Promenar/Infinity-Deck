package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.mediagen.queue.MediaGenerationDao
import com.promenar.infinity.data.mediagen.queue.MediaTaskCodec
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.domain.runtime.WorkflowMonitor
import com.promenar.infinity.recording.RecordingActivitySnapshot
import com.promenar.infinity.ui.runtime.RuntimePhase.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*

/** 阶段只由所属任务系统给出。会话、录音和工作流的标识各自独立。 */
internal fun RecordingActivitySnapshot.runtimeRows(): List<RuntimeRow> = buildList {
    fun stage(key: String, id: String?, title: String) {
        if (id == null) return
        add(RuntimeRow(RuntimeActivity("record:$key:$id", RuntimeKind.RECORDING, title, "录音",
            title, "", RUNNING, locate = "打开录音"), 0))
    }
    stage("capture", activeId ?: "".takeIf { opening }, if (activeId == null) "正在打开录音" else "录音中")
    stage("speech", recognizingId, "语音转写")
    stage("organize", organizingId, "整理录音")
    stage("refine", refiningId, "精修转写")
    stage("speaker", speakerAnalysisId, "区分发言人")
}

internal fun mediaRuntimeRow(id: String, group: MediaGroup, model: String, state: MediaTaskState,
    failure: MediaTaskFailure?, progress: Float?, at: Long, archived: Boolean, node: Boolean = false): RuntimeRow? {
    if (archived || state == MediaTaskState.AWAITING_APPROVAL) return null
    val pending = state == MediaTaskState.RESULT_UNKNOWN || state == MediaTaskState.FAILED &&
        failure in setOf(MediaTaskFailure.POLL,MediaTaskFailure.SUBMISSION_UNKNOWN)
    val phase = when {
        pending -> PAUSED
        state == MediaTaskState.QUEUED -> WAITING
        state == MediaTaskState.COMPLETED -> DONE
        state == MediaTaskState.CANCELED -> CANCELLED
        state == MediaTaskState.DOWNLOAD_FAILED || state == MediaTaskState.FAILED -> FAILED
        else -> RUNNING
    }
    val detail = when {
        failure == MediaTaskFailure.POLL && pending -> "查询中断，远端状态待核实"
        pending -> "未收到提交回执，远端可能已受理"
        state == MediaTaskState.DOWNLOAD_FAILED -> "远端已生成，本地下载失败"
        phase == CANCELLED -> "本地已取消"
        phase == DONE -> "已保存到本机"
        phase == WAITING -> "等待提交"
        state == MediaTaskState.SUBMITTING -> "正在提交"
        state == MediaTaskState.DOWNLOADING -> "已生成，正在下载"
        failure == MediaTaskFailure.CHANNEL_UNAVAILABLE -> "生成通道不可用"
        failure == MediaTaskFailure.INVALID_OUTPUT -> "产物校验失败"
        phase == FAILED -> if (failure == MediaTaskFailure.REMOTE) "远端生成失败" else "生成失败"
        else -> "生成中"
    }
    val category = when (group) {
        MediaGroup.VIDEO -> "视频"
        MediaGroup.IMAGE -> "图像"
        MediaGroup.SPEECH -> "语音"
        MediaGroup.MUSIC -> "音乐"
    }
    val value = progress?.takeIf { state == MediaTaskState.RUNNING && it.isFinite() && it in 0f..1f }
    return RuntimeRow(RuntimeActivity("media:$id", RuntimeKind.MEDIA, category + "生成 · " + model.take(60).ifBlank { id.takeLast(6) },
        category, detail, timeLabel(at), phase, if (pending) "待核实" else phase.labelFor(RuntimeKind.MEDIA),
        fraction = value, measure = measure(value, if (node) "当前节点" else "服务端"),
        events = listOf("任务尾号 " + id.takeLast(6)), unknown = pending), at)
}

private fun measure(value: Float?, label: String) = value?.let { "$label " + (it * 100).toInt() + "%" }.orEmpty()

internal fun MediaGenerationDao.runtimeMedia(): Flow<List<RuntimeRow>> = flow {
    val cache = mutableMapOf<String, Pair<Long, RuntimeRow?>>()
    observeRuntimeTasks().collect { items ->
        cache.keys.retainAll(items.mapTo(hashSetOf()) { it.id })
        emit(items.mapNotNull { item ->
            val old = cache[item.id]
            if (old != null && old.first == item.updatedAt && old.second?.data?.ended == true) return@mapNotNull old.second
            val record = try { MediaTaskCodec.decode(item.recordJson) } catch (_: IllegalArgumentException) { return@mapNotNull null }
            val t = record.task
            val row = mediaRuntimeRow(t.id, record.channel.group, record.modelId, t.state, t.failure, t.progress,
                record.updatedAt, record.historyOnly, record.channel.id.startsWith("comfy:"))
            cache[item.id] = item.updatedAt to row
            row
        })
    }
}.distinctUntilChanged().flowOn(Dispatchers.IO)

internal fun WorkflowMonitor.Event.row(): RuntimeRow {
    val stage = when { cancelled -> CANCELLED; failed -> FAILED; finished -> DONE; else -> RUNNING }
    return RuntimeRow(RuntimeActivity("workflow:$id", RuntimeKind.WORKFLOW, "工作流 #$id", "工作流",
        when (stage) {
            DONE -> "执行完成"
            FAILED -> "执行未完成"
            CANCELLED -> "本地已取消"
            else -> if (fraction == null) "执行中" else "当前阶段"
        }, timeLabel(at), stage, fraction = fraction, measure = measure(fraction,"当前阶段"), locate = "打开会话"),
        at, session)
}
