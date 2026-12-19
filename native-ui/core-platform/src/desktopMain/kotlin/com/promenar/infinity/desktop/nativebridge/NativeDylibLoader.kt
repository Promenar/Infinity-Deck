package com.promenar.infinity.desktop.nativebridge

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import java.util.HexFormat

/** 从 classpath `/native/macos-arm64/` 抽取并加载 arm64 dylib；可用 `infinity.macos.nativeDir` 系统属性覆盖目录。 */
object NativeDylibLoader {
    private val loaded = mutableSetOf<String>()
    private val extractionDir by lazy {
        Files.createTempDirectory("infinity-macos-").also { it.toFile().deleteOnExit() }
    }

    @Synchronized
    fun load(name: String) {
        if (name in loaded) return
        check(System.getProperty("os.name").startsWith("Mac") &&
            System.getProperty("os.arch") in setOf("aarch64", "arm64")
        ) { "原生桥需要 Apple Silicon macOS 和 arm64 JVM" }

        val filename = "lib$name.dylib"
        val override = System.getProperty("infinity.macos.nativeDir")
            ?.takeIf(String::isNotBlank)
            ?.let { Path.of(it).resolve(filename).toAbsolutePath().normalize() }
        val library = if (override != null && Files.isRegularFile(override)) override else extract(filename)
        System.load(library.toString())
        loaded.add(name)
    }

    private fun extract(filename: String): Path {
        val bytes = NativeDylibLoader::class.java.getResourceAsStream("/native/macos-arm64/$filename")
            ?.use { it.readBytes() } ?: throw UnsatisfiedLinkError("应用资源缺少 $filename")
        val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val destination = extractionDir.resolve("$hash-$filename")
        if (!Files.exists(destination)) {
            val staging = Files.createTempFile(extractionDir, "library-", ".tmp")
            try {
                Files.write(staging, bytes)
                Files.move(staging, destination, ATOMIC_MOVE)
            } finally {
                Files.deleteIfExists(staging)
            }
            destination.toFile().deleteOnExit()
        }
        return destination
    }
}
