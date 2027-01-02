package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.exec.CommandAttachment
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.secret.SecretCapture
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.ExecToolArguments
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID

private fun workspaceNote(linux: Boolean = false, isDesktop: Boolean = defaultPlatformCapabilities().isDesktop): String =
    if (isDesktop) {
        "命令权限随会话审批档。macOS Seatbelt 的 WORKSPACE_WRITE 档可写入当前工作区（\$INFINITY_WORKSPACE）、临时目录（\$TMPDIR）和设置中启用的开发缓存。" +
            "READ_ONLY 档限制写入。用户技能目录（\$INFINITY_SKILLS）在沙箱内默认只读，项目技能位于工作区 .agents/skills/。" +
            "沙箱内家目录默认只读，显式授权目录按设置开放，凭据与应用关键数据受保护。使用 background:true 启动后台任务，保持主命令在前台运行，并用 job_* 查询或管理任务。"
    } else "命令以本应用的 Android 用户运行，可访问应用数据，不受工作区路径约束；按风险审批档下严格解析的零副作用只读 shell 命令免审批，其余命令与脚本逐条审批，免批准档常规命令免审批，被拒后不要重复。针对系统根目录（/）、共享存储根目录（/sdcard、/storage/emulated/0）、应用数据根目录、Linux 系统根目录或未展开根目录变量的毁灭性删除/覆盖命令在两档下均直接硬拦截（EXEC_BLOCKED_CATASTROPHIC_COMMAND）且不可审批。修改 databases/、shared_prefs/、no_backup/ 或诊断日志前，必须向用户说明目的与影响并取得明确书面同意；修改用户技能改用技能真实路径下的文件工具，由审批卡确认，不用命令改 files/agent_skills/；files/python-user 的 pip 安装属于正常使用。结果 runtime_changes 报告关键数据元数据变化，runtime_scan_notes 说明扫描跳过。" +
    "background:true 立即返回后台任务号，任务不随生成取消；主命令须保持前台运行，退出时任务结束并清理子进程，不要自行守护化；检测结果在结束后的 job_status/job_wait 中提供。max_runtime_minutes 默认120、上限1440，后台不使用 timeout_seconds；on_exit 为 none/notify/wake，默认 notify，长任务优先 wake。私有根后台任务在快照中运行，结束合入，冲突保留到 jobs/；运行中日志通过状态查询发布。Play版只在应用前台保证运行。" +
    "命令直接读写会话工作区：删除或覆盖的文件无法恢复；结束后自动对账，结果的 workspace_changes 列出新增、修改、删除与移动的工作区路径。" +
    (if (linux) "工作目录为 /workspace（INFINITY_WORKSPACE=/workspace）；有真实路径的可用挂载位于 /mnt/<别名>，SAF 挂载只供文件工具访问。" else "工作目录即工作区真实路径（\$INFINITY_WORKSPACE），与文件工具使用同一套真实 Android 路径，输出直接保留真实路径；真实路径挂载可直接按其真实路径访问，仅 SAF 挂载与 /mnt/knowledge 资料库对命令不可见。") +
    (if (linux) "用户级技能位于 /mnt/skills（INFINITY_SKILLS=/mnt/skills）。" else "用户级技能真实目录对应环境变量 INFINITY_SKILLS（shell 用 \$INFINITY_SKILLS，Python 用 os.environ['INFINITY_SKILLS']），与文件工具路径一致。") +
    "项目级技能位于工作区内 .agents/skills/，请用相对路径或真实路径访问。" +
    "会话使用自选工作区（项目文件夹或共享文件夹）时，命令直接在该目录运行，不对账，结果不含 workspace_changes，可用 git status 查看改动。" +
    "timeout_seconds 默认 60，最多 600；超时或结束时结束整个进程组（含后台进程）；本应用被系统暂停的时间不计入超时（结果给出 paused_ms）。" +
    "用户可在通知栏停止命令（error_code 为 EXEC_STOPPED，不要自动重试）。stdout、stderr 各保留尾部 32000 字符。"

