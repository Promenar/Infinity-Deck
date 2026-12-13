package com.promenar.infinity.data.storage

internal class SftpDirectoryBudget(val limit: Int) : kotlin.coroutines.AbstractCoroutineContextElement(Key) {
    companion object Key : kotlin.coroutines.CoroutineContext.Key<SftpDirectoryBudget>
}
