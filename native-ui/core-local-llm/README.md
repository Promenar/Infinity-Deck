# `:core-local-llm` 端侧 `llama.cpp` 推理、模型下载与签名推荐目录内核

零 Compose、零 Room、零 Ktor、零 `:shared` 反向依赖的 KMP 模块（`android` + `jvm("desktop")`，共享层为 `jvmShared`），仅依赖 `:core-platform`、`kotlinx-coroutines`、`kotlinx-serialization-json` 与 `okhttp3`，由 **Infinity Deck**（`:shared` / `:app`）与独立录音应用 **Infinity Voice**（`:voice-shared` / `:voice-android`）共同复用。

---

## 1. 模块边界与架构设计

### 1.1 JNI 符号兼容与 C++ 单源化
- `com.promenar.infinity.data.local.inference.LlamaContext` 的包名、类名及全部 16 个 `private external fun` 签名**一字未改**，与 `src/native/llama/native-lib.cpp` 中的 `Java_com_promenar_infinity_data_local_inference_LlamaContext_*`（含 Companion 方法 `_00024Companion_*`）严格逐字符对应。
- 单源 C++ 与桌面端 Metal CMake 统一收敛在 `src/native/llama/`：
  - `src/native/llama/native-lib.cpp`：包含 `#if INFINITY_ENABLE_MTMD` 编译开关，关闭 `INFINITY_ENABLE_MTMD` 时零 `libmtmd` 头文件与符号依赖，视觉相关 JNI 入口安全返回 `JNI_FALSE` / `-1`；
  - `src/native/llama/CMakeLists.txt`：声明 `option(INFINITY_ENABLE_MTMD "Enable libmtmd vision projector" ON)`，固定 `llama.cpp` b12076（`36ee3caf7aa2dcb0210bedab1b61ee9f269765d3`）；
  - `build.gradle.kts` 内置配置缓存安全的 `BuildMacLlamaDylib` 任务（`buildMacLlamaDylib`），默认以 `-DINFINITY_ENABLE_MTMD=ON` 构建并 ad-hoc 签名 `build/generated/macosNative/native/macos-arm64/libinfinity_llama.dylib`，打入 `desktopJar`。
- 桌面端原生库加载顺序（`LlamaDylibLoader` → `LocalNativeLibraryLoader`）：
  1. `-Dinfinity.macos.llamaNativeDir=<目录>`（`:core-local-llm:desktopTest` 由 `CommandLineArgumentProvider` 自动注入）；
  2. `-Dinfinity.macos.nativeDir=<目录>`（当宿主目录内存在 `libinfinity_llama.dylib` 时由 `:core-platform` 的 `NativeDylibLoader` 直接加载）；
  3. classpath 资源 `/native/macos-arm64/libinfinity_llama.dylib`（由 `NativeDylibLoader` 按 SHA-256 原子解压到进程临时目录后加载）。

