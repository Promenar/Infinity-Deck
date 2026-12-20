# `:core-recording` 模块说明

零 Compose UI、零 Room 数据库、零 `:shared` 反向引用的跨端录音采集、语音识别、说话人分析、M4A 音频归档与多格式导出核心模块，同时服务 **Infinity Deck**（`:shared` / `:app` / `:desktopApp`）与独立录音应用 **Infinity Voice**（`:voice-shared` / `:voice-android` / `:voice-desktop`）。

---

## 1. 模块边界与构建契约

### 1.1 Gradle 与依赖边界
- 插件：`kotlin.multiplatform`、`android.kmp.library`、`kotlin.serialization`（`KotlinVersion.KOTLIN_2_2`，`-Xexpect-actual-classes`，`compileSdk = 36`，`minSdk = 31`，`namespace = "com.promenar.infinity.core.recording"`，`androidResources { enable = true }`，`withHostTest { isIncludeAndroidResources = true }`，`jvm("desktop")` 与 `jvmShared` 层级模板）。
- ProGuard / R8 消费者规则：通过 `optimization { consumerKeepRules.publish = true; consumerKeepRules.file("consumer-rules.pro") }` 随 AAR 自动向消费方发布 Sherpa-ONNX JNI 与 Commons Compress `ZipExtraField` 保留规则。
- 依赖边界：
  - `jvmSharedMain`：`api(project(":core-platform"))`、`api(project(":core-local-llm"))`、`api(project(":core-export-html"))`、`api(project(":core-doc-text-extract"))`、`api(project(":core-backup-crypto"))`、`api(project(":core-lan-sync"))`、`api(libs.kotlinx.serialization.json)`、`api(libs.kotlinx.coroutines.core)`、`implementation(libs.commons.compress)`。
  - `androidMain`：经配置缓存安全的 `FetchVerifiedFile` 注入 Sherpa-ONNX `v2.0.4` Android AAR（`api(sherpaAndroidFiles)`）与 `implementation(libs.androidx.core.ktx)`。
  - `desktopMain`：经 `FetchVerifiedFile` 注入 Sherpa-ONNX `v2.0.4` JVM 与 macOS arm64 原生 JAR（`api(sherpaDesktopFiles)`）；配置缓存安全的 `CompileMacAudioDylib`（`buildMacAudioDylib`）编译并临时签名 `libmacaudio.dylib`；`syncDesktopRecordingAssets` 将单源资产同步至 `recording-assets/` 并写出 `_recording_asset_index.txt`，由 `:core-platform` 的 `DesktopPlatformAssets` 自动合并。
  - **零 Compose、零 Room、零宿主业务类型与零 `:shared` 反向依赖**。

### 1.2 关键解耦契约
1. **Android 宿主桥（`RecordingAndroidHostBridge` / `RecordingAndroidHostRegistry`）**：
   - 解耦系统级入口（`RecordingService`、`RecordingTileService`、`RecordingLinkActivity`、`RecordingRetryService`）对宿主 `Application` 与界面 `Activity` 的直接引用；`RecordingLinkActivity` 直接继承 `android.app.Activity`，零 `activity-compose` 依赖。
   - 宿主在 `Application.onCreate()` 早期调用 `RecordingAndroidHostRegistry.register(...)` 提供 `controller(context)`、`createLaunchIntent(context, autoStart)` 与 `brandConfig: RecordingBrandConfig`。
2. **跨端回放控制契约（`RecordingUiPlayback`）**：
   - `RecordingPlaybackContracts.kt` 提供零 Compose 依赖的 `public interface RecordingUiPlayback`，统一 Android 与桌面端音频回放状态与倍速控制端口。
3. **跨端对称全格式导出（`AndroidRecordingDocumentExportRenderer` / `DesktopRecordingDocumentExportRenderer`）**：
   - 双端统一基于 `:core-export-html` 的 `RecordingHtmlDocumentBuilder` 构建含离线 KaTeX / Mermaid / ECharts 的独立 HTML，分别通过 Android `ExportWebViewRenderer.renderUnbounded` 与 macOS `DesktopExportSnapshotRenderer.renderUnbounded`（离屏 `WKWebView` + `PDFKit`）输出不限页高长图 PNG 与多页可检索 PDF。
   - `createDesktopRecordingExporter(...)` 结合 `DesktopRecordingM4aStreamEncoder` 与 `DesktopRecordingAudioArchiver`，使 macOS 桌面端完整支持 `MD / TXT / HTML / PDF / PNG / WAV / M4A` 7 种导出格式。
