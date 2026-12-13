package com.promenar.infinity.ui.theme

import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.util.findRepositoryRoot
import com.promenar.infinity.util.normalizeSharedSourceRelativePath
import com.promenar.infinity.util.sharedPackageRoots
import java.io.File
import org.junit.Test

class ThemeSurfaceContractTest {
    private val repositoryRoot = findRepositoryRoot()
    private val nativeUiRoot = repositoryRoot.resolve("native-ui")

    private val testResourcesPath = "native-ui/shared/src/androidHostTest/resources"
    private val manifestPath = "native-ui/shared/src/androidHostTest/resources/md3-theme-surface-manifest.txt"
    private val themeFileWhitelist = setOf(
        "com/promenar/infinity/ui/theme/Color.kt",
        "com/promenar/infinity/ui/theme/Theme.kt",
        "com/promenar/infinity/ui/theme/SeededColorScheme.kt",
    )

    private fun manifestFilePaths(): Set<String> {
        val manifest = repositoryRoot.resolve(manifestPath)
            .readLines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            // 冻结 manifest 是更名前的历史记录，路径仍带旧包名，比较前换算为当前包路径。
            .map { it.replace("com/promenar/nexara/", "com/promenar/infinity/") }
            .map(::normalizeSharedSourceRelativePath)
            .toSet()
        return manifest
    }

    private fun scanPatterns(): List<Regex> {
        return repositoryRoot.resolve(testResourcesPath).resolve("md3-theme-surface-patterns.txt")
            .readLines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { Regex(it) }
    }

    private data class LineMatch(val line: Int, val text: String, val matches: List<String>)

    private fun matchingLines(file: File, patterns: List<Regex>): List<LineMatch> {
        return file.readLines().flatMapIndexed { index, line ->
            val hits = patterns.flatMap { pattern ->
                pattern.findAll(line).map { it.value }
            }
            if (hits.isEmpty()) emptyList() else listOf(LineMatch(index + 1, line, hits))
        }
    }

    private fun relativePath(file: File): String = file.relativeTo(repositoryRoot).invariantSeparatorsPath

    private fun uiSourceFiles(): Sequence<File> = sharedPackageRoots(nativeUiRoot, "ui").asSequence()
        .flatMap { it.walkTopDown() }
        .filter { it.isFile && it.extension == "kt" }

    @Test
    fun `全树静态 theme surface 形态只允许在主题 token 文件声明`() {
        val patterns = scanPatterns()
        val violations = uiSourceFiles()
            .filter { normalizeSharedSourceRelativePath(relativePath(it)) !in themeFileWhitelist }
            .mapNotNull { file ->
                val hits = matchingLines(file, patterns)
                if (hits.isEmpty()) {
                    null
                } else {
                    val path = relativePath(file)
                    val messageLines = hits.joinToString("\n") { match ->
                        val matchedText = match.matches.joinToString(", ")
                        "  - $path: line ${match.line} | ${match.text.trim()} | matched: $matchedText"
                    }
                    "[$path]\n$messageLines"
                }
            }.toList()

        assertWithMessage(
            buildString {
                appendLine("以下非主题文件仍命中静态主题 token，需要改造为 MaterialTheme.colorScheme：")
                append(violations.joinToString("\n"))
                if (violations.isNotEmpty()) {
                    appendLine()
                }
            },
        ).that(violations).isEmpty()
    }

    @Test
    fun `全树静态 theme surface 命中不得绕过冻结 manifest`() {
        val patterns = scanPatterns()
        val manifest = manifestFilePaths()
        val unregistered = uiSourceFiles()
            .filter { matchingLines(it, patterns).isNotEmpty() }
            .map(::relativePath)
            .filter { normalizeSharedSourceRelativePath(it) !in manifest }
            .toSet()

        assertWithMessage(
            buildString {
                appendLine("检测到以下匹配静态主题 token 的文件未纳入冻结 manifest：")
                append(unregistered.sorted().joinToString("\n") { "  - $it" })
                if (unregistered.isNotEmpty()) appendLine()
            },
        ).that(unregistered).isEmpty()
    }
}