### 1.2 宿主解耦接缝
| 原耦合点 | `:core-local-llm` 解耦设计 | Infinity Deck 集成方式 | Infinity Voice 使用方式 |
| --- | --- | --- | --- |
| `LocalInferenceRuntimeGateAndroid` → `AppBuildInfo` | `LocalInferenceRuntimeGate.registerHostBuildAvailability(provider)` + 自动回落 `PlatformCapabilitiesRegistry.current().supportsLocalGgufInference` + `Process.is64Bit()` | `installDeckLocalLlmHooks()` 注册 `{ AppBuildInfo.localInferenceAvailable }` | 注册自身构建开关或直接用 `LocalInferenceRuntimeGate.enabled()` |
| `LocalModelStorage` → `LocalModelOverride` | 抽取最小接口 `LocalModelProjectorOverride { val mmprojFileName: String? }` 与 `LocalModelStorage.MMPROJ_DISABLED` | `LocalModelOverride` 实现 `LocalModelProjectorOverride`（`Map` 协变，既有构造点零改动） | 默认 `{ emptyMap() }`，无需聊天覆写表 |
| `LocalInferenceEngine` / `LocalChatTemplateReasoningDetector` → `LocalReasoningProfile` | 5 个纯模型类型（`ReasoningEffort`、`ReasoningDialect`、`ReasoningSupport`、`LocalReasoningTemplateKind`、`LocalReasoningProfile`）与 `ModelWorkload` 原包名迁入本模块，零 `ProtocolType`/`ModelInfo` 引入 | 从 `:shared` 删除重复枚举/数据类声明，所有调用点零改 import | 直接消费 `LocalInferenceEngine` |
| `LocalInferenceEngineAndroid` / `RecordingModelInstallerAndroid` → `RecordingHardwareAdvisor` | `LocalPlatformInferenceAndroid.kt` 直接经 `ActivityManager.MemoryInfo` 提供 `readAndroidTotalRamBytes` 与 `recommendedAndroidLocalContextSize` | 保持原工厂签名 `LocalInferenceEngine(context)` / `RecordingModelInstaller(context, scope)` | 直接调用同签名 Android 工厂 |
| `ModelDownloader` → `BuiltInProxyRouting` | 默认直连 `OkHttpClient`；支持全局 `ModelDownloader.registerDefaultClientDecorator(...)` 钩子与实例级 `clientProvider: () -> OkHttpClient` | `installDeckLocalLlmHooks()` 注册 `applyOptionalBuiltInProxy` 钩子 + 保留 `Companion` 兼容扩展 | 默认直连或注入自定义 `clientProvider` |
| `CatalogEnvelopeVerifier` → `PublishedModelCatalog` | 原生完成 ECDSA P-256 验签、SHA-256 核对、schema v3 结构校验与 `localRecommendations` 提取；支持 `registerDefaultPayloadParser` | 注册 `PublishedModelCatalog::fromJson` + `val VerifiedCatalog.catalog` 扩展属性 | 直接消费 `VerifiedCatalog.localRecommendations` |
| `RecordingModelInstaller` → `ModelCatalogRuntime` & `models-dev.normalized.json` | 内置唯一资产 `local-model-recommendations.json` 与独立 `LocalModelRecommendationLoader`；`start(..., includeProjector = false)` 强制绝不下载 `mmproj` | 注册 `ModelCatalogRuntime::localRecommendations` 透出热更新清单 | 独立读取 `LocalModelRecommendationLoader` 并以 `includeProjector = false` 下载录音整理模型 |

---

## 2. 模块文件清单

