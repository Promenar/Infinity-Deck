package com.promenar.infinity.data.remote

import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.remote.middleware.LlmMiddleware
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.ProviderEndpointOperation
import com.promenar.infinity.data.remote.protocol.ProviderEndpointResolver
import com.promenar.infinity.data.remote.protocol.ProviderEndpointTarget
import com.promenar.infinity.data.remote.protocol.UnsupportedProviderProtocolException
import com.promenar.infinity.data.remote.protocol.VERTEX_DEFAULT_LOCATION
import com.promenar.infinity.data.remote.provider.VertexCredentialParser
import com.promenar.infinity.data.remote.provider.VertexCredentialException
import com.promenar.infinity.data.model.ModelInfo
import java.net.URI

class DefaultProviderRequestRouter(
    private val modelResolver: (String) -> ModelInfo?,
    private val providerResolver: (String) -> ProviderListItem?,
    private val configResolver: (String) -> ProviderConfig?,
    private val unsupportedPersistedProtocolResolver: (String) -> Boolean = { false },
    private val localInferenceAvailable: () -> Boolean = { AppBuildInfo.localInferenceAvailable },
    private val sessionIdentifier: suspend (String) -> String? = { null },
    private val clientFactory: (UnifiedProviderConfig) -> UnifiedLlmClient = { config ->
        UnifiedLlmClient(providerConfigResolver = { config }, sessionIdentifier = sessionIdentifier)
    },
) : ProviderRequestRouter {

    constructor(
        providerManager: ProviderManager,
        middlewares: List<LlmMiddleware> = emptyList(),
        sessionIdentifier: suspend (String) -> String? = { null },
        sessionHeaderPreferences: com.promenar.infinity.data.local.SessionHeaderPreferences? = null,
        localRuntimeSlot: (() -> SlotState?)? = null,
        localRuntimeEnabled: () -> Boolean = { false },
    ) : this(
        modelResolver = { id ->
            val persisted = providerManager.providerModels.value.firstOrNull { it.id == id }
            val runtimeEnabled = localRuntimeEnabled()
            val slot = localRuntimeSlot?.invoke()
            val runtimeLocal = ProviderLocalRuntime.modelById(id, slot, runtimeEnabled)
            if (runtimeLocal != null) {
                runtimeLocal.copy(reasoningConfig = runtimeLocal.reasoningConfig ?: persisted?.reasoningConfig)
            } else {
                val activeLocal = ProviderLocalRuntime.model(slot, runtimeEnabled)
                persisted?.let { model ->
                    val metadata = sessionHeaderPreferences?.let { model.copy(sessionHeaderMode = it.model(id)) } ?: model
                    val localProfile = activeLocal?.takeIf { it.remoteModelId == model.remoteModelId }?.localReasoning
                    if (localProfile != null && providerManager.providers.value.any {
                            it.id == model.providerId && it.protocolType == ProtocolType.Local
                        }) {
                        metadata.copy(localReasoning = localProfile)
                    } else metadata
                }
            }
        },
        providerResolver = { id ->
            if (ProviderLocalRuntime.matchesProvider(id)) {
                ProviderLocalRuntime.provider(localRuntimeSlot?.invoke(), localRuntimeEnabled())
            } else {
                providerManager.providers.value.firstOrNull { it.id == id }
            }
        },
        configResolver = { id ->
            if (ProviderLocalRuntime.matchesProvider(id)) {
                ProviderLocalRuntime.config(localRuntimeSlot?.invoke(), localRuntimeEnabled())
            } else {
                providerManager.getProviderConfig(id)?.let { config ->
                    sessionHeaderPreferences?.provider(id)?.let { headers ->
                        config.copy(sessionHeadersEnabled = headers.enabled, sessionHeaderName = headers.name)
                    } ?: config
                }
            }
        },
        unsupportedPersistedProtocolResolver = providerManager::isPersistedProtocolUnsupported,
        sessionIdentifier = sessionIdentifier,
        clientFactory = { config -> UnifiedLlmClient({ config }, middlewares, sessionIdentifier = sessionIdentifier) },
    )

    override fun resolve(modelId: String): ProviderResolution =
        resolve(modelId, allowDisabledModel = false)

    override fun resolve(modelId: String, allowDisabledModel: Boolean): ProviderResolution {
        val model = modelResolver(modelId)
            ?: return failure(ProviderResolutionError.MODEL_NOT_FOUND, modelId)
        val providerId = model.providerId
            ?: return failure(ProviderResolutionError.PROVIDER_ID_MISSING, modelId)
        if (!model.enabled && !allowDisabledModel) {
            return failure(ProviderResolutionError.MODEL_DISABLED, modelId, providerId)
        }
        if (unsupportedPersistedProtocolResolver(providerId)) {
            return failure(ProviderResolutionError.PROTOCOL_UNSUPPORTED, modelId, providerId)
        }
        val expectedId = stableModelId(providerId, model.remoteModelId)
        if (model.id != expectedId || modelId != expectedId) {
            return failure(ProviderResolutionError.MODEL_PROVIDER_MISMATCH, modelId, providerId)
        }
        val provider = providerResolver(providerId)
            ?: return failure(ProviderResolutionError.PROVIDER_NOT_FOUND, modelId, providerId)
        if (!provider.enabled) {
            return failure(ProviderResolutionError.PROVIDER_DISABLED, modelId, providerId)
        }
        val raw = configResolver(providerId)
            ?: return failure(ProviderResolutionError.PROVIDER_NOT_FOUND, modelId, providerId)
        if (raw.protocolType::class != provider.protocolType::class) {
            return failure(ProviderResolutionError.PROTOCOL_MISMATCH, modelId, providerId)
        }
        if (raw.protocolType == ProtocolType.Cohere_Chat || raw.protocolType == ProtocolType.Yi_ZeroOne) {
            return failure(ProviderResolutionError.PROTOCOL_UNSUPPORTED, modelId, providerId)
        }
        if (raw.protocolType is ProtocolType.Local && !localInferenceAvailable()) {
            return failure(ProviderResolutionError.LOCAL_INFERENCE_UNAVAILABLE, modelId, providerId)
        }
        if (raw.protocolType !is ProtocolType.Local && !isHttpEndpoint(raw.baseUrl)) {
            return failure(ProviderResolutionError.BASE_URL_INVALID, modelId, providerId)
        }
        val credentialMissing = when (raw.protocolType) {
            is ProtocolType.Local -> false
            is ProtocolType.Google_VertexAI -> raw.vertexServiceAccountJson.isBlank()
            else -> raw.apiKey.isBlank()
        }
        if (credentialMissing) {
            return failure(ProviderResolutionError.API_KEY_MISSING, modelId, providerId)
        }
        val vertexProjectId = if (raw.protocolType is ProtocolType.Google_VertexAI) {
            try {
                VertexCredentialParser.parse(raw.vertexServiceAccountJson).projectId
            } catch (_: VertexCredentialException) {
                return failure(
                    ProviderResolutionError.VERTEX_CREDENTIAL_INVALID,
                    modelId,
                    providerId,
                )
            }
        } else {
            ""
        }
        try {
            when (raw.protocolType) {
                ProtocolType.Local -> Unit
                ProtocolType.Google_VertexAI -> ProviderEndpointResolver.resolve(
                    protocol = raw.protocolType,
                    configuredBaseUrl = raw.baseUrl,
                    target = ProviderEndpointTarget.VertexInference(
                        projectId = vertexProjectId,
                        location = VERTEX_DEFAULT_LOCATION,
                        model = model.remoteModelId,
                        streaming = false,
                    ),
                )
                else -> ProviderEndpointResolver.resolve(
                    protocol = raw.protocolType,
                    configuredBaseUrl = raw.baseUrl,
                    operation = ProviderEndpointOperation.INFERENCE,
                )
            }
        } catch (_: UnsupportedProviderProtocolException) {
            return failure(ProviderResolutionError.PROTOCOL_UNSUPPORTED, modelId, providerId)
        } catch (_: IllegalArgumentException) {
            return failure(ProviderResolutionError.BASE_URL_INVALID, modelId, providerId)
        }
        val config = UnifiedProviderConfig(
            protocolType = raw.protocolType,
            baseUrl = raw.baseUrl,
            apiKey = raw.apiKey,
            defaultModel = model.remoteModelId,
            serviceAccountJson = raw.vertexServiceAccountJson,
            projectId = vertexProjectId,
            location = VERTEX_DEFAULT_LOCATION,
            useBuiltInProxy = raw.useBuiltInProxy,
            providerId = providerId,
            modelReasoningConfig = model.reasoningConfig,
            providerReasoning = model.providerMetadata?.reasoningMetadata,
            localReasoning = model.localReasoning,
            sessionHeaderName = com.promenar.infinity.data.model.SessionHeaderPolicy.resolveName(
                raw.sessionHeadersEnabled, raw.sessionHeaderName, model.sessionHeaderMode,
            ),
        )
        return ProviderResolution.Success(
            ResolvedProviderModel(
                modelId = model.id,
                remoteModelId = model.remoteModelId,
                providerId = providerId,
                providerName = provider.name,
                config = config,
            )
        )
    }

    override fun createClient(resolved: ResolvedProviderModel): UnifiedLlmClient =
        clientFactory(resolved.config).withDiagnosticRoute(resolved.providerId, resolved.modelId)

    override suspend fun sessionHeaders(resolved: ResolvedProviderModel, sessionId: String?): SessionRequestHeaders? =
        resolveSessionRequestHeaders(resolved.config.sessionHeaderName, sessionId, sessionIdentifier)

    private fun failure(
        reason: ProviderResolutionError,
        modelId: String,
        providerId: String? = null,
    ) = ProviderResolution.Failure(reason, modelId, providerId)

    private fun isHttpEndpoint(value: String): Boolean = runCatching {
        val uri = URI(value)
        if (uri.host.isNullOrBlank()) return@runCatching false
        uri.rawUserInfo == null && uri.port in -1..65535 && uri.port != 0 &&
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true))
    }.getOrDefault(false)

}

internal expect object ProviderLocalRuntime {
    fun matchesProvider(id: String): Boolean
    fun model(slot: SlotState?, enabled: Boolean): ModelInfo?
    fun modelById(id: String, slot: SlotState?, enabled: Boolean): ModelInfo?
    fun provider(slot: SlotState?, enabled: Boolean): ProviderListItem?
    fun config(slot: SlotState?, enabled: Boolean): ProviderConfig?
}
