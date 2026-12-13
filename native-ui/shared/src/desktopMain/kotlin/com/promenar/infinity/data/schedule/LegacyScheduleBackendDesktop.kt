package com.promenar.infinity.data.schedule

import com.promenar.infinity.platform.LegacyContext

internal actual fun legacyScheduleBackend(context: LegacyContext): ScheduleBackend = error("桌面定时任务需要显式注入调度器")
