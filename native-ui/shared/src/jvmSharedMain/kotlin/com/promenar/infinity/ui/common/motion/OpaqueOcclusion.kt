package com.promenar.infinity.ui.common.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * 屏幕绝对坐标几何遮挡注册表：
 * - 弹层/抽屉稳态时将严格不透明内接矩形登记到 [rects]，退出、拖动或非稳态立即注销；
 * - 全屏不透明覆盖层（屏保、纯底全屏对话框等）通过 [acquireFullscreen]/[releaseFullscreen] 成对计数；
 * - 下层动效仅在被完全遮盖（[isFullyCovered] 返回 true）时自动暂停，窗口内仍可见的动效绝不误冻结。
 */
@Stable
class OpaqueOcclusionRegistry {
    val rects: SnapshotStateMap<Any, Rect> = mutableStateMapOf()

    var fullscreenOpaqueCount: Int by mutableIntStateOf(0)
        private set

    fun registerRect(key: Any, rect: Rect) {
        if (
            rect.isEmpty ||
            !rect.left.isFinite() ||
            !rect.top.isFinite() ||
            !rect.right.isFinite() ||
            !rect.bottom.isFinite()
        ) {
            rects.remove(key)
            return
        }
        if (rects[key] != rect) {
            rects[key] = rect
        }
    }

    fun unregisterRect(key: Any) {
        rects.remove(key)
    }

    fun acquireFullscreen() {
        fullscreenOpaqueCount += 1
    }

    fun releaseFullscreen() {
        if (fullscreenOpaqueCount > 0) {
            fullscreenOpaqueCount -= 1
        }
    }

    /**
     * 当存在活跃的全屏不透明遮挡，或 [targetScreenRect] 非空且被任一已登记的不透明矩形完全包含时返回 true。
     */
    fun isFullyCovered(targetScreenRect: Rect): Boolean {
        if (fullscreenOpaqueCount > 0) return true
        if (targetScreenRect.isEmpty) return false
        for (cover in rects.values) {
            if (
                !cover.isEmpty &&
                cover.left <= targetScreenRect.left &&
                cover.top <= targetScreenRect.top &&
                cover.right >= targetScreenRect.right &&
                cover.bottom >= targetScreenRect.bottom
            ) {
                return true
            }
        }
        return false
    }
}

/** 根级共享不透明遮挡注册表；弹层内部经 [ProvideIsolatedOcclusionScope] 切换为独立子级注册表。 */
val LocalOpaqueOcclusionRegistry = compositionLocalOf { OpaqueOcclusionRegistry() }

/** 扣除四周圆角内缩 [cornerInsetPx] 后的严格不透明内接矩形；退化为空时返回 [Rect.Zero]。 */
internal fun insetOpaqueRect(rect: Rect, cornerInsetPx: Float): Rect {
    if (rect.isEmpty) return Rect.Zero
    val inset = cornerInsetPx.coerceAtLeast(0f)
    if (inset == 0f) return rect
    val left = rect.left + inset
    val top = rect.top + inset
    val right = rect.right - inset
    val bottom = rect.bottom - inset
    return if (left < right && top < bottom) Rect(left, top, right, bottom) else Rect.Zero
}

/** 将已裁剪视口的根坐标系矩形按宿主 View 屏幕原点平移到物理屏幕绝对坐标，杜绝双重偏移。 */
internal fun rootBoundsToScreenRect(
    rootBounds: Rect,
    viewScreenX: Int,
    viewScreenY: Int,
): Rect = if (rootBounds.isEmpty) Rect.Zero else rootBounds.translate(viewScreenX.toFloat(), viewScreenY.toFloat())

/** 跨平台坐标换算：将 [LayoutCoordinates] 转为跨窗口对齐的屏幕绝对矩形（Android 防双重偏移，Desktop 同窗直出）。 */
@Composable
expect fun rememberScreenBoundsConverter(): (LayoutCoordinates) -> Rect

/**
 * 追踪当前节点作为不透明前景层的几何遮挡区域：
 * - 仅在 [active] 为 true 时将扣除四周 [cornerInsetPx] 后的严格不透明屏幕矩形登记到外层 [LocalOpaqueOcclusionRegistry]；
 * - [active] 转为 false（拖动、退场、半透明）或离开组合树时立即注销；
 * - 当动画收敛后 [active] 由 false 变为 true 而未触发二次布局时，基于最近一次有效坐标立即补登记。
 */
