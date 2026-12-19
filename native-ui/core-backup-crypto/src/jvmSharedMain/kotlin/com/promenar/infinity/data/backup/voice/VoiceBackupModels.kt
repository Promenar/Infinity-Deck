package com.promenar.infinity.data.backup.voice

import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.BackupKdfMetadata
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.backup.RecordingBackupFiles
import java.io.File
import java.io.IOException
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.Serializable

/** `.ivb`（Infinity Voice Backup）归档的固定路径与格式标识。 */
public object VoiceBackupFormat {
    public const val FORMAT_ID: String = "infinity-voice-backup"
    public const val FORMAT_VERSION: Int = 1
    public const val FILE_EXTENSION: String = "ivb"
    public const val MANIFEST: String = "manifest.json"
    public const val HOTWORDS: String = "hotwords.json"
    public const val RECORDING_DEFAULTS: String = "recording_defaults.json"
    public const val VOICEPRINTS: String = "voiceprints.json"
    public const val RECORDINGS_PREFIX: String = RecordingBackupFiles.PREFIX
}

/** 清单条目；路径为归档内相对路径。 */
@Serializable
public data class VoiceBackupEntry(
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
)

/**
 * `.ivb` 清单。清单最后写入，记录每个条目的大小与 SHA-256；
 * 加密时 [kdf] 必须与分块信封头一致，[containsVoiceprints] 只可能在加密归档中为 true。
 */
@Serializable
public data class VoiceBackupManifest(
    val format: String = VoiceBackupFormat.FORMAT_ID,
    val formatVersion: Int,
    val createdAt: Long,
    val appVersion: String = "",
    val recordingCount: Int,
    val encrypted: Boolean,
    val containsVoiceprints: Boolean = false,
    val kdf: BackupKdfMetadata? = null,
    val entries: List<VoiceBackupEntry> = emptyList(),
)

/** 失败分类；[VoiceBackupException.message] 为可直接展示的中文说明。 */
public enum class VoiceBackupError {
    PASSWORD_REQUIRED,
    WRONG_PASSWORD_OR_TAMPERED,
    NOT_A_BACKUP,
    UNSUPPORTED_VERSION,
    LEGACY_PACKAGE_UNSUPPORTED,
    INVALID_ARCHIVE,
    UNSAFE_ENTRY,
    UNENCRYPTED_VOICEPRINTS,
    LIMIT_EXCEEDED,
    INSUFFICIENT_STORAGE,
    SOURCE_CHANGED,
    INVALID_CONTENT,
    UNSAFE_TARGET,
    IO_FAILURE,
}

