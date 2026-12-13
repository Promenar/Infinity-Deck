package com.promenar.infinity.data.jobs

import java.io.File

interface TermuxJobsPort {
    fun validate(source: String, workdir: String?, stdin: String?)
    suspend fun start(id: String, source: String, workdir: String?, stdin: String?, minutes: Int, workspace: File?): TermuxJobLocation
    suspend fun recover(id: String, workspace: File?): TermuxJobLocation?
    suspend fun inspect(handle: TermuxJobLocation): TermuxJobReceipt
    suspend fun stop(id: TermuxJobLocation): TermuxJobReceipt
    suspend fun stopUnconfirmed(id: String, workspace: File?): TermuxJobReceipt?
    suspend fun migrateCompleted(id: String, workspace: File?, handle: TermuxJobLocation): TermuxJobLocation
}

data class TermuxJobLocation(val directory: String, val pid: Int)

data class TermuxJobReceipt(
    val exitCode: Int?,
    val alive: Boolean,
    val logTail: String,
    val truncated: Boolean,
    val timedOut: Boolean,
    val stopped: Boolean,
    val logBytes: Long?,
)
