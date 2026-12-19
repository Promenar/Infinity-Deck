package com.promenar.infinity.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.GeneralSecurityException
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class BackupCryptoStreamTest {
    private val password = "分块备份测试".toCharArray()

    @Test
    fun `分块信封跨块往返并支持按明文上限解密`() {
        val plain = ByteArray(BackupCrypto.CHUNK_BYTES + 19) { (it * 31).toByte() }
        val wire = ByteArrayOutputStream().also { output ->
            BackupCrypto().encryptStream(ByteArrayInputStream(plain), output, password)
        }.toByteArray()
        assertTrue(BackupCrypto().isStreamEncrypted(wire))
        assertFalse(BackupCrypto().isEncrypted(wire))

        val restored = ByteArrayOutputStream()
        val kdf = BackupCrypto().decryptStream(ByteArrayInputStream(wire), restored, password)
        assertArrayEquals(plain, restored.toByteArray())
        assertEquals(BackupCrypto.PBKDF2_ITERATIONS, kdf.iterations)
        assertEquals(BackupCrypto.KEY_SIZE_BITS, kdf.keySizeBits)
        assertEquals("分块备份测试", String(password))

        assertThrows<GeneralSecurityException> {
            BackupCrypto().decryptStreamBounded(ByteArrayInputStream(wire), ByteArrayOutputStream(), password, 1024)
        }
    }

    @Test
    fun `按明文上限加密时超限失败`() {
        val error = assertThrows<BackupValidationException> {
            BackupCrypto().encryptStreamBounded(ByteArrayOutputStream(), password, 8) { sink, _ ->
                sink.write(ByteArray(9))
            }
        }
        assertEquals(BackupFailureReason.CAPACITY_EXCEEDED, error.reason)
        assertThrows<IllegalArgumentException> {
            BackupCrypto().encryptStreamBounded(ByteArrayOutputStream(), password, 0) { _, _ -> }
        }
    }

    @Test
    fun `旧版整包信封往返且口令错误被拒绝`() {
        val crypto = BackupCrypto()
        val envelope = crypto.encrypt("旧版备份".toByteArray(), password)
        assertTrue(crypto.isEncrypted(envelope))
        assertFalse(crypto.isStreamEncrypted(envelope))
        assertArrayEquals("旧版备份".toByteArray(), crypto.decrypt(envelope, password))
        assertThrows<GeneralSecurityException> { crypto.decrypt(envelope, "错误".toCharArray()) }
    }

    @Test
    fun `UTF-8 字节计数与编码器一致`() {
        for (text in listOf("", "ascii", "中文与😀", "孤立\uD800代理")) {
            assertEquals(text.toByteArray(Charsets.UTF_8).size.toLong(), utf8Size(text), text)
        }
    }

    @Test
    fun `可擦除缓冲在擦除后清空`() {
        val output = WipeableByteArrayOutputStream()
        output.write(byteArrayOf(1, 2, 3))
        output.wipe()
        assertEquals(0, output.size())
    }
}