private fun dependencyGuide(pipAvailable: Boolean): String =
    "先按项目声明和锁文件复用现有依赖、标准库与已启用插件。只验证所需功能，避免重复探测和重写成熟实现。" +
        (if (pipAvailable) "缺纯 Python 包经授权优先在工作区根用 python3 -m infinity_pip install --target .deps/py --only-binary=:all: 包名==版本。合规的 .deps/py 自动加入导入路径，验证实际导入与功能。" else "") +
        "原生扩展先查兼容插件，不自动切换环境。"

/** 本机命令由调用所属会话的固定运行模式选择后端。 */
class ShellExecSkill(
    private val service: BuiltinExecService,
    private val jobs: com.promenar.infinity.data.jobs.BackgroundJobManager? = null,
    private val isDesktop: Boolean = defaultPlatformCapabilities().isDesktop,
) : SkillDefinition {
    private val supportsInteractive = !isDesktop && jobs != null && service.builtinPtyAvailable
    private val interactiveSchema = if (supportsInteractive)
        """"interactive":{"type":"boolean","description":"内置模式需要终端输入时传 true，默认 false。与 stdin、capture_secret 互斥。Linux 已默认使用终端。"},"""
    else ""
    override val id = "shell_exec"
    override val name = id
    override val risk = ToolRisk.PROCESS
    override val description: String get() = if (isDesktop) {
        "使用 /bin/zsh 执行命令。PATH 优先采用宿主机登录 PATH，并补入已安装的 Homebrew 与用户 CLI 目录；用 command -v 查询实际入口。" +
            "普通命令和显式后台命令使用真实 PTY，stdout 与 stderr 合流。前台默认 15 秒让出，之后可用 job_wait、job_input 和 job_stop 接管。" +
            "前台传入 stdin 或 capture_secret 时使用独立管道。capture_secret 可捕获标准输出或文件到会话保密库，只返回安全占位。" +
            "sandbox_mode 默认 auto。按风险审批档在 Seatbelt 内区分 READ_ONLY 和 WORKSPACE_WRITE，确认需要宿主权限时可直接传 unrestricted 与 escalation_reason 逐次申请。免批准档默认在 macOS 宿主直接执行，可传 workspace_write 显式缩小本次执行权限。" +
            "使用 macOS 本机 SSH 别名时，通过 /usr/bin/ssh -o BatchMode=yes 沿用本机配置与免密认证。" +
            workspaceNote(isDesktop = isDesktop)
    } else "在本机用系统 /system/bin/sh 执行命令（POSIX sh 与系统 toybox，可用命令随设备不同），无需 Termux；" +
        (if (supportsInteractive) "内置命令默认使用管道。需要交互时传 interactive:true，使用本机 PTY 合并标准输出和错误，省略 stdin 和 capture_secret。可同时传 background:true 立即取得任务号，或等待前台自动让出，再用 job_input 回答提示。job_input 仅限普通文本，禁止输入密码、令牌等秘密。" else "") +
        "python3/python 调用内置 Python 3.14（仅 arm64 设备）；git 为内置 dulwich 包装，支持 clone/status/add/commit/log/diff/branch/checkout/pull/push 等常用子命令，" +
        "HTTPS 可使用应用保存的 Git 凭据，SSH 可使用已保存且固定主机密钥的 SSH 主机。提交前需 git config user.name 与 user.email，不支持的子命令返回 GIT_UNSUPPORTED。" +
        dependencyGuide(service.pipAvailable) +
        "按需用 command -v 核对不确定的命令。若已提供 npm，优先使用锁文件与 --ignore-scripts；若有 ccrun，可运行 C 程序。" +
        "python3/python 是当前 shell 函数，子 Python 用 sys.executable" +
        (if (service.pipAvailable) "，子进程装包用 sys.executable 配合 -m infinity_pip" else "") +
        "。详见 infinity-deck 的 references/command-execution.md。" + workspaceNote(isDesktop = isDesktop)
    override val mcpServerId: String? = null
    override val parametersSchema = if (isDesktop) """
        {"type":"object","properties":{"command":{"type":"string","description":"在 /bin/zsh -c 中执行的命令"},
        ${ExecToolArguments.TITLE_SCHEMA},"timeout_seconds":{"type":"integer","description":"1–600 秒，默认 60"},
        "stdin":{"type":"string","description":"可选标准输入；前台交互命令请省略，保留 PTY 供 job_input 使用"},
        "yield_after_seconds":{"type":"integer","description":"macOS 前台自动让出阈值，默认 min(15,timeout_seconds)，0 关闭；不得超过 timeout_seconds，保密捕获期间不让出"},
        "sandbox_mode":{"type":"string","enum":["auto","workspace_write","unrestricted"],"description":"auto 随会话审批档，风险档使用 Seatbelt，免批准档直接在宿主执行。workspace_write 显式使用 Seatbelt，unrestricted 请求宿主执行"},
        "escalation_reason":{"type":"string","description":"风险档请求 unrestricted 时，说明所需权限的范围与用途，供逐次审批"},
        ${BACKGROUND_EXEC_SCHEMA},${SecretCapture.schema}},"required":["command"],"additionalProperties":false}
    """.trimIndent() else """{"type":"object","properties":{"command":{"type":"string","description":"在 sh -c 中执行的命令"},${ExecToolArguments.TITLE_SCHEMA},"timeout_seconds":{"type":"integer","description":"1–600 秒，默认 60"},"stdin":{"type":"string","description":"可选标准输入；交互命令请省略"},${interactiveSchema}"yield_after_seconds":{"type":"integer","description":"终端前台自动让出阈值，0 关闭自动让出，用户和插队仍可让出；默认 min(15,timeout_seconds)，不得超过 timeout_seconds"},${BACKGROUND_EXEC_SCHEMA},${SecretCapture.schema}},"required":["command"],"additionalProperties":false}"""
    private val validator = ToolSchemaValidator()

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult {
        val normalized = ExecToolArguments.normalize(args)
        val values = normalized.arguments
        val sandboxMode = if (isDesktop) (values["sandbox_mode"] as? JsonPrimitive)?.content else null
        val escalationReason = if (isDesktop) (values["escalation_reason"] as? JsonPrimitive)?.content else null
        if (values.backgroundRequested() && "capture_secret" in values) return secretCaptureBackgroundFailure(id)
        if (values.backgroundRequested()) return runBackgroundExec(
            id, parametersSchema, args, context, jobs, com.promenar.infinity.domain.jobs.BackgroundJobRunner.SHELL, "command",
            desktopSandboxMode = sandboxMode,
        )
        val result = runBuiltin(id, validator, parametersSchema, values, ::invalid) { timeout, stdin ->
            val interactive = (values["interactive"] as? JsonPrimitive)?.booleanOrNull == true
            if (interactive && (stdin != null || "capture_secret" in values)) {
                return@runBuiltin invalid("interactive:true 与 stdin、capture_secret 互斥")
            }
            val capture = SecretCapture.parse(values)
            val command = (values.getValue("command") as JsonPrimitive).content
            if (command.isBlank()) return@runBuiltin invalid("command 不能为空")
            if (command.length > MAX_COMMAND_CHARS) return@runBuiltin invalid("command 超过 $MAX_COMMAND_CHARS 字符，请把脚本写入工作区文件后执行")
            val mode = context.runMode ?: service.runModeForSession(context.sessionId)
            val threshold = ExecToolArguments.integer(values, "yield_after_seconds", minOf(15, timeout), 0..timeout)
            suspend fun run(live: ToolLiveOutputSink, attachment: CommandAttachment? = null): CommandToolResult =
                if (isDesktop) service.runShell(context.workspaceRootUuid, context.sessionId, command, stdin, timeout, live,
                    expectedMode = mode, attachment = attachment, capture = capture,
                    sandboxMode = sandboxMode, escalationReason = escalationReason)
                else service.runShell(context.workspaceRootUuid, context.sessionId, command, stdin, timeout, live,
                    expectedMode = mode, attachment = attachment, capture = capture)
            if (jobs != null && (!isDesktop || capture == null)) {
                val minutes = ExecToolArguments.integer(values, "max_runtime_minutes", 120, 1..1440)
                val action = com.promenar.infinity.domain.jobs.BackgroundJobExitAction.fromWire((values["on_exit"] as? JsonPrimitive)?.content ?: "notify")!!
                jobs.runForeground(context.sessionId, context.workspaceRootUuid, command,
                    if ((mode == com.promenar.infinity.domain.model.SessionRunMode.LINUX || isDesktop || interactive) && capture == null) threshold else 0,
                    minutes, action, context.liveOutput, ExecToolArguments.title(values),
                    if (mode == com.promenar.infinity.domain.model.SessionRunMode.LINUX) com.promenar.infinity.domain.jobs.BackgroundJobRunner.LINUX else com.promenar.infinity.domain.jobs.BackgroundJobRunner.SHELL,
                    interactive = interactive) { attachment, live ->
                    run(live, attachment)
                }
            } else com.promenar.infinity.data.exec.ToolExecutionControls.controlled(com.promenar.infinity.data.exec.ToolExecutionControls.Kind.FOREGROUND) {
                run(context.liveOutput)
            }
        }
        return result.copy(content = normalized.result(kotlinx.serialization.json.Json.parseToJsonElement(result.content) as JsonObject).toString())
    }

    private fun invalid(reason: String?) = CommandToolResult(
        errorCode = "EXEC_INVALID_ARGUMENTS",
        guidance = (reason?.take(200)?.let { "参数无效：$it。" } ?: "") +
            "command 必填（不超过 32000 字符）；timeout_seconds 为 1–600 的整数；stdin 可选。",
    )

    private companion object {
        const val MAX_COMMAND_CHARS = 32_000
    }
}

