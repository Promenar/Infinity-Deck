package com.promenar.infinity.ui.welcome

import com.promenar.infinity.data.backup.BackupCrypto
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupManifest
import com.promenar.infinity.onboarding.OnboardingStep
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/** 引导里只有第一个配置步骤提供“从备份恢复”：有 Linux 步骤时是 Linux，否则是连接提供商。 */
internal fun onboardingRestoreStep(linuxOffered: Boolean): OnboardingStep =
    if (linuxOffered) OnboardingStep.LINUX else OnboardingStep.PROVIDER

/**
 * 不解密能读到的包头信息。加密包只能确定“已加密”；明文分层包还能读出清单里的时间、来源版本与层。
 * [encrypted] 为 null 表示无法判断（读取失败或远端尚未下载），界面显示可留空的密码框。
 */
data class BackupPackagePeek(
    val encrypted: Boolean? = null,
    val createdAt: Long? = null,
    val appVersion: String? = null,
    /** 分层包包含的层；旧版不分层的包与加密包为 null。 */
    val layers: Set<BackupLayer>? = null,
) {
    val needsPassword: Boolean get() = encrypted != false
    val passwordOptional: Boolean get() = encrypted == null

    companion object {
        val Unknown = BackupPackagePeek()
        val Encrypted = BackupPackagePeek(encrypted = true)
    }
}

private val ZipMagic = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
private const val MANIFEST_ENTRY = "manifest.json"
private const val MAX_MANIFEST_BYTES = 8L * 1024 * 1024
private val PeekJson = Json { ignoreUnknownKeys = true; explicitNulls = false }

/**
 * 读取备份包头而不解密，也不暂存：只看前 4 字节判断加密信封，明文 zip 顺序扫描到清单为止。
 * 任何读取或解析失败都返回 [BackupPackagePeek.Unknown]，真正的校验仍由恢复管线完成。调用方负责关闭 [input]。
 */
fun peekBackupPackage(input: InputStream, crypto: BackupCrypto = BackupCrypto()): BackupPackagePeek = try {
    val buffered = input.buffered()
    buffered.mark(ZipMagic.size)
    val prefix = ByteArray(ZipMagic.size)
    var read = 0
    while (read < prefix.size) {
        val count = buffered.read(prefix, read, prefix.size - read)
        if (count < 0) break
        read += count
    }
    when {
        read < prefix.size -> BackupPackagePeek.Unknown
        crypto.isEncrypted(prefix) || crypto.isStreamEncrypted(prefix) -> BackupPackagePeek.Encrypted
        !prefix.contentEquals(ZipMagic) -> BackupPackagePeek.Unknown
        else -> {
            buffered.reset()
            readPlainManifest(buffered)?.let { manifest ->
                BackupPackagePeek(
                    encrypted = false,
                    createdAt = manifest.createdAt.takeIf { it > 0 },
                    appVersion = manifest.appVersion.takeIf(String::isNotBlank),
                    layers = manifest.layers?.keys,
                )
            } ?: BackupPackagePeek(encrypted = false)
        }
    }
} catch (_: Exception) {
    BackupPackagePeek.Unknown
}

private fun readPlainManifest(input: InputStream): BackupManifest? {
    val zip = ZipInputStream(input)
    while (true) {
        val entry = zip.nextEntry ?: return null
        if (entry.name != MANIFEST_ENTRY) continue
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            bytes.write(buffer, 0, count)
            if (bytes.size() > MAX_MANIFEST_BYTES) return null
        }
        return PeekJson.decodeFromString(BackupManifest.serializer(), bytes.toString(Charsets.UTF_8.name()))
    }
}

/** 跨端远端备份条目（WebDAV 或其它远端源），脱离 Android `WebDavBackupClient` 具体类型。 */
data class OnboardingRemoteBackupItem(
    val fileName: String,
    val sizeBytes: Long,
    val lastModifiedEpochMillis: Long,
    val id: String = fileName,
)

/** 恢复面板选中的备份：本机文件或远端条目。 */
data class OnboardingRestorePackage(
    val name: String,
    val sizeBytes: Long?,
    val peek: BackupPackagePeek,
    /** 远端条目的修改时间；本机文件以包头时间为准。 */
    val modifiedAt: Long? = null,
    val remote: OnboardingRemoteBackupItem? = null,
)

/** 跨端恢复错误分类，隔离 Android `BackupErrorCode` / `BackupFailureReason`。 */
enum class OnboardingRestoreErrorKind {
    PASSWORD_REQUIRED,
    PASSWORD_MISMATCH,
    CONFIGURATION_MISSING,
    CONNECTION_FAILED,
    REMOTE_LIST_FAILED,
    STALE_SELECTION,
    RESTORE_FAILED,
    RESTART_FAILED,
    RESTORE_CLEANUP_FAILED,
    DOCUMENT_OPEN_FAILED,
    CAPACITY_EXCEEDED,
    WORKSPACE_FILE_MISMATCH,
    SKILL_CONTENT_UNSUPPORTED,
    LAN_SYNC_FAILED,
}

