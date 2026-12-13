package com.promenar.infinity.data.storage

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

internal fun sha256File(file: File): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    Files.newInputStream(file.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS).use { input ->
        val bytes = ByteArray(128 * 1024)
        while (true) {
            val read = input.read(bytes)
            if (read < 0) break
            digest.update(bytes, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
}
