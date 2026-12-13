package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_rag_breakdown_documents
import com.promenar.infinity.resources.chat_rag_breakdown_graph
import com.promenar.infinity.resources.chat_rag_breakdown_jit
import com.promenar.infinity.resources.chat_rag_breakdown_memory
import com.promenar.infinity.resources.chat_rag_scope_segment
import com.promenar.infinity.resources.chat_rag_summary_empty
import com.promenar.infinity.resources.chat_rag_summary_failed
import com.promenar.infinity.resources.chat_rag_summary_hit
import com.promenar.infinity.resources.chat_rag_summary_no_scope
import com.promenar.infinity.resources.chat_rag_summary_rerank_failed
import com.promenar.infinity.resources.chat_rag_summary_reranked
import com.promenar.infinity.resources.chat_rag_summary_unavailable
import com.promenar.infinity.resources.document_scope_all
import com.promenar.infinity.resources.document_scope_workspace
import com.promenar.infinity.resources.graph_scope_agent
import com.promenar.infinity.resources.graph_scope_all_agents
import com.promenar.infinity.resources.graph_scope_session
import com.promenar.infinity.resources.kg_spaces_shared_collection_title
import com.promenar.infinity.resources.ks_graph_lock_agent
import com.promenar.infinity.resources.ks_graph_mode_read_only
import com.promenar.infinity.resources.ks_graph_mode_read_write
import com.promenar.infinity.resources.memory_scope_agent
import com.promenar.infinity.resources.memory_scope_all_agents
import com.promenar.infinity.resources.memory_scope_session
import com.promenar.infinity.resources.perm_docs_value_count
import com.promenar.infinity.resources.rag_details_kind_document
import com.promenar.infinity.resources.rag_details_kind_memory
import com.promenar.infinity.resources.rag_details_kind_state
import com.promenar.infinity.resources.rag_details_kind_summary
import com.promenar.infinity.resources.rag_details_occurred_at
import com.promenar.infinity.resources.rag_details_rank_from_down
import com.promenar.infinity.resources.rag_details_rank_from_up
import com.promenar.infinity.resources.rag_details_rank_unchanged
import com.promenar.infinity.resources.rag_details_score_fused
import com.promenar.infinity.resources.rag_details_score_rerank_value
import com.promenar.infinity.resources.rag_details_score_similarity
import com.promenar.infinity.resources.rag_trace_duration
import com.promenar.infinity.resources.rag_trace_empty_hint
import com.promenar.infinity.resources.rag_trace_failed_hint
import com.promenar.infinity.resources.rag_trace_graph_name
import com.promenar.infinity.resources.rag_trace_graph_session
import com.promenar.infinity.resources.rag_trace_headline_empty
import com.promenar.infinity.resources.rag_trace_headline_hit
import com.promenar.infinity.resources.rag_trace_jit
import com.promenar.infinity.resources.rag_trace_jit_model
import com.promenar.infinity.resources.rag_trace_label_graph
import com.promenar.infinity.resources.rag_trace_label_ranking
import com.promenar.infinity.resources.rag_trace_label_rerank
import com.promenar.infinity.resources.rag_trace_label_scope
import com.promenar.infinity.resources.rag_trace_label_sources
import com.promenar.infinity.resources.rag_trace_label_time
import com.promenar.infinity.resources.rag_trace_no_scope_hint
import com.promenar.infinity.resources.rag_trace_ranking_hybrid
import com.promenar.infinity.resources.rag_trace_ranking_vector
import com.promenar.infinity.resources.rag_trace_reach_agents
import com.promenar.infinity.resources.rag_trace_reach_sessions
import com.promenar.infinity.resources.rag_trace_rerank_value_api
import com.promenar.infinity.resources.rag_trace_rerank_value_failed
import com.promenar.infinity.resources.rag_trace_rerank_value_llm
import com.promenar.infinity.resources.rag_trace_rerank_value_off
import com.promenar.infinity.resources.rag_trace_rerank_value_skipped
import com.promenar.infinity.resources.rag_trace_scope_bound_graph
import com.promenar.infinity.resources.rag_trace_scope_documents
import com.promenar.infinity.resources.rag_trace_scope_graph
import com.promenar.infinity.resources.rag_trace_scope_memory
import com.promenar.infinity.resources.rag_trace_source_documents
import com.promenar.infinity.resources.rag_trace_source_memory
import com.promenar.infinity.resources.rag_trace_unavailable_hint
import com.promenar.infinity.resources.settings_ia_doc_scope_kb
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

