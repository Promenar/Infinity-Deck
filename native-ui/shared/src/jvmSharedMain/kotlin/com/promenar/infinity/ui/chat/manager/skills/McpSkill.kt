package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.domain.ports.McpClientPort
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.serialization.json.*
import kotlinx.coroutines.CancellationException

class McpSkill(
    override val id: String = "mcp_tool",
    override val name: String,
    private val remoteToolName: String = name,
    override val description: String,
    override val parametersSchema: String,
    private val mcpClient: McpClientPort,
    private val headerParameters: Set<String> = emptySet(),
    override val mcpServerId: String? = null,
    private val mediaStore: com.promenar.infinity.domain.media.WorkspaceMediaStore? = null,
) : SkillDefinition {
    override val sourceId: String = "mcp"
    override val risk get() = platformMcpToolRisk(mcpClient)

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult {
        return try {
            val result = mcpClient.callTool(remoteToolName, args, headerParameters)
            McpMediaResultProcessor(mediaStore).process(result, context.sessionId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            ToolResult(
                id = "mcp_${System.currentTimeMillis()}",
                content = "MCP Error: ${e.message}",
                status = "error"
            )
        }
    }
}

internal expect fun platformMcpToolRisk(client: McpClientPort): com.promenar.infinity.domain.tool.ToolRisk
