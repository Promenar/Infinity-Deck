package com.promenar.infinity.data.sync

import com.promenar.infinity.data.backup.BackupLayer
import kotlinx.serialization.Serializable
import java.io.IOException

object SyncDefaults {
    val DEFAULT_LAYERS: Set<BackupLayer> = BackupLayer.entries.toSet()
    const val MAX_PACKAGE_BYTES = 512L * 1024 * 1024
    const val CHUNK_BYTES = 4 * 1024 * 1024
    const val QR_TTL_SECONDS = 300
    const val RESUME_WINDOW_MILLIS = 45_000L

    fun requiredSpace(totalBytes: Long): Long {
        if (totalBytes !in 1..MAX_PACKAGE_BYTES) throw SyncException(SyncError.PACKAGE_SIZE)
        return 3 * totalBytes + 32L * 1024 * 1024
    }
}

@Serializable
enum class SyncError(val messageZh: String) {
    INVALID_QR("同步二维码无效"),
    EXPIRED("同步会话已过期，请重新配对"),
    AUTHENTICATION("同步设备身份校验失败"),
    BUSY("发送端已与其他设备配对"),
    UNSUPPORTED_PROTOCOL("对方设备的同步协议版本不受支持"),
    UNSUPPORTED_MODE("对方设备请求了不受支持的同步模式"),
    UNSUPPORTED_CAPABILITY("对方设备需要当前版本尚不支持的同步能力"),
    INVALID_FRAME("同步数据格式无效"),
    PACKAGE_SIZE("同步包大小无效或超过 512 MiB"),
    SPACE("目标设备的可用存储空间不足"),
    INTEGRITY("同步包完整性校验失败"),
    NETWORK("同步连接中断或不可用，请重试"),
    WIFI_PERMISSION("请授予建立离线热点所需的 Wi-Fi 权限"),
    HOTSPOT("无法建立离线热点连接"),
    BACKUP("无法生成同步备份包"),
    STORAGE("无法读写同步暂存文件"),
    RESULT_UNCONFIRMED("连接已中断，无法确认对端是否已暂存恢复"),
    RESTORE("无法校验或暂存同步备份包"),
    SERVICE("无法启动后台同步服务"),
    STARTUP("应用尚未完成启动恢复"),

    TIMEOUT("同步已超时"),
    CANCELLED("同步已取消"),
}

internal class SyncException(val error: SyncError, cause: Throwable? = null) : IOException(error.messageZh, cause)
