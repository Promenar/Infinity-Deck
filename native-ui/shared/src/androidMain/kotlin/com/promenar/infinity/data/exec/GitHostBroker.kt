package com.promenar.infinity.data.exec

import com.promenar.infinity.data.linux.LinuxResourceBudget
import com.promenar.infinity.data.linux.LinuxResourceGovernor

/** 结构化工具和两种 shim 共用同一份 Git 配置及进程请求。 */
class GitHostBroker internal constructor(private val tools: PackagedHostTools, private val config: GitHostConfig) {
    internal fun request(
        translator: HostToolPathTranslator,
        cwd: String,
        args: List<String>,
        gitEnvironment: Map<String, String>,
        budget: LinuxResourceBudget,
        timeoutSeconds: Int,
        inputEnvironment: Map<String, String> = emptyMap(),
    ): BuiltinCommandRequest {
        val command = translator.translate("git", cwd, args, budget.effectiveThreads)
        val git = tools.availableTools()["git"] ?: throw HostToolException("TOOL_UNAVAILABLE", "宿主 Git 未打包。")
        return prepareGitHostCommand(
            git.absolutePath, command.directory, command.arguments, timeoutSeconds,
            config.environment(translator.roots, gitEnvironment, budget, inputEnvironment),
            GitRepositoryGuard(translator.roots, HostToolPathTranslator.forHost(translator.roots)::path, translator::path),
            memoryWatch = { LinuxResourceGovernor.watch(budget.jobMemoryBudgetBytes) },
        )
    }
}
