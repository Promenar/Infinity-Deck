package com.promenar.infinity.ui.files

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.ui.files.state.FileManagerController
import com.promenar.infinity.ui.files.state.FileManagerUiState
import com.promenar.infinity.ui.files.state.parentFilePath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

internal data class WorkspaceTreeRow(
    val item: FileItem,
    val depth: Int,
    val expanded: Boolean,
    val loading: Boolean,
    val visibleChildCount: Int?,
    val reveal: Modifier = Modifier,
)

internal fun branchRowFraction(progress: Float, index: Int, count: Int): Float =
    (progress * count - index).coerceIn(0f, 1f)

/** 同一分支只移动一条裁切边界。后续行按真实占位排版，避免逐行弹簧路径相交。 */
private data class BranchMotion(
    val progress: Animatable<Float, AnimationVector1D>,
    val closing: Boolean,
) {
    fun slice(index: Int, count: Int) = Modifier.clipToBounds().layout { measurable, constraints ->
        val row = measurable.measure(constraints)
        val shown = (row.height * branchRowFraction(progress.value, index, count)).roundToInt()
        layout(row.width, shown) { row.placeRelative(0, 0) }
    }
}


/** 子项只取同一位置的直接下级，防止越级、重复键与递归回环。 */
internal fun workspaceTreeRows(
    items: List<FileItem>,
    expanded: Map<String, List<FileItem>?>,
): List<WorkspaceTreeRow> = buildList {
    fun appendLevel(level: List<FileItem>, depth: Int) {
        for (item in level) {
            val ref = item.ref
            val open = item.isDirectory && ref.path in expanded
            val children = if (!open) null else expanded[ref.path]?.filter {
                it.ref.locationId == ref.locationId && it.ref.path != ref.path && parentFilePath(it.ref.path) == ref.path
            }?.distinctBy { it.ref }
            add(WorkspaceTreeRow(item, depth, open, open && children == null, children?.size))
            if (children != null) appendLevel(children, depth + 1)
        }
    }
    appendLevel(items, 0)
}

/** 窄窗优先给名称、状态和菜单保留横向空间。 */
internal fun workspaceIndentDp(depth: Int, widthDp: Int): Int =
    (depth * 16).coerceAtMost((widthDp - 200).coerceAtLeast(0))

/** 多选只作用于同一目录。长按树的子项时先进入父目录，确认仍在该页且文件仍存在再选择。 */
internal suspend fun FileManagerController.selectTreeItem(item: FileItem) {
    val parent = parentFilePath(item.ref.path)
    val current = state.value
    if (current.location?.id != item.ref.locationId || current.search != null || current.selecting) return
    openLocation(item.ref.locationId, parent)
    val loaded = state.first {
        it.location?.id != item.ref.locationId || it.path != parent || it.search != null || !it.loading
    }
    if (loaded.location?.id == item.ref.locationId && loaded.path == parent &&
        loaded.loadError == null && loaded.search == null && !loaded.selecting
    ) {
        loaded.items.firstOrNull { it.ref == item.ref }?.let(::toggleSelection)
    }
}

/** 生命周期跟随所在位置与目录，单栏推入预览时保留已展开内容和滚动锚点。 */
internal class WorkspaceTreeState {
    val listState = LazyListState()
    private val expanded = mutableStateMapOf<String, List<FileItem>?>()

    private val motions = mutableStateMapOf<String, BranchMotion>()
    val animating: Boolean get() = motions.isNotEmpty()

    fun toggle(item: FileItem) {
        val path = item.ref.path
        val active = motions[path]
        when {
            active != null -> motions[path] = active.copy(closing = !active.closing)
            path !in expanded -> expanded[path] = null
            expanded[path].isNullOrEmpty() -> collapse(path)
            else -> motions[path] = BranchMotion(Animatable(1f), closing = true)
        }
    }

    private fun collapse(path: String) {
        expanded.keys.filter { it == path || it.startsWith("$path/") }.forEach {
            expanded.remove(it)
            motions.remove(it)
        }
    }

    @Composable
    fun rows(state: FileManagerUiState, controller: FileManagerController): List<WorkspaceTreeRow> {
        val animate = rememberAnimationsEnabled()
        val snapshot = expanded.toMap()
        val rows = remember(state.items, snapshot) { workspaceTreeRows(state.items, snapshot) }
        // 每个展开目录仅一项读取任务，折叠、切位置或刷新时由组合生命周期取消旧请求。
        val openRows = remember(rows) { rows.filter { it.expanded } }
        if (!state.loading && state.loadError == null && !state.selecting) {
            for (row in openRows) {
                val ref = row.item.ref
                key(ref) {
                    LaunchedEffect(controller, state.items, state.sort, state.showHidden, state.notice) {
                        val children = try {
                            controller.listChildren(ref.locationId, ref.path)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            null
                        }
                        currentCoroutineContext().ensureActive()
                        val current = controller.state.value
                        if (ref.path !in expanded || current.location?.id != ref.locationId ||
                            current.path != state.path || current.selecting || current.search != null
                        ) return@LaunchedEffect
                        if (children != null) {
                            if (animate && children.isNotEmpty() && expanded[ref.path] == null) {
                                motions[ref.path] = BranchMotion(Animatable(0f), closing = false)
                            }
                            expanded[ref.path] = children
                        } else {
                            collapse(ref.path)
                            // 首次展开不受支持或读取失败时由原目录页处理导航和错误提示。
                            if (row.loading) controller.open(row.item)
                        }
                    }
                }
            }
        }
        val active = motions.toMap()
        for ((path, motion) in active) {
            LaunchedEffect(path, motion, animate) {
                if (animate) motion.progress.animateTo(
                    if (motion.closing) 0f else 1f,
                    tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.Standard),
                )
                if (motions[path] == motion) {
                    if (motion.closing) collapse(path) else motions.remove(path)
                }
            }
        }
        if (state.selecting) return remember(state.items) { workspaceTreeRows(state.items, emptyMap()) }
        if (active.isEmpty() || !animate) return rows
        val minHeight = with(LocalDensity.current) { InfinitySpacing.MinimumTouchTarget.roundToPx() }
        // 只给一屏和两行预取区分配过渡，零高度时仍保持长目录的惰性组合。
        return remember(rows, active, minHeight) {
            val limit = (listState.layoutInfo.viewportSize.height / minHeight.coerceAtLeast(1) + 2).coerceAtLeast(2)
            buildList {
                var i = 0
                while (i < rows.size) {
                    val row = rows[i++]
                    val motion = active[row.item.ref.path]
                    add(if (motion?.closing == true) row.copy(expanded = false) else row)
                    if (motion == null) continue
                    val start = i
                    while (i < rows.size && rows[i].depth > row.depth) i++
                    val count = minOf(i - start, limit)
                    repeat(count) { n -> add(rows[start + n].copy(reveal = motion.slice(n, count))) }
                }
            }
        }
    }
}
