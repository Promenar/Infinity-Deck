package com.promenar.infinity.data.repository

import kotlinx.serialization.json.JsonObject

internal actual fun builtinToolArgumentError(toolName: String, arguments: JsonObject): IllegalArgumentException? = null
