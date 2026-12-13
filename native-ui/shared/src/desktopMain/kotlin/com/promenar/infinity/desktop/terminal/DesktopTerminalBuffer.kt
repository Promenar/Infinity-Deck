package com.promenar.infinity.desktop.terminal

sealed interface TerminalColor {
    data object Default : TerminalColor
    data class Ansi16(val index: Int) : TerminalColor
    data class Indexed256(val index: Int) : TerminalColor
    data class Rgb(val r: Int, val g: Int, val b: Int) : TerminalColor
}

data class TerminalStyle(
    val foreground: TerminalColor = TerminalColor.Default,
    val background: TerminalColor = TerminalColor.Default,
    val bold: Boolean = false,
    val faint: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val inverse: Boolean = false,
)

data class TerminalCell(
    val codePoint: Int = ' '.code,
    val width: Int = 1,
    val style: TerminalStyle = TerminalStyle(),
    val combining: String = "",
) {
    internal fun appendTo(text: StringBuilder) {
        if (width != 0) text.appendCodePoint(codePoint).append(combining)
    }
}

data class TerminalLineSnapshot(val cells: List<TerminalCell>) {
    private val contentHash = cells.hashCode()

    override fun hashCode(): Int = contentHash
}

data class TerminalScreenSnapshot(
    val columns: Int,
    val rows: Int,
    val lines: List<TerminalLineSnapshot>,
    val scrollbackRows: Int,
    val cursorRow: Int,
    val cursorColumn: Int,
    val cursorVisible: Boolean,
    val title: String,
    val alternateScreen: Boolean,
    val scrollOffset: Int,
)

/** 所有可变屏幕状态由缓冲区持有。对外快照只复制自上次快照以来变化的行。 */
class DesktopTerminalBuffer(columns: Int, rows: Int, private val historyLimit: Int = 5_000) {
    private class Line(columns: Int, blank: TerminalCell = EMPTY_CELL) {
        var cells = Array(columns) { blank }
        private var cached: TerminalLineSnapshot? = null

        fun edit(action: (Array<TerminalCell>) -> Unit) {
            cached = null
            action(cells)
        }

        fun resize(columns: Int) {
            if (columns == cells.size) return
            cells = Array(columns) { cells.getOrElse(it) { EMPTY_CELL } }
            repairWideCells(cells, EMPTY_CELL)
            cached = null
        }

        fun snapshot(columns: Int = cells.size): TerminalLineSnapshot {
            cached?.takeIf { it.cells.size == columns }?.let { return it }
            val visible = if (columns == cells.size) cells else {
                Array(columns) { cells.getOrElse(it) { EMPTY_CELL } }.also { repairWideCells(it, EMPTY_CELL) }
            }
            return TerminalLineSnapshot(java.util.Collections.unmodifiableList(visible.toList())).also { cached = it }
        }
    }

    private data class Cursor(
        var row: Int = 0,
        var column: Int = 0,
        var style: TerminalStyle = TerminalStyle(),
        var wrapPending: Boolean = false,
    )

    private class Screen(columns: Int, rows: Int) {
        val lines = MutableList(rows) { Line(columns) }
        val cursor = Cursor()
        var savedCursor = Cursor()
        var top = 0
        var bottom = rows - 1

        fun resize(columns: Int, rows: Int) {
            while (lines.size > rows) lines.removeAt(lines.lastIndex)
            while (lines.size < rows) lines.add(Line(columns))
            lines.forEach { it.resize(columns) }
            top = 0
            bottom = rows - 1
            for (position in listOf(cursor, savedCursor)) {
                position.row = position.row.coerceIn(0, rows - 1)
                position.column = position.column.coerceIn(0, columns - 1)
                position.wrapPending = false
            }
        }
    }

    private enum class Parser { TEXT, ESCAPE, ESCAPE_INTERMEDIATE, CSI, OSC, OSC_ESCAPE, IGNORE, IGNORE_ESCAPE }

