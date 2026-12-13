package com.promenar.infinity.data.git

import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.exec.BuiltinCommandRunner
import com.promenar.infinity.data.exec.BuiltinExecEnvironment
import java.io.File

class BuiltinGitPythonRuntime(private val environment: BuiltinExecEnvironment) : GitPythonRuntime {
    override val available: Boolean get() = environment.pythonAvailable
    override val launcher: File get() = environment.pythonLauncher
    override fun environment(workspace: File, kind: String): Map<String, String> = environment.forPython(workspace, kind)
}

class BuiltinGitInspectCommandRunner(private val runner: BuiltinCommandRunner) : GitInspectCommandRunner {
    override suspend fun run(command: GitInspectCommand): GitInspectProcessResult {
        val output = runner.run(
            BuiltinCommandRequest(
                argv = command.argv,
                workingDirectory = command.workingDirectory,
                environment = command.environment,
                stdin = null,
                timeoutSeconds = command.timeoutSeconds,
            ),
        )
        return GitInspectProcessResult(output.exitCode, output.timedOut, output.stderr)
    }
}
