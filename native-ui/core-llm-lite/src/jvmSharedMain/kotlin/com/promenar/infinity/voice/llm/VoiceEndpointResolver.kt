package com.promenar.infinity.voice.llm

import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.URI
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * 三大协议端点规范化、模型列表 JSON 信封解析、`Retry-After` 解析与错误脱敏分类器。
 */
internal object VoiceEndpointResolver {
    private val versionSegmentRegex = Regex("v\\d+(?:alpha|beta)?\\d*", RegexOption.IGNORE_CASE)
    private val safeModelSegmentRegex = Regex("[A-Za-z0-9](?:[A-Za-z0-9._:@-]*[A-Za-z0-9])?")

    fun resolveOpenAiCompatChatUrl(rawBaseUrl: String): String {
        val uri = parseAndValidateBaseUri(rawBaseUrl, defaultUrl = "")
        val normalizedPath = normalizePath(uri.rawPath.orEmpty())
        val resolvedPath = when {
            normalizedPath.endsWith("/chat/completions") -> normalizedPath
            hasVersionSegment(normalizedPath) -> "$normalizedPath/chat/completions"
            isDeepSeekOrigin(uri.host) && normalizedPath.isEmpty() -> "/chat/completions"
            isZhipuPaasPath(uri.host, normalizedPath) -> "$normalizedPath/v4/chat/completions"
            else -> "$normalizedPath/v1/chat/completions"
        }
        return buildUriString(uri, resolvedPath, uri.rawQuery)
    }

    fun resolveOpenAiCompatModelsUrl(rawBaseUrl: String): String {
        val uri = parseAndValidateBaseUri(rawBaseUrl, defaultUrl = "")
        val normalizedPath = normalizePath(uri.rawPath.orEmpty())
        val baseWithoutChat = if (normalizedPath.endsWith("/chat/completions")) {
            normalizePath(normalizedPath.removeSuffix("/chat/completions"))
        } else {
            normalizedPath
        }
        val resolvedPath = when {
            baseWithoutChat.endsWith("/models") -> baseWithoutChat
            hasVersionSegment(baseWithoutChat) -> "$baseWithoutChat/models"
            normalizedPath.endsWith("/chat/completions") && baseWithoutChat.isEmpty() -> "/models"
            isDeepSeekOrigin(uri.host) && baseWithoutChat.isEmpty() -> "/models"
            isZhipuPaasPath(uri.host, baseWithoutChat) -> "$baseWithoutChat/v4/models"
            else -> "$baseWithoutChat/v1/models"
        }
        return buildUriString(uri, resolvedPath, uri.rawQuery)
    }

    fun resolveAnthropicMessagesUrl(rawBaseUrl: String): String {
        val uri = parseAndValidateBaseUri(rawBaseUrl, defaultUrl = VoiceByokPreset.CLAUDE.defaultBaseUrl)
        val normalizedPath = normalizePath(uri.rawPath.orEmpty())
        val resolvedPath = when {
            normalizedPath.endsWith("/messages") -> normalizedPath
            hasVersionSegment(normalizedPath) -> "$normalizedPath/messages"
            else -> "$normalizedPath/v1/messages"
        }
        return buildUriString(uri, resolvedPath, uri.rawQuery)
    }

    fun resolveAnthropicModelsUrl(rawBaseUrl: String): String {
        val uri = parseAndValidateBaseUri(rawBaseUrl, defaultUrl = VoiceByokPreset.CLAUDE.defaultBaseUrl)
        val normalizedPath = normalizePath(uri.rawPath.orEmpty())
        val stripped = if (normalizedPath.endsWith("/messages")) {
            normalizePath(normalizedPath.removeSuffix("/messages"))
        } else {
            normalizedPath
        }
        val resolvedPath = when {
            stripped.endsWith("/models") -> stripped
            hasVersionSegment(stripped) -> "$stripped/models"
            else -> "$stripped/v1/models"
        }
        val query = listOfNotNull(uri.rawQuery?.takeIf { it.isNotBlank() }, "limit=100").joinToString("&")
        return buildUriString(uri, resolvedPath, query)
    }

