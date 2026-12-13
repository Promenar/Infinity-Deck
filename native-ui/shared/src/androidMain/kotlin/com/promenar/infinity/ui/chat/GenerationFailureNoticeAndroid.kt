package com.promenar.infinity.ui.chat

import com.promenar.infinity.R
import com.promenar.infinity.ui.common.status.ResolvedStatus
import com.promenar.infinity.ui.common.status.UiStatusNotice

/** Android 兼容扩展：保留原有 `R.string.*` 映射供既有调用方与单测无感断言。 */
fun GenerationFailureNotice.template(notice: UiStatusNotice): ResolvedStatus = when (notice.code) {
    GenerationFailureNotice.CODE_EMPTY_REPLY -> ResolvedStatus(R.string.exec_steer_empty_reply)
    GenerationFailureNotice.CODE_NETWORK -> ResolvedStatus(R.string.generation_failure_network)
    GenerationFailureNotice.CODE_AUTH -> ResolvedStatus(R.string.generation_failure_auth)
    GenerationFailureNotice.CODE_RATE_LIMIT -> ResolvedStatus(R.string.generation_failure_rate_limit)
    GenerationFailureNotice.CODE_RATE_LIMIT_RETRY -> {
        val seconds = (notice.formatArgs.firstOrNull() as? Int)?.takeIf { it > 0 }
        if (seconds != null) {
            ResolvedStatus(R.string.generation_failure_rate_limit_retry, listOf(seconds))
        } else {
            ResolvedStatus(R.string.generation_failure_rate_limit)
        }
    }
    GenerationFailureNotice.CODE_QUOTA -> ResolvedStatus(R.string.generation_failure_quota)
    GenerationFailureNotice.CODE_TIMEOUT -> ResolvedStatus(R.string.generation_failure_timeout)
    GenerationFailureNotice.CODE_INVALID_REQUEST -> ResolvedStatus(R.string.generation_failure_invalid_request)
    GenerationFailureNotice.CODE_CONTEXT_LIMIT -> if (notice.formatArgs.size == 2) {
        ResolvedStatus(R.string.chat_document_error_over_capacity, notice.formatArgs)
    } else {
        ResolvedStatus(R.string.chat_document_error_invalid_estimate)
    }
    GenerationFailureNotice.CODE_CONTEXT_LIMIT_CONVERSATION -> if (notice.formatArgs.size == 2) {
        ResolvedStatus(R.string.chat_context_error_over_capacity, notice.formatArgs)
    } else {
        ResolvedStatus(R.string.chat_document_error_invalid_estimate)
    }
    GenerationFailureNotice.CODE_CONTEXT_LIMIT_TURN_DOCUMENTS -> if (notice.formatArgs.size == 2) {
        ResolvedStatus(R.string.chat_context_error_turn_documents, notice.formatArgs)
    } else {
        ResolvedStatus(R.string.chat_document_error_invalid_estimate)
    }
    GenerationFailureNotice.CODE_CONTEXT_LIMIT_TURN -> if (notice.formatArgs.size == 2) {
        ResolvedStatus(R.string.chat_context_error_turn, notice.formatArgs)
    } else {
        ResolvedStatus(R.string.chat_document_error_invalid_estimate)
    }
    GenerationFailureNotice.CODE_CONTEXT_LIMIT_UNKNOWN_WINDOW -> ResolvedStatus(R.string.chat_document_error_unknown_capacity)
    GenerationFailureNotice.CODE_CONTEXT_LIMIT_UPSTREAM -> ResolvedStatus(R.string.chat_context_error_upstream)
    GenerationFailureNotice.CODE_OUTPUT_LIMIT -> ResolvedStatus(R.string.generation_failure_output_limit)
    GenerationFailureNotice.CODE_CONTENT_FILTERED -> ResolvedStatus(R.string.generation_failure_content_filtered)
    GenerationFailureNotice.CODE_SERVER -> ResolvedStatus(R.string.generation_failure_server)
    GenerationFailureNotice.CODE_BUSY -> ResolvedStatus(R.string.generation_failure_busy)
    GenerationFailureNotice.CODE_PERSISTENCE -> ResolvedStatus(R.string.generation_failure_persistence)
    GenerationFailureNotice.CODE_TOOL_BUDGET -> ResolvedStatus(R.string.generation_failure_tool_budget)
    GenerationFailureNotice.CODE_TAILNET_DISABLED -> ResolvedStatus(R.string.generation_failure_tailnet_disabled)
    GenerationFailureNotice.CODE_TAILNET_NEEDS_LOGIN -> ResolvedStatus(R.string.generation_failure_tailnet_needs_login)
    GenerationFailureNotice.CODE_TAILNET_FAILED -> ResolvedStatus(R.string.generation_failure_tailnet_failed)
    GenerationFailureNotice.CODE_TAILNET_TIMEOUT -> ResolvedStatus(R.string.generation_failure_tailnet_timeout)
    GenerationFailureNotice.CODE_RUN_MODE_REQUIRED -> ResolvedStatus(R.string.run_mode_required)
    GenerationFailureNotice.CODE_LINUX_UNAVAILABLE -> ResolvedStatus(R.string.run_mode_linux_unavailable)
    GenerationFailureNotice.CODE_UNKNOWN -> ResolvedStatus(R.string.generation_failure_unknown)
    else -> ResolvedStatus(R.string.generation_failure_unknown)
}
