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
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.PosixFilePermissions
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
                    val file = resolveDesktopFileOrUri(picked.pathOrUri)
                    if (file == null) {
                        onPicked(picked.displayName.takeIf(String::isNotBlank)) {
                            throw SshInputException("SSH_KEY_READ_FAILED")
                        }
                        return@launch
                    }
                    val resolvedName = picked.displayName.ifBlank { file.name }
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
                                    writePrivateKeyWithRestrictedPermissions(file, bytes)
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

/**
 * 落盘 OpenSSH 私钥时确保全程仅当前用户可读写（0600）：
 * - POSIX 文件系统下：已存在目标先收紧至 0600，新建目标在 open(O_CREAT, 0600) 原子建档后再写入字节，消除权限竞态窗口；
 * - 非 POSIX 文件系统下：写入前先收紧为仅所有者可读写。
 */
private fun writePrivateKeyWithRestrictedPermissions(file: File, bytes: ByteArray) {
    val path = file.toPath()
    val parent = path.toAbsolutePath().parent
    if (parent != null) Files.createDirectories(parent)
    val ownerReadWrite = EnumSet.of(
        PosixFilePermission.OWNER_READ,
        PosixFilePermission.OWNER_WRITE,
    )
    val supportsPosix = parent != null && runCatching {
        Files.getFileStore(parent).supportsFileAttributeView(PosixFileAttributeView::class.java)
    }.getOrDefault(false)

    val openOptions = EnumSet.of(
        StandardOpenOption.CREATE,
        StandardOpenOption.WRITE,
        StandardOpenOption.TRUNCATE_EXISTING,
    )
    val channel = if (supportsPosix) {
        if (Files.exists(path)) {
            Files.setPosixFilePermissions(path, ownerReadWrite)
        }
        Files.newByteChannel(
            path,
            openOptions,
            PosixFilePermissions.asFileAttribute(ownerReadWrite),
        )
    } else {
        if (!Files.exists(path)) Files.createFile(path)
        file.setReadable(false, false)
        file.setWritable(false, false)
        file.setExecutable(false, false)
        file.setReadable(true, true)
        file.setWritable(true, true)
        Files.newByteChannel(path, openOptions)
    }
    channel.use { out ->
        val buffer = ByteBuffer.wrap(bytes)
        while (buffer.hasRemaining()) {
            out.write(buffer)
        }
    }
}
