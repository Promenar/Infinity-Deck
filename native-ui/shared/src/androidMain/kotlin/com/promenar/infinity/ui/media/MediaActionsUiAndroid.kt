package com.promenar.infinity.ui.media

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController

@Composable
internal actual fun rememberPlatformFallbackMediaMessenger(): MediaMessenger {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    return remember(context, noticeController) {
        MediaMessenger { message, isError ->
            if (noticeController != null) {
                noticeController.show(
                    severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.INFO,
                    message = message,
                    source = InfinityNoticeSource.MEDIA,
                )
            } else {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