| 源集 / 目录 | 路径 | 说明 |
| --- | --- | --- |
| 构建脚本 | `build.gradle.kts` | KMP + AGP KMP Library + Serialization + `BuildMacLlamaDylib` + `syncDesktopLocalLlmAssets` |
| 单源 C++ / CMake | `src/native/llama/native-lib.cpp` | Android / macOS 共用 `llama.cpp` JNI 桥接（含 `#if INFINITY_ENABLE_MTMD`） |
| 单源 C++ / CMake | `src/native/llama/CMakeLists.txt` | macOS Apple Silicon Metal 构建配置（含 `INFINITY_ENABLE_MTMD` 选项） |
| 内置目录资产 | `src/androidMain/assets/model-catalog/local-model-recommendations.json` | 本地推荐模型目录唯一物理真源 |
| `jvmSharedMain` | `data/model/catalog/ModelWorkload.kt` | 纯负载类型枚举 |
| `jvmSharedMain` | `data/model/catalog/LocalModelRecommendation.kt` | 推荐目录模型、平台/用途过滤与 `mergeLocalRecommendations` |
| `jvmSharedMain` | `data/model/catalog/LocalModelRecommendationLoader.kt` | 零 `models-dev.normalized.json` 依赖的独立目录加载器与运行时提供器注册表 |
| `jvmSharedMain` | `data/model/catalog/CatalogEnvelopeVerifier.kt` | ECDSA P-256 信封验签、摘要校验、`catalogPublicKeys()`、`readCatalogLimited()` |
| `jvmSharedMain` | `data/model/catalog/ModelCatalogCache.kt` | 原子指针提交、防回放与高水位自愈的签名目录缓存 |
| `jvmSharedMain` | `data/model/params/LocalReasoningTypes.kt` | `ReasoningEffort`、`ReasoningDialect`、`ReasoningSupport`、`LocalReasoningTemplateKind`、`LocalReasoningProfile` |
| `jvmSharedMain` | `data/local/inference/GgufParser.kt` | GGUF v1–v3 元数据与视觉投影器头解析 |
| `jvmSharedMain` | `data/local/inference/InferenceBackend.kt` | 推理后端契约、`BackendType`、`LoadConfig`、`GenerateConfig` |
| `jvmSharedMain` | `data/local/inference/LlamaContext.kt` | JNI 包装（包名、类名与全部 `external fun` 签名完全不变） |
| `jvmSharedMain` | `data/local/inference/LlamaCppBackend.kt` | `LlamaContext` 后端实现 |
| `jvmSharedMain` | `data/local/inference/Utf8TokenBuffer.kt` | 跨 token 边界增量 UTF-8 解码缓冲 |
| `jvmSharedMain` | `data/local/inference/StoredModel.kt` | `StoredModel`、`StoredProjector` |
| `jvmSharedMain` | `data/local/inference/LocalModelStorage.kt` | 单文件与多分片 GGUF 目录管理、原子导入与投影器配对 |
| `jvmSharedMain` | `data/local/inference/LocalIdleUnloadTimeout.kt` | 空闲自动卸载档位 |
| `jvmSharedMain` | `data/local/inference/LocalInferenceDispatcher.kt` | 低优先级守护推理线程池 |
| `jvmSharedMain` | `data/local/inference/LocalInferenceRuntimeGate.kt` | 构建与运行时能力门控 |
| `jvmSharedMain` | `data/local/inference/LocalPlatformInference.kt` | `LocalHardwareSnapshot`、`LocalNativeLibraryLoader`、`LocalHardwareProfile` |
| `jvmSharedMain` | `data/local/inference/LocalModelSlotStore.kt` | 三槽位持久化与启动恢复 |
| `jvmSharedMain` | `data/local/inference/LocalModelRevision.kt` | `RecordingModelPackage`、`LocalModelRevision`、`LocalModelRevisionStore` |
| `jvmSharedMain` | `data/local/inference/LocalChatTemplateReasoningDetector.kt` | 聊天模板思考能力自省 |
| `jvmSharedMain` | `data/local/inference/LocalInferenceEngine.kt` | 三槽位生命周期、互斥并发与空闲卸载引擎 |
| `jvmSharedMain` | `data/local/inference/ModelDownloader.kt` | 断点续传、镜像回退与可插拔 HTTP 客户端下载器 |
| `jvmSharedMain` | `data/local/inference/RecordingModelInstaller.kt` | 推荐模型与可选投影器下载协调器 |
| `androidMain` | `data/local/inference/{GpuDetector,LocalInferenceRuntimeGateAndroid,LocalPlatformInferenceAndroid,LocalInferenceEngineAndroid,RecordingModelInstallerAndroid}.kt` | Android 原生库加载、内存上下文预算、偏好与安装器工厂 |
| `androidMain` | `data/model/catalog/LocalModelRecommendationLoaderAndroid.kt` | `Context` 便捷加载扩展 |
| `desktopMain` | `desktop/nativebridge/LlamaDylibLoader.kt` | `libinfinity_llama.dylib` 三级加载器 |
| `desktopMain` | `data/local/inference/{LocalPlatformInferenceDesktop,LocalInferenceRuntimeGateDesktop,LocalInferenceEngineDesktop}.kt` | Apple Silicon 硬件探测、门控与引擎工厂 |

