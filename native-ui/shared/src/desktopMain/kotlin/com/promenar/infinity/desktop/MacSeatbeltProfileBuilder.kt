package com.promenar.infinity.desktop

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

enum class MacExecutionPolicy { READ_ONLY, WORKSPACE_WRITE, UNRESTRICTED_HOST }

object MacSeatbeltProfileBuilder {
    fun build(
        policy: MacExecutionPolicy,
        workspaceRoot: File,
        tempDir: File,
        userHome: File,
        extraDeniedReadPaths: List<File> = emptyList(),
        denyNetwork: Boolean = false,
    ): String {
        val workspace = realPath(workspaceRoot.toPath())
        val temp = realPath(tempDir.toPath())
        val home = realPath(userHome.toPath())
        val sensitive = listOf(
            ".ssh",
            ".aws",
            ".gnupg",
            ".config/gcloud",
            "Library/Keychains",
            "Library/Application Support/Infinity Deck/db",
        ).map(home::resolve) + extraDeniedReadPaths.map { it.toPath() }

        return buildString {
            appendLine("(version 1)")
            appendLine("(allow default)")
            if (policy == MacExecutionPolicy.UNRESTRICTED_HOST) return@buildString

            if (denyNetwork) appendLine("(deny network*)")
            appendLine("(deny file-write*)")
            appendLine("""(allow file-write* (literal "/dev/null"))""")
            if (policy == MacExecutionPolicy.WORKSPACE_WRITE) {
                listOf(workspace, temp).distinct().forEach { appendLine("(allow file-write* ${subpath(it)})") }
            }
            sensitive.flatMap { listOf(it.toAbsolutePath().normalize(), realPath(it)) }.distinct()
                .forEach {
                    appendLine("(deny file-read* ${subpath(it)})")
                    appendLine("(deny file-write* ${subpath(it)})")
                }
        }
    }

    private fun realPath(path: Path): Path {
        val normalized = path.toAbsolutePath().normalize()
        if (Files.exists(normalized, NOFOLLOW_LINKS)) return normalized.toRealPath()
        // 路径尚未创建时，仍解析现有祖先中的符号链接。
        val parent = normalized.parent ?: return normalized
        return realPath(parent).resolve(normalized.fileName)
    }

    private fun subpath(path: Path): String {
        val text = path.toString()
        require(text.none { it.isISOControl() || it == '\u2028' || it == '\u2029' }) { "沙箱路径包含控制字符" }
        val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
        return "(subpath \"$escaped\")"
    }
}
