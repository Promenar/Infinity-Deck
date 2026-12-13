package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** 跨平台共享的流式动画开关状态缓存，避免多条消息重复向系统订阅动画设置。 */
internal class SharedStreamAnimationSettings(
    private val scope: CoroutineScope,
    private val observeScale: () -> Flow<Boolean>,
) {
    private var sharedState: StateFlow<Boolean?>? = null

    @Synchronized
    fun state(): StateFlow<Boolean?> =
        sharedState ?: observeScale().stateIn(scope, SharingStarted.Eagerly, null).also { sharedState = it }
}

/** 跨平台流式文本动画开关：Android 监听系统 `ANIMATOR_DURATION_SCALE`，Desktop 联动 `LocalDesktopReduceMotion`。 */
@Composable
internal expect fun rememberPlatformStreamAnimationsEnabled(): Boolean?
