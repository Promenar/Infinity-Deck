package com.promenar.infinity.data.mediagen.cloud

import com.promenar.infinity.data.proxy.applyOptionalBuiltInProxy
import okhttp3.OkHttpClient.Builder

internal actual fun platformGeminiReferenceClient(builder: Builder): Builder =
    builder.applyOptionalBuiltInProxy(publicTargetOnly = true)
