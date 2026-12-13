package com.promenar.infinity.data.repository

internal object PersistentFileIdentityFormat {
    val nonce = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    val identity = Regex("nx1:(${nonce.pattern})[|][0-9a-f]{64}")
}
