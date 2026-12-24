# Agent 剧场

## 三层角色分工

| 角色 | 配置与职责 |
|---|---|
| 戏外主持人 | 使用 `kind="GM"`。固定名称与职责，可配置模型、采样和语音。无自定义名称、人设、头像或立绘。负责幕后规划、出场安排与唯一的全局状态结算，只在定向私聊里简短回复。 |
| 旁白 | 内置固定「旁白」`NARRATOR`，负责公开环境、可观察动作与外在因果。建房时无需添加旁白席位。 |
| 普通角色 | 使用 `kind="CHARACTER"`，扮演自身台词、神态与动作。剧情内的「系统」或「GM」也配置为普通角色。 |

编写普通角色卡的示例台词时，台词外的动作采用第三人称，以符合舞台叙事体。角色卡与房间席位除基础字段外，支持结构化「灵魂档案」四项字段：`appearance`（外貌形象）、`speech_style`（语言风格与口癖）、`mannerisms`（行为习惯与小动作）与 `boundaries`（行动原则与底线），经 `theater_character`、`theater_room`、`theater_admin`、`propose_cast_change` 与 SillyTavern V2/V3 卡片无损读写，并自动注入角色发言、旁白与主持上下文。

## 建房初始状态与开场白

- `initial_state.player_fields` 专放主角私密属性、资源、随身空间和现金。创建房间时直接传入，默认 `PLAYER_PRIVATE`，无需建房后再迁移。
- `initial_state.shared_fields` 仅放时间、地点、天气等全员可见的客观环境，上限 20 项。
- `opening` 只写开场叙事。正文严禁手写 `【状态卡】` 文本块，状态统一由 `initial_state` 承载。

## 状态板与可见域

| 分区 | 合法 `visibility` | 受众与用途 |
|---|---|---|
| `shared` | `PUBLIC`（唯一可用） | 玩家、旁白、主持人与所有角色。放地点、天气、公告等客观环境。 |
| `PLAYER` | `PLAYER_PRIVATE`（默认） | `[PLAYER, GM]`，主角与主持人。放属性、现金、库存、金手指和重生记忆。 |
| `PLAYER` | `GM_ONLY` | 仅主持人。放主角相关的幕后暗值。 |
| 角色卡 | `ACTOR_PLAYER`（默认） | 主角、该角色与主持人可见，其他角色与旁白不可见。可记录主角与角色共同知晓的约定。 |
| 角色卡 | `ACTOR_SECRET` | 仅该角色与主持人可见。可记录角色独有的秘密。 |
| 角色卡 | `PUBLIC` | 玩家、旁白、主持人与其他角色可见的外在状态。 |
| 角色卡 | `GM_ONLY` | 仅主持人。放该角色相关的幕后暗值。 |

角色卡不支持 `PLAYER_PRIVATE`。上表是剧情受众，用户在未锁定的上帝视角可检查各层字段。

收窄可见域或跨卡迁移前，用 `theater_room(action="inspect_state_board", room_id=...)` 核对稳定字段 ID。目标分区的同名 `key` 与相同可见域会冲突。多个角色卡的同名字段不能直接合并到同一张 `PLAYER` 卡的同一可见域。

1. 用 `theater_room(action="migrate_state_fields", dry_run=true, ...)` 传入房间 ID、字段 ID 列表、来源、目标与可见域。
2. 用相同参数传 `dry_run=false`，将预览返回的 `revision` 填入 `expected_revision`。版本变化时重新查询和预览。

## 参与模式、信息视角与防剧透锁

- 房间具备三项核心配置（其中参与模式会约束信息视角与防剧透锁）：
  - **参与模式（`participation_mode`）**：`ROLEPLAY`（扮演模式，默认，拥有主角人设 `PLAYER`）与 `DIRECTOR`（导演模式，无主角化身，自动固定全局上帝视角且强制禁用防剧透锁，用户以戏外 `DIRECTOR` 指令与旁白调度群像）。已开演房间不支持更改 `participation_mode`。经 `theater_room(create / update_draft)` 建导演模式房时，传 `participation_mode="DIRECTOR"` 时可省略 `perspective` 或显式传 `perspective="DIRECTOR"`（扮演模式建房仍禁止直接传 `perspective="DIRECTOR"`）。导演模式房间不暴露空 `PLAYER` 状态卡且拒绝涉及 `PLAYER` 的状态迁移。
  - **信息视角（`perspective`）**：仅扮演模式可切换 `PLAYER`（玩家视角，可配 `spoiler_locked` 硬核防剧透锁定）与 `DIRECTOR`（界面称「上帝视角」，底层参数值仍为 `"DIRECTOR"`）。
  - **叙事风格（`narrative_style`）**：`RPG_DIALOGUE`（跑团对戏，默认）与 `NOVEL_ENSEMBLE`（群像小说体，放宽短回合限制以支持第三人称文学长文连贯互动）。
