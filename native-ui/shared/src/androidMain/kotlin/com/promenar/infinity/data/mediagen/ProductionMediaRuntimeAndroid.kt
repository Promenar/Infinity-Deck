package com.promenar.infinity.data.mediagen

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.production.AndroidShotPlanningMessages
import com.promenar.infinity.data.production.DefaultProductionWorkspaceFiles
import com.promenar.infinity.data.production.WorkspaceChainMediaOps

@Suppress("FunctionName")
fun ProductionMediaRuntime(app: InfinityApplication): ProductionMediaRuntime {
    val files = DefaultProductionWorkspaceFiles(app.workspaceRepository, app.fileOperationRepository,
        app.externalFolderManager, app.workspaceMediaResolver, app.sessionRunModes::modeFor, app.sessionWorkspaceResolver::resolve)
    return ProductionMediaRuntime(app.database, ProviderManager.getInstance(), files, app.productionRepository,
        app.workspaceMediaResolver, app.workspaceMediaStore, app.workspaceMediaDownloader, app.comfyMedia, app.cacheDir,
        WorkspaceChainMediaOps(app, app.workspaceMediaResolver, app.workspaceMediaStore) { session, path, file ->
            files.publishChainMedia(session, path, file, app.cacheDir)
        },
        AndroidShotPlanningMessages(app),
        getQueue = { app.mediaGenerationModule?.queue },
        installQueue = { registry, bindings, concurrency, available ->
            app.installMediaGeneration(registry, bindings, concurrency, available)
        },
        resumeQueue = { app.mediaGenerationModule?.resume() })
}
