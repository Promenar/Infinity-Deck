# :core-backup-crypto

零 Room 的备份加密底座与 Infinity Voice 独立录音备份编解码器，供 Infinity Deck（`:shared`）与 Infinity Voice（`:voice-shared`）共享。

## 公共底座（包名 `com.promenar.infinity.data.backup`）

| 文件 | 内容 |
| --- | --- |
| `BackupCrypto.kt` | PBKDF2-HMAC-SHA256 60 万轮 + AES-256-GCM；`NXBS` 1 MiB 分块流式信封与兼容读取的 `NXBK` 整包信封；新增 `encryptStreamBounded` / `decryptStreamBounded` 可放宽明文上限 |
| `BackupStreams.kt` | `BackupBlob`、`BackupSlicePool`、`BackupSourceEntry`、`BackupStreams`、`utf8Size` |
| `WipeableByteArrayOutputStream.kt` | 可显式清零的字节缓冲 |
| `RecordingBackupFiles.kt` | 录音分区扫描、路径白名单与原子恢复 |
| `BackupFoundation.kt` | `BackupLayer`、`BackupLayerStats`、`BackupKdfMetadata`、`BackupPackageLimits`、`BackupFailureReason`、`BackupFailureDetail`、`BackupValidationException`、`Throwable.backupFailureReason()` |
| `BackupPathGuards.kt` | 符号链接祖先拒绝与受信目录确认 |

## 独立录音备份（包名 `com.promenar.infinity.data.backup.voice`）

`.ivb` 归档结构：

```
manifest.json                       最后写入；版本、时间戳、录音数、是否加密、KDF、逐项大小与 SHA-256
recordings/<uuid>/transcript.json
recordings/<uuid>/envelope.json
recordings/<uuid>/audio.m4a | audio.wav
hotwords.json
recording_defaults.json
voiceprints.json                    仅加密归档写入与恢复
```

- 未设置口令时为普通 ZIP，声纹一律不写入（结果中 `voiceprintsOmitted = true`）；设置口令时整包以 `NXBS` 分块信封加密。
- 解码与导入先在私有暂存目录完成解密、中央目录核验（符号链接、重复路径、ZIP64、本地头一致性）、路径白名单与逐项 SHA-256 校验，全部通过才返回 `VoiceBackupContents`；口令错误、篡改与截断一律失败关闭并清理暂存。
- 恢复先校验全部部件（JSON 合法性与宿主 `VoiceBackupValidators`）和目标路径，再以同目录临时文件原子替换；目标或其祖先含可替换的符号链接时拒绝。
- `importDeckBackupFile` / `importDeckBackupStream` 单向读取 Infinity Deck v3 分层 `.iwb` 中的 `recordings/` 与加密包中的 `voiceprints.json`，其余条目不解压；旧版 `NXBK` 与无分层清单的备份返回 `LEGACY_PACKAGE_UNSUPPORTED`。
- 归档内容上限默认 1792 MiB，保证归档小于 2 GiB、不触发 ZIP64。

所有方法均为阻塞 I/O，调用方负责切换到 IO 线程。

## 测试

单元测试位于 `src/desktopTest`（JUnit 5），覆盖加密 / 非加密往返、非加密严禁写出声纹、口令错误与篡改失败关闭、符号链接与路径穿越拒绝、清单不一致拒绝、原子导出与 `.iwb` 单向导入。运行入口：`:core-backup-crypto:desktopTest`。

## 集成清单（主控）

1. `settings.gradle.kts` 增加 `include(":core-backup-crypto")`，`:shared` 与 `:voice-shared` 的 `jvmSharedMain` 依赖 `project(":core-backup-crypto")`。
2. 从 `:shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/backup/` 删除已迁入的 `BackupCrypto.kt`、`BackupStreams.kt`、`WipeableByteArrayOutputStream.kt`、`RecordingBackupFiles.kt`。
3. 从 `:shared` 的 `BackupModels.kt` 删除已迁入的 `BackupLayer`、`BackupLayerStats`、`BackupKdfMetadata`、`BackupPackageLimits`、`BackupFailureReason`、`BackupFailureDetail`、`BackupValidationException` 与 `Throwable.backupFailureReason()`，避免同名重复声明。
4. 原 `internal` 成员已改为 `public`：`BackupStreams`、`BackupSlicePool`、`utf8Size`、`WipeableByteArrayOutputStream`、`RecordingBackupFiles`、`BackupCrypto.encryptStreamWithTiming`、`BackupPackageLimits.MAX_MANIFEST_BYTES`；`:shared` 现有调用无需修改。
5. 迁入文件内部的 `FileRestoreJournal.rejectSymlinkAncestors / requireTrustedDirectory` 调用已改为 `BackupPathGuards`；`:shared` 的 `FileRestoreJournal` 伴生函数可保留，或改为委托 `BackupPathGuards` 以消除重复实现。
