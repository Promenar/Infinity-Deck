package com.promenar.infinity.data.state

import java.math.BigDecimal
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class StateField(
    val key: String,
    val label: String,
    val type: String,
    val value: JsonElement = JsonNull,
    val unit: String? = null,
    val updatedAt: Long = 0,
)

@Serializable
data class StateBoard(val title: String, val fields: List<StateField>, val manualKeys: List<String> = emptyList(), val manualRevisions: Map<String, Long> = emptyMap())

@Serializable
data class StateOperation(val key: String, val op: String, val value: JsonElement = JsonNull)

@Serializable
data class StateChange(val key: String, val label: String, val before: JsonElement, val after: JsonElement)

data class StateMutation(val board: StateBoard, val changes: List<StateChange>)

data class StateBoardSnapshot(val revision: Long, val board: StateBoard?)

object StateBoardEngine {
    const val MAX_FIELDS = 20
    const val MAX_TEXT = 2000
    const val MAX_ITEMS = 50
    const val MAX_ITEM_TEXT = 200
    const val MAX_TITLE = 80
    const val MAX_LABEL = 40
    const val MAX_OPERATIONS = 50
    internal val keyPattern = Regex("[A-Za-z][A-Za-z0-9_-]{0,39}")
    private val maxNumber = BigDecimal("1000000000000")
    private const val MAX_INCREMENT_DIGITS = 4096
    private val numberExample = JsonPrimitive(40)
    private val meterExample = buildJsonObject { put("current", 0); put("max", 100) }
    private val listExample = JsonArray(listOf(JsonPrimitive("条目一"), JsonPrimitive("条目二")))

    fun define(previous: StateBoard?, title: String, fields: List<StateField>, now: Long): StateBoard {
        require(title.isNotBlank() && title.length <= MAX_TITLE) { "title 需为 1～$MAX_TITLE 字。" }
        require(fields.size in 1..MAX_FIELDS) { "fields 需为 1～$MAX_FIELDS 个字段。" }
        require(fields.map { it.key }.distinct().size == fields.size) { "字段 key 不能重复。" }
        val old = previous?.fields?.associateBy { it.key }.orEmpty()
        val defined = fields.map { field ->
            require(keyPattern.matches(field.key)) { "key ${field.key.take(40)} 需以字母开头，仅含字母、数字、下划线、短横线，最多 40 字。" }
            require(field.label.isNotBlank() && field.label.length <= MAX_LABEL) { "${field.key} 的 label 需为 1～$MAX_LABEL 字。" }
            require(field.unit == null || field.unit.length <= 16 && field.type in setOf("number", "meter")) { "${field.key} 的单位仅用于 number/meter，最多 16 字。" }
            val existing = old[field.key]
            require(existing == null || existing.type == field.type) { "${field.key} 已为 ${existing?.type} 类型；改变类型请使用新的 key。" }
            val value = normalizeValue(field.type, existing?.value ?: field.value.takeUnless { it == JsonNull } ?: defaultValue(field.type))
            validateValue(field.type, value)
            field.copy(value = value, updatedAt = existing?.updatedAt ?: now)
        }
        val manualKeys = previous?.manualKeys.orEmpty().filter { key -> defined.any { it.key == key } }
        return StateBoard(title, defined, manualKeys, previous?.manualRevisions.orEmpty().filterKeys { it in manualKeys })
    }

    fun update(board: StateBoard, operations: List<StateOperation>, now: Long, user: Boolean = false): StateMutation {
        require(operations.size in 1..MAX_OPERATIONS) { "operations 需为 1～$MAX_OPERATIONS 项。" }
        val fields = board.fields.toMutableList()
        operations.forEachIndexed { operationIndex, operation ->
            val index = fields.indexOfFirst { it.key == operation.key }
            if (index < 0) {
                throw StateInputException("/operations/$operationIndex/key", "先用 state_get 核对字段 key",
                    "string", JsonPrimitive("progress"), code = "INVALID_ARGUMENT")
            }
            try {
                val field = fields[index]
                val value = when (operation.op) {
                    "set" -> normalizeValue(field.type, operation.value)
                    "increment" -> when (field.type) {
                        "number" -> increment(field.value, operation.value)
                        "meter" -> {
                            val meter = field.value.jsonObject
                            val current = increment(meter.getValue("current"), operation.value)
                            JsonObject(meter + ("current" to current))
                        }
                        else -> throw IllegalArgumentException("仅 number 和 meter 支持 increment")
                    }
                    "append", "remove" -> {
                        require(field.type == "list") { "${field.key} 仅 list 支持 ${operation.op}。" }
                        val items = normalizeValue("list", operation.value)
                        validateValue("list", items)
                        JsonArray(if (operation.op == "append") field.value.jsonArray + items.jsonArray else field.value.jsonArray.filterNot { it in items.jsonArray })
                    }
                    "clear" -> if (field.type == "meter") JsonObject(field.value.jsonObject + ("current" to JsonPrimitive(0))) else defaultValue(field.type)
                    else -> throw IllegalArgumentException("op 仅支持 set、increment、append、remove、clear。")
                }
                validateValue(field.type, value)
                fields[index] = field.copy(value = value, updatedAt = if (value != field.value) now else field.updatedAt)
            } catch (rejected: StateInputException) {
                val path = "/operations/$operationIndex/value"
                if (operation.op == "increment") {
                    throw StateInputException(path, rejected.reason, operation.value.inputType(),
                        numberExample, rejected.code)
                }
                throw rejected.at(path)
            }
        }
        val changes = fields.mapNotNull { after ->
            val before = board.fields.first { it.key == after.key }
            if (before.value == after.value) null else StateChange(after.key, after.label, before.value, after.value)
        }
        val manual = if (user) (board.manualKeys + changes.map { it.key }).distinct() else board.manualKeys.filterNot { key -> operations.any { it.key == key } }
        return StateMutation(board.copy(fields = fields, manualKeys = manual, manualRevisions = board.manualRevisions.filterKeys { it in manual }), changes)
    }

