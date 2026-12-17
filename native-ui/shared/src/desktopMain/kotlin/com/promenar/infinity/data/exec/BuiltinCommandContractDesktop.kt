package com.promenar.infinity.data.exec

import com.promenar.infinity.desktop.HeadTailBoundedBuffer
import com.promenar.infinity.domain.tool.CommandTruncation
import com.promenar.infinity.domain.tool.ToolOutputStream

actual class PlatformCommandMemoryWatch private constructor()

actual interface LegacyCommandPtyFactory

internal actual fun defaultCommandPtyFactory(): LegacyCommandPtyFactory = object : LegacyCommandPtyFactory {}
internal actual fun startCommandPty(factory: LegacyCommandPtyFactory, argv: List<String>, directory: java.io.File, environment: Map<String, String>): Process =
    throw UnsupportedOperationException("命令工具的桌面交互终端由平台装配")

internal actual fun commandTerminalText(limit: Int): CommandTerminalText = desktopCommandTerminalText(limit, null)

internal fun desktopCommandTerminalText(limit: Int, transform: CommandOutputTransform?): CommandTerminalText =
    DesktopCommandTerminalText(limit, transform?.normalized?.invoke(), transform?.snapshot)

/** 命令记录保留可读文本和当前提示，响应常用查询，过滤可跨读取块的 ANSI 控制序列。 */
private class DesktopCommandTerminalText(
    limit: Int,
    private val normalized: CommandOutputTransform?,
    private val preview: ((String) -> String)?,
) : CommandTerminalText {
    private enum class Escape { TEXT, START, INTERMEDIATE, CSI, STRING, STRING_END }

    private val history = HeadTailBoundedBuffer(limit)
    private val line = StringBuilder()
    private val sequence = StringBuilder()
    private val replies = StringBuilder()
    private var escape = Escape.TEXT
    private var carriage = false
    private var committedLength = 0L
    private var columnOffset = 0L
    private var row = 1

    @Synchronized override fun accept(text: String, onOutput: ((String) -> Unit)?): String {
        val committed = StringBuilder()
        val events = onOutput?.let { StringBuilder() }
        for (character in text) {
            when {
                escape != Escape.TEXT -> consumeEscape(character)
                character == '\u001b' -> escape = Escape.START
                character == '\u009b' -> begin(Escape.CSI, '[')
                character == '\u009d' -> begin(Escape.STRING, ']')
                character == '\r' -> { carriage = true; events?.append(character) }
                character == '\n' -> {
                    commit(committed, newline = true)
                    events?.append(character)
                    row = (row + 1).coerceAtMost(ROWS)
                    columnOffset = 0
                    carriage = false
                }
                character == '\b' && line.isNotEmpty() -> {
                    val last = line.codePointBefore(line.length)
                    line.setLength(line.length - Character.charCount(last))
                    events?.append(character)
                }
                character == '\t' || !character.isISOControl() -> {
                    if (carriage) { line.clear(); carriage = false }
                    line.append(character)
                    events?.append(character)
                    if (line.length >= MAX_PENDING_LINE && !character.isHighSurrogate()) {
                        columnOffset += line.length
                        commit(committed, newline = false)
                    }
                }
            }
        }
        events?.takeIf { it.isNotEmpty() }?.let { onOutput?.invoke(it.toString()) }
        return collect(committed.toString())
    }

    private fun commit(target: StringBuilder, newline: Boolean) {
        target.append(line)
        if (newline) target.append('\n')
        line.clear()
    }

    private fun collect(text: String, final: Boolean = false): String {
        if (text.isEmpty() && !final) return ""
        val safe = if (normalized == null) text else {
            normalized.accept(ToolOutputStream.STDOUT, text) +
                if (final) normalized.finish(ToolOutputStream.STDOUT) else ""
        }
        history.append(safe.toByteArray(Charsets.UTF_8))
        committedLength += text.length
        return safe
    }

    private fun begin(state: Escape, prefix: Char) {
        sequence.clear().append(prefix)
        escape = state
    }

    private fun consumeEscape(character: Char) {
        if (escape == Escape.START) {
            when (character) {
                '[' -> begin(Escape.CSI, character)
                ']', 'P', 'X', '_', '^' -> begin(Escape.STRING, character)
                in ' '..'/' -> escape = Escape.INTERMEDIATE
                else -> escape = Escape.TEXT
            }
            return
        }
        if (sequence.length < 64) sequence.append(character)
        val next = when (escape) {
            Escape.CSI -> if (character in '@'..'~') Escape.TEXT else Escape.CSI
            Escape.STRING -> when (character) {
                '\u0007', '\u009c' -> Escape.TEXT
                '\u001b' -> Escape.STRING_END
                else -> Escape.STRING
            }
            Escape.STRING_END -> if (character == '\\') Escape.TEXT else Escape.STRING
            Escape.INTERMEDIATE -> if (character in '0'..'~') Escape.TEXT else Escape.INTERMEDIATE
            else -> Escape.TEXT
        }
        if (next == Escape.TEXT) {
            if (escape != Escape.INTERMEDIATE) answer(sequence.toString())
            sequence.clear()
        }
        escape = next
    }

    private fun answer(body: String) {
        if (body == "[2K" || body == "[K" && carriage || body == "[0K" && carriage) line.clear()
        val response = when (body) {
            "[6n", "[?6n" -> {
                val column = if (carriage) 1 else (columnOffset + line.length) % COLUMNS + 1
                val privateMode = if (body == "[?6n") "?" else ""
                "\u001b[${privateMode}$row;${column}R"
            }
            "[5n" -> "\u001b[0n"
            "[c", "[0c" -> "\u001b[?1;2c"
            "[>c", "[>0c" -> "\u001b[>0;10;0c"
            "[18t" -> "\u001b[8;$ROWS;${COLUMNS}t"
            else -> when {
                body.startsWith("]10;?") -> "\u001b]10;rgb:ffff/ffff/ffff" + oscTerminator(body)
                body.startsWith("]11;?") -> "\u001b]11;rgb:0000/0000/0000" + oscTerminator(body)
                else -> null
            }
        }
        if (response != null) replies.append(response)
    }

    private fun oscTerminator(body: String) = if (body.endsWith('\u0007')) "\u0007" else "\u001b\\"

    @Synchronized override fun snapshot(): BuiltinCommandOutput {
        val current = line.toString()
        val result = history.snapshot((normalized?.snapshot?.invoke(current) ?: preview?.invoke(current) ?: current).toByteArray(Charsets.UTF_8))
        return BuiltinCommandOutput(
            null, false, result.text, "", committedLength + line.length, 0,
            result.truncation != null, false, truncation = result.truncation ?: CommandTruncation.TAIL_REMOVED,
        )
    }

    @Synchronized override fun finish(): String = collect(line.toString(), final = true).also { line.clear() }

    @Synchronized override fun takeReplies(): String = replies.toString().also { replies.clear() }

    companion object {
        const val ROWS = 24
        const val COLUMNS = 80
        const val MAX_PENDING_LINE = 8_192
    }
}

internal actual fun commandMemoryExceeded(watch: CommandMemoryWatch, group: Int?, nowMillis: Long): Boolean = false
internal actual fun commandPeakMemoryBytes(watch: CommandMemoryWatch): Long? = null
