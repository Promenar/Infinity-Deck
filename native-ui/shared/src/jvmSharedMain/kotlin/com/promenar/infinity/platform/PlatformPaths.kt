package com.promenar.infinity.platform

import java.io.File

interface PlatformPaths {
    val dataDir: File
    val cacheDir: File
    val filesDir: File
    val noBackupFilesDir: File
    val workspacesDir: File
    val wallpapersDir: File
    val recordingsDir: File
    val avatarsDir: File
    val tempDir: File
    val prefsDir: File
}
