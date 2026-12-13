package com.promenar.infinity.data.backup

enum class PendingRestorePhase(val wireCode: Int) {
    /** v1 已发布序号，不得改变。 */
    STAGED(0),
    STAGING(1),
    CANCELLED(2),
}

data class PendingRestoreMetadata(
    val txId: String,
    val packageSha256: ByteArray,
    val phase: PendingRestorePhase,
    val summary: BackupResultSummary? = null,
)

class PendingRestorePayload(
    val metadata: PendingRestoreMetadata,
    val packageBytes: ByteArray,
    val password: CharArray?,
    val packageFile: java.nio.file.Path? = null,
    private val ownedDirectory: java.nio.file.Path? = null,
) : AutoCloseable {
    fun openPackage(): java.io.InputStream = packageFile?.let { java.nio.file.Files.newInputStream(it) } ?: packageBytes.inputStream()
    override fun close() {
        try { ownedDirectory?.let(BackupStreams::deleteTree) }
        finally {
            packageBytes.fill(0)
            password?.fill('\u0000')
            metadata.packageSha256.fill(0)
        }
    }
}

internal interface PendingRestoreStore {
    fun begin(expectedTxId: String)
    fun stage(expectedTxId: String, packageBytes: ByteArray, password: CharArray?): PendingRestoreMetadata
    fun stageFile(expectedTxId: String, path: java.nio.file.Path, password: CharArray?): PendingRestoreMetadata {
        if (java.nio.file.Files.size(path) > BackupPackageLimits.MAX_IN_MEMORY_BYTES) throw BackupValidationException("暂存实现不支持流式文件")
        val bytes = java.nio.file.Files.readAllBytes(path)
        try { return stage(expectedTxId, bytes, password) } finally { bytes.fill(0) }
    }
    fun authorize(expectedTxId: String): PendingRestoreMetadata
    fun read(): PendingRestorePayload?
    /** 启动清理未授权事务只需要票据元数据。 */
    fun readForStartup(): PendingRestorePayload? = read()
    fun clear(expectedTxId: String)
    fun cancel(expectedTxId: String)
}

internal interface PendingRestoreCryptor {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(encrypted: ByteArray): ByteArray
}
