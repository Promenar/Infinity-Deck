package com.promenar.infinity.voice.ui

import androidx.compose.runtime.Immutable
import com.promenar.infinity.data.local.inference.GgufParser
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.voice.models.VoiceLocalLlmCandidateState
import com.promenar.infinity.voice.models.VoiceModelCenterState
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** 加密备份口令最小字符长度。 */
public const val VOICE_BACKUP_MIN_PASSWORD_LENGTH: Int = 6

private const val BYTES_PER_KB = 1024.0
private const val BYTES_PER_MB = 1024.0 * 1024.0
private const val BYTES_PER_GB = 1024.0 * 1024.0 * 1024.0
private const val GGUF_MAGIC_HEADER = "GGUF"

/** 离线模型中心顶部摘要统计快照。 */
@Immutable
public data class VoiceModelCenterSummary(
    val readyCount: Int,
    val totalCount: Int,
    val totalInstalledBytes: Long,
    val hasActiveDownload: Boolean,
)

/** 手动导入本地纯文本 GGUF 模型的文件校验结果。 */
public sealed interface VoiceLocalGgufValidationResult {
    public data class Valid(
        val file: File,
        val cleanFileName: String,
    ) : VoiceLocalGgufValidationResult

    public data class InvalidExtension(val fileName: String) : VoiceLocalGgufValidationResult

    public data class ProjectorNotAllowed(val fileName: String) : VoiceLocalGgufValidationResult

    public data class InvalidHeader(val fileName: String) : VoiceLocalGgufValidationResult

    public data class UnreadableOrEmpty(val fileName: String) : VoiceLocalGgufValidationResult
}

/** 备份口令前端预检错误分类。 */
public enum class VoiceBackupPasswordError {
    EMPTY,
    TOO_SHORT,
    MISMATCH,
}

/** 备份归档文件扩展名识别结果：区分自有 `.ivb` 与 Infinity Deck `.iwb`。 */
public enum class VoiceBackupArchiveKind {
    VOICE_IVB,
    DECK_IWB,
}

/** 设置子页正式目的地映射（消除所有占位页）。 */
public enum class VoiceSettingsSubRouteDestination {
    HOTWORD_LIBRARY,
    VOICE_LIBRARY,
    OFFLINE_MODEL_CENTER,
    LOCAL_BACKUP,
}

/**
 * 以 `tnum` 等宽数字友好的格式展示离线模型与备份体积（如 `0 B`、`512 KB`、`169 MB`、`1.42 GB`）。
 */
public fun formatVoiceByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val value = bytes.toDouble()
    return when {
        bytes < 1024L -> "$bytes B"
        value < BYTES_PER_MB -> {
            val kb = value / BYTES_PER_KB
            if (kb >= 100.0) {
                String.format(Locale.US, "%.0f KB", kb)
            } else {
                String.format(Locale.US, "%.1f KB", kb)
            }
        }
        value < BYTES_PER_GB -> {
            val mb = value / BYTES_PER_MB
            if (mb >= 100.0) {
                String.format(Locale.US, "%.0f MB", mb)
            } else {
                String.format(Locale.US, "%.1f MB", mb)
            }
        }
        else -> {
            val gb = value / BYTES_PER_GB
            String.format(Locale.US, "%.2f GB", gb)
        }
    }
}

/** 计算下载百分比（`0..100`）。 */
public fun computeVoiceDownloadPercent(downloadedBytes: Long, totalBytes: Long): Int {
    if (totalBytes <= 0L) return 0
    val ratio = (downloadedBytes.coerceAtLeast(0L).toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0)
    return (ratio * 100.0).roundToInt().coerceIn(0, 100)
}

