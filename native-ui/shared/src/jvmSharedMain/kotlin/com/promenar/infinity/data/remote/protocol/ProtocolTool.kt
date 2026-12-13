package com.promenar.infinity.data.remote.protocol

import com.promenar.infinity.domain.tool.ToolRisk
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class ProtocolTool(
    val type: String = "function",
    val function: ProtocolToolFunction,
    @Transient val risk: ToolRisk = ToolRisk.UNKNOWN,
    @Transient val runtimeToolId: String = "",
    @Transient val sourceId: String = "builtin",
    @Transient val mcpServerId: String? = null,
    /** 会话说明转换前的底层定义指纹，不发送给模型。 */
    @Transient val baseDefinitionDigest: String? = null,
)

@Serializable
data class ProtocolToolFunction(
    val name: String,
    val description: String,
    val parameters: String
)
