package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.CommandOutputTransform
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.utils.SensitiveDataRedactor

/** 保留原有保密槽过滤。终端先解释控制序列，再分别过滤日志、实时事件和当前行。 */
internal fun desktopHostOutput(
    base: CommandOutputTransform?,
    terminal: Boolean,
    events: ((ToolOutputStream, String) -> Unit)? = null,
): CommandOutputTransform {
    if (!terminal) return hostLines(base, events)
    return CommandOutputTransform(
        accept = { stream, text -> base?.accept?.invoke(stream, text) ?: text },
        finish = { stream -> base?.finish?.invoke(stream).orEmpty() },
        snapshot = { text -> base?.snapshot?.invoke(text) ?: text },
        normalized = { hostLines(base?.normalized?.invoke()) },
    )
}

private fun hostLines(
    base: CommandOutputTransform?,
    events: ((ToolOutputStream, String) -> Unit)? = null,
): CommandOutputTransform {
    val filters = ToolOutputStream.entries.associateWith { HostLineFilter() }
    val changes = events?.let { ToolOutputStream.entries.associateWith { HostOutputChanges() } }
    return CommandOutputTransform(
        accept = { stream, text ->
            val filter = filters.getValue(stream)
            val complete = filter.accept(base?.accept?.invoke(stream, text) ?: text)
            changes?.getValue(stream)?.next(complete, filter.preview(""))?.takeIf(String::isNotEmpty)?.let {
                events?.invoke(stream, it)
            }
            complete
        },
        finish = { stream ->
            val filter = filters.getValue(stream)
            val complete = filter.accept(base?.finish?.invoke(stream).orEmpty()) + filter.finish()
            changes?.getValue(stream)?.next(complete, "")?.takeIf(String::isNotEmpty)?.let { events?.invoke(stream, it) }
            complete
        },
        snapshot = { text ->
            filters.getValue(ToolOutputStream.STDOUT).preview(base?.snapshot?.invoke(text) ?: text)
        },
    )
}

/** 事件订阅只接收新内容，已发出的行内提示不能在下一块或进程退出时再次命中。 */
internal class HostOutputChanges {
    private var previous = ""

    fun next(complete: String, preview: String): String {
        val current = complete + preview
        val added = when {
            current.startsWith(previous) -> current.substring(previous.length)
            // 脱敏使当前行改写时丢弃不确定的差异，只发布下一行起的新增内容。
            '\n' in complete -> "\n" + complete.substringAfter('\n') + preview
            else -> "\r"
        }
        previous = preview
        return added
    }
}

/** 超长逻辑行整体省略。跨分块保留的尾部仅用于识别密钥起止标记。 */
private class HostLineFilter {
    private val pending = StringBuilder()
    private var keyLabel: String? = null
    private var overflow = false

    fun accept(text: String): String = buildString {
        for (char in text) {
            pending.append(char)
            if (char == '\n') append(finish())
            else if (pending.length >= MAX_LINE && !char.isHighSurrogate()) {
                val line = SensitiveDataRedactor.normalizeCommandLine(pending.toString())
                scanMarkers(line)
                pending.clear().append(line.takeLast(MARKER_TAIL))
                overflow = true
            }
        }
    }

    fun finish(): String {
        if (pending.isEmpty() && !overflow) return ""
        val line = SensitiveDataRedactor.normalizeCommandLine(pending.toString())
        pending.clear()
        val wasHidden = keyLabel != null
        val wasLong = overflow
        overflow = false
        val hasMarker = scanMarkers(line)
        return when {
            wasHidden -> ""
            hasMarker || wasLong -> SensitiveDataRedactor.OMITTED_SECRET + "\n"
            else -> SensitiveDataRedactor.redactCommandLine(line)
        }
    }

    private fun scanMarkers(line: String): Boolean {
        if ("-----" !in line) return false
        var found = false
        for (marker in KEY_MARKER.findAll(line)) {
            found = true
            val (kind, label) = marker.destructured
            if (kind.equals("BEGIN", ignoreCase = true)) {
                if (keyLabel == null) keyLabel = label
            } else if (label.equals(keyLabel, ignoreCase = true)) keyLabel = null
        }
        return found
    }

    fun preview(text: String): String =
        if (overflow || keyLabel != null) "" else SensitiveDataRedactor.redactCommandLine(pending.toString() + text)

    private companion object {
        const val MAX_LINE = 65_536
        const val MARKER_TAIL = 128
        val KEY_MARKER = Regex("""-----(BEGIN|END) ([A-Z0-9 -]{0,64}PRIVATE KEY(?: BLOCK)?)-----""", RegexOption.IGNORE_CASE)
    }
}