    private var columns = checkedDimension(columns)
    private var rows = checkedDimension(rows)
    private var primary = Screen(this.columns, this.rows)
    private var alternate: Screen? = null
    private val active get() = alternate ?: primary
    private val cursor get() = active.cursor
    private val history = ArrayDeque<Line>()
    private var cursorVisible = true
    private var title = ""
    private var originMode = false
    private var autoWrap = true
    private var insertMode = false
    private var parser = Parser.TEXT
    private val sequence = StringBuilder()
    private val decoder = Utf8Decoder()

    init {
        require(historyLimit in 0..5_000)
    }

    fun feed(text: String): List<ByteArray> = feed(text.encodeToByteArray())

    @Synchronized
    fun feed(bytes: ByteArray, length: Int = bytes.size): List<ByteArray> {
        require(length in 0..bytes.size)
        val responses = mutableListOf<ByteArray>()
        for (index in 0 until length) decoder.accept(bytes[index].toInt() and 255) { point ->
            consume(point, responses)
        }
        return responses
    }

    @Synchronized
    fun resize(cols: Int, rows: Int) {
        val newColumns = checkedDimension(cols)
        val newRows = checkedDimension(rows)
        if (newColumns == columns && newRows == this.rows) return
        columns = newColumns
        this.rows = newRows
        primary.resize(columns, rows)
        alternate?.resize(columns, rows)
    }

    @Synchronized
    fun snapshot(scrollOffset: Int = 0): TerminalScreenSnapshot {
        val historyRows = if (alternate == null) history.size else 0
        val offset = scrollOffset.coerceIn(0, historyRows)
        val start = historyRows - offset
        val lines = List(rows) { row ->
            val index = start + row
            if (index < historyRows) {
                history[index].snapshot(columns)
            } else {
                active.lines[index - historyRows].snapshot()
            }
        }
        return TerminalScreenSnapshot(
            columns, rows, lines, historyRows, cursor.row + offset, cursor.column,
            cursorVisible && cursor.row + offset < rows, title, alternate != null, offset,
        )
    }

    @Synchronized
    fun extractVisibleText(): String = active.lines.joinToString("\n", transform = ::lineText)

    @Synchronized
    fun extractScrollbackText(): String = history.joinToString("\n", transform = ::lineText)

    @Synchronized
    fun windowTitle(): String = title

    @Synchronized
    internal fun copyText(): String = buildList {
        history.mapTo(this, ::lineText)
        active.lines.mapTo(this, ::lineText)
    }.joinToString("\n")

    private fun lineText(line: Line): String = buildString {
        line.cells.forEach { it.appendTo(this) }
    }.trimEnd(' ')

    private fun consume(point: Int, responses: MutableList<ByteArray>) {
        if (point == 0x18 || point == 0x1a) {
            parser = Parser.TEXT
            sequence.clear()
            return
        }
        if (point == ESC && parser !in STRING_STATES) {
            sequence.clear()
            parser = Parser.ESCAPE
            return
        }
        if (point < 0x20 && parser !in STRING_STATES) {
            control(point)
            return
        }
        when (parser) {
            Parser.TEXT -> when (point) {
                0x84 -> index()
                0x85 -> { cursor.column = 0; index() }
                0x8d -> reverseIndex()
                0x90, 0x98, 0x9e, 0x9f -> parser = Parser.IGNORE
                0x9b -> parser = Parser.CSI
                0x9d -> parser = Parser.OSC
                in 0x7f..0x9f -> Unit
                else -> print(point)
            }
            Parser.ESCAPE -> escape(point)
            Parser.ESCAPE_INTERMEDIATE -> if (point in 0x30..0x7e) parser = Parser.TEXT
            Parser.CSI -> when (point) {
                in 0x40..0x7e -> {
                    csi(point.toChar(), sequence.toString(), responses)
                    parser = Parser.TEXT
                    sequence.clear()
                }
                in 0x20..0x3f -> if (sequence.length < 256) sequence.append(point.toChar()) else {
                    sequence.clear()
                    parser = Parser.ESCAPE_INTERMEDIATE
                }
            }
            Parser.OSC -> when (point) {
                0x07, 0x9c -> finishOsc()
                ESC -> parser = Parser.OSC_ESCAPE
                else -> if (point >= 0x20 && sequence.length < 4096) sequence.appendCodePoint(point)
            }
            Parser.OSC_ESCAPE -> if (point == '\\'.code || point == 0x9c) finishOsc() else {
                sequence.clear()
                parser = Parser.ESCAPE
                escape(point)
            }
            Parser.IGNORE -> when (point) {
                ESC -> parser = Parser.IGNORE_ESCAPE
                0x9c -> parser = Parser.TEXT
            }
            Parser.IGNORE_ESCAPE -> parser = when (point) {
                '\\'.code, 0x9c -> Parser.TEXT
                ESC -> Parser.IGNORE_ESCAPE
                else -> Parser.IGNORE
            }
        }
    }

