package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.model.Citation
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.KeyValueStore
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import org.jsoup.Jsoup

internal actual fun platformWebSearchProvider(
    prefs: KeyValueStore, httpClient: HttpClient, secretStore: SecretStore,
): WebSearchProvider = object : WebSearchProvider {
    override suspend fun search(query: String): Pair<String, List<Citation>> {
        val count = prefs.getInt("result_count", 5).coerceIn(1, 20)
        val excluded = prefs.getString("exclude_domains").orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)
        val included = prefs.getString("include_domains").orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)
        val response = httpClient.get("https://html.duckduckgo.com/html/") {
            parameter("q", (listOf(query) + included.map { "site:$it" }).joinToString(" "))
            header("User-Agent", "Mozilla/5.0")
        }
        val hits = Jsoup.parse(response.bodyAsText()).select(".result").asSequence().mapNotNull { result ->
            val link = result.selectFirst(".result__a") ?: return@mapNotNull null
            val url = link.attr("href")
            if (url.isBlank() || excluded.any { url.contains(it, ignoreCase = true) }) return@mapNotNull null
            Citation(title = link.text(), url = url, source = "DuckDuckGo", snippet = result.select(".result__snippet").text())
        }.take(count).toList()
        return hits.mapIndexed { index, hit -> "[${index + 1}] ${hit.title}\n${hit.url}\n${hit.snippet}" }
            .joinToString("\n\n") to hits
    }
}
