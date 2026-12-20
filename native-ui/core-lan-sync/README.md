# `:core-lan-sync` 模块说明与主控集成清单

零 Compose UI、零 `InfinityDatabase` 耦合、零 `:shared` 反向引用的局域网实时同步引擎与点对点传输底座模块，同时服务 **Infinity Deck**（全域实时同步与整包点对点迁移底座）与 **Infinity Voice**（单域录音实时同步）。

---

## 1. 模块边界与核心设计

### 1.1 Gradle 与依赖边界
- 插件：`kotlin.multiplatform` + `android.kmp.library` + `kotlin.serialization`（使用 `native-ui/gradle/libs.versions.toml` 版本目录别名，`KotlinVersion.KOTLIN_2_2`，`compileSdk = 36`，`minSdk = 31`，`namespace = "com.promenar.infinity.core.lansync"`，`withHostTest {}` + `jvm("desktop")` + `jvmShared` 层级模板）。
- 依赖边界：
  - `api(project(":core-platform"))`
  - `api(project(":core-backup-crypto"))`
  - `api(libs.androidx.room.runtime)` + `api(libs.androidx.sqlite.core)`（`androidMain` 含 `implementation(libs.androidx.room.ktx)` 仅用于跨平台 `RoomDatabase` 事务扩展）
  - `implementation(libs.jmdns)`、`libs.bouncycastle.{provider,pkix,util}`、`libs.zxing`
  - **零 Compose UI、零 Deck 业务表实体、零 `:shared` 反向引用**。

### 1.2 核心解耦契约
1. **`RealtimeSyncDatabase`（`com.promenar.infinity.data.sync.realtime.store`）**：
   - 暴露 `realtimeSyncDao(): RealtimeSyncDao`、`runSyncTransaction`、`withSyncReadSql`（配合最小游标接口 `SyncSqlReadRows`）与 `observeReplicaStateChanges()`。
   - 同时提供 `RoomDatabase.runRealtimeSyncTransaction`、`RoomDatabase.withRealtimeSyncReadSql` 与 `RoomDatabase.observeRealtimeReplicaStateChanges` 的 Android/Desktop `expect/actual` 实现，使 `InfinityDatabase` 与独立版 `VoiceSyncDatabase` 均只需 3 个单行委托即可接入。
   - `RoomPeerTrustStore`、`RoomSyncOpLogStore`、`SmallObjectStore`、`RealtimeReplicationSession` 与新增通用引擎基座 `RealtimeSyncEngine` 均统一面向 `RealtimeSyncDatabase`。
2. **`OutboundMutationNormalizer`（`com.promenar.infinity.data.sync.realtime.store`）**：
   - 默认实现 `OutboundMutationNormalizer.PassThrough` 完全直通（零会话/工作区业务分支，供 Infinity Voice 直接使用）。
   - Deck 遗留 `workspace_root_uuid` 与本机外部工作区（`shared` / `linux_home`）过滤逻辑解耦至 `integration/shared/.../DeckOutboundMutationNormalizer.kt.txt`。
3. **双应用服务发现与二维码协议严格隔离**：
   - `JmDnsPeerDiscovery` 保持参数化 `serviceType`，内置常量 `REALTIME_SYNC_SERVICE_TYPE = "_infd-sync._tcp.local."`（Deck 默认）与 `VOICE_REALTIME_SYNC_SERVICE_TYPE = "_infvoice-sync._tcp.local."`（Voice 专用），组播锁标签与实例名前缀自动按服务类型隔离并拒绝异构 mDNS 广播。
   - `RealtimePairingQrPayload` 支持可选 `uriPrefix` 参数与 `VOICE_PREFIX = "infinityvoice://realtime-pair/v1/"`（默认 `PREFIX = "infinitydeck://realtime-pair/v1/"`），防止跨应用误扫二维码。
4. **通用连接与配对编排基座 `RealtimeSyncEngine`（`com.promenar.infinity.data.sync.realtime`）**：
   - 完整承载 mDNS 发布/浏览、mTLS 1.3 监听与指数退避重连拨号、双向 SAS 配对与一次性二维码令牌校验、手动双向双 Ping 探活同步、凭据策略代次热切换、CAS 小对象入库与日志压缩，供 `:voice-shared` 单域录音同步开箱即用；`:shared` 既有 `DefaultRealtimeSyncCoordinator` 原样保留，兼容全域同步。

---

## 2. `:core-lan-sync` 源码与单元测试清单（主源码 37 个 + 单测 11 个）

