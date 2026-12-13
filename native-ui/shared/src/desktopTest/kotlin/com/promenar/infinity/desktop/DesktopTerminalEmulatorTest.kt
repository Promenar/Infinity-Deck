package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.desktop.terminal.DesktopTerminalBuffer
import com.promenar.infinity.desktop.terminal.DesktopTerminalKeys
import com.promenar.infinity.desktop.terminal.TerminalColor
import com.promenar.infinity.desktop.terminal.TerminalKey
import com.promenar.infinity.desktop.terminal.TerminalModifiers
import org.junit.jupiter.api.Test

class DesktopTerminalEmulatorTest {
    @Test
    fun `移动光标后清行和清屏`() {
        val buffer = DesktopTerminalBuffer(12, 3)
        buffer.feed("abc\r\nxyz\u001b[1;2H\u001b[K")
        assertThat(buffer.extractVisibleText()).isEqualTo("a\nxyz\n")
        buffer.feed("\u001b[2J")
        assertThat(buffer.extractVisibleText()).isEqualTo("\n\n")
        assertThat(buffer.snapshot().cursorColumn).isEqualTo(1)
    }

    @Test
    fun `SGR 记录索引色和真彩并支持独立复位`() {
        val buffer = DesktopTerminalBuffer(8, 2)
        buffer.feed("\u001b[31mR\u001b[48;5;231;38;2;12;34;56;7;1;4mT\u001b[27;22;24mU\u001b[0mV")
        val cells = buffer.snapshot().lines[0].cells
        assertThat(cells[0].style.foreground).isEqualTo(TerminalColor.Ansi16(1))
        assertThat(cells[1].style.foreground).isEqualTo(TerminalColor.Rgb(12, 34, 56))
        assertThat(cells[1].style.background).isEqualTo(TerminalColor.Indexed256(231))
        assertThat(cells[1].style.inverse && cells[1].style.bold && cells[1].style.underline).isTrue()
        assertThat(cells[2].style.inverse || cells[2].style.bold || cells[2].style.underline).isFalse()
        assertThat(cells[3].style.foreground).isEqualTo(TerminalColor.Default)
    }

    @Test
    fun `跨分片解码宽字符并清理其续格`() {
        val buffer = DesktopTerminalBuffer(6, 2)
        val input = "中Ａ한X".encodeToByteArray()
        input.forEach { buffer.feed(byteArrayOf(it)) }
        val snapshot = buffer.snapshot()
        assertThat(snapshot.lines[0].cells.map { it.width }).containsExactly(2, 0, 2, 0, 2, 0).inOrder()
        assertThat(buffer.extractVisibleText()).isEqualTo("中Ａ한\nX")
        buffer.feed("\u001b[1;2H!")
        assertThat(buffer.extractVisibleText()).isEqualTo(" !Ａ한\nX")
    }

    @Test
    fun `备用屏幕和窗口标题按终端协议维护`() {
        val buffer = DesktopTerminalBuffer(10, 2)
        buffer.feed("origin\u001b]2;工作区\u001b\\\u001b[?1049h\u001b[?25lalt")
        assertThat(buffer.snapshot().alternateScreen).isTrue()
        assertThat(buffer.snapshot().cursorVisible).isFalse()
        assertThat(buffer.snapshot().title).isEqualTo("工作区")
        buffer.feed("\u001b[?1049l\u001b[?25h")
        assertThat(buffer.extractVisibleText()).isEqualTo("origin\n")
        assertThat(buffer.snapshot().cursorColumn).isEqualTo(6)
        assertThat(buffer.snapshot().cursorVisible).isTrue()
    }

    @Test
    fun `滚动区域的插入和删除保护顶部与底部行`() {
        val buffer = DesktopTerminalBuffer(8, 5)
        buffer.feed("top\r\none\r\ntwo\r\nthree\r\nbottom")
        buffer.feed("\u001b[2;4r\u001b[3;1H\u001b[Lnew\u001b[2;1H\u001b[M")
        assertThat(buffer.extractVisibleText()).isEqualTo("top\nnew\ntwo\n\nbottom")
        assertThat(buffer.snapshot().scrollbackRows).isEqualTo(0)
        buffer.feed("\u001b[2;1H\u001b[2@A\u001b[1P\u001b[2X")
        assertThat(buffer.extractVisibleText()).isEqualTo("top\nA  w\ntwo\n\nbottom")
    }

    @Test
    fun `回滚容量受限且备用屏幕不写入历史`() {
        val buffer = DesktopTerminalBuffer(16, 2)
        repeat(5_005) { buffer.feed("line-$it\r\n") }
        assertThat(buffer.snapshot().scrollbackRows).isEqualTo(5_000)
        assertThat(buffer.extractScrollbackText().lineSequence().first()).isEqualTo("line-4")
        assertThat(buffer.snapshot(1).lines.first().cells[0].codePoint).isEqualTo('l'.code)
        buffer.feed("\u001b[?1049h" + "alt\r\n".repeat(4) + "\u001b[?1049l")
        assertThat(buffer.snapshot().scrollbackRows).isEqualTo(5_000)
        assertThat(buffer.extractScrollbackText()).doesNotContain("alt")
    }

    @Test
    fun `裁剪宽字符并按新尺寸回报光标与设备属性`() {
        val buffer = DesktopTerminalBuffer(8, 3)
        buffer.feed("ab中\u001b[3;8H")
        buffer.resize(3, 1)
        val responses = buffer.feed("\u001b[6n\u001b[c")
        assertThat(responses.map { it.decodeToString() })
            .containsExactly("\u001b[1;3R", "\u001b[?1;2c").inOrder()
        assertThat(buffer.extractVisibleText()).isEqualTo("ab")
        assertThat(buffer.snapshot().lines.single().cells.map { it.width }).containsExactly(1, 1, 1).inOrder()
    }

    @Test
    fun `标准按键和修饰键按 xterm 编码`() {
        fun key(key: TerminalKey, modifiers: TerminalModifiers = TerminalModifiers()) =
            DesktopTerminalKeys.encode(key, modifiers)?.decodeToString()
        val ctrl = TerminalModifiers(ctrl = true)
        assertThat(key(TerminalKey.C, ctrl)).isEqualTo("\u0003")
        assertThat(key(TerminalKey.D, ctrl)).isEqualTo("\u0004")
        assertThat(key(TerminalKey.L, ctrl)).isEqualTo("\u000c")
        assertThat(key(TerminalKey.UP)).isEqualTo("\u001b[A")
        assertThat(key(TerminalKey.LEFT, TerminalModifiers(ctrl = true, shift = true))).isEqualTo("\u001b[1;6D")
        assertThat(key(TerminalKey.HOME)).isEqualTo("\u001b[H")
        assertThat(key(TerminalKey.END)).isEqualTo("\u001b[F")
        assertThat(key(TerminalKey.PAGE_UP)).isEqualTo("\u001b[5~")
        assertThat(key(TerminalKey.PAGE_DOWN)).isEqualTo("\u001b[6~")
        assertThat(key(TerminalKey.TAB, TerminalModifiers(shift = true))).isEqualTo("\u001b[Z")
        assertThat(key(TerminalKey.BACKSPACE)).isEqualTo("\u007f")
        assertThat(key(TerminalKey.DELETE)).isEqualTo("\u001b[3~")
        assertThat(key(TerminalKey.ENTER)).isEqualTo("\r")
        assertThat(key(TerminalKey.ESCAPE)).isEqualTo("\u001b")
        assertThat(DesktopTerminalKeys.encode(text = "中文")?.decodeToString()).isEqualTo("中文")
    }
}
