# Infinity Deck macOS 移植适配可执行方案（v2.1 · 全决策定稿版）

> **规划日期**：2026-12-13  
> **状态**：**M0、M1、M2、M3、M4 已全部完成并合入 `main`（产出并端到端冒烟验证 Apple Silicon 原生 `Infinity Deck-1.0.117.dmg`，6 张生产级 Retina 2x 视图与 `macos-desktop-v1` 完成逐帧视觉验收，Android 侧载全量门禁零退化）；CMP 基线锁定为 `1.12.2`**  
> **源码基线**：`main` @ `bfdeb067a`（`v0.117.0-beta` / `versionCode 347`，2,023 文件 / 499,758 行，Room schema `v41`，1,607 套件 / 12,330 项单测）  
> **本机工具链实测**：macOS `27.2.1` (`arm64`)、OpenJDK `21.0.13`、Apple clang `21.0.0`、`/usr/bin/sandbox-exec` 可用  
> **协作门禁**：严格遵循全局规则 `v1.11` 与项目 `AGENTS.md`（2026-12-13）——后端改造经最新 Sol 隔离 worktree 实施，全部本地编译、单测、截图、Preview 渲染、打包与实机验收统一由主控集中串行把控；桌面正式 UI 须按全局第 1.6 节先交高保真原型获确认后再施工。

---

## 1. 已锁定的核心决策与设计铁律

| 编号 | 决策项 | 用户定稿结论 | 落地约束 |
|---|---|---|---|
| **D-UI** | 桌面 UI 路线 | **Compose Multiplatform `1.12.2`（`jvm("desktop")`）+ 极薄原生桥**，不重写 SwiftUI（待上游发布 `android-37.1` 且 Coil 对齐 Skiko 后再升 `1.13.0+`） | 复用 ~77.7% 源码与设计系统/动效/AGSL→SkSL 光效；原生桥仅保留 `libmacchrome`（窗口毛玻璃/红黄绿灯/菜单栏）与 `libwkbridge`（WKWebView 模式 B） |
| **D-PARITY** | 视觉与动效一致原则 | **macOS 端 UI 视觉与动画必须与 Android 端保持一致风格** | 严格复用同一套设计宪法（`DESIGN_SYSTEM.md`）、颜色/字号/间距/圆角令牌、厚实按钮与芯片原语、无 Emoji / 无裸文字按钮 / 单行说明规范、弹簧与进出转场曲线、点阵/灯珠指示器与 **AGSL→SkSL 浮岛流光着色器（不做视觉降级）**；仅在布局拓扑（三栏/多窗口/标签页）与输入方式（键鼠悬停/右键/⌘ 快捷键）上做桌面适配 |
| **D-MOD** | 模块迁移路线 | **路线 M2（一次性全搬 `:shared` + 功能取舍）** | 除风味、Manifest、NDK、`proot`/Alpine、Tailnet、打包 FFmpeg、内置 Go 代理、打包 Python、`androidTest`/`screenshotTest` 留守 `:app` 外，其余源码、资源、Room schema 与单测一次性搬入 `:shared`（`androidMain` + `androidHostTest`），随后按包上浮至 `commonMain` / `jvmSharedMain` 并打通 `desktopMain` / `:desktopApp` |
| **D-SCOPE** | 首发与取舍范围 | **首发**：对话、提供商/用量监控、凭据库、本地工作区/资源/RAG/SSH/SFTP、Seatbelt 宿主终端、WKWebView/Diff/代码/文档查看、**剧场（含 v0.117 全部 8 项能力）**、**内网多端直连同步与 v3 互导**、**离线录音听写与声纹库**。<br>**桌面不做**：`proot`/Alpine、内置 Tailnet、内置打包 FFmpeg、内置 Go 代理。<br>**延后二期**：Computer Use、Apple `container`、`.idpet` 宠物、影视本地渲染闭环 | 全部首发能力后端复用度 85%–100%；离线录音通过官方 `sherpa-onnx` v2.0.1 macOS `arm64` JVM/JNI 构件实现，与 Android 共享同一套 ONNX 权重、分段、热词与声纹数据 |
| **D-SYNC** | 双端互导语义 | **整层导入 / 导入新工作区或明确覆盖目标**（同 Android 换机语义） | 复用纯 JVM `data/sync`（TLS 1.3 直连）+ v3 流式备份，Mac 展码 / 手机扫码双向互导 + 离线 v3 文件兜底；不做首发条目级双向合并，P0-C 增量备份移出首发路径 |
| **D-DIST** | 系统与分发边界 | 开发期仅锁定 **macOS 13+ / Apple Silicon（`arm64`）未签名/临时签名构建**；正式分发再接 Developer ID 签名与公证 | 确认不上 Mac App Store，不启 App Sandbox，完整保留宿主终端与后续 Computer Use 能力 |

