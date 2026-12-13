package com.promenar.infinity.data.repository

import com.promenar.infinity.platform.LegacyContext

internal actual fun legacyBackupRepositoryDependencies(context: LegacyContext): LegacyBackupRepositoryDependencies =
    error("桌面宿主应通过备份运行时门面装配")