/** 跨端引导恢复状态模型：统一覆盖本机文件（`.iwb`/`.idbk`）、WebDAV 与局域网配对码同步。 */
sealed interface OnboardingRestoreStatus {
    data object Idle : OnboardingRestoreStatus
    data object Initializing : OnboardingRestoreStatus
    data object SavingConfig : OnboardingRestoreStatus
    data object ListingRemote : OnboardingRestoreStatus
    data class RemoteListed(val itemCount: Int) : OnboardingRestoreStatus
    data object ConfigSaved : OnboardingRestoreStatus
    data class Restoring(
        val cancellable: Boolean = true,
        val detailMessage: String? = null,
        val progressFraction: Float? = null,
    ) : OnboardingRestoreStatus
    data object CancellingRestore : OnboardingRestoreStatus
    data object Restarting : OnboardingRestoreStatus
    /** 桌面端局域网配对码同步接收进入六位安全码人工核对阶段。 */
    data class AwaitingLanSecurityCode(
        val expectedCodeHint: String? = null,
        val detailMessage: String? = null,
    ) : OnboardingRestoreStatus
    data class Blocked(
        val kind: OnboardingRestoreErrorKind,
        val message: String? = null,
    ) : OnboardingRestoreStatus
    data class Error(
        val kind: OnboardingRestoreErrorKind,
        val message: String? = null,
    ) : OnboardingRestoreStatus
    /** 无需重启即可原地生效的恢复已完成（如桌面端 `.idbk` / 局域网同步接收完成）。 */
    data object Completed : OnboardingRestoreStatus
}

/** 暂存、传输、安全码核对、重启或重启受阻期间面板锁定在进度页，不能下滑关闭。 */
val OnboardingRestoreStatus.isRestoreInFlight: Boolean
    get() = this is OnboardingRestoreStatus.Restoring ||
        this is OnboardingRestoreStatus.Restarting ||
        this is OnboardingRestoreStatus.CancellingRestore ||
        this is OnboardingRestoreStatus.AwaitingLanSecurityCode ||
        isRestoreBlocked

val OnboardingRestoreStatus.isRestoreBlocked: Boolean
    get() = this is OnboardingRestoreStatus.Blocked &&
        (kind == OnboardingRestoreErrorKind.RESTART_FAILED || kind == OnboardingRestoreErrorKind.RESTORE_CLEANUP_FAILED)

val OnboardingRestoreStatus.isFailure: Boolean
    get() = this is OnboardingRestoreStatus.Error || this is OnboardingRestoreStatus.Blocked

val OnboardingRestoreStatus.isCancellable: Boolean
    get() = this is OnboardingRestoreStatus.ListingRemote ||
        (this is OnboardingRestoreStatus.Restoring && cancellable) ||
        this is OnboardingRestoreStatus.AwaitingLanSecurityCode

/** 平台恢复后端能力声明：决定面板展示哪些来源入口。 */
data class OnboardingRestoreCapabilities(
    val supportsLocalFile: Boolean = true,
    val supportsWebDav: Boolean = true,
    val supportsLanSync: Boolean = false,
    /** 本机文件来源副标题覆写（桌面端可传入 `.idbk / .iwb`）；null 使用默认资源文案。 */
    val localFileHintOverride: String? = null,
)

/** 恢复后端向 UI 暴露的响应式状态快照。 */
data class OnboardingRestoreBackendState(
    val status: OnboardingRestoreStatus = OnboardingRestoreStatus.Idle,
    val canExecute: Boolean = true,
    val webdavUrl: String = "",
    val webdavUser: String = "",
    val hasWebDavPassword: Boolean = false,
    val remoteBackups: List<OnboardingRemoteBackupItem> = emptyList(),
    val remoteListed: Boolean = false,
)

/** 已选中的本机备份文件句柄。 */
data class OnboardingLocalBackupSelection(
    val id: String,
    val packageInfo: OnboardingRestorePackage,
)

/**
 * 跨端引导恢复后端接口：
 * - Android 侧挂接 `BackupViewModel` + `OnboardingRestoreOperations`（本机 `.iwb` 与 WebDAV 暂存重启恢复）；
 * - 桌面端可直接挂接 `.idbk` 文件选择恢复与局域网同步配对码恢复。
 */
interface OnboardingRestoreBackend {
    val capabilities: OnboardingRestoreCapabilities
    val state: StateFlow<OnboardingRestoreBackendState>

    /** 打开平台文件选择器并读取包头；用户取消或打开失败返回 null（失败时由后端更新错误状态）。 */
    suspend fun pickLocalBackupFile(): OnboardingLocalBackupSelection? = null

    /** 使用已选中的本机备份文件执行恢复；[password] 由实现方在使用后清零。 */
    fun restoreLocalFile(selectionId: String, password: CharArray?) = Unit

    /** 保存 WebDAV 配置并列出远端备份。 */
    fun listRemoteBackups(url: String, user: String, password: CharArray?) = Unit

    /** 按需读出已保存的 WebDAV 密码（用于 `SecretField` 显隐）。 */
    suspend fun revealWebDavPassword(): CharArray? = null

    /** 选中远端备份条目，返回是否接受选择。 */
    fun selectRemoteBackup(remote: OnboardingRemoteBackupItem): Boolean = false

    /** 恢复已选中的远端备份；[password] 由实现方在使用后清零。 */
    fun restoreSelectedRemote(password: CharArray?) = Unit

    /** 通过局域网同步配对码 / 二维码载荷连接发送端并接收恢复。 */
    fun startLanSyncReceive(pairingPayload: String) = Unit

    /** 提交六位安全码确认局域网同步传输。 */
    fun confirmLanSecurityCode(code: String) = Unit

    /** 取消进行中的操作。 */
    fun cancelOperation() = Unit

    /** 重试重启应用（Android 暂存恢复重启受阻时）。 */
    fun retryRestart() = Unit

    /** 取消待重启恢复并清理暂存事务。 */
    fun cancelPendingRestore() = Unit

    /** 面板关闭时释放瞬态状态。 */
    fun onSheetClosed() = Unit
}
