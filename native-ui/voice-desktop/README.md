# `:voice-desktop` — Infinity Voice macOS 独立桌面客户端

`:voice-desktop` 是 Infinity Voice 在 Apple Silicon (`arm64`, macOS 13.0+) 上的独立桌面应用壳模块，仅依赖 `:voice-shared` 与 Compose Desktop 基础库，**零 `:shared` / 零 `:desktopApp` 依赖**，数据、日志、缓存与系统钥匙串均与 Infinity Deck 完全物理隔离。

## 1. 品牌与图标配置

- **品牌唯一事实源**：[`native-ui/voice-brand.properties`](../voice-brand.properties)（驱动 `packageName`、`bundleID`、`packageVersion`、`NSMicrophoneUsageDescription` 及运行时 `VoiceBrandConfig`）。
- **默认隔离存储路径**：
  - 应用数据：`~/Library/Application Support/InfinityVoice`
  - 日志：`~/Library/Logs/InfinityVoice`
  - 缓存：`~/Library/Caches/InfinityVoice`
  - 系统钥匙串服务：`com.promenar.infinity.voice.secrets`
- **macOS `.icns` 图标解析优先级**（文件存在时自动注入 `macOS.iconFile`）：
  1. `native-ui/voice-desktop/icons/infinity-voice-macos.icns`
  2. `assets/branding/infinity-voice-macos.icns`
  3. `assets/branding/infinity-deck-macos.icns`（共享品牌图标回退，确保 `packageDmg` 在未放置独立图标文件时正常打包）

## 2. 原生 `.dylib` 聚合契约

`stageVoiceMacNativeDylibs` 任务在 macOS 宿主上聚合以下 4 个独立模块的 Apple Silicon 原生库至 `build/generated/voiceMacNative/native/macos-arm64`，并通过 `-Dinfinity.macos.nativeDir` 注入 `run` 与 `test`：

| 模块 | 构建任务 | 产物 | 职责 |
| --- | --- | --- | --- |
| `:core-local-llm` | `:core-local-llm:buildMacLlamaDylib` | `libinfinity_llama.dylib` | Apple Metal 端侧 GGUF 文本整理推理 |
| `:core-recording` | `:core-recording:buildMacAudioDylib` | `libmacaudio.dylib` | AVFoundation 音频采集、M4A 归档编码与回放 |
| `:core-export-html` | `:core-export-html:buildWkBridgeDylib` | `libwkbridge.dylib` | WKWebView + PDFKit 离屏 HTML / PDF / PNG 导出 |
| `:core-voice-import` | `:core-voice-import:buildMacImportDylib` | `libmacimport.dylib` | AVAssetReader 外部音视频离线探测与 16kHz 单声道重采样 |

## 3. 常用命令与启动参数

在 `native-ui/` 目录下执行：

```bash
# 运行宿主单元测试
./gradlew :voice-desktop:test

# 本地开发运行
./gradlew :voice-desktop:run

# 隔离沙箱端到端验收运行（内存密钥存储，退出自动清理临时目录）
./gradlew :voice-desktop:run --args="--ephemeral --dark"

# 构建可分发 .app 与 Apple Silicon .dmg 安装镜像
./gradlew :voice-desktop:createDistributable :voice-desktop:packageDmg
```

支持的命令行参数（以及对应的 `-Dinfinity.voice.desktop.*` 系统属性）：

- `--base-dir <path>`：指定隔离数据根目录（生成 `<path>/{data,logs,caches}`）
- `--ephemeral`：启用一次性沙箱（未指定 `--base-dir` 时自动分配临时目录并在退出时清理，使用内存密钥库避免写入系统钥匙串）
- `--light` / `--dark`：强制浅色或深色外观
- `--open-session <id>`：启动后直接定位指定录音会话
- `--import-file <path>`：启动后自动导入指定外部音视频文件（可重复传入）
- `--auto-start-recording`：启动后自动开始新录音
- `--no-tray`：禁用菜单栏状态图标

## 4. 菜单栏快捷键

- **文件**：新建录音 `⌘N` · 导入音视频 `⌘I` · 导出当前录音 `⌘E` · 关闭窗口 `⌘W`
- **录音**：开始/停止录音 `⌘⇧R`
- **视图**：搜索录音 `⌘K` · 切换侧边栏 `⌘\` · 设置 `⌘,`
