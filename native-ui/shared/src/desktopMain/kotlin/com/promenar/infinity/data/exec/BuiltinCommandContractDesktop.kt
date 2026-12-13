package com.promenar.infinity.data.exec

actual class PlatformCommandMemoryWatch private constructor()

actual interface LegacyCommandPtyFactory

internal actual fun defaultCommandPtyFactory(): LegacyCommandPtyFactory = object : LegacyCommandPtyFactory {}
internal actual fun startCommandPty(factory: LegacyCommandPtyFactory, argv: List<String>, directory: java.io.File, environment: Map<String, String>): Process =
    throw UnsupportedOperationException("命令工具的桌面交互终端由平台装配")

internal actual fun commandTerminalText(limit: Int): CommandTerminalText =
    throw UnsupportedOperationException("命令工具的桌面交互终端由平台装配")

internal actual fun commandMemoryExceeded(watch: CommandMemoryWatch, group: Int?, nowMillis: Long): Boolean = false
internal actual fun commandPeakMemoryBytes(watch: CommandMemoryWatch): Long? = null
