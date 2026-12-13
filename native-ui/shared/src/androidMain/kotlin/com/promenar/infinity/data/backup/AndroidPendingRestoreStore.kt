package com.promenar.infinity.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class AndroidPendingRestoreStore(
    atomicFile: AtomicFile,
    cryptor: PendingRestoreCryptor,
) : PendingRestoreFileStore(
    atomicFile.baseFile,
    AndroidPendingRestoreAtomicFile(atomicFile),
    cryptor,
    StreamingPendingRestoreStore(atomicFile, cryptor),
) {
    constructor(context: Context) : this(
        AtomicFile(requireNotNull(ContextCompat.getNoBackupFilesDir(context.applicationContext)).resolve(FILE_NAME)),
        AndroidKeystorePendingRestoreCryptor(),
    )

    companion object {
        const val FILE_NAME = PendingRestoreFileStore.FILE_NAME
    }
}

internal class AndroidKeystorePendingRestoreCryptor(
    private val alias: String = KEY_ALIAS,
) : PendingRestoreCryptor {
    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ciphertext = cipher.doFinal(plain)
        return ByteBuffer.allocate(12 + ciphertext.size).put(cipher.iv).put(ciphertext).array().also {
            ciphertext.fill(0)
        }
    }

    override fun decrypt(encrypted: ByteArray): ByteArray {
        if (encrypted.size <= 12) throw BackupValidationException("待恢复密文无效")
        val iv = encrypted.copyOfRange(0, 12)
        val ciphertext = encrypted.copyOfRange(12, encrypted.size)
        return try {
            Cipher.getInstance(TRANSFORMATION).run {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
                doFinal(ciphertext)
            }
        } finally {
            iv.fill(0)
            ciphertext.fill(0)
        }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE).run {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generateKey()
        }
    }

    companion object {
        const val KEY_ALIAS = "infinity.pending.restore.v1"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
