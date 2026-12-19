package com.promenar.infinity.doctext

/**
 * 以 UTF-16 字符数计费的正文收集器。
 *
 * 超出预算时在完整 Unicode 字符边界截断，绝不留下孤立的高代理项。
 */
internal class TextBudget(private val maxChars: Int) {
    init {
        require(maxChars >= 0) { "maxChars 不能为负数" }
    }

    private val builder = StringBuilder(minOf(maxChars, INITIAL_CAPACITY))

    var truncated: Boolean = false
        private set

    val length: Int get() = builder.length

    /** 返回 false 表示预算已满，调用方应停止继续读取。 */
    fun append(value: CharSequence): Boolean {
        if (value.isEmpty()) return !truncated
        if (truncated) return false
        val remaining = maxChars - builder.length
        if (value.length <= remaining) {
            builder.append(value)
            return true
        }
        var cut = remaining
        if (cut > 0 && value[cut - 1].isHighSurrogate()) cut--
        builder.append(value, 0, cut)
        markTruncated()
        return false
    }

    fun append(chars: CharArray, offset: Int, length: Int): Boolean {
        if (length == 0) return !truncated
        if (truncated) return false
        val remaining = maxChars - builder.length
        if (length <= remaining) {
            builder.append(chars, offset, length)
            return true
        }
        var count = remaining
        if (count > 0 && chars[offset + count - 1].isHighSurrogate()) count--
        builder.append(chars, offset, count)
        markTruncated()
        return false
    }

    fun append(value: Char): Boolean {
        if (truncated) return false
        if (builder.length >= maxChars) {
            markTruncated()
            return false
        }
        builder.append(value)
        return true
    }

    fun text(): String = builder.toString()

    private fun markTruncated() {
        truncated = true
        // 上一段读取可能恰好停在代理对中间，截断时一并移除孤立的高代理项。
        if (builder.isNotEmpty() && builder[builder.length - 1].isHighSurrogate()) builder.setLength(builder.length - 1)
    }

    private companion object {
        const val INITIAL_CAPACITY = 64 * 1024
    }
}