---

## 2. 既有资产盘点与复用策略【已核验事实】

- **原 P0-A 依赖升级已 100% 落在 `main`**：`Room 2.8.5`、`Lifecycle 2.11.0`、`Coil 3.6.3`、`Ktor 3.6.1`、`markdown-renderer 0.46.0`（`org.jetbrains:markdown:0.7.17`）、`quickjs-kt 1.0.17`（JVM 替换已配置），无需重复升级。
- **旧分支 `claude/macos-port-53f28c`（16 个提交，基于 v0.34）禁止直接 merge/rebase**，仅作为技术蓝本按文件挑选移植至当前 `v0.117` + CMP `1.12.2`：
  1. `:shared` 单一 KMP 模块 Gradle 配方（`com.android.kotlin.multiplatform.library`、`withHostTest { isIncludeAndroidResources = true }`、命名空间 `:shared = com.promenar.infinity` / `:app = com.promenar.infinity.app`、`friendPaths`、`applyDefaultHierarchyTemplate` 下的 `jvmShared` 中间源集）；
  2. `WkBridge.m`（AWTView 子视图 `zPosition=-1` 透明打洞模式 B + 隐藏离屏快照渲染器 p50 ~10 ms，补齐 `presentsWithTransaction` 滚动同步与 Tab/滚轮收口）；
  3. `MacChrome.m`（`NSVisualEffectView` 侧栏毛玻璃、红黄绿灯内移、拖动排除区 `Modifier.Node`、全部 JNI 入口 `@autoreleasepool` 零泄漏修复）；
  4. AGSL 着色器经 Skia `RuntimeEffect` + `RuntimeShaderBuilder` 转 `ShaderBrush` 的 `expect/actual` 包装。

---

## 3. 目标模块拓扑与源码归属（路线 M2 定稿）

```text
native-ui/
├── app/                      # 轻量 Android 应用壳（com.android.application，applicationId=com.promenar.infinity，namespace=com.promenar.infinity.app）
│   ├── AndroidManifest.xml、Application/Activity/Service/TileService/Receiver 入口
│   ├── distribution 风味（play / sideload）与 RealPathMountSupport、BuildConfig → AppBuildInfo 注入
│   ├── 仅服务 Android 的重型原生资产：NDK/CMake（llama.cpp、file identity）、proot/Alpine、Tailnet Go、内置 Go 代理、打包 Python、打包 FFmpeg/x264、Termux View、CameraX、Media3、sherpa-onnx-2.0.1.aar
│   └── testPlay/、testSideload/、androidTest/、screenshotTest/（经 friendPaths 访问 :shared internal 声明）
│
├── shared/                   # 唯一核心 KMP 模块（com.android.kotlin.multiplatform.library，namespace = com.promenar.infinity）
│   ├── src/commonMain/       # 纯 Kotlin 领域模型、设计系统（与 Android 100% 同源令牌与动效）、AGSL→SkSL 着色器源码、纯 Compose 组件/动画、剧场与状态板核心、Termux 移植终端解析与 Compose 渲染器、composeResources
│   ├── src/jvmSharedMain/    # Android + Desktop 共用 JVM 层：OkHttp、JSch、POI、BouncyCastle、Room v41 Entity/DAO、data/story、data/sync、v3 备份、recording 共享管线（30+ 文件）
│   ├── src/androidMain/      # 起初承载从 :app 一次性搬入的全部业务/数据/UI 源码与资源，随后分批上浮，最终只留 Android 平台实现
│   ├── src/androidHostTest/  # 一次性搬入的全部 1,545 个 JVM 单元测试（保留 5,987 处 internal 可见性零破坏）
│   ├── src/desktopMain/      # macOS 平台实现：BundledSQLiteDriver、Keychain、Seatbelt+PTY、WKWebView/MacChrome JNI 桥、PDFBox、CoreAudio/TargetDataLine、Sherpa-ONNX macOS arm64 适配器
│   ├── src/desktopTest/      # 桌面端 JVM 单测（Room v41 读写迁移恢复、Seatbelt 沙盒、TLS 同步回环、Sherpa 引擎冒烟）
│   └── schemas/              # Room v18..v41 完整导出契约（GenerateCurrentRoomSchemaContracts 升级覆盖至 v41）
│
├── desktopApp/               # Compose Multiplatform 1.12.2 macOS 桌面入口（Window / MenuBar / Tray / 多窗口 / packageDmg）
└── mainactivity-e2e/、blackbox-fixture/   # 保持不变
```

