package com.promenar.infinity.navigation

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.remote.protocol.ProtocolType

/** Android 兼容重载：从 [InfinityApplication] 装配 [ProviderManager] 与主提供商更新入口。 */
internal suspend fun saveProviderConfiguration(
    app: InfinityApplication,
    providerId: String?,
    protocolType: ProtocolType,
    baseUrl: String,
    credential: CredentialUpdate,
    model: String,
    name: String?,
    useBuiltInProxy: Boolean? = null,
): String = saveProviderConfiguration(
    providerManager = ProviderManager.getInstance(),
    updateMainProvider = { resolvedProtocol, resolvedBaseUrl, resolvedCredential, resolvedModel, resolvedName, resolvedUseProxy ->
        app.updateProvider(resolvedProtocol, resolvedBaseUrl, resolvedCredential, resolvedModel, resolvedName, resolvedUseProxy)
    },
    providerId = providerId,
    protocolType = protocolType,
    baseUrl = baseUrl,
    credential = credential,
    model = model,
    name = name,
    useBuiltInProxy = useBuiltInProxy,
)
