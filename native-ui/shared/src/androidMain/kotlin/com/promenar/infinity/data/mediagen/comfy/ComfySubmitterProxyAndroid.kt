package com.promenar.infinity.data.mediagen.comfy

import java.io.File
import okhttp3.OkHttpClient

internal actual suspend fun openComfySubmitterProxy(
    host: ComfyHost, credentials: ComfyCredentials, client: OkHttpClient, directory: File,
): ComfySubmitterProxy {
    val delegate = ComfyLocalAuthProxy.open(host, credentials, client, directory)
    return object : ComfySubmitterProxy {
        override val baseUrl get() = delegate.baseUrl
        override fun close() = delegate.close()
    }
}
