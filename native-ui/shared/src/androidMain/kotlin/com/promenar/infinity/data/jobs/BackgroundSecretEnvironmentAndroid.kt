package com.promenar.infinity.data.jobs

internal actual fun platformBackgroundSecretEnvironment(environment: Map<String, String>): Map<String, String> =
    com.promenar.infinity.data.exec.linuxCommandEnvironment(emptyMap(), emptyMap(), environment)
