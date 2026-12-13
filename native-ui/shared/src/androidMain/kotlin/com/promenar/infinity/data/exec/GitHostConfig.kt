package com.promenar.infinity.data.exec

import com.promenar.infinity.data.git.remote.GitCredentialProxy
import com.promenar.infinity.data.git.remote.GitRemoteBroker
import com.promenar.infinity.data.git.remote.LinuxGitEnvironment
import com.promenar.infinity.data.linux.LinuxResourceBudget
import com.promenar.infinity.data.linux.LinuxResourceGovernor
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Locale

internal class GitHostConfig(private val cache: File, private val tools: PackagedHostTools) {
    fun environment(
        roots: Collection<File>,
        lease: Map<String, String>,
        budget: LinuxResourceBudget = LinuxResourceGovernor.system.budget(),
        input: Map<String, String> = emptyMap(),
    ): Map<String, String> {
        val git = tools.availableTools()["git"] ?: throw HostToolException("TOOL_UNAVAILABLE", "宿主 Git 未打包。")
        val (exec, templates, hooks) = prepare(git)
        val environment = hostToolEnvironment(input).toMutableMap()
        environment += mapOf(
            "GIT_EXEC_PATH" to exec.path,
            "GIT_TEMPLATE_DIR" to templates.path,
            "GIT_CONFIG_NOSYSTEM" to "1",
            "GIT_CONFIG_GLOBAL" to "/dev/null",
            "GIT_TERMINAL_PROMPT" to "0",
            "GIT_SSH" to tools.gitSsh.absolutePath,
            "GIT_SSH_VARIANT" to "ssh",
            // Git 优先采用 core.sshCommand，空值也会遮盖 GIT_SSH。由受管路径提供更高优先级的命令。
            "GIT_SSH_COMMAND" to "'${tools.gitSsh.absolutePath.replace("'", "'\\''")}'",
            "GIT_PAGER" to "cat",
            "GIT_NO_REPLACE_OBJECTS" to "1",
            "GIT_OPTIONAL_LOCKS" to "0",
        )
        val configuration = mutableListOf(
            "core.hooksPath" to hooks.path,
            "core.fsmonitor" to "false",
            "core.pager" to "cat",
            "core.editor" to "/system/bin/false",
            "sequence.editor" to "/system/bin/false",
            "core.sshCommand" to "",
            "credential.helper" to "",
            "protocol.ext.allow" to "never",
            "protocol.fd.allow" to "never",
            "protocol.file.allow" to "user",
            "protocol.http.allow" to "always",
            "protocol.https.allow" to "always",
            "protocol.ssh.allow" to "always",
            "protocol.allow" to "never",
            "maintenance.auto" to "false",
            "commit.gpgSign" to "false",
            "tag.gpgSign" to "false",
            "tag.forceSignAnnotated" to "false",
            "merge.verifySignatures" to "false",
            "gpg.openpgp.program" to "/system/bin/false",
            "gpg.ssh.program" to "/system/bin/false",
            "gpg.x509.program" to "/system/bin/false",
            "submodule.recurse" to "false",
            "diff.ignoreSubmodules" to "all",
            "http.followRedirects" to "initial",
            "safe.directory" to "",
        )
        configuration += roots.map { it.canonicalPath }.distinct().map { "safe.directory" to it }
        val nonce = lease[GitRemoteBroker.ENV_NONCE]?.takeIf { it.isNotBlank() && it.none(Char::isISOControl) }
        if (nonce != null) {
            lease[GitRemoteBroker.ENV_HTTP_PROXY]?.takeIf(::isLoopbackEndpoint)?.let { proxy ->
                val prefix = "http://$proxy/"
                configuration += listOf(
                    "url.${prefix}https/.insteadOf" to "https://",
                    "http.$prefix.extraHeader" to "${GitCredentialProxy.NONCE_HEADER}: $nonce",
                    "http.$prefix.proxy" to "",
                )
            }
            lease[GitRemoteBroker.ENV_SSH_BRIDGE]?.takeIf(::isLoopbackEndpoint)?.let { bridge ->
                environment[GitRemoteBroker.ENV_SSH_BRIDGE] = bridge
                environment[GitRemoteBroker.ENV_NONCE] = nonce
            }
        }
        LinuxGitEnvironment.appendConfiguration(environment, configuration)
        LinuxGitEnvironment.appendResourceConfiguration(environment, budget)
        return environment
    }

