package com.promenar.infinity.ui.canvas

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.artifact.ArtifactCandidate
import com.promenar.infinity.data.artifact.ArtifactKind
import com.promenar.infinity.data.artifact.ArtifactOrigin
import com.promenar.infinity.data.artifact.ArtifactSummary
import org.junit.Test

class ResourceShelfTest {
    @Test fun `无会话、不同会话或空列表不显示横栏`() {
        val saved = listOf(artifact(1))
        val pending = listOf(candidate(1))
        assertThat(resourceShelfModel(null, "s", saved, pending)).isNull()
        assertThat(resourceShelfModel("", "", saved, pending)).isNull()
        assertThat(resourceShelfModel("s", "other", saved, pending)).isNull()
        assertThat(resourceShelfModel("s", "s", emptyList(), emptyList())).isNull()
    }

    @Test fun `优先首个待认领，再按仓库顺序展示产物，其余候选补足空位`() {
        val saved = listOf(artifact(2), artifact(1))
        val pending = listOf(candidate(1), candidate(2), candidate(3))
        val shelf = checkNotNull(resourceShelfModel("s", "s", saved, pending))
        assertThat(shelf.cards.map { it.key }).containsExactly(
            "pending:/1", "artifact:2", "artifact:1", "pending:/2", "pending:/3",
        ).inOrder()
        assertThat(shelf.total).isEqualTo(5)
    }

    @Test fun `只访问可见的八项，查看全部计数包含横栏以外的产物和候选`() {
        val saved = object : AbstractList<ArtifactSummary>() {
            override val size = 1000
            override fun get(index: Int): ArtifactSummary {
                check(index < 7)
                return artifact(index)
            }
        }
        val shelf = checkNotNull(resourceShelfModel("s", "s", saved, listOf(candidate(1), candidate(2))))
        assertThat(shelf.cards).hasSize(8)
        assertThat(shelf.cards.first().key).isEqualTo("pending:/1")
        assertThat(shelf.cards.last().key).isEqualTo("artifact:6")
        assertThat(shelf.total).isEqualTo(1002)
    }

    @Test fun `仅有候选或仅有已收录时都能展示八项`() {
        val pending = checkNotNull(resourceShelfModel("s", "s", emptyList(), (1..12).map(::candidate)))
        val saved = checkNotNull(resourceShelfModel("s", "s", (1..12).map(::artifact), emptyList()))
        assertThat(pending.cards.map { it.key }).containsExactlyElementsIn((1..8).map { "pending:/$it" }).inOrder()
        assertThat(saved.cards.map { it.key }).containsExactlyElementsIn((1..8).map { "artifact:$it" }).inOrder()
        assertThat(pending.total).isEqualTo(12)
        assertThat(saved.total).isEqualTo(12)
    }

    @Test fun `搜索匹配标题文件名及完整路径，过滤时不向未显示的候选暴露批量操作`() {
        val saved = listOf(artifact(1).copy(sourcePath = "a/README.md"), artifact(2).copy(fileName = "README.md"))
        val pending = listOf(candidate(1).copy(path = "a/README.md"), candidate(2))
        val result = filterResourceArtifacts(saved, pending, " a/readme ")
        assertThat(result.saved).containsExactly(saved.first())
        assertThat(result.pending).containsExactly(pending.first())
        assertThat(result.allowBatch).isFalse()
        assertThat(filterResourceArtifacts(saved, pending, "文档").saved).isEqualTo(saved)
        assertThat(filterResourceArtifacts(saved, pending, "  ").allowBatch).isTrue()
        assertThat(filterResourceArtifacts(saved, pending, "missing").pending).isEmpty()
    }

    private fun artifact(index: Int) = ArtifactSummary(
        id = index.toString(), title = "文档", origin = ArtifactOrigin.DECLARED, kind = ArtifactKind.DOCUMENT,
        createdAt = 0, updatedAt = 0, currentVersion = 1, createdByMessageId = null,
    )

    private fun candidate(index: Int) = ArtifactCandidate(
        path = "/$index", fileName = "文件", kind = ArtifactKind.OTHER,
        sizeBytes = null, changedByMessageId = "m", changedAt = 0,
    )
}
