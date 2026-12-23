# 运行时架构与可读写隔离契约

本文件定义 Infinity Deck 双端（Android / macOS 桌面端）执行后端、路径体系、临时目录、离线画布与安全边界的统一事实源。排查路径不可见、权限拒写、命令硬拦截或跨端差异时按本表核对。

## 一、四层隔离分级（Android 与 macOS 桌面端对照）

| 层级 | 工具 / 载体 | Android 进程与边界 | macOS 桌面端进程与边界 |
|---|---|---|---|
| 1. 强沙盒层 | `exec_js`、`run_script`、`python_sandbox`；离线会话画布 | 前三者在 `isolatedProcess="true"` 进程 `:script_runtime` 运行（Linux 会话隐藏），零本地直访、零外网；画布运行于离线 WebView（`CANVAS_CSP` 禁止全部非 `data:` 外链；脚本需 WebView ≥ 152） | `exec_js`/`run_script` 为进程内 `QuickJsScriptEngine`；`python_sandbox` 走宿主 `/usr/bin/python3 -I -B` + Seatbelt `READ_ONLY` + `denyNetwork`；画布运行于离线 `WKWebView`（同 `CANVAS_CSP` 零外链） |
| 2. 统一路径与规则层 | 文件工具（`read_file`/`write_file`/`patch_file`/`diff_file`/`create_*`/`move_file`/`delete_file`/`list_files`/`search_files`）、媒体与画布存取 | **内置模式**与命令共用真实 Android 路径（工作区内支持无前导 `/` 相对路径，仅 `/mnt/knowledge`、SAF、SFTP 保留虚拟前缀）；工作区外合法写改按风险档 L1 审批；关键运行数据开放只读自诊断并硬拒写删；`infinity_encrypted_secrets.xml*` 全硬拒。**Linux 模式**统一 Linux 路径 | 当前经 `MountedWorkspaceSkill` 使用工作区虚拟路径 `/` 与 `/mnt/<别名>`（支持经 `request_knowledge_access` 挂载 `/mnt/knowledge`、真实目录与 SFTP 挂载，无 SAF）；应用密钥存 macOS Keychain，应用数据目录位于 `~/Library/Application Support/Infinity Deck/` |
| 3. 暂存隔离层 | ComfyUI 提交器（`comfy_save_submitter` 干跑、`comfy_run_workflow`） | Linux 就绪走 Alpine `proot`（仅绑 `/mnt/comfy_run` 与 `/mnt/comfy_stage`），其余走打包 Python 3.14；宿主机通过 `127.0.0.1` 回环鉴权代理（`COMFY_HOST_URL`、`NO_PROXY=127.0.0.1,localhost`）零接触凭据 | 在临时运行目录调宿主机 `python3 -B`（优先 Homebrew）；**当前无回环鉴权代理**，仅免认证主机可跑 Python 提交器，带认证主机须走内置 API JSON 工作流 |
| 4. 命令与外部层 | `shell_exec`、`python_exec`、`git_exec`、`termux_exec`、`ssh_exec` | 内置与 Linux 均以本应用 Android UID 运行（无内核路径沙盒），Linux 经 `proot` 收拢视图；`termux_exec` 用 Termux 身份；`ssh_exec` 在远端。两档均硬拦截毁灭性根目录命令（`EXEC_BLOCKED_CATASTROPHIC_COMMAND`）；继承 Tailnet 代理与 Git/`gh` 凭据代理 | `shell_exec`（`/bin/zsh` PTY）、`python_exec`、`git_exec` 受 macOS **Seatbelt** 三档（`READ_ONLY` / `WORKSPACE_WRITE` / `UNRESTRICTED_HOST`）保护：沙箱内拦截 `~/.ssh`、`~/.aws`、`~/.gnupg`、`~/Library/Keychains` 及应用数据目录，仅开放工作区、`$TMPDIR`、构建缓存白名单与用户自定义授权目录；同受 `EXEC_BLOCKED_CATASTROPHIC_COMMAND` 硬拦截 |

## 二、Android 路径与挂载可见性矩阵

