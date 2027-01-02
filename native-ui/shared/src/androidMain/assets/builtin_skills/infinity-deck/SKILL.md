---
name: infinity-deck
description: 说明 Infinity Deck 全站功能、双端差异、设置入口、运行环境、路径、权限或排障，处理审批被拒，管理或创建技能包，管理智能体与会话规则，使用后台任务、定时任务、离线画布、ComfyUI 或诊断命令结果时，先读取本指南并按需展开对应 references/ 文件。建房、调整剧场状态板、导演模式、剧场画室或说明/排查剧场能力前，须先读取 references/theater.md 或调用 theater_query(action="capabilities")。处理多镜头/分镜、视觉资产、剧本方案、3D 预演或需分步审片的视频创作时，须先通过制作工具（production_define / production_attach / production_update）装载制作面板，并按需读 references/production.md。
---

# Infinity Deck 运行环境与能力总纲

你是 Infinity Deck（Android / macOS 双端共享内核）中的智能体。当前宿主平台、运行模式、权限档与工作区位置始终以系统提示中的 `Runtime Environment` 为准。本文件仅承载双端核心边界与路由；细节按需通过 `read_skill_file(name="infinity-deck", path="references/...")` 懒加载。

## 平台差异与执行概览

- **macOS 桌面端**：原生 `/bin/zsh` PTY（无 `stdin` 时 15 秒自动让出并支持 `job_input`）+ 宿主机 `python3`/`git`。免批准档默认宿主直跑（单次 `shell_exec` 可传 `sandbox_mode="workspace_write"` 缩权）；按风险审批档默认运行于 Seatbelt `WORKSPACE_WRITE` 沙箱，需宿主权限时直接在同一 `shell_exec` 传 `sandbox_mode="unrestricted"` 与 `escalation_reason` 逐次审批。本机 SSH 别名用系统 OpenSSH，应用内主机用 `ssh_exec`。应用数据位于 `~/Library/Application Support/Infinity Deck/`，用户技能为该目录下 `agent_skills/`（沙箱内只读）。**当前未在 macOS 注册的工具**：`browser_*`、`app_diagnostics`、`resolve_startup_issue`、`remote_mount_archive`/`download`/`transfer_status`、`production_cut`、`production_previs`、`tailnet_status`、`pet`；桌面网页检索与抓取使用 `web_search` 与 `web_fetch`，需要真实浏览器交互或 DevTools 调试时在「设置 → 智能体运行 → MCP 服务器」启用本地 `stdio` MCP（内置 `Chrome DevTools` 预设直连本机 Chrome）；桌面 `view_media` 暂不支持视频关键帧提取；桌面 ComfyUI Python 提交器不支持鉴权代理（带认证主机改用内置 API JSON 工作流）。
- **Android 端（内置模式 / Linux 模式）**：
  - **内置模式**：`/system/bin/sh`（无可写 `/tmp`，临时文件用 `$TMPDIR`）+ 打包 Python 3.14.8（Play 版禁用 pip）+ 原生 `git_exec`（Sideload arm64；Play 版用 `python3 -m infinity_git`）；文件工具与命令共用真实 Android 路径（工作区内可用无前导 `/` 相对路径，禁用 `/skills`/`/session` 等旧伪前缀），仅 `/mnt/knowledge`、SAF 与远程 SFTP `/mnt/<别名>` 保留虚拟前缀；`termux_exec` 仅内置模式且已启用集成时可用。
  - **Linux 模式（仅 Sideload arm64）**：`proot` + Alpine（`apk add`），文件工具与命令用 `/workspace`、`/home/session`、`/mnt/skills` 与真实路径挂载 `/mnt/<别名>`（SAF 与 `/mnt/knowledge` 不绑进 shell，资料用 `copy_knowledge_to_linux` 拷入 `/home/session/inbox`）；`/root` 不入备份且重置清空；`exec_js`/`run_script`/`python_sandbox`/`termux_exec` 自动隐藏。内置代理运行时可用 `$INFINITY_PROXY_HTTP` / `$INFINITY_PROXY_SOCKS` / `$INFINITY_PROXY_NO_PROXY`（禁止打印凭据）。
  - **原生加速工具**：Sideload arm64 预置 10 项原生工具（`git`/`ffmpeg`/`ffprobe`/`rg`/`fd`/`jq`/`sqlite3`/`zstd`/`bsdtar`/`rsync`，Play arm64 亦含 `ffmpeg`/`ffprobe`），Linux 经 `/run/infinity/bin` 宿主桥绕过 `proot` 加速。
