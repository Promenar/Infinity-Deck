package com.promenar.infinity.ui.story

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.StoryStateTarget

internal fun statePartitionKey(target: StoryStateTarget): String = when (target) {
    StoryStateTarget.Shared -> "shared"
    is StoryStateTarget.Card -> target.participantId
}

internal data class TheaterStateDragItem(
    val token: String,
    val originTarget: StoryStateTarget,
    val fieldId: String,
)

internal data class TheaterStateEditSection(
    val target: StoryStateTarget,
    val items: List<TheaterStateDragItem>,
)

internal data class TheaterStateDragDropResult(
    val sourceTarget: StoryStateTarget,
    val fieldId: String,
    val destTarget: StoryStateTarget,
    val destIndex: Int,
    val crossSection: Boolean,
)

/**
 * 导演模式「一纵列分区拖拽编辑列表」的纯状态机。
 *
 * 支持同分区上下重排与跨分区拖放归类（含拖入/拖出空分区）：
 * - 拖拽中在内存实时维护当前分区结构与纵向位移，触发换位或跨区时返回 true 供触感反馈；
 * - 松手仅提交一次原子重排/跨区操作，并保留乐观分区快照避免落盘瞬间的 1 帧回弹闪烁；
 * - 若跨区拖入「世界公开」触发扩大权限确认弹窗，待用户确认前保持预览，取消则无损回滚。
 */
@Stable
internal class TheaterStateDragReorderState {
    var draggingToken: String? by mutableStateOf(null)
        private set

    var dragOffsetY: Float by mutableFloatStateOf(0f)
        private set

    var activeSections: List<TheaterStateEditSection>? by mutableStateOf(null)
        private set

    var pendingSections: List<TheaterStateEditSection>? by mutableStateOf(null)
        private set

    private var originTarget: StoryStateTarget? = null
    private var originIndex: Int = -1
    private var originFieldId: String? = null

    private val itemHeightsPx = mutableMapOf<String, Float>()
    private val headerHeightsPx = mutableMapOf<String, Float>()
    private var emptySlotHeightPx: Float = DEFAULT_EMPTY_SLOT_HEIGHT_PX
    private var itemSpacingPx: Float = DEFAULT_SPACING_PX

    val isDragging: Boolean
        get() = draggingToken != null

    fun updateItemHeight(token: String, heightPx: Float) {
        if (heightPx > 0f) itemHeightsPx[token] = heightPx
    }

    fun updateHeaderHeight(target: StoryStateTarget, heightPx: Float) {
        if (heightPx > 0f) headerHeightsPx[statePartitionKey(target)] = heightPx
    }

    fun updateEmptySlotHeight(heightPx: Float) {
        if (heightPx > 0f) emptySlotHeightPx = heightPx
    }

    fun updateSpacing(spacingPx: Float) {
        if (spacingPx >= 0f) itemSpacingPx = spacingPx
    }

    /** 当前界面应渲染的分区列表（拖拽态 > 待落盘乐观态 > 持久化态）。 */
    fun displaySections(persisted: List<TheaterStateEditSection>): List<TheaterStateEditSection> =
        activeSections ?: pendingSections ?: persisted

    /** 拖拽项当前所处目标分区（用于实时高亮目标分区头）。 */
    fun currentTarget(): StoryStateTarget? {
        val token = draggingToken ?: return null
        val sections = activeSections ?: return null
        return sections.firstOrNull { section -> section.items.any { it.token == token } }?.target
    }

    /** 是否已跨越到与初始分区不同的分区。 */
    fun isCrossSectionActive(): Boolean {
        val current = currentTarget() ?: return false
        val origin = originTarget ?: return false
        return current != origin
    }

