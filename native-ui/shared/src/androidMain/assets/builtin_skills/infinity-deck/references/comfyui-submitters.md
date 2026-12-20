# ComfyUI 通用提交器框架与有状态链协议

本参考说明适用于将任意用户技能脚本接入 `comfy_save_submitter` / `comfy_save_workflow`，以及编写或运行 `CLI_ARGS`、`PAYLOAD_JSON` 与内置 API JSON 工作流。

## 14 个工具与审批分工

- **只读与主链指针（免审批）**：`comfy_list_hosts`、`comfy_probe`、`comfy_templates`、`comfy_list_submitters`、`comfy_list_workflows`、`comfy_preflight_workflow`、`comfy_get_chain_state`、`comfy_set_chain_tip`。
- **执行（常规免审批；`fixed_overrides` 偏离基线触发一次性 Diff 审批）**：`comfy_run_workflow`。
- **配置与模板变更（L2 两档均逐次审批，不可限时免批）**：`comfy_save_submitter`、`comfy_delete_submitter`、`comfy_save_workflow`、`comfy_delete_workflow`、`comfy_define_template`。

## 执行环境与双端安全边界

- **Android 双执行环境**：
  - 当前会话激活 **Linux 运行模式**且环境就绪时，干跑与正式执行均在 **Linux 虚拟环境**（Alpine `python3`）运行；调试时可用宿主工具桥 `ffmpeg`/`ffprobe`。
  - 其余情况（Android 内置模式、Linux 未就绪、制作面板无会话触发）均在应用打包的 **内置 Python 3.14** 运行；`arm64-v8a` 预置精简 FFmpeg 9.1 / `ffprobe` 9.1（8-bit `libx264`，不含 `lavfi`），通过 `runDir/bin` 前置入 `PATH`。
  - 宿主机在一过性目录内隔离执行（Linux 仅绑 `/mnt/comfy_run` 与 `/mnt/comfy_stage`），设置 `PYTHONDONTWRITEBYTECODE=1`；主机密钥留在宿主 `127.0.0.1` 回环鉴权代理（`COMFY_HOST_URL` + `NO_PROXY=127.0.0.1,localhost`），脚本零接触凭据。
- **macOS 桌面端执行与鉴权限制**：
  - 无打包 Python/FFmpeg 与 Linux 桥，按 `/opt/homebrew/bin/python3` → `/usr/local/bin/python3` → 进程 `PATH` → CLT → `/usr/bin/python3` 顺序调用宿主机 `python3 -B`（不读登录 Shell PATH 也不自动探测 venv；平台标识为 `macos`/`darwin`/`posix`；返回值中 `execution_runtime` 字段当前仍汇报为 `"BUILTIN_PYTHON"`）。
  - **关键限制**：桌面端尚未实现 `127.0.0.1` 回环鉴权代理——目标主机 `authKind != NONE` 时 Python 提交器会直接拒绝执行，仅免认证主机可运行 Python 提交器（直传 `host.endpoint`）；带认证主机请使用**内置 API JSON 直接工作流**。
- **可观测字段与后台化**：
  - 仅 **`comfy_list_hosts`** 返回 `available_tools`（当前探测 `ffmpeg`/`ffprobe`）与 `available_runtimes`；`comfy_save_submitter` / `comfy_preflight_workflow` 在 `dry_run.execution_runtime` 返回运行时，`comfy_run_workflow` 在顶层返回 `execution_runtime`（纯内置 JSON 工作流不含该字段）。
  - `comfy_run_workflow` 超过 20 秒自动转后台任务（默认 `on_exit: "wake"`，也支持 `run_in_background: true`），后续用 `job_wait`/`job_status`/`job_stop`/`job_list` 管理。
  - 执行成功后保存的工作区媒体既写入返回 JSON 的 `media` 数组，也原样挂入 `ToolResult.media` 供界面直接预览。

## 标准接入流程（零改写适配外部技能）

