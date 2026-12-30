# 创建、编辑与管理技能包

需要创建、安装、修改、打包或排查技能包（Agent Skills）时读取本文件。

## 一、作用域、目录与自动规则

| 作用域 | Android 内置模式 | Android Linux 模式 | macOS 桌面端 |
|---|---|---|---|
| 用户级技能（全局可见） | `files/agent_skills/<名称>`（`$INFINITY_SKILLS/<名称>`） | `/mnt/skills/<名称>`（`$INFINITY_SKILLS=/mnt/skills`） | `~/Library/Application Support/Infinity Deck/agent_skills/<名称>`（`$INFINITY_SKILLS`；Seatbelt 沙箱内默认只读） |
| 项目级技能（仅目录工作区可见） | `<工作区真实路径>/.agents/skills/<名称>`（相对 `.agents/skills/<名称>`） | `<工作区>/.agents/skills/<名称>`（普通工作区 `/workspace/.agents/skills/<名称>`） | `<工作区真实路径>/.agents/skills/<名称>`（相对 `.agents/skills/<名称>`） |
| 内置只读技能 | 仅 `activate_skill` / `read_skill_file` 可读（虚拟路径 `/.infinity/builtin-skills/<名称>`），无磁盘路径 | 同左 | 同左 |

- **切勿触碰第三方 CLI 技能目录**（如 `~/.codex`、`~/.claude`）。
- **项目自动规则**：仅**目录工作区**根目录下的 `AGENTS.md` 与 `CLAUDE.md` 会自动注入系统提示（私有会话不扫描项目技能也不读此文件；拒绝符号链接；两文件共享 **32 KiB** 预算上限），无需额外读取。切换目录工作区后自动重扫。
- **内置技能范围**：双端均内置 `infinity-deck`（始终启用，不可编辑、删除或停用）；Android 另内置 `pet-pack-authoring`（macOS 无宠物功能，不加载）。同名用户/项目技能不遮蔽内置按名称或 `/infinity-deck` 调用，需覆盖读取时显式传 `path="/skills/infinity-deck"` 或 `"/.agents/skills/infinity-deck"`。

## 二、目录结构、Frontmatter 与体积限制

典型目录：`my-skill/{SKILL.md, references/guide.md, scripts/helper.py, agents/openai.yaml}`。

- **`SKILL.md`**：UTF-8 编码，顶部用 `---` 包裹 YAML frontmatter：
  - `name`（必填）：与目录名完全一致，1–64 字符，仅小写字母、数字和单连字符（`^[a-z0-9]+(-[a-z0-9]+)*$`）；
  - `description`（必填）：最多 1024 字符，写清触发条件与职责；
  - 可选 `license` / `allowed-tools` 仅元数据，不授予任何额外权限。
- **可选 `agents/openai.yaml`**：支持 `interface.{display_name, short_description}` 与 `policy.allow_implicit_invocation`（默认 `true`；设为 `false` 仅禁止自动匹配，仍可用 `$name` / `/name` 显式点名，非权限边界；无效 YAML 回退默认）。
- **路径与体积上限**：
  - 附带文件使用相对路径，禁止绝对路径、`.`、`..`、`.infinity*`/`.nexara*` 或符号链接；扫描忽略 `.git/`、`__pycache__/`、`.pyc`（`install_skill` 快照会直接拒绝含这些条目的提交）；ZIP 导入同时跳过 `__MACOSX/` 与 `.DS_Store`，并要求 `SKILL.md` 在根目录或唯一顶层目录。
  - 磁盘已安装技能与本地 ZIP 导入上限：**50,000 个文件**、单文件 **128 MiB**、整包 **512 MiB**（`SKILL.md` 与 `agents/openai.yaml` 单文件上限 **2 MiB**）；经 `install_skill` 内存快照工具或技能商店安装保留独立内存上限：**1000 个文件**、单文件 **8 MiB**、整包 **32 MiB**。
  - `activate_skill` 与显式点名在附带文件超过 **200 个** 时自动改为按目录汇总，避免撑爆上下文；读取工具 `read_skill_file` 每次最多返回 **256 KiB** UTF-8 文本，支持可选 1-based 行区间参数 `start_line` / `end_line` 分段读取；大资料应拆入 `references/` 按需加载。

## 三、安装、编辑、启停与技能商店流程

1. **先查现有来源与状态**，确定作用域（用户级或项目级）。
2. **安装或整包替换用户技能用 `install_skill`**（双端均可用，L2 逐次审批且不可限时免批）：
   - `files` 每项须且只能填 `text` 或 `base64` 之一；
   - **重要**：`overwrite=true` 执行的是**整树替换**，不会自动保留磁盘上原有的附带文件——若需保留旧附带文件，调用方必须在 `files` 中一并传回全部保留文件；
   - 批准后默认自动启用；若该技能此前已被用户手动停用，则保持停用状态；禁止用命令绕过审批修改用户技能目录。
3. **局部修改现有技能文件**：优先使用文件工具先 `read_file` 取哈希，再带 `expectedHash` 或 `expected_sha256` 写回（写删改技能目录始终触发审批；改项目技能前先向用户说明目标）。
4. **启用与信任边界**：
   - 经文件工具新建的用户技能默认未启用，提示用户到 **`设置 → 智能体运行 → 技能包`** 启用；已启用用户技能发生改动后仍会加载，并在界面提示确认变更。
   - **技能商店**：双端 `设置 → 智能体运行 → 技能包` 页首内置「技能商店」（支持官方目录与自定义源；Android Play 版按 `PLAY` 渠道过滤仅侧载技能，Android 侧载与 macOS 使用 `SIDELOAD` 目录）。
   - **项目级技能信任界面当前限制**：项目级信任弹窗组件尚未接入可达界面，不可尝试直接篡改状态文件解锁；需要立即使用时明确说明该限制并建议安装为用户级技能。
5. **生效时机**：目录变更在后续轮次重扫生效，不追溯替换当前轮次已加载的正文。