---

## 4. 新增核心子系统专项设计

### 4.1 离线录音听写与声纹库（macOS 首发专项）【已核验官方构件与 SHA-256】

- **源码实测**：`recording/` 共 37 文件（13.4k 行），仅 2 个文件（`RecordingRecognizer.kt`、`RecordingSpeakerAnalysis.kt`）直接调用 `com.k2fsa.sherpa.onnx.*`，仅 1 个文件（`RecordingCapture.kt`）调用 `AudioRecord`，其余 30+ 管线、VAD 切分、热词库、声纹库、WAV 编解码、波形与总结 UI 高度可共享。
- **官方 macOS `arm64` 构件（与 Android `sherpa-onnx-2.0.1.aar` 版本完全一致，沿用 `FetchVerifiedFile` 校验）**：
  - `sherpa-onnx-jvm-2.0.1.jar`（192,880 字节，SHA-256 `8320e2457b6e38dd624fb619d3552e11ef78ffeb394622056126b16f2fd99d12`）
  - `sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar`（9,422,230 字节，SHA-256 `718a4ea4799341146ef9a0cc15daa70e6622ae4a16911952604035f396703499`）
- **平台抽象边界（4 个薄接口）**：
  1. `AudioCaptureSource`：Android 沿用 `AudioRecord`；macOS 优先验证 `javax.sound.sampled.TargetDataLine`（16 kHz / 16-bit PCM mono），若蓝牙/设备热切换不稳则切极薄 `AVAudioEngine` JNI；`Info.plist` 声明 `NSMicrophoneUsageDescription`。
  2. `SherpaAsrEngine` & `SherpaSpeakerEngine`：屏蔽 Android AAR Kotlin 构造器与 Desktop Java Builder 差异；复用 100% 相同的 ONNX 模型权重（SenseVoice / Zipformer / Silero VAD / 3D-Speaker / Pyannote），存于 `~/Library/Application Support/Infinity Deck/recording-models/`。
  3. `AudioPlaybackPlayer`：Android 沿用 `MediaPlayer`；macOS 使用 `Clip` / `AVAudioPlayer`。
  4. `RecordingHostIntegration`：macOS 改用托盘录音状态、标题栏波形与 ⌘ 快捷键，配合 `IOPMAssertion` 防长录音休眠中断。

### 4.2 剧场（含 v0.117 全部 8 项能力，大屏三栏首发）

- `data/story` 94 文件中仅 7 个含 `android.*`（92.5% 纯 JVM），优先适配 19 处 `withTransaction`；`ui/story` 24 文件中仅 4 个含 `android.*`（83% 纯 Compose），桌面端严格沿用与 Android 一致的卡片映影立绘、色彩边框、厚实按钮、`状态 | 判定 | 存档` 分段与双向关系矩阵风格，扩展为大屏三栏常驻工作台，裁切弹层替换为纯 Compose 裁切器。

### 4.3 内网多端直连同步（Android ↔ macOS 首发互通）

