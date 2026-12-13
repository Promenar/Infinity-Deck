package com.promenar.infinity.domain.chat

const val DEFAULT_HISTORY_WINDOW_SIZE: Int = 60
const val HISTORY_WINDOW_PAGE_STEP: Int = 60

data class HistoryWindowState(
    val loadedCount: Int = 0,
    val totalCount: Int = 0,
    val hasOlder: Boolean = false,
    val loadingOlder: Boolean = false,
) {
    val remainingCount: Int get() = (totalCount - loadedCount).coerceAtLeast(0)
}
