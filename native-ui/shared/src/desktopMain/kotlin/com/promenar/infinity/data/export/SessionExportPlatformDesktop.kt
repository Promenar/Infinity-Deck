package com.promenar.infinity.data.export

import com.promenar.infinity.platform.LegacyContext

internal actual fun platformSessionExport(context: LegacyContext): SessionExportPlatform =
    SessionExportPlatform(
        context.services.paths.cacheDir,
        ExportAssets(context.services.assets::readBytes),
        DesktopExportSnapshotRenderer,
        ::composeExportLabels,
        { error("附件没有可用的本地来源") },
    )
