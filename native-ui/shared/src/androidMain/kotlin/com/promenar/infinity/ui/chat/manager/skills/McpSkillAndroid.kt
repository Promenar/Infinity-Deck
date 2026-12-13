package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.domain.ports.McpClientPort
import com.promenar.infinity.domain.tool.ToolRisk

internal actual fun platformMcpToolRisk(client: McpClientPort): ToolRisk = (client as? com.promenar.infinity.data.remote.mcp.McpClient)?.defaultToolRisk ?: ToolRisk.EXTERNAL_WRITE
