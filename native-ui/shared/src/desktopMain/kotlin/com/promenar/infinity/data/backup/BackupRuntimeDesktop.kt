package com.promenar.infinity.data.backup

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.LegacyContext
import java.nio.file.Path

internal actual fun createLegacyBackupRuntime(
    context: LegacyContext,
    database: InfinityDatabase,
    liveSecretStore: SecretStore,
    userSkillsRoot: Path?,
): BackupRuntime = error("桌面宿主应通过备份运行时门面装配")
