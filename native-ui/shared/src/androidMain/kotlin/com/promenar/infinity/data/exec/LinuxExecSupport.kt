package com.promenar.infinity.data.exec

import com.promenar.infinity.domain.linux.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.logging.Logger

/** 来源检测是尽力记录；命令取消后也完成结束快照，不吞掉执行本身的取消。 */
internal class LinuxExecProvenance(private val provenance: LinuxPackageProvenance?) {
    suspend fun before(): Set<String>? = withContext(Dispatchers.IO) {
        try { provenance?.worldSnapshot() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { logger.warning("Linux 软件包来源起始快照失败"); null }
    }

    suspend fun after(before: Set<String>?, sessionId: String?, title: String?) = withContext(NonCancellable + Dispatchers.IO) {
        if (provenance == null) return@withContext
        try {
            val after = provenance.worldSnapshot()
            if (before != null && after != null && (after - before).isNotEmpty() && sessionId != null) {
                provenance.attributeNewPackages(before, LinuxPackageOrigin.Agent(sessionId, title))
            }
        } catch (_: Exception) { logger.warning("Linux 软件包来源结束记录失败") }
    }

    private companion object { val logger: Logger = Logger.getLogger(LinuxExecProvenance::class.java.name) }
}
