package com.promenar.infinity.ui.chat

import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.schedule.ScheduledTask

internal enum class ExecutionStatus { RUNNING, DONE, FAILED, TIMEOUT, INTERRUPTED, STOPPED, WAITING, REJECTED, SCHEDULED, PAUSED, CANCELLED, SKIPPED, QUEUED, UNKNOWN;

    val terminal: Boolean get() = when (this) {
        DONE, FAILED, TIMEOUT, INTERRUPTED, STOPPED, REJECTED, CANCELLED, SKIPPED -> true
        else -> false
    }
}

internal data class ExecutionRecord(
    val id: String, // 稳定标识，前台转后台不变
    val title: String,
    val command: String, // 经安全处理，非命令可展示工具名
    val status: ExecutionStatus,
    val start: Long, // 毫秒
    val turn: Int? = null, // 当前主会话的用户问题序号，从1开始
    val userMessageId: String? = null, // 可定位时才提供
    val duration: Long? = null, // 毫秒
    val output: String? = null, // 脱敏
    val exitCode: Int? = null,
    val agent: String? = null, // null 主智能体
    val host: String? = null,
    val tool: Boolean = false, // true 其他工具，false 命令
    val background: Boolean = false,
    val timed: Boolean = false,
    val job: BackgroundJob? = null, // 当前会话可操作作业
    val schedule: ScheduledTask? = null,
    val liveKey: String? = null, // 能够确认能查看前台输出时提供
    val logInfo: ExecutionLogInfo? = null,
) {
    val clearable get() = schedule == null && status.terminal
}
