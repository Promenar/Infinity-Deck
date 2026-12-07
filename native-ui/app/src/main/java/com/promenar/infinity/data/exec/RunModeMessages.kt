package com.promenar.infinity.data.exec

import com.promenar.infinity.data.git.remote.GitCredentialHost
import java.net.URI

/** 执行层保持可在 JVM 验证，应用通过资源函数注入当前语言。 */
enum class RunModeMessage {
    LINUX_UNAVAILABLE,
    MODE_REQUIRED,
    BUILTIN_TOOL_BLOCKED,
    MODE_CHANGED,
    INSTALL_PACKAGE,
    SEARCH_PACKAGE,
    USER_MISSING_COMMAND_PACKAGE,
    USER_MISSING_COMMAND_SEARCH,
}

class RunModeMessages(private val text: (RunModeMessage) -> String = { key ->
    when (key) {
        RunModeMessage.LINUX_UNAVAILABLE -> "该会话使用 Linux 模式，但 Linux 环境当前不可用。请在会话中修复环境或手动切换运行模式。"
        RunModeMessage.MODE_REQUIRED -> "请先在会话中选择运行模式。"
        RunModeMessage.MODE_CHANGED -> "会话运行模式已改变，该调用未执行。请按当前模式重新发起工具调用。"
        RunModeMessage.BUILTIN_TOOL_BLOCKED -> "该会话使用 Linux 模式，请用 shell_exec 执行 Linux 命令；不要改用其它运行环境。"
        RunModeMessage.INSTALL_PACKAGE -> "可以用 apk add %s 安装缺少的软件包（遵循命令审批）；不要改用其它运行环境。"
        RunModeMessage.SEARCH_PACKAGE -> "可以用 apk search 查找软件包，再用 apk add 安装（遵循命令审批）；不要改用其它运行环境。"
        RunModeMessage.USER_MISSING_COMMAND_PACKAGE -> "未找到命令 %1\$s（可通过 apk add %2\$s 安装）"
        RunModeMessage.USER_MISSING_COMMAND_SEARCH -> "未找到命令 %1\$s（可用 apk search 查找对应软件包）"
    }
}) {
    operator fun invoke(key: RunModeMessage): String = text(key)
}

data class LinuxCommandDiagnosis(
    val userMessage: String?,
    val agentGuidance: String?,
    val missingCommand: String? = null,
    val suggestedPackage: String? = null,
)

object LinuxMissingCommandGuidance {
    private val packages = mapOf(
        "git" to "git",
        "python" to "python3",
        "python3" to "python3",
        "pip" to "py3-pip",
        "pip3" to "py3-pip",
        "bash" to "bash",
        "curl" to "curl",
        "file" to "file",
        "jq" to "jq",
        "sqlite" to "sqlite",
        "sqlite3" to "sqlite",
        "tree" to "tree",
        "less" to "less",
        "nano" to "nano",
        "zip" to "zip",
        "unzip" to "unzip",
        "patch" to "patch",
        "diff" to "diffutils",
        "tar" to "tar",
        "xz" to "xz",
        "gawk" to "gawk",
        "awk" to "gawk",
        "rg" to "ripgrep",
        "ripgrep" to "ripgrep",
        "node" to "nodejs",
        "nodejs" to "nodejs",
        "npm" to "npm",
        "npx" to "npm",
        "ffmpeg" to "ffmpeg",
        "ffprobe" to "ffmpeg",
        "make" to "make",
        "cmake" to "cmake",
        "gcc" to "gcc",
        "g++" to "g++",
        "ssh" to "openssh-client-default",
        "scp" to "openssh-client-default",
        "rsync" to "rsync",
        "zstd" to "zstd",
        "yq" to "yq-go",
        "bc" to "bc",
        "vim" to "vim",
        "wget" to "wget",
    )
    private val missing = Regex("([A-Za-z0-9_.+/-]+): (?:command )?not found\\b", RegexOption.IGNORE_CASE)

    fun findMissingCommand(output: String): String? =
        missing.find(output)?.groupValues?.get(1)?.substringAfterLast('/')

    fun packageFor(command: String): String? = packages[command]

    fun diagnose(exitCode: Int?, output: String, messages: RunModeMessages = RunModeMessages()): LinuxCommandDiagnosis? {
        val command = if (exitCode == 127) findMissingCommand(output) else null
        if (command == null) return LinuxGitAuthGuidance.diagnose(exitCode, output)
        val pkg = packageFor(command)
        val userMessage = if (pkg == null) {
            messages(RunModeMessage.USER_MISSING_COMMAND_SEARCH).format(command)
        } else {
            messages(RunModeMessage.USER_MISSING_COMMAND_PACKAGE).format(command, pkg)
        }
        val agentGuidance = if (pkg == null) {
            messages(RunModeMessage.SEARCH_PACKAGE)
        } else {
            messages(RunModeMessage.INSTALL_PACKAGE).replace("%1\$s", pkg).replace("%s", pkg)
        }
        return LinuxCommandDiagnosis(userMessage, agentGuidance, command, pkg)
    }

    fun hint(exitCode: Int?, output: String, messages: RunModeMessages = RunModeMessages()): String? =
        diagnose(exitCode, output, messages)?.agentGuidance
}

/** 原生 git 的 401 响应正文可能被凭据交互错误覆盖，按实际错误补齐设置入口。 */
object LinuxGitAuthGuidance {
    private val promptDisabled = Regex("could not read (?:Username|Password) for '(https?://[^'\\r\\n]+)': terminal prompts disabled")
    private val remoteExplanation = Regex("(?m)^remote: .*?[\\u3400-\\u9fff]")
    private const val SETTINGS = "设置 → 执行环境与连接 → Git 凭据"

    fun diagnose(exitCode: Int?, output: String): LinuxCommandDiagnosis? {
        if (exitCode == null || exitCode == 0 || remoteExplanation.containsMatchIn(output)) return null
        val address = promptDisabled.find(output)?.groupValues?.get(1) ?: return null
        val uri = runCatching { URI(address) }.getOrNull() ?: return null
        return when {
            uri.scheme == "http" && uri.host == "127.0.0.1" && uri.port in 1..65535 -> {
                val cause = "远端拒绝了已保存的令牌（HTTP 401），令牌可能已过期或被撤销"
                LinuxCommandDiagnosis(
                    userMessage = "$cause，请在「$SETTINGS」重新登录。",
                    agentGuidance = "$cause。请让用户在 $SETTINGS 中重新登录 GitHub 或更换该主机的令牌，不要重试这条命令；无需在 Linux 中另行登录。",
                )
            }
            uri.scheme == "https" && GitCredentialHost.of(uri.host ?: return null, uri.port) != null -> {
                val cause = "该 HTTPS 主机没有可用的已保存凭据"
                LinuxCommandDiagnosis(
                    userMessage = "$cause，请在「$SETTINGS」保存凭据或登录 GitHub。",
                    agentGuidance = "$cause。请让用户在 $SETTINGS 中保存该主机的凭据或登录 GitHub，然后重试；无需在 Linux 中另行登录。",
                )
            }
            else -> null
        }
    }

    fun hint(exitCode: Int?, output: String): String? = diagnose(exitCode, output)?.agentGuidance
}