### `src/jvmSharedMain/kotlin`（29 个）
- `com/promenar/infinity/recording/RecordingSyncPolicy.kt`（纯枚举与录音 CAS 所有者 ID 规范，供 `RealtimeSyncContracts` 与 `SmallObjectStore` 零 `:shared` 依赖使用）
- `com/promenar/infinity/data/sync/SyncDefaults.kt`
- `com/promenar/infinity/data/sync/protocol/SyncEphemeralTls.kt`
- `com/promenar/infinity/data/sync/protocol/SyncQrPayload.kt`
- `com/promenar/infinity/data/sync/protocol/SyncWireProtocol.kt`
- `com/promenar/infinity/data/sync/transport/SyncTransportInterfaces.kt`
- `com/promenar/infinity/data/sync/engine/SyncUiSnapshot.kt`
- `com/promenar/infinity/data/sync/engine/SyncPeerTransport.kt`
- `com/promenar/infinity/data/sync/engine/SyncTransferFiles.kt`（路径守卫使用 `:core-backup-crypto` 的 `BackupPathGuards`）
- `com/promenar/infinity/data/sync/engine/SyncTransferEngine.kt`
- `com/promenar/infinity/data/sync/engine/SyncFailureRules.kt`
- `com/promenar/infinity/data/sync/realtime/RealtimeSyncContracts.kt`
- `com/promenar/infinity/data/sync/realtime/RealtimeSyncEngine.kt`（通用实时同步连接、配对与复制引擎基座）
- `com/promenar/infinity/data/sync/realtime/cas/SmallObjectStore.kt`（含可插拔 `CasOwnerObjectPolicy`）
- `com/promenar/infinity/data/sync/realtime/discovery/JmDnsPeerDiscovery.kt`
- `com/promenar/infinity/data/sync/realtime/protocol/RealtimeWireProtocol.kt`
- `com/promenar/infinity/data/sync/realtime/protocol/RealtimeIncomingTransfer.kt`
- `com/promenar/infinity/data/sync/realtime/protocol/RealtimeReplicationSession.kt`
- `com/promenar/infinity/data/sync/realtime/store/RealtimeSyncDatabase.kt`（数据库契约、`SyncSqlReadRows`、`OutboundMutationNormalizer` 与 `RoomDatabase` 跨平台桥接声明）
- `com/promenar/infinity/data/sync/realtime/store/RealtimeSyncEntities.kt`
- `com/promenar/infinity/data/sync/realtime/store/RealtimeSyncDao.kt`
- `com/promenar/infinity/data/sync/realtime/store/BaselineCodec.kt`
- `com/promenar/infinity/data/sync/realtime/store/SecretPayloadAead.kt`
- `com/promenar/infinity/data/sync/realtime/store/RoomPeerTrustStore.kt`
- `com/promenar/infinity/data/sync/realtime/store/RoomSyncOpLogStore.kt`
- `com/promenar/infinity/data/sync/realtime/transport/LanAddressPolicy.kt`
- `com/promenar/infinity/data/sync/realtime/transport/RealtimeTls.kt`
- `com/promenar/infinity/data/sync/realtime/trust/PairingProtocol.kt`
- `com/promenar/infinity/data/sync/realtime/trust/RealtimePairingQrPayload.kt`

### `src/androidMain/kotlin`（4 个）
- `com/promenar/infinity/data/sync/realtime/AndroidRealtimeTransport.kt`
- `com/promenar/infinity/data/sync/realtime/store/RealtimeSyncRoomSupportAndroid.kt`
- `com/promenar/infinity/data/sync/transport/AndroidSyncHotspotController.kt`
- `com/promenar/infinity/data/sync/transport/AndroidSyncLanProvider.kt`

### `src/desktopMain/kotlin`（4 个）
- `com/promenar/infinity/data/sync/protocol/DesktopSyncQrCodec.kt`
- `com/promenar/infinity/data/sync/realtime/DesktopRealtimeTransport.kt`
- `com/promenar/infinity/data/sync/realtime/store/RealtimeSyncRoomSupportDesktop.kt`
- `com/promenar/infinity/data/sync/transport/DesktopSyncLanProvider.kt`

### `src/androidHostTest/kotlin`（8 个）与 `src/desktopTest/kotlin`（3 个）
- `androidHostTest`:
  - `com/promenar/infinity/data/sync/SyncEphemeralTlsTest.kt`
  - `com/promenar/infinity/data/sync/SyncQrPayloadTest.kt`
  - `com/promenar/infinity/data/sync/realtime/LanAddressPolicyTest.kt`
  - `com/promenar/infinity/data/sync/realtime/PairingProtocolTest.kt`
  - `com/promenar/infinity/data/sync/realtime/RealtimeTlsAndIdentityTest.kt`
  - `com/promenar/infinity/data/sync/realtime/RealtimeWireProtocolTest.kt`
  - `com/promenar/infinity/data/sync/realtime/discovery/JmDnsPeerDiscoveryParameterizationTest.kt`
  - `com/promenar/infinity/data/sync/realtime/store/BaselineCodecAndSecretAeadTest.kt`
