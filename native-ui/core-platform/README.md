# :core-platform

零 Compose、零 Room 的跨端平台底座，供 Infinity Deck（`:shared`）与 Infinity Voice（`:voice-shared`）共享。全部类型保持原包名与类名，`:shared` 现有 import 无需改动。

- 插件：`kotlin.multiplatform` + `android.kmp.library` + `kotlin.serialization`；`languageVersion = KOTLIN_2_2`，`compileSdk = 36`，`minSdk = 31`，`namespace = com.promenar.infinity.core.platform`，`jvm("desktop")`，`jvmShared` 层级模板。
- 依赖：`jvmSharedMain` 以 `api` 暴露 `kotlinx-coroutines-core`（公开接口含 `Flow`/`StateFlow`），`implementation` 使用 `kotlinx-serialization-json`；`androidMain` 使用 `lifecycle-process`、`core-ktx`、`appcompat`（与 `:shared` 同一版本目录别名）。
- 构建脚本不捕获 `project`/`gradle` 对象，无自定义任务，兼容 Configuration Cache。

## 模块内容

| 源集 | 包 | 文件 |
| --- | --- | --- |
| jvmSharedMain | `utils` | `AtomicFileOps.kt`、`InfinityLogger.kt`（门面 + `InfinityLogBackend` 契约） |
| jvmSharedMain | `infra.util` | `Sha256Utils.kt` |
| jvmSharedMain | `data.security` | `SecretStore.kt`、`AesGcmSecretCodec.kt`、`SecretMutationRevision.kt`、`SecretCatalog.kt` |
| jvmSharedMain | `util` | `LocaleStore.kt` |
| jvmSharedMain | `platform` | `PlatformPaths.kt`、`PlatformPreferences.kt`、`PlatformAssets.kt`、`PlatformLifecycleBridge.kt`、`PlatformLocaleController.kt`、`PlatformFormatters.kt`、`MimeTypes.kt`、`PlatformCapabilities.kt`（数据模型 + `PlatformCapabilitiesProvider` + `PlatformCapabilitiesRegistry` + `expect object PlatformCapabilitiesBaseline`）、`PlatformSubsystemContracts.kt`（Shell / Audio / PDF 契约） |
| androidMain | `data.security` | `AndroidKeystoreSecretStore.kt`（参数化 `keyAlias` / `preferencesName`） |
| androidMain | `util` | `LocaleController.kt`、`LocaleHelper.kt` |
| androidMain | `utils` | `PlatformDefaultLogBackend.kt` |
| androidMain | `platform` | `AndroidPlatformPaths.kt`、`AndroidKeyValueStoreFactory.kt`、`AndroidPlatformAssets.kt`、`AndroidPlatformLifecycleBridge.kt`、`AndroidPlatformLocaleController.kt`、`PlatformCapabilitiesBaselineAndroid.kt` |
| desktopMain | `desktop` | `MacKeychainSecretStore.kt`（参数化 `service`）、`DesktopAppPaths.kt`、`nativebridge/NativeDylibLoader.kt` |
| desktopMain | `utils` | `PlatformDefaultLogBackend.kt` |
| desktopMain | `platform` | `DesktopPlatformPaths.kt`、`DesktopKeyValueStoreFactory.kt`、`DesktopPlatformAssets.kt`、`DesktopPlatformLifecycleBridge.kt`、`DesktopPlatformLocaleController.kt`、`PlatformCapabilitiesBaselineDesktop.kt` |

### 相对 `:shared` 原实现的变化

