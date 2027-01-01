package com.promenar.infinity.ui.canvas

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.R
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController

@Composable
internal actual fun rememberPlatformCanvasMessenger(): PlatformCanvasMessenger {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    return remember(context, noticeController) { AndroidCanvasMessenger(context, noticeController) }
}

private class AndroidCanvasMessenger(
    private val context: Context,
    private val noticeController: InfinityNoticeController?,
) : PlatformCanvasMessenger {
    override fun showActionFailed(detail: String) {
        val text = context.getString(R.string.artifact_action_failed, detail)
        if (noticeController != null) {
            noticeController.show(InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.STUDIO)
        } else {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }

    override fun showBatchPartialFailure(succeeded: Int, failed: Int) {
        val text = context.getString(R.string.artifact_candidates_batch_partial_failed, succeeded, failed)
        if (noticeController != null) {
            noticeController.show(InfinityNoticeSeverity.WARNING, text, source = InfinityNoticeSource.STUDIO)
        } else {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
}
