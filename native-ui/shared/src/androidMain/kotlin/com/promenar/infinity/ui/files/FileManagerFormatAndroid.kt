package com.promenar.infinity.ui.files

import android.content.res.Resources
import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.domain.files.FileCollectionTag
import com.promenar.infinity.domain.files.FileCollectionTagKind
import com.promenar.infinity.domain.files.FileGraphState
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileSortKey
import com.promenar.infinity.domain.files.FileTypeFilter
import com.promenar.infinity.domain.files.FolderCollectionKind
import com.promenar.infinity.domain.files.FolderCollectionSummary
import com.promenar.infinity.domain.files.KnowledgeIndexState
import com.promenar.infinity.ui.files.state.FileManagerNotice

/*
 * Android 端资源 ID / Resources 兼容壳：保留既有 androidMain / debug 原型 / 单元测试的 @StringRes 与 Resources 重载。
 */

@StringRes
internal fun sortKeyLabel(key: FileSortKey): Int = when (key) {
    FileSortKey.NAME -> R.string.fm_sort_name
    FileSortKey.MODIFIED -> R.string.fm_sort_modified
    FileSortKey.SIZE -> R.string.fm_sort_size
    FileSortKey.TYPE -> R.string.fm_sort_type
}

@StringRes
internal fun typeFilterLabel(filter: FileTypeFilter): Int = when (filter) {
    FileTypeFilter.DOCUMENT -> R.string.fm_type_document
    FileTypeFilter.IMAGE -> R.string.fm_type_image
    FileTypeFilter.AUDIO -> R.string.fm_type_audio
    FileTypeFilter.VIDEO -> R.string.fm_type_video
    FileTypeFilter.ARCHIVE -> R.string.fm_type_archive
    FileTypeFilter.CODE -> R.string.fm_type_code
    FileTypeFilter.OTHER -> R.string.fm_type_other
}

@StringRes
internal fun knowledgeBadgeLabel(state: KnowledgeIndexState): Int? = when (state) {
    KnowledgeIndexState.FAILED -> R.string.fm_knowledge_failed
    KnowledgeIndexState.QUEUED -> R.string.fm_knowledge_queued
    KnowledgeIndexState.STALE -> R.string.fm_knowledge_stale
    KnowledgeIndexState.INDEXING -> R.string.fm_knowledge_indexing
    KnowledgeIndexState.NONE, KnowledgeIndexState.INDEXED, KnowledgeIndexState.UNSUPPORTED -> null
}

@StringRes
internal fun graphStatusLabel(state: FileGraphState): Int? = when (state) {
    FileGraphState.EXTRACTED -> R.string.lrc_graph_extracted
    FileGraphState.PARTIAL -> R.string.lrc_graph_partial
    FileGraphState.CONFIRMATION_REQUIRED -> R.string.lrc_graph_confirm
    FileGraphState.FAILED -> R.string.lrc_graph_failed
    FileGraphState.NOT_EXTRACTED -> null
}

internal fun FileCollectionTag.label(resources: Resources): String = when (kind) {
    FileCollectionTagKind.STANDALONE -> resources.getString(R.string.kda_mode_standalone)
    FileCollectionTagKind.SHARED -> resources.getString(R.string.lrc_kind_shared)
    FileCollectionTagKind.COLLECTION -> title
}

internal fun FolderCollectionSummary.metaSegments(resources: Resources): List<String> = listOf(
    when (kind) {
        FolderCollectionKind.WORK -> resources.getString(R.string.lrc_kind_work)
        FolderCollectionKind.SHARED -> resources.getString(R.string.lrc_kind_shared)
        FolderCollectionKind.MERGED -> title
    },
    resources.getString(R.string.lrc_extracted, extracted, total),
)

@StringRes
internal fun knowledgeStateLabel(state: KnowledgeIndexState): Int = when (state) {
    KnowledgeIndexState.NONE -> R.string.fm_knowledge_none
    KnowledgeIndexState.QUEUED -> R.string.fm_knowledge_queued
    KnowledgeIndexState.INDEXING -> R.string.fm_knowledge_indexing
    KnowledgeIndexState.INDEXED -> R.string.fm_knowledge_indexed
    KnowledgeIndexState.FAILED -> R.string.fm_knowledge_failed
    KnowledgeIndexState.STALE -> R.string.fm_knowledge_stale
    KnowledgeIndexState.UNSUPPORTED -> R.string.fm_knowledge_unsupported
}

