package com.promenar.infinity.ui.canvas

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.artifact_action_failed
import com.promenar.infinity.resources.artifact_candidates_batch_partial_failed
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

@Composable
internal actual fun rememberPlatformCanvasMessenger(): PlatformCanvasMessenger {
    val notice = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    return remember(notice, scope) { DesktopCanvasMessenger(notice, scope) }
}

private class DesktopCanvasMessenger(
    private val notice: InfinityNoticeController?,
    private val scope: CoroutineScope,
) : PlatformCanvasMessenger {
    override fun showActionFailed(detail: String) {
        scope.launch {
            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.artifact_action_failed, detail), source = InfinityNoticeSource.STUDIO)
        }
    }

    override fun showBatchPartialFailure(succeeded: Int, failed: Int) {
        scope.launch {
            notice?.show(
                InfinityNoticeSeverity.WARNING,
                getString(Res.string.artifact_candidates_batch_partial_failed, succeeded, failed),
                source = InfinityNoticeSource.STUDIO,
            )
        }
    }
}
