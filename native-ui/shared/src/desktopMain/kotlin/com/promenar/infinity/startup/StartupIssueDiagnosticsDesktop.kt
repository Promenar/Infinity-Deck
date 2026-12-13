package com.promenar.infinity.startup

import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.utils.InfinityLogger

internal actual object StartupIssueDiagnostics {
    actual fun safeIdentifier(value: String): String = "ref-" + Sha256Utils.hash(value).take(16)

    actual fun summary(error: Throwable): String = "启动恢复失败"

    actual fun record(step: String, scopeKind: String, scopeId: String, error: Throwable) {
        InfinityLogger.diagnostic("startup.issue", mapOf(
            "step" to step,
            "scopeKind" to scopeKind,
            "scopeId" to safeIdentifier(scopeId),
            "summary" to summary(error),
        ))
    }
}