    fun resolveGeminiStreamUrl(rawBaseUrl: String, rawModelId: String): String {
        val uri = parseAndValidateBaseUri(rawBaseUrl, defaultUrl = VoiceByokPreset.GEMINI.defaultBaseUrl)
        require(uri.rawQuery.isNullOrEmpty()) { "Gemini Base URL 不支持预设查询参数" }
        val modelSegment = sanitizeGeminiModelSegment(rawModelId)
        val versionedBase = resolveGeminiVersionPrefix(uri.rawPath.orEmpty())
        return buildUriString(uri, "$versionedBase/models/$modelSegment:streamGenerateContent", "alt=sse")
    }

    fun resolveGeminiModelsUrl(rawBaseUrl: String): String {
        val uri = parseAndValidateBaseUri(rawBaseUrl, defaultUrl = VoiceByokPreset.GEMINI.defaultBaseUrl)
        require(uri.rawQuery.isNullOrEmpty()) { "Gemini Base URL 不支持预设查询参数" }
        val versionedBase = resolveGeminiVersionPrefix(uri.rawPath.orEmpty())
        return buildUriString(uri, "$versionedBase/models", "pageSize=100")
    }

    private fun resolveGeminiVersionPrefix(rawPath: String): String {
        val segments = normalizePath(rawPath).split('/').filter(String::isNotEmpty)
        val versionIndex = segments.indexOfLast { versionSegmentRegex.matches(it) }
        return if (versionIndex >= 0) {
            "/" + segments.take(versionIndex + 1).joinToString("/")
        } else {
            val prefix = segments.takeWhile { !it.equals("models", ignoreCase = true) && !it.contains(':') }
            "/" + (prefix + "v1beta").joinToString("/")
        }
    }

    private fun sanitizeGeminiModelSegment(rawModelId: String): String {
        val cleaned = rawModelId.trim().removePrefix("models/").trim()
        require(cleaned.length in 1..128 && safeModelSegmentRegex.matches(cleaned) && ".." !in cleaned) {
            "Gemini 模型标识无效"
        }
        return cleaned
    }

    private fun parseAndValidateBaseUri(rawBaseUrl: String, defaultUrl: String): URI {
        val candidate = rawBaseUrl.trim().ifEmpty { defaultUrl.trim() }
        require(candidate.isNotEmpty()) { "Base URL 不能为空" }
        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            throw IllegalArgumentException("Base URL 格式无效")
        }
        require(uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) {
            "Base URL 必须使用 HTTP 或 HTTPS 协议"
        }
        require(!uri.rawAuthority.isNullOrBlank() && !uri.host.isNullOrBlank()) {
            "Base URL 缺少有效主机名"
        }
        require(uri.rawUserInfo.isNullOrEmpty()) {
            "Base URL 不得包含内嵌认证信息"
        }
        require(uri.rawFragment == null) {
            "Base URL 不支持 fragment"
        }
        return uri
    }

    private fun normalizePath(path: String): String {
        if (path.isBlank() || path == "/") return ""
        return "/" + path.split('/').filter(String::isNotEmpty).joinToString("/")
    }

    private fun hasVersionSegment(normalizedPath: String): Boolean =
        normalizedPath.split('/').any { it.isNotEmpty() && versionSegmentRegex.matches(it) }

    private fun isDeepSeekOrigin(host: String?): Boolean {
        val lower = host?.lowercase()?.trimEnd('.') ?: return false
        return lower == "api.deepseek.com" || lower.endsWith(".deepseek.com")
    }

    private fun isZhipuPaasPath(host: String?, normalizedPath: String): Boolean {
        val lower = host?.lowercase()?.trimEnd('.') ?: return false
        return (lower.endsWith("bigmodel.cn") || lower.endsWith("z.ai")) && normalizedPath.endsWith("/api/paas")
    }

    private fun buildUriString(uri: URI, path: String, rawQuery: String?): String = buildString {
        append(uri.scheme.lowercase())
        append("://")
        append(uri.rawAuthority)
        append(path)
        if (!rawQuery.isNullOrEmpty()) {
            append('?').append(rawQuery)
        }
    }
}

internal object VoiceModelsEnvelopeParser {
    private const val MAX_MODELS = 2_000

