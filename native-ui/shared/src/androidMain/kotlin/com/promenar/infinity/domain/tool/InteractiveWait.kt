package com.promenar.infinity.domain.tool

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** 三个交互工具共用严格的 wait 语义，字符串和 null 都不是布尔值。 */
internal fun JsonObject.interactiveWait(): Boolean {
    val value = get("wait") ?: return true
    return (value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
        ?: throw IllegalArgumentException("wait 必须是布尔值")
}

/** 只有显式布尔 false 才脱离阻塞批次，其余参数仍交给原工具协议校验。 */
internal fun hasAsyncInteractiveWait(arguments: String): Boolean =
    runCatching { (Json.parseToJsonElement(arguments) as? JsonObject)?.interactiveWait() == false }.getOrDefault(false)
