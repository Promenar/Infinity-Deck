# `:feature-recording-ui`

跨端（Android / macOS Desktop）共享离线录音与语音整理 Compose UI 模块。该模块不依赖 `:shared`，可同时被 Infinity Deck（`:shared` → `:app` / `:desktopApp`）与独立版语音应用复用。

## 构建与资源契约

- Android Library Namespace：`com.promenar.infinity.feature.recording.ui`（`compileSdk = 37`，`minSdk = 31`）
- Compose Multiplatform 资源包：`com.promenar.infinity.recording.resources`（`publicResClass = true`）
  - 承载全部 `recording*.xml` 双语字符串（`values/` 与 `values-zh-rCN/` 各 6 个文件）及 `drawable/ic_recording_mic.xml`
- Kotlin 业务包名：保持 `com.promenar.infinity.recording`
- 模块依赖：`:core-recording`、`:core-design`、`:core-export-html`（严禁反向依赖 `:shared`）

## 核心组件与宿主注入点

- **主工作台与子页面（`jvmSharedMain`）**：
  - `RecordingContent` / `RecordingPageContent` / `RecordingUiHost`：会话列表、实时波形与转写、按段说话人时间轴、内联编辑、批量删除与音频输入设备弹层（`RecordingInputDeviceSheet`）
  - `RecordingSetupPage`：离线 ASR / SenseVoice 精修 / 声纹 / 端侧整理模型引导页（默认读取 `LocalModelRecommendationLoader.current()`，支持宿主通过 `LocalRecordingUiHostConfig` 或参数覆盖推荐清单）
  - `RecordingSettingsScreen` / `RecordingModeSheetContent` / `RecordingArchivePolicySection`：归档策略、模型管理、端侧整理模型开放选择器
  - `RecordingHotwordLibrary` / `RecordingHotwordImportDialogs`、`RecordingVoiceLibrary`、`RecordingSpeakerUi`、`RecordingOrganizeStatus`、`RecordingDialog`、`RecordingAsrControls`
  - `RecordingRichSummaryBody` / `RecordingRichInlineEditor` / `RecordingExportSheet`：整理稿渲染、双模式编辑器与多格式/双音频导出面板
- **宿主配置与扩展插槽**：
  - `LocalRecordingUiHostConfig`（`RecordingUiHostConfig`）：注入 `localInferenceAvailable`、`brandConfig`（`RecordingBrandConfig`）与可选 `localRecommendations`
  - `RecordingSummaryMarkdownRegistry` / `LocalRecordingSummaryMarkdownRenderer`：默认使用 `:core-design` 的 `MarkdownCore`（原生支持 GFM 与 `recording://seek/<ms>` 时间码跳转）；Deck 宿主通过 `DeckRecordingMarkdownBridge` 挂载完整富媒体 `MarkdownText`，保持既有页面与截图基线零像素漂移
- **平台桥接（`expect` / `actual` 闭环）**：
  - `RecordingUiPlatform.kt` + `RecordingUiPlatformAndroid.kt` / `RecordingUiPlatformDesktop.kt`：权限请求、本地热词文件选择、声纹录制采样、平台地区与文件体积格式化
  - `RecordingPlaybackPlayer.kt`（`androidMain`）：基于 Media3 ExoPlayer 的 WAV / M4A 流式倍速回放器