public class VoiceBackupException(
    public val error: VoiceBackupError,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/**
 * 归档容量上限。归档总体积须小于 2 GiB 且不触发 ZIP64，便于中央目录逐项校验；
 * 加密流的明文上限随 [maxTotalBytes] 一并放宽。
 */
public data class VoiceBackupLimits(
    val maxEntries: Int = 10_000,
    val maxEntryBytes: Long = 1024L * 1024 * 1024,
    val maxTotalBytes: Long = MAX_ARCHIVE_CONTENT_BYTES,
    val maxSmallPartBytes: Long = 4L * 1024 * 1024,
    val maxManifestBytes: Long = 4L * 1024 * 1024,
) {
    init {
        require(maxEntries in 1..10_000) { "条目上限须在 1 到 10000 之间" }
        require(maxEntryBytes > 0 && maxSmallPartBytes > 0 && maxManifestBytes > 0) { "体积上限必须为正数" }
        require(maxTotalBytes in 1..MAX_ARCHIVE_CONTENT_BYTES) { "总容量上限不能超过 1792 MiB" }
        require(maxManifestBytes <= 16L * 1024 * 1024) { "清单上限不能超过 16 MiB" }
    }

    /** 归档线上体积上限：内容、清单与 ZIP 元数据余量。 */
    internal val wireBytes: Long get() = maxTotalBytes + maxManifestBytes + WIRE_OVERHEAD_BYTES

    public companion object {
        public const val MAX_ARCHIVE_CONTENT_BYTES: Long = 1792L * 1024 * 1024
        internal const val WIRE_OVERHEAD_BYTES: Long = 8L * 1024 * 1024
    }
}

/**
 * 导出来源：录音根目录按 `<uuid>/{transcript.json,envelope.json,audio.m4a|audio.wav}` 扫描，
 * 跳过含 `capture.json` 的进行中会话；其余部件由宿主以 [BackupBlob] 提供，内容须为 JSON。
 */
public class VoiceBackupSource(
    public val recordingsDir: File? = null,
    public val hotwords: BackupBlob? = null,
    public val recordingDefaults: BackupBlob? = null,
    public val voiceprints: BackupBlob? = null,
)

/** [password] 非空即加密导出；未加密时声纹一律不写入归档。 */
public class VoiceBackupExportOptions(
    public val password: CharArray? = null,
    public val appVersion: String = "",
)

public data class VoiceBackupExportResult(
    val manifest: VoiceBackupManifest,
    val totalBytes: Long,
    val skippedRecordingFiles: List<String>,
    val voiceprintsOmitted: Boolean,
)

/** 归档来源：自有 `.ivb` 或单向导入的 Infinity Deck `.iwb`。 */
public enum class VoiceBackupOrigin { VOICE_IVB, DECK_IWB }

/**
 * 已通过完整性校验、暂存在私有目录中的备份内容；用完必须关闭以删除暂存明文。
 *
 * [recordings] 的键为去掉 `recordings/` 前缀后的 `<uuid>/<文件名>`。
 */
public class VoiceBackupContents internal constructor(
    public val origin: VoiceBackupOrigin,
    public val encrypted: Boolean,
    public val createdAt: Long,
    public val appVersion: String,
    public val recordings: Map<String, BackupBlob>,
    public val hotwords: BackupBlob?,
    public val recordingDefaults: BackupBlob?,
    public val voiceprints: BackupBlob?,
    private val ownedDirectory: Path,
) : AutoCloseable {
    private val closed = AtomicBoolean(false)

    public val recordingSessionIds: Set<String>
        get() = recordings.keys.mapTo(LinkedHashSet()) { it.substringBefore('/') }

    public val isClosed: Boolean get() = closed.get()

    override fun close() {
        if (closed.compareAndSet(false, true)) BackupStreams.deleteTree(ownedDirectory)
    }
}

/** 恢复目标；为 null 的部件不恢复并记入 [VoiceRestoreResult.skippedParts]。 */
public class VoiceRestoreTarget(
    public val recordingsDir: File? = null,
    public val hotwordsFile: File? = null,
    public val recordingDefaultsFile: File? = null,
    public val voiceprintsFile: File? = null,
)

/** 宿主语义校验；抛出任意异常即判定该部件内容无效，恢复在写入前中止。 */
public class VoiceBackupValidators(
    public val hotwords: (ByteArray) -> Unit = {},
    public val recordingDefaults: (ByteArray) -> Unit = {},
    public val voiceprints: (ByteArray) -> Unit = {},
)

public data class VoiceRestoreResult(
    val recordingFiles: Int,
    val recordingSessions: Int,
    val hotwordsRestored: Boolean,
    val recordingDefaultsRestored: Boolean,
    val voiceprintsRestored: Boolean,
    val skippedParts: List<String>,
)

/** Infinity Deck `.iwb` 清单的只读视图，仅解析导入所需字段。 */
@Serializable
internal data class DeckManifestView(
    val formatVersion: Int,
    val appVersion: String = "",
    val createdAt: Long = 0,
    val encrypted: Boolean = false,
    val kdf: BackupKdfMetadata? = null,
    val layers: Map<String, DeckLayerStatsView>? = null,
    val entries: List<DeckEntryView> = emptyList(),
)

@Serializable
internal data class DeckLayerStatsView(val entryCount: Int = 0, val sizeBytes: Long = 0)

@Serializable
internal data class DeckEntryView(
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
    val layer: String? = null,
)
