package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.domain.ask.AskUserOption
import com.promenar.infinity.domain.ask.AskUserQuestion
import com.promenar.infinity.domain.ask.AskUserRequest
import com.promenar.infinity.domain.tool.interactiveWait
import kotlinx.serialization.json.*

internal sealed interface AskUserDecode {
    data class Valid(val request: AskUserRequest) : AskUserDecode
    data class Invalid(val message: String) : AskUserDecode
}

internal object AskUserProtocol {
    fun failure(error: String, message: String, suggestion: String = "请按工具定义修正后重试。") = buildJsonObject {
        put("status", "error")
        put("error", error)
        put("message", message)
        put("suggestion", suggestion)
    }.toString()

    fun unavailable() = failure("ASK_USER_UNAVAILABLE", "当前运行无法向用户提问。",
        "请按合理默认继续，并在回答中说明采用的假设。")

    fun decode(arguments: String): AskUserDecode = try {
        val root = Json.parseToJsonElement(arguments) as? JsonObject
            ?: throw IllegalArgumentException("参数根节点必须是 JSON object")
        fun JsonObject.fields(allowed: Set<String>, path: String) {
            require(keys.all { it in allowed }) { "$path 含未声明的字段" }
        }
        fun JsonObject.text(key: String, path: String, optional: Boolean = false): String {
            val value = get(key) ?: if (optional) return "" else throw IllegalArgumentException("$path.$key 为必填字符串")
            require(value is JsonPrimitive && value.isString) { "$path.$key 必须是字符串" }
            require(!optional || value.content.isNotBlank()) { "$path.$key 不得为空白" }
            return value.content
        }
        root.fields(setOf("questions", "wait"), "参数")
        val questions = root["questions"] as? JsonArray ?: throw IllegalArgumentException("questions 必须是数组")
        val request = AskUserRequest(questions.mapIndexed { index, element ->
            val path = "questions[$index]"
            val question = element as? JsonObject ?: throw IllegalArgumentException("$path 必须是对象")
            question.fields(setOf("header", "question", "multiSelect", "options"), path)
            val multi = question["multiSelect"]?.let {
                require(it is JsonPrimitive && !it.isString && it.booleanOrNull != null) { "$path.multiSelect 必须是布尔值" }
                it.boolean
            } ?: false
            val options = question["options"] as? JsonArray ?: throw IllegalArgumentException("$path.options 必须是数组")
            AskUserQuestion(question.text("header", path), question.text("question", path), multi,
                options.mapIndexed { optionIndex, option ->
                    val optionPath = "$path.options[$optionIndex]"
                    val obj = option as? JsonObject ?: throw IllegalArgumentException("$optionPath 必须是对象")
                    obj.fields(setOf("label", "description"), optionPath)
                    AskUserOption(obj.text("label", optionPath), obj.text("description", optionPath, optional = true))
                })
        }, wait = root.interactiveWait())
        AskUserValidation.request(request)?.let { AskUserDecode.Invalid(it) } ?: AskUserDecode.Valid(request)
    } catch (error: IllegalArgumentException) {
        // JSON 解析异常可能包含参数原文，只返回校验器自己生成的字段路径。
        AskUserDecode.Invalid(if (error is kotlinx.serialization.SerializationException) "参数必须是合法 JSON" else error.message ?: "参数不合法")
    }
}
