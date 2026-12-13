package com.promenar.infinity.data.generation

private val outputReference = Regex("output_id=out_[a-f0-9]{64}")

internal fun retainToolOutputHeadTail(content: String, retainedChars: Int = 384): String {
    require(retainedChars >= 0) { "保留字符数不能为负。" }
    if (content.length <= retainedChars) return content
    val half = retainedChars / 2
    val headEnd = if (half > 0 && content[half - 1].isHighSurrogate()) half - 1 else half
    val tailStart = (content.length - half).let {
        if (it < content.length && content[it].isLowSurrogate()) it + 1 else it
    }
    return preserveOutputReferences(
        content.substring(0, headEnd) + "\n[Truncated tool result; original_chars=${content.length}]\n" +
            content.substring(tailStart), content,
    )
}

internal fun preserveOutputReferences(content: String, vararg originals: String): String = buildString {
    append(content)
    originals.asSequence().flatMap { outputReference.findAll(it).map(MatchResult::value) }.distinct()
        .filterNot(content::contains).forEach { reference -> append('\n').append(reference) }
}
