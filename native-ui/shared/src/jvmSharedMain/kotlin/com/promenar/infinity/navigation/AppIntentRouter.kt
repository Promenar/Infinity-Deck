package com.promenar.infinity.navigation

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 平台启动意图句柄：Android 映射为 `android.content.Intent`，桌面端承载动作或深链 URI。 */
expect class PlatformAppIntent

internal data class PlatformIntentPayload(
    val action: String?,
    val sessionId: String?,
    val requestId: String?,
    val uri: String?,
)

internal expect fun extractPlatformIntentPayload(
    intent: PlatformAppIntent,
    sessionExtraKey: String,
    requestExtraKey: String,
): PlatformIntentPayload

data class OpenGenerationRequest(
    val requestId: String,
    val sessionId: String,
)

/** 会话通知令牌的持久化边界；校验与删除必须在同一原子操作内完成。 */
interface SessionOpenTokenStore {
    fun issue(requestId: String, sessionId: String, issuedAtMillis: Long)
    fun consume(requestId: String, sessionId: String, nowMillis: Long): Boolean
}

internal data class SessionOpenTokenRecord(val sessionId: String, val issuedAtMillis: Long) {
    fun isFresh(nowMillis: Long): Boolean = nowMillis >= issuedAtMillis &&
        nowMillis - issuedAtMillis in 0 until AppIntentRouter.SESSION_OPEN_TOKEN_TTL_MILLIS
}

private class InMemorySessionOpenTokenStore : SessionOpenTokenStore {
    private val records = mutableMapOf<String, SessionOpenTokenRecord>()

    @Synchronized
    override fun issue(requestId: String, sessionId: String, issuedAtMillis: Long) {
        records.entries.removeAll { !it.value.isFresh(issuedAtMillis) }
        records[requestId] = SessionOpenTokenRecord(sessionId, issuedAtMillis)
    }

    @Synchronized
    override fun consume(requestId: String, sessionId: String, nowMillis: Long): Boolean {
        val record = records[requestId] ?: return false
        if (!record.isFresh(nowMillis)) {
            records.remove(requestId)
            return false
        }
        if (record.sessionId != sessionId) return false
        records.remove(requestId)
        return true
    }
}

