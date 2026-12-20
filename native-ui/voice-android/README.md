# `:voice-android` — Infinity Voice Android 独立应用壳模块

本模块承载独立录音与语音整理应用 **Infinity Voice** 的 Android 原生宿主壳层，依赖跨端领域与共享 UI 模块 `:voice-shared`，不包含任何 Infinity Deck 聊天、工作区、Termux、内置 Python、FFmpeg、Apache POI 或 SSH/WebDAV 依赖。

## 核心职责

- **唯一品牌与版本注入**：构建期读取 `native-ui/voice-brand.properties`，自动生成 `applicationId`、`versionName`、`versionCode`、`manifestPlaceholders` 与 `BuildConfig` 品牌常量。
- **纯文本本地 GGUF 推理库（16KB 页对齐）**：仅针对 `arm64-v8a` 编译 `libinfinity_llama.so`，显式固定 `-DINFINITY_ENABLE_LOCAL_INFERENCE=ON` 与 `-DINFINITY_ENABLE_MTMD=OFF`（剔除 `libmtmd` 视觉投影器及终端/工作区原生库），启用 `jniLibs.useLegacyPackaging = false` 原生未压缩 16KB 页对齐封装。
- **Android 系统集成**：
  - `VoiceApplication`：注册宿主构建能力与录音服务桥接，按需初始化 `VoiceRuntimeGraph`，同步动态快捷方式。
  - `VoiceAndroidIntentParser`：解析 `viewSession`、`autoStart`、`${voiceDeepLinkScheme}://recording*` 深链与 `ACTION_SEND` 音视频分享意图。
  - `VoiceMainActivity`：Edge-to-Edge 沉浸承载 `InfinityVoiceApp`，桥接麦克风/通知权限、SAF 外部音视频选择器导入、7 格式文件另存为/系统分享、`RecordingService` 前台采集闭环、快捷设置磁贴与桌面固定快捷方式。
