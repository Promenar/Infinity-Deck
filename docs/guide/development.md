# 开发构建、测试门禁与发行流程

> 所属：[使用指南](README.md)

当前源码版本位于 `native-ui/app/build.gradle.kts`（当前为 **`v0.102.1-beta` / `versionCode 299`**），完整渠道说明与底层原生依赖细节见 [发行渠道构建说明](../distribution-builds.md)。

---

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

# 2. Android 侧载渠道多进程并行单元测试（native-ui 目录）
cd native-ui
./gradlew :app:testSideloadDebugUnitTest

# 3. 多进程并行截图基线校验（仓库根）
python3 scripts/ci/validate-screenshots-parallel.py

# 4. 侧载渠道静态 Lint 与 Debug 打包（native-ui 目录）
cd native-ui
./gradlew :app:lintSideloadDebug
./gradlew :app:assembleSideloadDebug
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

在应用「设置 → 开发者选项」中开启开发者模式与「ADB 实时调试桥」后，可通过 USB ADB 获取严格清洗凭据的诊断与轨迹数据：

```bash
adb shell dumpsys activity provider com.promenar.infinity/.startup.diagnostics.DiagnosticDumpProvider --recent --since 0
adb shell dumpsys activity provider com.promenar.infinity/.startup.diagnostics.DiagnosticDumpProvider --sessions
adb shell dumpsys activity provider com.promenar.infinity/.startup.diagnostics.DiagnosticDumpProvider --trace latest
adb shell dumpsys activity provider com.promenar.infinity/.startup.diagnostics.DiagnosticDumpProvider --threads
```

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