/** 使用平台提供的 Python 运行代码。 */
class PythonExecSkill(
    private val service: BuiltinExecService,
    private val jobs: com.promenar.infinity.data.jobs.BackgroundJobManager? = null,
    private val isDesktop: Boolean = defaultPlatformCapabilities().isDesktop,
) : SkillDefinition {
    override val id = "python_exec"
    override val name = id
    override val risk = ToolRisk.PROCESS
    override val description = if (isDesktop) {
        "使用宿主机 python3 -B -c 执行代码。sys.path 包含工作区根，可导入工作区模块；可用包取决于实际选中的 Python 环境。" +
            workspaceNote(isDesktop = isDesktop)
    } else "用内置 Python 3.14 以 python -c 执行代码（仅 arm64 设备；含 ssl、sqlite3、json、csv、zipfile 等标准库与 dulwich（import dulwich.porcelain 操作 git 仓库）；" +
        "sys.path 包含工作区根，可导入工作区模块）。" + dependencyGuide(service.pipAvailable) +
        workspaceNote(isDesktop = isDesktop)
    override val mcpServerId: String? = null
    override val parametersSchema = """{"type":"object","properties":{"code":{"type":"string","description":"Python 源码"},${ExecToolArguments.TITLE_SCHEMA},"timeout_seconds":{"type":"integer","description":"1–600 秒，默认 60"},"stdin":{"type":"string","description":"可选标准输入"},${BACKGROUND_EXEC_SCHEMA},${SecretCapture.schema}},"required":["code"],"additionalProperties":false}"""
    private val validator = ToolSchemaValidator()

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult {
        if (args.backgroundRequested() && "capture_secret" in args) return secretCaptureBackgroundFailure(id)
        if (args.backgroundRequested()) return runBackgroundExec(id, parametersSchema, args, context, jobs, com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON, "code")
        return runBuiltin(id, validator, parametersSchema, args, ::invalid) { timeout, stdin ->
            val capture = SecretCapture.parse(args)
            val code = (args.getValue("code") as JsonPrimitive).content
            when {
                code.isBlank() -> invalid("code 不能为空")
                code.length > MAX_CODE_CHARS -> invalid("code 超过 $MAX_CODE_CHARS 字符，请把代码写入工作区文件后用 shell_exec 运行 python3 文件")
                // 单个 execve 参数上限 128 KiB。
                code.toByteArray(Charsets.UTF_8).size > MAX_CODE_BYTES -> invalid("code 的 UTF-8 编码超过 $MAX_CODE_BYTES 字节，请把代码写入工作区文件后用 shell_exec 运行 python3 文件")
                else -> if (jobs == null || isDesktop && capture != null) service.runPython(context.workspaceRootUuid, context.sessionId, code, stdin, timeout, context.liveOutput, expectedMode = context.runMode, capture = capture)
                else {
                    val mode = context.runMode ?: service.runModeForSession(context.sessionId)
                    val minutes = ExecToolArguments.integer(args, "max_runtime_minutes", 120, 1..1440)
                    val action = com.promenar.infinity.domain.jobs.BackgroundJobExitAction.fromWire((args["on_exit"] as? JsonPrimitive)?.content ?: "notify")!!
                    jobs.runForeground(context.sessionId, context.workspaceRootUuid, code, 0, minutes, action, context.liveOutput,
                        ExecToolArguments.title(args), if (mode == com.promenar.infinity.domain.model.SessionRunMode.LINUX)
                            com.promenar.infinity.domain.jobs.BackgroundJobRunner.LINUX else com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON) { attachment, live ->
                        service.runPython(context.workspaceRootUuid, context.sessionId, code, stdin, timeout, live, expectedMode = mode, capture = capture, attachment = attachment)
                    }
                }
            }
        }

    }

    private fun invalid(reason: String?) = CommandToolResult(
        errorCode = "EXEC_INVALID_ARGUMENTS",
        guidance = (reason?.take(200)?.let { "参数无效：$it。" } ?: "") +
            "code 必填（不超过 40000 字符）；timeout_seconds 为 1–600 的整数；stdin 可选。",
    )

    private companion object {
        const val MAX_CODE_CHARS = 40_000
        const val MAX_CODE_BYTES = 120_000
    }
}

