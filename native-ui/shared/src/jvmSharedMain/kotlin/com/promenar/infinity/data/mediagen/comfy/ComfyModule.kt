package com.promenar.infinity.data.mediagen.comfy

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyPreferences
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.media.WorkspaceMediaStore
import okhttp3.OkHttpClient
import java.io.File

/** 由应用持有一个实例，供注册表、队列、ComfyUI 执行引擎与界面复用。 */
class ComfyModule(
    preferences: KeyValueStore,
    secrets: SecretStore,
    client: OkHttpClient,
    resolver: WorkspaceMediaResolver,
    store: WorkspaceMediaStore,
    appFilesDir: File = File(System.getProperty("java.io.tmpdir"), "infinity_comfy_files"),
    appCacheDir: File = File(System.getProperty("java.io.tmpdir"), "infinity_comfy_cache"),
    launchProvider: () -> SubmitterPythonLaunch? = { null },
    linuxBridge: ComfyLinuxSubmitterBridge? = null,
    stageWorkspaceDirectory: (suspend (sessionId: String, virtualDirPath: String, destDir: File) -> Boolean)? = null,
) {
    constructor(
        preferences: LegacyPreferences,
        secrets: SecretStore,
        client: OkHttpClient,
        resolver: WorkspaceMediaResolver,
        store: WorkspaceMediaStore,
        appFilesDir: File = File(System.getProperty("java.io.tmpdir"), "infinity_comfy_files"),
        appCacheDir: File = File(System.getProperty("java.io.tmpdir"), "infinity_comfy_cache"),
        linuxBridge: ComfyLinuxSubmitterBridge? = null,
        stageWorkspaceDirectory: (suspend (String, String, File) -> Boolean)? = null,
    ) : this(preferences.asKeyValueStore("infinity_settings"), secrets, client, resolver, store,
        appFilesDir, appCacheDir, linuxBridge = linuxBridge, stageWorkspaceDirectory = stageWorkspaceDirectory)

    private val transportClient = client.forComfyTransport()
    private val credentials = ComfyCredentials(secrets)
    private val http = OkHttpComfyHttp(transportClient, credentials, File(appCacheDir, "comfy_upload_spill"))
    val submitterFiles: ComfySubmitterFileStore = FileComfySubmitterFileStore(File(appFilesDir, "comfy_submitters"))
    val chainStore: StatefulChainStore = FileStatefulChainStore(File(appFilesDir, "comfy_chains"))
    val repository = ComfyRepository(
        storage = PreferenceComfyConfigurationStorage(preferences),
        credentials = credentials,
        http = http,
        submitterFiles = submitterFiles,
    )
    val submitterRunner = ComfySubmitterRunner(
        submitterFiles = submitterFiles,
        scratchRoot = File(appCacheDir, "comfy_submitter_runs"),
        launchProvider = launchProvider,
        linuxBridge = linuxBridge,
    )
    val executionEngine = ComfyWorkflowExecutionEngine(
        repository = repository,
        chainStore = chainStore,
        credentials = credentials,
        http = http,
        proxyClient = transportClient,
        runner = submitterRunner,
        resolver = resolver,
        store = store,
        scratchRoot = File(appCacheDir, "comfy_workflow_exec"),
        stageWorkspaceDirectory = stageWorkspaceDirectory,
    )
    val backend = ComfyBackend(repository, http, resolver, store, WebSocketComfyProgress(transportClient, credentials))
    val channels: ComfyTemplateChannelSource get() = repository
}
