package com.promenar.infinity.ui.chat

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_step_job_status_name
import com.promenar.infinity.resources.chat_step_job_unknown
import com.promenar.infinity.resources.chat_step_job_wait_name
import com.promenar.infinity.resources.tool_card_job_state_completed
import com.promenar.infinity.resources.tool_card_job_state_exited
import com.promenar.infinity.resources.tool_card_job_state_failed
import com.promenar.infinity.resources.tool_card_job_state_interrupted
import com.promenar.infinity.resources.tool_card_job_state_other
import com.promenar.infinity.resources.tool_card_job_state_running
import com.promenar.infinity.resources.tool_card_job_state_stopped
import com.promenar.infinity.resources.tool_card_job_state_timed_out
import com.promenar.infinity.resources.tool_card_job_summary
import com.promenar.infinity.resources.tool_card_job_summary_elapsed
import com.promenar.infinity.resources.tool_card_job_unnamed
import com.promenar.infinity.resources.tool_card_plan_summary_created
import com.promenar.infinity.resources.tool_card_plan_summary_created_untitled
import com.promenar.infinity.resources.tool_card_plan_summary_done
import com.promenar.infinity.resources.tool_card_plan_summary_done_many
import com.promenar.infinity.resources.tool_card_plan_summary_done_many_started
import com.promenar.infinity.resources.tool_card_plan_summary_done_started
import com.promenar.infinity.resources.tool_card_plan_summary_started
import com.promenar.infinity.resources.tool_card_plan_summary_viewed
import com.promenar.infinity.resources.tool_card_plan_summary_viewed_done
import org.jetbrains.compose.resources.StringResource

private val androidToolTextToCmp: Map<Int, StringResource> = mapOf(
    R.string.tool_card_plan_summary_created to Res.string.tool_card_plan_summary_created,
    R.string.tool_card_plan_summary_created_untitled to Res.string.tool_card_plan_summary_created_untitled,
    R.string.tool_card_plan_summary_viewed_done to Res.string.tool_card_plan_summary_viewed_done,
    R.string.tool_card_plan_summary_viewed to Res.string.tool_card_plan_summary_viewed,
    R.string.tool_card_plan_summary_done_started to Res.string.tool_card_plan_summary_done_started,
    R.string.tool_card_plan_summary_done_many_started to Res.string.tool_card_plan_summary_done_many_started,
    R.string.tool_card_plan_summary_done to Res.string.tool_card_plan_summary_done,
    R.string.tool_card_plan_summary_done_many to Res.string.tool_card_plan_summary_done_many,
    R.string.tool_card_plan_summary_started to Res.string.tool_card_plan_summary_started,
    R.string.tool_card_job_state_running to Res.string.tool_card_job_state_running,
    R.string.tool_card_job_state_completed to Res.string.tool_card_job_state_completed,
    R.string.tool_card_job_state_exited to Res.string.tool_card_job_state_exited,
    R.string.tool_card_job_state_stopped to Res.string.tool_card_job_state_stopped,
    R.string.tool_card_job_state_timed_out to Res.string.tool_card_job_state_timed_out,
    R.string.tool_card_job_state_interrupted to Res.string.tool_card_job_state_interrupted,
    R.string.tool_card_job_state_failed to Res.string.tool_card_job_state_failed,
    R.string.tool_card_job_state_other to Res.string.tool_card_job_state_other,
    R.string.chat_step_job_wait_name to Res.string.chat_step_job_wait_name,
    R.string.chat_step_job_status_name to Res.string.chat_step_job_status_name,
    R.string.chat_step_job_unknown to Res.string.chat_step_job_unknown,
    R.string.tool_card_job_unnamed to Res.string.tool_card_job_unnamed,
    R.string.tool_card_job_summary_elapsed to Res.string.tool_card_job_summary_elapsed,
    R.string.tool_card_job_summary to Res.string.tool_card_job_summary,
)

private val cmpToolTextToAndroid: Map<StringResource, Int> =
    androidToolTextToCmp.entries.associate { (androidId, cmp) -> cmp to androidId }

/** Android 兼容工厂：供既有测试与尚未上浮的 Android 调用方以 `R.string` 构造 [ToolText]。 */
internal fun ToolText(@StringRes resId: Int, args: List<Any> = emptyList()): ToolText =
    ToolText(
        resource = androidToolTextToCmp[resId] ?: Res.string.tool_card_job_unnamed,
        args = args,
    )

@get:StringRes
internal val ToolText.resId: Int
    get() = cmpToolTextToAndroid[resource] ?: 0