- `theater_query` 和 `inspect_state_board` 按房间当前持久化视角披露房间内容。状态板检查只接受 `action` 和 `room_id`。
- 玩家视角下，`migrate_state_fields` 可将 `shared` 公开字段迁入 `PLAYER` 的 `PLAYER_PRIVATE`，也可将同一角色卡内的 `PUBLIC` 字段收窄为 `ACTOR_PLAYER`。这两种收窄在防剧透锁开启时也可执行。存量公开字段在主动收窄前保留原权限。其他迁移需要未锁定的上帝视角。
- 切换上帝视角由用户在状态面板操作，或经 `theater_admin(action="update_started_room", perspective="DIRECTOR")` 逐次审批。防剧透锁只能由用户在剧场内解除。
- 外部资料挂载支持作品合集（先用 `theater_query(action="list_library_collections")` 查询）与普通资料库文件/目录（先用 `theater_query(action="list_library_files")` 获取 `id`/`path`），并支持文档级与目录级仅主持参考字段（`external_knowledge.gm_only_document_ids`、`gm_only_folder_ids`）；标为仅主持的文档会从角色与旁白公开检索池中剔除，即使所在目录已公开挂载也仅注入主持人幕后规划。扮演模式的玩家视角下 `get_room` 不披露这两项且更新改动会被忽略，仅建房、未锁定上帝视角或导演模式可读写。

## 幕后结算与公开旁白

常规幕后结算用 `submit_host_settlement` 提交 `actions`。本轮无状态动作时可提交空数组。可选 `narration_cue` 接受最多 240 字的单行提示，用 1～2 句描述可公开的神态、语气、体态或氛围，供紧随其后的公开旁白参考。提示中禁止包含原始数值、私聊原文、随身空间、状态卡面板和任何未公开秘密。收到私聊回显拒绝时，移除私聊细节后重新提交，只保留公开客观变化和可公开阅读的行动建议。

公开旁白聚焦本回合新增的时间推移、动作后果与场景变化，避免复述紧邻上一轮旁白的意象、物品细节与句式。旁白篇幅设为 0 时，`RPG_DIALOGUE` 下自然收束在 2～3 个短段、约 180～280 字，`NOVEL_ENSEMBLE`（群像小说体）下引导为约 220～360 字自然完成当前场景段落。

## 模型与玩家指令

- 房间参数 `host_model_id` 用于主持规划、幕后结算与戏外主持私聊，与主持席位的 `model_id` 同步。未设置时先使用主持席位模型，再使用房间模型。
- `intent_expander_model_id` 指定玩家指令扩写模型，缺省时跟随房间模型。`narrator_model_id` 指定旁白模型。将房间模型覆盖字段设为 `null` 或空白可清除覆盖。
- `player_intent_word_target` 默认 120，范围 0～1000，设为 0 时取消篇幅引导。`player_intent_pov` 可选 `AUTO`、`FIRST_PERSON`、`SECOND_PERSON`、`THIRD_PERSON`。自动人称沿用已有剧情或开场白。
- `default_input_mode` 保存房间的默认输入模式，`INTENT` 扩写主角自身言行，`PROSE` 直接提交正文。指令模式的「继续」直接顺延剧情。纯戏外主持私聊和旁白保留原文。
- 幕后结算里的 `propose_player_choices` 使用 `{"choices":[{"label":"探查门锁","intent":"俯身观察锁孔附近是否有新划痕"},{"label":"绕到后门","intent":"沿墙绕到房屋后侧寻找入口"}]}`。每次提交 2～4 项单行意图。短标题 `label` 最长 24 个字符，具体行动 `intent` 最长 120 个字符。

## 工具分工