@Composable
fun Modifier.trackOpaqueOcclusion(
    key: Any,
    active: Boolean,
    cornerInsetPx: Float = 0f,
): Modifier {
    if (LocalInspectionMode.current) return this
    val registry = LocalOpaqueOcclusionRegistry.current
    val toScreenBounds = rememberScreenBoundsConverter()
    val latestActive by rememberUpdatedState(active)
    val latestInset by rememberUpdatedState(cornerInsetPx)
    val latestConverter by rememberUpdatedState(toScreenBounds)
    val lastCoords = remember(key) { arrayOfNulls<LayoutCoordinates>(1) }

    DisposableEffect(registry, key) {
        onDispose {
            lastCoords[0] = null
            registry.unregisterRect(key)
        }
    }

    SideEffect {
        if (!active) {
            registry.unregisterRect(key)
        } else {
            val coords = lastCoords[0]
            if (coords != null && coords.isAttached) {
                val opaque = insetOpaqueRect(toScreenBounds(coords), cornerInsetPx)
                if (opaque.isEmpty) {
                    registry.unregisterRect(key)
                } else {
                    registry.registerRect(key, opaque)
                }
            }
        }
    }

    return this.onGloballyPositioned { coords ->
        if (!coords.isAttached) {
            lastCoords[0] = null
            registry.unregisterRect(key)
            return@onGloballyPositioned
        }
        lastCoords[0] = coords
        if (!latestActive) {
            registry.unregisterRect(key)
        } else {
            val opaque = insetOpaqueRect(latestConverter(coords), latestInset)
            if (opaque.isEmpty) {
                registry.unregisterRect(key)
            } else {
                registry.registerRect(key, opaque)
            }
        }
    }
}

/** 在 [active] 为 true 期间向外层 [LocalOpaqueOcclusionRegistry] 成对登记/释放全屏不透明遮挡计数。 */
@Composable
fun FullscreenOpaqueOcclusionEffect(active: Boolean) {
    if (LocalInspectionMode.current) return
    val registry = LocalOpaqueOcclusionRegistry.current
    DisposableEffect(registry, active) {
        if (!active) return@DisposableEffect onDispose {}
        registry.acquireFullscreen()
        onDispose { registry.releaseFullscreen() }
    }
}

/**
 * 为弹层内部内容槽建立隔离的遮挡作用域：
 * 提供全新子级 [LocalOpaqueOcclusionRegistry] 并重置 [LocalMotionPaused] 为 false，
 * 彻底杜绝弹层向外层注册遮挡后反过来冻结自身内部动效。
 */
@Composable
fun ProvideIsolatedOcclusionScope(content: @Composable () -> Unit) {
    val isolatedRegistry = remember { OpaqueOcclusionRegistry() }
    CompositionLocalProvider(
        LocalOpaqueOcclusionRegistry provides isolatedRegistry,
        LocalMotionPaused provides false,
        content = content,
    )
}

/**
 * 面向动效消费端的视口可见性与屏幕遮挡联合状态：
 * - [inViewport]：基于屏幕绝对坐标矩形是否非空；
 * - [occluded]：经 `derivedStateOf` 订阅 [LocalOpaqueOcclusionRegistry]，仅在遮挡布尔结果变化时触发重组；
 * - [visible]：`inViewport && !occluded`，直接接入动效时钟门控。
 */
@Stable
class OcclusionVisibilityState internal constructor(
    private val registry: OpaqueOcclusionRegistry,
    private val inspection: Boolean,
) {
    var screenBounds by mutableStateOf(Rect.Zero)
        private set

    var inViewport by mutableStateOf(true)
        private set

    val occluded: Boolean by derivedStateOf {
        !inspection && registry.isFullyCovered(screenBounds)
    }

    val visible: Boolean
        get() = inViewport && !occluded

    internal fun updateBounds(bounds: Rect) {
        val nonEmpty = !bounds.isEmpty
        if (inViewport != nonEmpty) inViewport = nonEmpty
        if (screenBounds != bounds) screenBounds = bounds
    }
}

/** 创建绑定当前 [LocalOpaqueOcclusionRegistry] 的视口与遮挡联合状态。 */
@Composable
fun rememberOcclusionVisibility(): OcclusionVisibilityState {
    val registry = LocalOpaqueOcclusionRegistry.current
    val inspection = LocalInspectionMode.current
    return remember(registry, inspection) { OcclusionVisibilityState(registry, inspection) }
}

/** 将节点屏幕绝对坐标同步到 [OcclusionVisibilityState]，供动效时钟自动感知离屏滚出与前景遮挡。 */
@Composable
fun Modifier.trackOcclusionVisibility(state: OcclusionVisibilityState): Modifier {
    if (LocalInspectionMode.current) return this
    val toScreenBounds = rememberScreenBoundsConverter()
    val latestConverter by rememberUpdatedState(toScreenBounds)
    return this.onGloballyPositioned { coords ->
        state.updateBounds(latestConverter(coords))
    }
}

/** 供跨模块调用方（如 `:desktopApp`）读取当前 [LocalMotionPaused] 暂停信号。 */
@Composable
fun isMotionPaused(): Boolean = LocalMotionPaused.current
