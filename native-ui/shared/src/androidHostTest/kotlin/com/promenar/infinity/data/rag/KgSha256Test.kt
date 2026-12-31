package com.promenar.infinity.data.rag

import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class KgSha256Test {
    @Test fun `重复与并发摘要逐字节等同标准实现`() = runBlocking {
        val inputs = listOf("", "abc", "剧场\u0000星尘", "长正文".repeat(1000))
        val expected = inputs.associateWith { input ->
            MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }
        (0 until 32).map { index ->
            async(Dispatchers.Default) {
                val input = inputs[index % inputs.size]
                repeat(4) { assertEquals(expected[input], kgSha256(input)) }
            }
        }.awaitAll()
        Unit
    }
}