| 工具 | 用途 |
|---|---|
| `theater_query` | 查询房间、角色、人设、世界书、场景资产、舞台媒体、只读资料库与可用媒体。删除前用 `preview_delete` 核对目标与影响。 |
| `theater_room` | 创建房间。在未开演且未锁定的草稿中更新配置、开场、初始状态、席位和世界书绑定。开演后仍可按当前模式检查和迁移状态字段。 |
| `theater_character` | 创建或更新角色库卡片。修改特定已开演房间的席位用 `theater_admin`。 |
| `theater_persona` | 创建或更新玩家人设库条目。 |
| `theater_lorebook` | 创建或更新世界书，按词条 ID 更新、删除条目。 |
| `theater_media` | 用当前会话的工作区路径绑定媒体。库头像与库立绘同步至沿用默认资产的房间；`bind_scene_image` 仅更新全局场景库（不同步到已绑定的房间场景快照），房间场景图与 `set_active_scene` 只影响指定房间，主角头像可绑定玩家人设。 |
| `theater_admin` | 逐次审批。更新已开演房间或席位、设置在场、解绑世界书、切换模式与删除房间或库条目。 |

## 查询能力与精确参数

说明、评估或排查剧场功能能力前，须先读取本文件 `references/theater.md` 或调用 `theater_query(action="capabilities")`。能力矩阵直接读取执行常量，包含类型、操作、上限、各阶段原生工具与每个动作的 `arguments_by_action`。未知参数或当前动作不生效的参数统一返回 `UNKNOWN_ARGUMENT` 及升序 `allowed_arguments`，不会回显非法参数的键值；按该清单修正后重试。

`get_room` 按当前视角返回有效 `moods`、`has_portrait_override` 和 `override_moods`。未锁定时返回可见 `bookmarks`、`relations`、`rules`；未锁定的上帝视角（含导演模式）可检查完整规则，玩家仅看到目标与所有源字段均对其可见的规则。防剧透锁定时不披露这三项。`list_bookmarks` 仅披露可见元数据，锁定时为空，从不返回 `scenarioSnapshot`。

## 六种状态类型、操作与容量

| 类型 | `value` 与操作 |
|---|---|
| `text` | 字符串；`set`、`clear`。 |
| `number` | 有限数值；`set`、`increment`、`add`、`clear`。 |
| `meter` | `{current,max}`，`max>0`；赋值、增减当前值、清零。 |
| `list` | 字符串数组；`set`、`append`、`remove`、`clear`。 |
| `inventory` | `[{name,qty,note?}]`；`set` 替换，`append` 同名累加数量，`remove` 扣数量或移除整项，`clear` 清空。 |
| `clock` | `{current,max,status?,deadline?,on_trigger?}`；`set`、`increment`、`add`、`clear`；`current` 在 0 与 `max` 之间。 |

剧场更新操作为 `set` / `add` / `increment` / `append` / `remove` / `clear`，其中 `add` 是 `increment` 别名。普通会话状态板同样支持六类型，增量使用 `increment`。时钟状态为 `ACTIVE`、`TRIGGERED`、`CANCELLED`；到达 `max` 标记 `TRIGGERED`，按可见域显示到期提醒和 `on_trigger`。取消时钟不再自动推进，`clear` 恢复零值和 `ACTIVE`。

每个分区最多 20 个字段，每次最多 50 个更新操作；标题 80 字、标签 40 字、字段 key 40 字、单位 16 字；文本 2000 字，列表 50 项、每项 200 字；库存 50 种、物品名 40 字、备注 80 字；时钟期限 `deadline` 60 字、触发说明 `on_trigger` 120 字；数值绝对值不超过 10^12。类型与值不匹配时整批拒绝。

角色公开发言可读取自己的 `ACTOR_SECRET` 与 `ACTOR_PLAYER`；与 `PLAYER` 私聊只投影 `ACTOR_PLAYER`，不能读取、定义、更新或删除 `ACTOR_SECRET`。主持人定向私聊也受本私聊受众约束。

## 声明式微规则

初始规则放入 `initial_state.rules`。常规主持人结算可用 `rule_upsert`、`rule_remove`；世界结算不开放规则管理。规则结构包含 `id`、`name`、`kind`、`target:{target,key,field_id?}`、可选 `enabled` 与模板参数。

