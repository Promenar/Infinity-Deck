package com.promenar.infinity.data.exec

actual typealias PlatformCommandMemoryWatch = com.promenar.infinity.data.linux.LinuxMemoryWatch

actual typealias LegacyCommandPtyFactory = com.promenar.infinity.data.linux.LinuxExecPtyFactory

internal actual fun defaultCommandPtyFactory(): LegacyCommandPtyFactory =
    com.promenar.infinity.data.linux.LinuxExecNativePtyFactory

internal actual fun startCommandPty(factory: LegacyCommandPtyFactory, argv: List<String>, directory: java.io.File, environment: Map<String, String>): Process =
    factory.start(argv, directory, environment)

internal actual fun commandTerminalText(limit: Int): CommandTerminalText = object : CommandTerminalText {
    private val text = com.promenar.infinity.data.linux.LinuxExecTerminalText(limit)
    override fun snapshot() = text.snapshot()
    override fun accept(text: String, onOutput: ((String) -> Unit)?) = this.text.accept(text, onOutput)
    override fun finish() = text.finish()
    override fun takeReplies() = text.takeReplies()
}

internal actual fun commandMemoryExceeded(watch: CommandMemoryWatch, group: Int?, nowMillis: Long): Boolean = watch.check(group, nowMillis)
internal actual fun commandPeakMemoryBytes(watch: CommandMemoryWatch): Long? = watch.peakMemoryBytes
