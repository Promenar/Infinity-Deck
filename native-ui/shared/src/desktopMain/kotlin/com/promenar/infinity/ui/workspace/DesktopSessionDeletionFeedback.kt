package com.promenar.infinity.ui.workspace

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.delete_session_archived_kb
import com.promenar.infinity.resources.delete_session_promoted_project
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import org.jetbrains.compose.resources.getString

internal suspend fun announceDesktopKeptFiles(controller: InfinityNoticeController?, result: SessionDeletionResult) {
    val kept = result as? SessionDeletionResult.DeletedKeepingFiles ?: return
    val resource = if (kept.archivePath == null) Res.string.delete_session_promoted_project
    else Res.string.delete_session_archived_kb
    controller?.show(severity = InfinityNoticeSeverity.SUCCESS, message = getString(resource, kept.displayName), source = InfinityNoticeSource.CHAT)
}
