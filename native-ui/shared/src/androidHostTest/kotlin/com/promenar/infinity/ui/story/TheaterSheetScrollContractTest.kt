package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import com.promenar.infinity.util.sharedPackageRoots
import org.junit.Test

/**
 * 剧场弹层滚动契约防回归测试：
 * `TheaterCompactOptionSheet` 与 `InfinityBottomSheet(scrollContent = true)` 已在外层提供 `verticalScroll`，
 * 内容体严禁重复嵌套 `.verticalScroll(...)` 或无界 `LazyColumn` / `LazyVerticalGrid`，避免打开即触发无限高约束崩溃。
 */
class TheaterSheetScrollContractTest {

    @Test
    fun `剧场所有自带滚动的弹层内部不得嵌套纵向滚动容器`() {
        val storyRoots = sharedPackageRoots(findNativeUiRoot(), "ui/story")
        assertWithMessage("未找到 ui/story 源码目录").that(storyRoots).isNotEmpty()

        val callPattern = Regex("""\b(TheaterCompactOptionSheet|InfinityBottomSheet)\s*\(""")
        val scrollTruePattern = Regex("""\bscrollContent\s*=\s*true\b""")
        val forbiddenNestedPattern = Regex("""(\.verticalScroll\s*\(|\bLazyColumn\s*\(|\bLazyVerticalGrid\s*\()""")

        val violations = mutableListOf<String>()
        var checkedCompactSheets = 0

        storyRoots.flatMap { root ->
            root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        }.sortedBy { it.path }.forEach { file ->
            val source = file.readText()
            callPattern.findAll(source).forEach { match ->
                val kind = match.groupValues[1]
                val prefix = source.substring(maxOf(0, match.range.first - 24), match.range.first)
                if (Regex("""\bfun\s+$""").containsMatchIn(prefix)) return@forEach

                val (args, body) = extractCallArgsAndTrailingLambda(source, match.range.last)
                val outerScrolls = kind == "TheaterCompactOptionSheet" || scrollTruePattern.containsMatchIn(args)
                if (!outerScrolls) return@forEach
                if (kind == "TheaterCompactOptionSheet") checkedCompactSheets++

                val cleanedBody = stripCommentsAndStrings(body)
                val nested = forbiddenNestedPattern.find(cleanedBody)
                if (nested != null) {
                    val line = source.substring(0, match.range.first).count { it == '\n' } + 1
                    violations += "${file.name}:$line ($kind) 内部嵌套了 ${nested.value.trim()}"
                }
            }
        }

        assertWithMessage("应至少扫描到剧场 TheaterCompactOptionSheet 调用点").that(checkedCompactSheets).isAtLeast(3)
        assertWithMessage("发现自带滚动弹层重复嵌套纵向滚动容器，打开将触发无限高度约束崩溃：")
            .that(violations)
            .isEmpty()
    }

    @Test
    fun `主持人角色提案三处确认弹层均使用单层滚动且无内部 verticalScroll`() {
        val proposalSource = resolveSharedSource(findNativeUiRoot(), "ui/story/TheaterCastProposalUi.kt").readText()
        val cleaned = stripCommentsAndStrings(proposalSource)

        assertThat(Regex("""\bTheaterCompactOptionSheet\s*\(""").findAll(cleaned).count()).isAtLeast(3)
        assertWithMessage("TheaterCastProposalUi 不应在 TheaterCompactOptionSheet 内再嵌套 verticalScroll")
            .that(cleaned)
            .doesNotContain(".verticalScroll(")
    }

    private fun extractCallArgsAndTrailingLambda(source: String, openParenIndex: Int): Pair<String, String> {
        val closeParenIndex = findMatchingDelimiter(source, openParenIndex, '(', ')') ?: return "" to ""
        val args = source.substring(openParenIndex, closeParenIndex + 1)
        var cursor = closeParenIndex + 1
        while (cursor < source.length && source[cursor].isWhitespace()) cursor++
        if (cursor >= source.length || source[cursor] != '{') return args to ""
        val closeBraceIndex = findMatchingDelimiter(source, cursor, '{', '}') ?: return args to ""
        return args to source.substring(cursor, closeBraceIndex + 1)
    }

    private fun findMatchingDelimiter(source: String, startIndex: Int, open: Char, close: Char): Int? {
        var depth = 0
        var i = startIndex
        var inLineComment = false
        var blockCommentDepth = 0
        var inTripleString = false
        var inString = false
        var inChar = false

        while (i < source.length) {
            val ch = source[i]
            val next = source.getOrNull(i + 1)
            val next2 = source.getOrNull(i + 2)
            when {
                inLineComment -> if (ch == '\n') inLineComment = false
                blockCommentDepth > 0 -> {
                    if (ch == '/' && next == '*') {
                        blockCommentDepth++
                        i++
                    } else if (ch == '*' && next == '/') {
                        blockCommentDepth--
                        i++
                    }
                }
                inTripleString -> {
                    if (ch == '"' && next == '"' && next2 == '"') {
                        inTripleString = false
                        i += 2
                    }
                }
                inString -> {
                    if (ch == '\\') i++ else if (ch == '"') inString = false
                }
                inChar -> {
                    if (ch == '\\') i++ else if (ch == '\'') inChar = false
                }
                else -> when {
                    ch == '/' && next == '/' -> {
                        inLineComment = true
                        i++
                    }
                    ch == '/' && next == '*' -> {
                        blockCommentDepth = 1
                        i++
                    }
                    ch == '"' && next == '"' && next2 == '"' -> {
                        inTripleString = true
                        i += 2
                    }
                    ch == '"' -> inString = true
                    ch == '\'' -> inChar = true
                    ch == open -> depth++
                    ch == close -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
            i++
        }
        return null
    }

    private fun stripCommentsAndStrings(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        var inLineComment = false
        var blockCommentDepth = 0
        var inTripleString = false
        var inString = false
        var inChar = false

        while (i < source.length) {
            val ch = source[i]
            val next = source.getOrNull(i + 1)
            val next2 = source.getOrNull(i + 2)
            when {
                inLineComment -> {
                    if (ch == '\n') {
                        inLineComment = false
                        out.append('\n')
                    }
                }
                blockCommentDepth > 0 -> {
                    if (ch == '/' && next == '*') {
                        blockCommentDepth++
                        i++
                    } else if (ch == '*' && next == '/') {
                        blockCommentDepth--
                        i++
                    } else if (ch == '\n') {
                        out.append('\n')
                    }
                }
                inTripleString -> {
                    if (ch == '"' && next == '"' && next2 == '"') {
                        inTripleString = false
                        i += 2
                    }
                }
                inString -> {
                    if (ch == '\\') i++ else if (ch == '"') inString = false
                }
                inChar -> {
                    if (ch == '\\') i++ else if (ch == '\'') inChar = false
                }
                else -> when {
                    ch == '/' && next == '/' -> {
                        inLineComment = true
                        i++
                    }
                    ch == '/' && next == '*' -> {
                        blockCommentDepth = 1
                        i++
                    }
                    ch == '"' && next == '"' && next2 == '"' -> {
                        inTripleString = true
                        i += 2
                    }
                    ch == '"' -> inString = true
                    ch == '\'' -> inChar = true
                    else -> out.append(ch)
                }
            }
            i++
        }
        return out.toString()
    }
}
