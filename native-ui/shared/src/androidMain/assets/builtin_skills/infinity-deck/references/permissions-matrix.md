# 模型工具审批矩阵与智能体配置规则

本文件承载完整的工具审批判定表、条件 L2 审批规则、10 分钟限时免批边界，以及双端主会话 `agents_read`/`agents_write` 字段规范。

## 一、模型工具审批表（Android 四配置基线）

表中「自由」指免批。参数条件按列顺序用「批/免/拒」覆盖默认判定。技能目录含双端用户技能目录、项目技能目录与两种模式的技能路径；工作区外指 Android 内置模式的合法外部路径变更；Linux 根目录指 rootfs 变更；跨会话指 `session-approval:` 读取。未列且无特殊条件的工具均免批。

| 工具 | 内置/按风险审批 | 内置/免批准 | Linux/按风险审批 | Linux/免批准 | 参数条件 |
|---|---|---|---|---|---|
| `agents_read` | 自由 | 自由 | 自由 | 自由 | 无 |
| `agents_write` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `browser_eval` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `comfy_define_template` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `comfy_delete_submitter` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `comfy_delete_workflow` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `comfy_save_submitter` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `comfy_save_workflow` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `copy_knowledge_to_linux` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |
| `create_directory` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |
| `create_file` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |
| `delete_file` | 逐次审批 | 自由 | 逐次审批 | 自由 | 技能目录=批,批,批,批 |
| `git_exec` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `install_skill` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `job_input` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `media_fetch` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |
| `move_file` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |
| `patch_file` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |
| `python_exec` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `remote_mount_archive` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `remote_mount_delete` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `remote_mount_download` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `remote_mount_mkdir` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `remote_mount_rename` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `request_knowledge_access` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `resolve_startup_issue` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `schedule_create` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `session_list` | 自由 | 自由 | 自由 | 自由 | 跨会话=批,批,批,批 |
| `session_read` | 自由 | 自由 | 自由 | 自由 | 跨会话=批,批,批,批 |
| `session_search` | 自由 | 自由 | 自由 | 自由 | 跨会话=批,批,批,批 |
| `sftp_download` | 逐次审批 | 自由 | 逐次审批 | 自由 | 技能目录=拒,拒,拒,拒 |
| `sftp_upload` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `shell_exec` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `ssh_exec` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `ssh_host_delete` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `ssh_host_install_key` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `ssh_host_save` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `ssh_session_open` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `ssh_session_send` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `termux_exec` | 逐次审批 | 自由 | 逐次审批 | 自由 | 无 |
| `theater_admin` | 逐次审批 | 逐次审批 | 逐次审批 | 逐次审批 | 无 |
| `write_file` | 自由 | 自由 | 自由 | 自由 | 技能目录=批,批,批,批;工作区外=批,免,免,免;Linux根目录=免,免,批,免 |

## 二、条件审批、macOS 差异与特殊工具规则

- **只读命令免批**：双端在按风险审批档下，经严格词法解析确认零副作用的只读 `shell_exec` 与只读 `git_exec` 自动免批。
- **条件 L2 一次性审批（两档均须逐次审批、不可限时免批）**：
  - 制作面板 `production_update`：常规更新免批，但批内涉及**已锁定**剧本/资产/镜头/阶段时触发 `production-lock:` 逐次一次性审批（附带 `reason`）。
  - ComfyUI `comfy_run_workflow`：日常传 `content_inputs` 免批，但传 `fixed_overrides` 且偏离工作流固定基线时触发 `comfy-fixed-override:` Diff 卡逐次一次性审批。
- **macOS 桌面端专项差异**：
  - `shell_exec` 传 `sandbox_mode="unrestricted"`（并附 `escalation_reason`）在按风险审批档**强制逐次审批且不可 10 分钟免批**（即便命令本身只读），审批绑定当前工作区标识。免批准档默认宿主直跑，可传 `sandbox_mode="workspace_write"` 单次缩权。
  - macOS 主会话支持 `agents_read`/`agents_write`（审批规则与上表一致：`agents_write` 为 L2 逐次一次性审批且不可 10 分钟免批）；未注册 `browser_*`、`app_diagnostics`/`resolve_startup_issue`、`termux_exec`、`copy_knowledge_to_linux`、`remote_mount_archive`/`download`/`transfer_status`、`production_cut`/`previs`、`pet`、`tailnet_status`（桌面端网页检索与抓取使用 `web_search`/`web_fetch`，真实浏览器自动化与调试通过本地 `stdio` MCP 的内置 `Chrome DevTools` 预设接入）。
