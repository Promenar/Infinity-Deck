package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.RemotePreviewCache
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.files.ExplorerSearch
import com.promenar.infinity.domain.files.FileLocationsSource
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.files.FileOperations
import com.promenar.infinity.domain.files.PinnedFolderStore
import com.promenar.infinity.platform.LegacyApplication

/** 文件服务可独立注入，生产环境通过 create 组合现有应用服务。 */
class DefaultFileManagerServices(
    override val locations: FileLocationsSource,
    override val operations: FileOperations,
    override val pins: PinnedFolderStore,
    override val explorerSearch: ExplorerSearch? = null,
    override val remoteInvalidations: kotlinx.coroutines.flow.Flow<Unit> = kotlinx.coroutines.flow.emptyFlow(),
) : FileManagerServices {
    companion object {
        fun create(app: LegacyApplication, isSessionBusy: suspend (String) -> Boolean): DefaultFileManagerServices =
            create(app, isSessionBusy, null)

        fun create(
            app: LegacyApplication,
            isSessionBusy: suspend (String) -> Boolean,
            remotePreviewCache: RemotePreviewCache?,
            remoteHostIdentity: suspend (ExternalMount) -> String? = { null },
        ): DefaultFileManagerServices = createPlatformFileManagerServices(app, isSessionBusy, remotePreviewCache, remoteHostIdentity)
    }
}

internal expect fun createPlatformFileManagerServices(
    application: LegacyApplication,
    isSessionBusy: suspend (String) -> Boolean,
    remotePreviewCache: RemotePreviewCache?,
    remoteHostIdentity: suspend (ExternalMount) -> String?,
): DefaultFileManagerServices
