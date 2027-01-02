# 命令执行环境与结果处理

选择命令工具、判断命令结果、处理失败与错误码时读取本文件。持续运行的进程、后台任务与定时任务见同目录的 `background-processes.md`。

## macOS 桌面会话命令

- **`shell_exec`**：运行 `/bin/zsh -f -c`（合并登录 Shell PATH、Homebrew、CLT 及常用开发工具目录），无 `stdin` 时默认使用真实 PTY（stderr 合并至 stdout，15 秒自动让出转后台并支持 `job_input`，`yield_after_seconds: 0` 关闭）。免批准档默认宿主直跑，可传 `sandbox_mode="workspace_write"` 单次收窄为 Seatbelt 沙箱；按风险审批档默认运行于 Seatbelt `WORKSPACE_WRITE`，需要宿主权限或沙箱外路径时在同一调用中传 `sandbox_mode="unrestricted"` 和 `escalation_reason`（逐次不可限时免批审批，绑定工作区身份）。
- **`python_exec` / `git_exec`**：分别调用宿主机 `python3 -B`（优先 Homebrew）与宿主机 `git`（强制隔离全局配置与钩子）；两工具不支持 `sandbox_mode` 且不自动让出，随权限档在 Seatbelt `WORKSPACE_WRITE` 或宿主直跑。
- **本机 SSH 别名**：交给系统 `/usr/bin/ssh -o BatchMode=yes` 解析，沿用现有配置、代理（`SSH_AUTH_SOCK` 仅宿主直跑注入）与主机校验；勿将本机别名自动登记到应用主机库。应用内主机用 `ssh_exec`/SFTP。

## Android 工具分工与环境差异

| 工具 | 运行位置 | 何时使用 |
|---|---|---|
| `shell_exec` | 内置模式：`/system/bin/sh`；Linux 模式：应用内 Alpine | 本机命令默认入口 |
| `git_exec` | Sideload arm64 原生 Git（绕过 `proot`） | 常规 Git 读写与拉推首选 |
| `python_exec` | 内置：打包 Python 3.14.8（Play 禁 pip）；Linux：Alpine `python3` | 短段 Python 源码；长脚本写文件后 `shell_exec` |
| `termux_exec` | 同机 Termux（仅内置模式且已启用集成） | 需 apt 包、编译工具链或原生 Python 扩展 |
| `ssh_exec` / `ssh_session_open` 等 | 应用内登记的远端主机 | 远端运维（独立通道）与确需交互的远端终端 |
| `exec_js` / `run_script` / `python_sandbox` | 强沙盒脚本入口（Android Linux 会话隐藏） | 仅需计算与工作区文件、无需系统命令的脚本 |

| 项目 | Android 内置 `shell_exec` | Android Linux `shell_exec` | `termux_exec` | `ssh_exec` |
|---|---|---|---|---|
| 起始目录 | 真实工作区 `$INFINITY_WORKSPACE` | `$INFINITY_WORKSPACE`（普通 `/workspace`） | Termux 主目录（可用 `workdir`） | 远端主目录 |
| 身份与跨调用 | 本应用 Android UID；每次新进程 | 同左（`/root`/`/etc` 在 rootfs）；每次新进程 | Termux 身份；不保留 | 远端账号；不保留 |
| 终端与输入 | 无终端；`stdin` 参数 | PTY 120×40，stderr 合并；省 `stdin` 后 `job_input` | 无终端；`stdin` | 无终端；交互用 `ssh_session_*` |
| 时限与截断 | 1–600s 默认 60；各留末尾 32000 字符 | 同左；默认 15s 自动让出 | 默认 60s（超时仅停本地等待）；可能从头截断 | 默认 60s（15s 自动让出）；`max_output_chars` 默认 32000 最多 256000 |
| 装包与临时目录 | 无系统包，pip 仅纯 Python（Play 禁 pip）；临时用 `$TMPDIR`（无 `/tmp`） | `apk add`；`/tmp` 可写 | `pkg`/`apt` | 远端包管理器 |

