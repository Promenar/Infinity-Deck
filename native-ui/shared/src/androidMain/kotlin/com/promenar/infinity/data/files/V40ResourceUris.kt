package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isKnowledgeBaseSource
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.domain.files.ResourceId
import com.promenar.infinity.domain.files.ResourceIdentity
import com.promenar.infinity.domain.files.ResourceRelativePath
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.files.ResourceUri
import com.promenar.infinity.domain.files.ResourceUriException
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.infra.util.Sha256Utils

/** v40 的旧主键保留大小写区分，无法直接编码的主键使用稳定映射。 */
internal fun resourceUri(scheme: ResourceScheme, id: String, path: String = "/"): ResourceUri {
    val resourceId = try {
        ResourceId(id)
    } catch (_: ResourceUriException) {
        ResourceId("v40-${Sha256Utils.hash(id)}")
    }
    return ResourceUri(ResourceIdentity(scheme, resourceId), ResourceRelativePath.fromDisplayPath(path))
}

internal fun linuxResourceUri(path: String = "/") = resourceUri(ResourceScheme.LINUX, "local", path)

internal fun ExternalMount.resourceUri(): ResourceUri = when {
    isKnowledgeBaseSource -> resourceUri(ResourceScheme.KNOWLEDGE, sourceId)
    isSftpRemoteSource -> resourceUri(ResourceScheme.SFTP, SftpRemoteMountSpec.decode(sourceId)?.libraryMountId ?: id)
    else -> resourceUri(ResourceScheme.PHONE, id)
}

/** 真实命令地址沿用现行执行器判定。 */
internal fun ExternalMount.realExecutionPath(): String? =
    runCatching { ExternalMountPaths.commandAccess(this).realPath }.getOrNull()
