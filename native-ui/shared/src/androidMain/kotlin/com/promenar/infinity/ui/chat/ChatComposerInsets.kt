package com.promenar.infinity.ui.chat

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinitySpacing

internal data class ChatComposerInsets(
    /** 静止时列表底部内边距：输入区高度加 [ChatTailReserve]；末尾留白条目再隔开 8dp。 */
    val contentBottom: Dp,
    /** 自动跟随时目标条目底边距视口底部的距离，即在尾部留白上方再留出 16dp（距输入区 32dp）。 */
    val streamingOverlap: Dp,
    val fabBottom: Dp,
)

/** 最后一条消息与输入浮岛之间的呼吸空间，与末尾留白条目的 8dp 合计 24dp。 */
internal val ChatTailReserve: Dp = 16.dp

/** 生成中列表底部额外的内边距，使 [ChatComposerInsets.streamingOverlap] 在滚动到底时也能达到。 */
internal val ChatGeneratingExtraBottom: Dp = InfinitySpacing.Large

/** 首帧尚未测量时，无运行坞输入浮岛的估算高度（贴合单行输入区、工具行与底边距真实高度）。 */
internal val ChatComposerEstimatedHeight: Dp = 116.dp

/** 运行坞与分隔细灯带的估算附加高度。 */
internal val ChatComposerRunDockEstimatedHeight: Dp = 48.dp

internal fun chatComposerInsets(
    composerHeight: Dp,
    runDockVisible: Boolean = false,
): ChatComposerInsets {
    val estimatedFallback = if (runDockVisible) {
        ChatComposerEstimatedHeight + ChatComposerRunDockEstimatedHeight
    } else {
        ChatComposerEstimatedHeight
    }
    val measuredHeight = if (composerHeight > 0.dp) composerHeight else estimatedFallback
    return ChatComposerInsets(
        contentBottom = measuredHeight + ChatTailReserve,
        streamingOverlap = measuredHeight + ChatTailReserve + InfinitySpacing.Large,
        fabBottom = measuredHeight + InfinitySpacing.Large,
    )
}

/**
 * 进程级输入浮岛稳态实测高度缓存：按 `(是否有运行坞, 屏幕密度, 字号缩放)` 记住最近一次实测像素高度。
 * 再次进入会话在首次 `onSizeChanged` 之前优先使用同形态实测像素，消除首帧 `0 -> realHeight` 的次帧回弹。
 */
internal class ChatComposerHeightCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private data class Key(
        val hasRunDock: Boolean,
        val densityBits: Int,
        val fontScaleBits: Int,
    )

    private val lock = Any()
    private val entries = object : LinkedHashMap<Key, Int>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Int>?): Boolean =
            size > maxEntries
    }

    fun get(
        hasRunDock: Boolean,
        density: Float = 1f,
        fontScale: Float = 1f,
    ): Int? = synchronized(lock) {
        entries[Key(hasRunDock, density.toBits(), fontScale.toBits())]
    }

    fun record(
        hasRunDock: Boolean,
        heightPx: Int,
        density: Float = 1f,
        fontScale: Float = 1f,
    ) {
        if (heightPx <= 0) return
        synchronized(lock) {
            entries[Key(hasRunDock, density.toBits(), fontScale.toBits())] = heightPx
        }
    }

    fun clear() = synchronized(lock) { entries.clear() }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 16
        val shared = ChatComposerHeightCache()
    }
}
