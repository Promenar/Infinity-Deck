package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class StoryStateRuleEngineTest {
    private val engine = StoryStateRuleEngine
    private val shared = StoryStateTarget.Shared
    private val first = StoryStateTarget.Card("a")
    private val second = StoryStateTarget.Card("b")
    private val player = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)

    @Test fun `三个模板按快照精确计算并仅提交一次`() {
        val base = envelope(
            field("energy", 0.2), field("supply", 0.1), field("delta", 1),
            field("word", "未知", "text"), field("meter", """{"current":0,"max":2}""", "meter"),
            field("clock", """{"current":0.2,"max":0.3,"status":"ACTIVE","deadline":"明日","on_trigger":"响铃"}""", "clock"),
            field("sum", 0),
        ).copy(revision = 8)
        val rules = listOf(
            delta(ref("delta"), -5.0, minValue = -2.0),
            delta(ref("clock"), 0.1, id = "advance"),
            StoryStateRule.ThresholdLabel("label", "阶段", ref("word"), ref("energy"),
                listOf(StoryRuleThresholdBand(0.1, "低"), StoryRuleThresholdBand(0.2, "中")), "高"),
            linear(ref("sum"), ref("energy"), ref("supply"), bias = 0.1),
            linear(ref("meter"), ref("energy"), bias = 10.0, maxValue = 6.0, id = "meter"),
        )
        val board = rules.fold(base, engine::addOrUpdateRule)
        assertEquals(emptyList<String>(), engine.validateRules(board))
        val applied = engine.applyRules(board, now = 77)
        assertEquals(9L, applied.nextEnvelope.revision)
        assertEquals(listOf("delta", "advance", "label", "linear", "meter"), applied.appliedChanges.map { it.ruleId })
        assertEquals(JsonPrimitive(-2), applied.value("delta"))
        assertEquals(JsonPrimitive("中"), applied.value("word"))
        assertEquals(JsonPrimitive(0.4), applied.value("sum"))
        assertEquals(json("""{"current":2,"max":2}"""), applied.value("meter"))
        assertEquals(json("""{"current":0.3,"max":0.3,"status":"TRIGGERED","deadline":"明日","on_trigger":"响铃"}"""), applied.value("clock"))
        assertEquals(77L, applied.nextEnvelope.shared.board.fields.first { it.key == "clock" }.updatedAt)
        assertEquals(0L, applied.nextEnvelope.shared.board.fields.first { it.key == "energy" }.updatedAt)
        assertEquals(JsonPrimitive(1), base.shared.board.fields.first { it.key == "delta" }.value)
    }

    @Test fun `区间无匹配可用后备标签 无后备和语义数值相同保持原版`() {
        val base = envelope(field("source", 3), field("label", "等待", "text"), field("same", json("3.00")))
        val label = StoryStateRule.ThresholdLabel("label", "阶段", ref("label"), ref("source"), listOf(StoryRuleThresholdBand(2.0, "低")))
        val board = base.copy(rules = listOf(label, linear(ref("same"), ref("source"))))
        val unchanged = engine.applyRules(board, now = 10, isPublicTurn = false)
        assertSame(board, unchanged.nextEnvelope)
        assertEquals("", unchanged.publicSummary)
        assertEquals("", unchanged.gmSummary)
        assertEquals(emptyList<StoryStateRuleAppliedChange>(), unchanged.appliedChanges)
        val fallback = engine.applyRules(engine.addOrUpdateRule(board, label.copy(fallbackLabel = "高")), 11, isPublicTurn = false)
        assertEquals(JsonPrimitive("高"), fallback.value("label"))
    }

    @Test fun `线性和逐项使用权重并支持时钟和进度条作为源`() {
        val base = envelope(
            field("a", 0.1), field("b", 0.3), field("result", 0),
            field("meter", """{"current":0.2,"max":2}""", "meter"),
            field("clock", """{"current":0.4,"max":2,"status":"ACTIVE"}""", "clock"),
        )
        val rule = StoryStateRule.LinearSum("weighted", "加权", ref("result"), listOf(
            StoryRuleWeightedTerm(ref("a"), 0.2),
            StoryRuleWeightedTerm(ref("b"), -0.2),
            StoryRuleWeightedTerm(ref("meter"), 0.5),
            StoryRuleWeightedTerm(ref("clock"), 0.3),
        ), bias = -0.01)
        val board = engine.addOrUpdateRule(base, rule)
        assertEquals(JsonPrimitive(0.17), engine.applyRules(board, 3).value("result"))
    }

    @Test fun `衰减只在公开回合推进 并区分缺席角色 玩家与已取消时钟`() {
        val clock = field("timer", """{"current":2,"max":2,"status":"TRIGGERED"}""", "clock")
        val cancelled = field("cancel", """{"current":1,"max":2,"status":"CANCELLED"}""", "clock")
        val board = envelope(clock, cancelled, field("fixed", 2), field("meter", """{"current":1,"max":2}""", "meter")).copy(
            cards = listOf(card(first, field("present", 4), field("always", 4)),
                storyPlayerStateCard(StateBoard("主角", listOf(field("score", 4))))),
            rules = listOf(delta(ref("timer"), -1.0), delta(ref("cancel"), 1.0, "cancel"),
                delta(ref("fixed"), 1.0, "fixed").copy(enabled = false),
                delta(ref("meter"), -10.0, "meter", maxValue = -2.0),
                delta(ref("present", first), -1.0, "present"),
                delta(ref("always", first), -1.0, "always").copy(onlyWhenActorPresent = false),
                delta(ref("score", player), -1.0, "player")),
        )
        assertSame(board, engine.applyRules(board, 3, isPublicTurn = false).nextEnvelope)
        val absent = engine.applyRules(board, 3, presentActorIds = emptySet())
        assertEquals(setOf("timer", "meter", "always", "score"), absent.appliedChanges.map { it.key }.toSet())
        assertEquals(json("""{"current":1,"max":2,"status":"ACTIVE"}"""), absent.value("timer"))
        assertEquals(json("""{"current":0,"max":2}"""), absent.value("meter"))
        assertEquals(cancelled.value, absent.value("cancel"))
        assertTrue(engine.applyRules(board, 3, presentActorIds = setOf("a")).appliedChanges.any { it.key == "present" })
        assertTrue(engine.applyRules(board, 3).appliedChanges.any { it.key == "present" })
    }

    @Test fun `派生规则按所有可见域组合比较真实受众集合`() {
        val domains = listOf(
            Domain(shared, StoryStateFieldVisibility.PUBLIC, null),
            Domain(first, StoryStateFieldVisibility.ACTOR_PLAYER, setOf("a", "PLAYER", "GM")),
            Domain(player, StoryStateFieldVisibility.PLAYER_PRIVATE, setOf("PLAYER", "GM")),
            Domain(first, StoryStateFieldVisibility.ACTOR_SECRET, setOf("a", "GM")),
            Domain(first, StoryStateFieldVisibility.GM_ONLY, setOf("GM")),
            Domain(second, StoryStateFieldVisibility.ACTOR_PLAYER, setOf("b", "PLAYER", "GM")),
            Domain(second, StoryStateFieldVisibility.ACTOR_SECRET, setOf("b", "GM")),
            Domain(second, StoryStateFieldVisibility.GM_ONLY, setOf("GM")),
        )
        for (source in domains) for (target in domains) {
            val board = scoped(source, "source", 7, scoped(target, "target", 0))
            val definition = linear(ref("target", target.target), ref("source", source.target))
            val allowed = source.recipients == null || (target.recipients != null && source.recipients.containsAll(target.recipients))
            val described = "$source -> $target"
            assertEquals(described, allowed, engine.validateRules(board, listOf(definition)).isEmpty())
            val result = engine.applyRules(board.copy(rules = listOf(definition)), 7)
            assertEquals(described, allowed, result.appliedChanges.isNotEmpty())
            if (allowed) {
                assertEquals(target.recipients == null, result.appliedChanges.single().isPublic)
                assertEquals(target.recipients == null, result.publicSummary.isNotEmpty())
                assertTrue(result.gmSummary.contains("target"))
            }
        }
    }

    @Test fun `校验拒绝链路 环路 重名 重复目标和无效参数`() {
        val board = envelope(field("a", 1), field("b", 0), field("c", 0), field("words", "", "text"))
        val ab = linear(ref("b"), ref("a"))
        val invalid = listOf(
            listOf(linear(ref("a"), ref("a"))),
            listOf(ab, linear(ref("a"), ref("b"), id = "other")),
            listOf(ab, linear(ref("c"), ref("b"), id = "other")),
            listOf(ab, delta(ref("b"), 1.0, id = "other")),
            listOf(ab, linear(ref("c"), ref("a"))),
            listOf(linear(ref("words"), ref("a"))),
            listOf(linear(ref("c"), ref("words"))),
            listOf(linear(ref("c"), ref("missing"))),
            listOf(linear(ref("c"), *Array(5) { ref("a") })),
            listOf(linear(ref("c"))),
            listOf(linear(ref("c"), ref("a"), bias = Double.NaN)),
            listOf(StoryStateRule.LinearSum("weights", "求和", ref("c"),
                listOf(StoryRuleWeightedTerm(ref("a"), Double.POSITIVE_INFINITY)))),
            listOf(delta(ref("a"), 1.0, minValue = 2.0, maxValue = 1.0)),
            listOf(delta(ref("a"), 1000000000001.0)),
            listOf(delta(ref("a"), 1.0, id = "x".repeat(65))),
            listOf(delta(ref("a"), 1.0).copy(name = "名".repeat(61))),
            listOf(StoryStateRule.ThresholdLabel("bad", "区间", ref("words"), ref("a"),
                listOf(StoryRuleThresholdBand(1.0, "甲"), StoryRuleThresholdBand(1.0, "乙")))),
            listOf(StoryStateRule.ThresholdLabel("bad", "区间", ref("words"), ref("a"),
                (1..21).map { StoryRuleThresholdBand(it.toDouble(), "甲") })),
            listOf(StoryStateRule.ThresholdLabel("bad", "区间", ref("words"), ref("a"),
                listOf(StoryRuleThresholdBand(1.0, "甲")), "字".repeat(2001))),
        )
        for (rules in invalid) assertFalse(rules.toString(), engine.validateRules(board, rules).isEmpty())
        val tooMany = envelope(*Array(21) { field("key$it", 0) })
            .copy(rules = List(21) { delta(ref("key$it"), 1.0, id = "id$it") })
        assertTrue(engine.validateRules(tooMany).any { "20" in it })
        assertSame(tooMany, engine.applyRules(tooMany, 1).nextEnvelope)
        assertThrows(IllegalArgumentException::class.java) { engine.requireValidRules(board.copy(rules = invalid.first())) }
        val directed = board.copy(rules = invalid[2])
        assertSame(directed, engine.applyRules(directed, 1).nextEnvelope)
    }

    @Test fun `稳定标识解析手动键与三类跳过键 并拒绝含糊引用`() {
        val original = envelope(field("source", 2), field("physical", 0))
        val aliases = original.shared.copy(fieldIds = mapOf("physical" to "stable-id"), fieldKeys = mapOf("physical" to "display"))
        val rule = linear(StoryStateFieldRef(shared, "旧名", "stable-id"), ref("source"))
        val board = engine.addOrUpdateRule(original.copy(shared = aliases), rule)
        val change = engine.applyRules(board, 12).appliedChanges.single()
        assertEquals("stable-id", change.fieldId)
        assertEquals("display", change.key)
        val manual = board.copy(shared = aliases.copy(board = aliases.board.copy(manualKeys = listOf("physical"))))
        assertSame(manual, engine.applyRules(manual, 12).nextEnvelope)
        for (alias in listOf("physical", "display", "stable-id")) {
            for (skip in listOf(alias, engine.skipKey(shared, alias))) {
                assertSame(board, engine.applyRules(board, 12, skipFieldKeys = setOf(skip)).nextEnvelope)
            }
        }
        val missingId = rule.copy(target = StoryStateFieldRef(shared, "physical", "missing"))
        assertFalse(engine.validateRules(board, listOf(missingId)).isEmpty())
        val ambiguous = board.copy(shared = aliases.copy(
            board = aliases.board.copy(fields = aliases.board.fields + field("shadow", 0)),
            fieldKeys = aliases.fieldKeys + ("shadow" to "display"),
        ))
        assertFalse(engine.validateRules(ambiguous, listOf(rule.copy(target = ref("display")))).isEmpty())
        assertEquals(emptyList<StoryStateRule>(), engine.removeRule(board, rule.id).rules)
        assertEquals(listOf(rule.copy(name = "更新")), engine.addOrUpdateRule(board, rule.copy(name = "更新")).rules)
    }

    @Test fun `执行期复核字段删除 类型变化与 ACL 窄化并保留授权摘要`() {
        val board = envelope(field("signal", 9), field("published", 0), field("safe", 0), field("removed", 6),
            field("broken", 0), field("formerlyNumeric", 5), field("wrongType", 0)).copy(
            cards = listOf(card(first, field("dark", 3)).copy(fieldAcl = mapOf("dark" to
                StoryFieldAcl(StoryVisibility.SECRET, listOf("GM"))))),
            rules = listOf(linear(ref("published"), ref("signal")), delta(ref("safe"), 1.0, "safe"),
                delta(ref("dark", first), 1.0, "dark").copy(name = "暗面变更"),
                linear(ref("broken"), ref("removed"), id = "broken"),
                linear(ref("wrongType"), ref("formerlyNumeric"), id = "wrongType")),
        )
        assertTrue(engine.validateRules(board).isEmpty())
        val edited = board.copy(shared = board.shared.copy(
            board = board.shared.board.copy(fields = board.shared.board.fields.filterNot { it.key == "removed" }.map {
                if (it.key == "formerlyNumeric") it.copy(type = "text", value = JsonPrimitive("内容")) else it
            }),
            fieldAcl = mapOf("signal" to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM"))),
        ))
        val result = engine.applyRules(edited, 7)
        assertEquals(JsonPrimitive(0), result.value("published"))
        assertEquals(listOf("safe", "dark"), result.appliedChanges.map { it.key })
        assertTrue(result.publicSummary.contains("safe"))
        assertFalse(result.publicSummary.contains("dark"))
        assertFalse(result.publicSummary.contains("暗面"))
        assertTrue(result.gmSummary.contains("safe"))
        assertTrue(result.gmSummary.contains("dark"))
        assertTrue(result.gmSummary.contains("暗面变更"))
    }

    @Test fun `卡级上限参与派生授权且版本二规则序列化兼容`() {
        val legacy = Json.decodeFromString<StoryStateBoardEnvelope>("""{"version":2,"revision":3}""")
        assertTrue(legacy.rules.isEmpty())
        val board = envelope(field("public", 0), field("s1", 1), field("s2", 2), field("label", "", "text")).copy(
            cards = listOf(card(first, field("secret", 3)).copy(visibility = StoryVisibility.SECRET, visibleTo = listOf("GM"))),
            rules = listOf(delta(ref("public"), 1.0), linear(ref("secret", first), ref("s1")),
                StoryStateRule.ThresholdLabel("label", "阶段", ref("label"), ref("s2"), listOf(StoryRuleThresholdBand(2.0, "低")))),
        )
        val encoded = Json.encodeToString(board)
        assertTrue(encoded.contains("\"type\":\"PER_PUBLIC_TURN_DELTA\""))
        assertTrue(encoded.contains("\"type\":\"THRESHOLD_LABEL\""))
        assertTrue(encoded.contains("\"type\":\"LINEAR_SUM\""))
        assertEquals(board, Json.decodeFromString<StoryStateBoardEnvelope>(encoded))
        assertEquals(2, legacy.version)
        assertFalse(engine.validateRules(board, listOf(linear(ref("public"), ref("secret", first)))).isEmpty())
    }

    @Test fun `存量暗卡和隐式主持域在读写与规则中一致`() {
        val restricted = card(first, field("target", 0)).copy(visibleTo = listOf("GM"))
        val input = envelope(field("source", 7))
        val secret = StoryFieldAcl(StoryVisibility.SECRET)
        val configuration = input.copy(cards = listOf(restricted),
            shared = input.shared.copy(fieldAcl = mapOf("source" to secret)))
        val rule = linear(ref("target", first), ref("source"))
        val result = engine.applyRules(engine.addOrUpdateRule(configuration, rule), 3)
        assertFalse(result.appliedChanges.single().isPublic)
        assertEquals("", result.publicSummary)
        val projected = StoryStateBoardProjector.projectForViewer(result.nextEnvelope, StoryStateViewer.PLAYER)
        assertTrue(projected.cards.isEmpty())
        val actor = StoryStateAccess(StoryStateViewer.CHARACTER("a"), true, true, phase = StoryStatePhase.PRIVATE)
        assertEquals(StoryStateResult.Rejected(StoryStateError.NOT_FOUND), StoryStateBoardExecutor.get(result.nextEnvelope, actor, first))

        val actorOnly = configuration.copy(
            cards = listOf(card(first, field("target", 0)).copy(fieldAcl = mapOf("target" to secret))),
            shared = input.shared.copy(fieldAcl = mapOf("source" to secret.copy(visibleTo = listOf("a")))),
            rules = listOf(rule),
        )
        assertFalse(engine.validateRules(actorOnly).isEmpty())
        assertSame(actorOnly, engine.applyRules(actorOnly, 3).nextEnvelope)
    }

    private data class Domain(val target: StoryStateTarget, val visibility: StoryStateFieldVisibility, val recipients: Set<String>?)

    private fun scoped(
        domain: Domain, key: String, value: Int, base: StoryStateBoardEnvelope = StoryStateBoardEnvelope(),
    ): StoryStateBoardEnvelope {
        val target = domain.target
        val input = field(key, value)
        val acl = checkNotNull(target.fieldAcl(domain.visibility))
        if (target == shared) return base.copy(shared = base.shared.copy(
            board = base.shared.board.copy(fields = base.shared.board.fields + input),
        ))
        target as StoryStateTarget.Card
        val previous = base.cards.singleOrNull { it.ownerId == target.participantId }
            ?: if (target == player) storyPlayerStateCard() else card(target)
        val updated = previous.copy(board = previous.board.copy(fields = previous.board.fields + input),
            fieldAcl = previous.fieldAcl + (key to acl))
        return base.copy(cards = base.cards.filterNot { it.ownerId == target.participantId } + updated)
    }

    private fun card(target: StoryStateTarget.Card, vararg fields: StateField) =
        StoryActorStateCard(target.participantId, target.participantId, board = StateBoard("角色", fields.toList()))

    private fun envelope(vararg fields: StateField) =
        StoryStateBoardEnvelope(shared = StoryBoardPartition(StateBoard("状态", fields.toList())))

    private fun field(key: String, value: Number) = field(key, JsonPrimitive(value))
    private fun field(key: String, value: String, type: String) =
        field(key, if (type == "text") JsonPrimitive(value) else json(value), type)
    private fun field(key: String, value: JsonElement, type: String = "number") = StateField(key, key, type, value)
    private fun ref(key: String, target: StoryStateTarget = shared) = StoryStateFieldRef(target, key)
    private fun delta(target: StoryStateFieldRef, value: Double, id: String = "delta", minValue: Double? = null, maxValue: Double? = null) =
        StoryStateRule.PerPublicTurnDelta(id, "衰减", target, value, minValue = minValue, maxValue = maxValue)

    private fun linear(
        target: StoryStateFieldRef, vararg sources: StoryStateFieldRef, bias: Double = 0.0, maxValue: Double? = null,
        id: String = "linear",
    ) = StoryStateRule.LinearSum(id, "派生", target, sources.map { StoryRuleWeightedTerm(it) }, bias, maxValue = maxValue)

    private fun StoryStateRuleRunResult.value(key: String) = nextEnvelope.shared.board.fields.first { it.key == key }.value
    private fun json(value: String) = Json.parseToJsonElement(value)
}