1. **去除 Compose**：`LocalKeyValueStoreFactory`、`LocalPlatformLifecycleBridge`、`LocalAppLocale`、`LocalPlatformLocaleController`、`LocalPlatformCapabilities`、`LocalPlatformServices` 不在本模块；Compose 依赖的 `PlatformWebHost`、`PlatformTerminalSurface`、`PlatformImageCodec`、`PlatformServices` 也不在本模块（见集成清单第 3 节）。
2. **可见性升级为 `public`**（`:shared` 主代码或测试跨模块使用）：`AtomicFileOps.writeAtomically`、`SecretMutationRevision`、`SecretCatalog.builtInProxyStorage`、`AndroidKeystoreSecretStore` 主构造与 `keyResolver` 次构造、`MacKeychainSecretStore` 注入 `SecurityCliRunner` 的主构造、`SecurityCliRunner`、`SecurityCliResult`、`ProcessSecurityCliRunner`、`securityCliQuote`、`NativeDylibLoader`、`normalizedAssetPath`、`validatedLanguageTag`、`Context.safeApplicationContext`、`DesktopKeyValueStoreFactory` 主构造 / `awaitPendingWrites` / `flushPendingWrites` / `sanitizeName`、`DesktopPlatformLocaleController.reload`、`resolveDesktopLocale`。
3. **`InfinityLogger`**：保持 `object InfinityLogger { diagnostic / log / logError }` 调用方式不变，实现改为委托可安装的 `InfinityLogBackend`。未安装时使用 `PlatformDefaultLogBackend`：丢弃诊断与调试日志，错误只输出截断标签与异常类名，不输出消息或堆栈。Deck 专属的 `init(...)`、`prepareDiagnosticExport`、`prepareSessionTraceExport`、`diagnosticSnapshot` 改为 `:shared` 中的同名扩展函数（模板见集成清单）。`app/proguard-rules.pro` 中针对 `InfinityLogger.log(String)` 的 `-assumenosideeffects` 规则仍然有效。
4. **`PlatformCapabilities`**：数据模型及默认值不变；新增 `PlatformCapabilitiesRegistry.register(provider)` / `current()` / `isRegistered` / `resetForTesting()`。未注册时返回 `PlatformCapabilitiesBaseline`，只声明系统事实（Android：触感、动态取色（API 31+）、相机、返回手势；桌面：相机、原生 macOS 窗口、`isDesktop`），不声明任何产品功能，也不依赖 `AppBuildInfo` / `DistributionCapabilities`。`defaultPlatformCapabilities()` 仍是 `:shared` 的 `expect`。
5. **`DesktopAppPaths`**：新增 `DEFAULT_APP_DIRECTORY = "Infinity Deck"`、`forAppDirectory(appDirName)` 与 `forAppDirectory(appDirName, homeDir)`；`default()` 等价于 `forAppDirectory("Infinity Deck")`，路径与原实现完全一致。Infinity Voice 使用 `DesktopAppPaths.forAppDirectory("InfinityVoice")`，数据、日志、缓存都与 Deck 隔离。目录名必须为单级目录名。
6. **`AndroidPlatformPaths`**：新增 `recordingSubdirectory` 参数，消除对 `RecordingStorageNames` 的编译依赖。**默认值为 `"recording-sessions"`**（`DEFAULT_RECORDING_SUBDIRECTORY`，与 Deck `RecordingStorageNames.ANDROID_SESSIONS_DIRECTORY` 相同）。任务书建议的默认值 `"recordings"` 会把 Deck 现有录音目录改到别处，因此未采用；Infinity Voice 需显式传入 `AndroidPlatformPaths(context, recordingSubdirectory = "recordings")`。
7. **`AndroidPlatformLifecycleBridge`**：新增 `notificationChannelId` / `notificationChannelName` 参数，默认 `infinity_platform` / `Infinity Deck`，与原实现一致。独立应用应传入自己的渠道名，避免系统通知设置中出现 Deck 品牌。
8. **`NativeDylibLoader`**：仍通过 `NativeDylibLoader::class.java.getResourceAsStream("/native/macos-arm64/...")` 读取 dylib。桌面应用使用同一类加载器，`:shared` 资源目录中的 dylib 仍可找到；Infinity Voice 需在自己的资源中提供所需 dylib。

### 测试

- `src/desktopTest`（JUnit 5）：`DesktopKeyValueStoreTest`（不含依赖 Deck 主题的用例）、`DesktopPlatformAssetsTest`、`PlatformFormattersAndMimeTest`、`MacKeychainSecretStoreServiceIsolationTest`、`MacKeychainSecretStoreCacheTest`，以及新增的 `DesktopAppPathsIsolationTest`、`PlatformCapabilitiesRegistryTest`、`InfinityLoggerBackendTest`。
- `src/androidHostTest`（Robolectric，`robolectric.properties` 固定 `sdk=34`）：`AesGcmSecretCodecTest`、`SecretStoreTest`、`LocaleControllerTest`、`SecretMutationRevisionTest`，以及新增的 `AndroidPlatformPathsTest`。
- 运行入口：`:core-platform:desktopTest`、`:core-platform:testAndroidHostTest`。

## 集成清单（主控执行）

`integration/shared/` 下的 `*.kt.txt` 是 `:shared` 侧的完整替换或新增文件。复制到 `native-ui/shared/` 下的同一相对路径，并去掉 `.txt` 后缀。

### 1. Gradle

