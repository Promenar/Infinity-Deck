package com.promenar.infinity.desktop

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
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
        extraAllowedReadPaths: List<File> = emptyList(),
        appDataDir: File? = null,
        extraWritablePaths: List<File> = emptyList(),
        customAuthorizedPaths: List<File> = emptyList(),
    ): String {
        if (policy == MacExecutionPolicy.UNRESTRICTED_HOST) return "(version 1)\n(allow default)\n"
        val workspace = realPath(workspaceRoot.toPath())
        val temp = realPath(tempDir.toPath())
        val home = realPath(userHome.toPath())
        val data = appDataDir?.toPath()?.let(::realPath)
        // 私有会话根（新建在 workspaces/<id> 或跨端恢复在 no-backup/backup-restore-runtime-v1/<restore>/<root>）位于应用数据目录下，只给当前会话的实际目录留出例外。
        val allowedPrivateBases = data?.let {
            listOf(it.resolve("workspaces"), it.resolve("no-backup").resolve("backup-restore-runtime-v1"))
        }.orEmpty()
        val privateWorkspace = workspace.takeIf { candidate ->
            allowedPrivateBases.any { base -> candidate != base && candidate.startsWith(base) }
        }
        val dataPaths = appDataDir?.toPath()?.let(::rulePaths).orEmpty()
        val sensitiveData = listOf("db", "prefs", "preferences", "secret-index.json")
        val sensitive = listOf(
            ".ssh",
            ".aws",
            ".gnupg",
            ".config/gcloud",
            "Library/Keychains",
        ).map(home::resolve) +
            sensitiveData.map(home.resolve("Library/Application Support/Infinity Deck")::resolve) +
            appDataDir?.toPath()?.let { dir -> sensitiveData.map(dir::resolve) }.orEmpty()

        return buildString {
            appendLine("(version 1)")
            appendLine("(allow default)")
            if (denyNetwork) appendLine("(deny network*)")
            appendLine("(deny file-write*)")
            appendLine("""(allow file-write* (literal "/dev/null"))""")
            appendLine("""(allow file-write* (regex #"^/private/var/folders/[^/]+/[^/]+/T/xcrun_db"))""")
            if (policy == MacExecutionPolicy.WORKSPACE_WRITE) {
                val caches = extraWritablePaths.flatMap { rulePaths(it.toPath()) }.filterNot { home.startsWith(it) }
                (listOf(workspace, temp) + caches)
                    .distinct().forEach { appendLine("(allow file-write* ${subpath(it)})") }
            }
            extraDeniedReadPaths.flatMap { rulePaths(it.toPath()) }.distinct().forEach { path ->
                val filter = if (privateWorkspace != null && path in dataPaths) {
                    "(require-all ${subpath(path)} (require-not ${subpath(privateWorkspace)}))"
                } else subpath(path)
                denyAccess(filter)
            }
            if (privateWorkspace != null && data != null) {
                // git 等工具在私有工作区内调用 realpath/lstat 时会逐级检查祖先目录元数据；仅对字面祖先目录放行 file-read-metadata，不开放目录列举或兄弟目录读取。
                ancestorLiterals(data, privateWorkspace.parent).flatMap(::rulePaths).distinct().forEach { ancestor ->
                    appendLine("(allow file-read-metadata ${literal(ancestor)})")
                }
            }
            extraAllowedReadPaths.flatMap { file ->
                val path = file.toPath().toAbsolutePath().normalize()
                val resolved = realPath(path)
                // 桌面应用的技能根允许沿祖先目录解析，但技能根本身不能重定向到其它目录。
                if (appDataDir != null && resolved != path.parent?.let { realPath(it).resolve(path.fileName) }) {
                    emptyList()
                } else listOf(path, resolved)
            }.distinct().forEach { appendLine("(allow file-read* ${subpath(it)})") }
            sensitive.flatMap(::rulePaths).distinct().forEach { denyAccess(subpath(it)) }
            if (policy == MacExecutionPolicy.WORKSPACE_WRITE) {
                // 构建工具仍可读取已有配置，缓存授权只扩大缓存数据的写权限。
                listOf(".cargo/credentials", ".cargo/credentials.toml", ".gradle/gradle.properties", ".m2/settings.xml")
                    .map(home::resolve).flatMap(::rulePaths).distinct()
                    .forEach { appendLine("(deny file-write* ${subpath(it)})") }
            }
            customAuthorizedPaths.flatMap { rulePaths(it.toPath()) }.distinct().forEach { path ->
                appendLine("(allow file-read* ${subpath(path)})")
                if (policy == MacExecutionPolicy.WORKSPACE_WRITE) appendLine("(allow file-write* ${subpath(path)})")
            }
        }
    }

    private fun StringBuilder.denyAccess(filter: String) {
        appendLine("(deny file-read* $filter)")
        appendLine("(deny file-write* $filter)")
    }

    private fun rulePaths(path: Path) = listOf(path.toAbsolutePath().normalize(), realPath(path))

    private fun realPath(path: Path): Path {
        val normalized = path.toAbsolutePath().normalize()
        if (Files.exists(normalized, NOFOLLOW_LINKS)) {
            try { return normalized.toRealPath() }
            catch (_: NoSuchFileException) {
                // 已失效的符号链接没有可解析的当前目标，仍保留对原路径的规则。
                return normalized
            }
        }
        // 路径尚未创建时，仍解析现有祖先中的符号链接。
        val parent = normalized.parent ?: return normalized
        return realPath(parent).resolve(normalized.fileName)
    }

    private fun ancestorLiterals(root: Path, leaf: Path?): List<Path> {
        if (leaf == null || !leaf.startsWith(root)) return emptyList()
        val result = mutableListOf<Path>()
        var current: Path? = leaf
        while (current != null && current.startsWith(root)) {
            result.add(current)
            if (current == root) break
            current = current.parent
        }
        return result.asReversed()
    }

    private fun literal(path: Path): String {
        val text = path.toString()
        require(text.none { it.isISOControl() || it == '\u2028' || it == '\u2029' }) { "沙箱路径包含控制字符" }
        val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
        return "(literal \"$escaped\")"
    }

    private fun subpath(path: Path): String {
        val text = path.toString()
        require(text.none { it.isISOControl() || it == '\u2028' || it == '\u2029' }) { "沙箱路径包含控制字符" }
        val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
        return "(subpath \"$escaped\")"
    }
}
