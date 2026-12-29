package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.orchestration.StoryRoomBackdropItem
import org.junit.Test

class TheaterLobbyCastTest {
    private val scene = StoryRoomBackdropItem("scene", isPortrait = false)
    private val a = StoryRoomBackdropItem("a")
    private val b = StoryRoomBackdropItem("b")
    private val c = StoryRoomBackdropItem("c")

    @Test
    fun `续演优先第一位角色且窄屏保留双人 原数据顺序不变`() {
        val source = listOf(scene, a, b, c)
        assertThat(theaterLobbyCast(listOf(source), narrow = false).single()).containsExactly(b, c, a).inOrder()
        assertThat(theaterLobbyCast(listOf(source), narrow = true).single()).containsExactly(b, a).inOrder()
        assertThat(source).containsExactly(scene, a, b, c).inOrder()
    }

    @Test
    fun `重复卡司依次展示不同角色且结果稳定`() {
        val rows = List(7) { listOf(scene, a, b, c) }
        val cast = theaterLobbyCast(rows, narrow = false)
        assertThat(cast.map { it.last() }).containsExactly(a, c, b, a, c, b, a).inOrder()
        assertThat(theaterLobbyCast(rows, narrow = false)).isEqualTo(cast)
        cast.drop(1).forEach { assertThat(it).containsExactly(scene, a, b, c) }
    }

    @Test
    fun `不同组合优先错开最近面孔 无图与单景不借用其他房间`() {
        val rows = listOf(listOf(a), listOf(b, a), emptyList(), listOf(scene), listOf(scene, c, c, a.copy(path = " ")))
        val cast = theaterLobbyCast(rows, narrow = true)
        assertThat(cast).containsExactly(listOf(a), listOf(a, b), emptyList<StoryRoomBackdropItem>(), listOf(scene), listOf(scene, c)).inOrder()
    }
}