private val androidStringToCmp: Map<Int, StringResource> = mapOf(
    R.string.chat_rag_summary_hit to Res.string.chat_rag_summary_hit,
    R.string.chat_rag_summary_reranked to Res.string.chat_rag_summary_reranked,
    R.string.chat_rag_summary_rerank_failed to Res.string.chat_rag_summary_rerank_failed,
    R.string.chat_rag_summary_empty to Res.string.chat_rag_summary_empty,
    R.string.chat_rag_summary_unavailable to Res.string.chat_rag_summary_unavailable,
    R.string.chat_rag_summary_no_scope to Res.string.chat_rag_summary_no_scope,
    R.string.chat_rag_summary_failed to Res.string.chat_rag_summary_failed,
    R.string.rag_trace_headline_hit to Res.string.rag_trace_headline_hit,
    R.string.rag_trace_headline_empty to Res.string.rag_trace_headline_empty,
    R.string.rag_trace_empty_hint to Res.string.rag_trace_empty_hint,
    R.string.rag_trace_unavailable_hint to Res.string.rag_trace_unavailable_hint,
    R.string.rag_trace_no_scope_hint to Res.string.rag_trace_no_scope_hint,
    R.string.rag_trace_failed_hint to Res.string.rag_trace_failed_hint,
    R.string.rag_trace_source_memory to Res.string.rag_trace_source_memory,
    R.string.rag_trace_source_documents to Res.string.rag_trace_source_documents,
    R.string.rag_trace_label_sources to Res.string.rag_trace_label_sources,
    R.string.rag_trace_scope_memory to Res.string.rag_trace_scope_memory,
    R.string.rag_trace_scope_bound_graph to Res.string.rag_trace_scope_bound_graph,
    R.string.ks_graph_mode_read_only to Res.string.ks_graph_mode_read_only,
    R.string.ks_graph_mode_read_write to Res.string.ks_graph_mode_read_write,
    R.string.ks_graph_lock_agent to Res.string.ks_graph_lock_agent,
    R.string.rag_trace_scope_graph to Res.string.rag_trace_scope_graph,
    R.string.rag_trace_scope_documents to Res.string.rag_trace_scope_documents,
    R.string.rag_trace_label_scope to Res.string.rag_trace_label_scope,
    R.string.rag_trace_label_ranking to Res.string.rag_trace_label_ranking,
    R.string.rag_trace_ranking_hybrid to Res.string.rag_trace_ranking_hybrid,
    R.string.rag_trace_ranking_vector to Res.string.rag_trace_ranking_vector,
    R.string.rag_trace_label_rerank to Res.string.rag_trace_label_rerank,
    R.string.rag_trace_label_graph to Res.string.rag_trace_label_graph,
    R.string.rag_trace_jit to Res.string.rag_trace_jit,
    R.string.rag_trace_jit_model to Res.string.rag_trace_jit_model,
    R.string.rag_trace_label_time to Res.string.rag_trace_label_time,
    R.string.rag_trace_duration to Res.string.rag_trace_duration,
    R.string.kg_spaces_shared_collection_title to Res.string.kg_spaces_shared_collection_title,
    R.string.rag_trace_graph_session to Res.string.rag_trace_graph_session,
    R.string.rag_trace_graph_name to Res.string.rag_trace_graph_name,
    R.string.chat_rag_scope_segment to Res.string.chat_rag_scope_segment,
    R.string.chat_rag_breakdown_memory to Res.string.chat_rag_breakdown_memory,
    R.string.chat_rag_breakdown_documents to Res.string.chat_rag_breakdown_documents,
    R.string.chat_rag_breakdown_graph to Res.string.chat_rag_breakdown_graph,
    R.string.chat_rag_breakdown_jit to Res.string.chat_rag_breakdown_jit,
    R.string.rag_trace_rerank_value_api to Res.string.rag_trace_rerank_value_api,
    R.string.rag_trace_rerank_value_llm to Res.string.rag_trace_rerank_value_llm,
    R.string.rag_trace_rerank_value_skipped to Res.string.rag_trace_rerank_value_skipped,
    R.string.rag_trace_rerank_value_failed to Res.string.rag_trace_rerank_value_failed,
    R.string.rag_trace_rerank_value_off to Res.string.rag_trace_rerank_value_off,
    R.string.rag_details_kind_memory to Res.string.rag_details_kind_memory,
    R.string.rag_details_kind_document to Res.string.rag_details_kind_document,
    R.string.rag_details_kind_summary to Res.string.rag_details_kind_summary,
    R.string.rag_details_kind_state to Res.string.rag_details_kind_state,
    R.string.rag_details_occurred_at to Res.string.rag_details_occurred_at,
    R.string.rag_details_score_fused to Res.string.rag_details_score_fused,
    R.string.rag_details_score_similarity to Res.string.rag_details_score_similarity,
    R.string.rag_details_score_rerank_value to Res.string.rag_details_score_rerank_value,
    R.string.rag_details_rank_from_up to Res.string.rag_details_rank_from_up,
    R.string.rag_details_rank_from_down to Res.string.rag_details_rank_from_down,
    R.string.rag_details_rank_unchanged to Res.string.rag_details_rank_unchanged,
    R.string.memory_scope_session to Res.string.memory_scope_session,
    R.string.memory_scope_agent to Res.string.memory_scope_agent,
    R.string.memory_scope_all_agents to Res.string.memory_scope_all_agents,
    R.string.graph_scope_session to Res.string.graph_scope_session,
    R.string.graph_scope_agent to Res.string.graph_scope_agent,
    R.string.graph_scope_all_agents to Res.string.graph_scope_all_agents,
    R.string.document_scope_workspace to Res.string.document_scope_workspace,
    R.string.settings_ia_doc_scope_kb to Res.string.settings_ia_doc_scope_kb,
    R.string.document_scope_all to Res.string.document_scope_all,
)

