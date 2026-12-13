package com.promenar.infinity.data.repository

import java.io.InputStream
import java.nio.file.Path

/** 文件版本仓储只依赖内容操作，目录身份与平台创建凭证由各宿主维护。 */
interface WorkspaceContentFileOps {
    fun readLimited(root: Path, relative: List<String>, maxBytes: Long): ByteArray

    /** 在句柄有效期内交付流。测试替身可沿用整读实现。 */
    fun <T> readStreamLimited(root: Path, relative: List<String>, maxBytes: Long, consume: (InputStream) -> T): T =
        consume(readLimited(root, relative, maxBytes).inputStream())

    fun createFile(root: Path, relative: List<String>, bytes: ByteArray)
    fun ensureDirectory(root: Path, relative: List<String>)
    fun replaceFile(root: Path, relative: List<String>, bytes: ByteArray): WorkspaceContentRollback
    fun reconcileFile(root: Path, relative: List<String>, expectedHash: String)
    fun delete(root: Path, source: List<String>)
}

class WorkspaceContentTooLargeException(val limitBytes: Long) : java.io.IOException(
    "工作区文件超过上限: $limitBytes bytes"
)

interface WorkspaceContentRollback {
    fun commit()
    fun rollback()
}

internal expect fun defaultWorkspaceContentFileOps(): WorkspaceContentFileOps
