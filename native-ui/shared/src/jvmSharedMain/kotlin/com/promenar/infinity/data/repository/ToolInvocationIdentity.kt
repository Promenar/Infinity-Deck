package com.promenar.infinity.data.repository

import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.domain.tool.ToolArgumentsValidation
import com.promenar.infinity.domain.tool.ToolArgumentsValidator
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import java.security.MessageDigest
import kotlinx.serialization.json.JsonObject

data class ToolInvocationIdentity(
    val runtimeToolId: String,
    val toolName: String,
    val argumentsDigest: String,
    val definitionDigest: String,
    val requiresApproval: Boolean,
) {
    init {
        require(runtimeToolId.isNotBlank()) { "runtime tool id 不能为空" }
        require(toolName.isNotBlank()) { "工具名称不能为空" }
        require(argumentsDigest.isNotBlank()) { "工具参数摘要不能为空" }
        require(definitionDigest.isNotBlank()) { "工具定义摘要不能为空" }
    }
}

enum class ToolInvocationIdentityErrorCode {
    TOOL_NAME_MISMATCH,
    MALFORMED_ARGUMENTS,
    ROOT_ARGUMENTS_NOT_OBJECT,
    INVALID_DEFINITION,
    SCHEMA_MISMATCH,
}

sealed interface ToolDefinitionDigestResolution {
    data class Valid(
        val digest: String,
        val canonicalSchema: String,
    ) : ToolDefinitionDigestResolution

    data class Invalid(val message: String) : ToolDefinitionDigestResolution
}

sealed interface ToolInvocationIdentityResolution {
    data class Valid(
        val identity: ToolInvocationIdentity,
        val arguments: JsonObject,
    ) : ToolInvocationIdentityResolution

    data class Invalid(
        val code: ToolInvocationIdentityErrorCode,
        val message: String,
    ) : ToolInvocationIdentityResolution
}

object ToolInvocationIdentityFactory {
    private const val DEFINITION_VERSION = "infinity:tool-definition:v2"
    private const val LEGACY_DEFINITION_PREFIX = "infinity:legacy-tool-definition:v1:"

    fun definitionDigest(tool: ProtocolTool): ToolDefinitionDigestResolution {
        val runtimeToolId = tool.runtimeToolId.trim()
        val wireName = tool.function.name.trim()
        val sourceId = tool.sourceId.trim()
        if (runtimeToolId.isEmpty() || wireName.isEmpty() || sourceId.isEmpty()) {
            return ToolDefinitionDigestResolution.Invalid("工具定义身份字段不完整")
        }
        val schema = ToolSchemaValidator().validateDefinition(tool.function.parameters)
        if (schema !is ToolSchemaValidation.Valid) {
            return ToolDefinitionDigestResolution.Invalid("工具 schema 无效或包含不支持的关键字")
        }
        if (tool.baseDefinitionDigest?.let { !Regex("[0-9a-f]{64}").matches(it) } == true) {
            return ToolDefinitionDigestResolution.Invalid("底层工具定义指纹无效")
        }
        val raw = (listOf(
            DEFINITION_VERSION,
            runtimeToolId,
            wireName,
            tool.function.description,
            schema.canonicalSchema,
            tool.risk.name,
            sourceId,
            tool.mcpServerId.orEmpty(),
        ) + listOfNotNull(tool.baseDefinitionDigest?.let { "session-source:$it" })).joinToString("\u0000")
        return ToolDefinitionDigestResolution.Valid(
            digest = sha256Hex(raw),
            canonicalSchema = schema.canonicalSchema,
        )
    }