    private fun control(point: Int) {
        when (point) {
            '\r'.code -> { cursor.column = 0; cursor.wrapPending = false }
            '\n'.code, 0x0b, 0x0c -> index()
            '\b'.code -> move(cursor.row, cursor.column - 1)
            '\t'.code -> move(cursor.row, (cursor.column / 8 + 1) * 8)
            // BEL 无界面副作用。
        }
    }

    private fun escape(point: Int) {
        parser = Parser.TEXT
        when (point.toChar()) {
            '[' -> parser = Parser.CSI
            ']' -> parser = Parser.OSC
            'P', 'X', '^', '_' -> parser = Parser.IGNORE
            '7' -> saveCursor()
            '8' -> restoreCursor()
            'D' -> index()
            'E' -> { cursor.column = 0; index() }
            'M' -> reverseIndex()
            'Z' -> Unit
            'c' -> reset()
            in ' '..'/' -> parser = Parser.ESCAPE_INTERMEDIATE
        }
    }

    private fun finishOsc() {
        val value = sequence.toString()
        val separator = value.indexOf(';')
        if (separator >= 0 && value.substring(0, separator) in setOf("0", "2")) {
            title = value.substring(separator + 1)
        }
        sequence.clear()
        parser = Parser.TEXT
    }

    private fun reset() {
        primary = Screen(columns, rows)
        alternate = null
        history.clear()
        cursorVisible = true
        originMode = false
        autoWrap = true
        insertMode = false
    }

    private fun csi(command: Char, raw: String, responses: MutableList<ByteArray>) {
        val body = raw.removePrefix("?")
        if (body.any { it !in '0'..'9' && it != ';' && it != ':' }) return
        if (command == 'm' && !raw.startsWith('?')) {
            sgr(body)
            return
        }
        if (':' in body) return
        val args = body.split(';').map { it.toIntOrNull()?.coerceAtMost(65_535) ?: 0 }
        fun arg(index: Int, default: Int = 1) = args.getOrElse(index) { 0 }.takeIf { it > 0 } ?: default
        if (raw.startsWith('?')) {
            when (command) {
                'h', 'l' -> args.forEach { privateMode(it, command == 'h') }
                'n' -> if (args[0] == 6) reportCursor(responses, "?")
            }
            return
        }
        val n = arg(0)
        val relativeTop = if (cursor.row >= active.top) active.top else 0
        val relativeBottom = if (cursor.row <= active.bottom) active.bottom else rows - 1
        when (command) {
            'A' -> move((cursor.row - n).coerceAtLeast(relativeTop), cursor.column)
            'B', 'e' -> move((cursor.row + n).coerceAtMost(relativeBottom), cursor.column)
            'C', 'a' -> move(cursor.row, cursor.column + n)
            'D' -> move(cursor.row, cursor.column - n)
            'E' -> move((cursor.row + n).coerceAtMost(relativeBottom), 0)
            'F' -> move((cursor.row - n).coerceAtLeast(relativeTop), 0)
            'G', '`' -> move(cursor.row, n - 1)
            'H', 'f' -> absolute(n - 1, arg(1) - 1)
            'd' -> absolute(n - 1, cursor.column)
            'J' -> eraseDisplay(args[0])
            'K' -> when (args[0]) {
                0 -> erase(cursor.row, cursor.column, columns)
                1 -> erase(cursor.row, 0, cursor.column + 1)
                2 -> erase(cursor.row, 0, columns)
            }
            'L' -> if (cursor.row in active.top..active.bottom) scrollDown(cursor.row, active.bottom, n)
            'M' -> if (cursor.row in active.top..active.bottom) scrollUp(cursor.row, active.bottom, n, false)
            'P' -> shiftCells(-n)
            '@' -> shiftCells(n)
            'X' -> erase(cursor.row, cursor.column, minOf(columns, cursor.column + n))
            'S' -> scrollUp(active.top, active.bottom, n)
            'T' -> scrollDown(active.top, active.bottom, n)
            'r' -> setMargins(n - 1, arg(1, rows) - 1)
            's' -> saveCursor()
            'u' -> restoreCursor()
            'n' -> when (args[0]) {
                5 -> responses.add("\u001b[0n".encodeToByteArray())
                6 -> reportCursor(responses)
            }
            'c' -> if (args[0] == 0) responses.add("\u001b[?1;2c".encodeToByteArray())
            'h', 'l' -> if (4 in args) insertMode = command == 'h'
        }
    }

