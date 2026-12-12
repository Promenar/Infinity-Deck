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
    val SUPPORTED_TYPES: Set<String> = linkedSetOf("text", "number", "meter", "list", "inventory", "clock")
    val SUPPORTED_OPS: Set<String> = linkedSetOf("set", "increment", "append", "remove", "clear")
    val CLOCK_STATUSES: Set<String> = linkedSetOf("ACTIVE", "TRIGGERED", "CANCELLED")
    const val MAX_FIELDS = 20
    const val MAX_TEXT = 2000
    const val MAX_ITEMS = 50
    const val MAX_ITEM_TEXT = 200
    const val MAX_TITLE = 80
    const val MAX_LABEL = 40
    const val MAX_OPERATIONS = 50
    const val MAX_UNIT = 16
    const val MAX_INVENTORY_ITEMS = 50
    const val MAX_INVENTORY_NAME = 40
    const val MAX_INVENTORY_NOTE = 80
    const val MAX_CLOCK_DEADLINE = 60
    const val MAX_CLOCK_ON_TRIGGER = 120
    internal val keyPattern = Regex("[A-Za-z][A-Za-z0-9_-]{0,39}")
    internal val maxNumber = BigDecimal("1000000000000")
    private const val MAX_INCREMENT_DIGITS = 4096
    private val numberExample = JsonPrimitive(40)
    private val meterExample = buildJsonObject { put("current", 0); put("max", 100) }
    private val listExample = JsonArray(listOf(JsonPrimitive("条目一"), JsonPrimitive("条目二")))
    private val inventoryExample = buildJsonObject { put("name", "钥匙"); put("qty", 1) }
    private val inventorySetExample = JsonArray(listOf(inventoryExample))
    private val inventoryRemoveExample = buildJsonObject { put("name", "钥匙") }
    private val defaultClock = buildJsonObject { put("current", 0); put("max", 4); put("status", "ACTIVE") }

    fun define(previous: StateBoard?, title: String, fields: List<StateField>, now: Long): StateBoard {
        require(title.isNotBlank() && title.length <= MAX_TITLE) { "title 需为 1～$MAX_TITLE 字。" }
        require(fields.size in 1..MAX_FIELDS) { "fields 需为 1～$MAX_FIELDS 个字段。" }
        require(fields.map { it.key }.distinct().size == fields.size) { "字段 key 不能重复。" }
        val old = previous?.fields?.associateBy { it.key }.orEmpty()
        val defined = fields.map { field ->
            require(keyPattern.matches(field.key)) { "key ${field.key.take(40)} 需以字母开头，仅含字母、数字、下划线、短横线，最多 40 字。" }
            require(field.label.isNotBlank() && field.label.length <= MAX_LABEL) { "${field.key} 的 label 需为 1～$MAX_LABEL 字。" }
            require(field.unit == null || field.unit.length <= MAX_UNIT && field.type in setOf("number", "meter")) {
                "${field.key} 的单位仅用于 number 和 meter，最多 $MAX_UNIT 字。"
            }
            val existing = old[field.key]
            require(existing == null || existing.type == field.type) { "${field.key} 已为 ${existing?.type} 类型；改变类型请使用新的 key。" }
            val value = normalizedValue(field.type, existing?.value ?: field.value.takeUnless { it == JsonNull } ?: defaultValue(field.type))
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
                val input = operation.value
                val value = when (operation.op) {
                    "set" -> normalizedValue(field.type, input)
                    "increment" -> when (field.type) {
                        "number" -> increment(field.value, input).also { validateValue("number", it) }
                        "meter" -> {
                            val meter = field.value.jsonObject
                            val current = increment(meter.getValue("current"), input)
                            normalizedValue("meter", JsonObject(meter + ("current" to current)))
                        }
                        "clock" -> {
                            val clock = normalizeClock(field.value)
                            withNumericValue("clock", clock, addDecimals(numericValue("clock", clock), decimal(input)))
                        }
                        else -> throw IllegalArgumentException("仅 number、meter 和 clock 支持 increment。")
                    }
                    "append", "remove" -> when (field.type) {
                        "inventory" -> editInventory(field.value, input, operation.op)
                        "list" -> {
                            val items = normalizedValue("list", input).jsonArray
                            val old = field.value.jsonArray
                            val next = if (operation.op == "append") old + items else old.filterNot { it in items }
                            normalizedValue("list", JsonArray(next))
                        }
                        else -> throw IllegalArgumentException("仅 list 和 inventory 支持 ${operation.op}。")
                    }
                    "clear" -> when (field.type) {
                        "meter" -> normalizedValue("meter", JsonObject(field.value.jsonObject + ("current" to JsonPrimitive(0))))
                        "clock" -> JsonObject(normalizeClock(field.value) + mapOf("current" to JsonPrimitive(0), "status" to JsonPrimitive("ACTIVE")))
                        else -> defaultValue(field.type)
                    }
                    else -> throw IllegalArgumentException("op 仅支持 ${SUPPORTED_OPS.joinToString("、")}。")
                }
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
        normalizedValue(type, value)
    }

    internal fun normalizedValue(type: String, value: JsonElement): JsonElement {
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
                val items = if (value is JsonPrimitive && value.isString) JsonArray(listOf(value)) else value
                if (items !is JsonArray || items.size > MAX_ITEMS) {
                    throw StateInputException("", "须为最多 $MAX_ITEMS 项的字符串数组", value.inputType(), listExample)
                }
                items.forEachIndexed { index, item ->
                    if (item !is JsonPrimitive || !item.isString || item.content.isBlank() || item.content.length > MAX_ITEM_TEXT) {
                        val path = if (value is JsonArray) "/$index" else ""
                        throw StateInputException(path, "每项须为非空白字符串且最多 $MAX_ITEM_TEXT 字", item.inputType(), listExample)
                    }
                }
                return items
            }
            "inventory" -> return normalizeInventory(value)
            "clock" -> return normalizeClock(value)
            else -> throw IllegalArgumentException("type 仅支持 ${SUPPORTED_TYPES.joinToString("、")}。")
        }
        return value
    }

    private data class InventoryInput(val name: String, val quantity: JsonPrimitive?, val note: String?) {
        fun toJson() = buildJsonObject {
            put("name", name)
            put("qty", requireNotNull(quantity))
            note?.let { put("note", it) }
        }
    }

    private fun normalizeInventory(value: JsonElement): JsonArray {
        if (value !is JsonArray || value.size > MAX_INVENTORY_ITEMS) inventoryCapacity(value)
        val names = hashSetOf<String>()
        return JsonArray(value.mapIndexed { index, item ->
            val parsed = inventoryInput(item, removing = false, path = "/$index")
            if (!names.add(parsed.name)) {
                throw StateInputException("/$index/name", "库存物品名称不能重复", "string", inventorySetExample)
            }
            parsed.toJson()
        })
    }

    internal fun validateInventoryOperation(op: String, value: JsonElement) {
        inventoryBatch(value, removing = op == "remove")
    }

    private fun inventoryBatch(value: JsonElement, removing: Boolean): List<InventoryInput> =
        if (value is JsonArray) value.mapIndexed { index, item -> inventoryInput(item, removing, "/$index") }
        else listOf(inventoryInput(value, removing, ""))

    private fun inventoryInput(value: JsonElement, removing: Boolean, path: String): InventoryInput {
        val example = if (removing) inventoryRemoveExample else inventoryExample
        if (removing && value is JsonPrimitive && value.isString) {
            return InventoryInput(inventoryName(value, path, JsonPrimitive("钥匙")), null, null)
        }
        val keys = if (removing) setOf("name", "qty") else setOf("name", "qty", "note")
        val item = objectWithKeys(value, keys, path, example)
        val name = inventoryName(item["name"], "$path/name", example)
        val quantity = item["qty"]
        val parsedQuantity = if (removing && (quantity == null || quantity == JsonNull)) null else {
            if (decimal(quantity, "$path/qty", example).signum() <= 0) {
                throw StateInputException("$path/qty", "数量须大于 0", quantity.inputType(), example)
            }
            quantity as JsonPrimitive
        }
        val note = optionalText(item["note"], "$path/note", MAX_INVENTORY_NOTE, example)
        return InventoryInput(name, parsedQuantity, note)
    }

    private fun inventoryName(value: JsonElement?, path: String, example: JsonElement): String {
        val name = stringValue(value)?.trim()
        if (name.isNullOrEmpty() || name.length > MAX_INVENTORY_NAME) {
            throw StateInputException(path, "名称去除首尾空白后须为 1～$MAX_INVENTORY_NAME 字", value.inputType(), example)
        }
        return name
    }

    private fun inventoryCapacity(value: JsonElement): Nothing = throw StateInputException(
        "", "库存须为最多 $MAX_INVENTORY_ITEMS 项的数组", value.inputType(), inventorySetExample,
    )

    private fun editInventory(before: JsonElement, input: JsonElement, op: String): JsonArray {
        val removing = op == "remove"
        val batch = inventoryBatch(input, removing)
        val items = normalizeInventory(before).associateByTo(linkedMapOf()) { it.jsonObject.getValue("name").jsonPrimitive.content }
        batch.forEachIndexed { index, item ->
            val previous = items[item.name]?.jsonObject
            if (previous == null) {
                if (!removing) items[item.name] = item.toJson()
                return@forEachIndexed
            }
            val previousQty = decimal(previous["qty"])
            val quantity = item.quantity
            val nextQty = try {
                val delta = quantity?.let(::decimal)
                when {
                    !removing -> addDecimals(previousQty, requireNotNull(delta))
                    delta == null || delta >= previousQty -> BigDecimal.ZERO
                    else -> addDecimals(previousQty, delta.negate())
                }
            } catch (error: StateInputException) {
                val path = if (input is JsonArray) "/$index/qty" else "/qty"
                throw StateInputException(path, error.reason, quantity.inputType(), inventoryExample)
            }
            if (nextQty > maxNumber) {
                val path = if (input is JsonArray) "/$index/qty" else "/qty"
                throw StateInputException(path, "累加后数量不得超过 10^12", quantity.inputType(), inventoryExample)
            }
            if (nextQty.signum() == 0) {
                items.remove(item.name)
            } else {
                val note = item.note ?: stringValue(previous["note"])
                items[item.name] = item.copy(quantity = decimalJson(nextQty), note = note).toJson()
            }
        }
        if (items.size > MAX_INVENTORY_ITEMS) inventoryCapacity(input)
        return JsonArray(items.values.toList())
    }

    private fun normalizeClock(value: JsonElement): JsonObject {
        val clock = objectWithKeys(value, defaultClock.keys + setOf("deadline", "on_trigger"), "", defaultClock)
        val current = decimal(clock["current"], "/current", defaultClock)
        val max = decimal(clock["max"], "/max", defaultClock)
        if (max.signum() <= 0) {
            throw StateInputException("/max", "时钟上限须大于 0", clock["max"].inputType(), defaultClock)
        }
        if (current.signum() < 0 || current > max) {
            throw StateInputException("/current", "时钟当前值须在 0 与 max 之间", clock["current"].inputType(), defaultClock)
        }
        val statusValue = clock["status"]
        val status = stringValue(statusValue)
        if (statusValue != null && statusValue != JsonNull && (status == null || status !in CLOCK_STATUSES)) {
            throw StateInputException("/status", "时钟状态须为 ${CLOCK_STATUSES.joinToString("、")}", statusValue.inputType(), defaultClock)
        }
        val deadline = optionalText(clock["deadline"], "/deadline", MAX_CLOCK_DEADLINE, defaultClock)
        val onTrigger = optionalText(clock["on_trigger"], "/on_trigger", MAX_CLOCK_ON_TRIGGER, defaultClock)
        return buildJsonObject {
            put("current", clock.getValue("current"))
            put("max", clock.getValue("max"))
            put("status", when (status) {
                null, "ACTIVE" -> clockStatus(current, max)
                else -> status
            })
            deadline?.let { put("deadline", it) }
            onTrigger?.let { put("on_trigger", it) }
        }
    }

    internal fun numericValue(type: String, value: JsonElement): BigDecimal = when (type) {
        "number" -> decimal(value)
        "meter", "clock" -> decimal(normalizedValue(type, value).jsonObject.getValue("current"))
        else -> throw IllegalArgumentException("字段须为 number、meter 或 clock。")
    }

    internal fun withNumericValue(type: String, old: JsonElement, value: BigDecimal): JsonElement {
        if (type == "number") return if (decimal(old).compareTo(value) == 0) old else decimalJson(value)
        val objectValue = normalizedValue(type, old).jsonObject
        val before = decimal(objectValue["current"])
        val max = decimal(objectValue["max"])
        val next = value.coerceIn(BigDecimal.ZERO, max)
        val current = if (before.compareTo(next) == 0) objectValue.getValue("current") else decimalJson(next)
        if (type == "meter") return JsonObject(objectValue + ("current" to current))
        val status = if (objectValue["status"] == JsonPrimitive("CANCELLED")) "CANCELLED" else clockStatus(next, max)
        return JsonObject(objectValue + mapOf("current" to current, "status" to JsonPrimitive(status)))
    }

    private fun clockStatus(current: BigDecimal, max: BigDecimal) = if (current >= max) "TRIGGERED" else "ACTIVE"

    private fun objectWithKeys(value: JsonElement, keys: Set<String>, path: String, example: JsonObject): JsonObject {
        if (value !is JsonObject) throw StateInputException(path, "须为 JSON 对象", value.inputType(), example)
        val unknown = value.keys.firstOrNull { it !in keys }
        if (unknown != null) {
            val escaped = unknown.replace("~", "~0").replace("/", "~1")
            throw StateInputException("$path/$escaped", "仅允许字段 ${keys.joinToString("、")}", value[unknown].inputType(), example)
        }
        return value
    }

    private fun stringValue(value: JsonElement?): String? =
        (value as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun optionalText(value: JsonElement?, path: String, limit: Int, example: JsonElement): String? {
        if (value == null || value == JsonNull) return null
        val text = stringValue(value)
        if (text == null || text.length > limit) {
            throw StateInputException(path, "须为最多 $limit 字的字符串", value.inputType(), example)
        }
        return text.takeUnless(String::isBlank)
    }

    private fun increment(value: JsonElement, input: JsonElement): JsonElement {
        val delta = decimal(input)
        if (delta.signum() == 0) return value
        return decimalJson(addDecimals(decimal(value), delta))
    }

    internal fun addDecimals(first: BigDecimal, second: BigDecimal): BigDecimal {
        if (maxOf(first.precision(), second.precision()) > MAX_INCREMENT_DIGITS) precisionLimit()
        val left = first.stripTrailingZeros()
        val right = second.stripTrailingZeros()
        val sum = when {
            left.signum() == 0 -> right
            right.signum() == 0 -> left
            else -> {
                // 同时限制指数对齐的成本与多次增量后的累计位数。
                if (kotlin.math.abs(left.scale().toLong() - right.scale()) > MAX_INCREMENT_DIGITS) precisionLimit()
                (left + right).stripTrailingZeros()
            }
        }
        if (sum.precision() > MAX_INCREMENT_DIGITS) precisionLimit()
        return sum
    }

    internal fun multiplyDecimals(first: BigDecimal, second: BigDecimal): BigDecimal {
        if (first.signum() == 0 || second.signum() == 0) return BigDecimal.ZERO
        if (maxOf(first.precision(), second.precision()) > MAX_INCREMENT_DIGITS) precisionLimit()
        val product = first.multiply(second).stripTrailingZeros()
        if (product.precision() > MAX_INCREMENT_DIGITS) precisionLimit()
        return product
    }

    internal fun decimalJson(number: BigDecimal): JsonPrimitive {
        val value = number.stripTrailingZeros()
        val encoded = if (value.scale() <= MAX_INCREMENT_DIGITS) value.toPlainString() else value.toString()
        return Json.parseToJsonElement(encoded).jsonPrimitive
    }

    private fun precisionLimit(): Nothing = throw StateInputException(
        "", "增量运算超出精度上限，请直接设定目标值", "number", numberExample,
    )

    private fun decimal(value: JsonElement?, path: String = "", example: JsonElement = numberExample): BigDecimal {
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
        "list", "inventory" -> JsonArray(emptyList())
        "clock" -> defaultClock
        else -> throw IllegalArgumentException("type 仅支持 ${SUPPORTED_TYPES.joinToString("、")}。")
    }
}
