package com.promenar.infinity.data.exec

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

/** 只在执行会话时探测。自动检查 Git、环境维护和终端启动均不加载项目模块。 */
internal fun Map<String, String>.withWorkspacePython(workspace: File): Map<String, String> {
    val base = get("PYTHONPATH")?.takeIf { it.isNotBlank() } ?: return this
    if (get("INFINITY_PIP") != "1") return this
    val path = workspace.absolutePath
    if (!safePythonRoot(path) || inspectPythonDirectory(workspace)?.exists != true) return this
    val target = "$path/.deps/py"
    if (target in base.split(File.pathSeparatorChar)) return this
    return this + ("PYTHONPATH" to "$base${File.pathSeparator}$target")
}

private data class PythonDirectory(val exists: Boolean, val writable: Boolean)

private fun safePythonRoot(path: String) = path.startsWith('/') && path.length > 1 &&
    path.none { it == ':' || it.isISOControl() } && path.split('/').drop(1).none { it.isEmpty() || it == "." || it == ".." }

/** 逐层拒绝链接及非目录，区分确实缺失和无法访问。探测不创建任何目录。 */
private fun inspectPythonDirectory(workspace: File): PythonDirectory? = runCatching {
    var current = workspace.toPath()
    if (!Files.isDirectory(current, NOFOLLOW_LINKS)) return null
    var writable = Files.isWritable(current)
    for (name in listOf(".deps", "py")) {
        current = current.resolve(name)
        if (Files.notExists(current, NOFOLLOW_LINKS)) return PythonDirectory(false, writable)
        if (!Files.isDirectory(current, NOFOLLOW_LINKS)) return null
        writable = writable && Files.isWritable(current)
    }
    // 避免覆盖启动钩子与内置命令，扩展名可能包含平台和 ABI。
    Files.newDirectoryStream(current).use { entries ->
        if (entries.any { it.fileName.toString().substringBefore('.') in STARTUP_MODULES }) return null
    }
    PythonDirectory(true, writable)
}.getOrNull()

private val STARTUP_MODULES = setOf("sitecustomize", "usercustomize", "infinity_git", "infinity_pip", "pip")
private val PIP_COMMAND = Regex("""\bpip(?:3(?:\.\d+)?)?\b""")
private val VIRTUAL_ENVIRONMENT = Regex(
    """(?:/bin/(?:activate|python|pip)|\b(?:VIRTUAL_ENV|CONDA_PREFIX|venv|virtualenv)\b|\b(?:conda|poetry|uv)\s+(?:run|activate)\b)""",
)

/** 访客路径与宿主路径分开，分支只复用子工作树。默认安装位置限定在本次 shell 的普通安装命令。 */
internal fun linuxWorkspacePython(
    command: String,
    workspace: File,
    guest: String,
    environment: MutableMap<String, String>,
): String {
    if (command.isBlank()) return command
    val directory = if (safePythonRoot(guest)) inspectPythonDirectory(workspace) else null
    // 安装及查询 pip 本身不加载项目依赖。新装目录等下一次命令重新核验，防止同次安装引入启动钩子。
    val pip = PIP_COMMAND.containsMatchIn(command)
    if (directory?.exists == true && !pip && !VIRTUAL_ENVIRONMENT.containsMatchIn(command)) {
        environment["PYTHONPATH"] = "$guest/.deps/py"
    }
    if (!pip || "install" !in command) return command
    // 目标不可写或含链接时拒绝隐式安装，避免意外回落到系统环境。显式目标仍走原命令。
    val target = if (directory?.writable == true) guest.replace("'", "'\\''") else ""
    return linuxPipPrelude(target) + "\n" + command
}

/** 按 shell 展开后的原始实参判断，不改写用户源码，不给后续命令、子进程或虚拟环境常驻 PIP_TARGET。 */
private fun linuxPipPrelude(quotedRoot: String): String = $$"""
    __infinity_install() (
        if [ -n "${VIRTUAL_ENV:-}${CONDA_PREFIX:-}${PIP_TARGET+x}${PIP_PREFIX+x}${PIP_ROOT+x}${PIP_USER+x}${PIP_PYTHON+x}" ]; then
            command "$@"; exit $?
        fi
        # 保留解释器前缀和 pip 全局选项，跳过需要单独取值的选项。
        case "$1" in
            python|python3) skip=3 ;;
            *) skip=1 ;;
        esac
        index=0
        install=0
        for arg do
            index=$((index + 1))
            if [ "$skip" -gt 0 ]; then skip=$((skip - 1)); continue; fi
            case "$arg" in
                -t*|--target|--target=*|--prefix|--prefix=*|--root|--root=*|--user|--python|--python=*|--help|-h)
                    command "$@"; exit $? ;;
            esac
            if [ "$install" -gt 0 ]; then continue; fi
            case "$arg" in
                install) install=$index ;;
                --log|--proxy|--retries|--timeout|--exists-action|--trusted-host|--cert|--client-cert|--cache-dir|--use-feature|--use-deprecated|--keyring-provider|--resume-retries)
                    skip=1 ;;
                -*) ;;
                *) command "$@"; exit $? ;;
            esac
        done
        if [ "$install" -eq 0 ]; then command "$@"; exit $?; fi
        root='$$quotedRoot'
        if [ -z "$root" ] || [ -L "$root/.deps" ] || [ -L "$root/.deps/py" ]; then
            printf '%s\n' '当前工作区无法安全安装 Python 依赖，请指定可写的安装位置。' >&2
            exit 2
        fi
        # 在 install 后插入选项，保留参数边界和 -- 分隔符，不向构建子进程传递 PIP_TARGET。
        index=0
        for arg in "$@"; do
            if [ "$index" -eq 0 ]; then set --; fi
            index=$((index + 1))
            set -- "$@" "$arg"
            if [ "$index" -eq "$install" ]; then set -- "$@" --target "$root/.deps/py"; fi
        done
        command "$@"
    )
    pip() { __infinity_install pip "$@"; }
    pip3() { __infinity_install pip3 "$@"; }
    python() { if [ "${1-}:${2-}" = -m:pip ]; then __infinity_install python "$@"; else command python "$@"; fi; }
    python3() { if [ "${1-}:${2-}" = -m:pip ]; then __infinity_install python3 "$@"; else command python3 "$@"; fi; }
""".trimIndent()