- `native-ui/settings.gradle.kts`：在 `include(":core-backup-crypto")` 之后加一行 `include(":core-platform")`。
- `native-ui/shared/build.gradle.kts`：在 `jvmSharedMain.dependencies { api(project(":core-backup-crypto")) ...` 之后加一行 `api(project(":core-platform"))`。必须用 `api`，因为 `:shared` 的公开 API 暴露 `SecretStore`、`KeyValueStore`、`PlatformPaths` 等类型，`:app` / `:desktopApp` 需要通过传递依赖看到它们。
- `:shared` 保留 `lifecycle-process`、`core-ktx`、`appcompat`，因为它的其它代码仍在使用。

### 2. 从 `:shared` 删除的生产文件（路径均以 `native-ui/shared/src/` 开头）

```
jvmSharedMain/kotlin/com/promenar/infinity/utils/AtomicFileOps.kt
jvmSharedMain/kotlin/com/promenar/infinity/utils/InfinityLogger.kt
jvmSharedMain/kotlin/com/promenar/infinity/infra/util/Sha256Utils.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/security/SecretStore.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/security/AesGcmSecretCodec.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/security/SecretMutationRevision.kt
jvmSharedMain/kotlin/com/promenar/infinity/data/security/SecretCatalog.kt
jvmSharedMain/kotlin/com/promenar/infinity/util/LocaleStore.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformPaths.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformPreferences.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformAssets.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformLifecycleBridge.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformLocaleController.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformFormatters.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/MimeTypes.kt
androidMain/kotlin/com/promenar/infinity/data/security/AndroidKeystoreSecretStore.kt
androidMain/kotlin/com/promenar/infinity/util/LocaleController.kt
androidMain/kotlin/com/promenar/infinity/util/LocaleHelper.kt
androidMain/kotlin/com/promenar/infinity/utils/InfinityLogger.kt
androidMain/kotlin/com/promenar/infinity/platform/AndroidPlatformPaths.kt
androidMain/kotlin/com/promenar/infinity/platform/AndroidKeyValueStoreFactory.kt
androidMain/kotlin/com/promenar/infinity/platform/AndroidPlatformAssets.kt
androidMain/kotlin/com/promenar/infinity/platform/AndroidPlatformLifecycleBridge.kt
androidMain/kotlin/com/promenar/infinity/platform/AndroidPlatformLocaleController.kt
desktopMain/kotlin/com/promenar/infinity/desktop/MacKeychainSecretStore.kt
desktopMain/kotlin/com/promenar/infinity/desktop/DesktopAppPaths.kt
desktopMain/kotlin/com/promenar/infinity/desktop/nativebridge/NativeDylibLoader.kt
desktopMain/kotlin/com/promenar/infinity/utils/InfinityLogger.kt
desktopMain/kotlin/com/promenar/infinity/platform/DesktopPlatformPaths.kt
desktopMain/kotlin/com/promenar/infinity/platform/DesktopKeyValueStoreFactory.kt
desktopMain/kotlin/com/promenar/infinity/platform/DesktopPlatformAssets.kt
desktopMain/kotlin/com/promenar/infinity/platform/DesktopPlatformLifecycleBridge.kt
desktopMain/kotlin/com/promenar/infinity/platform/DesktopPlatformLocaleController.kt
```

> [!WARNING]
> `:shared` 的 Android 与桌面日志文件必须改名（见第 3 节），不能继续叫 `utils/InfinityLogger.kt`。原因是新文件含顶层扩展函数，同名文件会生成 `com.promenar.infinity.utils.InfinityLoggerKt` 门面类。本模块的 `InfinityLogger.kt` 已刻意不含顶层函数，但两个模块中同包同名的文件门面类仍有冲突风险。

### 3. 在 `:shared` 中替换或新增的文件（模板在 `integration/shared/src/`）

