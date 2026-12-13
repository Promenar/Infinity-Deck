package com.promenar.infinity.ui.memory

import android.app.Application
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R
import com.promenar.infinity.data.memory.LongTermMemoryKind

/** Android 兼容资源 ID 映射；跨端代码请改用 [LongTermMemoryKind.labelResource]。 */
@get:StringRes
internal val LongTermMemoryKind.labelRes: Int
    get() = when (this) {
        LongTermMemoryKind.USER -> R.string.ltm_kind_user
        LongTermMemoryKind.FEEDBACK -> R.string.ltm_kind_feedback
        LongTermMemoryKind.PROJECT -> R.string.ltm_kind_project
        LongTermMemoryKind.REFERENCE -> R.string.ltm_kind_reference
    }

@Composable
internal actual fun formatLongTermMemoryRelativeDay(timeMs: Long, nowMs: Long): String =
    DateUtils.getRelativeTimeSpanString(timeMs, nowMs, DateUtils.DAY_IN_MILLIS).toString()

@Composable
internal actual fun formatLongTermMemoryCreatedTime(timeMs: Long): String =
    DateUtils.formatDateTime(
        LocalContext.current,
        timeMs,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )

/** Android 兼容入口：自动经 [LocalContext] 装配 [LongTermMemoryViewModel]。 */
@Composable
fun LongTermMemoryScreen(
    onNavigateBack: () -> Unit,
    onOpenLibrary: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: LongTermMemoryViewModel = viewModel(
        factory = LongTermMemoryViewModel.factory(context.applicationContext as Application),
    )
    LongTermMemoryScreen(
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onOpenLibrary = onOpenLibrary,
    )
}
