package com.promenar.infinity.data.remote.mcp

data class McpTool(
    val name: String,
    val description: String,
    val inputSchema: String,
    val advertisedInputSchema: String = inputSchema,
    val headerParameters: Set<String> = emptySet(),
)
