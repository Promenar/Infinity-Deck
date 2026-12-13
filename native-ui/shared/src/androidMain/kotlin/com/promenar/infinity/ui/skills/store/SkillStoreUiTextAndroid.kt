package com.promenar.infinity.ui.skills.store

import android.content.Context
import com.promenar.infinity.R
import com.promenar.infinity.data.skills.store.StoreFailure

/** Android 非组合兼容重载：保留 `storeFailureText(Context, ...)` 供 Android 调用方使用。 */
fun storeFailureText(context: Context, failure: StoreFailure, httpStatus: Int?): String = when (failure) {
    StoreFailure.NETWORK -> context.getString(R.string.skill_store_failure_network)
    StoreFailure.HTTP -> httpStatus?.let { context.getString(R.string.skill_store_failure_http, it) }
        ?: context.getString(R.string.skill_store_failure_http_unknown)
    StoreFailure.TOO_LARGE -> context.getString(R.string.skill_store_failure_too_large)
    StoreFailure.HASH_MISMATCH -> context.getString(R.string.skill_store_failure_hash)
    StoreFailure.FILE_LIST_MISMATCH -> context.getString(R.string.skill_store_failure_file_list)
    StoreFailure.NAME_MISMATCH -> context.getString(R.string.skill_store_failure_name)
    StoreFailure.INVALID_PACKAGE -> context.getString(R.string.skill_store_failure_package)
    StoreFailure.INVALID_CATALOG -> context.getString(R.string.skill_store_failure_catalog)
    StoreFailure.UNSUPPORTED_SCHEMA -> context.getString(R.string.skill_store_failure_schema)
    StoreFailure.INVALID_URL -> context.getString(R.string.skill_store_failure_url)
    StoreFailure.DUPLICATE_SOURCE -> context.getString(R.string.skill_store_failure_duplicate)
    StoreFailure.SOURCE_LIMIT -> context.getString(R.string.skill_store_failure_limit)
    StoreFailure.STORAGE -> context.getString(R.string.skill_store_failure_storage)
}
