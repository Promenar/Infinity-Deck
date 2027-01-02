# 开发构建、测试门禁与发行流程

> 所属：[使用指南](README.md)

当前源码版本位于 `native-ui/app/build.gradle.kts`（当前为 **`v0.174.0-beta` / `versionCode 443`，macOS `1.174.0`**），完整渠道说明与底层原生依赖细节见 [发行渠道构建说明](../distribution-builds.md)。

---

## macOS 桌面构建

在 Apple Silicon Mac 上运行下方第 5 组命令，可以生成 Infinity Deck 的 DMG。正式应用使用 `com.promenar.infinity.desktop`，沿用 `~/Library/Application Support/Infinity Deck` 的数据库、偏好及默认工作区，凭据保存在原有钥匙串服务中。更新应用无需重建工作区。

对照[桌面工作台](workspace-craft.md#桌面工作台)时，可在 `native-ui/` 执行 `./gradlew :desktopApp:run --args="--verification-fixture"`。临时示例会话提供任务计划、工具执行记录和可预览文档。日常使用请直接打开应用。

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

### 本机执行基准（Android 侧载）

打开开发者模式与 ADB 实时调试桥，保持应用在前台。使用单台已授权的设备，在仓库根运行以下命令。多设备时显式传入 `--serial`。输出为每轮一行的 JSON，命令不调用模型、不新建用户会话，不需要提供商配置。

```sh
python3 scripts/dev/adb_execution_bench.py --suite git --modes builtin linux
python3 scripts/dev/adb_execution_bench.py --suite standard
```

- `git` 在两种会话模式下调用同一个原生 Git，分别建立临时仓库并做 20 次本地克隆。验证显式分支、两次提交、索引、引用日志、工作树、文件内容以及拒绝覆盖已有目标。正常拒绝覆盖是预期行为。
- `standard` 默认按内置、Linux、Linux、内置运行。每轮做一次结构化克隆，执行三次短命令和三份固定的文件、源码、Git、JSON、XLSX、SQLite、FLAC、npm、C 编译、ZIP 模块及 rg 样本。耗时均为毫秒。每项的 `Ok0` 至 `Ok2` 为三次结果，只有成功项包含对应的 `Ms` 值。缺少 npm、cc 单独报告，已检测到但运行失败仍算失败。导入检查仅代表测试环境，内置用户站点未加载。Linux 使用设备已安装的运行环境及隔离的临时主目录。
- 协议为诊断 Provider 的 `--bench`，仅接受 arm、start、status、cancel、close 和固定样本枚举。保留 DUMP 权限和现有开关要求，未导出 Provider，未增加端口。每个进程同时只允许一份有效期 15 分钟的测试授权、一个活动任务，最多登记 32 个任务号。宿主脚本在退出时关闭授权，关闭任一应用开关也会撤销授权。重复提交同一任务号只读取已有状态。取消后应等执行器退出再开始下一轮。
- 所有样本都在应用缓存下新建临时工作区，复用生产执行器，不挂载用户会话、技能目录或密钥，不接收外部命令、项目路径和自定义脚本。正常结束或取消会清理临时目录。应用进程被系统强制终止时，任务状态不跨进程保留，残留测试文件可能留在缓存中。不要在实际任务执行或设备过热时比较耗时。

### Android 内置交互终端与独立运行实验

内置模式的 `shell_exec` 默认使用管道。交互命令显式指定 `interactive: true`，不能同时给出 `stdin` 或 `capture_secret`。可配合 `background: true` 获取任务号，或等前台让出后用 `job_input` 输入普通文本。审批沿用会话的命令授权，禁止输入密码与密钥。终端合并输出，启动失败不会重新执行命令。内置与 Linux 共享包内终端库，内置不需要 Linux 根目录或外部终端应用。

执行基准的 `standard` 在内置模式额外验证一次交互输入与回显。共同耗时 `elapsedMs` 不含 `ptyMs`，新样本要求 `ptyOk=1`。旧版本没有终端指标，不能据此认定支持交互。Linux 的宿主工具路径与小文件读写路径不同，单项结果要分开看。

在 `native-ui/` 下运行以下命令创建两个独立的侧载调试身份。每次构建后先安装对应的调试与测试 APK，再运行准备测试。设备需要充足空间，Linux 组会在实验应用内配置独立运行环境并下载可选依赖。

```sh
for mode in bare linux; do
  ./gradlew -Pinfinity.executionLab="$mode" :app:assembleSideloadDebug :app:assembleSideloadDebugAndroidTest
  adb install -r app/build/outputs/apk/sideload/debug/app-sideload-debug.apk
  adb install -r app/build/outputs/apk/androidTest/sideload/debug/app-sideload-debug-androidTest.apk
  id="com.promenar.infinity.debug.${mode}lab"
  adb shell am instrument -w -e class com.promenar.infinity.data.exec.ExecutionLabDeviceTest "$id.test/androidx.test.runner.AndroidJUnitRunner"
  adb shell am start -W -n "$id/com.promenar.infinity.MainActivity"
  target=linux
  if [ "$mode" = bare ]; then target=builtin; fi
  python3 ../scripts/dev/adb_execution_bench.py --app-id "$id" --modes "$target" "$target"
done
```

仅上述两种测试身份的准备测试会开启各自的开发者选项和诊断桥。无 Linux 组构建时排除 proot 及 Alpine，测试核对原生目录、安装包和根目录。可选 `-Pinfinity.labFixtures=true` 仅随 bare 调试身份引入开发者自行准备的 `app/build/executionLab/{jniLibs,assets,test}`，默认关闭。只使用已核验的本地测试文件。实验结束移除本次使用的实验应用及测试组件。常规包的开发者开关、签名和原生载荷不变。

### 全局插件管理与分发

Android 侧载版通过官方签名目录发现独立插件。列表行尾可以安装、更新和取消下载，点标题查看详情。目录与下载优先走已运行的内置代理，未运行时直接连接。系统安装后需全局启用，内置 Shell 与 Python 调用时复核插件，纯聊天和工具授权保持不变。可在需审批的工作区执行中复用已核验的 `.deps/py`。按需使用文件工具的结构核验功能。项目锁定与依赖回退仍是独立规划能力。制作、签名与验证见[插件分发说明](../plugin-distribution.md)。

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