    fun fromPreparedToolCall(
        call: ToolCall,
        tool: ProtocolTool,
        requiresApproval: Boolean,
    ): ToolInvocationIdentityResolution {
        val toolName = call.name.trim()
        if (toolName.isEmpty() || toolName != tool.function.name.trim()) {
            return ToolInvocationIdentityResolution.Invalid(
                ToolInvocationIdentityErrorCode.TOOL_NAME_MISMATCH,
                "工具调用名称与已准备定义不一致",
            )
        }
        val arguments = when (val validated = ToolArgumentsValidator().validate(call.arguments)) {
            is ToolArgumentsValidation.Valid -> validated
            is ToolArgumentsValidation.Invalid -> return ToolInvocationIdentityResolution.Invalid(
                code = when (validated.error.code) {
                    com.promenar.infinity.domain.tool.ToolArgumentsErrorCode.MALFORMED_JSON ->
                        ToolInvocationIdentityErrorCode.MALFORMED_ARGUMENTS
                    com.promenar.infinity.domain.tool.ToolArgumentsErrorCode.ROOT_NOT_OBJECT ->
                        ToolInvocationIdentityErrorCode.ROOT_ARGUMENTS_NOT_OBJECT
                },
                message = validated.error.message,
            )
        }
        val digest = definitionDigest(tool)
        if (digest !is ToolDefinitionDigestResolution.Valid) {
            return ToolInvocationIdentityResolution.Invalid(
                ToolInvocationIdentityErrorCode.INVALID_DEFINITION,
                (digest as ToolDefinitionDigestResolution.Invalid).message,
            )
        }
        val schema = ToolSchemaValidator().validate(digest.canonicalSchema, if (tool.sourceId == "builtin" && com.promenar.infinity.domain.tool.ExecToolArguments.supports(toolName)) com.promenar.infinity.domain.tool.ExecToolArguments.normalize(arguments.arguments).arguments else arguments.arguments)
        if (schema is ToolSchemaValidation.Invalid) {
            // 保留账本的 schema 门禁，并为内置工具返回其自身可自纠的参数诊断。
            val detail = if (tool.sourceId == "builtin") builtinToolArgumentError(toolName, arguments.arguments) else null
            return ToolInvocationIdentityResolution.Invalid(
                ToolInvocationIdentityErrorCode.SCHEMA_MISMATCH,
                detail?.message ?: "工具参数不符合 schema：${schema.error.message}（${schema.error.code.name} @ ${schema.error.path}）",
            )
        }
        return ToolInvocationIdentityResolution.Valid(
            identity = ToolInvocationIdentity(
                runtimeToolId = tool.runtimeToolId.trim(),
                toolName = toolName,
                argumentsDigest = arguments.sha256,
                definitionDigest = digest.digest,
                requiresApproval = requiresApproval,
            ),
            arguments = arguments.arguments,
        )
    }

    fun fromLegacyToolCall(
        call: ToolCall,
        requiresApproval: Boolean,
    ): ToolInvocationIdentityResolution {
        val toolName = call.name.trim()
        if (toolName.isEmpty()) return ToolInvocationIdentityResolution.Invalid(
            ToolInvocationIdentityErrorCode.TOOL_NAME_MISMATCH,
            "工具名称不能为空",
        )
        val validated = ToolArgumentsValidator().validate(call.arguments)
        if (validated is ToolArgumentsValidation.Invalid) {
            return ToolInvocationIdentityResolution.Invalid(
                code = when (validated.error.code) {
                    com.promenar.infinity.domain.tool.ToolArgumentsErrorCode.MALFORMED_JSON ->
                        ToolInvocationIdentityErrorCode.MALFORMED_ARGUMENTS
                    com.promenar.infinity.domain.tool.ToolArgumentsErrorCode.ROOT_NOT_OBJECT ->
                        ToolInvocationIdentityErrorCode.ROOT_ARGUMENTS_NOT_OBJECT
                },
                message = validated.error.message,
            )
        }
        validated as ToolArgumentsValidation.Valid
        return ToolInvocationIdentityResolution.Valid(
            identity = ToolInvocationIdentity(
                runtimeToolId = toolName,
                toolName = toolName,
                argumentsDigest = validated.sha256,
                definitionDigest = sha256Hex("$LEGACY_DEFINITION_PREFIX$toolName"),
                requiresApproval = requiresApproval,
            ),
            arguments = validated.arguments,
        )
    }

    fun isLegacy(identity: ToolInvocationIdentity): Boolean =
        identity.definitionDigest == sha256Hex("$LEGACY_DEFINITION_PREFIX${identity.toolName}")
}

internal fun sha256Hex(raw: String): String = MessageDigest.getInstance("SHA-256")
    .digest(raw.toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }

internal expect fun builtinToolArgumentError(toolName: String, arguments: JsonObject): IllegalArgumentException?
