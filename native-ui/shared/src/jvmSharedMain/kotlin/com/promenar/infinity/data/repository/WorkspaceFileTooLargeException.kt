package com.promenar.infinity.data.repository

class WorkspaceFileTooLargeException(val limitBytes: Long) : java.io.IOException(
    "工作区文件超过上限: $limitBytes bytes"
)
