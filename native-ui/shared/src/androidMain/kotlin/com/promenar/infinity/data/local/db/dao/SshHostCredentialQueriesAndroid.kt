package com.promenar.infinity.data.local.db.dao

import androidx.room.Query
import com.promenar.infinity.data.local.db.entity.SshHostEntity

actual abstract class SshHostCredentialQueries actual constructor() {
    @Query("SELECT * FROM ssh_hosts WHERE id = :id")
    abstract fun findByIdForCredential(id: String): SshHostEntity?
}

internal actual fun SshHostDao.findByIdSyncForCredential(id: String): SshHostEntity? =
    findByIdForCredential(id)
