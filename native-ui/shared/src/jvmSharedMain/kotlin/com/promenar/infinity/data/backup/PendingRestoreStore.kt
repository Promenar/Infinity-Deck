package com.promenar.infinity.data.backup

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

internal open class PendingRestoreFileStore(
    private val baseFile: java.io.File,
    private val atomicFile: PendingRestoreAtomicFile,
    private val cryptor: PendingRestoreCryptor,
    private val streaming: StreamingPendingRestoreStore,
) : PendingRestoreStore {
    @Synchronized
    override fun stageFile(expectedTxId: String, path: java.nio.file.Path, password: CharArray?): PendingRestoreMetadata {
        if (!streaming.exists()) {
            val previous = read() ?: throw BackupValidationException("待恢复事务未开始")
            previous.use { if (it.metadata.txId != expectedTxId || it.metadata.phase != PendingRestorePhase.STAGING || it.packageBytes.isNotEmpty()) throw BackupValidationException("待恢复事务已失效") }
            streaming.begin(expectedTxId)
            atomicFile.delete()
        }
        return streaming.stage(expectedTxId, path, password)
    }

    @Synchronized
    override fun begin(expectedTxId: String) {
        if (streaming.exists()) { streaming.begin(expectedTxId); return }
        requireTxId(expectedTxId)
        val existing = read()
        existing?.use {
            if (it.metadata.txId == expectedTxId && it.metadata.phase == PendingRestorePhase.STAGING &&
                it.packageBytes.isEmpty()
            ) return
            throw BackupValidationException("已存在其他待恢复事务")
        }
        writeRecord(
            PendingRestoreMetadata(expectedTxId, ByteArray(SHA256_BYTES), PendingRestorePhase.STAGING),
            ByteArray(0),
            null,
        )
    }

    @Synchronized
    override fun stage(expectedTxId: String, packageBytes: ByteArray, password: CharArray?): PendingRestoreMetadata {
        requireBounded(packageBytes)
        val existing = read() ?: throw BackupValidationException("待恢复事务未开始或已取消")
        existing.use {
            if (it.metadata.txId != expectedTxId || it.metadata.phase != PendingRestorePhase.STAGING ||
                it.packageBytes.isNotEmpty()
            ) {
                throw BackupValidationException("待恢复事务已失效")
            }
        }
        val metadata = PendingRestoreMetadata(
            txId = expectedTxId.also(::requireTxId),
            packageSha256 = sha256(packageBytes),
            phase = PendingRestorePhase.STAGING,
        )
        return writeRecord(metadata, packageBytes, password)
    }

    @Synchronized
    override fun authorize(expectedTxId: String): PendingRestoreMetadata {
        if (streaming.exists()) return streaming.authorize(expectedTxId)
        requireTxId(expectedTxId)
        val existing = read() ?: throw BackupValidationException("待恢复事务不存在")
        existing.use { payload ->
            if (payload.metadata.txId != expectedTxId || payload.metadata.phase != PendingRestorePhase.STAGING ||
                payload.packageBytes.isEmpty()
            ) {
                throw BackupValidationException("待恢复事务不可授权")
            }
            val actualDigest = sha256(payload.packageBytes)
            try {
                if (!MessageDigest.isEqual(payload.metadata.packageSha256, actualDigest)) {
                    throw BackupValidationException("待恢复包摘要不一致")
                }
            } finally {
                actualDigest.fill(0)
            }
            val authorized = PendingRestoreMetadata(
                expectedTxId,
                payload.metadata.packageSha256.copyOf(),
                PendingRestorePhase.STAGED,
            )
            return try {
                writeRecord(authorized, payload.packageBytes, payload.password)
            } finally {
                authorized.packageSha256.fill(0)
            }
        }
    }

    private fun writeRecord(
        metadata: PendingRestoreMetadata,
        packageBytes: ByteArray,
        password: CharArray?,
    ): PendingRestoreMetadata {
        val plain = encode(metadata, packageBytes, password)
        var encrypted = ByteArray(0)
        try {
            encrypted = cryptor.encrypt(plain)
            if (encrypted.size > MAX_FILE_BYTES) throw BackupValidationException("待恢复记录超过安全限制")
            atomicFile.write { it.write(encrypted) }
            return metadata.copy(packageSha256 = metadata.packageSha256.copyOf())
        } catch (error: BackupValidationException) {
            throw error
        } catch (error: Exception) {
            throw BackupValidationException("无法安全保存待恢复记录", error)
        } finally {
            plain.fill(0)
            encrypted.fill(0)
            metadata.packageSha256.fill(0)
        }
    }

    @Synchronized
    override fun read(): PendingRestorePayload? {
        if (streaming.exists()) return streaming.read()
        streaming.cleanupOrphans()
        return readLegacyRecord()
    }

    @Synchronized
    override fun readForStartup(): PendingRestorePayload? =
        if (streaming.exists()) streaming.read(authorizedOnly = true) else read()

    private fun readLegacyRecord(): PendingRestorePayload? {
        if (!baseFile.exists()) return null
        val encrypted = try {
            atomicFile.openRead().use { input ->
                val declared = baseFile.length()
                if (declared <= 0 || declared > MAX_FILE_BYTES) throw BackupValidationException("待恢复记录大小无效")
                val output = WipeableByteArrayOutputStream(declared.toInt())
                val buffer = ByteArray(16 * 1024)
                val bytes = try {
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        total += count
                        if (total > MAX_FILE_BYTES) {
                            throw BackupValidationException("待恢复记录超过安全限制")
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                } finally {
                    buffer.fill(0)
                    output.wipe()
                }
                if (bytes.size.toLong() != declared) {
                    bytes.fill(0)
                    throw BackupValidationException("待恢复记录读取不完整")
                }
                bytes
            }
        } catch (error: BackupValidationException) {
            throw error
        } catch (error: Exception) {
            throw BackupValidationException("无法读取待恢复记录", error)
        }
        var plain = ByteArray(0)
        try {
            plain = cryptor.decrypt(encrypted)
            return decode(plain)
        } catch (error: BackupValidationException) {
            throw error
        } catch (error: Exception) {
            throw BackupValidationException("待恢复记录认证失败", error)
        } finally {
            encrypted.fill(0)
            plain.fill(0)
        }
    }

    private fun clearStreaming(expectedTxId: String): Boolean {
        if (!streaming.exists()) return false
        streaming.clear(expectedTxId) {
            // 迁移可能在新票据写入后中断。先清除同一事务的旧空票据，再清除新票据。
            val duplicateTicket = readLegacyRecord()?.use { payload ->
                payload.metadata.txId == expectedTxId &&
                    payload.metadata.phase == PendingRestorePhase.STAGING && payload.packageBytes.isEmpty()
            } == true
            if (duplicateTicket) {
                atomicFile.delete()
                if (baseFile.exists()) throw BackupValidationException("无法清除旧待恢复票据")
            }
        }
        return true
    }

    @Synchronized
    override fun clear(expectedTxId: String) {
        if (clearStreaming(expectedTxId)) return
        requireTxId(expectedTxId)
        val existing = read() ?: return
        existing.use {
            if (it.metadata.txId != expectedTxId) throw BackupValidationException("待恢复事务身份不一致")
        }
        atomicFile.delete()
    }

    @Synchronized
    override fun cancel(expectedTxId: String) {
        if (clearStreaming(expectedTxId)) return
        requireTxId(expectedTxId)
        val existing = read() ?: return
        existing.use { payload ->
            if (payload.metadata.txId != expectedTxId) {
                throw BackupValidationException("待恢复事务身份不一致")
            }
            val cancelled = PendingRestoreMetadata(
                txId = expectedTxId,
                packageSha256 = ByteArray(SHA256_BYTES),
                phase = PendingRestorePhase.CANCELLED,
            )
            try {
                writeRecord(cancelled, ByteArray(0), null)
            } finally {
                cancelled.packageSha256.fill(0)
            }
        }
        atomicFile.delete()
    }

    private fun encode(metadata: PendingRestoreMetadata, packageBytes: ByteArray, password: CharArray?): ByteArray {
        val tx = metadata.txId.toByteArray(Charsets.US_ASCII)
        val passwordBytes = encodePassword(password)
        return try {
            ByteBuffer.allocate(HEADER_BYTES + tx.size + packageBytes.size + passwordBytes.size)
                .putInt(MAGIC)
                .putInt(VERSION)
                .putInt(metadata.phase.wireCode)
                .putInt(tx.size)
                .putInt(packageBytes.size)
                .putInt(passwordBytes.size)
                .put(metadata.packageSha256)
                .put(tx)
                .put(packageBytes)
                .put(passwordBytes)
                .array()
        } finally {
            tx.fill(0)
            passwordBytes.fill(0)
        }
    }

    private fun decode(plain: ByteArray): PendingRestorePayload {
        try {
            val buffer = ByteBuffer.wrap(plain)
            if (buffer.remaining() < HEADER_BYTES || buffer.int != MAGIC || buffer.int != VERSION) {
                throw BackupValidationException("待恢复记录格式无效")
            }
            val phaseCode = buffer.int
            val phase = PendingRestorePhase.entries.singleOrNull { it.wireCode == phaseCode }
                ?: throw BackupValidationException("待恢复记录阶段无效")
            val txLength = buffer.int
            val packageLength = buffer.int
            val passwordLength = buffer.int
            val digest = ByteArray(SHA256_BYTES).also(buffer::get)
            val validPackageLength = if (phase == PendingRestorePhase.STAGED) {
                packageLength in 1..BackupPackageLimits.MAX_IN_MEMORY_BYTES.toInt()
            } else {
                packageLength in 0..BackupPackageLimits.MAX_IN_MEMORY_BYTES.toInt()
            }
            if (txLength !in 1..64 || !validPackageLength ||
                passwordLength !in 0..MAX_PASSWORD_BYTES ||
                buffer.remaining() != txLength + packageLength + passwordLength
            ) {
                digest.fill(0)
                throw BackupValidationException("待恢复记录长度无效")
            }
            val txBytes = ByteArray(txLength).also(buffer::get)
            val packageBytes = ByteArray(packageLength).also(buffer::get)
            val passwordBytes = ByteArray(passwordLength).also(buffer::get)
            var decodedPassword: CharArray? = null
            var ownershipTransferred = false
            try {
                val txId = txBytes.toString(Charsets.US_ASCII).also(::requireTxId)
                val actualDigest = sha256(packageBytes)
                if (phase == PendingRestorePhase.STAGED && !MessageDigest.isEqual(digest, actualDigest)) {
                    actualDigest.fill(0)
                    packageBytes.fill(0)
                    throw BackupValidationException("待恢复包摘要不一致")
                }
                actualDigest.fill(0)
                decodedPassword = decodePassword(passwordBytes)
                return PendingRestorePayload(
                    PendingRestoreMetadata(txId, digest, phase),
                    packageBytes,
                    decodedPassword,
                ).also { ownershipTransferred = true }
            } finally {
                txBytes.fill(0)
                passwordBytes.fill(0)
                if (!ownershipTransferred) {
                    digest.fill(0)
                    packageBytes.fill(0)
                    decodedPassword?.fill('\u0000')
                }
            }
        } catch (error: BackupValidationException) {
            throw error
        } catch (error: Exception) {
            throw BackupValidationException("待恢复记录损坏", error)
        }
    }

    private fun encodePassword(password: CharArray?): ByteArray {
        if (password == null) return ByteArray(0)
        val encoder = Charsets.UTF_8.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val byteBuffer = encoder.encode(CharBuffer.wrap(password))
        if (byteBuffer.remaining() > MAX_PASSWORD_BYTES) throw BackupValidationException("恢复密码过长")
        return try {
            ByteArray(byteBuffer.remaining()).also(byteBuffer::get)
        } finally {
            if (byteBuffer.hasArray()) byteBuffer.array().fill(0)
        }
    }

    private fun decodePassword(bytes: ByteArray): CharArray? {
        if (bytes.isEmpty()) return null
        val chars = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
        return try {
            CharArray(chars.remaining()).also(chars::get)
        } finally {
            if (chars.hasArray()) chars.array().fill('\u0000')
        }
    }

    private fun requireBounded(bytes: ByteArray) {
        if (bytes.isEmpty() || bytes.size.toLong() > BackupPackageLimits.MAX_IN_MEMORY_BYTES) {
            throw BackupValidationException("恢复包大小无效")
        }
    }

    private fun requireTxId(value: String) {
        if (!TX_ID.matches(value)) throw BackupValidationException("待恢复事务 ID 无效")
    }

    private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    companion object {
        const val FILE_NAME = ".pending-restore-v1.bin"
        private const val MAGIC = 0x4e585250
        private const val VERSION = 1
        private const val SHA256_BYTES = 32
        private const val HEADER_BYTES = 6 * Int.SIZE_BYTES + SHA256_BYTES
        private const val MAX_PASSWORD_BYTES = 4096
        private const val MAX_FILE_BYTES = BackupPackageLimits.MAX_IN_MEMORY_BYTES.toInt() + MAX_PASSWORD_BYTES + 4096
        private val TX_ID = Regex("[A-Za-z0-9-]{1,64}")
    }
}
