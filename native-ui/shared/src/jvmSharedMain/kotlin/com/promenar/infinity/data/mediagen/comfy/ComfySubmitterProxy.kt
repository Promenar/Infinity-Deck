package com.promenar.infinity.data.mediagen.comfy

import java.io.File
import okhttp3.OkHttpClient

internal interface ComfySubmitterProxy : AutoCloseable { val baseUrl: String }

internal expect suspend fun openComfySubmitterProxy(
    host: ComfyHost, credentials: ComfyCredentials, client: OkHttpClient, directory: File,
): ComfySubmitterProxy
