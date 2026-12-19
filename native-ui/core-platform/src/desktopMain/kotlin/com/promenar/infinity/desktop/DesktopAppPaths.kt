package com.promenar.infinity.desktop

import java.io.File
import java.nio.file.Files

data class DesktopAppPaths private constructor(
    val dataDir: File,
    val logsDir: File,
    val cachesDir: File,
) {
    val databaseFile: File get() = dataDir.resolve("db/infinity_v2.db")
    val recordingModelsDir: File get() = dataDir.resolve("recording-models")
    val recordingsDir: File get() = dataDir.resolve("recordings")
    val workspacesDir: File get() = dataDir.resolve("workspaces")
    val portraitsDir: File get() = dataDir.resolve("portraits")
    val syncStagingDir: File get() = cachesDir.resolve("sync-staging")

    fun ensureCreated() {
        listOf(dataDir, logsDir, cachesDir, databaseFile.parentFile, recordingModelsDir, recordingsDir,
            workspacesDir, portraitsDir, syncStagingDir).forEach { Files.createDirectories(it.toPath()) }
    }

    companion object {
        /** Infinity Deck 已发布的桌面应用目录名，`default()` 始终使用该值。 */
        const val DEFAULT_APP_DIRECTORY = "Infinity Deck"

        /** Infinity Deck 默认目录：`~/Library/{Application Support,Logs,Caches}/Infinity Deck`。 */
        fun default(): DesktopAppPaths = forAppDirectory(DEFAULT_APP_DIRECTORY)

        /**
         * 按应用目录名定位 `~/Library` 下的数据、日志与缓存目录，供独立应用隔离数据
         * （例如 Infinity Voice 传入 `InfinityVoice`），不与 Infinity Deck 共享任何目录。
         *
         * [appDirName] 必须是单级目录名：非空白，不含路径分隔符、控制字符，也不能是 `.` 或 `..`。
         */
        fun forAppDirectory(appDirName: String): DesktopAppPaths =
            forAppDirectory(appDirName, File(System.getProperty("user.home")))

        /** 指定用户主目录的变体，便于测试在临时目录中验证隔离。 */
        fun forAppDirectory(appDirName: String, homeDir: File): DesktopAppPaths {
            val directory = validatedAppDirectoryName(appDirName)
            val canonicalHome = runCatching { homeDir.canonicalFile }.getOrElse { homeDir.absoluteFile.normalize() }
            val library = canonicalHome.resolve("Library")
            return DesktopAppPaths(
                dataDir = library.resolve("Application Support").resolve(directory),
                logsDir = library.resolve("Logs").resolve(directory),
                cachesDir = library.resolve("Caches").resolve(directory),
            )
        }

        fun fromBaseDir(baseDir: File): DesktopAppPaths {
            val base = runCatching { baseDir.canonicalFile }.getOrElse { baseDir.absoluteFile.normalize() }
            return DesktopAppPaths(base.resolve("data"), base.resolve("logs"), base.resolve("caches"))
        }

        private fun validatedAppDirectoryName(name: String): String {
            require(
                name.isNotBlank() &&
                    name == name.trim() &&
                    name != "." && name != ".." &&
                    '/' !in name && '\\' !in name &&
                    name.none(Char::isISOControl),
            ) { "应用目录名必须是单级目录名" }
            return name
        }
    }
}
