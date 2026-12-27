# 后台进程、长时间任务与定时任务

需要让进程在一次工具调用之后继续运行，或者周期性执行任务时，按本文件操作。命令结果字段、各执行环境差异与错误码见同目录的 `command-execution.md`。

## 选用

| 需求 | 做法 |
|---|---|
| 命令能在 `timeout_seconds`（最多 600 秒）内结束 | 前台调用 `shell_exec`、`python_exec`、`termux_exec` 或 `ssh_exec` |
| 构建、下载、训练、开发服务器等耗时更久或持续运行 | 同一工具加 `background: true`，得到 `job_id` |
| 任务结束后需要你接着处理 | `background: true` 加 `on_exit: "wake"`，然后结束本轮 |
| 定期检查、到点提醒、应用重启后仍要继续的周期工作 | `schedule_create` |
| Android Linux 脚本在事件发生时叫醒你 | 后台任务里调用 `infinity-wake` |
| 远端主机上脱离本应用长期存活的服务 | 用 `ssh_exec` 交给远端 systemd、tmux 或 nohup，之后用 `ssh_exec` 查询 |

后台任务由应用登记：有任务号、日志、状态、停止入口，并计入应用后台保活。命令里自行后台化的进程没有这些。

## 各环境里自行后台化的结果

| 环境 | `nohup`、`&`、`setsid`、`screen`、`tmux` 启动的进程 |
|---|---|
| macOS 桌面端 / Android 内置模式 | 命令结束或超时时，同一进程组子进程收到 TERM 随后 KILL。脱离进程组的孤儿进程无任务号、日志与停止入口，应用退出或回收时消失 |
| Android Linux 模式（proot + Alpine） | 每条命令运行在独立 proot 中，主命令退出时其中全部进程被结束，`setsid`、`tmux` 也不例外 |
| Android Termux | 进程归 Termux，前台自行后台化无任务号与停止入口；`background: true` 由应用代为 `setsid nohup` 启动并登记 |
| SSH 远端 | 进程存活由远端主机决定；`nohup`、tmux、systemd 是脱离本应用存活的正确做法 |

因此在本机环境里，持续运行一律用 `background: true`。后台任务主命令必须保持前台运行：关闭服务自带守护化（如 `nginx -g 'daemon off;'`，不传 `-d`/`--daemonize`），命令末尾不加 `&`。主命令一退出，任务即结束，残留子进程被清理。

## 启动与自动转后台

```json
{"command": "npm run build", "background": true, "on_exit": "wake", "max_runtime_minutes": 180, "title": "构建前端"}
```

- `max_runtime_minutes`：1–1440，默认 120（媒体生成/抓取类任务上限 60）。到时终止，状态为 `timed_out`。后台模式不使用 `timeout_seconds`。
- `on_exit`：`none` 不处理；`notify`（默认）只发系统通知，需自行调 `job_status`；`wake` 结束时为本会话发起新轮次，带上状态、退出码与日志末尾 2000 字符。
- `capture_secret` 只支持前台，与 `background: true` 同用返回 `SECRET_CAPTURE_BACKGROUND_UNSUPPORTED`。
- 返回 `job_id`、`state`、`runner`、`started_at`、`launch_confirmed`、`guidance`。`launch_confirmed` 为 false（SSH 始终如此，Termux 拿到 PID 前如此）时先用 `job_status` 确认，不要重发。系统拒绝前台服务时会附 `warning`。
- 并发任务数受会话上限（32）与全局上限（64）约束，超出返回 `JOB_SESSION_LIMIT` 或 `JOB_GLOBAL_LIMIT`。
- **本地回调服务与内置浏览器登录（仅 Android）**：CLI 启动本地回环监听（如 `127.0.0.1:<端口>` OAuth 回调）并需用户在内置浏览器授权时，用 `background: true`（建议 `on_exit: "wake"`、不传 `stdin`）启动监听 → 用 `job_wait`/`job_status` 取登录地址 → `browser_open` 打开页面 → **直接结束本轮把浏览器交给用户**；**严禁在回调完成前调用 `job_stop`**。macOS 桌面端未注册内置 `browser_*` 工具，请直接把登录链接交由用户在系统浏览器打开（或借助本地 `Chrome DevTools` MCP）。
- **前台自动让出转后台**：macOS PTY `shell_exec`、Android Linux `shell_exec` 与 `ssh_exec` 默认 15 秒自动让出返回 `state: "running"` 与 `job_id`（`yield_after_seconds: 0` 关闭）；`media_fetch`（15s）、`comfy_run_workflow`（20s，默认 `on_exit: "wake"`）、`generate_image`（20s）、`generate_speech`（25s）、`generate_music`/`generate_video`（30s）超时后均自动转后台任务，统一用 `job_*` 跟踪。Android 内置 `shell_exec` 与各平台 `python_exec` 不自动让出。

## 查询、等待、输入、停止

