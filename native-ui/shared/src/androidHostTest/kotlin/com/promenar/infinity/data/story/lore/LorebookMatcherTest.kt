package com.promenar.infinity.data.story.lore

import kotlinx.serialization.json.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LorebookMatcherTest {
    @Test fun `世界书三种外形保留未知字段和扩展并可跨格式导出`() {
        val objectJson = """{"label":"夜市","entries":{"7":{"key":["市场"],"keysecondary":["夜"],"comment":"街区","content":"灯","disable":true,"selective":true,"selectiveLogic":3,"position":3,"order":30,"priority":9,"caseSensitive":true,"matchWholeWords":false,"scanDepth":2,"extensions":{"vendor":[1]},"future":42}}}"""
        val book = LorebookCodec.decode(objectJson)
        val entry = book.entries.single()
        assertEquals("7", entry.id)
        assertEquals("街区", entry.name)
        assertEquals(listOf("市场"), entry.primaryKeys)
        assertEquals(listOf("夜"), entry.secondaryKeys)
        assertFalse(entry.enabled)
        assertTrue(entry.selective)
        assertTrue(entry.caseSensitive)
        assertFalse(entry.matchWholeWords)
        assertEquals(2, entry.scanDepth)
        assertEquals(9, entry.priority)
        assertEquals(30, entry.insertionOrder)
        assertEquals(SecondaryLogic.AND_ALL, entry.secondaryLogic)
        assertEquals(LoreInsertionPosition.AFTER_HISTORY, entry.insertionPosition)
        assertEquals(JsonPrimitive(42), entry.rawSpecJson["future"])
        assertEquals(JsonArray(listOf(JsonPrimitive(1))), entry.rawExtensionsJson["vendor"])
        for (format in LorebookFormat.entries) {
            val roundTrip = LorebookCodec.decode(LorebookCodec.encode(book, format))
            assertEquals(book, roundTrip, format.name)
        }
        val embedded = LorebookCodec.decode("""{"spec":"lorebook_v3","data":{"scan_depth":2,"recursive_scanning":true,"entries":[{"id":4,"keys":["守卫"],"content":"口令","enabled":true,"insertion_order":12,"use_regex":true,"position":"after_char"}]}}""")
        assertEquals(2, embedded.scanDepth)
        assertEquals(2, embedded.entriesForBinding(15).single().scanDepth)
        assertEquals(15, embedded.entriesForBinding(15).single().bindOrder)
        assertEquals("4", embedded.entries.single().id)
        assertEquals(JsonPrimitive(true), embedded.entries.single().rawSpecJson["use_regex"])
        assertEquals(embedded, LorebookCodec.decode(LorebookCodec.encode(embedded, LorebookFormat.CHARACTER_BOOK_V3)))
        val array = LorebookCodec.decode("""[{"id":"A","name":"塔","content":"门","visibleRoles":["PLAYER"],"position":"before_char"}]""")
        assertEquals(listOf("PLAYER"), array.entries.single().visibleRoles)
    }

    @Test fun `自动分配的ID避让所有显式ID且重复显式ID可诊断`() {
        val source = """{"entries":[{"content":"旧","key":["门"]},{"id":"0","content":"新","key":["塔"]},{"id":"0-1","content":"已占用"}]}"""
        val book = LorebookCodec.decode(source)
        assertEquals(3, book.entries.map { it.id }.distinct().size)
        assertEquals("0", book.entries[1].id)
        assertEquals(setOf("旧", "新"), match(book.entries, listOf("门 塔")).hits.map { it.entry.content }.toSet())
        assertEquals(book, LorebookCodec.decode(LorebookCodec.encode(book)))
        assertThrows(IllegalArgumentException::class.java) {
            LorebookCodec.decode("""[{"uid":4,"content":"甲"},{"id":"4","content":"乙"}]""")
        }
    }

    @Test fun `格式错误或相互冲突的受众声明会拒绝导入`() {
        for (roles in listOf(
            """"visibleRoles":"GM","extensions":{"visible_roles":["GM"]}""",
            """"visibleRoles":null,"extensions":{"visible_roles":["GM"]}""",
            """"visibleRoles":["PLAYER"],"visible_roles":["GM"]""",
        )) {
            val json = """{"entries":[{"id":"blocked","content":"保密",$roles}]}"""
            assertThrows(IllegalArgumentException::class.java) { LorebookCodec.decode(json) }
        }
    }

    @Test fun `四种次关键词逻辑逐组合检查真值表`() {
        val combinations = listOf("主", "主 a", "主 b", "主 a b")
        val cases = mapOf(
            SecondaryLogic.AND_ANY to listOf(false, true, true, true),
            SecondaryLogic.NOT_ALL to listOf(true, true, true, false),
            SecondaryLogic.NOT_ANY to listOf(true, false, false, false),
            SecondaryLogic.AND_ALL to listOf(false, false, false, true),
        )
        val base = entry("a", "主").copy(selective = true, secondaryKeys = listOf("a", "b"))
        for ((logic, expected) in cases) {
            assertEquals(expected, combinations.map { match(listOf(base.copy(secondaryLogic = logic)), listOf(it)).hits.isNotEmpty() })
        }
        assertTrue(match(listOf(base.copy(secondaryKeys = emptyList())), listOf("主")).hits.isNotEmpty())
        assertTrue(match(listOf(base.copy(selective = false)), listOf("主")).hits.isNotEmpty())
        assertTrue(match(listOf(base), listOf("a b")).hits.isEmpty())
    }

    @Test fun `关键词尊重可见消息顺序 NFKC 大小写 全词和字面匹配`() {
        val base = entry("a", "ＣＡＴ").copy(matchWholeWords = true, scanDepth = 1)
        assertTrue(match(listOf(base), listOf("（cat）")).hits.isNotEmpty())
        for (line in listOf("bobcat", "cat_2", "中cat文", "cat\u0301")) {
            assertTrue(match(listOf(base), listOf(line)).hits.isEmpty(), line)
        }
        assertTrue(match(listOf(base), listOf("cat", "无关新消息")).hits.isEmpty())
        assertTrue(match(listOf(base.copy(caseSensitive = true)), listOf("cat")).hits.isEmpty())
        assertTrue(match(listOf(base.copy(caseSensitive = true)), listOf("CAT")).hits.isNotEmpty())
        assertTrue(match(listOf(entry("b", "(a+)+$")), listOf("aaaa")).hits.isEmpty())
        assertTrue(match(listOf(entry("b", "(a+)+$")), listOf("原样 (a+)+$")).hits.isNotEmpty())
    }

    @Test fun `三层按优先级融合和分组且未授权数据从未参与匹配`() {
        val privateEntry = entry("secret", "owl").copy(constant = true, visibleRoles = listOf("GM"))
        val visible = listOf(
            privateEntry, entry("z", "owl").copy(constant = true, priority = 9),
            entry("b", "owl").copy(constant = true, bindOrder = 2),
            entry("a", "owl").copy(constant = true, bindOrder = 1),
            entry("a0", "owl").copy(constant = true, bindOrder = 1, insertionOrder = -1),
            entry("k", "owl").copy(insertionPosition = LoreInsertionPosition.BEFORE_HISTORY),
            entry("old", "在场人未读的线索"),
            entry("weak"), entry("s"), entry("s2"), entry("disabled").copy(enabled = false),
        ).filter { it.visibleRoles == null || "PLAYER" in it.visibleRoles }
        val result = match(
            visible + visible.single { it.id == "k" }, listOf("owl"),
            mapOf("secret" to 1.0, "z" to 1.0, "s" to .8, "s2" to .9, "weak" to .4, "disabled" to 1.0),
            LorebookBudget(6, 4, .8),
        )
        assertEquals(listOf("z", "a0", "a", "b", "k", "s2"), result.hits.map { it.entry.id })
        assertEquals(listOf(LoreHitReason.CONSTANT, LoreHitReason.KEYWORD, LoreHitReason.SEMANTIC), result.hits.map { it.reason }.distinct())
        assertEquals(listOf("k"), result.byPosition.getValue(LoreInsertionPosition.BEFORE_HISTORY).map { it.entry.id })
        assertEquals(6, result.usedTokens)
    }

    @Test fun `不同绑定里的同名原始ID仍各自召回`() {
        val bindingA = entry("0", "门").copy(bindOrder = 0, content = "甲")
        val bindingB = entry("0", "塔").copy(bindOrder = 1, content = "乙")
        val result = match(listOf(bindingA, bindingB, bindingA), listOf("门 塔"))
        assertEquals(listOf("甲", "乙"), result.hits.map { it.entry.content })
        val bound = LorebookMatcher.match(
            listOf(bindingA, bindingB), emptyList(), { if (it.bindOrder == 1) .85 else null }, LorebookBudget(10, 10),
        ) { 1 }
        assertEquals(listOf("乙"), bound.hits.map { it.entry.content })
    }

    @Test fun `强制召回超窗保留可容纳词条且语义预算可跳过较贵候选`() {
        val required = listOf(entry("a").copy(constant = true), entry("b", "出现"))
        val overflow = match(required, listOf("出现"), budget = LorebookBudget(1, 0))
        assertEquals(LoreBudgetOverflow(2, 1), overflow.overflow)
        assertFalse(overflow.byPosition.isEmpty())
        assertTrue(overflow.degraded)
        assertEquals(1, overflow.trimmedCount)
        assertEquals(listOf("a"), overflow.hits.map { it.entry.id })
        val inputs = listOf(entry("big").copy(content = "12345"), entry("small").copy(content = "12"))
        val result = LorebookMatcher.match(inputs, emptyList(), mapOf("big" to .99, "small" to .8), LorebookBudget(10, 2, .8), String::length)
        assertEquals(listOf("small"), result.hits.map { it.entry.id })
    }

    @Test fun `超大的常驻词条跳过后继续装入后续较小候选`() {
        val tooLarge = entry("long").copy(constant = true, priority = 100, content = "长".repeat(20))
        val short = entry("short").copy(constant = true, content = "小")
        val trigger = entry("key", "城门").copy(content = "线索")
        val result = LorebookMatcher.match(listOf(tooLarge, short, short, trigger), listOf("城门"),
            budget = LorebookBudget(3, 0), estimateTokens = String::length)
        assertEquals(listOf("short", "key"), result.hits.map { it.entry.id })
        assertEquals(3, result.candidateCount)
        assertEquals(1, result.trimmedCount)
        assertEquals(3, result.usedTokens)
        assertTrue(result.degraded)
    }

    private fun entry(id: String, vararg keys: String) = LorebookEntry(id, content = id, primaryKeys = keys.toList())

    private fun match(
        entries: List<LorebookEntry>,
        messages: List<String>,
        scores: Map<String, Double> = emptyMap(),
        budget: LorebookBudget = LorebookBudget(100, 10),
    ) = LorebookMatcher.match(entries, messages, scores, budget) { 1 }
}