    private fun reportCursor(responses: MutableList<ByteArray>, prefix: String = "") {
        val row = cursor.row - (if (originMode) active.top else 0) + 1
        responses.add("\u001b[$prefix$row;${cursor.column + 1}R".encodeToByteArray())
    }

    private fun privateMode(mode: Int, enabled: Boolean) {
        when (mode) {
            6 -> { originMode = enabled; absolute(0, 0) }
            7 -> { autoWrap = enabled; cursor.wrapPending = false }
            25 -> cursorVisible = enabled
            47, 1047, 1049 -> if (enabled && alternate == null) {
                alternate = Screen(columns, rows).also { it.cursor.style = cursor.style }
            } else if (!enabled) {
                alternate = null
            }
            1048 -> if (enabled) saveCursor() else restoreCursor()
        }
    }

    private fun sgr(body: String) {
        val parameters = body.split(';')
        fun attribute(value: String) = value.toIntOrNull()?.takeIf { it in 0..255 }
        var i = 0
        while (i < parameters.size) {
            val raw = parameters[i++]
            val fields = raw.split(':')
            val code = fields[0].ifEmpty { "0" }.toIntOrNull() ?: continue
            val style = cursor.style
            cursor.style = when (code) {
                0 -> TerminalStyle()
                1 -> style.copy(bold = true)
                2 -> style.copy(faint = true)
                3 -> style.copy(italic = true)
                4, 21 -> style.copy(underline = true)
                7 -> style.copy(inverse = true)
                22 -> style.copy(bold = false, faint = false)
                23 -> style.copy(italic = false)
                24 -> style.copy(underline = false)
                27 -> style.copy(inverse = false)
                in 30..37 -> style.copy(foreground = TerminalColor.Ansi16(code - 30))
                in 40..47 -> style.copy(background = TerminalColor.Ansi16(code - 40))
                in 90..97 -> style.copy(foreground = TerminalColor.Ansi16(code - 90 + 8))
                in 100..107 -> style.copy(background = TerminalColor.Ansi16(code - 100 + 8))
                39 -> style.copy(foreground = TerminalColor.Default)
                49 -> style.copy(background = TerminalColor.Default)
                38, 48 -> {
                    val values = if (fields.size > 1) {
                        fields.drop(1).let { if (it.size == 5 && it[0] == "2") listOf(it[0]) + it.takeLast(3) else it }
                    } else {
                        val count = when (parameters.getOrNull(i)) { "2" -> 4; "5" -> 2; else -> 1 }
                        parameters.drop(i).take(count).also { i += it.size }
                    }
                    val color = when {
                        values.size == 2 && values[0] == "5" -> attribute(values[1])?.let { TerminalColor.Indexed256(it) }
                        values.size == 4 && values[0] == "2" -> {
                            val rgb = values.drop(1).mapNotNull(::attribute)
                            if (rgb.size == 3) TerminalColor.Rgb(rgb[0], rgb[1], rgb[2]) else null
                        }
                        else -> null
                    }
                    when {
                        color == null -> style
                        code == 38 -> style.copy(foreground = color)
                        else -> style.copy(background = color)
                    }
                }
                else -> style
            }
        }
    }