@StringRes
internal fun opCodeReason(code: FileOpCode): Int = when (code) {
    FileOpCode.NAME_EXISTS -> R.string.fm_error_name_exists
    FileOpCode.INVALID_NAME -> R.string.fm_error_invalid_name
    FileOpCode.NOT_FOUND -> R.string.fm_error_not_found
    FileOpCode.READ_ONLY -> R.string.fm_error_read_only
    FileOpCode.PERMISSION_LOST -> R.string.fm_error_permission_lost
    FileOpCode.TOO_LARGE -> R.string.fm_error_too_large
    FileOpCode.NO_SPACE -> R.string.fm_error_no_space
    FileOpCode.UNSUPPORTED -> R.string.fm_error_unsupported
    FileOpCode.CONFLICT -> R.string.fm_error_conflict
    FileOpCode.IO -> R.string.fm_error_io
}

@StringRes
private fun noticeKindLabel(kind: FileManagerNotice.Kind): Int = when (kind) {
    FileManagerNotice.Kind.CREATE -> R.string.fm_kind_create
    FileManagerNotice.Kind.RENAME -> R.string.fm_kind_rename
    FileManagerNotice.Kind.COPY -> R.string.fm_kind_copy
    FileManagerNotice.Kind.MOVE -> R.string.fm_kind_move
    FileManagerNotice.Kind.DELETE -> R.string.fm_kind_delete
    FileManagerNotice.Kind.COMPRESS -> R.string.fm_kind_compress
    FileManagerNotice.Kind.EXTRACT -> R.string.fm_kind_extract
    FileManagerNotice.Kind.IMPORT -> R.string.fm_kind_import
    FileManagerNotice.Kind.PIN -> R.string.fm_kind_pin
    FileManagerNotice.Kind.ARCHIVE_KB -> R.string.explorer_kind_archive_kb
}

internal fun fileNoticeText(resources: Resources, notice: FileManagerNotice): String = when (notice) {
    is FileManagerNotice.Done -> doneText(resources, notice)
    is FileManagerNotice.Failed -> {
        val action = resources.getString(noticeKindLabel(notice.kind))
        val reason = resources.getString(opCodeReason(notice.code))
        if (notice.total > 1 && notice.failedCount < notice.total) {
            resources.getString(R.string.fm_notice_failed_some, action, notice.failedCount, notice.total, reason)
        } else {
            resources.getString(R.string.fm_notice_failed, action, reason)
        }
    }
}

private fun doneText(resources: Resources, notice: FileManagerNotice.Done): String {
    val n = notice.count
    val target = notice.target
    return when (notice.kind) {
        FileManagerNotice.Kind.CREATE -> resources.getString(R.string.fm_notice_created)
        FileManagerNotice.Kind.RENAME -> resources.getString(R.string.fm_notice_renamed)
        FileManagerNotice.Kind.COPY -> if (target != null) {
            resources.getQuantityString(R.plurals.fm_notice_copied_to, n, n, target)
        } else {
            resources.getQuantityString(R.plurals.fm_notice_copied, n, n)
        }
        FileManagerNotice.Kind.MOVE -> if (target != null) {
            resources.getQuantityString(R.plurals.fm_notice_moved_to, n, n, target)
        } else {
            resources.getQuantityString(R.plurals.fm_notice_moved, n, n)
        }
        FileManagerNotice.Kind.DELETE -> resources.getQuantityString(R.plurals.permanent_delete_success, n, n)
        FileManagerNotice.Kind.COMPRESS -> resources.getString(R.string.fm_notice_compressed)
        FileManagerNotice.Kind.EXTRACT -> resources.getString(R.string.fm_notice_extracted)
        FileManagerNotice.Kind.IMPORT -> resources.getQuantityString(R.plurals.fm_notice_imported, n, n)
        FileManagerNotice.Kind.PIN -> resources.getString(R.string.fm_notice_pinned)
        FileManagerNotice.Kind.ARCHIVE_KB -> resources.getString(R.string.explorer_notice_archive_kb_done, n)
    }
}