    fun parseModelIds(body: String, json: Json, isGemini: Boolean = false): List<String>? {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed.startsWith('<')) return null
        val element = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() ?: return null
        val (array, geminiEnvelope) = when (element) {
            is JsonArray -> element to false
            is JsonObject -> when {
                element["data"] is JsonArray -> (element["data"] as JsonArray) to false
                element["models"] is JsonArray -> (element["models"] as JsonArray) to true
                else -> return null
            }
            else -> return null
        }
        val treatAsGemini = isGemini || geminiEnvelope
        val ids = LinkedHashSet<String>()
        for (item in array.take(MAX_MODELS)) {
            val obj = item as? JsonObject ?: continue
            if (treatAsGemini && !supportsGeminiTextGeneration(obj)) continue
            val rawId = if (treatAsGemini) {
                obj.stringOrNull("name") ?: obj.stringOrNull("id")
            } else {
                obj.stringOrNull("id") ?: obj.stringOrNull("name")
            }
            val cleaned = rawId?.trim()?.let { if (treatAsGemini) it.removePrefix("models/") else it }?.trim()
            if (!cleaned.isNullOrEmpty()) {
                ids.add(cleaned)
            }
        }
        return ids.toList()
    }

    private fun supportsGeminiTextGeneration(modelObj: JsonObject): Boolean {
        val methods = modelObj["supportedGenerationMethods"] as? JsonArray ?: return true
        if (methods.isEmpty()) return true
        val names = methods.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        if (names.isEmpty()) return true
        return "generateContent" in names || "streamGenerateContent" in names
    }
}

internal object VoiceErrorClassifier {
    private val authCodes = setOf(
        "authentication_error",
        "invalid_api_key",
        "invalid_authentication",
        "permission_error",
        "permission_denied",
        "unauthenticated",
        "api_key_invalid",
    )
    private val quotaCodes = setOf(
        "insufficient_quota",
        "insufficient_balance",
        "billing_hard_limit_reached",
        "account_overdue",
    )
    private val rateLimitCodes = setOf(
        "rate_limit_error",
        "rate_limit_exceeded",
        "too_many_requests",
        "resource_exhausted",
    )
    private val contextLimitCodes = setOf(
        "context_length_exceeded",
        "exceed_context_size_error",
    )
    private val invalidRequestCodes = setOf(
        "invalid_request_error",
        "invalid_request",
        "invalid_argument",
        "bad_parameter",
        "model_not_found",
        "not_found",
    )
    private val serverErrorCodes = setOf(
        "api_error",
        "internal_server_error",
        "overloaded_error",
        "server_error",
        "service_unavailable",
        "internal",
        "unavailable",
    )

    private val bearerSecretRegex = Regex("""(?i)Bearer\s+[A-Za-z0-9._~+/=-]+""")
    private val keyTokenSecretRegex = Regex("""\b(?:sk-[A-Za-z0-9_-]{8,}|AIza[0-9A-Za-z_-]{12,})\b""")

    fun parseRetryAfterSeconds(
        headerValue: String?,
        now: Instant = Instant.now(),
    ): Int? {
        val trimmed = headerValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        trimmed.toLongOrNull()?.let { seconds ->
            return seconds.takeIf { it > 0L }?.coerceAtMost(MAX_RETRY_AFTER_SECONDS)?.toInt()
        }
        trimmed.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.let { decimal ->
            return ceil(decimal).toLong().coerceIn(1L, MAX_RETRY_AFTER_SECONDS).toInt()
        }
        return runCatching {
            val target = ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            val delta = target.epochSecond - now.epochSecond
            delta.takeIf { it > 0L }?.coerceAtMost(MAX_RETRY_AFTER_SECONDS)?.toInt()
        }.getOrNull()
    }

