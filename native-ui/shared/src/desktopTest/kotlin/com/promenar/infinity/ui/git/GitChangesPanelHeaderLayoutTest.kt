package com.promenar.infinity.ui.git

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.git.GitChangeGroup
import com.promenar.infinity.data.git.GitChangeKind
import com.promenar.infinity.data.git.GitChangeList
import com.promenar.infinity.data.git.GitCommitDetail
import com.promenar.infinity.data.git.GitCommitSummary
import com.promenar.infinity.data.git.GitFileChange
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.git_panel_diff_commit
import com.promenar.infinity.resources.git_panel_diff_unstaged
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.diff.FileDiffModel
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.jupiter.api.Test

@OptIn(ExperimentalComposeUiApi::class)
class GitChangesPanelHeaderLayoutTest {
    private val sampleStatus = GitStatus(
        repositoryName = "promenar/infinity",
        branch = "main",
        detached = false,
        head = "3f9c2a1d8e7b6c5a4f3e2d1c0b9a8f7e6d5c4b3a",
        unborn = false,
        staged = GitChangeList.Empty,
        unstaged = GitChangeList(listOf(GitFileChange("src/math_utils.py", GitChangeKind.MODIFIED, addedLines = 2, removedLines = 1))),
        untracked = GitChangeList.Empty,
    )

    private val sampleCommit = GitCommitSummary(
        sha = "3f9c2a1d8e7b6c5a4f3e2d1c0b9a8f7e6d5c4b3a",
        shortSha = "3f9c2a1",
        authorName = "Promenar",
        authorEmail = "dev@example.com",
        authorTimeSeconds = 1_792_400_000L,
        authorTimezoneSeconds = 8 * 3600,
        title = "fix(git): 修复检视器差异页头标题与副标题布局",
        parents = emptyList(),
    )

    @Test
    fun `检视器工作区文件差异页头部标题与副标题纵向排布且不重叠`() {
        val path = "src/math_utils.py"
        val expectedSubtitle = runBlocking { getString(Res.string.git_panel_diff_unstaged) }
        val diff = FileDiffModel.fromTexts("def add(a, b):\n    return a + b\n", "def add(a, b):\n    return a + b + 1\n", fileName = path)
        val state = GitPanelUiState(
            status = GitLoad.Ready(sampleStatus),
            detail = GitPanelDetail.Change(
                group = GitChangeGroup.UNSTAGED,
                change = GitFileChange(path, GitChangeKind.MODIFIED, addedLines = 1, removedLines = 1),
                diff = GitLoad.Ready(diff),
            ),
        )
        assertHeaderTitleAboveSubtitle(
            state = state,
            expectedTitle = path,
            expectedSubtitle = expectedSubtitle,
            checkLeftAligned = true,
        )
    }

    @Test
    fun `检视器提交详情与提交内文件差异页头部标题与副标题纵向排布且不重叠`() {
        val commitDetailState = GitPanelUiState(
            status = GitLoad.Ready(sampleStatus),
            detail = GitPanelDetail.Commit(
                summary = sampleCommit,
                detail = GitLoad.Ready(
                    GitCommitDetail(
                        summary = sampleCommit,
                        message = sampleCommit.title,
                        files = sampleStatus.unstaged,
                    ),
                ),
            ),
        )
        assertHeaderTitleAboveSubtitle(
            state = commitDetailState,
            expectedTitle = sampleCommit.title,
            expectedSubtitle = sampleCommit.shortSha,
            checkLeftAligned = false,
        )

        val longPath = "native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/git/GitChangesPanel.kt"
        val expectedCommitDiffSubtitle = runBlocking { getString(Res.string.git_panel_diff_commit, sampleCommit.shortSha) }
        val commitFileState = GitPanelUiState(
            status = GitLoad.Ready(sampleStatus),
            detail = GitPanelDetail.Commit(
                summary = sampleCommit,
                detail = GitLoad.Ready(
                    GitCommitDetail(
                        summary = sampleCommit,
                        message = sampleCommit.title,
                        files = GitChangeList(listOf(GitFileChange(longPath, GitChangeKind.MODIFIED, addedLines = 4, removedLines = 1))),
                    ),
                ),
                file = GitPanelFileDiff(
                    change = GitFileChange(longPath, GitChangeKind.MODIFIED, addedLines = 4, removedLines = 1),
                    diff = GitLoad.Ready(FileDiffModel.fromTexts("old\n", "new\n", fileName = longPath)),
                ),
            ),
        )
        assertHeaderTitleAboveSubtitle(
            state = commitFileState,
            expectedTitle = longPath,
            expectedSubtitle = expectedCommitDiffSubtitle,
            checkLeftAligned = false,
        )
    }

    private fun assertHeaderTitleAboveSubtitle(
        state: GitPanelUiState,
        expectedTitle: String,
        expectedSubtitle: String,
        checkLeftAligned: Boolean,
    ) {
        ImageComposeScene(width = 360, height = 640, density = Density(1f)) {
            CompositionLocalProvider(
                LocalDesktopReduceMotion provides true,
                LocalInfinityPanePresentation provides InfinityPanePresentation.Inspector,
            ) {
                InfinityTheme(darkTheme = true) {
                    GitChangesPanel(
                        state = state,
                        actions = GitPanelActions(),
                        modifier = Modifier.fillMaxSize(),
                        nowMillis = 1_792_400_300_000L,
                    )
                }
            }
        }.use { scene ->
            var clock = 0L
            fun allNodes(): List<SemanticsNode> {
                val out = mutableListOf<SemanticsNode>()
                fun visit(node: SemanticsNode) {
                    out += node
                    node.children.forEach(::visit)
                }
                scene.semanticsOwners.forEach { owner -> visit(owner.unmergedRootSemanticsNode) }
                return out
            }
            fun findHeaderTitle(): SemanticsNode? = allNodes().firstOrNull { node ->
                node.config.getOrNull(SemanticsProperties.Heading) != null &&
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == expectedTitle }
            }
            fun findHeaderSubtitle(): SemanticsNode? = allNodes()
                .filter { node ->
                    node.config.getOrNull(SemanticsProperties.Heading) == null &&
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == expectedSubtitle }
                }
                .minByOrNull { it.boundsInRoot.top }

            for (frame in 0 until 60) {
                scene.render(clock).close()
                clock += 16_000_000L
                if (findHeaderTitle() != null && findHeaderSubtitle() != null) break
                Thread.sleep(5L)
            }

            val titleNode = checkNotNull(findHeaderTitle()) { "未找到页头标题节点：$expectedTitle" }
            val subtitleNode = checkNotNull(findHeaderSubtitle()) { "未找到页头副标题节点：$expectedSubtitle" }
            val titleBounds = titleNode.boundsInRoot
            val subtitleBounds = subtitleNode.boundsInRoot

            assertThat(titleBounds.height).isGreaterThan(0f)
            assertThat(subtitleBounds.height).isGreaterThan(0f)
            assertThat(subtitleBounds.top).isAtLeast(titleBounds.bottom)
            assertThat(subtitleBounds.bottom).isAtMost(60f)
            if (checkLeftAligned) {
                assertThat(subtitleBounds.left).isWithin(1f).of(titleBounds.left)
            }
        }
    }
}