| `kind` | 参数与用途 |
|---|---|
| `PER_PUBLIC_TURN_DELTA` | `delta`、`only_when_actor_present`（默认 true）、可选 `min_value` / `max_value`；每次接受的常规公开结算后推进数值、进度条或时钟。缺席角色不触发在场限定规则。 |
| `THRESHOLD_LABEL` | `source:{target,key,field_id?}`、`bands:[{max_inclusive,label}]`、可选 `fallback_label`；由数值区间更新文本标签。 |
| `LINEAR_SUM` | `terms:[{source:{target,key,field_id?},weight?}]`、可选 `bias` / `min_value` / `max_value`；加权求和。 |

最多 20 条规则；每条求和最多 4 项、阈值最多 20 段。目标受众必须是全部源受众的子集（目标受众 ⊆ 源受众），阻断从秘密数值推导公开值的侧信道。禁止循环与链式级联，每轮都从同一结算快照计算。用户手动保护的 `manualKeys` 和本回合 GM 显式定义、修改、删除过的字段均跳过。规则不是任意脚本引擎。

规则在 GM 状态更新后、公开旁白前确定性执行。公开摘要只含 PUBLIC 变化并经公开效果检查；完整执行摘要以仅 GM 可见派生产物锚定提交消息，只进入下一轮常规主持结算上下文；无变化轮次保存必要的空回执边界，避免旧摘要重复回注。回执随分支回溯与删除清理。

建房引用中的目标和源可写 `{target:"shared",key:"time"}`、`{target:"PLAYER",key:"hp"}`、`{actor_name:"向导",key:"hp"}` 或 `{participant_index:1,key:"hp"}`；建房后解析为真实席位。`update_draft` 的 `initial_state` 替换整份初始状态与规则。

```json
{"initial_state":{"shared_fields":[{"key":"time","label":"时间","type":"clock","value":{"current":0,"max":6}}],"rules":[{"id":"time_tick","name":"时光流逝","kind":"PER_PUBLIC_TURN_DELTA","target":{"target":"shared","key":"time"},"delta":1}]}}
```

## 立绘覆盖与判定日志

立绘情绪七种：`neutral`、`happy`、`sad`、`angry`、`surprised`、`nervous`、`serious`。房间覆盖是独立多情绪换装包；`bind_room_portrait_override` 省略 `mood` 写默认槽，传 `mood` 写单一情绪；`clear_room_portrait_override` 省略 `mood` 清整套并回到库，传 `mood` 只清该槽。

房间换装严格按 `mood -> neutral -> default -> first` 在覆盖包内解析，避免混用库中旧服装。`effectiveExpressionMoods` 决定 `set_expression` 的有效情绪，过滤无效键；仅 default 的单槽包不开放表情工具，有合法非 neutral 差分时仅开放当前包的实际情绪并补 `neutral`。

骰子持久化到 `story_dice_rolls`。`roll_dice` 可传单行 `reason`，最多 60 个 Unicode 码点，空白视为省略，控制字符与分隔符拒绝。GM 幕后回注最近 12 条、最多 1500 字，含明暗骰；公开角色与旁白只回注最近 5 条目击明骰；玩家指令扩写不注入骰子记录。`dc` 与 `skill_value` 互斥，幕后规划只用暗骰。

## 分支、章节存档点、双向关系与试演

分支切换自动回滚状态板、在场、关系与角色退场归档状态。活跃卡司上限 12 人按当前分支活跃席位统计，已开演角色支持分支级退场归档以释放名额，切回早期分支或恢复章节存档点时自动恢复活跃；仅本房新建的角色席位可随时一键存入全局角色库。当前头的手动关系合并先冻结已有后代的关系快照，保留原分支；开场基线供克隆与重置使用。`create_bookmark` 将命名章节存档点保存为 `CHAPTER_BOOKMARK`，`message_id` 缺省用活跃头；支持草稿与已开演房间。恢复是无损软回滚，保留原分支，静默还原剧本与关系快照；查询只返回名称、备注、消息锚点等可见元数据。

双向关系使用 `RELATION_SNAPSHOT` 快照，每条有向边包含 `from_id`、`to_id`、`label`、`attitude`、可选 `note`、`visibility`；反向边独立。态度 -100..100，禁止自环，最多 512 条。关系与剧情知识图谱并行：关系用于显式人物态度，知识图谱用于剧情事实与证据检索。私有关系归属起点，`PLAYER_PRIVATE` 仅可归属 PLAYER，`ACTOR_PLAYER` / `ACTOR_SECRET` 归属角色，均按可见域隔离。

