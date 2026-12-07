package com.promenar.infinity.data.exec

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LinuxMissingCommandGuidanceTest {
    @Test fun `Alpine命令别名指向实际提供命令的包`() {
        val aliases = mapOf(
            "sqlite3" to "sqlite", "diff" to "diffutils", "awk" to "gawk", "rg" to "ripgrep",
            "node" to "nodejs", "npx" to "npm", "ffprobe" to "ffmpeg", "g++" to "g++",
            "ssh" to "openssh-client-default", "scp" to "openssh-client-default", "yq" to "yq-go",
        )
        aliases.forEach { (command, pkg) ->
            assertThat(LinuxMissingCommandGuidance.packageFor(command)).isEqualTo(pkg)
            assertThat(LinuxMissingCommandGuidance.hint(127, "sh: $command: not found"))
                .contains("apk add $pkg")
        }
    }

    @Test fun `缺命令诊断保留命令 basename 和独立说明`() {
        val output = "/bin/sh: line 1: /usr/bin/sqlite3: not found"
        val diagnosis = requireNotNull(LinuxMissingCommandGuidance.diagnose(127, output))
        assertThat(LinuxMissingCommandGuidance.findMissingCommand(output)).isEqualTo("sqlite3")
        assertThat(diagnosis.missingCommand).isEqualTo("sqlite3")
        assertThat(diagnosis.suggestedPackage).isEqualTo("sqlite")
        assertThat(diagnosis.userMessage).isEqualTo("未找到命令 sqlite3（可通过 apk add sqlite 安装）")
        assertThat(diagnosis.agentGuidance).isEqualTo(LinuxMissingCommandGuidance.hint(127, output))
        assertThat(LinuxMissingCommandGuidance.diagnose(1, output)).isNull()
        assertThat(LinuxMissingCommandGuidance.findMissingCommand("permission denied")).isNull()
    }

    @Test fun `用户原因支持本地化的命令名和包名占位符`() {
        val defaults = RunModeMessages()
        val messages = RunModeMessages { key ->
            when (key) {
                RunModeMessage.USER_MISSING_COMMAND_PACKAGE -> "Command \"%1\$s\" not found (install with apk add %2\$s)"
                RunModeMessage.USER_MISSING_COMMAND_SEARCH -> "Command \"%1\$s\" not found (search with apk search)"
                else -> defaults(key)
            }
        }
        val mapped = requireNotNull(LinuxMissingCommandGuidance.diagnose(127, "sh: sqlite3: not found", messages))
        assertThat(mapped.userMessage).isEqualTo("Command \"sqlite3\" not found (install with apk add sqlite)")
        val unknown = requireNotNull(LinuxMissingCommandGuidance.diagnose(127, "sh: mystery: not found", messages))
        assertThat(unknown.userMessage).isEqualTo("Command \"mystery\" not found (search with apk search)")
        assertThat(unknown.suggestedPackage).isNull()
        assertThat(unknown.agentGuidance).contains("不要改用其它运行环境")
    }

    @Test fun `代理拒绝凭据且禁用交互时引导重新授权而不重试`() {
        listOf("Username", "Password").forEach { field ->
            val output = "fatal: could not read $field for 'http://127.0.0.1:43123': terminal prompts disabled"
            val diagnosis = requireNotNull(LinuxGitAuthGuidance.diagnose(128, output))
            val hint = LinuxMissingCommandGuidance.hint(128, output)
            assertThat(diagnosis.userMessage).isEqualTo(
                "远端拒绝了已保存的令牌（HTTP 401），令牌可能已过期或被撤销，请在「设置 → 执行环境与连接 → Git 凭据」重新登录。",
            )
            assertThat(diagnosis.agentGuidance).isEqualTo(hint)
            assertThat(diagnosis.missingCommand).isNull()
            assertThat(hint).contains("已保存的令牌")
            assertThat(hint).contains("设置 → 执行环境与连接 → Git 凭据")
            assertThat(hint).contains("重新登录 GitHub")
            assertThat(hint).contains("不要重试这条命令")
            assertThat(hint).contains("无需在 Linux 中另行登录")
        }
    }

    @Test fun `HTTPS远端缺少凭据时引导先保存再重试`() {
        val hint = LinuxMissingCommandGuidance.hint(128,
            "fatal: could not read Username for 'https://git.example.com:8443': terminal prompts disabled")
        assertThat(hint).contains("没有可用的已保存凭据")
        assertThat(hint).contains("保存该主机的凭据或登录 GitHub")
        assertThat(hint).contains("然后重试")
    }

    @Test fun `成功普通失败其它HTTP服务或已有代理中文说明不追加认证引导`() {
        val failed = "fatal: could not read Username for 'http://127.0.0.1:43123': terminal prompts disabled"
        assertThat(LinuxMissingCommandGuidance.hint(0, failed)).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(null, failed)).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(128, "fatal: repository not found")).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(128, failed.replace("127.0.0.1", "localhost"))).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(128, failed.replace("43123", "65536"))).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(128, failed.replace("http://127.0.0.1:43123", "http://other.test"))).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(128, "remote: GitHub 授权已失效，请在设置中重新登录。\n$failed")).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(128, "remote: 主机未配置，代理不转发。\nfatal: The requested URL returned error: 403")).isNull()
    }

    @Test fun `仅退出码127且确有缺少命令证据才附安装建议`() {
        assertThat(LinuxMissingCommandGuidance.hint(1, "sh: git: not found")).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(127, "permission denied")).isNull()
        assertThat(LinuxMissingCommandGuidance.hint(127, "sh: git: not found")).contains("apk add git")
        assertThat(LinuxMissingCommandGuidance.hint(127, "/bin/sh: line 1: pip: not found")).contains("apk add py3-pip")
        assertThat(LinuxMissingCommandGuidance.hint(127, "python3: command not found")).contains("apk add python3")
        assertThat(LinuxMissingCommandGuidance.hint(127, "mystery: not found")).contains("apk search")
    }

    @Test fun `支持资源占位符并提醒禁止切换执行环境`() {
        val messages = RunModeMessages { "Install with apk add %1\$s. Do not switch execution environments." }
        val hint = LinuxMissingCommandGuidance.hint(127, "sh: git: not found", messages)
        assertThat(hint).contains("apk add git")
        assertThat(hint).contains("Do not switch")
    }
}
