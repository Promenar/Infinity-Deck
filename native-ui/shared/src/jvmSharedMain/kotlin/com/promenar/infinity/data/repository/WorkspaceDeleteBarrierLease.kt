package com.promenar.infinity.data.repository

interface WorkspaceDeleteBarrierLease {
    suspend fun awaitReady()
    suspend fun commit()
    suspend fun abort()
}