private suspend fun runBuiltin(
    id: String,
    validator: ToolSchemaValidator,
    schema: String,
    args: JsonObject,
    invalid: (String?) -> CommandToolResult,
    body: suspend (timeoutSeconds: Int, stdin: String?) -> CommandToolResult,
): ToolResult {
    val result = try {
        when (val validation = validator.validate(schema, args)) {
            is ToolSchemaValidation.Invalid -> invalid("${validation.error.path}：${validation.error.message}")
            else -> {
                val timeout = ExecToolArguments.integer(args, "timeout_seconds", DEFAULT_TIMEOUT_SECONDS, 1..BuiltinExecService.MAX_TIMEOUT_SECONDS)
                if (timeout !in 1..BuiltinExecService.MAX_TIMEOUT_SECONDS) invalid("timeout_seconds 超出范围")
                else body(timeout, (args["stdin"] as? JsonPrimitive)?.content)
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: IllegalArgumentException) {
        invalid(failure.message)
    } catch (failure: Exception) {
        CommandToolResult(errorCode = "EXEC_FAILED", guidance = "执行后端内部错误（${failure::class.java.simpleName}），请在会话中检查运行环境。")
    }
    return ToolResult(id = "${id}_${UUID.randomUUID()}", content = result.toJson().toString(), status = result.toolStatus)
}

private const val DEFAULT_TIMEOUT_SECONDS = 60

private fun secretCaptureBackgroundFailure(id: String): ToolResult {
    val result = CommandToolResult(errorCode = "SECRET_CAPTURE_BACKGROUND_UNSUPPORTED", guidance = "capture_secret 仅支持前台执行；请移除 background=true。捕获期间忽略让出阈值。")
    return ToolResult("${id}_${UUID.randomUUID()}", result.toJson().toString(), "error")
}