1. **核对主机与工具**：调 `comfy_list_hosts` 确认 `host_id`、`execution_runtime` 与 `available_tools`。
2. **零改写导入脚本包**：调 `comfy_save_submitter`，传 `skill_import: {"skill_name": "<技能名>", "entry_path": "scripts/<入口>.py"}`（自动保留同级模块与 `assets/` 并跳过 `__pycache__`/`.pyc`）。
3. **映射 `comfy_save_workflow` 参数**：读脚本 `argparse` 参数后将提示词/输入/种子归 `CONTENT`，模型/步数/分辨率/基线归 `FIXED`：
   - 模板模式（`cliMode: "TEMPLATE"` + `cliValueTemplate`）：如 `"{node}={file}"`、`"{frame_idx}:{file}"`、`"{node}.{input}={json}"`（`{file}` 自动暂存与换算 Linux 路径）。
   - 布尔反向标志（`cliFalseFlag`）：适配 `BooleanOptionalAction`。
   - 任意文件与目录（`ANY_FILE` / `DIRECTORY` / `stageParentDirectory: true`）：含相对引用切片计划时自动暂存父目录树。
   - 种子策略（`seedPolicy: "RANDOM_EACH_RUN"`）与主机元数据插值（`{host.comfyui_version}`、`{host.id}`、`{host.name}`）。
   - 输出解析与历史补拉：无 `--receipt` 时置 `receiptFlag: null`，自动解析 stdout 尾部 JSON 或用 `promptIdPattern` 提 `prompt_id`；产物支持 `IMAGE`/`VIDEO`/`AUDIO`/`MODEL_3D`/`FILE`；`backfillOutputsFromHistory: true`（默认）按 `prompt_id` 轮询 `/history` 补拉（可用 `historyOutputFields` 指定非标准输出键）；仅产服务端中间包时设 `allowEmptyOutputs: true` 且同步把 `backfillOutputsFromHistory` 设为 `false`。
   - 如实声明 `requiredTools`、`requiredPlatforms` 与 `timeoutSeconds`（10–7200s，省略默认 `max(host.timeoutSeconds, 600)`）。
4. **预检后真跑**：配 `emitWorkflowFlag` / `preflightOnlyFlag` 后，先用 `run_mode="emit_workflow"` 或 `"preflight_only"` 核验，再 `run_mode="execute"` 提交。

## 制作项目桥接与保留覆写键

- **镜头/资产桥接**：会话绑定制作项目时，`comfy_run_workflow` 可传互斥参数 `shot_ref`（如 `S1E01/SC01-03`，默认输出到 `<rootPath>/<ep>/takes/`，自动透传镜头 `ANCHOR` 并返回 `production_run_id` 与 `registered_take_id`，收到后跳过 `add_take`）或 `asset_id`（默认输出到 `<rootPath>/assets/<asset_id>/`，自动登记资产新版本并返回 `production_run_id` 与 `registered_version`，收到后跳过 `add_asset_version`）。
- **参考入参保留覆写键**：支持 `REFERENCE` 模式的工作流即使未显式建字段，也可传 `fixed_overrides: {"character_reference_mode": "separate"|"composite"}` 触发一次性 Diff 审批做单次实验。

## `PAYLOAD_JSON` 协议（自编提交器）

宿主执行 `<entry>.py --payload <payload.json>`。输入含 `dry_run`、`run_mode`、`stage`（`single|first|next|dry_run`）、`branch_id`、`branch_policy`（`ISOLATED_DIR|IN_PLACE_OVERWRITE`）、`segment_index`、`parent_node_id`、`read_latent_dir`、`write_latent_dir`、`latent_dir`、`output_dir`、`result_path`、`emit_workflow_path`、`previous_workflow`、`host_proxy_url`（同 `COMFY_HOST_URL`）、`workflow_id`、`host`、`inputs`、`inherited_state`。

输出（写 `result_path` 或 stdout 末尾 JSON）：
```json
{"prompt_id":"uuid","summary":"摘要","outputs":[{"path":"/abs/out.png","kind":"IMAGE"}],"continuation_state":{"latent_dir":"comfy_chain/wf/chain_xxx/main","clip_index":1}}
```
stdout 逐行输出 `{"type":"progress","percent":50,"message":"sampling"}` 可刷新实时进度；支持 `ISOLATED_DIR` 时须从 `read_latent_dir` 读、向 `write_latent_dir` 写并如实回传 `latent_dir` 与 `clip_index`。

## `STATEFUL_CHAIN` 分支隔离、物理回验与配套证明

日常传 `content_inputs`，临时覆写 FIXED 传 `fixed_overrides` + `reason` 经一次性 Diff 审批；用 `comfy_get_chain_state` 看 DAG、`parent_node_id` 分叉、`retry_node_id` 重跑、`comfy_set_chain_tip` 切主链末端。

- **真隔离判定**：`CLI_ARGS` 须同时声明 `readLatentDirFlag` 与 `writeLatentDirFlag` 才允许 `ISOLATED_DIR`，单目录旗标在分叉前降级为 `IN_PLACE_OVERWRITE`。
- **物理槽位回验与 DAG 守卫**：执行后核对宿主分配目录/段号 vs 脚本实报 `reported_latent_dir`、`clip_index`、`server_latent_slot_key`；碰撞非祖先 `ACTIVE` 兄弟时自动降级并标冲突兄弟分支为 `OVERWRITTEN_BY_SIBLING`（不误杀祖先链），附 `isolation_warning`。
- **续段配套文件（`chainSpec.sidecarSuffixes`）**：如 `[".segment.json"]`（单文件 ≤ 256 KiB、原始工作流 ≤ 2 MiB），逐字节保存并在下段运行前还原至 `previous_workflow.json` 同目录保障 SHA-256 校验一致。
