package com.promenar.infinity.data.story.dice

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class StoryDiceEngineTest {
    private fun dice(vararg results: Int): StoryDiceEngine {
        val draws = results.iterator()
        return StoryDiceEngine { bound -> (draws.nextInt() - 1).also { assertTrue(it in 0 until bound) } }
    }

    @Test fun `复合项 保留最高最低与符号`() {
        assertEquals(22L, dice(12, 2, 5).roll("1d20+2d6+3").selected.total)
        val kept = dice(2, 6, 3, 6).roll("4d6kh3").selected
        assertEquals(15L, kept.total)
        assertEquals(listOf(false, true, true, true), kept.terms.single().dice.map { it.kept })
        assertEquals(2L, dice(11, 4).roll("2d20kl1-2").selected.total)
        assertEquals(-7L, dice(6).roll("- 1d6 - 1").selected.total)
    }

    @Test fun `优劣势按检定方向选取完整试掷`() {
        for ((mode, high, low) in listOf(
            Triple(StoryDiceMode.ADVANTAGE, 17L, 4L),
            Triple(StoryDiceMode.DISADVANTAGE, 4L, 17L),
        )) {
            val dc = dice(4, 17).roll("1d20", mode, dc = 10)
            val skill = dice(4, 17).roll("1d20", mode, skillValue = 10)
            assertEquals(listOf(4L, 17L), dc.attempts.map { it.total })
            assertEquals(high, dc.selected.total)
            assertEquals(low, skill.selected.total)
            assertEquals(high >= 10, dc.success)
            assertEquals(low <= 10, skill.success)
            assertEquals(high, dice(4, 17).roll("1d20", mode).selected.total)
        }
    }

    @Test fun `参考大成功大失败只使用选中天然点数`() {
        assertEquals(StoryDiceCritical.SUCCESS, dice(1, 20).roll("1d20+3", StoryDiceMode.ADVANTAGE, dc = 30).critical)
        assertEquals(StoryDiceCritical.FAILURE, dice(1).roll("1d20", dc = 0).critical)
        assertEquals(StoryDiceCritical.SUCCESS, dice(1).roll("1d100", skillValue = 50).critical)
        assertEquals(StoryDiceCritical.FAILURE, dice(100).roll("1d100", skillValue = 100).critical)
        assertNull(dice(20, 20).roll("2d20").critical)
    }

    @Test fun `超界输入全部在随机抽样前拒绝`() {
        val engine = StoryDiceEngine { error("错误输入不应消耗随机数") }
        for (expression in listOf(
            "", "5", "d6", "0d6", "101d6", "1d1", "1d1000001", "1d6kh0", "1d6kl2",
            "1d6+1000001", "1d6-1000001", "92233720368547758080d6", "1d6+92233720368547758080",
            "1d6++2", "1d6*2", "1d6+",
            "1d6" + "+0".repeat(16), "100d2+100d2+57d2",
        )) {
            assertThrows(IllegalArgumentException::class.java, { engine.roll(expression) }, expression)
        }
        assertThrows(IllegalArgumentException::class.java) { engine.roll("100d2+29d2", StoryDiceMode.ADVANTAGE) }
        assertThrows(IllegalArgumentException::class.java) { engine.roll("1d20", dc = 2, skillValue = 2) }
    }

    @Test fun `恰好达到上限的骰式仍可执行`() {
        var draws = 0
        val engine = StoryDiceEngine { bound -> draws++; bound - 1 }
        assertEquals(101_000_000L, engine.roll("100d1000000+1000000" + "+0".repeat(14)).selected.total)
        engine.roll("100d2+28d2", StoryDiceMode.DISADVANTAGE)
        assertEquals(356, draws)
    }

    @Test fun `暗骰只允许在场GM接收且玩家对象没有点数`() {
        assertThrows(IllegalArgumentException::class.java) { dice().roll("1d20", secret = true) }
        val engine = dice(13, 7)
        val roll = engine.roll("1d20", dc = 12, secret = true, hasPresentGm = true)
        assertEquals(listOf("GM"), roll.audience)
        assertEquals(StoryDiceUi.Hidden, engine.projectForUi(roll, false))
        assertEquals(StoryDiceUi.Full(roll), engine.projectForUi(roll, true))
        val public = engine.roll("1d20")
        assertEquals(StoryDiceUi.Full(public), engine.projectForUi(public, false))
    }
}