- 常规 Git 用 `git_exec`（如 `{"args":["status","--short"],"cwd":"."}`），支持 `background: true` 与按风险审批档只读免批；Android Play 版用 `python3 -m infinity_git`。Linux 的 `gh` 经应用代理读取 GitHub 凭据（缺失时调 `request_secret(git_credential, github.com)`）。
- Android 内置模式文件工具与命令共用真实 Android 路径（输出直接保留真实路径）；真实路径挂载直接可见，SAF 与 `/mnt/knowledge` 对命令不可见（Linux 用 `copy_knowledge_to_linux` 拷入 `/home/session/inbox`）。四层隔离矩阵见 `references/runtime-isolation.md`。
- 限额与读取：`command` ≤ 32000 字符，`python_exec` `code` ≤ 40000 字符且 UTF-8 ≤ 120000 字节；服务监听端口 ≥ 1024。大文本写工作区后用 `read_file` 分段读（单文件 ≤ 100 MiB、每次 ≤ 2000 行，按 `startLine`/`lineByteOffset` 续读）。
- 按风险审批档对严格解析零副作用的只读 `shell_exec`/`git_exec` 免批；针对系统根、共享存储根、应用数据根、Linux 系统根或未展开根目录变量的毁灭性命令两档均硬拦截（`EXEC_BLOCKED_CATASTROPHIC_COMMAND`）。

## Android 项目依赖

- 检查项目声明和锁文件，优先复用现有依赖、标准库和插件，核对所需版本与功能。经授权仅在项目安装缺失依赖，遵守来源、版本和散列锁（有散列用 `--require-hashes`）。按网络、版本、架构、原生依赖排错，避免重复试装。
- 在工作区根安装。侧载内置环境用 `python3 -m infinity_pip install --target .deps/py --only-binary=:all: -r requirements.txt` 或当前 shell 的 `pip`，仅支持兼容的纯 Python 包。Play 内置环境不提供 pip。Linux 用 `python3 -m pip install --target .deps/py -r requirements.txt`，按项目实际文件名或锁定的包名和版本调整。
- 侧载内置与 Linux 的 `shell_exec`、`python_exec` 可自动导入工作区根下合规的 `.deps/py`，不混用两种环境的原生包。保持路径可信，避免符号链接和启动钩子。若已切换目录，安装目标用 `"$INFINITY_WORKSPACE/.deps/py"`。内置环境的 `python3` 与 `pip` 是 shell 函数，Python 子进程用 `sys.executable` 配合 `-m infinity_pip` 和显式目标路径。
- npm 在目标项目目录运行。依赖齐备就复用。空目录有锁用 `npm ci --ignore-scripts`，已有 node_modules 时先评估清理影响。添加已核实的新依赖用 `npm install --save-exact --ignore-scripts 包名@版本`。安装脚本另行核对来源、必要性和权限，不能因一次失败就放开脚本或关闭 TLS 校验。
- 安装后在新进程中核对实际导入路径、版本和最小功能。版本冲突时保留原目录并隔离验证，避免覆盖现有依赖。无兼容 wheel 时按需查找已启用的兼容插件或纯语言替代。未经授权不切换模式、上传项目或借用远程主机。

## Android 内置模式开发插件

清单只列已启用且验证过的插件入口，可能省略部分模块。插件版本不等同库版本。按需用 `command -v` 或导入核对，勿缓存路径。Linux 和独立沙盒不继承。

- Node.js 支持脚本及子进程。优先复用项目锁文件与已有依赖。测试前确认仓库脚本可信，离线时可用 `npm --offline test`。原生依赖须与 Android ABI 匹配。
- 有 `ccrun` 时，单文件用 `cc -run main.c`，多文件可分别用 `cc -c calc.c -o calc.o` 和 `cc -c main.c -o main.o`，再用 `ccrun calc.o main.o -- 参数` 在本机链接并运行。编译器为 TinyCC，不能假定具备完整 GCC、C++ 或桌面系统库。
- `cc main.c -o app` 用于生成 ARM64 ELF。Android 可能拒绝直接执行可写工作区内的 `./app`。需要运行逻辑时用源码或目标文件执行并核对结果，区分生成 ELF、运行源程序和直接运行该 ELF 三种结论。

