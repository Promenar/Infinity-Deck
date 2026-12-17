package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.BuiltinCommandOutput
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DesktopShellPermissionGuidanceTest {
    @Test
    fun `受限进程的本机权限拒绝提示如何申请逐次审批`() {
        val results = listOf(
            output(stderr = "zsh:1: operation not permitted: /fixture/outside"),
            output(stdout = "mkdir: /fixture/outside: Permission denied\r\n"),
            output(stderr = "Can't open user config file /fixture/.ssh/config: Operation not permitted", exitCode = 255),
        )
        for (result in results) {
            val guidance = desktopShellPermissionGuidance(MacExecutionPolicy.WORKSPACE_WRITE, result, isShell = true)
            assertNotNull(guidance)
            guidance.orEmpty().let {
                assertTrue("sandbox_mode=\"unrestricted\"" in it)
                assertTrue("escalation_reason" in it)
                assertTrue("核对" in it && "逐次审批" in it)
                assertFalse("/fixture" in it)
            }
        }
    }

    @Test
    fun `远程认证错误和未确认来源的输出不会提示提权`() {
        val failures = listOf(
            "user@sample: Permission denied (publickey).",
            "Host key verification failed.",
            "Permission denied",
            "test failed after reading the message operation not permitted",
            "chmod: /fixture/outside: No such file or directory",
        )
        for (failure in failures) {
            assertNull(desktopShellPermissionGuidance(MacExecutionPolicy.READ_ONLY, output(stdout = failure), isShell = true), failure)
        }
    }

    @Test
    fun `只在受限 shell 确实以失败码退出时提供提示`() {
        val denied = output(stderr = "zsh:1: permission denied: /fixture/outside")
        assertNull(desktopShellPermissionGuidance(MacExecutionPolicy.UNRESTRICTED_HOST, denied, isShell = true))
        assertNull(desktopShellPermissionGuidance(MacExecutionPolicy.READ_ONLY, denied, isShell = false))
        assertNull(desktopShellPermissionGuidance(MacExecutionPolicy.READ_ONLY, denied, isShell = true, hasSecretCapture = true))
        for (result in listOf(denied.copy(exitCode = 0), denied.copy(exitCode = null), denied.copy(timedOut = true), denied.copy(stoppedByUser = true))) {
            assertNull(desktopShellPermissionGuidance(MacExecutionPolicy.READ_ONLY, result, isShell = true))
        }
    }

    private fun output(stdout: String = "", stderr: String = "", exitCode: Int = 1) = BuiltinCommandOutput(
        exitCode = exitCode,
        timedOut = false,
        stdout = stdout,
        stderr = stderr,
        stdoutOriginalLength = stdout.length.toLong(),
        stderrOriginalLength = stderr.length.toLong(),
        stdoutTruncated = false,
        stderrTruncated = false,
    )
}
