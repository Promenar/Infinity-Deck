package com.promenar.infinity.ui.library

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyLibraryViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 LibraryViewModel.factory(runtime) 装配")

internal actual fun legacyLibraryAskViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 LibraryAskViewModel.factory(runtime) 装配")

/** Desktop 资料库主 ViewModel 装配工厂：直连 [DesktopLibraryRuntime] 与 [DesktopAppGraph.wave3]。 */
fun LibraryViewModel.Companion.factory(
    runtime: DesktopLibraryRuntime,
): ViewModelProvider.Factory = factory(
    knowledge = runtime.graph.wave3.libraryKnowledgeSource,
    files = runtime.fileManagerServices,
    citations = runtime.citations,
    workspaceLibrary = runtime.workspaceLibrary,
    removeExternalMountAction = runtime::removeExternalMount,
    setMountReadOnlyAction = runtime::setMountReadOnly,
)

/** Desktop 问资料 ViewModel 装配工厂：直连 [DesktopLibraryRuntime] 的语义检索与文件检索。 */
fun LibraryAskViewModel.Companion.factory(
    runtime: DesktopLibraryRuntime,
): ViewModelProvider.Factory = factory(
    service = runtime.graph.wave3.libraryAskService,
    explorerSearch = runtime.fileManagerServices.explorerSearch,
    locationsFlow = runtime.fileManagerServices.locations.observeLibraryLocations(),
)

/** Desktop 问资料轻量装配工厂：允许直接从 [DesktopAppGraph] 独立构建。 */
fun LibraryAskViewModel.Companion.factory(
    graph: DesktopAppGraph,
    fileServices: FileManagerServices? = null,
): ViewModelProvider.Factory = factory(
    service = graph.wave3.libraryAskService,
    explorerSearch = fileServices?.explorerSearch,
    locationsFlow = fileServices?.locations?.observeLibraryLocations(),
)