- **10 分钟同类免批精确边界**：
  - **支持 10 分钟同类免批（仅 5 类）**：① 技能目录文件写改（`SKILLS`）；② 常规命令执行（`COMMAND`，不含 macOS `unrestricted`）；③ `delete_file`（`DELETE`）；④ Android 工作区外合法真实路径写改（`OUTSIDE_WORKSPACE`）；⑤ Android Linux rootfs 写改（`LINUX_ROOTFS`）。到期或在输入栏盾牌菜单撤销后重新弹卡；子代理与脚本内文件操作不继承限时免批。
  - **全部不支持 10 分钟免批**：上述所有 L2 工具（`install_skill`、`schedule_create`、`ssh_host_*`、`theater_admin`、`remote_mount_archive`/`mkdir`/`rename`/`delete`、跨会话 `session_list`/`read`/`search`、5 项 ComfyUI 配置工具、`comfy_run_workflow(fixed_overrides)`、`production_update` 锁修改、`request_knowledge_access`、`resolve_startup_issue`、`agents_write`）以及 L1 中的 `browser_eval`、`remote_mount_download`、macOS `shell_exec(sandbox_mode="unrestricted")`。
- **SFTP / 秘密 / MCP / 启动诊断**：
  - `sftp_write` 免批，`sftp_download` 写入技能目录硬拒绝；首次主机信任、指纹变更与秘密输入由用户卡片或 SSH 设置处理。
  - `request_secret`/`show_secret` 免审批，严禁让用户把凭据贴进聊天；`capture_secret` 是前台命令参数机制。
  - **MCP 工具**：由已连 MCP 服务器动态注册（Android 支持 HTTP/SSE，macOS 另支持本地 `stdio` 及内置 `Chrome DevTools` 预设），当前工具策略对所有已连 MCP 工具均免批（自定义脚本 Skill 不暴露执行）。
  - 启动诊断（仅 Android）：先免批调 `app_diagnostics` 取 `issueId`，再逐次审批调 `resolve_startup_issue(issueId, action="retry"|"abandon")`。

## 三、智能体规则与会话规则（双端主会话）

> **适用范围**：`agents_read` 与 `agents_write` 在 Android 与 macOS 主会话均可用，审批规则双端一致；子代理与分支会话均不提供这两个工具。

- **`agents_read`**（免批）：`target` 可选 `agents`/`agent`/`sessions`/`session`，省略 `id`/`agentId` 取当前对象。
- **`agents_write`**（L2 逐次一次性审批，不可限时免批）：先读现值，再传 `op`、非空 `fields`、非空 `reason`（修改非当前对象时另传顶层 `id`）；批准后若现值变动则拒写。

| 操作（`op`） | 允许写入的 `fields` |
|---|---|
| 新建/修改智能体（`create_agent` / `update_agent`） | `name`（新建必填）、`description`、`systemPrompt`、`modelId`、`temperature`、`topP`、`maxTokens`、`topK`、`frequencyPenalty`、`presencePenalty`、`repetitionPenalty`、`reasoningEffort`、`mcpServerIds`、`defaultWorkspaceId`、`toolsEnabledByDefault` |
| 新建会话（`create_session`） | `agentId`、`title`、`customPrompt`、`modelId`（`fields` 不可为空对象 `{}`；仅创建会话，工作区继承智能体默认，不切页或发消息） |
| 修改会话（`update_session`） | `title`、`customPrompt`、`modelId`、`inferenceParams`、`activeSkillIds`、`activeMcpServerIds` |

- **可空与枚举约束**：仅 `modelId`、`defaultWorkspaceId`、`customPrompt`、`reasoningEffort`、数值采样参数与 `inferenceParams` 允许传 `null` 恢复默认（向 `description`/`systemPrompt`/`title`/`mcpServerIds`/`activeSkillIds` 传 `null` 会报错）。`inferenceParams` 仅合并 7 个采样参数与 `reasoningEffort`，传 `null` 保留上下文轮数等界面设置。`reasoningEffort` 须用 wireName（`none`/`minimal`/`low`/`medium`/`high`/`xhigh`/`max`），不接受 `"default"`。
- **注意**：`activeSkillIds` 仅保留目录校验兼容，不会启停用户技能包或内置工具。系统提示按「智能体提示词 → Session Instructions → 项目规则（`AGENTS.md`/`CLAUDE.md`）→ Runtime Environment → Permissions」拼接，配置修改下轮生效；Agent 提示词保留最近 20 版（编辑 → 提示词 → 历史版本），会话提示词不留历史。
