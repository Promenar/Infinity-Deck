package com.promenar.infinity.data.library.runtime

import com.promenar.infinity.data.library.DefaultLibraryKnowledgeSource
import com.promenar.infinity.data.library.LibraryDocumentIndexer
import com.promenar.infinity.data.library.LibraryExtractedDocumentReader
import com.promenar.infinity.data.library.LibraryTextReader
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.VectorizationTaskEntity
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.GraphExtractor
import com.promenar.infinity.data.rag.KgExtractionSettings
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.domain.library.GraphEstimate
import com.promenar.infinity.domain.library.LibraryKnowledgeSource
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_graph_budget_calls
import com.promenar.infinity.resources.library_graph_budget_duration
import com.promenar.infinity.resources.library_graph_budget_output
import com.promenar.infinity.resources.library_graph_error
import com.promenar.infinity.resources.library_graph_error_parse
import com.promenar.infinity.resources.library_graph_error_provider
import com.promenar.infinity.resources.library_graph_error_timeout
import com.promenar.infinity.resources.library_knowledge_action_failed
import com.promenar.infinity.resources.library_knowledge_confirm_graph
import com.promenar.infinity.resources.library_knowledge_fragments_busy
import com.promenar.infinity.resources.library_knowledge_index_failed
import com.promenar.infinity.resources.library_knowledge_root
import java.io.File
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal object LibraryKnowledgeModule {
    fun create(
        database: InfinityDatabase,
        ensureRoot: suspend () -> FileEntry,
        queueState: StateFlow<VectorizationQueue.QueueState>,
        cacheDirectory: File,
        indexer: LibraryDocumentIndexer,
        settings: KeyValueStore,
        ragSettings: RagConfigPersistence,
        sessionGate: SessionExecutionGate,
        graphExtractor: () -> GraphExtractor,
        mainModel: () -> String?,
        graphModelLabel: (String) -> String?,
        resolveString: (StringResource) -> String,
    ): LibraryKnowledgeSource {
        val textReader = LibraryTextReader(
            fileEntryDao = database.fileEntryDao(),
            ensureRoot = ensureRoot,
        )
        val extractedReader = LibraryExtractedDocumentReader(
            fileDao = database.fileEntryDao(),
            ensureRoot = ensureRoot,
            cacheDirectory = cacheDirectory,
        )
        return DefaultLibraryKnowledgeSource(
            database = database,
            ensureRoot = ensureRoot,
            queueState = queueState,
            readText = textReader::read,
            retryIndex = { root, entry ->
                val task = database.vectorizationTaskDao().getByDocId(entry.uuid)
                    .filter { it.workspaceRootUuid == root && it.type in setOf("document", VectorizationQueue.TYPE_DOCUMENT_REFERENCE) }
                    .maxWithOrNull(compareBy<VectorizationTaskEntity> { it.targetEpoch }
                        .thenBy { it.updatedAt }.thenBy { it.createdAt })
                when {
                    task == null -> false
                    task.type == VectorizationQueue.TYPE_DOCUMENT_REFERENCE && task.status == "pending" -> indexer.resumePending(root, entry, task)
                    task.status !in setOf("failed", "partial", "interrupted") -> false
                    task.error == VectorizationQueue.KG_CONFIRMATION_REQUIRED -> false
                    task.type == VectorizationQueue.TYPE_DOCUMENT_REFERENCE -> indexer.retryReference(root, entry.uuid)
                    else -> indexer.retryLegacy(root, entry)
                }
            },
            rebuildIndex = { root, entry -> indexer.enqueue(root, entry) },
            preferences = settings,
            sessionGate = sessionGate,
            libraryLabel = { resolveString(Res.string.library_knowledge_root) },
            failedReason = { resolveString(Res.string.library_knowledge_index_failed) },
            actionFailedReason = { resolveString(Res.string.library_knowledge_action_failed) },
            confirmationReason = { resolveString(Res.string.library_knowledge_confirm_graph) },
            memoryBusyReason = { resolveString(Res.string.library_knowledge_fragments_busy) },
            extractDocument = extractedReader::read,
            estimateGraph = { entry ->
                val config = ragSettings.loadFullConfig()
                val text = DocumentReferenceExtractor(config.docChunkSize, config.chunkOverlap).extract(entry).graphText
                if (text.isBlank()) null else {
                    val estimate = graphExtractor().estimate(text)
                    val model = KgExtractionSettings.resolve(
                        config,
                        settings.getString("preset_summary_model", null),
                        mainModel(),
                    ).modelId
                    val label = model?.let { id ->
                        graphModelLabel(id)?.takeIf { it.isNotBlank() } ?: id.substringAfter("::", id)
                    }
                    GraphEstimate(estimate.windows, estimate.calls, estimate.outputTokenLimit, estimate.requiresConfirmation, label)
                }
            },
            enqueueGraph = indexer::enqueueGraph,
            graphReason = { error ->
                val id = when (error) {
                    "kg.failed.parse" -> Res.string.library_graph_error_parse
                    "kg.failed.timeout" -> Res.string.library_graph_error_timeout
                    "kg.failed.provider" -> Res.string.library_graph_error_provider
                    "kg.budget.calls" -> Res.string.library_graph_budget_calls
                    "kg.budget.output_tokens" -> Res.string.library_graph_budget_output
                    "kg.budget.duration" -> Res.string.library_graph_budget_duration
                    else -> Res.string.library_graph_error
                }
                resolveString(id)
            },
            formatReason = { error -> LibraryFormatErrors.resourceFor(error)?.let(resolveString) },
        )
    }

    suspend fun localizedStrings(): (StringResource) -> String {
        val resources = listOf(
            Res.string.library_knowledge_root,
            Res.string.library_knowledge_index_failed,
            Res.string.library_knowledge_action_failed,
            Res.string.library_knowledge_confirm_graph,
            Res.string.library_knowledge_fragments_busy,
            Res.string.library_graph_error_parse,
            Res.string.library_graph_error_timeout,
            Res.string.library_graph_error_provider,
            Res.string.library_graph_budget_calls,
            Res.string.library_graph_budget_output,
            Res.string.library_graph_budget_duration,
            Res.string.library_graph_error,
        ) + LibraryFormatErrors.resources
        val translations = resources.associateWith { getString(it) }
        return translations::getValue
    }
}
