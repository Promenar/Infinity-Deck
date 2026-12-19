package com.promenar.infinity.desktop.nativebridge

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import java.util.HexFormat

/**
 * `libwkbridge.dylib` 的轻量加载器，零 `:shared` 依赖。查找顺序：
 *
 * 1. 系统属性 `-Dinfinity.macos.wkbridgeNativeDir=<目录>`（本模块 desktopTest 由 Gradle 注入）；
 * 2. 系统属性 `-Dinfinity.macos.nativeDir=<目录>`（与宿主其它原生桥共用的目录，桌面应用 `run` 任务注入）；
 * 3. classpath 资源 `/native/macos-arm64/libwkbridge.dylib`，按内容 SHA-256 解压到进程级临时目录后加载。
 *
 * 前两项只在目录内确实存在 `libwkbridge.dylib` 时生效，否则继续回退，保证宿主目录尚未包含本库时仍可从资源加载。
 */
object WkBridgeDylibLoader {
    const val LIBRARY_NAME = "wkbridge"
    const val LIBRARY_FILE = "lib$LIBRARY_NAME.dylib"
    const val RESOURCE_PATH = "/native/macos-arm64/$LIBRARY_FILE"
    const val DIR_PROPERTY = "infinity.macos.wkbridgeNativeDir"
    const val SHARED_DIR_PROPERTY = "infinity.macos.nativeDir"

    @Volatile private var loadedPath: Path? = null

    private val extractionDir by lazy {
        Files.createTempDirectory("infinity-wkbridge-").also { it.toFile().deleteOnExit() }
    }

    /** 当前 JVM 是否为 Apple Silicon macOS 上的 arm64 进程。 */
    val isSupportedHost: Boolean
        get() = System.getProperty("os.name").orEmpty().startsWith("Mac") &&
            System.getProperty("os.arch") in setOf("aarch64", "arm64")

    /** 已加载的库路径；尚未加载时为 null。 */
    val loadedLibrary: Path? get() = loadedPath

    /** 定位候选库文件但不加载，便于诊断与测试。 */
    fun locate(): Path? {
        listOf(DIR_PROPERTY, SHARED_DIR_PROPERTY).forEach { property ->
            val candidate = System.getProperty(property)?.takeIf(String::isNotBlank)
                ?.let { Path.of(it).resolve(LIBRARY_FILE).toAbsolutePath().normalize() }
            if (candidate != null && Files.isRegularFile(candidate)) return candidate
        }
        return null
    }

    /** 加载一次；重复调用直接返回。非 Apple Silicon macOS 或资源缺失时抛出异常。 */
    @Synchronized
    fun load() {
        if (loadedPath != null) return
        check(isSupportedHost) { "WebKit 原生桥需要 Apple Silicon macOS 和 arm64 JVM" }
        val library = locate() ?: extract()
        System.load(library.toString())
        loadedPath = library
    }

    private fun extract(): Path {
        val bytes = WkBridgeDylibLoader::class.java.getResourceAsStream(RESOURCE_PATH)
            ?.use { it.readBytes() } ?: throw UnsatisfiedLinkError("应用资源缺少 $LIBRARY_FILE")
        val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val destination = extractionDir.resolve("$hash-$LIBRARY_FILE")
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