- 复用纯 JVM `SyncWireProtocol` / `SyncEphemeralTls`（平台 JCA EC P-256 + TLS 1.3 + SPKI 指纹固定）/ `SyncTransferEngine` 与 v3 流式分层备份；macOS 展示配对二维码供手机扫码双向直连（同步支持配对码输入与离线 `.idbk` 文件互导），TLS 仅在主动打开的配对会话窗内监听，校验全量摘要与安全路径后按 **D-SYNC** 执行整层导入或明确覆盖目标。

### 4.4 桌面彻底裁剪项（留守 `:app`，macOS 不内置）

- `proot`/Alpine 虚拟 Linux 环境 → 改用宿主 `zsh` + PTY + Seatbelt（`/usr/bin/sandbox-exec` 三档策略）。
- 内置 Tailnet (`tsnet`) → 改用系统 Tailscale。
- 内置打包 `FFmpeg/x264` → 桌面不随包打包，未来按需探测系统 `ffmpeg`。
- 内置 Go 代理 → 桌面不内置，走系统代理或手动 HTTP/SOCKS5 配置。

---

## 5. Room v41 跨端与 `InfinityApplication` 拆解红线

1. **Android 现行 SQLite 驱动零改动**；macOS `desktopMain` 独立启用 `BundledSQLiteDriver`。
2. `GenerateCurrentRoomSchemaContracts` 升级覆盖 `v18..v41`（75 Entity / 40 DAO / 29 Migration），锁定 `identityHash`。
3. 16 处 `SupportSQLiteDatabase` 抽离共用 DDL/SQL 字符串，双入口（Android `SupportSQLiteDatabase` / 桌面 `SQLiteConnection`）迁移结果位级等价；63 处 `withTransaction`（从剧场 19 处起）统一抽象跨端事务助手并验证嵌套异常与协程取消回滚。
4. `DualDatabaseRecoveryBootstrap` 在桌面加进程文件锁防双开损坏 SQLite WAL，恢复门禁先于任何 DAO 发布，覆以崩溃幂等故障注入测试。
5. 保留 `InfinityApplication` 作为 Android 生命周期与旧 getter 兼容门面，分批把 `by lazy` 迁入 `AppGraph(platform: PlatformModule)`。

---

## 6. 分阶段可执行施工计划（M0 → M6）

