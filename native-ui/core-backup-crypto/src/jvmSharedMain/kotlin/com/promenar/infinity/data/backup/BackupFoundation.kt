package com.promenar.infinity.data.backup

import kotlinx.serialization.Serializable

/**
 * 零 Room 的备份公共类型。
 *
 * 这些声明自 `:shared` 的 `BackupModels.kt` 迁入，保持原包名与序列化形态，
 * 供 Infinity Deck 完整备份与 Infinity Voice 录音备份共同使用。
 */
@Serializable
public enum class BackupLayer {
    CORE, KNOWLEDGE, SESSIONS, WORKSPACE_FILES, SECRETS, RECORDINGS;

    public companion object {
        public val DEFAULT: Set<BackupLayer> = setOf(CORE, KNOWLEDGE, SESSIONS, RECORDINGS)
        public val OPTIONAL: Set<BackupLayer> = setOf(KNOWLEDGE, SESSIONS, WORKSPACE_FILES, SECRETS, RECORDINGS)
    }
}

@Serializable
public data class BackupLayerStats(val entryCount: Int = 0, val sizeBytes: Long = 0)

@Serializable
public data class BackupKdfMetadata(
    val algorithm: String,
    val saltBase64: String,
    val iterations: Int,
    val keySizeBits: Int,
)

public object BackupPackageLimits {
    public const val MAX_TOTAL_BYTES: Long = 512L * 1024 * 1024
    public const val MAX_ENTRY_BYTES: Long = 128L * 1024 * 1024
    public const val MAX_ENTRIES: Int = 10_000
    public const val MAX_MANIFEST_BYTES: Long = 4L * 1024 * 1024

    // 旧版整包接口保留物化预算；应用路径通过磁盘暂存和固定缓冲处理 v3。
    public const val MAX_IN_MEMORY_BYTES: Long = 16L * 1024 * 1024
}

/** 用户可以自行处理的备份失败分类；其它失败只显示通用文案。 */
public enum class BackupFailureReason {
    /** 内容超过协议容量或旧版物化接口的预算。 */
    CAPACITY_EXCEEDED,

    /** 会话文件缺失、被替换或与登记的大小、摘要不一致。 */
    WORKSPACE_FILE_MISMATCH,

    /** 技能目录含特殊文件、不支持的文件名或超过技能分区上限。 */
    SKILL_CONTENT_UNSUPPORTED,
}

public enum class BackupFailureDetail { INSUFFICIENT_STORAGE, CORE_CONTENT_UNREADABLE }

public class BackupValidationException(
    message: String,
    cause: Throwable? = null,
    public val reason: BackupFailureReason? = null,
    public val detail: BackupFailureDetail? = null,
) : IllegalArgumentException(message, cause)

/** 沿原因链取第一个可归类的失败；内存耗尽按容量超限处理。 */
public fun Throwable.backupFailureReason(): BackupFailureReason? =
    generateSequence(this) { it.cause }.take(8).firstNotNullOfOrNull { error ->
        (error as? BackupValidationException)?.reason
            ?: if (error is OutOfMemoryError) BackupFailureReason.CAPACITY_EXCEEDED else null
    }