private val cmpStringToAndroid: Map<StringResource, Int> =
    androidStringToCmp.entries.associate { (androidId, cmp) -> cmp to androidId }

private val androidPluralToCmp: Map<Int, PluralStringResource> = mapOf(
    R.plurals.rag_trace_reach_sessions to Res.plurals.rag_trace_reach_sessions,
    R.plurals.rag_trace_reach_agents to Res.plurals.rag_trace_reach_agents,
    R.plurals.perm_docs_value_count to Res.plurals.perm_docs_value_count,
)

private val cmpPluralToAndroid: Map<PluralStringResource, Int> =
    androidPluralToCmp.entries.associate { (androidId, cmp) -> cmp to androidId }

/** Android 兼容工厂：供尚未迁移的 Android 单测/调用方用 `R.string`/`R.plurals` 构造 [RagText]。 */
fun RagText(resId: Int, args: List<Any> = emptyList(), quantity: Int? = null): RagText =
    if (quantity != null) {
        RagText(
            resource = null,
            args = args,
            quantity = quantity,
            pluralResource = androidPluralToCmp[resId],
        )
    } else {
        RagText(
            resource = androidStringToCmp[resId],
            args = args,
            quantity = null,
            pluralResource = null,
        )
    }

val RagText.resId: Int
    get() = pluralResource?.let { cmpPluralToAndroid[it] }
        ?: resource?.let { cmpStringToAndroid[it] }
        ?: 0

internal val RagTraceRow.label: Int
    get() = cmpStringToAndroid[labelResource] ?: 0

internal fun RagTraceRow(label: Int, lines: List<List<RagText>>): RagTraceRow =
    RagTraceRow(
        labelResource = androidStringToCmp[label] ?: Res.string.rag_trace_label_sources,
        lines = lines,
    )
