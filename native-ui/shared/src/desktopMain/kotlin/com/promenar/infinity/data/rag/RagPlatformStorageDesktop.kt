package com.promenar.infinity.data.rag

import java.io.File

internal actual fun defaultRagCheckpointRoot(directory: String, persistent: Boolean): File =
    error("桌面图谱和文档索引必须注入应用私有目录：$directory")
