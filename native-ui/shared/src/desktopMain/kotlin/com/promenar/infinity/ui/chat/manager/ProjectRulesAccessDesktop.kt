package com.promenar.infinity.ui.chat.manager

import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributes

internal actual fun platformProjectRulesAccess(): ProjectRulesAccess = object : ProjectRulesAccess {
    override fun attributes(path: Path): BasicFileAttributes =
        Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)

    override fun openRead(path: Path): ProjectRulesReadHandle {
        val channel = Files.newByteChannel(path, setOf(READ, NOFOLLOW_LINKS))
        return ProjectRulesReadHandle(channel, {
            val state = attributes(path)
            "${state.fileKey()}:${state.size()}:${state.lastModifiedTime()}"
        }, channel::close)
    }
}