`initial_relations` 使用 `{from,to,label,attitude,note?,visibility?}` 数组，`from` / `to` 可为 `"PLAYER"`、已有席位 ID 或 `{actor_name}` / `{participant_index}`；默认 PUBLIC。创建与 `update_draft` 均可设置，开场锚点保存初始快照。

结算 `relation_update` 接受 `upsert` 与 `remove` 数组，至少一项非空，人物支持 PLAYER、席位 ID 或唯一显示名。常规结算可维护合法私有关系；世界结算仅允许 PUBLIC 且经私聊原文检查。关系与本回合消息在同一事务中落盘，批量结算失败时全部回滚。

试演先 `clone_as_draft` 克隆开场草稿，`include_portrait_overrides` 默认 true；支持已开演源房间，保留原房间，重新映射席位。`reset_to_draft` 逐次一次性审批，清理试演历史并回到开场。两项均遵守防剧透锁，工具不替用户解锁。房内章节恢复、微规则与手动关系管理由编排服务提供空闲态与并发保护入口。

## 场景资产与舞台视觉画室

场景库（`list_scenes` / `get_scene`）维护可复用的全局环境资产，支持多视角参考图与可选关联世界书（场景库新建/删除与房间绑/解绑当前仅限界面操作）；房间通过快照绑定场景（`list_room_scenes`），并将当前活跃场景及视角作为舞台背景与画室默认参考。舞台场景呈现支持可配置显示模式（`全屏沉浸 / 顶部氛围 / 关闭`）、遮罩浓度（`沉浸 / 平衡 / 护眼`）与实底角色立绘同屏策略（`场景优先 / 角色优先`），并在分支历史中持久化 `SCENE_CHANGE_EVENT`，切换分支或恢复书签时自动还原当时场景与视角。`bind_scene_image` 更新全局场景库（不同步已有房间快照），`bind_room_scene_image` 更新指定房间场景图，`set_scene_cast` 为房间场景绑定常驻角色组；戏外 `theater_media(action="set_active_scene")` 必填 `room_id` 与 `binding_id`（可选 `view_id` 切指定视角，可选 `sync_cast`，默认 `true`，仅当该场景已配置 `sceneCastMap` 且命中候选角色时同步全房在场，传 `false` 仅切背景）；`list_stage_media` 按类型查询房间已生成的舞台图片或视频。

内置按需激活的「剧场助手」（`theater_assistant`，固定工具模式且不可删除；首次创建剧场画室或由资产页委派绘景/绘立绘时自动激活，其下普通会话清空时仅从目录隐藏并保留配置）承担默认画室与公共「剧场助手 · 资产工坊」会话；删除房间时仅对房间独占画室提供可选开关决定是否同步删除（默认保留画室与资产）。

`theater_query(action="export_transcript")` 按书签区间（`from_bookmark_id` / `to_bookmark_id`）或最近条数（`recent_limit` 1–200，仅同时省略起止书签时生效）导出当前活跃分支的干净实录（防剧透锁开启时拒绝；默认 `include_director_cues=false` 自动过滤戏外 `DIRECTOR` 导演指令，`include_director_cues=true` 仅未锁定上帝视角/导演模式生效；`include_state_delta` 默认 `true`），供绑定协作者智能体会话直接整编为小说章节正文。

剧场画室默认仅由用户手动触发（`MANUAL_ONLY`），不自动生图或生视频。当房间开启主持人建议（`HOST_SUGGEST`）时，常规幕后结算按条件开放 `propose_stage_media`（支持 `purpose="illustration"` 普通插画或 `purpose="scene_backdrop"` + `scene_name` 新场景空镜建议，仅提交供用户手动确认的画面建议，绝不自动消耗额度）；房间存在已绑定场景时，常规幕后结算同步开放房内 `set_active_scene(scene_id, view_id?)`（传绑定 ID 或唯一场景名，可选 `view_id` 切时段/机位视角，无 `sync_cast` 参数，已配置演员组时自动同步）。

当房间开启主持人角色变动提案（`host_cast_proposals_enabled`，所有房间默认开启，可在 `theater_room(create/update_draft)`、`theater_admin(update_started_room)` 或房间设置开关）时，常规幕后结算按条件开放 `propose_cast_change`：主持人仅提出供用户点击确认的提案，支持从角色库拉入（`add_from_library`）、仅本房新建席位（`create_room_actor`，默认不写入全局角色库）、分支级退场归档（`archive_actor`）与仅本房人设修订（`update_actor_profile`，不改写全局角色库），单回合最多 2 条且严禁为一次性路人龙套建角。

