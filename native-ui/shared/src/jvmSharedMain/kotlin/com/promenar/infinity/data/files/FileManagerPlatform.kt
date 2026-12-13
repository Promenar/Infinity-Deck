package com.promenar.infinity.data.files

import com.promenar.infinity.platform.LegacyContext
import java.io.File
import java.io.InputStream

internal data class FileImportMetadata(val displayName: String?, val sizeBytes: Long?)

internal interface FileManagerPlatform {
    val cacheDir: File
    fun importMetadata(uri: String): FileImportMetadata
    fun openImport(uri: String): InputStream
    fun share(file: File, name: String? = null): String
}

internal expect fun platformFileManager(context: LegacyContext): FileManagerPlatform
internal expect fun platformDocumentAuthority(uri: String): String?
internal expect fun platformIndexableFile(mimeType: String?, name: String): Boolean

internal expect fun platformIndexableSnapshot(mimeType: String): Boolean
