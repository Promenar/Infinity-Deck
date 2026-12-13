package com.promenar.infinity.ui.chat

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_retry_reason_network
import com.promenar.infinity.resources.chat_retry_reason_rate_limit
import com.promenar.infinity.resources.chat_retry_reason_server
import com.promenar.infinity.resources.live_step_preparing_tool
import com.promenar.infinity.resources.live_step_thinking_elapsed
import com.promenar.infinity.resources.live_step_waiting_answer
import com.promenar.infinity.resources.live_step_waiting_approval
import com.promenar.infinity.resources.live_step_waiting_model
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import org.jetbrains.compose.resources.StringResource

private val androidLiveStepToCmp: Map<Int, StringResource> = mapOf(
    R.string.live_step_waiting_model to Res.string.live_step_waiting_model,
    R.string.live_step_preparing_tool to Res.string.live_step_preparing_tool,
    R.string.live_step_waiting_approval to Res.string.live_step_waiting_approval,
    R.string.live_step_waiting_answer to Res.string.live_step_waiting_answer,
    R.string.live_step_thinking_elapsed to Res.string.live_step_thinking_elapsed,
    R.string.chat_retry_reason_rate_limit to Res.string.chat_retry_reason_rate_limit,
    R.string.chat_retry_reason_server to Res.string.chat_retry_reason_server,
    R.string.chat_retry_reason_network to Res.string.chat_retry_reason_network,
)

private val cmpLiveStepToAndroid: Map<StringResource, Int> =
    androidLiveStepToCmp.entries.associate { (androidId, cmp) -> cmp to androidId }

@get:StringRes
internal val LiveStep.labelRes: Int?
    get() = labelResource?.let { cmpLiveStepToAndroid[it] }

@get:StringRes
internal val LiveStatusLine.labelRes: Int?
    get() = label?.let { cmpLiveStepToAndroid[it] }

@get:StringRes
internal val LiveRetryCountdown.reasonRes: Int
    get() = cmpLiveStepToAndroid[reason] ?: R.string.chat_retry_reason_network

@StringRes
internal fun retryReasonRes(code: GenerationFailureCode): Int =
    cmpLiveStepToAndroid[retryReasonResource(code)] ?: R.string.chat_retry_reason_network

/** Android 兼容工厂：供尚未迁移的预览/测试用 `@StringRes Int` 构造 [LiveRetryCountdown]。 */
internal fun LiveRetryCountdown(@StringRes reasonRes: Int, seconds: Int): LiveRetryCountdown =
    LiveRetryCountdown(
        reason = androidLiveStepToCmp[reasonRes] ?: Res.string.chat_retry_reason_network,
        seconds = seconds,
    )

/** Android 兼容工厂：供尚未迁移的预览/测试用 `labelRes` 构造 [LiveStatusLine]。 */
internal fun LiveStatusLine(
    @StringRes labelRes: Int?,
    countdown: LiveRetryCountdown?,
    clockSeconds: Long?,
    badge: LiveStatusBadge?,
    motionPhase: GenerationMotionPhase,
): LiveStatusLine = LiveStatusLine(
    label = labelRes?.let { androidLiveStepToCmp[it] },
    countdown = countdown,
    clockSeconds = clockSeconds,
    badge = badge,
    motionPhase = motionPhase,
)
