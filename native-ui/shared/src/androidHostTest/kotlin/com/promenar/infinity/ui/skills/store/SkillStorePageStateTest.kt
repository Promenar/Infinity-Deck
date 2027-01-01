package com.promenar.infinity.ui.skills.store

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.skills.store.SkillStoreSource
import com.promenar.infinity.data.skills.store.SourceStatus
import com.promenar.infinity.data.skills.store.StoreFailure
import com.promenar.infinity.data.skills.store.StoreFilter
import com.promenar.infinity.ui.common.PageStateKind
import org.junit.Test

class SkillStorePageStateTest {
    private fun source(status: SourceStatus, cached: Int = 0) =
        SkillStoreSource("https://example.org/catalog", false, null, status, cached, null)

    private val failed = source(SourceStatus.Failed(StoreFailure.NETWORK))

    @Test
    fun `only network failure of every uncached source shows a disconnected state`() {
        val state = SkillStoreUiState(sources = listOf(failed))
        assertThat(state.emptyPageKind()).isEqualTo(PageStateKind.Offline)
        val http = source(SourceStatus.Failed(StoreFailure.HTTP, 503))
        assertThat(state.copy(sources = listOf(failed, http)).emptyPageKind()).isEqualTo(PageStateKind.Error)
        val healthy = source(SourceStatus.Ready)
        assertThat(state.copy(sources = listOf(failed, healthy)).emptyPageKind()).isEqualTo(PageStateKind.Empty)
        assertThat(state.copy(sources = emptyList()).emptyPageKind()).isEqualTo(PageStateKind.Empty)
    }

    @Test
    fun `refresh and cached filtering retain their own state`() {
        val state = SkillStoreUiState(sources = listOf(failed), query = "test")
        assertThat(state.copy(refreshing = true).emptyPageKind()).isEqualTo(PageStateKind.Loading)
        assertThat(state.copy(sources = listOf(failed.copy(skillCount = 2))).emptyPageKind())
            .isEqualTo(PageStateKind.NoResults)
        assertThat(SkillStoreUiState(filter = StoreFilter.UPDATES).emptyPageKind()).isEqualTo(PageStateKind.Empty)
        assertThat(SkillStoreUiState(categoryId = "media").emptyPageKind()).isEqualTo(PageStateKind.NoResults)
        assertThat(SkillStoreUiState(filter = StoreFilter.INSTALLED).emptyPageKind()).isEqualTo(PageStateKind.NoResults)
    }
}
