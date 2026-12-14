package com.promenar.infinity.data.generation

import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.ui.chat.manager.TurnRuntimeSnapshot
import com.promenar.infinity.ui.chat.manager.cleanRuntimeLabel
import com.promenar.infinity.ui.chat.manager.cleanRuntimeWorkspaceName

internal data class RuntimeHostIdentity(val deviceId: String, val deviceLabel: String, val platform: String) {
    fun snapshot(runMode: SessionRunMode?, workspace: SessionWorkspace?): TurnRuntimeSnapshot = TurnRuntimeSnapshot(
        deviceId = deviceId.takeIf(String::isNotBlank),
        deviceLabel = readableDeviceLabel(deviceLabel, platform),
        platform = platform,
        runMode = when {
            platform == "macos" -> "desktop_seatbelt"
            runMode == SessionRunMode.LINUX -> "linux"
            else -> "builtin"
        },
        workspaceState = when (workspace) {
            is SessionWorkspace.Directory -> "directory:${cleanRuntimeWorkspaceName(workspace.workspace.displayName)}"
            is SessionWorkspace.Unavailable -> "unavailable:${cleanRuntimeWorkspaceName(workspace.workspace?.displayName)}"
            SessionWorkspace.Private, null -> "private"
        },
    )
}

/** 按需复用实时同步的本机身份存储。调用方在 IO 调度器读取，身份初始化仅触及本机凭据。 */
internal fun localRuntimeHostIdentity(
    secretStore: () -> SecretStore,
    platform: String,
    deviceLabel: () -> String,
): () -> RuntimeHostIdentity {
    val identityManager by lazy { RealtimeIdentityManager(secretStore()) }
    val label by lazy { readableDeviceLabel(deviceLabel(), platform) }
    return { RuntimeHostIdentity(identityManager.loadOrCreateLocalDeviceId().value, label, platform) }
}

private fun readableDeviceLabel(label: String, platform: String): String =
    cleanRuntimeLabel(label).ifEmpty { if (platform == "macos") "macOS" else "Android" }
