package com.promenar.infinity.data.backup

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal class DesktopRestoreJournalAuthenticator(secrets: SecretStore) : RestoreJournalAuthenticator {
    private val key = DesktopBackupKey(secrets, SecretId("infinity.backup.desktop.journal.v1"))

    override fun sign(payload: ByteArray): ByteArray = digest(payload, create = true)

    override fun verify(payload: ByteArray, signature: ByteArray): Boolean {
        if (signature.size != 32) return false
        val expected = digest(payload, create = false)
        return try { MessageDigest.isEqual(signature, expected) } finally { expected.fill(0) }
    }

    private fun digest(payload: ByteArray, create: Boolean): ByteArray =
        key.use(create) { bytes ->
            Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(bytes, algorithm)) }.doFinal(payload)
        }
}

/** 钥匙串仅保存随机密钥，磁盘文件保存经过认证的密文。 */
internal class DesktopBackupKey(private val secrets: SecretStore, private val id: SecretId) {
    fun <T> use(create: Boolean, block: (ByteArray) -> T): T {
        val bytes = synchronized(lock) {
            secrets.get(id) ?: run {
                if (!create || secrets.contains(id) || id in secrets.ids()) {
                    throw BackupValidationException("桌面恢复密钥不可用")
                }
                ByteArray(32).also { generated ->
                    try {
                        random.nextBytes(generated)
                        secrets.put(id, generated)
                    } catch (failure: Throwable) {
                        generated.fill(0)
                        throw failure
                    }
                }
            }
        }
        return try {
            if (bytes.size != 32) throw BackupValidationException("桌面恢复密钥长度无效")
            block(bytes)
        } finally {
            bytes.fill(0)
        }
    }

    private companion object {
        val lock = Any()
        val random = SecureRandom()
    }
}