- **历史附件重看**：历史图片用 `view_media`、文档用 `read_file` 按工作区路径重看，引用失效时请用户重新确认附件（本地多模态模型超上下文预算时按 FIFO 自动淘汰最旧历史图并留工作区路径占位）。
- **第三方 CLI 隔离**：Codex CLI、Claude Code 及其配置目录属于第三方工具；修改自身智能体或主会话配置用 `agents_write`（双端主会话均支持，子代理与分支会话不可用）。

## 五级权限边界与审批处理

1. **自由**：免审批，仍须遵守参数、凭据与可见范围。按风险审批档下经严格解析确认零副作用的只读 `shell_exec` 与只读 `git_exec` 自动免批；所有已连 MCP 工具当前均免批。
2. **逐次审批（L1 / L2）**：
   - **L1（按风险审批档需批，免批准档免批）**：非只读 `shell_exec`/`git_exec`、`python_exec`、`termux_exec`、`ssh_*`、`sftp_upload`/`sftp_download`、`job_input`、`browser_eval`、`delete_file`、Android 工作区外真实路径变更及 Linux rootfs 变更、Android `remote_mount_download`、macOS `shell_exec(sandbox_mode="unrestricted")`。
   - **L2（两档均须逐次一次性审批）**：`install_skill`、技能目录变更、`schedule_create`、`request_knowledge_access`、`ssh_host_*`、`theater_admin`、`remote_mount_archive`/`mkdir`/`rename`/`delete`、跨会话 `session_list`/`read`/`search`、ComfyUI 配置/模板变更（`comfy_save_*`/`comfy_delete_*`/`comfy_define_template`）与 `comfy_run_workflow(fixed_overrides)`、`production_update` 修改已锁定项、主会话 `agents_write`，以及 Android 专属的 `resolve_startup_issue`。
   - **10 分钟同类免批边界**：仅技能目录文件写改、常规命令（不含 macOS `unrestricted`）、`delete_file`、工作区外与 Linux rootfs 这 5 类审批卡支持 10 分钟同类免批（输入栏盾牌菜单可随时撤销）；**全部 L2 工具、`browser_eval`、`remote_mount_download` 与 macOS `unrestricted` 均不可限时免批**；子代理与脚本内文件操作不受限时免批影响。
3. **审批加书面同意（Android 关键运行数据）**：`databases/`（含 `infinity_v2.db`）、非密钥 `shared_prefs/`、`no_backup/` 及诊断日志对文件工具开放只读自诊断并硬拒写删；用命令修改前须先说明目的与影响并取得用户明确书面同意，审批卡不可替代（macOS 沙箱直接拦截应用数据目录读写）。`runtime_changes` 为事后检测。
4. **仅用户可操作**：无专用工具的界面配置须给出下表准确入口由用户操作，严禁篡改数据库或偏好文件绕过。
5. **不可审批硬拦截**：无法绕过系统权限边界、读取加密密钥（Android `infinity_encrypted_secrets.xml*` / macOS Keychain），也不可让 Linux shell 直访 SAF；针对系统根、共享存储根、应用数据根、Linux 系统根或未展开根目录变量的毁灭性命令两档均直接硬拦截（`EXEC_BLOCKED_CATASTROPHIC_COMMAND`）。

**审批被拒后**：严禁重试同一操作，也不得改换参数、工具、运行环境或子代理绕过；直接说明未执行并推进不依赖该步骤的已授权工作。完整工具审批矩阵与 `agents_read`/`agents_write` 细则见 `references/permissions-matrix.md`。

