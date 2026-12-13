package com.promenar.infinity.ui.common

import androidx.annotation.StringRes
import com.promenar.infinity.R

/** Android 资源 ID 兼容映射，供尚未迁移的 Android 单元测试调用；跨端代码请改用 [labelStringResource]。 */
@StringRes
internal fun FileIndexStatus.labelResource(): Int = when (this) {
    FileIndexStatus.INDEXED -> R.string.rag_status_ready
    FileIndexStatus.INDEXING -> R.string.rag_status_indexing
    FileIndexStatus.STALE -> R.string.rag_status_pending
    FileIndexStatus.NOT_INDEXED -> R.string.rag_status_pending
    FileIndexStatus.FAILED -> R.string.rag_status_error
}

/** Android 资源 ID 兼容映射，供尚未迁移的 Android 单元测试调用；跨端代码请改用 [descriptionStringResource]。 */
@StringRes
internal fun KgStatus.descriptionResource(): Int = when (this) {
    KgStatus.COMPLETED -> R.string.common_cd_success
    KgStatus.PARTIAL -> R.string.kg_status_partial
    KgStatus.IN_PROGRESS -> R.string.rag_status_indexing
    KgStatus.FAILED -> R.string.common_cd_failed
    KgStatus.NOT_STARTED -> R.string.rag_status_pending
}
