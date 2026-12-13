package com.promenar.infinity.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.utils.InfinityLogger

@Composable
internal actual fun rememberPlatformFallbackMediaMessenger(): MediaMessenger = remember {
    MediaMessenger { message, isError ->
        if (isError) {
            InfinityLogger.w("MediaActions", message)
        } else {
            InfinityLogger.i("MediaActions", message)
        }
    }
}
