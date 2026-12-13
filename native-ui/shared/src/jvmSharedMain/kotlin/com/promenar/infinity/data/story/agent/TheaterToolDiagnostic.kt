package com.promenar.infinity.data.story.agent

import com.promenar.infinity.data.state.StateInputException
import com.promenar.infinity.data.state.inputType
import kotlinx.serialization.json.*

internal enum class TheaterError(val retry: String = "after_input_fix") {
    INVALID_ACTION,
    UNKNOWN_ARGUMENT,
    MISSING_REQUIRED_ARGUMENT,
    INVALID_STATE_VALUE,
    INVALID_ARGUMENT,
    ROOM_PHASE_CONFLICT("verify_state_first"),
    ACCESS_DENIED("not_retryable"),
    NOT_FOUND("verify_state_first"),
    INTERNAL_ERROR("verify_state_first"),
}

internal data class TheaterToolIssue(
    val code: TheaterError,
    val path: String,
    val reason: String,
    val receivedType: String,
    val example: JsonElement? = null,
) {
    fun toJson() = buildJsonObject {
        put("code", code.name)
        put("path", path)
        put("reason", reason)
        put("received_type", receivedType)
        example?.let { put("example", it) }
    }
}

internal class TheaterToolException(
    message: String,
    val code: TheaterError = TheaterError.INVALID_ARGUMENT,
    val issues: List<TheaterToolIssue> = emptyList(),
    val allowed: Pair<String, Set<String>>? = null,
) : IllegalArgumentException(message) {
    fun diagnostic() = buildJsonObject {
        put("message", message.orEmpty())
        put("code", code.name)
        put("retry", code.retry)
        if (issues.isNotEmpty()) put("issues", JsonArray(issues.map { it.toJson() }))
        allowed?.let { (key, values) -> put(key, JsonArray(values.map(::JsonPrimitive))) }
    }
}

internal fun theaterFailure(message: String, code: TheaterError = TheaterError.INVALID_ARGUMENT): Nothing =
    throw TheaterToolException(message, code)

internal fun theaterIssue(
    code: TheaterError, path: String, reason: String, value: JsonElement?, example: JsonElement? = null,
) = TheaterToolIssue(code, path, reason, value.inputType(), example)

internal fun StateInputException.theaterIssue(prefix: String) =
    TheaterToolIssue(TheaterError.INVALID_STATE_VALUE, prefix + path, reason, receivedType, example)

internal class TheaterIssues {
    private val issues = mutableListOf<TheaterToolIssue>()

    fun add(issue: TheaterToolIssue) {
        if (issues.size < 12) issues += issue
    }

    fun <T> read(block: () -> T): T? = try {
        block()
    } catch (rejected: TheaterToolException) {
        if (rejected.issues.isEmpty()) throw rejected
        rejected.issues.forEach(::add)
        null
    }

    fun check() {
        val first = issues.firstOrNull() ?: return
        val code = if (issues.any { it.code == TheaterError.INVALID_STATE_VALUE }) TheaterError.INVALID_STATE_VALUE else first.code
        throw TheaterToolException(if (issues.size == 1) first.reason else "请修正列出的剧场参数", code, issues.toList())
    }
}
