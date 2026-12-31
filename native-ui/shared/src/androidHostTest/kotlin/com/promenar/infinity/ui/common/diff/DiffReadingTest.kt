package com.promenar.infinity.ui.common.diff

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DiffReadingTest {
    private fun hunk(start: Int, vararg kinds: DiffLineKind) = DiffHunkInput(
        start, start, kinds.mapIndexed { index, kind -> DiffHunkLine(kind, "    $index") },
    )

    private val context = DiffLineKind.CONTEXT
    private val add = DiffLineKind.ADDED
    private val remove = DiffLineKind.REMOVED

    @Test
    fun previewKeepsRealNumbersAndNeverJoinsUnstoredGaps() {
        val content = FileDiffModel.fromHunks(
            listOf(hunk(1, remove, add), hunk(61, remove, add, add, context, context)), FileChangeKind.MODIFIED,
        ).content as FileDiffContent.Lines
        val slice = requireNotNull(content.previewSlice())
        assertThat(slice.before).isEqualTo(61)
        assertThat(slice.after).isEqualTo(1)
        assertThat(slice.lines.first().oldLineNumber).isEqualTo(61)
        assertThat(slice.lines.patchText()).isEqualTo("-    0\n+    1\n+    2\n     3")
    }

    @Test
    fun previewLimitsChangesAndPreservesUntruncatedCopy() {
        val long = "x".repeat(1500)
        val content = FileDiffModel.fromTexts("", List(12) { long }.joinToString("\n")).content as FileDiffContent.Lines
        val slice = requireNotNull(content.previewSlice())
        assertThat(slice.lines).hasSize(8)
        assertThat(slice.after).isEqualTo(4)
        assertThat(slice.lines.patchText()).contains("+$long")
    }

    @Test
    fun jumpsFollowEditsAcrossBothModesAndOpenedContext() {
        val content = FileDiffModel.fromTexts("a\nb\nc\nd", "A\nb\nc\nD", limits = FileDiffLimits(contextLines = 0))
            .content as FileDiffContent.Lines
        val unified = buildDiffItems(content.segments, null, emptySet())
        assertThat(unified.changeStarts()).containsExactly(0, 3).inOrder()
        val split = buildDiffItems(content.segments, content.segments.map { pairSideBySide(it.lines) }, setOf(1))
        assertThat(split.changeStarts()).containsExactly(0, 4).inOrder()
        assertThat(split[1]).isInstanceOf(DiffListItem.Fold::class.java)
        assertThat(split[4].lineNumber).isEqualTo(4)
        assertThat(split[2].lineNumber).isEqualTo(2)
    }

    @Test
    fun firstHunkDoesNotImplyACompleteFile() {
        val content = FileDiffModel.fromHunks(
            listOf(hunk(1, context, add)), FileChangeKind.MODIFIED,
        ).content as FileDiffContent.Lines
        assertThat(content.hasCompleteSource).isFalse()
        assertThat(content.patchText()).isEqualTo("@@ -1,1 +1,2 @@\n     0\n+    1")
    }

    @Test
    fun unchangedHasNoSnippet() {
        val content = FileDiffModel.fromTexts("abc", "abc").content as FileDiffContent.Lines
        assertThat(content.previewSlice()).isNull()
    }
}