保留在 `:shared` 的聊天与宿主桥接文件（不迁入本模块）：
- `LocalSessionModelBridge.kt`（`jvmSharedMain` / `androidMain` / `desktopMain`）
- `LocalModelOverrideStore.kt`（`jvmSharedMain`，按模板补充 `: LocalModelProjectorOverride`）
- `LocalMultimodalImageCodec.kt`（`jvmSharedMain` / `androidMain` / `desktopMain`）
- `ModelStorageManager.kt`（`androidMain`，依赖 `InfinityApplication`）
- `BundledModelCatalog.kt` / `BundledModelCatalogAndroid.kt` / `ModelMetadata.kt` / `PublishedModelCatalog.kt` / `ModelCatalogUpdater.kt`

---

## 3. 主控集成清单（挂载、清理与 CMake 引用）

**挂载与重复文件删除须在同一提交内完成**，避免同包同名公开声明冲突与 Android `assets/model-catalog/local-model-recommendations.json` 重复合并报错。

### 3.1 Gradle 挂载

1. `native-ui/settings.gradle.kts` 增加：
   ```kotlin
   include(":core-local-llm")
   ```
2. `native-ui/shared/build.gradle.kts` 的 `jvmSharedMain.dependencies` 增加（用 `api`，向 `:app` 与 `:desktopApp` 透出 `SlotState`、`StoredModel`、`LocalInferenceEngine`、`LocalModelRecommendation`、`CatalogEnvelopeVerifier` 等公开类型）：
   ```kotlin
   api(project(":core-local-llm"))
   ```
3. `native-ui/shared/build.gradle.kts` 移除已迁入 `:core-local-llm` 的桌面端 `llama.cpp` 编译任务：
   - 删除 `abstract class BuildMacLlamaDylib : DefaultTask() { ... }`（第 89–228 行）；
   - 删除 `val macLlamaAndroidSdkDir = ...` 与 `val buildMacLlamaDylib = tasks.register<BuildMacLlamaDylib>("buildMacLlamaDylib") { ... }`（第 285–308 行）；
   - 将 `val buildMacNativeDylibs` 的 `dependsOn(...)` 中移除 `buildMacLlamaDylib`（其余 `buildMacChromeDylib`、`buildMacPtyDylib`、`buildMacCameraDylib`、`buildMacAudioDylib` 保留不变）。

### 3.2 `:app` Android CMake 单源引用（及未来 `:voice-android` 纯文本 SO 编译说明）

1. 删除 `native-ui/app/src/main/cpp/native-lib.cpp`，并将 `native-ui/app/src/main/cpp/CMakeLists.txt` 第 88 行改为直接引用 `:core-local-llm` 的单源 C++ 文件：
   ```cmake
   add_library(infinity_llama SHARED
       ../../../../core-local-llm/src/native/llama/native-lib.cpp
   )
   ```
   （`native-ui/app/src/main/cpp` 向上 4 层即 `native-ui/`，路径指向 `native-ui/core-local-llm/src/native/llama/native-lib.cpp`；Deck 保持默认 `INFINITY_ENABLE_MTMD=ON`，16KB 页对齐标志保持不变。）

2. **未来 `:voice-android` 编译纯文本 `libinfinity_llama.so`（不编译 `libmtmd` 视觉投影库）**：
   - 在 `voice-android/build.gradle.kts` 的 `defaultConfig.externalNativeBuild.cmake` 中传入：
     ```kotlin
     arguments(
         "-DANDROID_STL=c++_shared",
         "-DINFINITY_ENABLE_LOCAL_INFERENCE=ON",
         "-DINFINITY_ENABLE_MTMD=OFF",
     )
     ```
   - `voice-android/src/main/cpp/CMakeLists.txt` 同样引用 `../../../../core-local-llm/src/native/llama/native-lib.cpp`（不编译 `workspace-file-identity.cpp` 与 `termux.c`）；当 `INFINITY_ENABLE_MTMD=OFF` 时，`LLAMA_BUILD_MTMD` 为 `OFF`，不编译/不链接 `mtmd` 目标，也不包含 `mtmd.h`，显著缩减 APK 原生库体积与编译耗时。

