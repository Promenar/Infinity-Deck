package com.promenar.infinity.data.story.lore

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import kotlinx.serialization.json.*

/** 外部角色卡和世界书共用的严格 JSON 边界。 */
internal object StoryJson {
    const val MAX_BYTES = 1 shl 20
    private const val MAX_DEPTH = 48

    fun decode(text: String): JsonElement {
        checkSize(text)
        return Reader(text).read()
    }

    fun decodeUtf8(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        throw IllegalArgumentException("文本不是有效的 UTF-8。")
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    fun encode(value: JsonElement): String {
        checkDepth(value, 0)
        val output = BoundedOutput()
        Json.encodeToStream(JsonElement.serializer(), value, output)
        return decodeUtf8(output.toByteArray()).also { Reader(it).read() }
    }

    private class BoundedOutput : ByteArrayOutputStream() {
        override fun write(value: Int) {
            checkCapacity(1)
            super.write(value)
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            checkCapacity(length)
            super.write(bytes, offset, length)
        }

        private fun checkCapacity(additional: Int) {
            require(additional <= MAX_BYTES - size()) { "JSON 大小超过 1 MiB。" }
        }
    }

    private fun checkSize(text: String) {
        require(text.length <= MAX_BYTES && text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) {
            "JSON 大小超过 1 MiB。"
        }
    }

    private fun checkDepth(value: JsonElement, depth: Int) {
        when (value) {
            is JsonObject -> {
                require(depth < MAX_DEPTH) { "JSON 嵌套深度超过 48。" }
                value.values.forEach { checkDepth(it, depth + 1) }
            }
            is JsonArray -> {
                require(depth < MAX_DEPTH) { "JSON 嵌套深度超过 48。" }
                value.forEach { checkDepth(it, depth + 1) }
            }
            else -> Unit
        }
    }

    private class Reader(private val text: String) {
        private var index = 0

        fun read(): JsonElement {
            val result = value(0)
            skipSpace()
            require(index == text.length) { "JSON 末尾存在多余数据。" }
            return result
        }

        private fun value(depth: Int): JsonElement {
            skipSpace()
            return when (text.getOrNull(index)) {
                '{' -> {
                    checkNesting(depth)
                    index++
                    readObject(depth)
                }
                '[' -> {
                    checkNesting(depth)
                    index++
                    readArray(depth)
                }
                '"' -> JsonPrimitive(readString())
                't' -> literal("true", JsonPrimitive(true))
                'f' -> literal("false", JsonPrimitive(false))
                'n' -> literal("null", JsonNull)
                '-', in '0'..'9' -> number()
                else -> invalid()
            }
        }

        private fun checkNesting(depth: Int) {
            require(depth < MAX_DEPTH) { "JSON 嵌套深度超过 48。" }
        }

        private fun readObject(depth: Int): JsonObject {
            val fields = linkedMapOf<String, JsonElement>()
            if (take('}')) return JsonObject(fields)
            do {
                skipSpace()
                if (text.getOrNull(index) != '"') invalid()
                val key = readString()
                require(key !in fields) { "JSON 对象存在重复字段。" }
                if (!take(':')) invalid()
                fields[key] = value(depth + 1)
            } while (take(','))
            if (!take('}')) invalid()
            return JsonObject(fields)
        }

        private fun readArray(depth: Int): JsonArray {
            val elements = mutableListOf<JsonElement>()
            if (take(']')) return JsonArray(elements)
            do { elements.add(value(depth + 1)) } while (take(','))
            if (!take(']')) invalid()
            return JsonArray(elements)
        }

        private fun readString(): String {
            index++
            val result = StringBuilder()
            while (index < text.length) {
                val char = text[index++]
                when {
                    char == '"' -> {
                        checkSurrogates(result)
                        return result.toString()
                    }
                    char == '\\' -> result.append(escape())
                    char < ' ' -> invalid()
                    else -> result.append(char)
                }
            }
            invalid()
        }

        private fun escape(): Char = when (val char = text.getOrNull(index++)) {
            '"', '\\', '/' -> char
            'b' -> '\b'
            'f' -> '\u000c'
            'n' -> '\n'
            'r' -> '\r'
            't' -> '\t'
            'u' -> {
                if (index + 4 > text.length) invalid()
                var code = 0
                repeat(4) {
                    val hex = when (val digit = text[index++]) {
                        in '0'..'9' -> digit - '0'
                        in 'a'..'f' -> digit - 'a' + 10
                        in 'A'..'F' -> digit - 'A' + 10
                        else -> invalid()
                    }
                    code = (code shl 4) + hex
                }
                code.toChar()
            }
            else -> invalid()
        }

        private fun checkSurrogates(value: CharSequence) {
            var offset = 0
            while (offset < value.length) {
                val char = value[offset++]
                if (char.isHighSurrogate()) {
                    if (value.getOrNull(offset)?.isLowSurrogate() != true) invalid()
                    offset++
                } else if (char.isLowSurrogate()) invalid()
            }
        }

        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        private fun number(): JsonPrimitive {
            val start = index
            takeRaw('-')
            if (!takeRaw('0')) digits()
            if (takeRaw('.')) digits()
            if (takeRaw('e') || takeRaw('E')) {
                if (!takeRaw('+')) takeRaw('-')
                digits()
            }
            return JsonUnquotedLiteral(text.substring(start, index))
        }

        private fun digits() {
            val start = index
            while (text.getOrNull(index)?.let { it in '0'..'9' } == true) index++
            if (start == index) invalid()
        }

        private fun literal(expected: String, result: JsonElement): JsonElement {
            if (!text.startsWith(expected, index)) invalid()
            index += expected.length
            return result
        }

        private fun skipSpace() {
            while (index < text.length) {
                when (text[index]) {
                    ' ', '\t', '\r', '\n' -> index++
                    else -> return
                }
            }
        }

        private fun take(char: Char): Boolean {
            skipSpace()
            return takeRaw(char)
        }

        private fun takeRaw(char: Char): Boolean {
            if (text.getOrNull(index) != char) return false
            index++
            return true
        }

        private fun invalid(): Nothing = throw IllegalArgumentException("JSON 格式无效（字符位置 $index）。")
    }
}

internal val EmptyStoryObject = JsonObject(emptyMap())
internal fun JsonElement?.storyObject(): JsonObject? = this as? JsonObject
internal fun JsonElement?.storyString(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
internal fun JsonElement?.storyBoolean(): Boolean? = (this as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
internal fun JsonElement?.storyInt(): Int? = (this as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
internal fun JsonElement?.storyStrings(): List<String>? =
    (this as? JsonArray)?.map { it.storyString() ?: throw IllegalArgumentException("JSON 字符串列表含有无效元素。") }

internal fun Iterable<String>.storyJsonArray() = JsonArray(map(::JsonPrimitive))
