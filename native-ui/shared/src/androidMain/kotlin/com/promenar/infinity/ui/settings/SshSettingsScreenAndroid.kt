package com.promenar.infinity.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.ui.ssh.SshTailnetAvailability
import com.promenar.infinity.ui.ssh.SshTailnetCandidate
import com.promenar.infinity.ui.ssh.SshTailnetPickerSheet
import com.promenar.infinity.ui.ssh.sshTailnetAvailability
import com.promenar.infinity.ui.ssh.sshTailnetCandidates

@Composable
internal actual fun rememberSshSettingsEnvironment(): SshSettingsEnvironment? {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    return remember(app) {
        val prefs = app.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
            .asKeyValueStore("infinity_settings")
        SshSettingsEnvironment(
            hostStore = app.sshHostStore,
            runtime = app.sshRuntime,
            keychainRepository = app.keychainRepository,
            settingsPrefs = prefs,
        )
    }
}

@Composable
internal actual fun rememberSshPublicKeyCopy(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { publicKey ->
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.ssh_public_key_label), publicKey))
        }
    }
}

@Composable
internal actual fun rememberSshTailnetEditorBridge(
    existing: SshHost?,
    hosts: List<SshHost>,
    initialPeer: TailnetPeer?,
): SshTailnetEditorBridge {
    val app = LocalContext.current.applicationContext as InfinityApplication
    val tailnetManager = app.tailnetManager
    val tailnet by tailnetManager.state.collectAsState()
    // 只有新建主机时才提供从 tailnet 选择；编辑已有主机改地址仍手动输入。
    val availability = if (existing == null) sshTailnetAvailability(tailnetManager.available, tailnet.phase)
    else SshTailnetAvailability.HIDDEN
    val initialCandidate = remember(initialPeer, hosts) {
        initialPeer?.let { sshTailnetCandidates(listOf(it), hosts).firstOrNull() }
    }
    return remember(availability, initialCandidate, tailnet, hosts) {
        object : SshTailnetEditorBridge {
            override val initialCandidate: SshTailnetCandidate? = initialCandidate
            override val availability: SshTailnetAvailability = availability

            @Composable
            override fun PickerSheet(
                show: Boolean,
                onPick: (SshTailnetCandidate) -> Unit,
                onDismiss: () -> Unit,
            ) {
                if (show) {
                    SshTailnetPickerSheet(
                        candidates = sshTailnetCandidates(tailnet.peers, hosts),
                        tailnetName = tailnet.summary?.tailnetName,
                        onPick = onPick,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}
