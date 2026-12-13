package com.promenar.infinity.data.state

import kotlinx.serialization.json.*

internal val jsonNumberPattern = Regex("""-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")

internal fun JsonElement?.inputType(): String = when (this) {
    null -> "missing"
    JsonNull -> "null"
    is JsonObject -> "object"
    is JsonArray -> "array"
    is JsonPrimitive -> when {
        isString -> "string"
        booleanOrNull != null -> "boolean"
        else -> "number"
    }
}

/** 说明与示例只由校验器生成，字段值的路径由调用入口补全。 */
internal class StateInputException(
    val path: String,
    val reason: String,
    val receivedType: String,
    val example: JsonElement,
    val code: String = "INVALID_STATE_VALUE",
) : IllegalArgumentException(reason) {
    fun at(prefix: String) = StateInputException(prefix + path, reason, receivedType, example, code)

    fun toIssue(arguments: JsonObject? = null) = buildJsonObject {
        put("code", code)
        put("path", path)
        put("reason", reason)
        put("received_type", if (arguments == null) receivedType else arguments.inputAt(path).inputType())
        put("example", example)
    }
}

internal fun JsonElement.inputAt(path: String): JsonElement? {
    if (path.isEmpty()) return this
    return path.removePrefix("/").split('/').fold(this as JsonElement?) { parent, token ->
        val key = token.replace("~1", "/").replace("~0", "~")
        when (parent) {
            is JsonObject -> parent[key]
            is JsonArray -> key.toIntOrNull()?.let(parent::getOrNull)
            else -> null
        }
    }
}

internal object StateValueNormalizer {
    fun definition(field: StateField): StateField = field.copy(
        unit = field.unit?.takeUnless(String::isBlank),
        value = if (field.value == JsonNull) JsonNull else normalize(field.type, field.value, defining = true),
    )

    fun operation(type: String, operation: StateOperation): StateOperation {
        val valueType = when (operation.op) {
            "set" -> type
            "increment" -> if (type in setOf("meter", "number", "clock")) "number" else return operation
            "append", "remove" -> if (type == "list" || type == "inventory") type else return operation
            else -> return operation
        }
        return operation.copy(value = normalize(valueType, operation.value, op = operation.op))
    }

    private fun normalize(type: String, input: JsonElement, defining: Boolean = false, op: String = "set"): JsonElement {
        val value = when (type) {
            "number" -> jsonNumber(input)
            "meter", "clock" -> convertObjectNumbers(input, setOf("current", "max"))
            "inventory" -> if (input is JsonArray) JsonArray(input.map { convertObjectNumbers(it, setOf("qty")) })
                else convertObjectNumbers(input, setOf("qty"))
            "list" -> when {
                defining && input == JsonPrimitive("") -> JsonArray(emptyList())
                input is JsonObject && input.keys == setOf("item") && input["item"] is JsonArray ->
                    input.getValue("item")
                else -> input
            }
            else -> input
        }
        try {
            when {
                type == "inventory" && op != "set" -> StateBoardEngine.validateInventoryOperation(op, value)
                type == "inventory" || type == "clock" -> return StateBoardEngine.normalizedValue(type, value)
                else -> StateBoardEngine.validateValue(type, value)
            }
        } catch (rejected: StateInputException) {
            val path = if (type == "list" && input is JsonObject && value is JsonArray) {
                "/item" + rejected.path
            } else rejected.path
            throw StateInputException(path, rejected.reason, input.inputAt(path).inputType(), rejected.example, rejected.code)
        }
        return value
    }

    private fun convertObjectNumbers(value: JsonElement, keys: Set<String>): JsonElement =
        if (value is JsonObject) JsonObject(value.mapValues { (key, item) -> if (key in keys) jsonNumber(item) else item })
        else value

    private fun jsonNumber(value: JsonElement): JsonElement =
        if (value is JsonPrimitive && value.isString && jsonNumberPattern.matches(value.content)) {
            // 保留完整十进制字面量。领域校验会检查数值范围。
            Json.parseToJsonElement(value.content)
        } else value
}
