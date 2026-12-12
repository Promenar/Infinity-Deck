package com.promenar.infinity.ui.chat

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.data.state.StateChange
import com.promenar.infinity.data.state.StateField
import kotlinx.serialization.json.*

internal data class StateInventoryItem(
    val name: String,
    val qty: String,
    val note: String = "",
)

internal data class StateClockInfo(
    val current: Double,
    val max: Double,
    val currentText: String,
    val maxText: String,
    val status: String,
    val deadline: String?,
    val onTrigger: String?,
) {
    val isCancelled: Boolean get() = status == "CANCELLED"
    val isTriggered: Boolean get() = !isCancelled && (status == "TRIGGERED" || current >= max)
    val ratio: Float get() = if (max > 0.0) (current / max).toFloat().coerceIn(0f, 1f) else 0f
}

internal fun parseStateInventory(value: JsonElement): List<StateInventoryItem> {
    val array = value as? JsonArray ?: return emptyList()
    return array.mapNotNull { entry ->
        val obj = entry as? JsonObject ?: return@mapNotNull null
        val name = (obj["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
        val qty = (obj["qty"] as? JsonPrimitive)?.takeUnless { it.isString }?.content?.trim().orEmpty()
        if (name.isEmpty() || qty.isEmpty()) return@mapNotNull null
        val note = (obj["note"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
        StateInventoryItem(name = name, qty = qty, note = note)
    }
}

internal fun parseStateClock(value: JsonElement): StateClockInfo? {
    val obj = value as? JsonObject ?: return null
    val currentPrimitive = obj["current"] as? JsonPrimitive ?: return null
    val maxPrimitive = obj["max"] as? JsonPrimitive ?: return null
    val current = currentPrimitive.doubleOrNull?.takeIf(Double::isFinite) ?: return null
    val max = maxPrimitive.doubleOrNull?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    val rawStatus = (obj["status"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
    val status = when (rawStatus) {
        "CANCELLED" -> "CANCELLED"
        "TRIGGERED" -> "TRIGGERED"
        else -> if (current >= max) "TRIGGERED" else "ACTIVE"
    }
    val deadline = (obj["deadline"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
    val onTrigger = (obj["on_trigger"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
    return StateClockInfo(
        current = current.coerceIn(0.0, max),
        max = max,
        currentText = currentPrimitive.content,
        maxText = maxPrimitive.content,
        status = status,
        deadline = deadline,
        onTrigger = onTrigger,
    )
}

internal fun stateValueText(value: JsonElement, unit: String? = null): String = when (value) {
    is JsonArray -> value.mapNotNull { item ->
        when (item) {
            is JsonPrimitive -> item.content
            is JsonObject -> {
                val name = (item["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()
                val qty = (item["qty"] as? JsonPrimitive)?.takeUnless { it.isString }?.content?.trim()
                if (!name.isNullOrEmpty() && !qty.isNullOrEmpty()) "$name ×$qty" else null
            }
            else -> null
        }
    }.joinToString("、")
    is JsonObject -> {
        val current = value["current"]?.jsonPrimitive?.content
        val max = value["max"]?.jsonPrimitive?.content
        if (current != null && max != null) "$current/$max" else ""
    }
    is JsonPrimitive -> value.content
}.let { if (!unit.isNullOrBlank()) "$it $unit" else it }

internal fun StateField.progress(): Float = when (type) {
    "meter", "clock" -> {
        val current = (value as? JsonObject)?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
        val max = (value as? JsonObject)?.get("max")?.jsonPrimitive?.doubleOrNull ?: 1.0
        if (max > 0.0) (current / max).toFloat().coerceIn(0f, 1f) else 0f
    }
    else -> 0f
}

internal data class StateToolSummary(@param:StringRes val resource: Int, val detail: String? = null)

internal fun stateToolSummary(invocation: ToolInvocationPresentation): StateToolSummary? {
    if (invocation.name !in setOf("state_define", "state_update", "state_get", "state_remove") || invocation.failed || !invocation.complete) return null
    val result = invocation.results.lastOrNull { it.type == "tool_result" } ?: return null
    val data = runCatching { Json.parseToJsonElement(result.content.orEmpty()).jsonObject }.getOrNull() ?: return null
    return when (invocation.name) {
        "state_define" -> StateToolSummary(
            if (data["created"]?.jsonPrimitive?.booleanOrNull == true) R.string.state_created else R.string.state_defined,
            (data["board"] as? JsonObject)?.get("title")?.jsonPrimitive?.content.orEmpty().take(80),
        )
        "state_update" -> {
            val changes = runCatching { Json.decodeFromJsonElement<List<StateChange>>(data.getValue("changes")) }.getOrNull() ?: return null
            StateToolSummary(R.string.state_updated, changes.joinToString("，") { change ->
                val before = change.before
                val after = change.after
                val values = if (before is JsonArray && after is JsonArray) {
                    val added = after.filter { it !in before }.map { "+${stateValueText(it)}" }
                    val removed = before.filter { it !in after }.map { "−${stateValueText(it)}" }
                    (added + removed).joinToString(" ").ifEmpty { "${stateValueText(before)}→${stateValueText(after)}" }
                } else "${stateValueText(before)}→${stateValueText(after)}"
                "${change.label} ${values.take(80)}"
            }.take(240).takeIf { it.isNotEmpty() })
        }
        "state_remove" -> StateToolSummary(R.string.state_removed)
        else -> StateToolSummary(R.string.state_read)
    }
}

internal fun stateFieldEdit(field: StateField, text: String, max: String, items: List<String>): com.promenar.infinity.data.state.StateOperation {
    fun number(raw: String): JsonElement = Json.parseToJsonElement(raw.trim())
    val value = when (field.type) {
        "text" -> JsonPrimitive(text)
        "number" -> number(text)
        "meter" -> buildJsonObject { put("current", number(text)); put("max", number(max)) }
        else -> JsonArray(items.map(::JsonPrimitive))
    }
    com.promenar.infinity.data.state.StateBoardEngine.validateValue(field.type, value)
    return com.promenar.infinity.data.state.StateOperation(field.key, "set", value)
}

internal fun stateInventoryFieldEdit(
    field: StateField,
    items: List<StateInventoryItem>,
): com.promenar.infinity.data.state.StateOperation {
    val encoded = JsonArray(items.map { item ->
        val qty = Json.parseToJsonElement(item.qty.trim())
        buildJsonObject {
            put("name", item.name.trim())
            put("qty", qty)
            item.note.trim().takeIf(String::isNotEmpty)?.let { put("note", it) }
        }
    })
    com.promenar.infinity.data.state.StateBoardEngine.validateValue(field.type, encoded)
    return com.promenar.infinity.data.state.StateOperation(field.key, "set", encoded)
}

internal fun stateClockFieldEdit(
    field: StateField,
    current: String,
    max: String,
    status: String,
    deadline: String,
    onTrigger: String,
): com.promenar.infinity.data.state.StateOperation {
    val encoded = buildJsonObject {
        put("current", Json.parseToJsonElement(current.trim()))
        put("max", Json.parseToJsonElement(max.trim()))
        put("status", status)
        deadline.trim().takeIf(String::isNotEmpty)?.let { put("deadline", it) }
        onTrigger.trim().takeIf(String::isNotEmpty)?.let { put("on_trigger", it) }
    }
    com.promenar.infinity.data.state.StateBoardEngine.validateValue(field.type, encoded)
    return com.promenar.infinity.data.state.StateOperation(field.key, "set", encoded)
}

@androidx.compose.runtime.Composable
internal fun stateToolSummaryText(summary: StateToolSummary): String = when (summary.resource) {
    R.string.state_created, R.string.state_defined -> androidx.compose.ui.res.stringResource(summary.resource, summary.detail.orEmpty())
    R.string.state_updated -> androidx.compose.ui.res.stringResource(summary.resource, summary.detail ?: androidx.compose.ui.res.stringResource(R.string.state_no_changes))
    else -> androidx.compose.ui.res.stringResource(summary.resource)
}
