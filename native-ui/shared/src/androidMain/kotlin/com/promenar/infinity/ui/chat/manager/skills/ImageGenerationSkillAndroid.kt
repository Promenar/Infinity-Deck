package com.promenar.infinity.ui.chat.manager.skills

import android.content.Context
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.GeminiImageClient
import com.promenar.infinity.data.rag.ImageGenClient
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ModelRequestRouteException
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.requireModelRoute
import com.promenar.infinity.data.remote.requireOpenAiModelRoute
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.model.ImageGenerationResultData
import com.promenar.infinity.data.model.ImageGenerationActual
import com.promenar.infinity.data.model.ImageGenerationUsage
import com.promenar.infinity.data.generation.ImageGenerationInputReader
import com.promenar.infinity.data.generation.imageGenerationOutputMime
import com.promenar.infinity.data.generation.ImageGenerationRequest
import com.promenar.infinity.data.generation.parseImageGenerationRequest
import com.promenar.infinity.domain.tool.ToolRisk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import com.promenar.infinity.domain.media.*
import com.promenar.infinity.data.media.download.WorkspaceMediaDownloader
import java.util.UUID
import kotlinx.serialization.json.JsonObject

fun ImageGenerationSkill(
    @Suppress("UNUSED_PARAMETER") appContext: Context,
    providerManager: ProviderManager,
    mediaStore: WorkspaceMediaStore? = null,
    mediaDownloader: WorkspaceMediaDownloader? = null,
    providerRequestRouter: ProviderRequestRouter = DefaultProviderRequestRouter(providerManager),
    mediaResolver: WorkspaceMediaResolver? = mediaStore as? WorkspaceMediaResolver,
    jobs: com.promenar.infinity.data.jobs.BackgroundJobManager? = null,
    productionPanelNudge: ProductionPanelNudgeTracker? = null,
    geminiImageClientFactory: (route: ResolvedProviderModel) -> GeminiImageClient =
        { route -> GeminiImageClient(route) },
    imageGenClientFactory: (baseUrl: String, apiKey: String, modelId: String) -> ImageGenClient =
        { baseUrl, apiKey, modelId -> ImageGenClient(baseUrl = baseUrl, apiKey = apiKey, model = modelId) },
): ImageGenerationSkill = ImageGenerationSkill(
    providerManager, mediaStore, mediaDownloader, providerRequestRouter, mediaResolver, jobs,
    productionPanelNudge, geminiImageClientFactory,
    openAi = { route, request, inputs -> androidOpenAiImage(route, request, inputs, imageGenClientFactory) },
)

private suspend fun androidOpenAiImage(
    resolved: ResolvedProviderModel,
    request: ImageGenerationRequest,
    inputs: com.promenar.infinity.data.generation.ImageGenerationInputs?,
    imageGenClientFactory: (String, String, String) -> ImageGenClient,
): com.promenar.infinity.data.rag.ImageGenResult {
    val openAiRoute = resolved.requireOpenAiModelRoute()
    val options = request.requested
    val client = imageGenClientFactory(openAiRoute.config.baseUrl, openAiRoute.config.apiKey, openAiRoute.remoteModelId)
        .withProviderRoute(openAiRoute)
    return if (inputs == null) client.generate(
        prompt = request.prompt, size = options.size, quality = options.quality, background = options.background,
        outputFormat = options.outputFormat, outputCompression = options.outputCompression, n = options.n,
    ) else client.edit(
        prompt = request.prompt, images = inputs.images, mask = inputs.mask, markup = inputs.markup, inputFidelity = request.inputFidelity,
        size = options.size, quality = options.quality, background = options.background,
        outputFormat = options.outputFormat, outputCompression = options.outputCompression, n = options.n,
    )
}

internal actual suspend fun platformOpenAiToolImage(
    route: ResolvedProviderModel, request: ImageGenerationRequest,
    inputs: com.promenar.infinity.data.generation.ImageGenerationInputs?,
): com.promenar.infinity.data.rag.ImageGenResult = androidOpenAiImage(route, request, inputs) { url, token, model ->
    ImageGenClient(baseUrl = url, apiKey = token, model = model)
}

internal actual fun resolveImageToolRoute(router: ProviderRequestRouter, modelId: String): ResolvedProviderModel =
    try {
        router.requireModelRoute(modelId)
    } catch (failure: ModelRequestRouteException) {
        throw ImageToolRouteFailure(failure.message.orEmpty())
    }