    fun classifyHttpResponse(
        statusCode: Int,
        rawBody: String,
        retryAfterHeader: String?,
        apiKey: String,
        json: Json,
        now: Instant = Instant.now(),
    ): VoiceTextChunk.Error {
        val parsed = extractJsonErrorDetail(rawBody, json)
        val identifiers = buildSet {
            parsed.type?.lowercase()?.let(::add)
            parsed.code?.lowercase()?.let(::add)
            parsed.status?.lowercase()?.let(::add)
            parsed.reason?.lowercase()?.let(::add)
        }
        val lowerMessage = parsed.message.orEmpty().lowercase()
        val parsedRetryAfter = parseRetryAfterSeconds(retryAfterHeader, now)

        val code = when {
            statusCode == 401 || statusCode == 403 || identifiers.any(authCodes::contains) ||
                "api key not valid" in lowerMessage || "invalid api key" in lowerMessage ->
                VoiceErrorCode.UNAUTHORIZED

            statusCode == 402 || (parsedRetryAfter == null && (
                identifiers.any(quotaCodes::contains) ||
                    "insufficient_quota" in lowerMessage ||
                    "insufficient balance" in lowerMessage ||
                    "余额不足" in lowerMessage
                )) ->
                VoiceErrorCode.QUOTA_EXCEEDED

            statusCode == 429 || identifiers.any(rateLimitCodes::contains) ->
                VoiceErrorCode.RATE_LIMITED

            identifiers.any(contextLimitCodes::contains) ||
                "context_length_exceeded" in lowerMessage ||
                "maximum context length" in lowerMessage ||
                "prompt is too long" in lowerMessage ->
                VoiceErrorCode.CONTEXT_LENGTH_EXCEEDED

            statusCode >= 500 || identifiers.any(serverErrorCodes::contains) ->
                VoiceErrorCode.SERVER_ERROR

            statusCode in 400..499 || identifiers.any(invalidRequestCodes::contains) ->
                VoiceErrorCode.INVALID_REQUEST

            else -> VoiceErrorCode.PROTOCOL_ERROR
        }

        val retryAfter = if (code == VoiceErrorCode.RATE_LIMITED) parsedRetryAfter else null
        val retryable = isRetryable(code)
        val cleanDetail = parsed.message
            ?.let { redactSecrets(it, apiKey) }
            ?.takeIf { it.isNotBlank() }
        val message = cleanDetail ?: defaultHttpMessage(code, statusCode)

        return VoiceTextChunk.Error(
            code = code,
            message = message,
            retryable = retryable,
            retryAfterSeconds = retryAfter,
            httpStatus = statusCode,
        )
    }

    fun classifyStreamPayloadError(
        errorObject: JsonObject?,
        fallbackBody: String,
        apiKey: String,
        json: Json,
    ): VoiceTextChunk.Error {
        val syntheticStatus = (errorObject?.get("code") as? JsonPrimitive)?.intOrNull ?: 0
        return if (syntheticStatus >= 400) {
            classifyHttpResponse(
                statusCode = syntheticStatus,
                rawBody = fallbackBody,
                retryAfterHeader = null,
                apiKey = apiKey,
                json = json,
            ).copy(httpStatus = syntheticStatus)
        } else {
            val detail = extractJsonErrorDetail(fallbackBody, json)
            val ids = setOfNotNull(
                detail.type?.lowercase(),
                detail.code?.lowercase(),
                detail.status?.lowercase(),
                detail.reason?.lowercase(),
            )
            val lowerMsg = detail.message.orEmpty().lowercase()
            val code = when {
                ids.any(authCodes::contains) -> VoiceErrorCode.UNAUTHORIZED
                ids.any(quotaCodes::contains) || "insufficient_quota" in lowerMsg -> VoiceErrorCode.QUOTA_EXCEEDED
                ids.any(rateLimitCodes::contains) -> VoiceErrorCode.RATE_LIMITED
                ids.any(contextLimitCodes::contains) || "maximum context length" in lowerMsg ->
                    VoiceErrorCode.CONTEXT_LENGTH_EXCEEDED
                ids.any(invalidRequestCodes::contains) -> VoiceErrorCode.INVALID_REQUEST
                ids.any(serverErrorCodes::contains) -> VoiceErrorCode.SERVER_ERROR
                else -> VoiceErrorCode.SERVER_ERROR
            }
            val msg = detail.message?.let { redactSecrets(it, apiKey) }?.takeIf { it.isNotBlank() }
                ?: "流式服务返回错误（${code.name}）"
            VoiceTextChunk.Error(
                code = code,
                message = msg,
                retryable = isRetryable(code),
            )
        }
    }

    fun classifyThrowable(
        throwable: Throwable,
        apiKey: String,
    ): VoiceTextChunk.Error {
        val isTimeout = throwable is SocketTimeoutException ||
            (throwable is InterruptedIOException &&
                (throwable.message?.contains("timeout", ignoreCase = true) != false))
        val code = when {
            isTimeout -> VoiceErrorCode.TIMEOUT
            throwable is IllegalArgumentException -> VoiceErrorCode.INVALID_REQUEST
            throwable is java.io.IOException -> VoiceErrorCode.NETWORK_ERROR
            else -> VoiceErrorCode.PROTOCOL_ERROR
        }
        val clean = throwable.message?.let { redactSecrets(it, apiKey) }?.takeIf { it.isNotBlank() }
        val message = when (code) {
            VoiceErrorCode.TIMEOUT -> clean ?: "网络请求超时"
            VoiceErrorCode.INVALID_REQUEST -> clean ?: "请求参数或端点配置无效"
            VoiceErrorCode.NETWORK_ERROR -> clean ?: "网络连接异常"
            else -> clean ?: "协议响应解析失败"
        }
        return VoiceTextChunk.Error(
            code = code,
            message = message,
            retryable = isRetryable(code),
        )
    }

