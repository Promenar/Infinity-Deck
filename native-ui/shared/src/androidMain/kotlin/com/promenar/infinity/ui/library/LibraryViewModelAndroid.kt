package com.promenar.infinity.ui.library

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.library.LibraryKnowledgeModule
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyLibraryViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return LibraryViewModel.factory(
        knowledge = LibraryKnowledgeModule.create(app),
        files = app.fileManagerServices,
        citations = app.knowledgeCitationRepository,
        workspaceLibrary = app.workspaceLibrary,
        removeExternalMountAction = { mountId ->
            app.externalFolderManager.remove(mountId)
            app.fileManagerServices.pins.unpinLocation("external:$mountId")
        },
        setMountReadOnlyAction = { mountId, readOnly ->
            app.externalFolderManager.setMountReadOnly(mountId, readOnly)
        },
    )
}

internal actual fun legacyLibraryAskViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return LibraryAskViewModel.factory(
        service = app.libraryAskService,
        explorerSearch = app.fileManagerServices.explorerSearch,
        locationsFlow = app.fileManagerServices.locations.observeLibraryLocations(),
    )
}
