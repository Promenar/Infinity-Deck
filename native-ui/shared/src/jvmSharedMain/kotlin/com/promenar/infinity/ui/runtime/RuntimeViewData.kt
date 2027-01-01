package com.promenar.infinity.ui.runtime

enum class RuntimeKind { COPY, AGENT, SCHEDULE, SYNC, TRANSFER, MODEL, INDEX, PERMISSION, MEDIA, WORKFLOW, RECORDING }
enum class RuntimePhase { WAITING, RUNNING, PAUSED, APPROVAL, FAILED, DONE, CANCELLED }

/** 稳定 ID 在当前活动与历史之间共享。仅传入有真实处理入口的操作。 */
data class RuntimeActivity(
    val id: String,
    val kind: RuntimeKind,
    val title: String,
    val source: String,
    val detail: String,
    val time: String,
    val phase: RuntimePhase,
    val label: String = phase.labelFor(kind),
    val fraction: Float? = null,
    val measure: String = "",
    val events: List<String> = emptyList(),
    val action: String? = null,
    val locate: String? = null,
    val unknown: Boolean = false,
    val cancellable: Boolean = false,
) {
    val attention get() = phase == RuntimePhase.APPROVAL || phase == RuntimePhase.FAILED
    val ended get() = phase == RuntimePhase.DONE || phase == RuntimePhase.CANCELLED
}

/** 从旧到新的最近 30 个每秒采样。缺测给 null，step 为采样序号。 */
data class RuntimeMeter(
    val id: String,
    val title: String,
    val label: String,
    val value: String,
    val unit: String,
    val state: String,
    val running: Int = 0,
    val waiting: Int = 0,
    val attention: Int = 0,
    val trace: List<Float?> = emptyList(),
    val fraction: Float? = null,
    val live: Boolean = false,
    val warning: Boolean = false,
    val step: Int = 0,
    val notes: List<Pair<String, String>> = emptyList(),
)

data class RuntimeChannel(
    val meter: RuntimeMeter,
    val section: String,
    val summary: String,
    val fields: List<Pair<String, String>> = emptyList(),
    val source: String = "",
    val jobId: String? = null,
    val canUnload: Boolean = false,
)

internal fun RuntimePhase.labelFor(kind: RuntimeKind): String = when (this) {
        RuntimePhase.WAITING -> if (kind == RuntimeKind.SCHEDULE) "已计划" else "排队中"
        RuntimePhase.RUNNING -> "运行中"
        RuntimePhase.PAUSED -> "已暂停"
        RuntimePhase.APPROVAL -> "待审批"
        RuntimePhase.FAILED -> "失败"
        RuntimePhase.DONE -> "已完成"
        RuntimePhase.CANCELLED -> "已取消"
    }
