package com.promenar.infinity.desktop.terminal

enum class TerminalKey {
    UP, DOWN, LEFT, RIGHT, HOME, END, PAGE_UP, PAGE_DOWN, TAB, BACKSPACE, DELETE, ENTER, ESCAPE,
    A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U, V, W, X, Y, Z,
}

data class TerminalModifiers(
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
    val meta: Boolean = false,
)

object DesktopTerminalKeys {
    private const val ESC = "\u001b"

    fun encode(
        key: TerminalKey? = null,
        modifiers: TerminalModifiers = TerminalModifiers(),
        text: String = "",
    ): ByteArray? {
        if (modifiers.meta) return null
        val (ctrl, alt, shift) = modifiers
        val parameter = 1 + (if (shift) 1 else 0) + (if (alt) 2 else 0) + (if (ctrl) 4 else 0)
        fun cursor(final: Char) = if (parameter == 1) "$ESC[$final" else "$ESC[1;$parameter$final"
        fun tilde(code: Int) = if (parameter == 1) "$ESC[$code~" else "$ESC[$code;$parameter~"
        val sequence = when (key) {
            TerminalKey.UP -> cursor('A')
            TerminalKey.DOWN -> cursor('B')
            TerminalKey.RIGHT -> cursor('C')
            TerminalKey.LEFT -> cursor('D')
            TerminalKey.HOME -> cursor('H')
            TerminalKey.END -> cursor('F')
            TerminalKey.PAGE_UP -> tilde(5)
            TerminalKey.PAGE_DOWN -> tilde(6)
            TerminalKey.DELETE -> tilde(3)
            TerminalKey.TAB -> if (shift) "$ESC[Z" else (if (alt) ESC else "") + "\t"
            TerminalKey.BACKSPACE -> (if (alt) ESC else "") + if (ctrl) "\b" else "\u007f"
            TerminalKey.ENTER -> (if (alt) ESC else "") + "\r"
            TerminalKey.ESCAPE -> ESC
            else -> {
                val letter = key?.name?.singleOrNull()
                val input = if (ctrl && letter != null) {
                    (letter.code - 'A'.code + 1).toChar().toString()
                } else {
                    text.takeIf { it.isNotEmpty() && it.none(Char::isISOControl) } ?: return null
                }
                (if (alt) ESC else "") + input
            }
        }
        return sequence.encodeToByteArray()
    }
}
