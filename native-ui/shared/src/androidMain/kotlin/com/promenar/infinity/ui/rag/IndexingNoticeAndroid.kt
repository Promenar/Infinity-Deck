package com.promenar.infinity.ui.rag

import com.promenar.infinity.R
import com.promenar.infinity.ui.common.status.ResolvedStatus
import com.promenar.infinity.ui.common.status.UiStatusNotice

/** Android 兼容扩展：供现有单元测试与尚未迁移的 Android 调用方解析 R.string 资源 ID。 */
fun IndexingNotice.template(notice: UiStatusNotice): ResolvedStatus? = when (notice.code) {
    IndexingNotice.CODE_PENDING -> ResolvedStatus(R.string.rag_index_phase_pending)
    IndexingNotice.CODE_EXTRACTING_SOURCE -> ResolvedStatus(R.string.rag_index_phase_extracting_source)
    IndexingNotice.CODE_CHUNKING -> ResolvedStatus(R.string.rag_index_phase_chunking)
    IndexingNotice.CODE_VECTORIZING -> ResolvedStatus(
        R.string.rag_index_phase_vectorizing,
        listOf(notice.formatArgs.getOrElse(0) { "?" }),
    )
    IndexingNotice.CODE_SAVING -> ResolvedStatus(R.string.rag_index_phase_saving)
    IndexingNotice.CODE_EXTRACTING_KG -> ResolvedStatus(R.string.rag_index_phase_extracting_kg)
    IndexingNotice.CODE_COMPLETED -> ResolvedStatus(R.string.rag_index_phase_completed)
    IndexingNotice.CODE_PARTIAL -> ResolvedStatus(R.string.rag_index_phase_partial)
    IndexingNotice.CODE_KG_PROGRESS -> ResolvedStatus(R.string.kg_extraction_progress, notice.formatArgs)
    IndexingNotice.CODE_KG_PARTIAL -> ResolvedStatus(R.string.kg_extraction_partial, notice.formatArgs)
    IndexingNotice.CODE_KG_CONFIRMATION -> ResolvedStatus(R.string.kg_extraction_confirmation_needed, notice.formatArgs)
    IndexingNotice.CODE_WARNING -> ResolvedStatus(R.string.rag_index_phase_warning)
    IndexingNotice.CODE_FAILED -> ResolvedStatus(R.string.rag_index_phase_failed)
    IndexingNotice.CODE_OPERATION_FAILED -> ResolvedStatus(R.string.library_knowledge_action_failed)
    IndexingNotice.CODE_IMPORT_FAILED -> ResolvedStatus(R.string.rag_import_failed)
    IndexingNotice.CODE_MOVE_FAILED -> ResolvedStatus(R.string.common_cd_failed)
    IndexingNotice.CODE_DELETE_FAILED -> ResolvedStatus(R.string.permanent_delete_rag_failed)
    else -> null
}