### 3.3 从 `:shared` 删除的已迁移文件与资产

生产源码与资产：
```text
native-ui/shared/src/desktopMain/native/macllama/CMakeLists.txt
native-ui/shared/src/androidMain/assets/model-catalog/local-model-recommendations.json
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/GgufParser.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/InferenceBackend.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LlamaContext.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LlamaCppBackend.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/Utf8TokenBuffer.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/StoredModel.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalModelStorage.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalIdleUnloadTimeout.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceDispatcher.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceRuntimeGate.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalPlatformInference.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalModelSlotStore.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalModelRevision.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalChatTemplateReasoningDetector.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceEngine.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/ModelDownloader.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/RecordingModelInstaller.kt
native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/local/inference/GpuDetector.kt
native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceEngineAndroid.kt
native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceRuntimeGateAndroid.kt
native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/local/inference/LocalPlatformInferenceAndroid.kt
native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/local/inference/RecordingModelInstallerAndroid.kt
native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceEngineDesktop.kt
native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceRuntimeGateDesktop.kt
native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/data/local/inference/LocalPlatformInferenceDesktop.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/catalog/LocalModelRecommendation.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/catalog/CatalogEnvelopeVerifier.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/catalog/ModelCatalogCache.kt
```

从 `:shared` 删除的重复单元测试（已迁入 `:core-local-llm`）：
```text
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/GgufParserTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/Utf8TokenBufferTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/LlamaContextMultimodalContractTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceGpuSmoothnessTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceIdleUnloadTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceRuntimeGateTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/LocalModelSlotStoreTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/LocalProjectorStorageTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/ModelDownloaderTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/local/inference/RecordingModelInstallerFallbackTest.kt
native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/data/local/inference/LocalInferenceRuntimeGateDesktopTest.kt
native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/data/local/inference/LocalModelStorageShardTest.kt
native-ui/shared/src/desktopTest/kotlin/com/promenar/infinity/desktop/nativebridge/MacLlamaBuildContractTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/model/catalog/LocalModelRecommendationCatalogTest.kt  （用模板 LocalModelRecommendationCatalogRuntimeTest.kt.txt 替换，保留 ModelCatalogRuntime 热更新用例与 localRecommendationFixture）
```

保留在 `:shared` 的聊天相关单测（无需删除）：
- `LocalInferenceEngineConcurrencyTest.kt`（测试 `LocalGenerationProviderFactory` / `LlmProvider`）
- `LocalModelOverrideStoreTest.kt`
- `LocalMultimodalImageCodecAndroidTest.kt` / `LocalMultimodalImageCodecTest.kt`
- `LocalReasoningIntrospectionAndProtocolTest.kt`（测试 `LocalProtocol`）
- `LocalSessionModelBridgeTest.kt`
- `ModelDownloadAndCatalogClientProviderTest.kt`（测试 `:shared` 的 `PagesCatalogTransport` 与 `ModelCatalogUpdater`）
- `ModelCatalogUpdateTest.kt`

### 3.4 `:shared` 最小桥接与瘦身说明（模板位于 `integration/shared/`）

1. **新增 `DeckLocalLlmHooks.kt`**：
   将 `integration/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/DeckLocalLlmHooks.kt.txt` 复制为 `native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/DeckLocalLlmHooks.kt`，并在两处启动入口调用 `installDeckLocalLlmHooks()`：
   - `native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/InfinityApplication.kt`：`onCreate()` 中紧接 `installDeckPlatformCapabilities()` 之后调用 `com.promenar.infinity.data.local.inference.installDeckLocalLlmHooks()`；
   - `native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopAppGraph.kt`：初始化块中紧接 `installDeckPlatformCapabilities()` 之后调用 `com.promenar.infinity.data.local.inference.installDeckLocalLlmHooks()`。