## 七个戏外工具的完整动作清单

| 工具 / 风险 | `action` |
|---|---|
| `theater_query` / SAFE_READ | `capabilities`, `list_bookmarks`, `list_rooms`, `get_room`, `export_transcript`, `list_characters`, `get_character`, `list_personas`, `list_lorebooks`, `get_lorebook`, `list_scenes`, `get_scene`, `list_room_scenes`, `list_stage_media`, `probe_workspace_media`, `preview_delete`, `list_library_files`, `list_library_collections`, `list_collection_chapters`, `list_collection_characters` |
| `theater_character` / SESSION_STATE | `create`, `update` |
| `theater_persona` / SESSION_STATE | `create`, `update` |
| `theater_lorebook` / SESSION_STATE | `create`, `update`, `upsert_entries`, `remove_entries` |
| `theater_room` / SESSION_STATE | `create`, `update_draft`, `add_participant`, `bind_lorebook`, `set_participant_presence`, `inspect_state_board`, `migrate_state_fields`, `clone_as_draft`, `create_bookmark` |
| `theater_media` / SESSION_STATE | `bind_avatar`, `clear_avatar`, `bind_room_avatar`, `clear_room_avatar`, `bind_persona_avatar`, `clear_persona_avatar`, `bind_portrait`, `clear_portrait`, `bind_room_portrait_override`, `clear_room_portrait_override`, `bind_scene_image`, `bind_room_scene_image`, `set_active_scene`, `set_scene_cast` |
| `theater_admin` / AGENT_CONFIG | `delete_room`, `delete_character`, `delete_persona`, `delete_lorebook`, `update_started_room`, `update_room_participant`, `set_participant_presence`, `unbind_lorebook`, `reset_to_draft` |

`theater_admin` 上列全部动作均逐次一次性审批，`oneShot=true`、`canRemember=false`，不可限时免批；按风险审批与免批准两档均遵守该契约，子代理不能直接执行。

## 房内各阶段原生工具清单

下表列出阶段允许的全部候选工具，实际开放还受在场、情绪资源、状态自写开关、快捷行动开关与剩余步数约束。

| 阶段 | 工具 |
|---|---|
| 幕后规划 | `roll_dice`, `set_actor_presence`, `propose_next_speakers` |
| 常规幕后结算 | `state_get`, `state_define`, `state_update`, `state_remove`, `relation_update`, `rule_upsert`, `rule_remove`, `set_actor_presence`, `propose_player_choices`, `submit_host_settlement`（条件开放：`propose_stage_media`, `set_active_scene`, `propose_cast_change`） |
| 世界结算 | `state_define`, `state_update`, `state_remove`, `relation_update`, `set_actor_presence` |
| 公开角色 | `roll_dice`, `state_get`, `state_define`, `state_update`, `state_remove`, `set_expression` |
| 角色私聊 | `roll_dice`, `state_get`, `state_define`, `state_update`, `state_remove`, `set_expression` |
| 主持人定向私聊 | `roll_dice`, `state_get`, `state_define`, `state_update`, `state_remove`, `get_actor_presence` |
| 公开旁白 | 无工具。 |

`submit_host_settlement.actions[].tool` 固定包含 `state_define`、`state_update`、`state_remove`、`relation_update`、`rule_upsert`、`rule_remove`、`set_actor_presence`、`propose_player_choices`（导演模式下强制关闭 `propose_player_choices` 且结算 `target` 不含 `PLAYER`），并按条件开放 `propose_stage_media`（`HOST_SUGGEST`）、`set_active_scene`（房间已绑定场景）与 `propose_cast_change`（默认开启，仅提议需用户确认）。同批只选批量提交或直接单项调用一种方式；非法动作整批拒绝，受限的最终降级仅按明确回执处理。

## 不支持的边界

不支持任意脚本引擎、绕过防剧透锁、戏外主持人人设/立绘/头像、角色卡使用 `PLAYER_PRIVATE`、将旁白建为席位或让旁白私聊。剧情内需要人设与媒体的「GM」或「系统」应建为 CHARACTER。工具也不接受通过查询参数临时切换上帝视角；须由用户操作或逐次审批的模式更新。