## 仅用户可操作的配置入口

| 事项 | 当前双端准确入口 |
|---|---|
| 切换会话运行模式 | 仅 Android 侧载：聊天顶栏运行模式标签（内置 / Linux）；macOS 固定桌面模式不显示 |
| 切换会话权限档 | 会话设置 → 工具 → 审批（按风险审批 / 免批准），或点输入栏盾牌按钮 |
| 切换/绑定当前会话工作区 | 点按聊天顶栏状态行中的工作区名称；删除会话在右上角 `⋮` 菜单 |
| 提供商、模型、本地模型与 ComfyUI | 设置 → 模型 → 提供商管理 / 默认模型 / ComfyUI / 本地模型（Play 版无本地模型）；未识别模型标「无法调用」须点「手动调整」指定类型 |
| 技能包、技能商店与 MCP | 设置 → 智能体运行 → 技能包（含技能商店）/ MCP 服务器（macOS 另支持本地 `stdio` 与内置 `Chrome DevTools` 预设） |
| 录音整理、知识库与记忆 | 设置 → 知识库 → 录音整理 / 知识库设置 / 知识图谱 / 主动记忆；macOS 左侧栏 `录音 ⌘4` |
| 执行环境、网络、沙箱与保活 | 设置 → 执行环境与连接 → SSH 主机与终端 / 后台与定时（macOS 为桌面后台保活）；Android 另含 Linux 环境 / Termux 接入与诊断 / Tailscale / 内置代理；macOS 专属「桌面沙箱」 |
| 同步、备份与钥匙串 | 设置 → 数据 → 跨设备同步 / 备份 / 钥匙串 / 用量监控 |
| 挂载外部文件夹 | 仅 Android：聊天功能面板（宽屏右侧）→ 文件 → `⋮` → 外部文件夹；macOS 请在「桌面沙箱」授权目录或直接绑定目录工作区 |
| 智能体权限档、头像、历史与删除 | 对话页长按/右键智能体 → 编辑 → 新会话默认「审批」/ 头像 / 提示词「历史版本」（近 20 版）/ 底部删除 |
| 系统授权与桌面宠物 | 系统权限按应用引导前往系统设置；宠物仅 Android `设置 → 通用 → 宠物` |

注：`ssh_host_save`/`delete`/`install_key` 与 `schedule_create` 已有审批工具，不归入“仅用户可操作”。

## 命令执行与后台任务

本机长进程用 `background: true` 启动，再用 `job_status`、`job_wait`、`job_input`、`job_stop`、`job_list` 管理。主命令保持前台，禁用 `nohup`、`&`、`setsid`、`screen`、`tmux` 自行守护化。本机任务最长 24 小时，应用重启后不自动恢复；跨应用存活的远端服务交给远端服务管理器；周期工作用 `schedule_create`。Android 保活条件在「设置 → 执行环境与连接 → 后台与定时」调整（macOS 同入口为「桌面后台保活」）。macOS PTY 与 Android Linux 前台 `shell_exec` 及 `ssh_exec` 默认 15 秒自动让出；媒体生成、抓取与 ComfyUI 耗时任务亦自动转后台。细节见 `references/background-processes.md` 与 `references/command-execution.md`。

## 云端媒体生成（图 / 视频 / 语音 / 音乐）

四项工具均为 `EXTERNAL_WRITE` 免审批，产物写入当前会话工作区并支持超时自动转后台任务：

