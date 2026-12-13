package com.promenar.infinity.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.ssh.RemoteSha256Receipt
import com.promenar.infinity.data.storage.RemotePreviewCacheStats
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.storage.RemoteTransferRequest
import com.promenar.infinity.domain.storage.RemoteTransferTask
import kotlinx.coroutines.flow.Flow

@Composable
internal actual fun rememberPlatformFileManagerRemoteActions(): FileManagerRemoteActions? {
    val app = LocalContext.current.applicationContext as? InfinityApplication ?: return null
    return remember(app) {
        object : FileManagerRemoteActions {
            override val tasks: Flow<List<RemoteTransferTask>>
                get() = app.remoteTransferManager.tasks

            override val cacheStats: Flow<RemotePreviewCacheStats?>
                get() = app.remotePreviewCache.stats

            override suspend fun enqueuePreviewCache(request: RemoteTransferRequest) {
                app.remoteTransferManager.enqueuePreviewCache(request)
            }

            override suspend fun computeRemoteFileSha256(
                mountId: String,
                scopeKey: String,
                relativePath: String,
            ): RemoteSha256Receipt = app.computeRemoteFileSha256(mountId, scopeKey, relativePath)

            override suspend fun enqueueResourceDownload(
                request: RemoteTransferRequest,
                targetDirectory: FileRef,
                name: String,
            ) {
                app.enqueueResourceDownload(
                    request = request,
                    targetDirectory = targetDirectory,
                    name = name,
                )
            }
        }
    }
}