class AppIntentRouter(
    private val sessionOpenTokens: SessionOpenTokenStore = InMemorySessionOpenTokenStore(),
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val taskValidator: (taskId: String, sessionId: String) -> Boolean = { _, _ -> true },
) {
    private data class IssuedOpen(val taskId: String, val sessionId: String)

    private val mutablePending = MutableStateFlow<OpenGenerationRequest?>(null)
    val pending: StateFlow<OpenGenerationRequest?> = mutablePending
    private val issuedByToken = mutableMapOf<String, IssuedOpen>()
    private val tokenByTask = mutableMapOf<String, String>()
    private val issuedLock = Any()

    fun issue(taskId: String, sessionId: String): OpenGenerationRequest {
        require(taskId.isNotBlank() && sessionId.isNotBlank())
        val token = UUID.randomUUID().toString()
        synchronized(issuedLock) {
            tokenByTask.put(taskId, token)?.let(issuedByToken::remove)
            issuedByToken[token] = IssuedOpen(taskId, sessionId)
        }
        return OpenGenerationRequest(token, sessionId)
    }

    fun issueSession(sessionId: String): OpenGenerationRequest {
        require(sessionId.isNotBlank())
        val token = UUID.randomUUID().toString()
        sessionOpenTokens.issue(token, sessionId, nowMillis())
        return OpenGenerationRequest(token, sessionId)
    }

    /** 平台意图入口：Android 等价于成员方法 `offer(intent: Intent?)`，跨包调用无需额外导入。 */
    fun offer(intent: PlatformAppIntent?): Boolean {
        if (intent == null) return false
        val payload = extractPlatformIntentPayload(intent, EXTRA_SESSION_ID, EXTRA_REQUEST_ID)
        if (payload.action == ACTION_OPEN_GENERATION || payload.action == ACTION_OPEN_SESSION) {
            return offerAction(payload.action, payload.sessionId, payload.requestId)
        }
        return offerUri(payload.uri)
    }

    /** 跨端纯动作入队校验：由 Android Intent 壳与桌面通知/深链 URI 路由共用。 */
    fun offerAction(action: String?, sessionId: String?, requestId: String?): Boolean {
        val validAction = action ?: return false
        if (validAction != ACTION_OPEN_GENERATION && validAction != ACTION_OPEN_SESSION) return false
        val validSessionId = sessionId?.takeIf(String::isNotBlank) ?: return false
        val token = requestId?.takeIf(String::isNotBlank) ?: return false
        if (validAction == ACTION_OPEN_SESSION) {
            if (!sessionOpenTokens.consume(token, validSessionId, nowMillis())) return false
            mutablePending.value = OpenGenerationRequest(token, validSessionId)
            return true
        }
        val issued = synchronized(issuedLock) {
            val candidate = issuedByToken[token]
            if (candidate?.sessionId != validSessionId) return@synchronized null
            if (!taskValidator(candidate.taskId, candidate.sessionId)) {
                issuedByToken.remove(token)
                tokenByTask.remove(candidate.taskId, token)
                return@synchronized null
            }
            issuedByToken.remove(token)
            tokenByTask.remove(candidate.taskId, token)
            candidate
        } ?: return false
        mutablePending.value = OpenGenerationRequest(token, issued.sessionId)
        return true
    }

    /** 纯 JVM URI 路由：`infinity://open-session?sessionId=...&requestId=...` 或 `infinity://open-generation?...`。 */
    fun offerUri(uriString: String?): Boolean {
        val raw = uriString?.takeIf(String::isNotBlank) ?: return false
        val uri = runCatching { URI(raw) }.getOrNull() ?: return false
        if (!uri.scheme.equals(URI_SCHEME, ignoreCase = true)) return false
        val action = when (uri.host?.lowercase()) {
            URI_HOST_OPEN_SESSION -> ACTION_OPEN_SESSION
            URI_HOST_OPEN_GENERATION -> ACTION_OPEN_GENERATION
            else -> return false
        }
        val params = parseQueryParams(uri.rawQuery)
        return offerAction(
            action = action,
            sessionId = params[URI_PARAM_SESSION_ID],
            requestId = params[URI_PARAM_REQUEST_ID],
        )
    }

    fun consume(requestId: String): Boolean {
        val current = mutablePending.value ?: return false
        if (current.requestId != requestId) return false
        return mutablePending.compareAndSet(current, null)
    }

    companion object {
        const val ACTION_OPEN_GENERATION = "com.promenar.infinity.action.OPEN_GENERATION"
        const val ACTION_OPEN_SESSION = "com.promenar.infinity.action.OPEN_SESSION"
        const val EXTRA_SESSION_ID = "com.promenar.infinity.extra.SESSION_ID"
        const val EXTRA_REQUEST_ID = "com.promenar.infinity.extra.REQUEST_ID"
        const val SESSION_OPEN_TOKEN_TTL_MILLIS = 24 * 60 * 60 * 1_000L

        const val URI_SCHEME = "infinity"
        const val URI_HOST_OPEN_SESSION = "open-session"
        const val URI_HOST_OPEN_GENERATION = "open-generation"
        const val URI_PARAM_SESSION_ID = "sessionId"
        const val URI_PARAM_REQUEST_ID = "requestId"

        fun sessionOpenUri(request: OpenGenerationRequest): String =
            "$URI_SCHEME://$URI_HOST_OPEN_SESSION?" +
                "$URI_PARAM_SESSION_ID=${encodeRouteComponent(request.sessionId)}&" +
                "$URI_PARAM_REQUEST_ID=${encodeRouteComponent(request.requestId)}"

        fun generationOpenUri(request: OpenGenerationRequest): String =
            "$URI_SCHEME://$URI_HOST_OPEN_GENERATION?" +
                "$URI_PARAM_SESSION_ID=${encodeRouteComponent(request.sessionId)}&" +
                "$URI_PARAM_REQUEST_ID=${encodeRouteComponent(request.requestId)}"

        private fun parseQueryParams(rawQuery: String?): Map<String, String> {
            if (rawQuery.isNullOrBlank()) return emptyMap()
            val result = mutableMapOf<String, String>()
            for (pair in rawQuery.split('&')) {
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                val key = decodeQueryValue(pair.substring(0, eq))
                val value = decodeQueryValue(pair.substring(eq + 1))
                if (key.isNotEmpty() && value.isNotEmpty()) result[key] = value
            }
            return result
        }

        private fun decodeQueryValue(value: String): String =
            runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)
    }
}