    fun validateValue(type: String, value: JsonElement) {
        when (type) {
            "text" -> if (value !is JsonPrimitive || !value.isString || value.content.length > MAX_TEXT) {
                throw StateInputException("", "须为最多 $MAX_TEXT 字的字符串", value.inputType(), JsonPrimitive("线索"))
            }
            "number" -> decimal(value)
            "meter" -> {
                if (value !is JsonObject || value.keys != meterExample.keys) {
                    throw StateInputException("", "须为仅含 current 和 max 的对象", value.inputType(), meterExample)
                }
                val current = decimal(value.getValue("current"), "/current", meterExample)
                val max = decimal(value.getValue("max"), "/max", meterExample)
                if (max.signum() <= 0) {
                    throw StateInputException("/max", "上限须大于 0", value["max"].inputType(), meterExample)
                }
                if (current.signum() < 0 || current > max) {
                    throw StateInputException("/current", "当前值须在 0 与 max 之间", value["current"].inputType(), meterExample)
                }
            }
            "list" -> {
                val items = normalizeValue(type, value)
                if (items !is JsonArray || items.size > MAX_ITEMS) {
                    throw StateInputException("", "须为最多 $MAX_ITEMS 项的字符串数组", value.inputType(), listExample)
                }
                items.forEachIndexed { index, item ->
                    if (item !is JsonPrimitive || !item.isString || item.content.isBlank() || item.content.length > MAX_ITEM_TEXT) {
                        val path = if (value is JsonArray) "/$index" else ""
                        throw StateInputException(path, "每项须为非空白字符串且最多 $MAX_ITEM_TEXT 字", item.inputType(), listExample)
                    }
                }
            }
            else -> throw IllegalArgumentException("type 仅支持 text、number、meter、list。")
        }
    }

    private fun normalizeValue(type: String, value: JsonElement): JsonElement =
        if (type == "list" && value is JsonPrimitive && value.isString) JsonArray(listOf(value)) else value

    private fun increment(value: JsonElement, input: JsonElement): JsonElement {
        val delta = decimal(input)
        if (delta.signum() == 0) return value
        val current = decimal(value)
        fun precisionLimit(): Nothing = throw StateInputException(
            "", "增量运算超出精度上限，请直接设定目标值", input.inputType(), numberExample,
        )
        if (maxOf(current.precision(), delta.precision()) > MAX_INCREMENT_DIGITS) precisionLimit()

        val left = current.stripTrailingZeros()
        val right = delta.stripTrailingZeros()
        val sum = if (left.signum() == 0) right else {
            // 同时限制指数对齐的成本与多次增量后的累计位数。
            if (kotlin.math.abs(left.scale().toLong() - right.scale()) > MAX_INCREMENT_DIGITS) precisionLimit()
            (left + right).stripTrailingZeros()
        }
        if (sum.precision() > MAX_INCREMENT_DIGITS) precisionLimit()
        val encoded = if (sum.scale() <= MAX_INCREMENT_DIGITS) sum.toPlainString() else sum.toString()
        return Json.parseToJsonElement(encoded)
    }

    private fun decimal(value: JsonElement, path: String = "", example: JsonElement = numberExample): BigDecimal {
        val number = (value as? JsonPrimitive)
            ?.takeIf { !it.isString && jsonNumberPattern.matches(it.content) }
            ?.content?.toBigDecimalOrNull()
        if (number == null || number.abs() > maxNumber) {
            throw StateInputException(path, "须为有限 JSON 数值且绝对值不超过 10^12", value.inputType(), example)
        }
        return number
    }

    private fun defaultValue(type: String): JsonElement = when (type) {
        "text" -> JsonPrimitive("")
        "number" -> JsonPrimitive(0)
        "meter" -> buildJsonObject { put("current", 0); put("max", 100) }
        "list" -> JsonArray(emptyList())
        else -> throw IllegalArgumentException("type 仅支持 text、number、meter、list。")
    }
}
