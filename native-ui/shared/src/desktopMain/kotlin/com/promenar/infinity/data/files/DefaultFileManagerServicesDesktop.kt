package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.RemotePreviewCache
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.platform.LegacyApplication

internal actual fun createPlatformFileManagerServices(
    application: LegacyApplication,
    isSessionBusy: suspend (String) -> Boolean,
    remotePreviewCache: RemotePreviewCache?,
    remoteHostIdentity: suspend (ExternalMount) -> String?,
): DefaultFileManagerServices =
    error("桌面文件服务需通过工作区应用图装配")
