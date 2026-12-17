package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.BuiltinCommandOutput

/** 进程输出只用于生成建议，无法证明拒绝来自 Seatbelt。 */
internal fun desktopShellPermissionGuidance(
    policy: MacExecutionPolicy,
    result: BuiltinCommandOutput,
    isShell: Boolean,
    hasSecretCapture: Boolean = false,
): String? {
    if (!isShell || hasSecretCapture || policy == MacExecutionPolicy.UNRESTRICTED_HOST ||
        result.exitCode == null || result.exitCode == 0 || result.timedOut || result.stoppedByUser ||
        result.killedExternally || result.memoryPressureCancelled
    ) return null
    val lines = result.stderr.lineSequence() + result.stdout.lineSequence()
    if (lines.none { LOCAL_PERMISSION_DIAGNOSTICS.containsMatchIn(it.trim()) }) return null
    return "命令输出显示可能遇到本机权限限制。先核对原命令是否已产生副作用。确认任务需要宿主权限且仍需执行时，" +
        "提交新的 shell_exec 调用，设置 sandbox_mode=\"unrestricted\"，并用 escalation_reason 说明所需权限和用途。" +
        "按风险审批档会逐次审批。审批被拒后停止该操作。"
}

private const val PERMISSION_ERROR = "(?:operation not permitted|permission denied)"
private val LOCAL_PERMISSION_DIAGNOSTICS = Regex(
    """^(?:(?:zsh|sh|bash)(?::\d+)?: $PERMISSION_ERROR:|""" +
        """(?:zsh|sh|bash|cat|chmod|cp|git|ls|mkdir|mv|rm|stat|touch)(?::\d+)?: .*: $PERMISSION_ERROR$|""" +
        """(?:can't open user config file|load key) .+: $PERMISSION_ERROR$)""",
    RegexOption.IGNORE_CASE,
)