    fun startDrag(token: String, persisted: List<TheaterStateEditSection>): Boolean {
        val base = pendingSections ?: persisted
        var foundSection: TheaterStateEditSection? = null
        var foundIndex = -1
        for (section in base) {
            val idx = section.items.indexOfFirst { it.token == token }
            if (idx >= 0) {
                foundSection = section
                foundIndex = idx
                break
            }
        }
        val section = foundSection ?: return false
        val item = section.items[foundIndex]
        val totalFields = base.sumOf { it.items.size }
        if (totalFields < 2 && base.size < 2) return false
        pendingSections = null
        draggingToken = token
        originTarget = section.target
        originIndex = foundIndex
        originFieldId = item.fieldId
        activeSections = base.map { it.copy(items = it.items.toList()) }
        dragOffsetY = 0f
        return true
    }

    /**
     * 累加手指纵向位移并执行同区换位或跨区迁移。
     * @return 是否发生了至少一次位置或分区变化（用于触感反馈）。
     */
    fun onDragDelta(deltaY: Float): Boolean {
        val token = draggingToken ?: return false
        val sectionsSnapshot = activeSections ?: return false
        if (deltaY == 0f) return false

        data class MutableSection(val target: StoryStateTarget, val items: MutableList<TheaterStateDragItem>)

        val working = sectionsSnapshot.map { MutableSection(it.target, it.items.toMutableList()) }.toMutableList()
        var secIdx = working.indexOfFirst { s -> s.items.any { it.token == token } }
        if (secIdx < 0) {
            cancelDrag()
            return false
        }
        var itemIdx = working[secIdx].items.indexOfFirst { it.token == token }
        var offset = dragOffsetY + deltaY
        var moved = false

        // 向下移动：同区下移或跨越至下一分区首项
        while (true) {
            val sec = working[secIdx]
            if (itemIdx < sec.items.lastIndex) {
                val nextToken = sec.items[itemIdx + 1].token
                val step = rowHeight(nextToken) + itemSpacingPx
                if (offset > step * SWAP_THRESHOLD_RATIO) {
                    val item = sec.items.removeAt(itemIdx)
                    sec.items.add(itemIdx + 1, item)
                    itemIdx++
                    offset -= step
                    moved = true
                    continue
                }
            } else if (secIdx < working.lastIndex) {
                val nextSection = working[secIdx + 1]
                val willLeaveEmpty = sec.items.size == 1
                val headerStep = headerHeight(nextSection.target) + itemSpacingPx
                val extraStep = if (willLeaveEmpty) emptySlotHeightPx + itemSpacingPx else 0f
                if (offset > (headerStep + rowHeight(token) * 0.25f) * CROSS_SECTION_RATIO) {
                    val item = sec.items.removeAt(itemIdx)
                    nextSection.items.add(0, item)
                    secIdx++
                    itemIdx = 0
                    offset -= (headerStep + extraStep)
                    moved = true
                    continue
                }
            }
            break
        }

        // 向上移动：同区上移或跨越至上一分区末项
        while (true) {
            val sec = working[secIdx]
            if (itemIdx > 0) {
                val prevToken = sec.items[itemIdx - 1].token
                val step = rowHeight(prevToken) + itemSpacingPx
                if (offset < -step * SWAP_THRESHOLD_RATIO) {
                    val item = sec.items.removeAt(itemIdx)
                    sec.items.add(itemIdx - 1, item)
                    itemIdx--
                    offset += step
                    moved = true
                    continue
                }
            } else if (secIdx > 0) {
                val prevSection = working[secIdx - 1]
                val prevWasEmpty = prevSection.items.isEmpty()
                val headerStep = headerHeight(sec.target) + itemSpacingPx
                val extraStep = if (prevWasEmpty) emptySlotHeightPx + itemSpacingPx else 0f
                if (offset < -(headerStep + rowHeight(token) * 0.25f) * CROSS_SECTION_RATIO) {
                    val item = sec.items.removeAt(itemIdx)
                    prevSection.items.add(item)
                    secIdx--
                    itemIdx = prevSection.items.lastIndex
                    offset += (headerStep + extraStep)
                    moved = true
                    continue
                }
            }
            break
        }

        // 首尾边界钳制
        val atVeryTop = secIdx == 0 && itemIdx == 0
        val atVeryBottom = secIdx == working.lastIndex && itemIdx == working[secIdx].items.lastIndex
        if (atVeryTop && offset < 0f) offset = 0f
        if (atVeryBottom && offset > 0f) offset = 0f

        if (moved) {
            activeSections = working.map { TheaterStateEditSection(it.target, it.items.toList()) }
        }
        dragOffsetY = offset
        return moved
    }

