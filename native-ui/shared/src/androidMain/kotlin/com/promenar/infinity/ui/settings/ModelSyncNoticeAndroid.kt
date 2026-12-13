package com.promenar.infinity.ui.settings

import com.promenar.infinity.R
import com.promenar.infinity.ui.common.status.ResolvedStatus
import com.promenar.infinity.ui.common.status.UiStatusNotice

/** Android 兼容扩展：供现有单元测试与尚未迁移的 Android 调用方解析 R.string 资源 ID。 */
fun ModelSyncNotice.template(notice: UiStatusNotice): ResolvedStatus? = when (notice.code) {
    ModelSyncNotice.CODE_LOADING -> ResolvedStatus(R.string.shared_loading)
    ModelSyncNotice.CODE_PROVIDER_NOT_FOUND -> ResolvedStatus(R.string.provider_models_sync_provider_not_found)
    ModelSyncNotice.CODE_SYNCED -> ResolvedStatus(
        R.string.provider_models_synced,
        listOf(
            notice.formatArgs.getOrElse(0) { 0 },
            notice.formatArgs.getOrElse(1) { 0 },
        ),
    )
    ModelSyncNotice.CODE_UP_TO_DATE -> ResolvedStatus(R.string.provider_models_sync_up_to_date)
    ModelSyncNotice.CODE_NO_MODELS_FOUND -> ResolvedStatus(R.string.provider_models_sync_no_models)
    ModelSyncNotice.CODE_SYNC_FAILED -> ResolvedStatus(R.string.provider_models_sync_failed)
    else -> null
}
