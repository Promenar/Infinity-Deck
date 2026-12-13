package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.linux.LinuxFileIo
import java.nio.file.Path

internal actual fun platformProjectRulesAccess(): ProjectRulesAccess = object : ProjectRulesAccess {
    private val io = LinuxFileIo(System.getProperty("java.vendor") == "The Android Project")
    override fun attributes(path: Path) = io.attributes(path)
    override fun openRead(path: Path): ProjectRulesReadHandle {
        val handle = io.openRead(path)
        return ProjectRulesReadHandle(handle.channel, handle.revision, handle::close)
    }
}
