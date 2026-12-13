package com.promenar.infinity.ui.story

import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.StoryStateTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TheaterStateDragReorderStateTest {

    private fun item(target: StoryStateTarget, id: String) = TheaterStateDragItem(
        token = "${statePartitionKey(target)}::$id",
        originTarget = target,
        fieldId = id,
    )

    private val shared = StoryStateTarget.Shared
    private val player = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
    private val actor = StoryStateTarget.Card("seat-suwan")
    private val emptyActor = StoryStateTarget.Card("seat-laozhao")

    @Test
    fun sameSectionDragReordersAndReconcilesPersisted() {
        val state = TheaterStateDragReorderState().apply {
            updateSpacing(10f)
        }
        val persisted = listOf(
            TheaterStateEditSection(player, listOf(item(player, "f1"), item(player, "f2"), item(player, "f3"))),
        )
        listOf("f1", "f2", "f3").forEach { state.updateItemHeight("${statePartitionKey(player)}::$it", 100f) }

        val token1 = "${statePartitionKey(player)}::f1"
        assertTrue(state.startDrag(token1, persisted))
        assertFalse(state.isCrossSectionActive())

        // 下移超过两行阈值，f1 移至末尾（index 2）
        assertTrue(state.onDragDelta(120f))
        assertTrue(state.onDragDelta(120f))
        assertEquals(listOf("f2", "f3", "f1"), state.displaySections(persisted).single().items.map { it.fieldId })

        val result = state.finishDrag()
        assertNotNull(result)
        assertEquals(player, result!!.sourceTarget)
        assertEquals(player, result.destTarget)
        assertEquals("f1", result.fieldId)
        assertEquals(2, result.destIndex)
        assertFalse(result.crossSection)

        // 落盘前保留乐观快照
        assertNotNull(state.pendingSections)
        // 持久化匹配后自动收敛
        val updatedPersisted = listOf(
            TheaterStateEditSection(player, listOf(item(player, "f2"), item(player, "f3"), item(player, "f1"))),
        )
        state.reconcilePersisted(updatedPersisted)
        assertNull(state.pendingSections)
    }

    @Test
    fun crossSectionDragMovesDownIntoNextPartitionAndUpIntoEmptyPartition() {
        val state = TheaterStateDragReorderState().apply {
            updateSpacing(10f)
            updateHeaderHeight(shared, 80f)
            updateHeaderHeight(player, 80f)
            updateHeaderHeight(emptyActor, 80f)
            updateEmptySlotHeight(90f)
        }
        val persisted = listOf(
            TheaterStateEditSection(shared, listOf(item(shared, "place"), item(shared, "cap"))),
            TheaterStateEditSection(player, listOf(item(player, "hp"))),
            TheaterStateEditSection(emptyActor, emptyList()),
        )
        state.updateItemHeight("${statePartitionKey(shared)}::place", 100f)
        state.updateItemHeight("${statePartitionKey(shared)}::cap", 100f)
        state.updateItemHeight("${statePartitionKey(player)}::hp", 100f)

        // 将 shared 的 cap 向下跨区拖入 player 首位
        val capToken = "${statePartitionKey(shared)}::cap"
        assertTrue(state.startDrag(capToken, persisted))
        assertTrue(state.onDragDelta(120f))
        assertTrue(state.isCrossSectionActive())
        assertEquals(player, state.currentTarget())
        val drop1 = state.finishDrag()
        assertNotNull(drop1)
        assertEquals(shared, drop1!!.sourceTarget)
        assertEquals(player, drop1.destTarget)
        assertEquals(0, drop1.destIndex)
        assertTrue(drop1.crossSection)

        // 再把 player 的 hp 向下拖入空分区 emptyActor
        val persisted2 = listOf(
            TheaterStateEditSection(shared, listOf(item(shared, "place"))),
            TheaterStateEditSection(player, listOf(item(player, "cap"), item(player, "hp"))),
            TheaterStateEditSection(emptyActor, emptyList()),
        )
        state.clearPending()
        val hpToken = "${statePartitionKey(player)}::hp"
        assertTrue(state.startDrag(hpToken, persisted2))
        assertTrue(state.onDragDelta(130f))
        assertEquals(emptyActor, state.currentTarget())
        val drop2 = state.finishDrag()
        assertNotNull(drop2)
        assertEquals(emptyActor, drop2!!.destTarget)
        assertEquals(0, drop2.destIndex)
        assertTrue(drop2.crossSection)
    }

    @Test
    fun crossSectionDragUpwardToSharedDetectsWideningAndCancelRollsBack() {
        val state = TheaterStateDragReorderState().apply {
            updateSpacing(10f)
            updateHeaderHeight(shared, 80f)
            updateHeaderHeight(player, 80f)
        }
        val persisted = listOf(
            TheaterStateEditSection(shared, listOf(item(shared, "place"))),
            TheaterStateEditSection(player, listOf(item(player, "secret_cap"))),
        )
        state.updateItemHeight("${statePartitionKey(shared)}::place", 100f)
        state.updateItemHeight("${statePartitionKey(player)}::secret_cap", 100f)

        val token = "${statePartitionKey(player)}::secret_cap"
        assertTrue(state.startDrag(token, persisted))
        assertTrue(state.onDragDelta(-120f))
        assertEquals(shared, state.currentTarget())
        assertTrue(isCrossSectionWideningToPublic(player, shared))

        // 取消拖拽应完全回到原顺序
        state.cancelDrag()
        assertFalse(state.isDragging)
        assertEquals(listOf("place"), state.displaySections(persisted)[0].items.map { it.fieldId })
        assertEquals(listOf("secret_cap"), state.displaySections(persisted)[1].items.map { it.fieldId })
    }

    @Test
    fun dragBackToOriginReturnsNull() {
        val state = TheaterStateDragReorderState().apply { updateSpacing(10f) }
        val persisted = listOf(
            TheaterStateEditSection(actor, listOf(item(actor, "affection"), item(actor, "trust"))),
        )
        state.updateItemHeight("${statePartitionKey(actor)}::affection", 100f)
        state.updateItemHeight("${statePartitionKey(actor)}::trust", 100f)

        val token = "${statePartitionKey(actor)}::affection"
        assertTrue(state.startDrag(token, persisted))
        assertTrue(state.onDragDelta(90f))
        assertTrue(state.onDragDelta(-90f))
        assertNull(state.finishDrag())
        assertNull(state.pendingSections)
    }
}