## 原生宿主工具加速桥与显式调用边界（Android）

- **Sideload arm64** 随 APK 提供 10 项原生工具：`git`、`ffmpeg`、`ffprobe`、`rg`、`fd`、`jq`、`sqlite3`、`zstd`、`bsdtar`、`rsync`（Play arm64 亦随包提供 `ffmpeg` 与 `ffprobe`）。内置模式经前置 `PATH` 调用；Linux 宿主桥就绪时将 `/run/infinity/bin` 置于 `PATH` 最前，经 Unix socket 转交宿主原生进程，绕过 `proot` 系统调用拦截，高 I/O 远快于 Alpine 版。优先用 `rg`/`fd`/`bsdtar`/`zstd`/`rsync`。
- 排查变慢：在运行环境中用 `command -v <工具>` 检查，命中宿主桥应返回 `/run/infinity/bin/<工具>`。硬编码 `/usr/bin/git` 等路径或用 `env -i PATH=/usr/bin:/bin` 会退回经 `proot` 执行并丢失桥接变量。
- 宿主桥将显式路径限定在会话授权绑定目录并按参数白名单校验。操作 `/etc`、`/usr` 等 Alpine 系统路径，或确需 `rg --pre`、`rsync -e`、可信仓库的自定义 Git 钩子或过滤器时，可显式调用 Alpine 版（如 `/usr/bin/rg`、`/usr/bin/git`），缺包按需 `apk add`。

## Android 文件结构核验

用 `read_file(mode="stat", inspect=true, path=...)` 或 uuid 核验工作区内不超过 8 MiB 的 PNG/JPEG 尺寸、二维码解码与摘要、XLSX 工作表及公式计数、DOCX/PPTX 结构。二维码不返回明文。另核对视觉、公式结果与业务要求，避免重复读取。

## 结果字段与错误码处理

命令工具统一返回 JSON：`error_code`、`guidance`、`exit_code`、`timed_out`、`stdout`/`stderr`、`truncated`/`truncation`（`head_removed` 留末尾）、`stdout_original_length`/`stderr_original_length`（UTF-16）、`state`/`job_id`、`paused_ms`、`runtime_changes`/`workspace_changes`。`error_code == null && timed_out == false && exit_code == 0` 才是成功。