- `desktopTest`:
  - `com/promenar/infinity/data/sync/realtime/DesktopRealtimeTransportAndDiscoveryTest.kt`
  - `com/promenar/infinity/data/sync/realtime/discovery/JmDnsPeerDiscoveryIsolationDesktopTest.kt`
  - `com/promenar/infinity/data/sync/realtime/store/RealtimeSyncDatabaseContractAndIsolationDesktopTest.kt`

---

## 3. 主控集成步骤清单

### 3.1 Gradle 挂载
1. 在 `native-ui/settings.gradle.kts` 增加：
   ```kotlin
   include(":core-lan-sync")
   ```
2. 在 `native-ui/shared/build.gradle.kts`（及后续 `:voice-shared/build.gradle.kts`）的 `jvmSharedMain.dependencies` 增加：
   ```kotlin
   api(project(":core-lan-sync"))
   ```

### 3.2 从 `:shared` 删除已迁入的重复源码文件（共 33 个文件）
在 `native-ui/shared/src/` 下删除以下已原包名迁入 `:core-lan-sync` 的文件：

```text
jvmSharedMain/kotlin/com/promenar/infinity/recording/RecordingSyncPolicy.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/SyncDefaults.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/engine/SyncFailureRules.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/engine/SyncPeerTransport.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/engine/SyncTransferEngine.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/engine/SyncTransferFiles.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/engine/SyncUiSnapshot.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/protocol/SyncEphemeralTls.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/protocol/SyncQrPayload.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/protocol/SyncWireProtocol.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/RealtimeSyncContracts.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/cas/SmallObjectStore.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/discovery/JmDnsPeerDiscovery.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/protocol/RealtimeIncomingTransfer.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/protocol/RealtimeReplicationSession.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/protocol/RealtimeWireProtocol.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/store/BaselineCodec.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/store/RealtimeSyncDao.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/store/RealtimeSyncEntities.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/store/RoomPeerTrustStore.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/store/RoomSyncOpLogStore.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/store/SecretPayloadAead.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/transport/LanAddressPolicy.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/transport/RealtimeTls.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/trust/PairingProtocol.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/trust/RealtimePairingQrPayload.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/sync/transport/SyncTransportInterfaces.kt
androidMain/kotlin/com/promenar/infinity/data/sync/realtime/AndroidRealtimeTransport.kt
androidMain/kotlin/com/promenar/infinity/data/sync/transport/AndroidSyncHotspotController.kt
androidMain/kotlin/com/promenar/infinity/data/sync/transport/AndroidSyncLanProvider.kt
desktopMain/kotlin/com/promenar/infinity/data/sync/protocol/DesktopSyncQrCodec.kt
desktopMain/kotlin/com/promenar/infinity/data/sync/realtime/DesktopRealtimeTransport.kt
desktopMain/kotlin/com/promenar/infinity/data/sync/transport/DesktopSyncLanProvider.kt
```
（注：保留在 `:shared` 的 Deck 专属文件共 19 个：`SyncSessionController.kt`、`SyncSessionControllerAndroid.kt`、`SyncSessionControllerDesktop.kt`、`SyncPackageStore.kt`、`RepositorySyncPackageStore.kt`、`DefaultRealtimeSyncCoordinator.kt`、`ChatStoreRemoteSyncBridge.kt`、`SettingsRemoteSyncBridge.kt`、`RecordingRemoteSyncBridge.kt`、`LegacyRealtimeSessionRootRepair.kt` 以及 `realtime/domain/*` 全部 9 个领域应用器与注册表文件。）

### 3.3 从 `:shared` 删除已迁入的重复单元测试（共 9 个测试文件）
```text
androidHostTest/kotlin/com/promenar/infinity/data/sync/SyncEphemeralTlsTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/sync/SyncQrPayloadTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/LanAddressPolicyTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/PairingProtocolTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/RealtimeTlsAndIdentityTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/RealtimeWireProtocolTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/discovery/JmDnsPeerDiscoveryParameterizationTest.kt
desktopTest/kotlin/com/promenar/infinity/data/sync/realtime/DesktopRealtimeTransportAndDiscoveryTest.kt
desktopTest/kotlin/com/promenar/infinity/data/sync/realtime/discovery/JmDnsPeerDiscoveryIsolationDesktopTest.kt
```

