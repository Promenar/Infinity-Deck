package com.promenar.infinity.ui.chat

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_tool_duration
import com.promenar.infinity.resources.chat_tool_duration_seconds

/** Android 兼容工厂：供尚未迁移的 Android 测试/调用方以 `R.string` 构造 [ToolDurationText]。 */
internal fun ToolDurationText(@StringRes resId: Int, args: List<Any>): ToolDurationText =
    ToolDurationText(
        resource = when (resId) {
            R.string.chat_tool_duration_seconds -> Res.string.chat_tool_duration_seconds
            else -> Res.string.chat_tool_duration
        },
        args = args,
    )

@get:StringRes
internal val ToolDurationText.resId: Int
    get() = when (resource) {
        Res.string.chat_tool_duration_seconds -> R.string.chat_tool_duration_seconds
        else -> R.string.chat_tool_duration
    }
