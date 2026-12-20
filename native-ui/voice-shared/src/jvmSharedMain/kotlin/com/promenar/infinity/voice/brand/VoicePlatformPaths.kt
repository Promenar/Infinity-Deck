package com.promenar.infinity.voice.brand

import com.promenar.infinity.platform.PlatformPaths
import java.io.File

/**
 * Infinity Voice 跨端私有存储目录命名约定（与 Infinity Deck 物理目录严格隔离）。
 */
public object VoiceStorageConventions {
    /** Android 录音会话子目录（位于宿主应用私有 `filesDir/recordings`）。 */
    public const val ANDROID_RECORDING_SUBDIRECTORY: String = "recordings"

    /** macOS Desktop 应用支持目录名称（`~/Library/Application Support/InfinityVoice`）。 */
    public const val DESKTOP_APP_DIRECTORY_NAME: String = "InfinityVoice"

    /** 单域实时同步 Room 数据库文件名。 */
    public const val SYNC_DATABASE_FILE_NAME: String = "voice_sync.db"

    /** 单域实时同步 CAS 对象存储子目录名称。 */
    public const val SYNC_CAS_SUBDIRECTORY: String = "voice-sync-cas"

    /** 实时同步偏好命名空间。 */
    public const val SYNC_PREFERENCE_NAMESPACE: String = "voice_realtime_sync"

    /** 本地摘要模型偏好命名空间。 */
    public const val LOCAL_MODEL_PREFERENCE_NAMESPACE: String = "voice_local_models"

    /** Android Keystore 加密密钥存储偏好名与主密钥别名。 */
    public const val ANDROID_SECRET_PREFERENCES_NAME: String = "voice_encrypted_secrets"
    public const val ANDROID_SECRET_KEY_ALIAS: String = "infinity.voice.secrets.v1"

    /** macOS Keychain 服务标识与秘密索引文件名。 */
    public const val DESKTOP_KEYCHAIN_SERVICE: String = "com.promenar.infinity.voice.secrets"
    public const val DESKTOP_SECRETS_INDEX_FILE_NAME: String = "voice-secrets-index.json"
}

/** 解析单域同步 Room 数据库文件位置（位于不随系统云备份上传的 `noBackupFilesDir/databases/`）。 */
public fun PlatformPaths.voiceSyncDatabaseFile(
    fileName: String = VoiceStorageConventions.SYNC_DATABASE_FILE_NAME,
): File = File(File(noBackupFilesDir, "databases").apply { mkdirs() }, fileName)

/** 解析单域同步 CAS 小对象库根目录。 */
public fun PlatformPaths.voiceSyncCasDir(): File =
    File(noBackupFilesDir, VoiceStorageConventions.SYNC_CAS_SUBDIRECTORY).apply { mkdirs() }
