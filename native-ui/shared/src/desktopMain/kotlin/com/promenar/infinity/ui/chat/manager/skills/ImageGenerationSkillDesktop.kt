package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.generation.ImageGenerationInputs
import com.promenar.infinity.data.generation.ImageGenerationRequest
import com.promenar.infinity.data.rag.GeneratedImage
import com.promenar.infinity.data.rag.ImageGenInput
import com.promenar.infinity.data.rag.ImageGenResult
import com.promenar.infinity.data.rag.ImageGenUsage
import com.promenar.infinity.data.remote.ModelHttp
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.applyModelTimeout
import com.promenar.infinity.data.remote.withModelTimeoutSupport
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.*

internal actual fun resolveImageToolRoute(router: ProviderRequestRouter, modelId: String): ResolvedProviderModel =
    when (val resolution = router.resolve(modelId)) {
        is ProviderResolution.Success -> resolution.value
        is ProviderResolution.Failure -> throw ImageToolRouteFailure(resolution.reason.name)
    }

internal actual suspend fun platformOpenAiToolImage(
    route: ResolvedProviderModel, request: ImageGenerationRequest, inputs: ImageGenerationInputs?,
): ImageGenResult {
    val config = route.config
    val base = config.baseUrl.trimEnd('/')
    require(base.isNotBlank() && config.apiKey.isNotBlank()) { "未配置图像服务器或凭据。" }
    val root = if (base.endsWith("/v1")) base else "$base/v1"
    val options = request.requested
    val params = buildJsonObject {
        put("model", route.remoteModelId)
        put("prompt", request.prompt)
        options.size?.let { put("size", it) }
        options.quality?.let { put("quality", it) }
        options.background?.let { put("background", it) }
        options.outputFormat?.let { put("output_format", it) }
        options.outputCompression?.let { put("output_compression", it) }
        options.n?.let { put("n", it) }
    }
    val client = ModelHttp.client {
        install(HttpTimeout) {
            requestTimeoutMillis = 120_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 120_000
        }
    }.withModelTimeoutSupport()
    try {
        val response = client.post("$root/images/${if (inputs == null) "generations" else "edits"}") {
            applyModelTimeout(ModelTimeoutKind.IMAGE)
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            if (inputs == null) {
                contentType(ContentType.Application.Json)
                setBody(params.toString())
            } else setBody(MultiPartFormDataContent(formData {
                params.forEach { (key, value) -> append(key, value.jsonPrimitive.content) }
                fun appendImage(key: String, input: ImageGenInput) {
                    val fileName = input.fileName.replace(Regex("[^a-zA-Z0-9_.-]"), "_")
                    append(key, input.bytes, Headers.build {
                        append(HttpHeaders.ContentType, input.mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                    })
                }
                inputs.images.forEach { appendImage("image[]", it) }
                inputs.mask?.let { appendImage("mask", it) }
                inputs.markup?.let { appendImage("markup", it.copy(fileName = "markup.png")) }
                request.inputFidelity?.let { append("input_fidelity", it) }
            }))
        }
        if (!response.status.isSuccess()) throw ImageToolRouteFailure("图像服务返回 HTTP ${response.status.value}。")
        val json = Json { ignoreUnknownKeys = true }
        val payload = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val items = payload["data"]?.jsonArray ?: throw ImageToolRouteFailure("图像服务未返回图片列表。")
        fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.contentOrNull
        return ImageGenResult(
            items.map {
                val item = it.jsonObject
                GeneratedImage(item.string("url"), item.string("b64_json"), item.string("revised_prompt"))
            },
            created = payload["created"]?.jsonPrimitive?.longOrNull,
            size = payload.string("size"), quality = payload.string("quality"),
            background = payload.string("background"), outputFormat = payload.string("output_format"),
            usage = payload["usage"]?.takeUnless { it is JsonNull }?.let { json.decodeFromJsonElement(ImageGenUsage.serializer(), it) },
        )
    } finally {
        client.close()
    }
}
