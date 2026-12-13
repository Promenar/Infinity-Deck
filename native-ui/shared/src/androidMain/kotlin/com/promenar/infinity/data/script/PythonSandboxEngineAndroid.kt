package com.promenar.infinity.data.script

import com.promenar.infinity.data.exec.PackagedPython
import java.io.File

internal actual fun platformPackagedPython(nativeLibraryDir: String): PythonSandboxLaunch? {
    val python = PackagedPython(File(nativeLibraryDir))
    if (!python.isAvailable) return null
    val environment = python.environment() + mapOf(
        "PATH" to "/system/bin",
        "HOME" to "/",
        "LANG" to "C.UTF-8",
        "PYTHONUTF8" to "1",
    )
    return PythonSandboxLaunch(listOf(python.launcher.path) + PythonSandboxEngine.bootstrapArguments(), environment)
}