    /** 结束拖拽并返回待提交结果；若最终回到原点则返回 null。 */
    fun finishDrag(): TheaterStateDragDropResult? {
        val token = draggingToken ?: return null
        val sections = activeSections ?: return null
        val source = originTarget
        val fieldId = originFieldId
        val startIdx = originIndex

        var destTarget: StoryStateTarget? = null
        var destIndex = -1
        for (section in sections) {
            val idx = section.items.indexOfFirst { it.token == token }
            if (idx >= 0) {
                destTarget = section.target
                destIndex = idx
                break
            }
        }

        draggingToken = null
        dragOffsetY = 0f
        originTarget = null
        originIndex = -1
        originFieldId = null
        activeSections = null

        if (source == null || fieldId == null || destTarget == null || destIndex < 0) return null
        val crossSection = destTarget != source
        if (!crossSection && destIndex == startIdx) return null

        pendingSections = sections
        return TheaterStateDragDropResult(
            sourceTarget = source,
            fieldId = fieldId,
            destTarget = destTarget,
            destIndex = destIndex,
            crossSection = crossSection,
        )
    }

    fun cancelDrag() {
        draggingToken = null
        dragOffsetY = 0f
        originTarget = null
        originIndex = -1
        originFieldId = null
        activeSections = null
    }

    fun clearPending() {
        pendingSections = null
    }

    fun reconcilePersisted(persisted: List<TheaterStateEditSection>) {
        val allFieldIds = persisted.flatMap { sec -> sec.items.map { it.fieldId } }.toSet()
        val activeField = originFieldId
        if (draggingToken != null) {
            if (activeField != null && activeField !in allFieldIds) {
                cancelDrag()
            }
            return
        }
        val pending = pendingSections ?: return
        val pendingSig = pending.map { it.target to it.items.map { item -> item.fieldId } }
        val persistedSig = persisted.map { it.target to it.items.map { item -> item.fieldId } }
        if (pendingSig == persistedSig) {
            pendingSections = null
        } else {
            // 外部新增/删除字段时立即以最新持久化结构为准
            val pendingAll = pending.flatMap { s -> s.items.map { it.fieldId } }.toSet()
            if (pendingAll != allFieldIds) {
                pendingSections = null
            }
        }
    }

    private fun rowHeight(token: String): Float = itemHeightsPx[token] ?: DEFAULT_ROW_HEIGHT_PX

    private fun headerHeight(target: StoryStateTarget): Float =
        headerHeightsPx[statePartitionKey(target)] ?: DEFAULT_HEADER_HEIGHT_PX

    companion object {
        private const val SWAP_THRESHOLD_RATIO = 0.5f
        private const val CROSS_SECTION_RATIO = 0.65f
        private const val DEFAULT_ROW_HEIGHT_PX = 160f
        private const val DEFAULT_HEADER_HEIGHT_PX = 100f
        private const val DEFAULT_EMPTY_SLOT_HEIGHT_PX = 120f
        private const val DEFAULT_SPACING_PX = 18f
    }
}

internal fun isCrossSectionWideningToPublic(
    sourceTarget: StoryStateTarget,
    destTarget: StoryStateTarget,
): Boolean = sourceTarget != StoryStateTarget.Shared && destTarget == StoryStateTarget.Shared

internal fun defaultTargetHintLabel(target: StoryStateTarget): String = when (target) {
    StoryStateTarget.Shared -> "shared"
    StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> STORY_PLAYER_CARD_ID
    is StoryStateTarget.Card -> target.participantId
}
