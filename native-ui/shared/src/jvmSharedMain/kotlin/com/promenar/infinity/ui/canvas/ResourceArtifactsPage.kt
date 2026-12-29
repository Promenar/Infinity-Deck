package com.promenar.infinity.ui.canvas

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.promenar.infinity.data.artifact.ArtifactCandidate
import com.promenar.infinity.data.artifact.ArtifactSummary
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_search_no_results
import com.promenar.infinity.resources.resource_shelf_title
import com.promenar.infinity.ui.chat.ChatInspectorCanvasEmpty
import com.promenar.infinity.ui.common.InfinityPageSearch
import com.promenar.infinity.ui.common.InfinitySearchTopBar
import org.jetbrains.compose.resources.stringResource

internal data class ResourceArtifacts(
    val saved: List<ArtifactSummary>,
    val pending: List<ArtifactCandidate>,
    val allowBatch: Boolean,
)

internal fun filterResourceArtifacts(
    artifacts: List<ArtifactSummary>,
    candidates: List<ArtifactCandidate>,
    query: String,
): ResourceArtifacts {
    val term = query.trim()
    if (term.isEmpty()) return ResourceArtifacts(artifacts, candidates, allowBatch = true)
    fun String?.matchesQuery() = this?.contains(term, ignoreCase = true) == true
    return ResourceArtifacts(
        artifacts.filter { it.title.matchesQuery() || it.fileName.matchesQuery() || it.sourcePath.matchesQuery() },
        candidates.filter { it.fileName.matchesQuery() || it.path.matchesQuery() },
        // 批量收录与忽略始终作用于整个会话，筛选期间仅保留单项操作。
        allowBatch = false,
    )
}

@Composable
internal fun ResourceArtifactsPage(session: CanvasSessionAccess?, onBack: () -> Unit) {
    var query by rememberSaveable(session?.sessionId) { mutableStateOf("") }
    var searching by rememberSaveable(session?.sessionId) { mutableStateOf(false) }
    val artifacts = session?.artifacts.orEmpty()
    val candidates = session?.candidates.orEmpty()
    val result = remember(artifacts, candidates, query) { filterResourceArtifacts(artifacts, candidates, query) }
    Column(Modifier.fillMaxSize()) {
        InfinitySearchTopBar(
            title = stringResource(Res.string.resource_shelf_title),
            search = InfinityPageSearch(query, searching, { query = it }, { searching = it }),
            onBack = onBack,
        )
        when {
            session == null || (artifacts.isEmpty() && candidates.isEmpty()) -> ChatInspectorCanvasEmpty()
            result.saved.isEmpty() && result.pending.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.common_search_no_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> ArtifactsContent(
                artifacts = result.saved,
                candidates = result.pending,
                onOpen = session.openArtifact,
                onClaim = session.claimCandidate,
                onIgnore = session.ignoreCandidate,
                onClaimAll = session.claimAllCandidates,
                onIgnoreAll = session.ignoreAllCandidates,
                batchBusy = session.batchActionInProgress,
                allowBatch = result.allowBatch,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
