package com.promenar.infinity.data.files

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.share.core.AndroidSafContentSource
import com.promenar.infinity.share.core.SharedFileImporter
import java.io.File

internal actual fun platformFileManager(context: Context): FileManagerPlatform = object : FileManagerPlatform {
    private val importer = AndroidSafContentSource(context.contentResolver)
    override val cacheDir: File get() = context.cacheDir

    override fun importMetadata(uri: String): FileImportMetadata {
        val source = Uri.parse(uri)
        if (source.scheme != "content") throw FileOpException(FileOpCode.UNSUPPORTED)
        val metadata = importer.metadata(source)
        return FileImportMetadata(metadata.displayName, metadata.sizeBytes)
    }

    override fun openImport(uri: String) = importer.open(Uri.parse(uri))
    override fun share(file: File, name: String?): String {
        val authority = "${context.packageName}.fileprovider"
        return (if (name == null) FileProvider.getUriForFile(context, authority, file)
            else FileProvider.getUriForFile(context, authority, file, name)).toString()
    }
}

internal actual fun platformIndexableFile(mimeType: String?, name: String): Boolean =
    SharedFileImporter.isParseable(mimeType, name)

internal actual fun platformIndexableSnapshot(mimeType: String): Boolean =
    mimeType in SharedFileImporter.SUPPORTED_MIME_TYPES
