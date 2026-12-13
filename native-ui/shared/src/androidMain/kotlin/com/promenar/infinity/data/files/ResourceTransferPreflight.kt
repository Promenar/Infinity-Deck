package com.promenar.infinity.data.files

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import java.io.File

/** 只解析系统共享存储提供商已授权目录的物理等价路径，实际读写仍走 SAF。 */
internal fun sharedSafPhysicalRoot(context: Context, source: String): File? = runCatching {
    val uri = Uri.parse(source)
    if (uri.authority != "com.android.externalstorage.documents") return null
    val id = DocumentsContract.getTreeDocumentId(uri)
    val volumeId = id.substringBefore(':')
    val relative = id.substringAfter(':', "")
    val storage = context.getSystemService(StorageManager::class.java)
    val root = storage.storageVolumes.firstOrNull { volume ->
        if (volumeId == "primary") volume.isPrimary else volume.uuid.equals(volumeId, ignoreCase = true)
    }?.directory ?: return null
    val normalized = com.promenar.infinity.domain.storage.ExternalFolderPaths.normalize(relative)
    root.resolve(normalized.removePrefix("/")).takeIf { it.isDirectory }
}.getOrNull()

internal actual fun platformDocumentAuthority(uri: String): String? = Uri.parse(uri).authority
