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
        private const val APP_DIRECTORY = "Infinity Deck"

        fun default(): DesktopAppPaths {
            val home = File(System.getProperty("user.home"))
            val canonicalHome = runCatching { home.canonicalFile }.getOrElse { home.absoluteFile.normalize() }
            val library = canonicalHome.resolve("Library")
            return DesktopAppPaths(
                dataDir = library.resolve("Application Support/$APP_DIRECTORY"),
                logsDir = library.resolve("Logs/$APP_DIRECTORY"),
                cachesDir = library.resolve("Caches/$APP_DIRECTORY"),
            )
        }

        fun fromBaseDir(baseDir: File): DesktopAppPaths {
            val base = runCatching { baseDir.canonicalFile }.getOrElse { baseDir.absoluteFile.normalize() }
            return DesktopAppPaths(base.resolve("data"), base.resolve("logs"), base.resolve("caches"))
        }
    }
}
