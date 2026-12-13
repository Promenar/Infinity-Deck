package com.promenar.infinity.data.schedule

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.background.schedule.AndroidScheduleBackend

internal actual fun legacyScheduleBackend(context: LegacyContext): ScheduleBackend = AndroidScheduleBackend(context)
