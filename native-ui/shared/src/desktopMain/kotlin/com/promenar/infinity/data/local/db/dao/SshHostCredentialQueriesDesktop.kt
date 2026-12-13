package com.promenar.infinity.data.local.db.dao

import com.promenar.infinity.data.local.db.entity.SshHostEntity
import kotlinx.coroutines.runBlocking

actual abstract class SshHostCredentialQueries actual constructor()

internal actual fun SshHostDao.findByIdSyncForCredential(id: String): SshHostEntity? =
    runBlocking { findById(id) }
