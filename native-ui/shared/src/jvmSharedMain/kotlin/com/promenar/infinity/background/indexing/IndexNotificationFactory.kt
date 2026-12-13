package com.promenar.infinity.background.indexing

internal data class IndexNotificationContent(val text: String, val progressPercent: Int?)

internal fun indexNotificationContent(
    state: IndexNotificationState?,
    starting: () -> String,
    untitled: () -> String,
    format: (name: String, position: Int, total: Int) -> String,
): IndexNotificationContent = if (state == null) {
    IndexNotificationContent(starting(), null)
} else {
    IndexNotificationContent(format(state.docTitle ?: untitled(), state.position, state.total), state.progressPercent)
}
