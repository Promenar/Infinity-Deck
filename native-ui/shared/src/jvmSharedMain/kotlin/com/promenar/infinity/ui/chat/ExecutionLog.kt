package com.promenar.infinity.ui.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 仅保留脱敏后输出中的分流偏移，不在执行缓存中复制整份日志。 */
internal data class ExecutionLogInfo(
    val stderrStart: Int?,
    val truncated: Boolean,
    val sourceBase: String?,
)

internal enum class LogStream { ALL, OUT, ERR }

internal data class ExecutionSourceLocation(val path: String, val line: Int)

private val diagnostic = Regex(
    """(?:^|[\s:\[])(?:[\w.]*?(?:Error|Exception)|fatal|panic|failed|错误|失败)(?=$|[\s:：/\]\(])""",
    RegexOption.IGNORE_CASE,
)

private val sourceReference = Regex(
    """(?:^|[\s("'\[])(?:\./)?([\p{L}\p{N}_./-]+):([0-9]+)(?=[:\s)"'\]]|$)""",
)

internal fun isExecutionRelativePath(path: String): Boolean =
    path.length in 1..1024 && validReferencePath(path) && path.split('/').all { part ->
        part.isNotEmpty() && part != "." && part != ".." &&
            part.all { it.isLetterOrDigit() || it in "_.-" }
    }

/** 只提取候选，实际打开前由工作区核验归属、文件和行数。 */
internal fun executionSourceLocation(text: String): ExecutionSourceLocation? {
    for (match in sourceReference.findAll(text)) {
        val path = match.groupValues[1]
        val number = match.groupValues[2].toIntOrNull() ?: continue
        if (number > 0 && isExecutionRelativePath(path) && (path.contains('/') || '.' in path)) {
            return ExecutionSourceLocation(path, number)
        }
    }
    return null
}

/** 按已保存的 stdout、stderr 顺序编号，切换流时保持位置，不推测两路输出的时间关系。 */
internal class ExecutionLog(row: ExecutionRecord) {
    private val info = row.logInfo
    val truncated = info?.truncated == true
    val split = info != null
    val lines: List<String>
    private val stderrStart: Int
    val error: Int?

    init {
        val output = row.output.orEmpty()
        val offset = info?.stderrStart ?: output.length
        val stdout = output.substring(0, offset).logLines()
        stderrStart = stdout.size
        lines = if (offset == output.length) stdout else stdout + output.substring(offset).logLines()
        error = if (ExecutionFilter.ERRORS.accepts(row)) {
            range(LogStream.ERR).firstOrNull { diagnostic.containsMatchIn(lines[it]) }
                ?: range(LogStream.OUT).firstOrNull { diagnostic.containsMatchIn(lines[it]) }
        } else null
    }

    private fun String.logLines(): List<String> = when {
        isEmpty() -> emptyList()
        endsWith('\n') || endsWith('\r') -> lines().dropLast(1)
        else -> lines()
    }

    fun range(stream: LogStream): IntRange = when (stream) {
        LogStream.ALL -> lines.indices
        LogStream.OUT -> 0 until stderrStart
        LogStream.ERR -> stderrStart until lines.size
    }

    fun source(index: Int): ExecutionSourceLocation? {
        val base = info?.sourceBase ?: return null
        val location = executionSourceLocation(lines.getOrNull(index) ?: return null) ?: return null
        return if (base.isEmpty()) location else location.copy(path = "$base/${location.path}")
    }

    suspend fun find(stream: LogStream, term: String): IntArray = withContext(Dispatchers.Default) {
        if (term.isBlank()) return@withContext IntArray(0)
        val range = range(stream)
        val result = IntArray(range.last - range.first + 1)
        var count = 0
        for (index in range) {
            if (index % 256 == 0) ensureActive()
            if (lines[index].contains(term, ignoreCase = true)) result[count++] = index
        }
        result.copyOf(count)
    }
}
