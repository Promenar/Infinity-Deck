package com.promenar.infinity.data.generation

import com.promenar.infinity.domain.generation.GenerationFailure
import com.promenar.infinity.domain.generation.GenerationFailureCode

/** 网络、超时与限流总是重试；服务端与未知错误只在协议层明确可重试（如 5xx、流截断）时重试。 */
internal fun isRetryableStreamFailure(failure: GenerationFailure): Boolean = when (failure.code) {
    GenerationFailureCode.NETWORK,
    GenerationFailureCode.TIMEOUT,
    GenerationFailureCode.RATE_LIMIT,
    -> true
    GenerationFailureCode.SERVER,
    GenerationFailureCode.UNKNOWN,
    -> failure.retryable
    else -> false
}

/** 指数退避 1s、2s、4s… 封顶 30s；限流给出 Retry-After 时按其等待，最长 60s。 */
internal fun streamRetryDelayMs(attempt: Int, failure: GenerationFailure): Long {
    failure.retryAfterSeconds?.takeIf { failure.code == GenerationFailureCode.RATE_LIMIT && it > 0 }?.let {
        return (it * 1_000L).coerceAtMost(60_000L)
    }
    val exponent = (attempt - 1).coerceIn(0, 5)
    return (1_000L shl exponent).coerceAtMost(30_000L)
}
