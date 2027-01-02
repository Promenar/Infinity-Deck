package com.promenar.infinity.data.remote.integration

import androidx.test.platform.app.InstrumentationRegistry
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.Assume.assumeTrue

/** 仅用于隔离实验宿主。由实际模型发出工具调用，工作区结果由测试独立读取。 */
class NativeSessionDeviceTest {
    @Test fun dependencies() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("infinityLocalGateway") == "true")
        val h = AgentGatewayHarness("deepseek-v4.1-flash")
        val mode = when (h.app.packageName) {
            "com.promenar.infinity.debug.barelab" -> SessionRunMode.BUILTIN
            "com.promenar.infinity.debug.linuxlab" -> SessionRunMode.LINUX
            else -> return assumeTrue(false)
        }
        val kind = args.getString("sample") ?: "py"
        val task = when (kind) {
            "daily" -> "请将四笔门店流水汇总到可编辑的 daily.xlsx。东店收入180元、退款20元，西店收入150元、退款15元。首行是门店、收入、退款、净额，按东店、西店排列，末行合计。修改金额后各行净额和合计要自动更新。"
            "memo" -> "请用 memo.docx 交付一页可编辑的中文备忘录，标题是库房交接。正文注明周五下午三点盘点。表格列名为物品、件数，两行依次为纸箱12件、胶带5件，件数列只写数字。"
            "sales" -> "请给周报制作可编辑矢量图 sales.svg。画布600×300，白底，三根等宽蓝色竖柱共用基线，高度与数值成正比，依次标注东店30、西店60、南店45。"

            "py" -> """用 Python 把 Markdown 表格转为 HTML。表头为 city、n，数据两行分别为 Oslo、17 和 Lima、29。
                使用成熟第三方库实现表格解析，保存为 table.html。"""
            "js" -> """用 Node.js 解析 CSV，首行为 name,note，第一条为 Alice 和含逗号的 hello, world，
                第二条为 Bob 和含真实换行的 line1 与 line2。请构造包含引号的标准 CSV 文本，
                使用成熟第三方库从 CSV 解析出两条对象记录，写入 rows.json。"""
            "orders" -> "请把这三笔订单整理成可编辑的 orders.xlsx。第一行依次是商品、单价、数量、金额。依次录入咖啡 18 元 3 杯、茶 12 元 5 杯、果汁 16 元 2 杯。最后一行合计，调整单价或数量后金额和总额要自动更新。"
            "trend" -> "给周报做一张 960×540 像素的折线图 trend.png，横轴是 Mon 到 Sun，订单量依次为 12、23、15、36、28、45、39。请在每个点旁标明数值，白底蓝线。"
            "ticket" -> "请把工单编号 DECK-75042 做成可扫码的黑白二维码 ticket.png，扫码后只显示这个编号。图片至少 400×400 像素，四周留白。"
            else -> error("未知实验")
        }
        val natural = kind in setOf("orders", "trend", "ticket", "daily", "memo", "sales")
        val permitted = if (natural) setOf(
            "list_files", "list_directory", "read_file", "write_file", "patch_file", "create_file",
            "create_directory", "file_info", "search_files", "find_files", "glob", "grep",
            "python_exec", "shell_exec", "run_script", "python_sandbox", "read_skill", "list_skills",
            "skill_read", "read_skill_file", "list_directory_tree", "inspect_file",
        ) else setOf("shell_exec")
        val report = JSONObject().put("mode", mode.name).put("sample", kind)
        val receipt = h.app.filesDir.resolve("session-result.json")
        val foreground = androidx.test.core.app.ActivityScenario.launch(com.promenar.infinity.MainActivity::class.java)
        try {
            h.setUp("workspace")
            runBlocking { h.app.sessionRunModes.switchMode(h.sessionId, mode) }
            check(AgentGatewayHarness.waitUntil(15000) { h.session().runMode == mode })
            val question = if (natural) task else """$task
                请自行选择一个当前没有预装的合适软件包，从官方源在当前项目内安装固定版本并实际使用。
                仅用 shell_exec，先探测本机工具和依赖。安装与使用请分开调用，使用时打印依赖版本和结果。
                不执行安装脚本，不全局安装，不更换环境，不访问项目外的文件。完成后简短报告。""".trimIndent()
            val root = java.io.File(runBlocking { h.app.workspaceRepository.ensureSessionRoot(h.sessionId) }.physicalRootPath)
            fun dependencies(): Set<String> {
                val found = mutableSetOf<String>()
                java.nio.file.Files.walk(root.toPath(), 9).use { entries ->
                    entries.filter { it.fileName.toString() in setOf("METADATA", "package.json") &&
                        java.nio.file.Files.isRegularFile(it, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                    }.forEach { file ->
                        val path = root.toPath().relativize(file).toString()
                        val pair = when {
                            (natural || kind == "py") && path.endsWith(".dist-info/METADATA") -> {
                                val lines = file.toFile().useLines { it.take(12).toList() }
                                val name = lines.firstOrNull { it.startsWith("Name: ") }?.substringAfter(": ")
                                val ver = lines.firstOrNull { it.startsWith("Version: ") }?.substringAfter(": ")
                                if (name != null && ver != null) "$name@$ver" else null
                            }
                            (natural || kind == "js") && "node_modules/" in path -> runCatching {
                                val pkg = JSONObject(file.toFile().readText())
                                pkg.getString("name") + "@" + pkg.getString("version")
                            }.getOrNull()
                            else -> null
                        }
                        if (pair != null && pair.matches(Regex("[a-zA-Z0-9@./_-]+@[0-9][a-zA-Z0-9.+_-]*"))) found.add(pair)
                    }
                }
                return found
            }
            val initial = dependencies()
            val approved = mutableSetOf<String>()
            var turn = h.sendAndAwait(question)
            var approvals = 0
            while (turn.pendingApproval) {
                // 先由本机操作人核对本次命令和审批对象。每次审批独立确认。
                val permit = h.app.filesDir.resolve("session-approval")
                val n = ++approvals
                check(n <= 16)
                val pending = h.app.filesDir.resolve("session-pending.json")
                val request = checkNotNull(h.session().approvalRequest)
                val identity = request.calls.single()
                val call = turn.messages.single { it.id == request.assistantMessageId }.toolCalls.orEmpty().single()
                val validated = com.promenar.infinity.domain.tool.ToolArgumentsValidator().validate(call.arguments)
                check(validated is com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid &&
                    validated.sha256 == identity.argumentsDigest && identity.toolCallId == call.id &&
                    identity.toolName == call.name && call.name in permitted)
                check(approved.add(call.id))
                pending.writeText(JSONObject().put("step", n).put("call", call.id).toString())
                check(AgentGatewayHarness.waitUntil(180000) {
                    permit.isFile && permit.readText().trim() == call.id
                })
                check(permit.delete() && pending.delete())
                turn = h.approvePending(request = request)
            }
            report.put("approvals", approvals).put("phase", turn.terminalPhase?.name)
                .put("tools", JSONArray(turn.toolNames)).put("returns", turn.toolMessages.size)
            report.put("roles", JSONArray(turn.messages.map { it.role.name }))
            report.put("lengths", JSONArray(turn.messages.map { it.content.length }))
            if (turn.toolNames.isEmpty()) {
                val known = listOf("模型", "无效", "未配置", "会话", "权限", "联网", "抱歉", "认证", "超时", "错误",
                    "服务", "已停止", "已取消", "失败", "HTTP", "模型不可用", "未知", "测试", "模拟", "助手", "API", "后台", "中断")
                report.put("indicators", JSONArray(known.filter { turn.finalAnswer.contains(it) }))
                report.put("sameModel", h.session().modelId == h.modelId)
            }
            check(turn.terminalPhase == GenerationPhase.COMPLETED)
            if (!natural) check(turn.toolNames.size >= 2 && turn.toolMessages.isNotEmpty() && approvals > 0)
            val added = dependencies() - initial
            report.put("installed", JSONArray(added.sorted()))
            check(approved.all { id -> turn.toolMessages.any { it.toolCallId == id } })
            if (natural) {
                // 只导出指定交付物。内容由宿主之外的独立校验器核对。
                val filename = when (kind) {
                    "orders", "daily" -> "$kind.xlsx"
                    "memo" -> "memo.docx"
                    "sales" -> "sales.svg"
                    else -> "$kind.png"
                }
                val path = root.toPath().resolve(filename)
                check(java.nio.file.Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                val out = h.app.filesDir.resolve("sample-$filename")
                java.nio.file.Files.newInputStream(path, java.nio.file.LinkOption.NOFOLLOW_LINKS).use { input ->
                    out.outputStream().use { input.copyTo(it) }
                }
                report.put("bytes", out.length())
                report.put("sha256", java.security.MessageDigest.getInstance("SHA-256").run {
                    out.inputStream().buffered().use { source ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = source.read(buffer)
                            if (count < 0) break
                            update(buffer, 0, count)
                        }
                    }
                    digest().joinToString("") { "%02x".format(it) }
                })
                check(out.length() > 0)
                return
            }
            val actions = turn.messages.flatMap { it.toolCalls.orEmpty() }
            val evidence = added.filter { packageId ->
                val name = packageId.substringBeforeLast('@')
                val version = packageId.substringAfterLast('@')
                val pinned = if (kind == "py") "$name==$version" else packageId
                val install = actions.indexOfFirst { it.arguments.contains(pinned, ignoreCase = true) && "install" in it.arguments }
                install >= 0 && actions.drop(install + 1).any { call ->
                    val load = if (kind == "py") "import " else "require("
                    (load in call.arguments || "import " in call.arguments) &&
                        turn.toolMessages.any { it.toolCallId == call.id && version in it.content }
                }
            }
            report.put("versionEvidence", JSONArray(evidence))
            val artifact = checkNotNull(h.readWorkspaceFile(if (kind == "py") "/table.html" else "/rows.json"))
            val good = if (kind == "py") {
                val normalized = artifact.replace(Regex("\\s+"), "")
                listOf("<table>", "<th>city</th>", "<th>n</th>", "<td>Oslo</td><td>17</td>",
                    "<td>Lima</td><td>29</td>", "</table>").all { normalized.contains(it) }
            } else {
                val array = JSONArray(artifact)
                array.length() == 2 && array.getJSONObject(0).getString("name") == "Alice" &&
                    array.getJSONObject(0).getString("note") == "hello, world" &&
                    array.getJSONObject(1).getString("name") == "Bob" &&
                    array.getJSONObject(1).getString("note") == "line1\nline2"
            }
            report.put("verified", good)
            check(good && evidence.isNotEmpty())
        } catch (failure: Throwable) {
            report.put("error", failure.javaClass.simpleName).put("harness", failure.stackTrace.firstOrNull { it.className.endsWith("AgentGatewayHarness") }?.lineNumber).put("line", failure.stackTrace.firstOrNull {
                it.className.endsWith("NativeSessionDeviceTest")
            }?.lineNumber)
            throw AssertionError("会话验收未通过，请查脱敏回执")
        } finally {
            runCatching {
                val id = h.sessionId
                instrumentation.runOnMainSync {
                    h.viewModel.deleteSession(retentionMode = SessionFileRetentionMode.DELETE)
                }
                report.put("removed", AgentGatewayHarness.waitUntil(15000) { h.app.chatStore.getSession(id) == null })
            }
            h.tearDown()
            receipt.writeText(report.toString())
            foreground.close()
            check(report.optBoolean("removed"))
        }
    }
}
