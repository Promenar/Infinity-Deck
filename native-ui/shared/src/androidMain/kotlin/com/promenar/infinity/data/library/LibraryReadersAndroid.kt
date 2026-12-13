package com.promenar.infinity.data.library

import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.repository.AndroidWorkspaceContentFileOps
import com.promenar.infinity.data.repository.WorkspaceFileOps
import java.io.File

@Suppress("FunctionName")
internal fun LibraryTextReader(
    fileEntryDao: FileEntryDao,
    ensureRoot: suspend () -> FileEntry,
    fileOps: WorkspaceFileOps,
): LibraryTextReader = LibraryTextReader(fileEntryDao, ensureRoot, AndroidWorkspaceContentFileOps(fileOps))

@Suppress("FunctionName")
internal fun LibraryExtractedDocumentReader(
    fileDao: FileEntryDao,
    ensureRoot: suspend () -> FileEntry,
    cacheDirectory: File,
    fileOps: WorkspaceFileOps,
    extract: (suspend (FileEntry, Int) -> LibraryExtractedText)? = null,
): LibraryExtractedDocumentReader {
    val content = AndroidWorkspaceContentFileOps(fileOps)
    return if (extract == null) LibraryExtractedDocumentReader(fileDao, ensureRoot, cacheDirectory, content)
    else LibraryExtractedDocumentReader(fileDao, ensureRoot, cacheDirectory, content, extract)
}
