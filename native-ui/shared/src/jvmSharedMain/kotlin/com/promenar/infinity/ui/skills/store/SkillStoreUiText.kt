package com.promenar.infinity.ui.skills.store

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.skills.store.SkillChannel
import com.promenar.infinity.data.skills.store.StoreFailure
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.skill_store_channels_both
import com.promenar.infinity.resources.skill_store_failure_catalog
import com.promenar.infinity.resources.skill_store_failure_duplicate
import com.promenar.infinity.resources.skill_store_failure_file_list
import com.promenar.infinity.resources.skill_store_failure_hash
import com.promenar.infinity.resources.skill_store_failure_http
import com.promenar.infinity.resources.skill_store_failure_http_unknown
import com.promenar.infinity.resources.skill_store_failure_limit
import com.promenar.infinity.resources.skill_store_failure_name
import com.promenar.infinity.resources.skill_store_failure_network
import com.promenar.infinity.resources.skill_store_failure_package
import com.promenar.infinity.resources.skill_store_failure_schema
import com.promenar.infinity.resources.skill_store_failure_storage
import com.promenar.infinity.resources.skill_store_failure_too_large
import com.promenar.infinity.resources.skill_store_failure_url
import com.promenar.infinity.resources.skill_store_tag_sideload_only
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** 商店失败原因对应的跨端文案资源；[StoreFailure.HTTP] 在有状态码时单独格式化。 */
private fun storeFailureResource(failure: StoreFailure): StringResource = when (failure) {
    StoreFailure.NETWORK -> Res.string.skill_store_failure_network
    StoreFailure.HTTP -> Res.string.skill_store_failure_http_unknown
    StoreFailure.TOO_LARGE -> Res.string.skill_store_failure_too_large
    StoreFailure.HASH_MISMATCH -> Res.string.skill_store_failure_hash
    StoreFailure.FILE_LIST_MISMATCH -> Res.string.skill_store_failure_file_list
    StoreFailure.NAME_MISMATCH -> Res.string.skill_store_failure_name
    StoreFailure.INVALID_PACKAGE -> Res.string.skill_store_failure_package
    StoreFailure.INVALID_CATALOG -> Res.string.skill_store_failure_catalog
    StoreFailure.UNSUPPORTED_SCHEMA -> Res.string.skill_store_failure_schema
    StoreFailure.INVALID_URL -> Res.string.skill_store_failure_url
    StoreFailure.DUPLICATE_SOURCE -> Res.string.skill_store_failure_duplicate
    StoreFailure.SOURCE_LIMIT -> Res.string.skill_store_failure_limit
    StoreFailure.STORAGE -> Res.string.skill_store_failure_storage
}

/** 协程上下文中解析商店失败原因文案。 */
suspend fun storeFailureMessage(failure: StoreFailure, httpStatus: Int?): String =
    if (failure == StoreFailure.HTTP && httpStatus != null) {
        getString(Res.string.skill_store_failure_http, httpStatus)
    } else {
        getString(storeFailureResource(failure))
    }

/** 商店失败原因的界面文案；数据层只给出枚举与可选的 HTTP 状态码。 */
@Composable
fun storeFailureText(failure: StoreFailure, httpStatus: Int?): String =
    if (failure == StoreFailure.HTTP && httpStatus != null) {
        stringResource(Res.string.skill_store_failure_http, httpStatus)
    } else {
        stringResource(storeFailureResource(failure))
    }

/** 字节数按跨平台统一格式缩写（KB、MB）。 */
@Composable
fun storeSizeText(bytes: Long): String = formatPlatformShortFileSize(bytes)

/** 适用版本：两个渠道都支持时写“侧载与 Play”，只支持侧载时写“仅侧载”。 */
@Composable
fun storeChannelsText(channels: Set<SkillChannel>): String = when {
    SkillChannel.SIDELOAD in channels && SkillChannel.PLAY in channels -> stringResource(Res.string.skill_store_channels_both)
    SkillChannel.SIDELOAD in channels -> stringResource(Res.string.skill_store_tag_sideload_only)
    else -> "Play"
}
