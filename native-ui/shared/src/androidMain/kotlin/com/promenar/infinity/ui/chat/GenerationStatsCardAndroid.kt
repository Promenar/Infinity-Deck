package com.promenar.infinity.ui.chat

import com.promenar.infinity.R
import java.util.Locale

/** Android 兼容辅助：保留 `R.string.*` 资源 ID 格式供既有单测无感断言。 */
internal data class GenerationStatsText(val resId: Int, val args: List<Any>)

internal fun formatStatsDuration(durationMs: Long, locale: Locale): GenerationStatsText {
    val safe = durationMs.coerceAtLeast(0)
    return when {
        safe < 1_000 -> GenerationStatsText(R.string.generation_stats_duration_ms, listOf(formatStatsCount(safe, locale)))
        safe < 60_000 -> GenerationStatsText(
            R.string.generation_stats_duration_seconds,
            listOf(formatStatsRate(safe / 1_000.0, locale)),
        )
        else -> {
            val totalSeconds = safe / 1_000
            GenerationStatsText(
                R.string.generation_stats_duration_minutes,
                listOf((totalSeconds / 60).toInt(), (totalSeconds % 60).toInt()),
            )
        }
    }
}