| 工具 | 用途 | 要点 |
|---|---|---|
| `job_status` | 状态与日志末尾 | `log_tail` 最多 8000 字符；`last_output_seconds_ago` 判断卡住；`keep_alive` 见下文 |
| `job_wait` | 阻塞等待 | `timeout_seconds` 1–600 默认 60；`until_output` 匹配之后新输出正则并返回 `matched_line`；`until_file` 仅本机有效（SSH 不支持）；`timed_out: true` 表示等待到时但任务仍在运行 |
| `job_input` | 回答交互提示 | 适用于 **Android Linux 模式**与 **macOS 桌面端**未传 `stdin` 启动的 PTY `shell_exec` 任务；`newline` 默认追加回车，`eof` 结束输入。按风险审批档逐次审批 |
| `job_stop` | 停止任务 | 本机对整组发 TERM、2 秒后 KILL；SSH 只断通道；Termux 返回 `JOB_STOP_UNCONFIRMED` 时稍后重试 |
| `job_list` | 列出本会话任务 | 不含日志，按会话隔离，跨会话任务号报 `JOB_NOT_FOUND` |

等待服务就绪优先用 `job_wait(until_output=...)`，勿循环轮询 `job_status`；无其它工作时用 `on_exit: "wake"` 并结束本轮。

### 状态与日志

| `state` | 含义 | 下一步 |
|---|---|---|
| `running` | 仍在运行 | 继续其它工作或 `job_wait` |
| `exited` | 进程自行退出 | 看 `exit_code` 与 `log_tail` |
| `stopped` | 被用户或 `job_stop` 停止 | 用户手动停止的不要自动重启，先问用户 |
| `timed_out` | 超过 `max_runtime_minutes` 终止 | 确有需要时调大时限重跑 |
| `interrupted` | 应用重启清理了本机任务或 SSH 断连 | 本机按需重启；SSH 先用 `ssh_exec` 查远端进程 |
| `failed` | 启动失败或无法确认 | 读 `guidance` 修正后重试 |

工具只返回日志末尾 8000 字符，`log_reference` 非文件路径（单任务日志上限 20 MiB）。需完整输出时重定向到工作区文件（`命令 > build.log 2>&1`）再用 `read_file`/`search_files` 读取；Termux 任务在 Termux 主目录运行，改用 `termux_exec` 的 `tail`/`grep`。Linux 与 macOS PTY 的 stderr 已合并到 stdout。

### 工作区

Android 内置模式的私有工作区后台任务在快照中运行（`workspace_mode: "snapshot_merge_on_exit"`），合入前对文件工具不可见，冲突保留在 `jobs/`。Linux 与 macOS 桌面端直接在原目录运行（Linux 结束后对账返回 `workspace_changes`；自选目录工作区不对账，用 `git status` 查看）。

## 后台任务能活多久与保活入口

- 单次最长 24 小时（`max_runtime_minutes` 上限 1440）；取消本轮生成不停止后台任务，删除会话会停止该会话全部任务。
- `job_status` 的 `keep_alive` 取值：Android 侧载为 `service`（前台服务保活），Android Play 为 `foreground_only`（离前台可能暂停），macOS 桌面为 `application_process`（随应用进程存活，建议开启防 App Nap 与关窗后台）；SSH 始终由连接服务保活。
- 应用被回收、崩溃、更新或重启后，本机任务变为 `interrupted` 且不自动恢复（Termux 任务取决于 Termux 自身存活）。系统冻结暂停时长计入前台 `paused_ms`，不计入超时。
- 保活设置入口统一在 **「设置 → 执行环境与连接 → 后台与定时」**：Android 显示「离开应用后继续运行、精确闹钟、电池优化、通知」（Play 版前两项受渠道限制）；macOS 显示「桌面后台保活」（关闭主窗口保持后台运行、系统通知提醒、开机自动启动、防 App Nap 活跃保活）。超 24 小时或跨重启服务请放到 SSH 远端，或用「后台任务 + `schedule_create` 看门狗」。

## 定时任务与 `infinity-wake`

- **`schedule_create`** 每次到点为本会话发起新轮次执行 `prompt`（不保持进程存活），持久化在数据库中应用重启后仍有效。
  - `trigger.type`：`once`（`in_minutes` 1–10080 或 `at`）、`interval`（`every_minutes`）、`cron`（五段 `expr`），固定使用创建时设备时区；可选 `max_runs`、`expires_at`。
  - Android 后台下限：精确模式（需精确闹钟权限 `exact: true`）重复至少 5 分钟、非精确至少 15 分钟；macOS 桌面端为应用运行期协程调度（原生支持精确触发，但应用完全退出期间无法系统级唤醒）。
  - 创建每次需 L2 逐次审批；`schedule_list`、`schedule_pause`、`schedule_resume`、`schedule_cancel` 免批。触发轮次带 `system_trigger` 标记，不再需要时及时 `schedule_cancel`。
- **`infinity-wake`（仅 Android Linux）**：`infinity-wake [--key K] [--title T] [消息]`（缺省读 stdin，上限 64 KiB）唤醒本会话；60 秒节流合并、同 key 留最新、单条 4096 字符截断，仅应用运行期间有效。

## SSH 远端长期服务

`ssh_exec` 每条命令用独立无终端通道，`background: true` 仅绑定该通道（`job_stop`/断网/重启只断通道）。让服务脱离本应用存活请重定向 IO 交给远端管理器：

```sh
systemd-run --user --unit=myapp /opt/myapp/run.sh
nohup /opt/myapp/run.sh > /var/tmp/myapp.log 2>&1 < /dev/null &
tmux new-session -d -s myapp '/opt/myapp/run.sh'
```

之后用 `ssh_exec` 查询或停止；确需交互式程序再使用 `ssh_session_open`/`send`/`read`/`close`（随本轮结束释放）。
