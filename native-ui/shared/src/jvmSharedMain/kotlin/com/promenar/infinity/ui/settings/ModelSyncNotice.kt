package com.promenar.infinity.ui.settings

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.provider_models_sync_failed
import com.promenar.infinity.resources.provider_models_sync_no_models
import com.promenar.infinity.resources.provider_models_sync_provider_not_found
import com.promenar.infinity.resources.provider_models_sync_up_to_date
import com.promenar.infinity.resources.provider_models_synced
import com.promenar.infinity.resources.shared_loading
import com.promenar.infinity.ui.common.status.NoticeSeverity
import com.promenar.infinity.ui.common.status.UiStatusNotice
import java.util.concurrent.atomic.AtomicBoolean
import org.jetbrains.compose.resources.StringResource

/** 跨端同步提示模板：展示层据 [resource] 与 [args] 还原本地化文案。 */
data class ResolvedSyncNotice(
    val resource: StringResource,
    val args: List<Any> = emptyList(),
)

/**
 * Provider 模型同步的结构化状态码（F-2）。稳定、不随 locale 变化。
 * 展示文案由 [resourceTemplate] 映射到 Compose Multiplatform stringResource，UI 据 [UiStatusNotice.severity] 着色。
 */
object ModelSyncNotice {
    const val CODE_LOADING = "provider_models.loading"
    const val CODE_PROVIDER_NOT_FOUND = "provider_models.provider_not_found"
    const val CODE_SYNCED = "provider_models.synced"
    const val CODE_UP_TO_DATE = "provider_models.up_to_date"
    const val CODE_NO_MODELS_FOUND = "provider_models.no_models_found"
    const val CODE_SYNC_FAILED = "provider_models.sync_failed"

    fun loading(): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Info,
        code = CODE_LOADING,
    )

    fun providerNotFound(): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Error,
        code = CODE_PROVIDER_NOT_FOUND,
    )

    fun synced(newCount: Int, updatedCount: Int): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Success,
        code = CODE_SYNCED,
        formatArgs = listOf(newCount, updatedCount),
    )

    fun upToDate(): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Success,
        code = CODE_UP_TO_DATE,
    )

    fun noModelsFound(): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Warning,
        code = CODE_NO_MODELS_FOUND,
    )

    fun syncFailed(technical: String?): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Error,
        code = CODE_SYNC_FAILED,
        technical = technical,
    )

    /**
     * 纯函数：将 [notice] 映射到跨端展示用的 StringResource 模板。
     * 未知 code 返回 null，调用方须显示安全通用文案，不得泄漏 code/裸串。
     */
    fun resourceTemplate(notice: UiStatusNotice): ResolvedSyncNotice? = when (notice.code) {
        CODE_LOADING -> ResolvedSyncNotice(Res.string.shared_loading)
        CODE_PROVIDER_NOT_FOUND -> ResolvedSyncNotice(Res.string.provider_models_sync_provider_not_found)
        CODE_SYNCED -> ResolvedSyncNotice(
            Res.string.provider_models_synced,
            listOf(
                notice.formatArgs.getOrElse(0) { 0 },
                notice.formatArgs.getOrElse(1) { 0 },
            ),
        )
        CODE_UP_TO_DATE -> ResolvedSyncNotice(Res.string.provider_models_sync_up_to_date)
        CODE_NO_MODELS_FOUND -> ResolvedSyncNotice(Res.string.provider_models_sync_no_models)
        CODE_SYNC_FAILED -> ResolvedSyncNotice(Res.string.provider_models_sync_failed)
        else -> null
    }
}

internal enum class ProviderModelsListState {
    Loading,
    Error,
    Empty,
    SearchEmpty,
    Content,
}

internal fun reduceProviderModelsListState(
    isLoading: Boolean,
    modelCount: Int,
    filteredCount: Int,
    searchQuery: String,
    notice: UiStatusNotice?,
): ProviderModelsListState = when {
    isLoading && modelCount == 0 -> ProviderModelsListState.Loading
    notice?.severity == NoticeSeverity.Error && modelCount == 0 -> ProviderModelsListState.Error
    modelCount == 0 -> ProviderModelsListState.Empty
    searchQuery.isNotBlank() && filteredCount == 0 -> ProviderModelsListState.SearchEmpty
    else -> ProviderModelsListState.Content
}

/**
 * 列表区域上方的提示条：只显示列表本身看不出的结果。
 * 加载中由同步按钮的进度与列表占位表达；列表已显示“没有模型”或“同步失败”时不再重复。
 */
internal fun visibleSyncNotice(
    notice: UiStatusNotice?,
    listState: ProviderModelsListState,
): UiStatusNotice? {
    if (notice == null) return null
    val duplicated = when (notice.code) {
        ModelSyncNotice.CODE_LOADING -> true
        ModelSyncNotice.CODE_NO_MODELS_FOUND -> listState == ProviderModelsListState.Empty
        ModelSyncNotice.CODE_SYNC_FAILED -> listState == ProviderModelsListState.Error
        else -> false
    }
    return notice.takeUnless { duplicated }
}

/** 同步请求的进程内幂等门禁，避免快速连点启动重复网络请求。 */
internal class ModelSyncGate {
    private val acquired = AtomicBoolean(false)

    fun tryAcquire(): Boolean = acquired.compareAndSet(false, true)

    fun release() {
        acquired.set(false)
    }
}