| 目标对象 | 内置：文件工具 | 内置：命令 | Linux：文件工具 | Linux：命令 | ComfyUI 提交器 |
|---|---|---|---|---|---|
| 主工作区 | 真实规范路径（`$INFINITY_WORKSPACE`）或无前导 `/` 相对路径 | 同左（输出保留真实路径） | `/workspace`（目录工作区用绑定路径） | `/workspace`（`$INFINITY_WORKSPACE`） | 不可直访；仅读宿主暂存输入 |
| 会话私有空间 | 真实规范路径（未绑目录时即主工作区） | 同左 | `/home/session`（独立于 rootfs，重置不删） | `/home/session` | 不可直访 |
| 临时目录 | 可按真实 `$TMPDIR` 读 | `$TMPDIR`（`cacheDir/exec-tmp`；无 `/tmp`） | `/tmp`（rootfs 内） | `/tmp` 可写 | `BUILTIN_PYTHON` 用 `runDir/tmp`；`LINUX` 用 `/mnt/comfy_run/tmp` 与 `/tmp` |
| 真实路径外部挂载 | 直接用设备真实路径（禁 `/mnt/<别名>`） | 同左 | `/mnt/<别名>` | `/mnt/<别名>` | 不可直访 |
| SAF 授权目录 | `/mnt/<别名>` | 不可见 | 不可见 | 不可见 | 不可直访 |
| 远程 SFTP 挂载 | `/mnt/<别名>`（读/列；写改走 `remote_mount_*`） | 不可见 | `/mnt/<别名>`（同左） | 不绑定 proot（不可见） | 不可直访 |
| 知识库（资料库） | 经 `request_knowledge_access` 为 `/mnt/knowledge`（`.wav` 只读） | 不可见 | 同左 | **不挂载**；用 `copy_knowledge_to_linux` 拷入 `/home/session/inbox` | 不可直访 |
| 用户级 / 项目级技能 | `files/agent_skills/<名>` / `<工作区>/.agents/skills/<名>` | `$INFINITY_SKILLS`（禁命令绕批） | `/mnt/skills/<名>` / `<工作区>/.agents/skills/<名>` | `$INFINITY_SKILLS`（禁命令绕批） | 仅 `skill_import` 拷入快照 |
| 内置只读技能 | 仅 `activate_skill` / `read_skill_file` 可读；写入硬拒 | 无磁盘目录 | 同左 | 无磁盘目录 | 不可直访 |
| 关键运行数据 / 密钥 | 非密钥开放**只读自诊断**、写删硬拒；`infinity_encrypted_secrets.xml*` 全硬拒 | 改前须书面同意；禁读密钥 | 不可见 | 不可见 | 不可直访 |
| Linux rootfs | 不可见 | 不可见 | 可读；写入按风险档审批；媒体保存只读 | 读写；`/root` 不入备份、重置清空 | 仅 `LINUX` 可见，勿存状态 |

**macOS 桌面端数据路径对照**：应用数据根 `~/Library/Application Support/Infinity Deck/`，数据库 `db/infinity_v2.db`，偏好 `preferences/`，非备份 `no-backup/`，私有工作区 `workspaces/`，用户技能 `agent_skills/`（`$INFINITY_SKILLS`），日志 `~/Library/Logs/Infinity Deck`，缓存 `~/Library/Caches/Infinity Deck`。

## 三、关键运行时特性与硬防线

1. **真实路径唯一写法（Android 内置）**：工作区内用无前导 `/` 相对路径或完整真实路径；严禁已废除的伪前导 `/`（如 `/notes/a.md`、`/skills/...`、`/session/...`）。内置模式无 `/tmp`，临时文件一律写 `$TMPDIR` 或工作区子目录。
2. **毁灭性根目录硬拦截（`EXEC_BLOCKED_CATASTROPHIC_COMMAND`）**：双端两档均在策略层与执行层双重拦截针对 `/`、`/sdcard`、`/storage/emulated/0`、应用数据根、Linux 系统根、`~` 或未展开根目录变量的毁灭性命令，绝不弹审批卡。
3. **原生宿主工具桥（Android 10 工具）**：**Sideload arm64** 提供 `git`、`ffmpeg`、`ffprobe`、`rg`、`fd`、`jq`、`sqlite3`、`zstd`、`bsdtar`、`rsync`（Play arm64 亦含 `ffmpeg`/`ffprobe`）。Linux 宿主桥就绪时经 `PATH` 首位 `/run/infinity/bin` 与 Unix socket 绕过 `proot` 加速（常规 Git 用 `git_exec`，Play 用 `infinity_git`）。用 `command -v` 检查入口，避免硬编码 `/usr/bin/git` 或 `env -i PATH=/usr/bin:/bin`。操作 `/etc`、`/usr` 或需 `rg --pre`、`rsync -e`、自定义 Git 钩子/过滤器时显式调 Alpine 版，缺包 `apk add`。宿主桥校验对端 UID 与当前命令或终端租约，租约关闭即回收宿主进程组；因同 UID 共享应用数据访问权限，须严格在授权范围内操作。
4. **离线会话画布与聊天气泡富卡片边界**：
   - 会话画布（`canvas_create` / `canvas_update`）在双端均受 `CANVAS_CSP`（`img-src data:; font-src data:; media-src data:; connect-src 'none'`）严格隔离，**无法联网也无法拉取工作区 URL**，样式、脚本与资源必须内嵌（单页上限 1 MiB UTF-8，保留近 10 版；Android 需 WebView ≥ 152 才执行脚本）。`https://workspace-media.infinity.invalid/workspace/...` 仅限聊天气泡中的**内联 HTML 富内容卡片**只读拉取工作区媒体，不可用于画布。
   - 多屏原型（`kind: "prototype"` + `infinity-screen:屏幕ID`）**不生成工作区 HTML 镜像**（`workspace_path` 为 null）；单页 `page` 镜像支持文件工具回写同步。小改用 `patches`（`find` 唯一 + 最新 `expected_version`）。当前画布 `window.infinity.insertText(text)` 可追加最多 8000 字符至草稿（预览与历史版不可用）。
5. **Android Linux 内置代理**：内置代理运行时，Alpine 进程可按需读取 `$INFINITY_PROXY_HTTP`、`$INFINITY_PROXY_SOCKS`（`socks5h`）与 `$INFINITY_PROXY_NO_PROXY`（保留回环/私网/Tailnet）；用 `test -n "${INFINITY_PROXY_HTTP:-}"` 检测，严禁打印或记录临时凭据。