    private fun prepare(git: File): Triple<File, File, File> = synchronized(managedDirectoryLock) {
        require(Files.isDirectory(cache.toPath(), NOFOLLOW_LINKS)) { "Git 缓存目录无效。" }
        val exec = managedDirectory("git-exec-path", mapOf(
            "git" to git, "git-remote-http" to tools.gitRemoteHttps, "git-remote-https" to tools.gitRemoteHttps,
            "git-upload-pack" to git, "git-receive-pack" to git, "git-upload-archive" to git,
        ))
        Triple(exec, managedDirectory("git-empty-template", emptyMap()), managedDirectory("git-empty-hooks", emptyMap()))
    }

    private fun managedDirectory(name: String, links: Map<String, File>): File {
        val directory = File(cache, name).absoluteFile
        val path = directory.toPath()
        val expected = links.mapValues { (_, target) -> target.absoluteFile.toPath() }
        if (!Files.exists(path, NOFOLLOW_LINKS)) {
            Files.createDirectory(path)
            expected.forEach { (entry, target) -> Files.createSymbolicLink(path.resolve(entry), target) }
        }
        require(Files.isDirectory(path, NOFOLLOW_LINKS)) { "Git 受管目录不能是符号链接。" }

        fun readLinks(): Map<String, Path> = Files.newDirectoryStream(path).use { entries ->
            val paths = entries.associateBy { it.fileName.toString() }
            require(paths.keys == expected.keys && paths.values.all(Files::isSymbolicLink)) { "Git 受管目录内容不匹配。" }
            paths.mapValues { (entry, link) ->
                Files.readSymbolicLink(link).also { target ->
                    require(target.fileName == expected.getValue(entry).fileName) { "Git 受管链接目标名称不匹配。" }
                }
            }
        }

        val actual = readLinks()
        val outdated = expected.filter { (entry, target) -> actual[entry] != target }
        try {
            if (outdated.isNotEmpty()) {
                // 在同一缓存目录暂存新链接，原子替换时不会留下缺项。
                val staging = Files.createTempDirectory(path.parent, ".$name-")
                try {
                    outdated.forEach { (entry, target) -> Files.createSymbolicLink(staging.resolve(entry), target) }
                    require(directory.setWritable(true, true)) { "无法恢复 Git 受管目录的写权限。" }
                    outdated.keys.forEach { entry ->
                        Files.move(staging.resolve(entry), path.resolve(entry), ATOMIC_MOVE, REPLACE_EXISTING)
                    }
                    require(readLinks() == expected) { "Git 受管目录内容不匹配。" }
                } finally {
                    outdated.keys.forEach { Files.deleteIfExists(staging.resolve(it)) }
                    Files.delete(staging)
                }
            }
        } finally {
            require(directory.setWritable(false, false)) { "无法设定 Git 受管目录为只读。" }
        }
        return directory
    }

    companion object {
        private val managedDirectoryLock = Any()
        fun optionConsumesValue(command: String, option: String) =
            GitHostCommandPolicy.optionConsumesValue(command, option)

        fun validateArguments(arguments: List<String>) = GitHostCommandPolicy.validateArguments(arguments)

        private fun isLoopbackEndpoint(value: String): Boolean =
            value.startsWith("127.0.0.1:") && value.substringAfter(':').toIntOrNull() in 1..65535
    }
}
