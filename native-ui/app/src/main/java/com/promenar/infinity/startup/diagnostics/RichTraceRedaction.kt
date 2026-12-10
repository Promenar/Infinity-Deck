package com.promenar.infinity.startup.diagnostics

import android.os.CancellationSignal
import com.promenar.infinity.utils.SensitiveDataRedactor
import com.promenar.infinity.utils.SensitiveDataRedactor.OMITTED_SECRET
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val ADB_TRACE_SOURCE_BYTES = 128 * 1024
internal const val ADB_TRACE_SOURCE_OMITTED = "[omitted:source_limit]"

internal enum class AdbRedactionBudget(val depth: Int, val bytes: Int) {
    TIMELINE(10, 16 * 1024),
    DETAIL(12, 48 * 1024),
}

internal class AdbTraceDeadline(
    private val expiresAtNanos: Long,
    val cancellation: CancellationSignal? = null,
    private val monotonicNanos: () -> Long = System::nanoTime,
) {
    fun check() {
        if (Thread.currentThread().isInterrupted || monotonicNanos() - expiresAtNanos >= 0) throw AdbTraceTimeout()
    }
}

internal class AdbTraceTimeout : RuntimeException()

internal fun traceJson(source: String?, deadline: AdbTraceDeadline): JsonElement? {
    if (source == null || source == ADB_TRACE_SOURCE_OMITTED ||
        source.length > ADB_TRACE_SOURCE_BYTES || source.toByteArray().size > ADB_TRACE_SOURCE_BYTES ||
        !AdbTraceRedactor.hasBoundedNesting(source)
    ) return null
    deadline.check()
    return runCatching { diagnosticJson.parseToJsonElement(source) }.getOrNull()
}

