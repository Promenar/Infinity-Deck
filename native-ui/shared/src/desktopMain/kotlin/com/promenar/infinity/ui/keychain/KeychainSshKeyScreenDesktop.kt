package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.ssh.SshInputException
import com.promenar.infinity.ui.ssh.SshPrivateKeyInput
import com.promenar.infinity.ui.ssh.resolveDesktopFileOrUri
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.util.EnumSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberSshKeyPlatformIo(): SshKeyPlatformIo {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    return remember(uiActions, scope) {
        object : SshKeyPlatformIo {
            override fun sharePublicKey(name: String, publicKey: String): Boolean =
                uiActions.shareText(publicKey, name)

            override fun launchPickPrivateKeyFile(onPicked: (fileName: String?, read: () -> ByteArray) -> Unit) {
                scope.launch {
                    val picked = withContext(Dispatchers.IO) {
                        runCatching { uiActions.pickFiles(listOf("*/*"), allowMultiple = false).firstOrNull() }.getOrNull()
                    } ?: return@launch
                    val file = resolveDesktopFileOrUri(picked.path)
                    if (file == null) {
                        onPicked(picked.name.takeIf(String::isNotBlank)) {
                            throw SshInputException("SSH_KEY_READ_FAILED")
                        }
                        return@launch
                    }
                    val resolvedName = picked.name.ifBlank { file.name }
                    onPicked(resolvedName) {
                        try {
                            FileInputStream(file).use(SshPrivateKeyInput::read)
                        } catch (failure: SshInputException) {
                            throw failure
                        } catch (_: Exception) {
                            throw SshInputException("SSH_KEY_READ_FAILED")
                        }
                    }
                }
            }

            override fun readClipboardText(): String? = uiActions.readClipboardText()

            override fun clearClipboard() {
                if (!GraphicsEnvironment.isHeadless()) {
                    runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(""), null)
                    }
                }
            }

            override fun launchExportPrivateKeyFile(
                suggestedName: String,
                onTargetReady: (
                    displayName: String,
                    write: suspend (ByteArray) -> Unit,
                    discard: () -> Unit,
                ) -> Unit,
            ) {
                scope.launch {
                    val targetPath = withContext(Dispatchers.IO) {
                        runCatching { uiActions.saveFile(suggestedName, "application/octet-stream") }.getOrNull()
                    } ?: return@launch
                    val file = resolveDesktopFileOrUri(targetPath)
                    if (file == null) {
                        onTargetReady(
                            suggestedName,
                            { throw SshInputException("SSH_KEY_READ_FAILED") },
                            {},
                        )
                        return@launch
                    }
                    val existedBefore = withContext(Dispatchers.IO) { file.exists() }
                    val displayName = file.name.ifBlank { suggestedName }
                    onTargetReady(
                        displayName,
                        { bytes ->
                            withContext(Dispatchers.IO) {
                                try {
                                    file.parentFile?.mkdirs()
                                    FileOutputStream(file, false).use { it.write(bytes) }
                                    runCatching {
                                        Files.setPosixFilePermissions(
                                            file.toPath(),
                                            EnumSet.of(
                                                PosixFilePermission.OWNER_READ,
                                                PosixFilePermission.OWNER_WRITE,
                                            ),
                                        )
                                    }
                                } catch (failure: SshInputException) {
                                    throw failure
                                } catch (_: Exception) {
                                    throw SshInputException("SSH_KEY_READ_FAILED")
                                }
                            }
                        },
                        {
                            if (!existedBefore) {
                                runCatching { file.delete() }
                            }
                        },
                    )
                }
            }
        }
    }
}
