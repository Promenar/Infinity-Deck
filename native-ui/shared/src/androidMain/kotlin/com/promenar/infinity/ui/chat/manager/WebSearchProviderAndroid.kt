package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.data.remote.search.DuckDuckGoProvider
import com.promenar.infinity.data.remote.search.KeenableProvider
import com.promenar.infinity.data.remote.search.SearXNGProvider
import com.promenar.infinity.data.remote.search.TavilyProvider
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

    internal actual fun platformWebSearchProvider(prefs: KeyValueStore, httpClient: HttpClient, secretStore: SecretStore): WebSearchProvider {
        val engine = prefs.getString("search_engine", "duckduckgo") ?: "duckduckgo"
        val maxResults = prefs.getInt("result_count", 5)
        val includeDomains = parseDomainList(prefs, "include_domains")
        val excludeDomains = parseDomainList(prefs, "exclude_domains")

        return when (engine) {
            "searxng" -> {
                val url = prefs.getString("searxng_url", "https://searx.be") ?: "https://searx.be"
                SearXNGProvider(httpClient, url, maxResults, includeDomains, excludeDomains)
            }
            "tavily" -> {
                val key = readSecret(secretStore, SecretCatalog.tavilyApiKey)
                val depth = prefs.getString("search_depth", "advanced") ?: "advanced"
                TavilyProvider(httpClient, key, depth, maxResults, includeDomains, excludeDomains)
            }
            "keenable" -> KeenableProvider(
                httpClient, readSecret(secretStore, SecretCatalog.keenableApiKey), maxResults, includeDomains, excludeDomains,
            )
            else -> DuckDuckGoProvider(httpClient, maxResults, includeDomains, excludeDomains)
        }
    }

    private fun readSecret(secretStore: SecretStore, id: SecretId): String = try {
        val bytes = secretStore.get(id)
        if (bytes == null) "" else try {
            bytes.toString(Charsets.UTF_8)
        } finally {
            bytes.fill(0)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        throw IllegalStateException("无法安全读取搜索凭据。")
    }

    private fun parseDomainList(prefs: KeyValueStore, key: String): List<String> {
        val json = prefs.getString(key, "[]") ?: "[]"
        return try { Json.decodeFromString(json) } catch (_: Exception) { emptyList() }
    }
