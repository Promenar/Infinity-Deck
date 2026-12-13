package com.promenar.infinity.data.generation

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

internal data class GenerationDsmlCall(val toolName: String, val args: Map<String, Any>)

private const val OPEN = "<\uff5c\uff5cDSML\uff5c\uff5ctool_calls>"
private const val CLOSE = "</\uff5c\uff5cDSML\uff5c\uff5ctool_calls>"

private val DSML_INVOKE = Regex(
    """<\uff5c\uff5cDSML\uff5c\uff5cinvoke\s+name="([^"]+)">([\s\S]*?)</\uff5c\uff5cDSML\uff5c\uff5cinvoke>"""
)
private val DSML_PARAM = Regex(
    """<\uff5c\uff5cDSML\uff5c\uff5cparameter\s+name="([^"]+)"(?:\s+string="(true|false)")?>([\s\S]*?)</\uff5c\uff5cDSML\uff5c\uff5cparameter>"""
)

/** 从已完整收集的模型正文中提取 DSML 工具调用。 */
internal fun generationDsmlCalls(content: String): List<GenerationDsmlCall> = buildList {
    var cursor = 0
    repeat(100) {
        val start = content.indexOf(OPEN, cursor).takeIf { it >= 0 }?.plus(OPEN.length) ?: return@buildList
        val end = content.indexOf(CLOSE, start).takeIf { it >= 0 } ?: return@buildList
        DSML_INVOKE.findAll(content.substring(start, end)).forEach { invoke ->
            val args = buildMap<String, Any> {
                DSML_PARAM.findAll(invoke.groupValues[2]).forEach { parameter ->
                    val raw = parameter.groupValues[3]
                    put(parameter.groupValues[1], if (parameter.groupValues[2] == "false") {
                        runCatching { Json.decodeFromString<JsonElement>(raw) }.getOrNull() ?: raw
                    } else raw)
                }
            }
            add(GenerationDsmlCall(invoke.groupValues[1], args))
        }
        cursor = end + CLOSE.length
    }
}
