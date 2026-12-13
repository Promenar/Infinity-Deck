package com.promenar.infinity.data.git

import java.nio.channels.SeekableByteChannel
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal actual fun readDescriptorGitWorkTree(
    rootPath: Path,
    segments: List<String>,
    path: String,
    expected: BasicFileAttributes,
    readChannel: (SeekableByteChannel) -> GitFileContent,
    readLink: () -> GitFileContent,
): GitFileContent? = null