    fun isRetryable(code: VoiceErrorCode): Boolean = when (code) {
        VoiceErrorCode.RATE_LIMITED,
        VoiceErrorCode.SERVER_ERROR,
        VoiceErrorCode.TIMEOUT,
        VoiceErrorCode.NETWORK_ERROR,
        -> true

        VoiceErrorCode.UNAUTHORIZED,
        VoiceErrorCode.QUOTA_EXCEEDED,
        VoiceErrorCode.INVALID_REQUEST,
        VoiceErrorCode.CONTEXT_LENGTH_EXCEEDED,
        VoiceErrorCode.PROTOCOL_ERROR,
        -> false
    }

    fun redactSecrets(raw: String, apiKey: String): String {
        var sanitized = raw
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            sanitized = sanitized.replace(trimmedKey, "[REDACTED]")
        }
        sanitized = bearerSecretRegex.replace(sanitized, "Bearer [REDACTED]")
        sanitized = keyTokenSecretRegex.replace(sanitized, "[REDACTED]")
        sanitized = sanitized.replace(Regex("\\s+"), " ").trim()
        return if (sanitized.length > MAX_DIAGNOSTIC_CHARS) {
            sanitized.take(MAX_DIAGNOSTIC_CHARS) + "…"
        } else {
            sanitized
        }
    }

    private data class JsonErrorDetail(
        val message: String? = null,
        val type: String? = null,
        val code: String? = null,
        val status: String? = null,
        val reason: String? = null,
    )

    private fun extractJsonErrorDetail(rawBody: String, json: Json): JsonErrorDetail {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty() || trimmed.startsWith('<')) return JsonErrorDetail()
        val parsed = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() ?: return JsonErrorDetail()
        val rootObj = when (parsed) {
            is JsonObject -> parsed
            is JsonArray -> parsed.firstOrNull() as? JsonObject ?: return JsonErrorDetail()
            else -> return JsonErrorDetail()
        }
        val errObj = (rootObj["error"] as? JsonObject) ?: rootObj
        val detailsArray = errObj["details"] as? JsonArray
        val firstReason = detailsArray
            ?.mapNotNull { (it as? JsonObject)?.stringOrNull("reason") }
            ?.firstOrNull { it.isNotBlank() }
        return JsonErrorDetail(
            message = errObj.stringOrNull("message") ?: rootObj.stringOrNull("message") ?: rootObj.stringOrNull("msg"),
            type = errObj.stringOrNull("type") ?: rootObj.stringOrNull("type"),
            code = errObj.scalarStringOrNull("code") ?: rootObj.scalarStringOrNull("code"),
            status = errObj.stringOrNull("status") ?: rootObj.stringOrNull("status"),
            reason = firstReason,
        )
    }

    private fun defaultHttpMessage(code: VoiceErrorCode, statusCode: Int): String = when (code) {
        VoiceErrorCode.UNAUTHORIZED -> "API Key 认证失败（HTTP $statusCode）"
        VoiceErrorCode.QUOTA_EXCEEDED -> "账户额度或余额不足（HTTP $statusCode）"
        VoiceErrorCode.RATE_LIMITED -> "请求过于频繁，触发服务商限流（HTTP $statusCode）"
        VoiceErrorCode.CONTEXT_LENGTH_EXCEEDED -> "输入文本超出模型上下文上限（HTTP $statusCode）"
        VoiceErrorCode.INVALID_REQUEST -> "请求参数或模型标识无效（HTTP $statusCode）"
        VoiceErrorCode.SERVER_ERROR -> "模型服务端异常（HTTP $statusCode）"
        else -> "请求失败（HTTP $statusCode）"
    }

    private const val MAX_RETRY_AFTER_SECONDS = 86_400L
    private const val MAX_DIAGNOSTIC_CHARS = 240
}

internal fun JsonObject.stringOrNull(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    return if (primitive.isString) primitive.contentOrNull else null
}

internal fun JsonObject.scalarStringOrNull(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    return (element as? JsonPrimitive)?.contentOrNull
}