4. **本地推荐模型目录解耦**：
   - `InfinityRecordingRecommendedModelCatalog` 与 `RecordingModel` 默认从 `:core-local-llm` 的 `LocalModelRecommendationLoader.current()` 读取推荐清单；宿主可通过 `LocalModelRecommendationLoader.registerRuntimeProvider` 透出运行时热更新目录。

---

## 2. 单源资产、原生库与系统资源清单

| 类别 | 模块内路径 | 说明 |
| --- | --- | --- |
| ASR / VAD 资产 | `src/androidMain/assets/asr/{bpe.vocab, silero_vad.onnx}` | Android 随 AAR 合并入 APK `assets/asr/`；桌面端同步至 `recording-assets/asr/` |
| 开源许可声明 | `src/androidMain/assets/licenses/{onnxruntime-LICENSE.txt, onnxruntime-ThirdPartyNotices.txt, recording-model-notices.txt, sherpa-onnx-LICENSE.txt, silero-vad-LICENSE.txt}` | 离线推理运行时与语音模型许可证及第三方声明 |
| 汉字拼音词典 | `src/jvmSharedMain/resources/recording/hanzi_pinyin_v1.bin` | 热词同音匹配使用的紧凑二进制拼音表 |
| Android 系统资源 | `src/androidMain/res/{drawable/ic_recording_mic.xml, values/recording_android_system.xml, values-zh-rCN/recording_android_system.xml}` | 前台服务通知、30 分钟续录提醒与快捷设置磁贴的中英双语文案及麦克风矢量图标（`com.promenar.infinity.core.recording.R`） |
| macOS 原生音频桥 | `src/desktopMain/native/macaudio/{MacAudioCapture.m, MacAudioArchive.m, MacAudioPlayback.m}` | Apple Silicon `AVFoundation` / `CoreAudio` / `AudioToolbox` 采集、AAC-LC M4A 编解码与倍速回放 JNI 实现（`libmacaudio.dylib`） |

---

## 3. 文件统计

- **生产 Kotlin 源码（74 个）**：
  - `src/jvmSharedMain/kotlin`：48 个（`contracts/` 6 个、`host/` 3 个、`recording/` 39 个，含 `RecordingPlaybackContracts.kt`）
  - `src/androidMain/kotlin`：16 个（含 `RecordingAndroidHostBridge.kt`）
  - `src/desktopMain/kotlin`：10 个（`MacAudio*Bridge.kt` 3 个、`recording/` 7 个，含 `DesktopRecordingExporter.kt`）
- **macOS Objective-C 原生源码（3 个）**：`MacAudioCapture.m`、`MacAudioArchive.m`、`MacAudioPlayback.m`
- **二进制资产与 Android 资源（11 个）**：`assets/asr/` 2 个、`assets/licenses/` 5 个、`resources/recording/hanzi_pinyin_v1.bin` 1 个、`res/` 3 个
- **单元测试（35 个测试类 + `robolectric.properties`）**：
  - `src/desktopTest/kotlin`：7 个（含 `DesktopRecordingDocumentExportRendererTest.kt`）
  - `src/androidHostTest/kotlin`：28 个
- **保留在 `:shared` 的宿主接线与界面文件**：
  - 宿主网关与运行时接线 6 个（`InfinityRecordingHotwordSourceGateway.kt`、`InfinityRecordingTextProcessingGateway.kt`、`RecordingControllerAndroid.kt`、`RecordingLibraryAndroid.kt`、`DesktopRecordingRuntime.kt`、`DesktopWave4StoryAndRecordingRuntime.kt`）
  - Compose 录音界面源码 17 个及 `composeResources/values*/recording*.xml`
  - 依赖宿主或 UI 的 `androidHostTest` 8 个
