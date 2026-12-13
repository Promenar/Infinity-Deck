package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset

/**
 * 长按菜单的按住位置：给触发长按的元素加 `Modifier.infinityMenuTouch` 或 `Modifier.infinitySecondaryClick`，
 * 每次按下记下手指/光标的窗口坐标，交给 `InfinityDropdownMenu` 的 `touch` 后菜单从按住的位置长出。
 * 无障碍操作等没有按下的打开方式仍贴着锚点。
 */
@Stable
class InfinityMenuTouch {
    internal var windowPoint by mutableStateOf<IntOffset?>(null)
    internal var coordinates: LayoutCoordinates? = null

    /** 菜单关闭后清掉，下次由键盘或无障碍打开时不沿用旧位置。 */
    fun clear() {
        windowPoint = null
    }
}

@Composable
fun rememberInfinityMenuTouch(): InfinityMenuTouch = remember { InfinityMenuTouch() }
