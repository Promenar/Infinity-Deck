package com.promenar.infinity.data.remote.protocol

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readUTF8LineTo

internal sealed interface ProtocolStreamFrame {
    data class Data(val value: String, val eventName: String = "message") : ProtocolStreamFrame
    data object Html : ProtocolStreamFrame
}

/** 按空行交付完整的 SSE 事件，流结束时交付末尾已接收到的事件载荷（若载荷被截断将由协议解析器报错）。 */
internal class ProtocolStreamReader(
    private val channel: ByteReadChannel,
    private val allowJsonLines: Boolean = false,
) {
    private val line = StringBuilder()
    private var firstLine = true
    private var jsonLines = false
    private var sawSseField = false

    suspend fun next(): ProtocolStreamFrame? {
        val data = StringBuilder()
        var eventName = ""
        while (!channel.isClosedForRead) {
            line.clear()
            if (!channel.readUTF8LineTo(line, 1_048_576)) break
            val raw = line.toString().let { if (firstLine) it.removePrefix("\uFEFF") else it }
            firstLine = false
            if (raw.isEmpty()) {
                if (data.isNotEmpty()) {
                    data.setLength(data.length - 1)
                    return ProtocolStreamFrame.Data(data.toString(), eventName.ifEmpty { "message" })
                }
                eventName = ""
                continue
            }
            val trimmed = raw.trimStart()
            if (trimmed.startsWith('<')) return ProtocolStreamFrame.Html

            if (allowJsonLines && !sawSseField && (jsonLines || trimmed.startsWith('[') || trimmed.startsWith('{'))) {
                jsonLines = true
                val value = trimmed.trimEnd().removeSuffix(",")
                if (value.isNotEmpty() && value != "[" && value != "]" && value != "[DONE]") {
                    return ProtocolStreamFrame.Data(value)
                }
                continue
            }

            val separator = raw.indexOf(':')
            val field = if (separator < 0) raw else raw.substring(0, separator)
            val value = if (separator < 0) "" else raw.substring(separator + 1).removePrefix(" ")
            when (field) {
                "data" -> data.append(value).append('\n')
                "event" -> eventName = value
                "id", "retry", "" -> Unit
                else -> continue
            }
            sawSseField = true
        }
        if (data.isNotEmpty()) {
            data.setLength(data.length - 1)
            return ProtocolStreamFrame.Data(data.toString(), eventName.ifEmpty { "message" })
        }
        return null
    }
}