2. **替换 `LocalModelOverrideStore.kt`**：
   用 `integration/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LocalModelOverrideStore.kt.txt` 替换 `:shared` 同路径文件（仅令 `LocalModelOverride` 实现 `LocalModelProjectorOverride`，`InfinityApplication.kt` 与 `DesktopAppGraph.kt` 的 `LocalModelStorage(...)` 调用零改动）。

3. **补充 `VerifiedCatalog.catalog` 扩展**：
   将 `integration/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/model/catalog/PublishedModelCatalogExt.kt.txt` 复制为 `PublishedModelCatalogExt.kt`（或追加到 `PublishedModelCatalog.kt` 末尾），并删除 `ModelCatalogUpdater.kt` 末尾已迁入本模块的 `internal fun catalogPublicKeys()` 与 `internal fun readCatalogLimited(...)`。

4. **删除 `:shared` 中已上移到 `:core-local-llm` 的 6 个纯枚举/数据类重复定义**：
   - `shared/src/jvmSharedMain/.../data/model/catalog/ModelMetadata.kt`：删除第 11–21 行的 `enum class ModelWorkload { ... }`；
   - `shared/src/jvmSharedMain/.../data/model/params/SamplingParameters.kt`：删除第 4–19 行的 `enum class ReasoningEffort(...) { ... }`（保留 `enum class SamplingParam`）；
   - `shared/src/jvmSharedMain/.../data/model/params/ModelParameterProfile.kt`：删除第 6–50 行的 `enum class ReasoningDialect` 与 `data class ReasoningSupport`；
   - `shared/src/jvmSharedMain/.../data/model/params/ModelReasoningConfig.kt`：删除第 59–65 行的 `enum class LocalReasoningTemplateKind` 与 `data class LocalReasoningProfile`。

5. **更新 `BundledModelCatalog.kt` 读取本地推荐目录入口**：
   - `BundledModelCatalog.Companion.load(assets: PlatformAssets)` 第 52–57 行改为 `val recommendations = LocalModelRecommendationLoader.loadOrEmpty(assets)`（使桌面端在 `local-model-recommendations.json` 迁出 `:shared` 后自动回退读取 `:core-local-llm` classpath 资源）；
   - `ModelCatalogRuntime.mergeLocalRecommendations(published, bundled)` 可直接委托顶层 `com.promenar.infinity.data.model.catalog.mergeLocalRecommendations(published, bundled)`。

6. **替换 `:shared` 目录热更新单测夹具并同步 Python 目录脚本路径**：
   - 用 `integration/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/model/catalog/LocalModelRecommendationCatalogRuntimeTest.kt.txt` 替换原 `LocalModelRecommendationCatalogTest.kt`；
   - `scripts/tests/test_published_model_catalog.py` 第 20–22 行的 `BUNDLED_LOCAL_RECOMMENDATIONS` 路径从 `native-ui/shared/src/androidMain/assets/model-catalog/local-model-recommendations.json` 更新为 `native-ui/core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json`；
   - 若 `BackupPreferenceInventoryTest` 需要继续扫描 `LocalModelRevision.kt` / `LocalModelSlotStore.kt` 的非备份本机偏好提示项，可在 `SharedSourceTrees.sharedKotlinRoots` 中追加 `core-local-llm/src/$it/kotlin`。

---

## 4. 主控集成后建议验证命令

```bash
cd native-ui
./gradlew :core-local-llm:desktopTest :core-local-llm:testAndroidHostTest
./gradlew :shared:compileAndroidMain :app:compileSideloadDebugKotlin
```