| `:shared` 目标路径（`native-ui/shared/src/` 下） | 动作 | 内容 |
| --- | --- | --- |
| `jvmSharedMain/.../platform/PlatformCompositionLocals.kt` | 新增 | `LocalKeyValueStoreFactory`、`LocalPlatformLifecycleBridge`、`LocalAppLocale`、`LocalPlatformLocaleController`，原样迁出 |
| `jvmSharedMain/.../platform/PlatformCapabilities.kt` | 整体替换 | 只保留 `expect fun defaultPlatformCapabilities()`、`LocalPlatformCapabilities`，新增 `installDeckPlatformCapabilities()`；`PlatformCapabilitiesAndroid.kt` / `PlatformCapabilitiesDesktop.kt` 的 actual **不改** |
| `jvmSharedMain/.../platform/PlatformSubsystemHosts.kt` | 整体替换 | 删除已迁入的 Shell / Audio / PDF 契约与 `import java.io.File`；保留 `PlatformWebHost`、`PlatformTerminalSurface`、`PlatformImageCodec`、`PlatformServices`、`LocalPlatformServices` |
| `jvmSharedMain/.../utils/DeckLogging.kt` | 新增 | `sanitizeDiagnosticFields`（原样迁出）+ `internal expect fun installDeckLogBackend()` |
| `androidMain/.../utils/DeckInfinityLogBackendAndroid.kt` | 新增（替代已删除的 `InfinityLogger.kt`） | `DeckAndroidLogBackend`（原 actual 逻辑原样迁出）+ `installDeckLogBackend` actual + 扩展 `InfinityLogger.init(context)` / `prepareDiagnosticExport` / `prepareSessionTraceExport` |
| `desktopMain/.../utils/DeckInfinityLogBackendDesktop.kt` | 新增（替代已删除的 `InfinityLogger.kt`） | `DeckDesktopLogBackend`（原 actual 逻辑与 128 条环形诊断原样迁出）+ `installDeckLogBackend` actual + 扩展 `InfinityLogger.init(logDir)` / `diagnosticSnapshot()` |
| `desktopTest/.../platform/ThemePreferenceSnapshotDesktopTest.kt` | 新增 | 从 `DesktopKeyValueStoreTest` 拆出的、依赖 `ThemePreferenceStore` 的用例 |

明确留在 `:shared`、待 `:core-design` 迁出的 Compose / Activity 文件（已核对 import）：
`PlatformUiEffects.kt` / `PlatformUiEffectsAndroid.kt` / `PlatformUiEffectsDesktop.kt`（Compose `Modifier`、`DialogProperties`、`PlatformHaptics`、`LocalPlatformHaptics`、`PlatformRuntimeShader`）、`PlatformFormattersCompose.kt` / `PlatformFormattersComposeAndroid.kt` / `PlatformFormattersComposeDesktop.kt`（`@Composable`、`LocalConfiguration`、`rememberAppDisplayLocale`）、`PlatformUiActions.kt`（`LocalPlatformUiActions`）/ `AndroidPlatformUiActions.kt`（`ComponentActivity`、`ActivityResult`、`FileProvider`）/ `DesktopPlatformUiActions.kt`（随 `PlatformUiActions` 接口一起保留）、`PlatformCapabilitiesAndroid.kt` / `PlatformCapabilitiesDesktop.kt`（依赖 `AppBuildInfo` / `DistributionCapabilities`），以及第 3 节替换后的 `PlatformCapabilities.kt`、`PlatformSubsystemHosts.kt`。

### 4. `:shared` 行级改动