| 阶段 | 核心目标 | 主控验收门禁 |
|---|---|---|
| **M0 · 当前基线 PoC 复验**（独立分支 `feat/macos-m0-poc`，不动 `main`） | 在 `v0.117` + CMP `1.12.2` 下验证：① `:shared` + `jvmSharedMain` + CMP `1.12.2` 依赖对齐与截图/Lint 覆盖；② Room `2.8.5` v41 + `BundledSQLiteDriver` 真实建库/迁移/读写/事务回滚；③ `sherpa-onnx-jvm-2.0.1.jar` + `osx-aarch64` 原生库加载与 `TargetDataLine` 16 kHz 采集探测；④ `WkBridge.m` + `MacChrome.m` + **与 Android 一致的主题令牌与 AGSL→SkSL 浮岛光效渲染**；⑤ `/usr/bin/sandbox-exec` Seatbelt 读写与 `~/.ssh` 拦截实测 | **已完成**：5/5 硬证据与双主题光效渲染截图通过；`main` 零改动 |
| **M1 · 一次性搬迁 `:app` → `:shared`**（`main`，短暂冻结 Android 新功能） | `BuildConfig`→`AppBuildInfo`、注入风味边界、多根 `SourcePaths` 适配 84 项契约测试；业务/数据/UI/资源/Room schemas/1,545 单测一次性搬入 `:shared`，R8 consumer rules 同步迁移 | **已完成（`456d5f80a`）**：全量 L2 Sideload 回归全绿 |
| **M2 · 去耦、Room v41 跨端化与逐包上浮**（`main`） | 分波次完成跨端基础底座与 AGSL→SkSL 着色器（M2-A）、Room v41 全量实体/DAO/29 项双入口迁移与 `DesktopDatabaseFactory`（M2-B）、安全/钥匙串/SSH/LAN 同步/v3 备份与 `RemoteTransferJournal` 原子化加固（M2-C1）、剧场全量引擎/状态板/脱敏诊断/LLM 协议与 RAG 检索核心（M2-C2）、离线录音共享核心 + 官方 Sherpa-ONNX v2.0.1 macOS `arm64` + JavaSound + macOS Keychain + 3 档 Seatbelt + `DesktopAppGraph`（M2-D） | **已完成**：`497` 个 `jvmSharedMain` + `25` 个 `desktopMain`；`:shared:desktopTest` 7 套件 42 项（连续 3 遍零失败）；Android L2 侧载全量 1,607 套件 12,330 项单测、91 类 994 张截图、Lint 零错误、16KB 页对齐与 Room v41 `identityHash` 位级零改动全绿 |
| **M3 · `:desktopApp` 骨架与桌面高保真原型确认** | 落地 `:desktopApp`（CMP `1.12.2` + `libmacchrome` + `libwkbridge` + `libmacpty` + Compose 自绘终端 + 桌面 HCT `InfinityTheme` + 接入 `DesktopAppGraph` + 无头 Retina 2x 导出）；交付与 Android 视觉/动效 1:1 一致的桌面三栏工作台高保真原型（对话/剧场/录音/多端同步/设置） | **已完成（`036c53795`）**：用户确认 `macos-desktop-v1` 原型与剧场「房间 / 角色 / 设定」+ 四页签检视器拓扑 |
| **M4 · macOS 首发闭环（Apple Silicon 本地 DMG）** | 落地全部首发后端服务与正式五工作区桌面端界面，产出并端到端冒烟验证 `packageDmg` Apple Silicon 安装包 | **已完成**：`:shared:desktopTest` 11 套件 66 项 + `:desktopApp:test` 2 项 + 6 张 Retina 2x 正式生产视图逐帧对齐 `macos-desktop-v1` + `Infinity Deck-1.0.117.dmg` 挂载校验与包内可执行体端到端冒烟通过 + Android 侧载全量门禁零退化（12,327 项单测、91 类 994 张截图、Lint 零错误） |
| **M5 · 二期扩展与按需细拆** | Computer Use、Apple `container`、`.idpet` 宠物、影视本地渲染闭环、按需增量同步与 `:shared` 模块细拆 | 按子专项独立验收 |
| **M6 · 正式签名、公证与官网双端分发** | Developer ID 签名、Hardened Runtime、`notarizeDmg`（含 `.dylib` 逐个签名）、GitHub Release 与 `infinityware.work/download/` 双端下载页 | 干净 Mac `spctl --assess` & `stapler validate` 通过 |

---

## 7. M2 关键工程沉淀与边界备注

- **Room 2.8.5 JVM 协程取消传播缺陷及桥接修复**：上游 Room 2.8.5 在 JVM 端 `useWriterConnection` 会切换至数据库自带 `SupervisorJob` 上下文，导致调用方协程取消不会传播到活跃事务。已在 `DatabaseTransactionsDesktop.kt` 通过 `Job(parent = callerJob)` 取消桥接修复，无须 `@InternalCoroutinesApi` 即可在毫秒级回滚活跃事务（已覆以 `DesktopDatabaseTest` 回归测试）。
- **CMP `1.12.2` 桌面着色器封装**：`PlatformRuntimeShaderDesktop.kt` 通过 Skia `RuntimeEffect` + `RuntimeShaderBuilder` 生成着色器，并经 `asComposeShader()` 封装为 `ShaderBrush`，与 Android API 33+ 共用 `HaloShaders.kt` 原样着色器源码。
- **桌面安全与并发约束**：`MacKeychainSecretStore` 严格走 `/usr/bin/security -i` stdin 传参，命令行零秘密泄露；`MacSeatbeltExecutor` 对允许目录执行 `Path.toRealPath()` 规范化消除 `/var → /private/var` 符号链接绕过；`DesktopDatabaseFactory` 叠加进程内互斥表与跨进程 `FileChannel.tryLock()` 防 WAL 双开损坏；`RemoteTransferJournal` 统一收口至 `@Synchronized` + `AtomicFileOps.writeTextAtomically`。
- **M3 进入门槛**：前端 `R.string` 按需向 `composeResources` 迁入与 `:desktopApp` 正式界面施工前，必须遵循全局规则第 1.6 节先交付并获得用户对桌面高保真原型的明确确认。