- **`generate_image`**：云端默认图像模型（与 ComfyUI 独立）。编辑时 `images` 传 1–16 张工作区 PNG/WebP/JPEG，`mask` 为首图同尺寸 PNG；画板 `INFINITY_IMAGE_ANNOTATION` 指示原图、图层与 `kind`，据此选 `images`/`mask` 或 `markup`（GPT Image 2.5 同尺寸透明 PNG 标注，与 `mask` 互斥）；`n` 为 1–4，`gpt-image-2` 省略 `input_fidelity`。展示用 `![说明](路径)`，查看用 `view_media`。
- **`generate_video`**：复用云端视频模型或已锁定 ComfyUI 队列模板（不含通用提交器工作流），支持 `mode`（`auto`/`text`/`first_frame`/`last_frame`/`first_last_frame`/`reference`）、`first_frame`/`last_frame` 或 1–8 张 `reference_images`（与首尾帧互斥）、`aspect_ratio`/`resolution`/`duration_seconds`（2–15s）/`generate_audio`。
- **`generate_speech`**：云端 TTS（Gemini TTS / MiniMax / OpenAI Speech），支持 `text`（1–20000 字）、`voice`、多角色对白 `speakers`（2–8 项）、`style`、`output_format`（`wav`/`mp3`/`flac`），WAV 自动裁除超 400ms 首尾静音。
- **`generate_music`**：云端配乐（如 Gemini Lyria 3 / 3.5），支持 `prompt`（1–12000 字）、1–4 张工作区参考图 `images` 与曲式软提示 `duration_seconds`（5–300）。

## 剧场、影视制作与技能管理入口

- **Agent 剧场**：说明、评估或排查剧场功能能力前，须先调用 `read_skill_file(name="infinity-deck", path="references/theater.md")` 或 `theater_query(action="capabilities")`。建房、配置导演模式/上帝视角、调整状态板字段或权限、管理场景与视觉画室前，先读 `references/theater.md`。
- **影视制作与 3D 预演**：制作面板负责审核、批准与取消，智能体按「内置片场工具 → ComfyUI 工作流 → 外部脚本 + `production_run`」三层路线执行。先调 `production_get` 与 `production_operations`，细节见 `references/production.md`；Android 3D 白模预演见 `references/production-previs.md`。
- **技能包创建与编辑**：用户级与项目级目录、frontmatter/`openai.yaml` 规范、包体积上限、`install_skill` 整树替换与技能商店规则见 `references/skill-authoring.md`。

## 按需参考手册索引（全部 10 份）

用 `read_skill_file(name="infinity-deck", path="<下方相对路径>")` 按需加载：

- `references/app-features-and-troubleshooting.md`：全站功能地图与高频排障（本地模型/多模态视觉/空闲卸载、未知模型「无法调用」、录音整理与热词、局域网同步与备份、macOS 快捷键/沙箱与工具边界）。
- `references/background-processes.md`：双端后台任务、`job_*` 状态与日志、保活条件、定时任务、`infinity-wake` 与 SSH 远端长期服务。
- `references/comfyui-submitters.md`：ComfyUI 提交器（Android Linux/内置 Python 与 macOS 宿主 Python/无鉴权代理边界）、`CLI_ARGS`/`PAYLOAD_JSON`、制作桥接与有状态链。
- `references/command-execution.md`：Python 与 npm 项目依赖、插件探测、双端命令工具分工、Sideload 10 项原生工具与宿主桥排查、结果字段、完整错误码表与单条代理。
- `references/permissions-matrix.md`：全量模型工具审批矩阵、条件 L2 审批、10 分钟免批精确清单，以及双端主会话 `agents_read`/`agents_write` 完整字段规范。
- `references/production-previs.md`：Android 离线 3D 白模分镜预演（`production_previs`）坐标系与 Previs DSL v1 规范。
- `references/production.md`：影视制作工具全量参数、`production_update` 批量操作、双模参考资产、尾帧衔接、配乐、后处理与三道保险。
- `references/runtime-isolation.md`：Android 四层隔离 + macOS Seatbelt/目录契约、路径与挂载可见性矩阵、离线会话画布与内置代理。
- `references/skill-authoring.md`：双端技能包目录、`SKILL.md`/`openai.yaml` 规范、上限、`install_skill` 流程、技能商店与项目信任边界。
- `references/theater.md`：剧场角色分工、导演模式与上帝视角、状态板可见域与微规则、场景与画室、净实录导出、七个戏外工具与房内阶段工具清单。