| 文件（`native-ui/shared/src/` 下） | 改动 |
| --- | --- |
| `jvmSharedMain/.../startup/diagnostics/AppDiagnostics.kt` | `fun initialize(filesDir: File) {` 的第一条语句加 `installDeckLogBackend()`，并加 `import com.promenar.infinity.utils.installDeckLogBackend`。这样任何初始化诊断目录的路径（应用启动、`UnifiedDiagnosticRecorderTest`、`LlmDiagnosticIntegrationTest`、`StoryRoomOrchestratorTest` 等宿主测试）都接入 Deck 后端，与迁移前 `InfinityLogger.diagnostic → AppDiagnostics.record` 的行为一致 |
| `androidMain/.../InfinityApplication.kt` | 加 `import com.promenar.infinity.utils.init`（第 3199 行全限定调用 `com.promenar.infinity.utils.InfinityLogger.init(this)` 需要它）和 `import com.promenar.infinity.platform.installDeckPlatformCapabilities`；在 `onCreate()` 的 `super.onCreate()`（第 3176 行）之后加 `installDeckPlatformCapabilities()`。建议同一位置再加 `com.promenar.infinity.utils.InfinityLogger.install(com.promenar.infinity.utils.DeckAndroidLogBackend)`，让第 3198 行之前的调试日志保持迁移前的输出 |
| `androidMain/.../ui/developer/DeveloperScreenAndroid.kt` | 加 `import com.promenar.infinity.utils.prepareDiagnosticExport` 与 `import com.promenar.infinity.utils.prepareSessionTraceExport`（第 106、123 行调用） |
| `androidMain/.../ui/hub/UserSettingsHomeScreenAndroid.kt` | 加 `import com.promenar.infinity.utils.prepareDiagnosticExport`（第 106 行调用） |
| `desktopMain/.../desktop/DesktopAppGraph.kt` | 加 `import com.promenar.infinity.utils.init`、`import com.promenar.infinity.utils.DeckDesktopLogBackend`、`import com.promenar.infinity.platform.installDeckPlatformCapabilities`；在第 1004 行 `if (!ephemeral) InfinityLogger.init(paths.logsDir)` 之前加 `DeckDesktopLogBackend.ensureInstalled()` 与 `installDeckPlatformCapabilities()`。临时图不调用 `init`，`DesktopWave2S2Test` 仍需环形诊断，因此要无条件安装 |
| `desktopTest/.../desktop/DesktopFoundationTest.kt` | 加 `import com.promenar.infinity.utils.init` 与 `import com.promenar.infinity.utils.diagnosticSnapshot` |
| `desktopTest/.../desktop/DesktopTheaterEngineTest.kt` | 加 `import com.promenar.infinity.utils.init` |
| `desktopTest/.../desktop/DesktopWave2S2Test.kt` | 加 `import com.promenar.infinity.utils.diagnosticSnapshot` |
| `androidHostTest/.../ReleaseLoggingSourceContractTest.kt` | `androidLoggerSource` 改为 `shared/src/androidMain/kotlin/com/promenar/infinity/utils/DeckInfinityLogBackendAndroid.kt`，桌面路径改为 `.../desktopMain/.../utils/DeckInfinityLogBackendDesktop.kt`。模板保留了被断言的 `fun log(message: String) {\n        if (!com.promenar.infinity.BuildConfig.DEBUG) return`、`fun logError(...) {\n        AppDiagnostics.recordError(tag, throwable)\n        if (...) return` 与 `= AppDiagnostics.record(event, fields)` 原文 |
| `androidHostTest/.../data/backup/BackupPreferenceInventoryTest.kt` | 提示项 `platform/AndroidPlatformLocaleController.kt#prefs` 与 `util/LocaleHelper.kt#prefs` 对应的源码已不在 `:shared` 扫描范围内。若要保留对 `infinity_settings.language` 的覆盖，可在 `SharedSourceTrees.sharedKotlinRoots` 中追加 `core-platform/src/$it/kotlin`；追加后，`ReleaseLoggingSourceContractTest` 的允许列表要加入本模块两个 `utils/PlatformDefaultLogBackend.kt`（它们直接调用 `Log.e` / `System.err`，且只输出标签与异常类名） |

### 5. 从 `:shared` 删除的重复测试（已迁入本模块）

```
desktopTest/kotlin/com/promenar/infinity/platform/DesktopKeyValueStoreTest.kt        （主题用例改由第 3 节 ThemePreferenceSnapshotDesktopTest 承接）
desktopTest/kotlin/com/promenar/infinity/platform/DesktopPlatformAssetsTest.kt
desktopTest/kotlin/com/promenar/infinity/platform/PlatformFormattersAndMimeTest.kt
desktopTest/kotlin/com/promenar/infinity/data/security/MacKeychainSecretStoreServiceIsolationTest.kt
desktopTest/kotlin/com/promenar/infinity/desktop/MacKeychainSecretStoreCacheTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/security/AesGcmSecretCodecTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/security/SecretStoreTest.kt
androidHostTest/kotlin/com/promenar/infinity/util/LocaleControllerTest.kt
androidHostTest/kotlin/com/promenar/infinity/data/keychain/SecretMutationRevisionTest.kt
```

保留在 `:shared` 的相关测试：`PlatformCapabilitiesTest`（依赖 `AppBuildInfo`）、`DesktopPlatformServicesTest`、`DesktopLocaleAndMcpTest`、`InfinityLoggerDiagnosticTest`（`sanitizeDiagnosticFields` 仍在 `:shared`）。它们使用的符号已全部改为 `public`，无需修改。

### 6. 集成后验证建议（主控）

1. 静态检查：`rg -n "^import" native-ui/core-platform/src` 中不应出现 `:shared` 专属包（`distribution`、`startup`、`ui`、`recording` 等）。
2. `:core-platform:desktopTest`、`:core-platform:testAndroidHostTest`。
3. `:shared:compileAndroidMain`、`:app:compileSideloadDebugKotlin`、`:desktopApp` 编译，用于核验门面类无重名、`expect` / `actual` 配对与扩展函数 import。
4. 受影响的 `:shared` 定向测试：`DesktopFoundationTest`、`DesktopWave2S2Test`、`UnifiedDiagnosticRecorderTest`、`LlmDiagnosticIntegrationTest`、`ReleaseLoggingSourceContractTest`、`BackupPreferenceInventoryTest`、`PlatformCapabilitiesTest`、`DesktopPlatformServicesTest`、`DesktopLocaleAndMcpTest`。
