package com.promenar.infinity.data.mediagen.comfy

import android.content.SharedPreferences
import com.promenar.infinity.data.exec.PackagedPython
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.media.WorkspaceMediaStore
import com.promenar.infinity.platform.asKeyValueStore
import java.io.File
import okhttp3.OkHttpClient

/** 保留显式传入 Android 打包 Python 的既有装配入口。 */
@Suppress("FunctionName")
fun ComfyModule(
    preferences: SharedPreferences,
    secrets: SecretStore,
    client: OkHttpClient,
    resolver: WorkspaceMediaResolver,
    store: WorkspaceMediaStore,
    appFilesDir: File = File(System.getProperty("java.io.tmpdir"), "infinity_comfy_files"),
    appCacheDir: File = File(System.getProperty("java.io.tmpdir"), "infinity_comfy_cache"),
    packagedPython: PackagedPython?,
    linuxBridge: ComfyLinuxSubmitterBridge? = null,
    stageWorkspaceDirectory: (suspend (String, String, File) -> Boolean)? = null,
): ComfyModule = ComfyModule(preferences.asKeyValueStore("infinity_settings"), secrets, client, resolver, store,
    appFilesDir, appCacheDir, { packagedPython?.let { SubmitterPythonLaunch.packaged(it) } }, linuxBridge, stageWorkspaceDirectory)
