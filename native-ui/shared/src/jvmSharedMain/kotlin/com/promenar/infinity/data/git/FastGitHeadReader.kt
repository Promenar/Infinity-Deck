package com.promenar.infinity.data.git

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 纯 Kotlin 读取 `.git/HEAD` 的轻量结果，仅用于列表展示，不派生任何子进程。 */
internal data class FastGitHead(
    /** 当前分支名；游离 HEAD 时为 null。 */
    val branch: String?,
    /** 是否处于游离 HEAD 状态。 */
    val detached: Boolean,
    /** 游离 HEAD 时的 7 位短提交号；符号引用时为 null。 */
    val shortSha: String?,
)

/**
 * 纯 Kotlin 轻量读取目录的 `.git/HEAD`，在目录列表刷新阶段替代派生 Python/Dulwich 子进程。
 * 支持标准 `.git/` 目录以及 worktree/submodule 的 `.git` 指针文件（`gitdir: <path>`）。
 */
internal object FastGitHeadReader {
    private const val MAX_READ_BYTES = 4_096
    private const val GITDIR_PREFIX = "gitdir:"
    private const val REF_HEADS_PREFIX = "ref: refs/heads/"

    suspend fun read(directory: File): FastGitHead? = withContext(Dispatchers.IO) {
        readBlocking(directory)
    }

    internal fun hasDotGitEntry(directory: File): Boolean = runCatching {
        Files.exists(File(directory, ".git").toPath(), LinkOption.NOFOLLOW_LINKS)
    }.getOrDefault(false)

    internal fun readBlocking(directory: File): FastGitHead? = runCatching {
        val gitDir = resolveGitDir(directory) ?: return@runCatching null
        val headFile = File(gitDir, "HEAD")
        val headPath = headFile.toPath()
        if (!Files.isRegularFile(headPath, LinkOption.NOFOLLOW_LINKS)) return@runCatching null
        val firstLine = readSmallText(headFile)?.lineSequence()?.firstOrNull()?.trim() ?: return@runCatching null
        parseHeadContent(firstLine)
    }.getOrNull()

    private fun resolveGitDir(directory: File): File? {
        if (!directory.isDirectory) return null
        val dotGit = File(directory, ".git")
        val dotGitPath = dotGit.toPath()
        if (Files.isSymbolicLink(dotGitPath)) return null
        if (Files.isDirectory(dotGitPath, LinkOption.NOFOLLOW_LINKS)) {
            return dotGit
        }
        if (Files.isRegularFile(dotGitPath, LinkOption.NOFOLLOW_LINKS)) {
            val firstLine = readSmallText(dotGit)?.lineSequence()?.firstOrNull()?.trim() ?: return null
            if (!firstLine.startsWith(GITDIR_PREFIX, ignoreCase = true)) return null
            val rawTarget = firstLine.substring(GITDIR_PREFIX.length).trim()
            if (rawTarget.isEmpty()) return null
            val targetFile = File(rawTarget).let { candidate ->
                if (candidate.isAbsolute) candidate else File(directory, rawTarget)
            }
            val canonical = runCatching { targetFile.canonicalFile }.getOrNull() ?: return null
            if (canonical.isDirectory) return canonical
        }
        return null
    }

    internal fun parseHeadContent(headText: String): FastGitHead? {
        val trimmed = headText.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith(REF_HEADS_PREFIX)) {
            val branch = trimmed.removePrefix(REF_HEADS_PREFIX).trim()
            if (branch.isEmpty() || branch.any { it.isISOControl() }) return null
            return FastGitHead(branch = branch, detached = false, shortSha = null)
        }
        if (isFullHexSha(trimmed)) {
            return FastGitHead(
                branch = null,
                detached = true,
                shortSha = trimmed.take(7).lowercase(Locale.ROOT),
            )
        }
        return null
    }

    private fun isFullHexSha(value: String): Boolean {
        if (value.length != 40 && value.length != 64) return false
        for (index in value.indices) {
            val c = value[index]
            val hex = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
            if (!hex) return false
        }
        return true
    }

    private fun readSmallText(file: File): String? = runCatching {
        file.inputStream().use { input ->
            val buffer = ByteArray(MAX_READ_BYTES)
            val count = input.read(buffer)
            if (count <= 0) return@use null
            String(buffer, 0, count, Charsets.UTF_8)
        }
    }.getOrNull()
}