    private fun print(point: Int) {
        val width = widthOf(point)
        if (width == 0) {
            appendCombining(point)
            return
        }
        val cellWidth = width.coerceAtMost(columns)
        if (cursor.wrapPending || (cellWidth == 2 && cursor.column == columns - 1 && autoWrap)) {
            cursor.column = 0
            index()
        }
        if (cellWidth == 2 && cursor.column == columns - 1) return
        if (insertMode) shiftCells(cellWidth)
        active.lines[cursor.row].edit { cells ->
            clearGlyph(cells, cursor.column, blank())
            if (cellWidth == 2) clearGlyph(cells, cursor.column + 1, blank())
            cells[cursor.column] = TerminalCell(point, cellWidth, cursor.style)
            if (cellWidth == 2) cells[cursor.column + 1] = TerminalCell(width = 0, style = cursor.style)
        }
        val next = cursor.column + cellWidth
        cursor.column = minOf(next, columns - 1)
        cursor.wrapPending = autoWrap && next == columns
    }

    private fun appendCombining(point: Int) {
        var index = if (cursor.wrapPending) cursor.column else cursor.column - 1
        if (index < 0) return
        val line = active.lines[cursor.row]
        if (line.cells[index].width == 0) index--
        if (index < 0 || line.cells[index].combining.length >= 64) return
        line.edit { cells ->
            val cell = cells[index]
            cells[index] = cell.copy(combining = cell.combining + String(Character.toChars(point)))
        }
    }

    private fun move(row: Int, column: Int) {
        cursor.row = row.coerceIn(0, rows - 1)
        cursor.column = column.coerceIn(0, columns - 1)
        cursor.wrapPending = false
    }

    private fun absolute(row: Int, column: Int) {
        move(if (originMode) (row + active.top).coerceIn(active.top, active.bottom) else row, column)
    }

    private fun saveCursor() { active.savedCursor = cursor.copy() }

    private fun restoreCursor() {
        val saved = active.savedCursor
        move(saved.row, saved.column)
        cursor.style = saved.style
        cursor.wrapPending = saved.wrapPending
    }

    private fun setMargins(top: Int, bottom: Int) {
        if (top < 0 || top >= bottom || bottom >= rows) return
        active.top = top
        active.bottom = bottom
        absolute(0, 0)
    }

    private fun index() {
        cursor.wrapPending = false
        if (cursor.row == active.bottom) scrollUp(active.top, active.bottom, 1)
        else cursor.row = minOf(cursor.row + 1, rows - 1)
    }

    private fun reverseIndex() {
        cursor.wrapPending = false
        if (cursor.row == active.top) scrollDown(active.top, active.bottom, 1)
        else cursor.row = maxOf(cursor.row - 1, 0)
    }

    private fun blank(): TerminalCell = TerminalCell(
        style = TerminalStyle(
            foreground = cursor.style.foreground,
            background = cursor.style.background,
            inverse = cursor.style.inverse,
        ),
    )

    private fun scrollUp(top: Int, bottom: Int, count: Int, recordHistory: Boolean = true) {
        repeat(count.coerceAtMost(bottom - top + 1)) {
            val removed = active.lines.removeAt(top)
            if (recordHistory && alternate == null && top == 0 && bottom == rows - 1 && historyLimit > 0) {
                if (history.size == historyLimit) history.removeFirst()
                history.addLast(removed)
            }
            active.lines.add(bottom, Line(columns, blank()))
        }
    }

    private fun scrollDown(top: Int, bottom: Int, count: Int) {
        repeat(count.coerceAtMost(bottom - top + 1)) {
            active.lines.removeAt(bottom)
            active.lines.add(top, Line(columns, blank()))
        }
    }

