package com.promenar.infinity.data.model

import kotlinx.serialization.Serializable

/** 附件正文已存入工作区，路径使用对应会话运行模式的文件工具命名空间。 */
@Serializable
data class WorkspaceDocumentReference(
    val path: String,
    val lineCount: Int,
    val estimatedTokens: Int,
    val sourceSessionId: String? = null,
    val workspaceId: String? = null,
    val isPrivate: Boolean? = null,
    val linuxNamespace: Boolean? = null,
    val worktreeDirectory: String? = null,
    val sha256: String? = null,
)
