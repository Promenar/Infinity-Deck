package com.promenar.infinity.data.jobs

internal actual fun platformBackgroundSecretEnvironment(environment: Map<String, String>): Map<String, String> =
    environment.filterKeys { !it.startsWith("GIT_CONFIG_") && !it.startsWith("INFINITY_TOOL_BRIDGE_") }