    private fun eraseDisplay(mode: Int) {
        when (mode) {
            0 -> {
                erase(cursor.row, cursor.column, columns)
                for (row in cursor.row + 1 until rows) erase(row, 0, columns)
            }
            1 -> {
                for (row in 0 until cursor.row) erase(row, 0, columns)
                erase(cursor.row, 0, cursor.column + 1)
            }
            2 -> for (row in 0 until rows) erase(row, 0, columns)
            3 -> if (alternate == null) history.clear()
        }
    }

    private fun erase(row: Int, start: Int, end: Int) {
        val blank = blank()
        active.lines[row].edit { cells ->
            for (index in start until end) clearGlyph(cells, index, blank)
        }
    }

    private fun shiftCells(delta: Int) {
        val start = cursor.column
        val count = kotlin.math.abs(delta).coerceAtMost(columns - start)
        val blank = blank()
        active.lines[cursor.row].edit { cells ->
            if (delta > 0) {
                cells.copyInto(cells, start + count, start, columns - count)
                cells.fill(blank, start, start + count)
            } else {
                cells.copyInto(cells, start, start + count, columns)
                cells.fill(blank, columns - count, columns)
            }
            repairWideCells(cells, blank)
        }
    }

    private class Utf8Decoder {
        private var next = 0
        private var point = 0
        private var minimum = 0

        fun accept(byte: Int, emit: (Int) -> Unit) {
            if (next > 0) {
                if (byte in 0x80..0xbf) {
                    point = (point shl 6) or (byte and 63)
                    if (--next == 0) {
                        emit(if (point >= minimum && point <= 0x10ffff && point !in 0xd800..0xdfff) point else 0xfffd)
                    }
                    return
                }
                next = 0
                emit(0xfffd)
            }
            when (byte) {
                in 0..0x7f -> emit(byte)
                in 0xc2..0xdf -> begin(byte and 31, 1, 0x80)
                in 0xe0..0xef -> begin(byte and 15, 2, 0x800)
                in 0xf0..0xf4 -> begin(byte and 7, 3, 0x10000)
                else -> emit(0xfffd)
            }
        }

        private fun begin(initial: Int, length: Int, minimum: Int) {
            point = initial
            next = length
            this.minimum = minimum
        }
    }

    private companion object {
        const val ESC = 0x1b
        val EMPTY_CELL = TerminalCell()
        val STRING_STATES = setOf(Parser.OSC, Parser.OSC_ESCAPE, Parser.IGNORE, Parser.IGNORE_ESCAPE)

        fun checkedDimension(dimension: Int): Int {
            require(dimension in 1..4096) { "终端行列必须在 1 到 4096 之间" }
            return dimension
        }

        fun widthOf(point: Int): Int {
            when (Character.getType(point)) {
                Character.NON_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(), Character.FORMAT.toInt() -> return 0
            }
            return when (point) {
                in 0x1100..0x115f, 0x2329, 0x232a,
                in 0x2e80..0x303e, in 0x3040..0xa4cf, in 0xac00..0xd7a3, in 0xf900..0xfaff,
                in 0xfe10..0xfe19, in 0xfe30..0xfe6f, in 0xff01..0xff60, in 0xffe0..0xffe6,
                in 0x16fe0..0x18dff, in 0x1b000..0x1b2ff, in 0x1f300..0x1faff, in 0x20000..0x3fffd -> 2
                else -> 1
            }
        }

        fun clearGlyph(cells: Array<TerminalCell>, index: Int, blank: TerminalCell) {
            when (cells[index].width) {
                0 -> if (index > 0) cells[index - 1] = blank
                2 -> if (index < cells.lastIndex) cells[index + 1] = blank
            }
            cells[index] = blank
        }

        fun repairWideCells(cells: Array<TerminalCell>, blank: TerminalCell) {
            for (index in cells.indices) {
                val valid = when (cells[index].width) {
                    0 -> index > 0 && cells[index - 1].width == 2
                    2 -> index < cells.lastIndex && cells[index + 1].width == 0
                    else -> true
                }
                if (!valid) cells[index] = blank
            }
        }
    }
}
