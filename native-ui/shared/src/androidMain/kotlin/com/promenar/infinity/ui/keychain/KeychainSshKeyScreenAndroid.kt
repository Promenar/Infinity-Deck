package com.promenar.infinity.ui.keychain

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.ui.ssh.SshInputException
import com.promenar.infinity.ui.ssh.SshPrivateKeyInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberSshKeyPlatformIo(): SshKeyPlatformIo {
    val context = LocalContext.current
    var pendingPick by remember { mutableStateOf<((String?, () -> ByteArray) -> Unit)?>(null) }
    var pendingExport by remember {
        mutableStateOf<((String, suspend (ByteArray) -> Unit, () -> Unit) -> Unit)?>(null)
    }
    var pendingSuggestedName by remember { mutableStateOf("") }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val callback = pendingPick
        pendingPick = null
        if (uri != null && callback != null) {
            callback(displayName(context, uri)) {
                context.contentResolver.openInputStream(uri)?.use(SshPrivateKeyInput::read)
                    ?: throw SshInputException("SSH_KEY_READ_FAILED")
            }
        }
    }

    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val callback = pendingExport
        val fallbackName = pendingSuggestedName
        pendingExport = null
        if (uri != null && callback != null) {
            val fileName = displayName(context, uri) ?: fallbackName
            callback(
                fileName,
                { bytes ->
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                            ?: throw SshInputException("SSH_KEY_READ_FAILED")
                    }
                },
                {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                },
            )
        }
    }

    return remember(context, pickFile, createFile) {
        object : SshKeyPlatformIo {
            override fun sharePublicKey(name: String, publicKey: String): Boolean = runCatching {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, name)
                    putExtra(Intent.EXTRA_TEXT, publicKey)
                }
                context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess

            override fun launchPickPrivateKeyFile(onPicked: (fileName: String?, read: () -> ByteArray) -> Unit) {
                pendingPick = onPicked
                pickFile.launch(arrayOf("*/*"))
            }

            override fun readClipboardText(): String? {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                return clipboard?.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
            }

            override fun clearClipboard() {
                context.getSystemService(ClipboardManager::class.java)?.clearPrimaryClip()
            }

            override fun launchExportPrivateKeyFile(
                suggestedName: String,
                onTargetReady: (
                    displayName: String,
                    write: suspend (ByteArray) -> Unit,
                    discard: () -> Unit,
                ) -> Unit,
            ) {
                pendingSuggestedName = suggestedName
                pendingExport = onTargetReady
                createFile.launch(suggestedName)
            }
        }
    }
}

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()
