package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.ui.chat.manager.WebSearchProvider
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.WebSearchContextProvider
import com.promenar.infinity.data.security.SecretStore
import io.ktor.client.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import com.promenar.infinity.domain.tool.ToolRisk
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import com.promenar.infinity.ui.chat.manager.registry.stringArgument

class WebSearchSkill(
    private val provider: WebSearchProvider,
) : SkillDefinition {
    constructor(context: LegacyContext, httpClient: HttpClient, secretStore: SecretStore) :
        this(WebSearchContextProvider(context, httpClient, secretStore))

    override val id = "web_search"
    override val name = "web_search"
    override val description = "联网搜索实时信息、新闻或具体主题，返回结果摘要与引用链接。内部知识可能过时或需要最新事实时使用；搜索引擎（DuckDuckGo、Keenable、Tavily 或 SearXNG）、结果数量与域名过滤由用户在设置中配置。"
    override val mcpServerId: String? = null
    override val risk = ToolRisk.SAFE_READ
    
    override val parametersSchema = """
        {
            "type": "object",
            "properties": {
                "query": {
                    "type": "string",
                    "description": "The search query to look up on the web"
                }
            },
            "required": ["query"]
        }
    """.trimIndent()

    override suspend fun execute(
        args: JsonObject,
        context: SkillExecutionContext
    ): ToolResult {
        val query = args.stringArgument("query") ?: return ToolResult(id = "err", content = "Missing query argument", status = "error")
        
        return try {
            val (results, citations) = provider.search(query)
            
            val citationsJson = if (citations.isNotEmpty()) {
                try {
                    Json.encodeToString(citations)
                } catch (_: Exception) {
                    citations.joinToString("\n") { "${it.title}: ${it.url}" }
                }
            } else null

            ToolResult(
                id = "search_${System.currentTimeMillis()}",
                content = results,
                status = if (results.isNotEmpty()) "success" else "error",
                data = citationsJson
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            ToolResult(
                id = "search_${System.currentTimeMillis()}",
                content = "Search failed: ${e.message}",
                status = "error"
            )
        }
    }

}
