package com.promenar.infinity.data.story.dice

import java.security.SecureRandom

/** 返回均匀分布在 [0, bound) 的整数。 */
fun interface IntRandomSource {
    fun nextInt(bound: Int): Int
}

enum class StoryDiceMode { NORMAL, ADVANTAGE, DISADVANTAGE }
enum class StoryDiceCritical { SUCCESS, FAILURE }

data class StoryDie(val value: Int, val kept: Boolean)
data class StoryDiceTerm(val subtotal: Long, val sides: Int?, val dice: List<StoryDie>)
data class StoryDiceAttempt(val total: Long, val terms: List<StoryDiceTerm>)

@ConsistentCopyVisibility
data class StoryDiceRoll internal constructor(
    val expression: String,
    val mode: StoryDiceMode,
    val attempts: List<StoryDiceAttempt>,
    val selectedIndex: Int,
    val dc: Long?,
    val skillValue: Long?,
    val success: Boolean?,
    val critical: StoryDiceCritical?,
    val secret: Boolean,
    val audience: List<String>?,
) {
    val selected: StoryDiceAttempt get() = attempts[selectedIndex]
    internal val rule: String? get() = when {
        dc != null -> "gte_dc"
        skillValue != null -> "lte_skill"
        else -> null
    }
    internal val comparison: String? get() {
        val verdict = success?.let { if (it) "成功" else "失败" } ?: return null
        return if (dc != null) "${selected.total} >= $dc -> $verdict"
        else "${selected.total} <= $skillValue -> $verdict"
    }
}

sealed interface StoryDiceUi {
    data class Full(val roll: StoryDiceRoll) : StoryDiceUi
    data object Hidden : StoryDiceUi
}

class StoryDiceEngine(private val random: IntRandomSource = SecureDiceRandom) {
    fun roll(
        expression: String,
        mode: StoryDiceMode = StoryDiceMode.NORMAL,
        dc: Long? = null,
        skillValue: Long? = null,
        secret: Boolean = false,
        hasPresentGm: Boolean = false,
    ): StoryDiceRoll {
        require(dc == null || skillValue == null) { "难度值和技能值只能指定一项。" }
        require(!secret || hasPresentGm) { "暗骰需要在场 GM。" }
        val terms = Parser(expression).parse()
        val attemptCount = if (mode == StoryDiceMode.NORMAL) 1 else 2
        require(terms.sumOf { it.count.toLong() } * attemptCount <= 256L) { "单次请求最多抽样 256 次。" }

        val attempts = List(attemptCount) { evaluate(terms) }
        val selectedIndex = if (attemptCount == 1) 0 else {
            val preferLower = (mode == StoryDiceMode.ADVANTAGE) == (skillValue != null)
            val first = attempts[0].total
            val second = attempts[1].total
            if ((preferLower && second < first) || (!preferLower && second > first)) 1 else 0
        }
        val selected = attempts[selectedIndex]
        val success = when {
            dc != null -> selected.total >= dc
            skillValue != null -> selected.total <= skillValue
            else -> null
        }
        return StoryDiceRoll(
            expression, mode, attempts, selectedIndex, dc, skillValue, success, critical(terms, selected),
            secret, if (secret) listOf("GM") else null,
        )
    }

    fun projectForUi(roll: StoryDiceRoll, isDirectorOrGm: Boolean): StoryDiceUi =
        if (roll.secret && !isDirectorOrGm) StoryDiceUi.Hidden else StoryDiceUi.Full(roll)

    private fun evaluate(terms: List<Term>): StoryDiceAttempt {
        val results = terms.map { term ->
            if (term.count == 0) {
                StoryDiceTerm(term.sign.toLong() * term.number, null, emptyList())
            } else {
                val rolls = List(term.count) {
                    val raw = random.nextInt(term.number)
                    check(raw in 0 until term.number) { "随机源返回了越界值。" }
                    raw + 1
                }
                val kept = BooleanArray(rolls.size) { term.keep == rolls.size }
                if (term.keep < rolls.size) {
                    val order = if (term.high) rolls.indices.sortedByDescending { rolls[it] }
                    else rolls.indices.sortedBy { rolls[it] }
                    order.take(term.keep).forEach { kept[it] = true }
                }
                val dice = rolls.mapIndexed { index, value -> StoryDie(value, kept[index]) }
                val sum = dice.filter { it.kept }.fold(0L) { total, die -> Math.addExact(total, die.value.toLong()) }
                StoryDiceTerm(term.sign * sum, term.number, dice)
            }
        }
        return StoryDiceAttempt(results.fold(0L) { total, term -> Math.addExact(total, term.subtotal) }, results)
    }

    /** 天然 d20 的 20/1 与百分骰的 01/100 是提示标记，检定成败仍由阈值决定。 */
    private fun critical(terms: List<Term>, attempt: StoryDiceAttempt): StoryDiceCritical? {
        val die = terms.filter { it.count != 0 }.singleOrNull() ?: return null
        if (die.count != 1 || die.sign < 0) return null
        val face = attempt.terms.single { it.sides != null }.dice.single().value
        return when (die.number to face) {
            20 to 20, 100 to 1 -> StoryDiceCritical.SUCCESS
            20 to 1, 100 to 100 -> StoryDiceCritical.FAILURE
            else -> null
        }
    }

    private data class Term(val sign: Int, val number: Int, val count: Int = 0, val keep: Int = 0, val high: Boolean = false)

    private class Parser(private val input: String) {
        private var index = 0

        fun parse(): List<Term> {
            val terms = mutableListOf<Term>()
            var sign = if (take('-')) -1 else { take('+'); 1 }
            while (true) {
                require(terms.size < 16) { "表达式最多包含 16 项。" }
                terms += term(sign)
                sign = when {
                    take('+') -> 1
                    take('-') -> -1
                    index == input.length -> break
                    else -> throw IllegalArgumentException("骰式仅支持整数、骰子项与加减。")
                }
            }
            require(terms.any { it.count != 0 }) { "表达式必须包含至少一个骰子项。" }
            return terms
        }

        private fun term(sign: Int): Term {
            val number = integer()
            if (!take('d')) return Term(sign, number)
            require(number in 1..100) { "每项骰子数量须在 1 到 100 之间。" }
            val sides = integer()
            require(sides in 2..1_000_000) { "骰子面数须在 2 到 1,000,000 之间。" }
            if (!take('k')) return Term(sign, sides, number, number)
            val high = when (input.getOrNull(index++)) {
                'h' -> true
                'l' -> false
                else -> throw IllegalArgumentException("保留骰子须使用 kh 或 kl。")
            }
            val keep = integer()
            require(keep in 1..number) { "保留数量须在 1 到骰子数量之间。" }
            return Term(sign, sides, number, keep, high)
        }

        private fun integer(): Int {
            skipSpace()
            val start = index
            var value = 0L
            while (index < input.length && input[index] in '0'..'9') {
                value = Math.addExact(value * 10, (input[index++] - '0').toLong())
                require(value <= 1_000_000L) { "整数绝对值不能超过 1,000,000。" }
            }
            require(start < index) { "骰式缺少整数。" }
            return value.toInt()
        }

        private fun take(symbol: Char): Boolean {
            skipSpace()
            if (input.getOrNull(index) != symbol) return false
            index++
            return true
        }

        private fun skipSpace() {
            while (index < input.length && input[index].isWhitespace()) index++
        }
    }

    private object SecureDiceRandom : IntRandomSource {
        private val source by lazy { SecureRandom() }
        override fun nextInt(bound: Int): Int = source.nextInt(bound)
    }
}
