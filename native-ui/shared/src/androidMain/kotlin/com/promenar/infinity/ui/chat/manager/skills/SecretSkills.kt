package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.domain.secret.*
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.serialization.json.*

/** 持久化与暂停由生成运行时独占，普通执行入口不能创建输入请求。 */
class RequestSecretSkill : SkillDefinition {
    override val id = SecretIoLimits.REQUEST_TOOL_NAME
    override val name = id
    override val mcpServerId: String? = null
    override val risk = ToolRisk.SAFE_READ
    override val description = "需要用户提供密码、令牌、API Key 或私钥口令时，使用保密输入卡，值不会交回模型。" +
        "purpose 说明用途；destination 指定已配置的凭据或本会话任务。session_env 允许命令读取，只做逻辑隔离，优先选凭据去向。" +
        "wait 默认 true，阻塞请求须单独调用，同批其它工具不执行。若有独立工作可推进，设 wait=false，后续步骤会收到保存、取消或过期状态。"
    override val parametersSchema = """{"type":"object","additionalProperties":false,"required":["purpose","destination"],"properties":{
        "purpose":{"type":"string","description":"用途，1至200个字符"},
        "wait":{"type":"boolean","default":true,"description":"是否等待保密输入处理后再继续"},
        "kind":{"type":"string","enum":["password","token","api_key","passphrase","other"]},
        "destination":{"type":"object","additionalProperties":false,"required":["type"],"properties":{
            "type":{"type":"string","enum":["git_credential","ssh_host","provider_api_key","job_input","session_env"]},
            "host":{"type":"string","description":"git_credential：主机名，如 github.com"},"username":{"type":"string"},
            "hostId":{"type":"string","description":"ssh_host：SSH 主机别名"},
            "field":{"type":"string","enum":["password","key_passphrase"]},
            "providerId":{"type":"string","description":"provider_api_key：模型服务商名称"},
            "jobId":{"type":"string","description":"job_input：后台任务的 job_id"},
            "name":{"type":"string","description":"session_env：环境变量名，大写字母开头，只含大写字母、数字与下划线"}
        }}
    }}""".trimIndent()
    override suspend fun execute(args: JsonObject, context: SkillExecutionContext) =
        ToolResult(id, SecretRequestProtocol.failure("SECRET_INPUT_UNAVAILABLE"), "error")
}

class ShowSecretSkill(private val vault: SessionSecretVault) : SkillDefinition {
    override val id = SecretIoLimits.SHOW_TOOL_NAME
    override val name = id
    override val mcpServerId: String? = null
    override val risk = ToolRisk.SAFE_READ
    override val description = "把本会话保密库槽位交给用户查看、复制、另存或销毁。只返回状态，值不进入工具结果；不挂起会话。"
    override val parametersSchema = """{"type":"object","additionalProperties":false,"required":["name","purpose"],"properties":{"name":{"type":"string"},"purpose":{"type":"string","description":"用途，1至200个字符"}}}"""
    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult {
        if (ToolSchemaValidator().validate(parametersSchema, args) is ToolSchemaValidation.Invalid) return failed("SECRET_INVALID_ARGUMENTS")
        val name = args.getValue("name").jsonPrimitive.content
        val purpose = args.getValue("purpose").jsonPrimitive.content
        if (!SecretIoLimits.SLOT_NAME.matches(name) || !SecretRequestProtocol.validPurpose(purpose)) return failed("SECRET_INVALID_ARGUMENTS")
        val assistant = context.assistantMessageId ?: return failed("SECRET_OUTPUT_UNAVAILABLE")
        val call = context.toolCallId ?: return failed("SECRET_OUTPUT_UNAVAILABLE")
        return try {
            vault.show(context.sessionId, assistant, call, name, purpose)
            ToolResult(id, buildJsonObject { put("status", "shown"); put("name", name) }.toString(), "success")
        } catch (_: IllegalArgumentException) { failed("SECRET_SLOT_NOT_FOUND")
        } catch (_: IllegalStateException) { failed("SECRET_SLOT_NOT_FOUND") }
    }
    private fun failed(code: String) = ToolResult(id, SecretRequestProtocol.failure(code), "error")
}
