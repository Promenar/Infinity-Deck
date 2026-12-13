package com.promenar.infinity.data.mediagen.comfy

import java.io.File
import okhttp3.OkHttpClient

internal actual fun platformComfyGuestFile(root: File, file: File): Boolean = false

internal actual suspend fun openComfySubmitterProxy(
    host: ComfyHost, credentials: ComfyCredentials, client: OkHttpClient, directory: File,
): ComfySubmitterProxy {
    require(host.authKind == ComfyAuthKind.NONE) { "桌面提交器无法转发主机认证，请使用直接工作流执行。" }
    return object : ComfySubmitterProxy {
        override val baseUrl = host.endpoint
        override fun close() = Unit
    }
}
