package com.promenar.infinity.data.sync.realtime.store

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.Mutation
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 复制表的本机静态加密。密钥只在单次操作中读取，调用方负责擦除其持有的明文。 */
class SecretPayloadAead(private val secretStore: SecretStore) {
    private val random = SecureRandom()

    fun encrypt(mutation: Mutation, plaintext: ByteArray): ByteArray {
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        return withCipher(Cipher.ENCRYPT_MODE, iv, mutation) { cipher ->
            byteArrayOf(VERSION) + iv + cipher.doFinal(plaintext)
        }
    }

    fun decrypt(mutation: Mutation, encoded: ByteArray): ByteArray {
        if (encoded.size < 1 + IV_BYTES + TAG_BYTES || encoded[0] != VERSION) {
            throw GeneralSecurityException("凭据载荷包装格式无效")
        }
        return withCipher(Cipher.DECRYPT_MODE, encoded.copyOfRange(1, 1 + IV_BYTES), mutation) { cipher ->
            cipher.doFinal(encoded, 1 + IV_BYTES, encoded.size - 1 - IV_BYTES)
        }
    }

    private inline fun <T> withCipher(mode: Int, iv: ByteArray, mutation: Mutation, block: (Cipher) -> T): T {
        val keyBytes = synchronized(secretStore) {
            secretStore.get(KEY_ID) ?: if (mode == Cipher.ENCRYPT_MODE) {
                ByteArray(KEY_BYTES).also { generated ->
                    random.nextBytes(generated)
                    try {
                        secretStore.put(KEY_ID, generated)
                    } catch (failure: Throwable) {
                        generated.fill(0)
                        throw failure
                    }
                }
            } else {
                throw GeneralSecurityException("本机凭据包装密钥不存在")
            }
        }
        try {
            if (keyBytes.size != KEY_BYTES) throw GeneralSecurityException("本机凭据包装密钥长度无效")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BYTES * 8, iv))
            cipher.updateAAD(associatedData(mutation))
            return block(cipher)
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun associatedData(mutation: Mutation): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(mutation.lane.code)
            output.writeInt(mutation.domain.code)
            output.writeSyncText(mutation.entityId)
            output.writeSyncText(mutation.recordKey)
            output.writeLong(mutation.version.lamport)
            output.writeSyncText(mutation.version.writerId.value)
            output.writeLong(mutation.version.writerSeq)
        }
        return bytes.toByteArray()
    }

    private companion object {
        val KEY_ID = SecretId("realtime_sync_aead_wrap_key_v1")
        const val VERSION: Byte = 1
        const val KEY_BYTES = 32
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
    }
}
