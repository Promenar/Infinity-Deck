package com.promenar.infinity.data.backup

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal class DesktopStreamingPendingRestoreFile private constructor(base: File, cryptor: PendingRestoreCryptor) :
    PendingRestoreFileStore(base, DesktopBackupAtomicFile(base.toPath()), cryptor,
        StreamingPendingRestoreStore(base, cryptor, ::DesktopBackupAtomicFile)) {
    constructor(base: File, secrets: SecretStore) :
        this(base, DesktopBackupCryptor(secrets, SecretId("infinity.backup.desktop.pending.v1")))
}

internal class DesktopBackupAtomicFile(private val path: Path) : PendingRestoreAtomicFile {
    override fun exists(): Boolean = Files.exists(path, NOFOLLOW_LINKS)
    override fun openRead(): InputStream = Files.newInputStream(path, NOFOLLOW_LINKS)
    override fun write(block: (OutputStream) -> Unit) = AtomicFileOps.writeAtomically(path.toFile(), block)
    override fun delete() { Files.deleteIfExists(path) }
}

/** 逐块 AES-GCM。暂存账本与待恢复包使用不同的钥匙串密钥。 */
internal class DesktopBackupCryptor(
    secrets: SecretStore,
    id: SecretId,
    private val associatedData: ByteArray? = null,
) : PendingRestoreCryptor {
    private val key = DesktopBackupKey(secrets, id)

    override fun encrypt(plain: ByteArray): ByteArray = key.use(create = true) { bytes ->
        val iv = ByteArray(IV_SIZE).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, bytes, iv)
        val result = ByteArray(IV_SIZE + cipher.getOutputSize(plain.size))
        iv.copyInto(result)
        try {
            cipher.doFinal(plain, 0, plain.size, result, IV_SIZE)
            result
        } catch (failure: Throwable) {
            result.fill(0)
            throw failure
        }
    }

    override fun decrypt(encrypted: ByteArray): ByteArray {
        if (encrypted.size < IV_SIZE + TAG_SIZE / Byte.SIZE_BITS) {
            throw BackupValidationException("桌面恢复密文长度无效")
        }
        return key.use(create = false) { bytes ->
            val cipher = cipher(Cipher.DECRYPT_MODE, bytes, encrypted.copyOfRange(0, IV_SIZE))
            cipher.doFinal(encrypted, IV_SIZE, encrypted.size - IV_SIZE)
        }
    }

    private fun cipher(mode: Int, bytes: ByteArray, iv: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(bytes, "AES"), GCMParameterSpec(TAG_SIZE, iv))
            associatedData?.let(::updateAAD)
        }

    private companion object {
        const val IV_SIZE = 12
        const val TAG_SIZE = 128
        val random = SecureRandom()
    }
}
