# 开发构建、测试门禁与发行流程

> 所属：[使用指南](README.md)

当前源码版本位于 `native-ui/app/build.gradle.kts`（当前为 **`v0.123.3-beta` / `versionCode 365`**），完整渠道说明与底层原生依赖细节见 [发行渠道构建说明](../distribution-builds.md)。

---

## macOS 桌面实验分支

在 `codex/desktop-redesign` 分支，`:desktopApp:packageDmg` 构建 Apple Silicon 试用包 **Infinity Deck Lab**（`com.promenar.infinity.desktop.lab`）。它与 Infinity Deck 分开安装，沿用对应内核的版本号。分支中的应用名称、路径和钥匙串服务标识只用于实验包，主线集成前需单独审查这些差异。

- 首次打开进入初始化向导。默认数据库、偏好与工作区位于 `~/Library/Application Support/Infinity Deck Lab`，缓存与日志分别使用 Library 下同名子目录，钥匙串使用独立服务。不会自动复制正式版的数据或配置。手动选择外部项目目录仍会作用于真实文件。
- 运行 `open -n -b com.promenar.infinity.desktop.lab --args --verification-fixture` 可在临时目录体验验收会话。临时数据库含示例记录、未完成计划和从临时工作区保存的 Markdown 产物，适合查看界面。正常使用请直接打开应用并独立配置模型。
- 桌面会话目录与检视器边缘可以拖动，双击手柄还原宽度。R2 的桌面检视器移除了加宽按钮。收起后，浮条默认对齐窗口中线，空间不足时会避开顶栏和输入区。鼠标直接拖动，触摸长按后拖动。自定义位置按可移动空间的比例记忆，拖回中线附近松开可恢复自动居中。
- 在右侧任务页，点击图钉可将某一组固定到其他面板上方。每个会话最多固定一组，固定和折叠选择仅在当前应用进程内保留。点击分组旁的展开按钮可进入计划或后台任务的完整详情。
- 任务概览汇总当前可用的计划、子代理批次、后台活动和最近一轮的工具执行情况。有回执的命令可点开查看，后台任务日志可能只包含尾部。概览保留最近 48 次工具调用，原始消息和完整管理入口继续保留。最近产物可以直接打开或固定，待收录文件仍由用户在产物页确认。桌面端保留独立终端，输入浮岛的用量环仍用于模型上下文管理。

## 环境前提

- **JDK 21+** 与 Android SDK（目标 SDK API 36，最低 SDK API 31）。
- **Python 3.14**（用于构建期预编译打包的 CPython Android 字节码，可用 `-Pinfinity.hostPython=<路径>` 指定）。
- **Go 1.21+**（构建内置 Tailscale `libnxtailnet.so` 时通过 `GOTOOLCHAIN` 自动拉取锁定版本；临时跳过可传 `-Pinfinity.tailnet=false`，但发行校验会拒绝缺少该库的 APK）。
- **Android NDK**（编译 `libnxproot.so`、`libtermux.so`、`libnxpython.so`、`libinfinity_workspace_fs.so` 与精简 FFmpeg/x264，全部强制 16 KB ELF 页对齐）。

---

## 常用开发与验证命令

日常开发默认以侧载渠道（`sideload`）为主；项目已固定开启 Gradle 构建缓存、并行执行与配置缓存，推荐分阶段执行重型任务：

```bash
# 1. 仓库静态契约、换行、清单、发行文案与对齐检查（仓库根）
bash scripts/ci/android-static-checks.sh

# 2. 共享层（Android 宿主 / Desktop JVM）、桌面应用壳与侧载渠道单元测试（native-ui 目录）
cd native-ui
./gradlew :shared:testAndroidHostTest
./gradlew :shared:desktopTest
./gradlew :desktopApp:test
./gradlew :app:testSideloadDebugUnitTest

# 3. 多进程并行截图基线校验（仓库根）
python3 scripts/ci/validate-screenshots-parallel.py

# 4. 侧载渠道静态 Lint 与 Debug 打包（native-ui 目录）
cd native-ui
./gradlew :app:lintSideloadDebug
./gradlew :app:assembleSideloadDebug

# 5. macOS Apple Silicon 桌面端运行、无头渲染核对与 DMG 打包（native-ui 目录）
cd native-ui
./gradlew :desktopApp:run
./gradlew :desktopApp:run --args="--render-prototypes /tmp/infinity-desktop-shots"
./gradlew :desktopApp:packageDmg -Pcompose.desktop.packaging.checkJdkVendor=false
```

仅当改动触及 Play 专属代码、权限分流或准备 Play 上架时，补跑 `:app:testPlayDebugUnitTest`、`:app:assemblePlayDebug` 与 `python3 scripts/ci/check-distribution-manifests.py`。

---

## 本机签名出包与 GitHub Release 流程

- **本机真机签名包**：使用长期发行工作树构建并检查 16 KB 页对齐，不把签名密钥写入仓库或命令行历史：

