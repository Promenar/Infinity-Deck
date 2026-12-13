package com.promenar.infinity.data.mediagen.comfy

import com.promenar.infinity.data.exec.PackagedPython
import com.promenar.infinity.data.linux.LinuxRootfsFiles
import java.io.File

internal fun SubmitterPythonLaunch.Companion.packaged(python: PackagedPython): SubmitterPythonLaunch? {
    if (!python.isAvailable) return null
    return SubmitterPythonLaunch(
        commandPrefix = listOf(python.launcher.path),
        environment = python.environment() + mapOf(
            "PATH" to "/system/bin",
            "LANG" to "C.UTF-8",
            "PYTHONUTF8" to "1",
        ),
        bundledToolsDir = python.launcher.parentFile,
        platforms = setOf("android", "posix"),
    )
}

internal actual fun platformComfyGuestFile(root: File, file: File): Boolean =
    LinuxRootfsFiles.isGuestFile(root, file)
