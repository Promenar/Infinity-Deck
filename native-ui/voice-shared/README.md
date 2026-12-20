# `:voice-shared` — Infinity Voice 独立跨端业务内核与共享 UI

`:voice-shared` 是独立跨端录音与纪要应用 **Infinity Voice**（Android + macOS Desktop）的共享业务内核与 Compose Multiplatform 界面模块。本模块零 `:shared` 反向依赖，不引入 Apache POI、FFmpeg、Termux、WebDAV 或 JSch，基于 `:core-*` 与 `:feature-recording-ui` 承载完整录音生产、AI 整理、单域局域网同步、加密备份、外部媒体导入以及 P0 跨端主界面闭环。

## 模块职责与核心组件

- **`brand/`（品牌、引导与隔离存储路径）**
  - `VoiceBrandConfig`：封装 `Infinity Voice` 默认品牌参数（`com.promenar.infinity.voice`、`infinityvoice://recording`、`_infvoice-sync._tcp.local.`、`infinityvoice://realtime-pair/v1/`），支持由宿主 `BuildConfig` 或系统属性覆盖，并转换为 `RecordingBrandConfig`。
  - `VoiceOnboardingStore`：基于 `KeyValueStore("voice_onboarding")` 持久化两步极简引导状态（离线模型下载跳过标记、AI 模式配置与完成状态）。
  - `createVoiceAndroidPlatformPaths` / `createVoiceDesktopPlatformPaths`：将 Android 录音目录（`filesDir/recordings`）、Android Keystore 命名空间、macOS 数据目录（`~/Library/Application Support/InfinityVoice`）与 macOS Keychain 服务（`com.promenar.infinity.voice.secrets`）与 Infinity Deck 完全物理隔离。

- **`ai/`（独立云端 BYOK 与纯文本端侧推理网关）**
  - `StandaloneRecordingTextProcessingGateway`：实现 `:core-recording` 的 `RecordingTextProcessingGateway`。云端路径连接 `:core-llm-lite` 的 `VoiceByokStore` 与 SSE 流式客户端（OpenAI 兼容 / Anthropic / Gemini）；端侧路径连接 `:core-local-llm` 的 `LocalInferenceEngine` 与 `LocalTextPromptFormatter` / `StreamingThinkingStripper`。
  - `VoiceLocalModelSelector`：仅筛选 `LocalModelPurpose.RECORDING_ORGANIZE` 推荐模型，并在下载、存储枚举与推理加载全链路强制 `includeProjector = false` / `mmprojPath = null`（零视觉投影器开销）。

- **`hotword/`（无 POI 热词参考文档网关）**
  - `StandaloneHotwordSourceGateway`：实现 `RecordingHotwordDocumentReader`，桥接 `:core-doc-text-extract` 支持 `TXT / MD / CSV / TSV / JSON / HTML / PDF / DOCX`，明确拒绝旧二进制 `.doc` 并提供安全字符上限与大文件保护。

- **`sync/`（11 表轻量 Room 单域局域网实时同步）**
  - `VoiceSyncDatabase` + 平台建库工厂：零 Deck 业务表的 11 表轻量 Room KMP 同步数据库（`version = 1`）。
  - `VoiceRecordingDomainApplier` + `VoiceSingleDomainNormalizer` + `VoiceSingleDomainCasPolicy`：严格只放行 `SyncDomain.RECORDING`（会话快照、热词库、加密通道声纹库）与 `recording:<uuid>/audio.m4a` 的 `SyncDomain.CAS_MANIFEST`，对所有非录音域变更显式失败关闭。
  - `VoiceSyncCoordinator`：封装 `RealtimeSyncEngine`，强制注入 `_infvoice-sync._tcp.local.` 与 `infinityvoice://realtime-pair/v1/`，拒绝 Infinity Deck 配对二维码，支持 `TEXT_ONLY` / `TEXT_AND_M4A` 同步模式切换。

- **`backup/`（`.ivb` 加密备份与 `.iwb` 单向迁移）**
  - `VoiceBackupManager`：封装 `:core-backup-crypto` 的 `VoiceBackupCodec`，支持 `.ivb` 导出、预览与按修订/完成时间戳安全合并恢复（`voiceprints.json` 严格仅随加密归档导出，零明文 API Key 落盘），并支持单向导入 Infinity Deck `.iwb` 备份中的录音、音频、热词与加密声纹。

- **`importing/`（无 FFmpeg 外部音视频导入管线）**
  - `ExternalAudioImportPipeline`：桥接 `:core-voice-import` 原生解码器（支持 `MP3 / M4A / WAV / AAC / FLAC / MP4 / MOV`），在隔离暂存目录重采样并校验 16kHz 单声道 PCM16 `audio.wav`，原子入库、异步构建波形包络、暴露 `StateFlow<ExternalImportUiState>`（0..100% 进度/可取消/异常零残留清理），并可自动触发离线转写与 AI 整理。

- **`models/`（统一离线模型中心 4 卡控制器）**
  - `VoiceModelCenterController`：聚合 X-ASR 实时转写、SenseVoice 二遍精修、Pyannote+CAM++ 说话人分离及本地 AI 摘要 GGUF（`RECORDING_ORGANIZE`、`includeProjector = false`）四张卡片的响应式状态、下载/暂停/删除/默认模型切换与总磁盘字节统计。

- **`runtime/`（单入口运行时装配图与平台能力）**
  - `VoiceRuntimeGraph` + `createAndroidVoiceRuntimeGraph` / `createDesktopVoiceRuntimeGraph`：一键装配全部领域组件与双端完整 7 格式 `RecordingExporter`，自动注册 `PlatformCapabilitiesRegistry`（开启端侧 GGUF 与桌面端 WKWebView），Android 端自动注册 `RecordingAndroidHostRegistry`。
  - `HostPlatformCapabilitiesProvider` + `voicePlatformCapabilities()`：供预览、宿主测试与运行时统一暴露 Infinity Voice 平台能力集。

- **`ui/`（跨端 Compose Multiplatform 界面与回放桥）**
  - `VoiceAppContract` + `InfinityVoiceApp`：供 `:voice-android` 与 `:voice-desktop` 挂载的跨端统一入口契约（支持 `VoiceAppCommand` 10 类命令分发、深浅色与动态取色、桌面原生拖放、外部分享导入，以及 `.gguf`/`.ivb`/`.iwb` 文件选择与保存宿主回调）。
  - `rememberAndroidVoicePlayback` / `rememberDesktopVoicePlayback`：双端回放工厂（Android 基于 Media3 `RecordingPlaybackPlayer`，macOS 基于 `RecordingAudioPlayer` / `DesktopAudioPlaybackPlayer`）。
  - `VoiceOnboardingScreen` / `VoiceMainStageScreen` / `VoiceDetailScreen` / `VoiceExportSheet` / `VoiceImportSheet` / `VoiceSettingsHubScreen` / `VoiceModelCenterScreen` / `VoiceBackupScreen`：两步首次引导、`< 840dp` 单舞台与 `>= 840dp` 两栏 Master-Detail 自适应主舞台、`+0px` 原地顶栏搜索与四档筛选、`4dp` 贴合下拉菜单、全 7 格式导出弹层、外部音视频导入弹层、4 卡统一离线模型中心，以及本地加密备份（`.ivb`）与 Infinity Deck（`.iwb`）迁移页。

## 主控挂载与验证说明

在 `native-ui/settings.gradle.kts` 中加入：

```kotlin
include(":voice-shared")
```

标准验证命令（由主控统一执行）：

- `:voice-shared:testAndroidHostTest`
- `:voice-shared:desktopTest`