```bash
python3 scripts/release/build-signed-local.py --sha <目标提交>
```

- **发布说明与风格校验**：
  - 工程级详细记录写在仓库根 [CHANGELOG.md](../../CHANGELOG.md)；
  - 面向用户的精简 GitHub Release 正文按 [GitHub Release 文案规范](../release-notes-style.md) 写在 `docs/release-notes/v<versionName>.md`，并用以下命令校验：

```bash
python3 scripts/ci/release-metadata.py --check-style --notes /tmp/release-notes.md
```

- **自动发行流水线**：推送注释标签 `v<versionName>` 到 `main` 后，`.github/workflows/release.yml` 自动完成静态检查、版本校验、侧载 Release 签名构建、16 KB 页对齐核验、API 31/36 真机等价冷安装与黑盒回归，全部通过后才公开 GitHub Release 并附带 SHA-256 校验表。

---

## 官网本地预览与测试

产品官网位于 `website/`（Astro 7 静态站，中文默认，直接读取 `docs/guide/*.md` 生成文档中心）：

```bash
cd website
npm test
npm run build
```

---

## ADB 脱敏调试桥（开发者排障）

在应用「设置 → 开发者选项」中开启开发者模式与「ADB 实时调试桥」后，排查工具调用失败、状态流转或剧场编排等真机业务逻辑问题时，优先通过宿主机诊断脚本非侵入导出脱敏文本或结构化轨迹（不再需要通过截屏翻页读取日志，也不会打断应用内正在进行或暂停的会话）：

```bash
# 1. 列出最近会话（多设备时用 --serial <序列号> 或 ANDROID_SERIAL 指定）
python3 scripts/dev/adb_session_trace.py sessions --limit 10

# 2. 按时间顺序导出最新会话中的失败工具调用及相邻上下文（可读文本）
python3 scripts/dev/adb_session_trace.py timeline latest --failed-only --format text

# 3. 导出完整富轨迹（可选 content,reasoning,arguments,results,steps）
python3 scripts/dev/adb_session_trace.py timeline latest --format rich-jsonl --include content,reasoning,arguments,results,steps

# 4. 定向排查单个工具调用（重复 callId 自动列出尝试索引，可用 --attempt N 展开）或单条消息
python3 scripts/dev/adb_session_trace.py call latest <callId> [--attempt 1]
python3 scripts/dev/adb_session_trace.py message latest <messageId>

# 5. 增量拉取运行期诊断事件
python3 scripts/dev/adb_session_trace.py recent --since 0 --limit 200
```

也可以直接调用设备端 `DiagnosticDumpProvider`（仅 `DUMP` 权限可访问、`android:exported="false"`）：

```bash
adb shell dumpsys activity provider com.promenar.infinity/com.promenar.infinity.startup.diagnostics.DiagnosticDumpProvider --help
adb shell dumpsys activity provider com.promenar.infinity/com.promenar.infinity.startup.diagnostics.DiagnosticDumpProvider --trace latest --format text
adb shell dumpsys activity provider com.promenar.infinity/com.promenar.infinity.startup.diagnostics.DiagnosticDumpProvider --threads
```

脱敏与安全边界：Sideload 正式版与 Debug 版在同时开启开发者模式与「ADB 实时调试桥」后，开放本地 ADB 脱敏正文与深层类型保真 JSON 入参/回执，涵盖普通会话与剧场房间（含 `sessions` 合并列表、剧场活跃分支私聊消息、思考过程 `reasoning`、同步回合、状态板工具载荷及防剧透锁定房间业务正文）；Play 正式版自动走 `distribution_policy` 省略，应用内分享导出仍维持严格模式。密钥工具（`request_secret` / `show_secret` / `capture_secret` 及保密回执）始终硬省略，普通持久化文本先全量清洗凭据再裁剪。新增或改动核心业务逻辑、工具契约或持久化字段时，应同步检查并更新诊断导出覆盖度。

---

## 技术栈概览

| 层级 | 核心技术 |
|---|---|
| 应用与界面 | Kotlin、Jetpack Compose、Material 3、MVVM / Coroutines / Flow |
| 本地存储与检索 | Room、SQLite FTS5、向量检索与知识图谱 |
| 内置原生运行时 | Alpine Linux (`proot`)、CPython 3.14、QuickJS、FFmpeg 9.1 + x264、Tailscale (`tsnet`)、Sherpa-ONNX、llama.cpp |
| 安全与加密 | Android Keystore、AES-256-GCM、PBKDF2-HMAC-SHA256 |
| 构建与发行 | Gradle Configuration Cache、R8、GitHub Actions、Astro |

进一步架构参考：[docs/ARCHITECTURE.md](../ARCHITECTURE.md) · [docs/design-system/README.md](../design-system/README.md) · [docs/distribution-builds.md](../distribution-builds.md) · [docs/release-notes-style.md](../release-notes-style.md)