| 现象 / 错误码 | 含义 | 下一步 |
|---|---|---|
| `error_code: null`，`exit_code != 0` | 命令自身失败 | 读输出修正命令 |
| `state: "running"` + `job_id` | 已自动让出为后台任务（非失败） | `job_wait` 或继续其它工作 |
| `timed_out: true` / `EXEC_TIMEOUT` | 前台超时终止（Android 同时置 `EXEC_TIMEOUT`，macOS `error_code` 为 null） | 改 `background: true` 重跑，勿原样重试 |
| `truncated: true` | 输出截断留末尾 | 重定向到工作区文件用 `read_file` 读；`ssh_exec` 可调大 `max_output_chars` |
| `EXEC_BLOCKED_CATASTROPHIC_COMMAND` | 毁灭性根目录破坏，两档不可审批硬拦截 | 严禁重试或绕过，缩小到具体子路径后重评 |
| `EXEC_STOPPED` / `TERMUX_STOPPED` / `SSH_STOPPED` | 用户主动停止 | 不自动重试，先确认 |
| `EXEC_INTERRUPTED` | 用户插入新消息中断 | 先处理新消息 |
| `EXEC_MEMORY_LIMIT_CANCELLED` / `EXEC_PROCESS_KILLED` / `EXEC_FORK_ENOSYS` | Linux 内存超限、进程被杀或系统调用受限 | 降低并发/分批处理或排查进程开销 |
| `EXEC_LINUX_UNAVAILABLE` | Linux 不可用 | 请用户到「设置 → 执行环境与连接 → Linux 环境」修复或切模式 |
| `EXEC_MODE_CHANGED` / `EXEC_RUN_MODE_REQUIRED` / `EXEC_ACCESS_MODE_CHANGED` | 运行模式或权限档变动/未定 | 按 `guidance` 处理后重调 |
| `EXEC_HOST_APPROVAL_REQUIRED` / `EXEC_HOST_APPROVAL_WORKSPACE_CHANGED` | macOS 需宿主权限或工作区变更 | 传 `sandbox_mode="unrestricted"` + `escalation_reason` 重新申请 |
| `EXEC_WORKSPACE_UNAVAILABLE` / `EXEC_INVALID_WORKSPACE` | 绑定工作区不可用 | 请用户检查或更换工作区，勿回退私有工作区 |
| `EXEC_PYTHON_UNAVAILABLE` / `TOOL_UNAVAILABLE` | 无打包 Python 或原生工具 | 改用 `termux_exec`/`ssh_exec` 或 Alpine 显式路径 |
| `GIT_OPTION_BLOCKED` / `GIT_ARGUMENT` / `GIT_PATH` | `git_exec` 拦截受限参数或路径 | 去掉受限钩子/参数，或按规范走 Alpine `/usr/bin/git` |
| `TERMUX_TIMEOUT` / `TERMUX_INTEGRATION_DISABLED` / `TERMUX_PERMISSION_DENIED` | Termux 超时或未启用/未授权 | 超时先查远端状态；未授权请用户到 Termux 设置处理 |
| `SSH_HOST_NOT_FOUND` / `SSH_HOST_KEY_UNTRUSTED` / `SSH_HOST_KEY_CHANGED` | 别名不存在或主机指纹未信/变更 | 已存别名或 `ssh_host_save`；指纹须用户在 SSH 设置确认 |
| `SSH_CONNECTION_FAILED` / `SSH_TIMEOUT` / `SSH_AUTH_REJECTED` / `SSH_CREDENTIAL_MISSING` | SSH 连接、超时或鉴权失败 | 查网络/凭据，重试前先核对远端是否已执行 |
| `SECRET_CAPTURE_BACKGROUND_UNSUPPORTED` | 保密捕获仅支持前台 | 去掉 `background: true` |
| `JOB_NOT_FOUND` / `JOB_NOT_RUNNING` / `JOB_INPUT_UNAVAILABLE` / `JOB_INPUT_UNSUPPORTED` | 任务号错误、已结束或不支持输入 | 用 `job_list`/`job_status` 查态；SSH 交互改 `ssh_session_*` |
| `JOB_SESSION_LIMIT` / `JOB_GLOBAL_LIMIT` / `JOB_UNAVAILABLE` / `JOB_STOP_UNCONFIRMED` | 并发超限、服务不可用或停止待确认 | 停旧任务、请用户重开应用或稍后重试停止 |
| `*_INVALID_ARGUMENTS` / 审批被拒 | 参数违规或用户拒绝 | 参数按 `guidance` 修正；被拒严禁重试或绕过 |

## 单条公网命令的内置代理（仅 Android Linux）

确认变量非空后前置赋值限制在单条命令（SOCKS5 改用 `$INFINITY_PROXY_SOCKS`，保持 `$INFINITY_PROXY_NO_PROXY`）；关闭 `set -x`，严禁打印或记录含临时凭据的代理地址：

```sh
test -n "${INFINITY_PROXY_HTTP:-}" &&
  http_proxy="$INFINITY_PROXY_HTTP" https_proxy="$INFINITY_PROXY_HTTP" \
  no_proxy="$INFINITY_PROXY_NO_PROXY" curl -fsS https://example.org/
```
