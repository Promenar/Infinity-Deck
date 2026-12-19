package com.promenar.infinity.data.export

import com.promenar.infinity.platform.LegacyContext
import java.io.File
import java.io.InputStream

internal class SessionExportPlatform(
    val cacheDir: File,
    val assets: ExportAssets,
    val snapshotRenderer: ExportSnapshotRenderer,
    val labels: suspend () -> ExportLabels,
    val openLocalAttachment: (String) -> InputStream,
)

internal expect fun platformSessionExport(context: LegacyContext): SessionExportPlatform
