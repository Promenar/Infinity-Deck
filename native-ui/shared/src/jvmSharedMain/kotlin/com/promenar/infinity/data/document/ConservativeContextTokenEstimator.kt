package com.promenar.infinity.data.document

/** 一字节按一个 token 计入，作为未知 tokenizer 下不会低估文本的保守门禁上界。 */
object ConservativeContextTokenEstimator {
    fun estimate(content: String): Int = content.toByteArray(Charsets.UTF_8).size

    /** 不读入正文时按 UTF-8 字节数估算，结果不超过 Int 范围。 */
    fun estimateBytes(sizeBytes: Long): Int = sizeBytes.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}
