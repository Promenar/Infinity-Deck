package com.promenar.infinity.ui.media

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.utils.InfinityLogger

@Composable
internal actual fun rememberPlatformFallbackMediaMessenger(): MediaMessenger {
    val noticeController = LocalInfinityNoticeController.current
    return remember(noticeController) {
        MediaMessenger { message, isError ->
            noticeController?.show(
                severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.INFO,
                message = message,
                source = InfinityNoticeSource.MEDIA,
            )
            InfinityLogger.log("[MediaActions][${if (isError) "WARN" else "INFO"}] $message")
        }
    }
}
