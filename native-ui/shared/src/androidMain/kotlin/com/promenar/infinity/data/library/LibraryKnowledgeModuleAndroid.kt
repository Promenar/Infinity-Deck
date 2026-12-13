package com.promenar.infinity.data.library

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.library.runtime.LibraryKnowledgeModule as SharedLibraryKnowledgeModule
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.remote.stableModelId
import com.promenar.infinity.domain.library.LibraryKnowledgeSource
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_knowledge_root
import com.promenar.infinity.resources.library_knowledge_index_failed
import com.promenar.infinity.resources.library_knowledge_action_failed
import com.promenar.infinity.resources.library_knowledge_confirm_graph
import com.promenar.infinity.resources.library_knowledge_fragments_busy
import com.promenar.infinity.resources.library_graph_error_parse
import com.promenar.infinity.resources.library_graph_error_timeout
import com.promenar.infinity.resources.library_graph_error_provider
import com.promenar.infinity.resources.library_graph_budget_calls
import com.promenar.infinity.resources.library_graph_budget_output
import com.promenar.infinity.resources.library_graph_budget_duration
import com.promenar.infinity.resources.library_graph_error
import com.promenar.infinity.resources.library_format_pdf_no_text_layer
import com.promenar.infinity.resources.library_format_text_encoding_unrecognized
import com.promenar.infinity.resources.library_format_unsupported_format
import com.promenar.infinity.resources.library_format_doc_invalid

object LibraryKnowledgeModule {
    fun create(application: InfinityApplication): LibraryKnowledgeSource {
        val database = application.database
        val preferences = AndroidKeyValueStoreFactory(application)
        val ragSettings = RagConfigPersistence(preferences.open(RagConfigPersistence.PREFERENCES_NAME))
        val indexer = LibraryDocumentIndexer(
            queue = application::awaitVectorizationQueue,
            taskDao = database.vectorizationTaskDao(),
            fileDao = database.fileEntryDao(),
            sessionGate = application.sessionExecutionGate,
            graphEnabled = { ragSettings.loadFullConfig().enableKnowledgeGraph },
        )
        return SharedLibraryKnowledgeModule.create(
            database = database,
            ensureRoot = { application.globalKnowledgeWorkspaceProvisioner.ensureRoot() },
            queueState = application.vectorizationQueueState,
            cacheDirectory = application.cacheDir,
            indexer = indexer,
            settings = preferences.open("infinity_settings"),
            ragSettings = ragSettings,
            sessionGate = application.sessionExecutionGate,
            graphExtractor = { application.graphExtractor },
            mainModel = { application.getSavedProviderConfig()?.model?.takeIf { it.isNotBlank() }?.let { stableModelId("default", it) } },
            graphModelLabel = { id -> ProviderManager.getInstance().providerModels.value.firstOrNull { it.id == id }?.name },
            resolveString = { application.getString(androidStrings.getValue(it)) },
        )
    }

    private val androidStrings = mapOf(
        Res.string.library_knowledge_root to R.string.library_knowledge_root,
        Res.string.library_knowledge_index_failed to R.string.library_knowledge_index_failed,
        Res.string.library_knowledge_action_failed to R.string.library_knowledge_action_failed,
        Res.string.library_knowledge_confirm_graph to R.string.library_knowledge_confirm_graph,
        Res.string.library_knowledge_fragments_busy to R.string.library_knowledge_fragments_busy,
        Res.string.library_graph_error_parse to R.string.library_graph_error_parse,
        Res.string.library_graph_error_timeout to R.string.library_graph_error_timeout,
        Res.string.library_graph_error_provider to R.string.library_graph_error_provider,
        Res.string.library_graph_budget_calls to R.string.library_graph_budget_calls,
        Res.string.library_graph_budget_output to R.string.library_graph_budget_output,
        Res.string.library_graph_budget_duration to R.string.library_graph_budget_duration,
        Res.string.library_graph_error to R.string.library_graph_error,
        Res.string.library_format_pdf_no_text_layer to R.string.library_format_pdf_no_text_layer,
        Res.string.library_format_text_encoding_unrecognized to R.string.library_format_text_encoding_unrecognized,
        Res.string.library_format_unsupported_format to R.string.library_format_unsupported_format,
        Res.string.library_format_doc_invalid to R.string.library_format_doc_invalid,
    )
}
