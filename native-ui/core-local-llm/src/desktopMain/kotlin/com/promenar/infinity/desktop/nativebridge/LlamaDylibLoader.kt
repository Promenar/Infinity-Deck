package com.promenar.infinity.desktop.nativebridge

import java.nio.file.Files
import java.nio.file.Path

/**
 * `libinfinity_llama.dylib` 的跨模块桌面加载器。查找顺序：
 *
 * 1. 系统属性 `-Dinfinity.macos.llamaNativeDir=<目录>`（`:core-local-llm:desktopTest` 自动注入）；
 * 2. 系统属性 `-Dinfinity.macos.nativeDir=<目录>`（当宿主目录内存在 `libinfinity_llama.dylib` 时，经 [NativeDylibLoader] 直接加载）；
 * 3. classpath 资源 `/native/macos-arm64/libinfinity_llama.dylib`（由 [NativeDylibLoader] 按内容 SHA-256 解压后加载）。
 */
object LlamaDylibLoader {
    const val LIBRARY_NAME = "infinity_llama"
    const val LIBRARY_FILE = "lib$LIBRARY_NAME.dylib"
    const val RESOURCE_PATH = "/native/macos-arm64/$LIBRARY_FILE"
    const val DIR_PROPERTY = "infinity.macos.llamaNativeDir"
    const val SHARED_DIR_PROPERTY = "infinity.macos.nativeDir"

    @Volatile
    private var loaded = false

    val isSupportedHost: Boolean
        get() = System.getProperty("os.name").orEmpty().startsWith("Mac") &&
            System.getProperty("os.arch") in setOf("aarch64", "arm64")

    /** 定位显式系统属性指定的 `libinfinity_llama.dylib` 文件（不触发加载，便于契约测试与诊断）。 */
    fun locateOverride(): Path? {
        listOf(DIR_PROPERTY, SHARED_DIR_PROPERTY).forEach { property ->
            val candidate = System.getProperty(property)?.takeIf(String::isNotBlank)
                ?.let { Path.of(it).resolve(LIBRARY_FILE).toAbsolutePath().normalize() }
            if (candidate != null && Files.isRegularFile(candidate)) return candidate
        }
        return null
    }

    @Synchronized
    fun load() {
        if (loaded) return
        check(isSupportedHost) { "原生桥需要 Apple Silicon macOS 和 arm64 JVM" }
        val moduleOverride = System.getProperty(DIR_PROPERTY)?.takeIf(String::isNotBlank)
            ?.let { Path.of(it).resolve(LIBRARY_FILE).toAbsolutePath().normalize() }
        if (moduleOverride != null && Files.isRegularFile(moduleOverride)) {
            System.load(moduleOverride.toString())
        } else {
            NativeDylibLoader.load(LIBRARY_NAME)
        }
        loaded = true
    }
}