### 3.4 应用 `integration/shared/` 最小接线模板
1. **新增 `DeckOutboundMutationNormalizer.kt`**：
   将 `integration/shared/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/DeckOutboundMutationNormalizer.kt.txt` 复制到 `native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/DeckOutboundMutationNormalizer.kt`。
2. **`InfinityDatabase` 实现 `RealtimeSyncDatabase`**：
   按 `integration/shared/jvmSharedMain/kotlin/com/promenar/infinity/data/local/db/InfinityDatabaseRealtimeSyncPatch.kt.txt` 为 `InfinityDatabase` 增加 `: RealtimeSyncDatabase` 及 3 个单行委托方法（`runSyncTransaction`、`withSyncReadSql`、`observeReplicaStateChanges`），并将 `abstract fun realtimeSyncDao()` 标为 `abstract override fun realtimeSyncDao()`。
3. **`DomainRecords.kt`、`RealtimeSyncDomainRegistry.kt` 与 `RoomSyncOpLogStoreTest.kt` 最小适配**：
   按 `integration/shared/jvmSharedMain/kotlin/com/promenar/infinity/data/sync/realtime/domain/DomainRecordsAndRegistryPatch.kt.txt`：
   - `DomainRecords.kt` 第 33 行将 `(this as RoomSyncWriteTx).database` 强转为 `as InfinityDatabase`；
   - `RealtimeSyncDomainRegistry.createOpLogStore` 与 `RoomSyncOpLogStoreTest.Fixture` 传入 `outboundNormalizer = DeckOutboundMutationNormalizer`。
4. **保留 `:shared` 测试桩 `MemoryRealtimeSecrets` 与两项 Deck 诊断/宿主身份断言**：
   删除 3.3 中 `RealtimeTlsAndIdentityTest.kt` 与 `RealtimeWireProtocolTest.kt` 后，将 `integration/shared/androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/SharedRealtimeTestSupport.kt.txt` 复制为 `native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/sync/realtime/SharedRealtimeTestSupport.kt`，供留在 `:shared` 的 `RoomPeerTrustStoreTest`、`RoomSyncOpLogStoreTest`、`RealtimeSyncBridgeAndSeederTest`、`RealtimeSyncCoordinatorEndToEndTest`、`OnboardingRestoreSettlementTest` 继续复用 `MemoryRealtimeSecrets`。
5. **（供后续 `:voice-shared` 使用）`VoiceSyncDatabase` 模板**：
   见 `integration/voice-shared/jvmSharedMain/kotlin/com/promenar/infinity/voice/sync/VoiceSyncDatabaseTemplate.kt.txt`。

---

## 4. Infinity Deck Room v42 Schema 零漂移核对说明

- `RealtimeSyncEntities.kt` 与 `RealtimeSyncDao.kt` 从 `:shared` 原封不动迁入 `:core-lan-sync`，包名仍为 `com.promenar.infinity.data.sync.realtime.store`：
  - 全部 `@Entity` 的 `tableName`、`primaryKeys`、`indices`、`@ColumnInfo(name = ...)`、字段类型与默认值**一字未改**；
  - `InfinityDatabase` 上的 `@Database(entities = [...], version = 42, exportSchema = true)` 实体列表与顺序完全不变，新增的 `runSyncTransaction` / `withSyncReadSql` / `observeReplicaStateChanges` 均为非 `@Dao` 普通接口实现方法，不参与 Room Schema Hash 计算，因此 **`INFINITY_SCHEMA_V42_IDENTITY_HASH` 与 `schemas/.../42.json` 保持 100% 零漂移**，`Migration41To42Test` 无需任何调整。
- **独立版 `VoiceSyncDatabase` Room KSP 实体数提示**：`RealtimeSyncEntities.kt` 实际共声明 11 个无外键纯标量 `@Entity`（9 张通用同步核心表 `sync_replica_state`、`sync_paired_peers`、`sync_peer_cursors`、`sync_op_log`、`sync_records`、`sync_tombstones`、`sync_pending_mutations`、`sync_cas_objects`、`sync_cas_refs` + `RealtimeSyncDao` 查询引用的 2 张零外键辅助表 `sync_story_commit_nodes`、`session_local_workspace_bindings`）。独立版 `VoiceSyncDatabase` 直接按 `VoiceSyncDatabaseTemplate.kt.txt` 登记该文件内的全部 11 个轻量实体即可一次通过 Room KSP 编译期 SQL 表名校验，零 Deck 业务表依赖。