internal class RichTraceRedaction(
    private val budget: AdbRedactionBudget,
    private val deadline: AdbTraceDeadline,
) {
    val reasons = linkedSetOf<String>()

    fun payload(source: String?, structured: Boolean = false): JsonElement {
        if (source == null) return JsonNull
        deadline.check()
        if (!sourceFits(source)) return omit("source_limit")
        val trimmed = source.trimStart()
        if (structured || trimmed.startsWith('{') || trimmed.startsWith('[')) {
            val parsed = traceJson(source, deadline)
            if (parsed != null) return structure(parsed)
            if (structured || trimmed.startsWith('{') ||
                (trimmed.startsWith('[') && looksLikeJsonArray(trimmed))
            ) return omit("invalid_or_deep_json")
        }
        val cleaned = AdbTraceRedactor.redactTextSecrets(source)
        val value = JsonPrimitive(cleaned)
        if (bytes(value) <= budget.bytes) return value
        reasons += "output_limit"
        val suffix = "\n[truncated:output_limit]"
        // 前缀只从完整脱敏后的文本中取，按 JSON 编码后的字节预算寻找边界。
        var low = 0
        var high = cleaned.codePointCount(0, cleaned.length)
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (bytes(JsonPrimitive(cleaned.substring(0, cleaned.offsetByCodePoints(0, middle)) + suffix)) <= budget.bytes) {
                low = middle
            } else {
                high = middle - 1
            }
        }
        return JsonPrimitive(cleaned.substring(0, cleaned.offsetByCodePoints(0, low)) + suffix)
    }

    fun structure(source: JsonElement): JsonElement =
        project(sanitize(source), budget.bytes, 0) ?: omit("output_limit")

    fun finish(record: JsonObject): JsonObject {
        if (budget != AdbRedactionBudget.DETAIL || bytes(record) <= budget.bytes) return record
        reasons += "record_output_limit"
        val fields = LinkedHashMap(record)
        for (key in PAYLOAD_FIELDS) {
            val current = fields[key] ?: continue
            val excess = bytes(JsonObject(fields)) - budget.bytes + 192
            if (excess <= 0) break
            val available = bytes(current) - excess
            if (bytes(current) <= 64) continue
            fields[key] = project(current, available.coerceAtLeast(64), 0)
                ?: JsonPrimitive("[omitted:record_output_limit]")
        }
        fields["truncatedReason"] = JsonPrimitive(reasons.joinToString(","))
        return JsonObject(fields)
    }

    fun omit(reason: String): JsonPrimitive {
        reasons += reason
        return JsonPrimitive("[omitted:$reason]")
    }

    private fun sanitize(value: JsonElement, field: String = ""): JsonElement {
        deadline.check()
        if (value === JsonNull) return value
        val normalized = normalize(field)
        if (normalized.endsWith("headers") && value !is JsonObject) return omitted
        return when (value) {
            is JsonObject -> {
                val keys = value.keys.map(::normalize)
                val headerName = (value["name"] as? JsonPrimitive)?.content
                if ((headerName != null && AdbTraceRedactor.isSecretKey(headerName) && "value" in keys) ||
                    (normalized.endsWith("headers") && ("names" in keys || "entries" in keys || "pairs" in keys))
                ) return omitted
                JsonObject(value.entries.mapNotNull { (key, element) ->
                    if (key.length > 160 || AdbTraceRedactor.redactTextSecrets(key) != key) {
                        reasons += "unsafe_key"
                        null
                    } else {
                        key to if (AdbTraceRedactor.isSecretKey(key)) omitted else sanitize(element, key)
                    }
                }.toMap())
            }
            is JsonArray -> JsonArray(value.map { sanitize(it, field) })
            is JsonPrimitive -> {
                val cleaned = AdbTraceRedactor.redactTextSecrets(value.content)
                when {
                    !value.isString -> if (cleaned == value.content && SensitiveDataRedactor.isJsonScalar(cleaned)) value else omitted
                    normalized.endsWith("url") || normalized.endsWith("uri") ->
                        JsonPrimitive(SensitiveDataRedactor.stripUrlSuffix(cleaned))
                    normalized.endsWith("path") && SensitiveDataRedactor.isSensitivePath(value.content) -> omitted
                    else -> JsonPrimitive(cleaned)
                }
            }
        }
    }

    private fun project(value: JsonElement, available: Int, depth: Int): JsonElement? {
        deadline.check()
        if (depth >= budget.depth && (value is JsonObject || value is JsonArray)) {
            reasons += "depth_limit"
            return shape(value, available, "depth_limit")
        }
        return when (value) {
            is JsonObject -> {
                val fields = linkedMapOf<String, JsonElement>()
                var remaining = available - 2
                val marker = "\"\$truncated\":\"output_limit\"".toByteArray().size + 1
                if (remaining < marker) return shape(value, available, "output_limit")
                for ((key, child) in value) {
                    val overhead = bytes(JsonPrimitive(key)) + 2
                    val item = project(child, remaining - overhead - marker, depth + 1)
                    if (item == null) {
                        reasons += "output_limit"
                        fields["\$truncated"] = JsonPrimitive("output_limit")
                        break
                    }
                    fields[key] = item
                    remaining -= overhead + bytes(item)
                }
                JsonObject(fields)
            }
            is JsonArray -> {
                val items = mutableListOf<JsonElement>()
                var remaining = available - 2
                val marker = JsonPrimitive("[truncated:output_limit]")
                if (remaining < bytes(marker)) return shape(value, available, "output_limit")
                for (child in value) {
                    val item = project(child, remaining - bytes(marker) - 2, depth + 1)
                    if (item == null) {
                        reasons += "output_limit"
                        items += marker
                        break
                    }
                    items += item
                    remaining -= bytes(item) + 1
                }
                JsonArray(items)
            }
            is JsonPrimitive -> value.takeIf { bytes(it) <= available } ?: shape(value, available, "output_limit")
        }
    }

    private fun shape(value: JsonElement, available: Int, why: String): JsonObject? {
        reasons += why
        val base = buildJsonObject { put("\$type", typeOf(value)); put("\$truncated", why) }
        if (bytes(base) > available) return null
        if (value !is JsonObject && value !is JsonArray) return base
        // 用相对 JSON Pointer 保存深层结构的类型，投影自身的嵌套深度保持固定。
        val paths = linkedMapOf<String, JsonElement>()
        var remaining = available - bytes(base) - 12
        fun visit(path: String, node: JsonElement) {
            deadline.check()
            val type = JsonPrimitive(typeOf(node))
            val cost = bytes(JsonPrimitive(path)) + bytes(type) + 2
            if (cost > remaining) return
            remaining -= cost
            paths[path] = type
            when (node) {
                is JsonObject -> node.forEach { (key, child) ->
                    if (remaining > 0) visit(path + "/" + key.replace("~", "~0").replace("/", "~1"), child)
                }
                is JsonArray -> node.forEachIndexed { index, child -> if (remaining > 0) visit("$path/$index", child) }
                else -> Unit
            }
        }
        when (value) {
            is JsonObject -> value.forEach { (key, child) -> visit("/" + key.replace("~", "~0").replace("/", "~1"), child) }
            is JsonArray -> value.forEachIndexed { index, child -> visit("/$index", child) }
            else -> Unit
        }
        return if (paths.isEmpty()) base else JsonObject(base + ("\$shape" to JsonObject(paths)))
    }

    private fun typeOf(value: JsonElement): String = when (value) {
        JsonNull -> "null"
        is JsonObject -> "object"
        is JsonArray -> "array"
        is JsonPrimitive -> when {
            value.isString -> "string"
            value.content == "true" || value.content == "false" -> "boolean"
            else -> "number"
        }
    }

    private fun looksLikeJsonArray(text: String): Boolean {
        val first = text.drop(1).trimStart()
        return first.firstOrNull() in JSON_ARRAY_START ||
            JSON_LITERALS.any { first.startsWith(it) && (first.getOrNull(it.length)?.let { c ->
                c.isWhitespace() || c == ',' || c == ']'
            } != false) }
    }

    private fun normalize(key: String): String = key.lowercase().replace("_", "").replace("-", "")
    private fun bytes(value: JsonElement): Int = value.toString().toByteArray().size

    private companion object {
        val omitted = JsonPrimitive(OMITTED_SECRET)
        val JSON_ARRAY_START = setOf('{', '[', '"', '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', ']')
        val JSON_LITERALS = listOf("true", "false", "null")
        val PAYLOAD_FIELDS = listOf("steps", "errorSummary", "reasoning", "result", "content", "sourceIntent", "arguments")
        fun sourceFits(source: String): Boolean =
            source != ADB_TRACE_SOURCE_OMITTED && source.length <= ADB_TRACE_SOURCE_BYTES &&
                source.toByteArray().size <= ADB_TRACE_SOURCE_BYTES
    }
}