/** 计算下载线性进度（`0f..1f`）。 */
public fun computeVoiceDownloadFraction(downloadedBytes: Long, totalBytes: Long): Float {
    if (totalBytes <= 0L) return 0f
    return (downloadedBytes.coerceAtLeast(0L).toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

/** 汇总离线模型中心 4 张卡片的就绪项数、总本地占用与下载活跃态。 */
public fun summarizeVoiceModelCenter(state: VoiceModelCenterState): VoiceModelCenterSummary {
    val cards = state.cards
    return VoiceModelCenterSummary(
        readyCount = cards.count { it.isInstalled },
        totalCount = cards.size,
        totalInstalledBytes = state.totalInstalledBytes.coerceAtLeast(0L),
        hasActiveDownload = cards.any { it.isDownloading },
    )
}

/** 解析第 4 卡（离线智能整理）当前最应展示与操作的纯文本 GGUF 候选条目。 */
public fun resolveActiveLocalLlmCandidate(state: VoiceModelCenterState): VoiceLocalLlmCandidateState? {
    val candidates = state.localLlmCandidates
    if (candidates.isEmpty()) return null
    return candidates.firstOrNull { it.assetState is RecordingModelAssetState.Downloading }
        ?: candidates.firstOrNull { it.isSelectedDefault }
        ?: state.selectedLocalLlmFileName?.let { selected ->
            candidates.firstOrNull { it.fileName.equals(selected, ignoreCase = true) }
        }
        ?: candidates.firstOrNull { it.isInstalled }
        ?: candidates.first()
}

/** 清洗外部文件路径或显示名中的目录分隔符，返回安全单层文件名。 */
public fun sanitizeVoiceLeafFileName(rawName: String): String =
    rawName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .trim()

/**
 * 校验手动导入的本地 GGUF 模型文件：
 * - 扩展名必须为 `.gguf`；
 * - 严格拒绝任何 `mmproj` 视觉投影器文件（按文件名与 GGUF 元数据双重拦截）；
 * - 校验文件可读、非空且包含合法 `GGUF` 文件头与元数据。
 */
public fun validateLocalGgufFile(
    file: File,
    displayName: String? = null,
    requirePhysicalFile: Boolean = true,
): VoiceLocalGgufValidationResult {
    val cleanName = sanitizeVoiceLeafFileName(
        displayName?.takeIf(String::isNotBlank) ?: file.name,
    ).ifEmpty { "model.gguf" }

    if (!cleanName.endsWith(".gguf", ignoreCase = true) || cleanName.length > 180) {
        return VoiceLocalGgufValidationResult.InvalidExtension(cleanName)
    }
    if (GgufParser.isProjectorFileName(cleanName) || GgufParser.isProjectorFileName(file.name)) {
        return VoiceLocalGgufValidationResult.ProjectorNotAllowed(cleanName)
    }
    if (!requirePhysicalFile) {
        return VoiceLocalGgufValidationResult.Valid(file = file, cleanFileName = cleanName)
    }
    if (!file.exists() || !file.isFile || !file.canRead() || file.length() < 4L) {
        return VoiceLocalGgufValidationResult.UnreadableOrEmpty(cleanName)
    }
    val hasMagic = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val magic = ByteArray(4)
            raf.readFully(magic)
            String(magic, StandardCharsets.US_ASCII) == GGUF_MAGIC_HEADER
        }
    }.getOrDefault(false)
    if (!hasMagic) {
        return VoiceLocalGgufValidationResult.InvalidHeader(cleanName)
    }
    val parsed = runCatching { GgufParser.parse(file.absolutePath) }.getOrNull()
        ?: return VoiceLocalGgufValidationResult.InvalidHeader(cleanName)
    if (parsed.isProjector) {
        return VoiceLocalGgufValidationResult.ProjectorNotAllowed(cleanName)
    }
    return VoiceLocalGgufValidationResult.Valid(file = file, cleanFileName = cleanName)
}

/** 校验导出加密备份的双重口令输入。 */
public fun validateExportBackupPassword(
    password: String,
    confirmPassword: String,
    minLength: Int = VOICE_BACKUP_MIN_PASSWORD_LENGTH,
): VoiceBackupPasswordError? = when {
    password.isEmpty() -> VoiceBackupPasswordError.EMPTY
    password.length < minLength -> VoiceBackupPasswordError.TOO_SHORT
    password != confirmPassword -> VoiceBackupPasswordError.MISMATCH
    else -> null
}

/** 校验恢复/导入加密归档时的口令输入。 */
public fun validateRestoreBackupPassword(password: String): VoiceBackupPasswordError? =
    if (password.isEmpty()) VoiceBackupPasswordError.EMPTY else null

/** 根据文件名扩展名自动识别 `.ivb` 恢复与 `.iwb` Deck 导入。 */
public fun resolveVoiceBackupArchiveKind(fileName: String): VoiceBackupArchiveKind? {
    val clean = sanitizeVoiceLeafFileName(fileName)
    val dot = clean.lastIndexOf('.')
    if (dot <= 0 || dot >= clean.lastIndex) return null
    return when (clean.substring(dot + 1).lowercase(Locale.ROOT)) {
        "ivb" -> VoiceBackupArchiveKind.VOICE_IVB
        "iwb" -> VoiceBackupArchiveKind.DECK_IWB
        else -> null
    }
}

/** 生成默认 `.ivb` 加密备份建议文件名（如 `infinity-voice-backup-20261220-1106.ivb`）。 */
public fun buildSuggestedVoiceBackupFileName(
    epochMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): String {
    val formatter = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).apply {
        this.timeZone = timeZone
    }
    return "infinity-voice-backup-${formatter.format(Date(epochMs))}.ivb"
}

/** 格式化本地备份时间戳（`tnum` 友好：`yyyy-MM-dd HH:mm`）。 */
public fun formatVoiceBackupTimestamp(
    epochMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
        this.timeZone = timeZone
    }
    return formatter.format(Date(epochMs))
}

/** 将设置子页路由枚举稳定映射至对应正式页面目的地，确保无任何占位页残留。 */
public fun resolveVoiceSettingsDestination(
    route: VoiceSettingsSubRoute,
): VoiceSettingsSubRouteDestination = when (route) {
    VoiceSettingsSubRoute.HOTWORD_LIBRARY -> VoiceSettingsSubRouteDestination.HOTWORD_LIBRARY
    VoiceSettingsSubRoute.VOICE_LIBRARY -> VoiceSettingsSubRouteDestination.VOICE_LIBRARY
    VoiceSettingsSubRoute.P1_OFFLINE_MODEL_CENTER -> VoiceSettingsSubRouteDestination.OFFLINE_MODEL_CENTER
    VoiceSettingsSubRoute.P1_LOCAL_BACKUP -> VoiceSettingsSubRouteDestination.LOCAL_BACKUP
}
