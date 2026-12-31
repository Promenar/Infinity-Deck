package com.promenar.infinity.data.rag

import java.security.MessageDigest

private val kgDigest = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }
private const val HEX = "0123456789abcdef"

internal fun kgSha256(value: String): String {
    val bytes = kgDigest.get().digest(value.toByteArray(Charsets.UTF_8))
    return String(CharArray(bytes.size * 2).also { hex ->
        bytes.forEachIndexed { index, byte ->
            val unsigned = byte.toInt() and 0xff
            hex[index * 2] = HEX[unsigned ushr 4]
            hex[index * 2 + 1] = HEX[unsigned and 0xf]
        }
    })
}
