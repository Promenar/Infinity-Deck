package com.promenar.infinity.data.backup

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.MessageDigest

internal class DesktopTransactionalBackupSecretStore(
    secrets: SecretStore,
    preferences: DesktopKeyValueStoreFactory,
    stagingDirectory: File,
) : TransactionalBackupSecretStore by DurableBackupSecretStore(
    liveStore = secrets,
    stagingStore = DesktopEncryptedBackupStaging(secrets, stagingDirectory),
    metadataPreferences = preferences.open("infinity_backup_secret_transactions_v1"),
)

/** 每一份 before/after 密文绑定其事务、方向与密钥标识，补偿成功后由共享事务清除。 */
private class DesktopEncryptedBackupStaging(
    private val secrets: SecretStore,
    directory: File,
) : SecretStore {
    private val root = FileRestoreJournal.requireTrustedDirectory(Files.createDirectories(directory.toPath()))

    override fun put(id: SecretId, value: ByteArray) {
        val encrypted = cryptor(id).encrypt(value)
        try {
            file(id).write { it.write(encrypted) }
        } finally {
            encrypted.fill(0)
        }
    }

    override fun get(id: SecretId): ByteArray? {
        val path = path(id)
        if (!Files.exists(path, NOFOLLOW_LINKS)) return null
        val ciphertext = FileRestoreJournal.readBoundedNoFollow(
            path, BackupPackageLimits.MAX_ENTRY_BYTES + 32, "桌面密钥暂存",
        )
        return try { cryptor(id).decrypt(ciphertext) } finally { ciphertext.fill(0) }
    }

    override fun contains(id: SecretId): Boolean = file(id).exists()
    override fun remove(id: SecretId) = file(id).delete()

    private fun file(id: SecretId) = DesktopBackupAtomicFile(path(id))

    private fun path(id: SecretId) = root.resolve(
        MessageDigest.getInstance("SHA-256").digest(id.value.encodeToByteArray()).joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        },
    )

    private fun cryptor(id: SecretId) =
        DesktopBackupCryptor(secrets, SecretId("infinity.backup.desktop.secret-staging.v1"), id.value.encodeToByteArray())
}
