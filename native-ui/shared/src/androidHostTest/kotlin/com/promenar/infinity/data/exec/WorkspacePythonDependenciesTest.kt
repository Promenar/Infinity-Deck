package com.promenar.infinity.data.exec

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace
import java.nio.file.Files
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WorkspacePythonDependenciesTest {
    @get:Rule val temporary = TemporaryFolder()

    private val workspace by lazy { temporary.newFolder("project's files") }
    private val deps get() = workspace.resolve(".deps/py")

    @Test fun `内置只在可装包的会话追加现有项目依赖并保留插件优先级`() {
        val base = mapOf("PYTHONPATH" to "stdlib:site:plugin", "INFINITY_PIP" to "1")
        assertThat(base.withWorkspacePython(workspace)).isEqualTo(base)
        assertThat(deps.parentFile.exists()).isFalse()
        deps.mkdirs()
        val expected = "stdlib:site:plugin:" + deps.absolutePath
        val env = base.withWorkspacePython(workspace)
        assertThat(env["PYTHONPATH"]).isEqualTo(expected)
        assertThat(env.withWorkspacePython(workspace)).isEqualTo(env)
        assertThat(env).doesNotContainKey("PIP_TARGET")
        val restricted = base - "INFINITY_PIP"
        assertThat(restricted.withWorkspacePython(workspace)).isEqualTo(restricted)
        assertThat(base.withWorkspacePython(temporary.newFolder("other"))).isEqualTo(base)
    }

    @Test fun `拒绝依赖根及父目录链接和路径分隔注入`() {
        val outside = temporary.newFolder("outside")
        val env = mapOf("INFINITY_PIP" to "1", "PYTHONPATH" to "stdlib")
        for (name in listOf(".deps", ".deps/py")) {
            val root = temporary.newFolder()
            val link = root.resolve(name)
            link.parentFile.mkdirs()
            Files.createSymbolicLink(link.toPath(), outside.toPath())
            assertThat(env.withWorkspacePython(root)).isEqualTo(env)
            assertThat(linuxExecSpec("python3", root, "shared", emptyList(), root, workspacePython = true).environment)
                .doesNotContainKey("PYTHONPATH")
        }
        val colon = temporary.newFolder("x:y")
        colon.resolve(".deps/py").mkdirs()
        assertThat(env.withWorkspacePython(colon)).isEqualTo(env)
        assertThat(outside.listFiles()).isEmpty()
    }

    @Test fun `Linux依赖路径使用访客工作目录且不污染无关进程`() {
        deps.mkdirs()
        val cwd = "/workspace/branch with spaces"
        val spec = linuxExecSpec("python3 -c 'import x'", workspace, "project", emptyList(), workspace,
            workspacePython = true, launchBinding = BranchLinuxCommandWorkspace(temporary.root, cwd))
        assertThat(spec.environment["PYTHONPATH"]).isEqualTo("$cwd/.deps/py")
        assertThat(spec.environment).doesNotContainKey("PIP_TARGET")
        assertThat(spec.argv.last()).isEqualTo("python3 -c 'import x'")
        assertThat(linuxExecSpec("", workspace, "project", emptyList(), workspace, workspacePython = true).environment)
            .doesNotContainKey("PYTHONPATH")
        for (command in listOf(". .venv/bin/activate && python3", ".venv/bin/python -m pip list")) {
            assertThat(linuxExecSpec(command, workspace, "project", emptyList(), workspace, workspacePython = true).environment)
                .doesNotContainKey("PYTHONPATH")
        }
        deps.resolve("sitecustomize.py").createNewFile()
        assertThat(linuxExecSpec("python3", workspace, "project", emptyList(), workspace, workspacePython = true).environment)
            .doesNotContainKey("PYTHONPATH")
    }

    @Test fun `Linux安装默认值只作用于当次安装且不产生启动写入`() {
        for (prefix in listOf("pip", "pip3", "python -m pip", "python3 -m pip")) {
            val result = probe("$prefix install 'package[extra]' && pip list")
            val invocation = prefix.replace(' ', '|')
            assertThat(result).isEqualTo(listOf("-|$invocation|install|--target|${deps.absolutePath}|package[extra]", "-|pip|list"))
        }
        assertThat(deps.parentFile.exists()).isFalse()
    }

    @Test fun `pip前置全局选项和选项值保持原位且不改变其他子命令`() {
        for (prefix in listOf("pip -q", "pip3 -vv --isolated", "python3 -m pip --disable-pip-version-check",
            "python -m pip --timeout 12 --log install --no-cache-dir")) {
            val invocation = prefix.replace(' ', '|')
            assertThat(probe("$prefix install -- 'demo extra' && pip show install"))
                .containsExactly("-|$invocation|install|--target|${deps.absolutePath}|--|demo extra", "-|pip|show|install")
                .inOrder()
        }
        assertThat(probe("pip -q install demo -t alt")).containsExactly("-|pip|-q|install|demo|-t|alt")
        assertThat(probe("VIRTUAL_ENV=active python3 -m pip -q install demo"))
            .containsExactly("-|python3|-m|pip|-q|install|demo")
        assertThat(probe("pip --python .venv install demo")).containsExactly("-|pip|--python|.venv|install|demo")
    }

    @Test fun `首次安装不预先挂载导入目录且后续执行重新核验`() {
        fun environment(command: String) = linuxExecSpec(command, workspace, "project", emptyList(), workspace,
            workspacePython = true).environment

        assertThat(environment("pip -q install demo && python3 -c 'import demo'")).doesNotContainKey("PYTHONPATH")
        assertThat(environment("python3")).doesNotContainKey("PYTHONPATH")
        assertThat(deps.mkdirs()).isTrue()
        deps.resolve("demo.py").createNewFile()
        assertThat(environment("python3 -c 'import demo'")).containsEntry("PYTHONPATH", "/workspace/.deps/py")
        for (command in listOf("pip list", "pip3 install demo", "python3 -m pip -q install demo")) {
            assertThat(environment(command)).doesNotContainKey("PYTHONPATH")
        }
        val builtin = mapOf("INFINITY_PIP" to "1", "PYTHONPATH" to "stdlib")
        for (name in listOf("pip", "pip.py", "sitecustomize.pyc", "usercustomize.so", "infinity_pip.py")) {
            val hook = deps.resolve(name)
            if (name == "pip") check(hook.mkdir()) else check(hook.createNewFile())
            assertThat(environment("python3")).doesNotContainKey("PYTHONPATH")
            assertThat(builtin.withWorkspacePython(workspace)).isEqualTo(builtin)
            check(hook.delete())
        }
    }

    @Test fun `显式目标与激活环境优先于Linux安装默认值`() {
        for (args in listOf("--target=custom", "-t tmp", "-tother", "--prefix /opt", "--root=temp", "--user")) {
            assertThat(probe("python3 -m pip install demo $args"))
                .containsExactly("-|python3|-m|pip|install|demo|" + args.replace(' ', '|'))
        }
        for (env in listOf("VIRTUAL_ENV=/venv", "CONDA_PREFIX=/env", "PIP_USER=1", "PIP_PREFIX=/prefix")) {
            assertThat(probe("$env pip3 install demo")).containsExactly("-|pip3|install|demo")
        }
        assertThat(probe("PIP_TARGET=explicit pip install demo")).containsExactly("explicit|pip|install|demo")
    }

    @Test fun `危险路径禁止隐式安装且不回落到全局目录`() {
        Files.createSymbolicLink(deps.parentFile.toPath(), temporary.newFolder("other").toPath())
        assertThat(probe("pip install demo", succeeds = false)).isEmpty()
        assertThat(probe("python3 -m pip --disable-pip-version-check install demo", succeeds = false)).isEmpty()
        assertThat(probe("pip install --target chosen demo")).containsExactly("-|pip|install|--target|chosen|demo")
    }

    /** 使用假命令验证实际 shell 的变量作用域，不触发安装和网络请求。 */
    private fun probe(command: String, succeeds: Boolean = true): List<String> {
        val bin = temporary.newFolder()
        for (name in listOf("pip", "pip3", "python", "python3")) {
            bin.resolve(name).apply {
                writeText(
                    $$"""
                    #!/bin/sh
                    printf '%s|%s' "${PIP_TARGET:--}" "${0##*/}"
                    for arg do printf '|%s' "$arg"; done
                    printf '\n'
                    """.trimIndent(),
                )
                check(setExecutable(true))
            }
        }
        val spec = linuxExecSpec(command, workspace, "project", emptyList(), workspace, workspaceDirectory = workspace.absolutePath,
            workspacePython = true)
        val process = ProcessBuilder(spec.argv).directory(workspace).apply {
            environment().clear()
            environment().putAll(spec.environment)
            environment()["PATH"] = bin.absolutePath
        }.start()
        val lines = process.inputStream.bufferedReader().use { it.readLines() }
        assertThat(process.waitFor() == 0).isEqualTo(succeeds)
        return lines
    }
}
