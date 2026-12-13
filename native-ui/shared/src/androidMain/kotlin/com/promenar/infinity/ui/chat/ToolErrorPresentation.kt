package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.exec.LinuxCommandDiagnosis
import com.promenar.infinity.data.exec.LinuxGitAuthGuidance
import com.promenar.infinity.data.exec.LinuxMissingCommandGuidance
import com.promenar.infinity.data.remote.parseApiErrorBody
import com.promenar.infinity.ui.chat.manager.ToolFailureSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** 工具失败在步骤详情中的展示：错误码类标签、可读说明与命令输出等细节。 */
internal data class ToolErrorPresentation(
    val tags: List<String>,
    val message: String,
    val details: String?,
    val agentGuidance: String? = null,
    val missingCommand: String? = null,
    val suggestedPackage: String? = null,
)

private val MESSAGE_KEYS = listOf("guidance", "errmsg", "err", "message", "error")
private val DETAIL_KEYS = listOf("stderr", "stdout")
private val HTTP_STATUS = Regex("""(?:HTTP\s*|\()([1-5]\d{2})\b""")
private val AGENT_INSTRUCTION = Regex(
    "不要改用其[它他]运行环境|Do not switch execution environments|不要重试这条命令|不要自动重试|请让用户在|可增大 timeout_seconds",
    RegexOption.IGNORE_CASE,
)
private val TIMEOUT_SUMMARY = Regex("""命令在 \d+ 秒内未结束，已结束整个进程组""")
private val SUMMARY_END = Regex("""[。！？!?；;\r\n]|\.(?=\s|$)""")
/** [com.promenar.infinity.data.remote.httpErrorSummary] 生成的 `(HTTP 503 · code):` 段。 */
private val HTTP_SUMMARY = Regex("""\(HTTP ([1-5]\d{2})(?: · ([^)]+))?\):?""")

/**
 * 从工具消息还原展示结构。工具消息以 [ToolFailureSummary.PREFIX] 开头供模型阅读，界面由标题表达失败，去掉该前缀；
 * 结构化结果取错误码、退出码与超时作标签；纯文本中嵌入的服务端错误体（含被截断的 JSON）提取状态码、错误码与说明。
 */
internal fun toolErrorPresentation(content: String): ToolErrorPresentation {
    val text = content.removePrefix(ToolFailureSummary.PREFIX).trim()
    (runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject)?.let { structured ->
        val exitCode = structured["exit_code"] as? JsonPrimitive
        val tags = buildList {
            structured.string("error_code")?.let(::add)
            exitCode?.longOrNull?.let { add("exit $it") }
            if ((structured["timed_out"] as? JsonPrimitive)?.booleanOrNull == true) add("timed_out")
        }
        val details = DETAIL_KEYS.mapNotNull(structured::string).joinToString("\n").ifEmpty { null }
        structured.commandDiagnosis(exitCode?.intOrNull, details.orEmpty())?.let { diagnosis ->
            return ToolErrorPresentation(
                tags = tags,
                message = diagnosis.userMessage.orEmpty(),
                details = details,
                agentGuidance = diagnosis.agentGuidance,
                missingCommand = diagnosis.missingCommand,
                suggestedPackage = diagnosis.suggestedPackage,
            )
        }
        val message = MESSAGE_KEYS.firstNotNullOfOrNull(structured::string)
        if (tags.isNotEmpty() || message != null || details != null) return ToolErrorPresentation(tags, message.orEmpty(), details)
    }
    HTTP_SUMMARY.find(text)?.let { match ->
        val tags = listOfNotNull("HTTP ${match.groupValues[1]}", match.groupValues[2].takeIf(String::isNotBlank))
        val rest = text.substring(match.range.last + 1).trim()
        return ToolErrorPresentation(tags, rest.ifEmpty { text.substring(0, match.range.first).trim() }, null)
    }
    val brace = text.indexOf('{')
    if (brace >= 0) {
        val api = parseApiErrorBody(text.substring(brace))
        if (api?.message != null) {
            val status = HTTP_STATUS.find(text.substring(0, brace))?.groupValues?.get(1)
            return ToolErrorPresentation(listOfNotNull(status?.let { "HTTP $it" }, api.code), api.message, null)
        }
    }
    return ToolErrorPresentation(emptyList(), text, null)
}

/** 优先使用明确写入的用户原因。旧记录从命令输出或模型提示中的原始原因恢复摘要。 */
private fun JsonObject.commandDiagnosis(exitCode: Int?, output: String): LinuxCommandDiagnosis? {
    val guidance = string("guidance")
    string("user_message")?.let { message ->
        return LinuxCommandDiagnosis(
            userMessage = message,
            agentGuidance = guidance?.takeUnless { it == message },
            missingCommand = string("missing_command"),
            suggestedPackage = string("suggested_package"),
        )
    }
    if (exitCode == 127) {
        LinuxMissingCommandGuidance.diagnose(exitCode, output)?.takeIf { it.missingCommand != null }?.let {
            return it.copy(agentGuidance = guidance)
        }
    }
    val instruction = guidance?.let(AGENT_INSTRUCTION::find) ?: return null
    val message = when (string("error_code")) {
        "EXEC_STOPPED" -> "命令已被停止，已结束整个进程组。"
        "EXEC_TIMEOUT" -> TIMEOUT_SUMMARY.find(guidance)?.let { "${it.value}。" } ?: "命令执行超时。"
        else -> LinuxGitAuthGuidance.diagnose(exitCode, output)?.userMessage
            ?: guidance.substring(0, instruction.range.first).trim().let { summary ->
                val end = SUMMARY_END.find(summary)?.range?.last?.plus(1) ?: summary.length
                summary.take(end).trimEnd('；', ';', '，', ',', '\r', '\n').ifBlank { "命令执行失败。" }
            }
    }
    return LinuxCommandDiagnosis(userMessage = message, agentGuidance = guidance)
}

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)
