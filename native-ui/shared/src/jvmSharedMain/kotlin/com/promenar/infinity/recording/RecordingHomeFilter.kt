package com.promenar.infinity.recording

internal enum class RecordingHomeFilter {
    All, Organized, Pending, LongForm;

    fun matches(item: RecordingSession, query: String): Boolean {
        val included = when (this) {
            All -> true
            Organized -> item.organized.isNotBlank()
            Pending -> item.organized.isBlank()
            LongForm -> item.durationMs >= 600_000L
        }
        return included && (query.isEmpty() || item.title.contains(query, ignoreCase = true) ||
            item.organized.contains(query, ignoreCase = true))
    }
}

/** 其他入口可启动录音。已改写的整理稿只能由用户主动确认离开。 */
internal fun canFollowActiveRecording(editing: Boolean, text: String, baseline: String): Boolean =
    !editing || text == baseline
