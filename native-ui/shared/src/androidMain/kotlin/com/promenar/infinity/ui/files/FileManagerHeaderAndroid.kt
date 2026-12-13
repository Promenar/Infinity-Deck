package com.promenar.infinity.ui.files

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind

/** Android 端资源 ID 兼容函数：保留既有宿主单元测试对 `R.string.*` 的直接断言。 */
@StringRes
internal fun plainFolderSubtitleRes(location: FileLocation): Int = when (location.storageKind) {
    FileLocationStorageKind.EXTERNAL_MOUNT ->
        if (location.capabilities.writable) R.string.fm_source_external_folder
        else R.string.fm_source_external_folder_readonly
    FileLocationStorageKind.SFTP_REMOTE ->
        if (location.capabilities.writable) R.string.fm_source_sftp_remote
        else R.string.fm_source_sftp_remote_readonly
    FileLocationStorageKind.SHARED_STORAGE -> R.string.fm_source_shared_storage
    FileLocationStorageKind.APP_PROJECT -> R.string.fm_source_project_workspace
    FileLocationStorageKind.RETAINED_SESSION -> R.string.fm_source_retained_workspace
    FileLocationStorageKind.BRANCH_WORKTREE -> R.string.fm_source_worktree
    FileLocationStorageKind.LINUX_HOME -> R.string.fm_source_linux_home
    FileLocationStorageKind.USER_SKILLS -> R.string.sheet_tool_user_skills
    FileLocationStorageKind.BUILTIN -> when (location.kind) {
        FileLocationKind.KNOWLEDGE_BASE -> R.string.fm_source_storage
        else -> R.string.fm_source_local_workspace
    }
}
