package com.promenar.infinity.data.repository

import com.promenar.infinity.data.generation.parseImageGenerationRequest
import com.promenar.infinity.data.production.prepareProductionOperations
import com.promenar.infinity.data.production.productionRelativePathSyntax
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal actual fun builtinToolArgumentError(toolName: String, arguments: JsonObject): IllegalArgumentException? =
    when (toolName) {
        "generate_image" -> runCatching { parseImageGenerationRequest(arguments) }.exceptionOrNull()
        "production_update" -> (arguments["operations"] as? JsonArray)?.let { operations ->
            runCatching { prepareProductionOperations(operations, normalize = ::productionRelativePathSyntax) }.exceptionOrNull()
        }
        else -> null
    } as? IllegalArgumentException
