package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.model.Citation
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.legacyPreferences
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WebSearchContextProvider(
    private val prefs: KeyValueStore,
    private val httpClient: HttpClient,
    private val secretStore: SecretStore,
) : WebSearchProvider {
    constructor(context: LegacyContext, httpClient: HttpClient, secretStore: SecretStore) :
        this(legacyPreferences(context).open("infinity_search"), httpClient, secretStore)

    override suspend fun search(query: String): Pair<String, List<Citation>> = withContext(Dispatchers.IO) {
        platformWebSearchProvider(prefs, httpClient, secretStore).search(query)
    }
}

internal expect fun platformWebSearchProvider(prefs: KeyValueStore, httpClient: HttpClient, secretStore: SecretStore): WebSearchProvider
