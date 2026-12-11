# Agent 剧场

## 三层角色分工

| 角色 | 配置与职责 |
|---|---|
| 戏外主持人 | 使用 `kind="GM"`。固定名称与职责，可配置模型、采样和语音。无自定义名称、人设、头像或立绘。负责幕后规划、出场安排与唯一的全局状态结算，只在定向私聊里简短回复。 |
| 旁白 | 内置固定「旁白」`NARRATOR`，负责公开环境、可观察动作与外在因果。建房时无需添加旁白席位。 |
| 普通角色 | 使用 `kind="CHARACTER"`，扮演自身台词、神态与动作。剧情内的「系统」或「GM」也配置为普通角色。 |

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

角色卡不支持 `PLAYER_PRIVATE`。上表是剧情受众，用户在未锁定的导演模式可检查各层字段。

收窄可见域或跨卡迁移前，用 `theater_room(action="inspect_state_board", room_id=...)` 核对稳定字段 ID。目标分区的同名 `key` 与相同可见域会冲突。多个角色卡的同名字段不能直接合并到同一张 `PLAYER` 卡的同一可见域。

1. 用 `theater_room(action="migrate_state_fields", dry_run=true, ...)` 传入房间 ID、字段 ID 列表、来源、目标与可见域。
2. 用相同参数传 `dry_run=false`，将预览返回的 `revision` 填入 `expected_revision`。版本变化时重新查询和预览。

## 玩家模式、导演模式与防剧透锁

- `theater_query` 和 `inspect_state_board` 按房间当前持久化模式披露房间内容。状态板检查只接受 `action` 和 `room_id`。
- 玩家模式下，`migrate_state_fields` 可将 `shared` 公开字段迁入 `PLAYER` 的 `PLAYER_PRIVATE`，也可将同一角色卡内的 `PUBLIC` 字段收窄为 `ACTOR_PLAYER`。这两种收窄在防剧透锁开启时也可执行。存量公开字段在主动收窄前保留原权限。其他迁移需要未锁定的导演模式。
- 切换导演模式由用户在状态面板操作，或经 `theater_admin(action="update_started_room", perspective="DIRECTOR")` 逐次审批。防剧透锁只能由用户在剧场内解除。

## 幕后结算与公开旁白

常规幕后结算用 `submit_host_settlement` 提交 `actions`。本轮无状态动作时可提交空数组。可选 `narration_cue` 接受最多 240 字的单行提示，用 1～2 句描述可公开的神态、语气、体态或氛围，供紧随其后的公开旁白参考。提示中禁止包含原始数值、私聊原文、随身空间、状态卡面板和任何未公开秘密。收到私聊回显拒绝时，移除私聊细节后重新提交，只保留公开客观变化和可公开阅读的行动建议。

公开旁白聚焦本回合新增的时间推移、动作后果与场景变化，避免复述紧邻上一轮旁白的意象、物品细节与句式。旁白篇幅设为 0 时，自然收束在 2～3 个短段、约 180～280 字。

## 模型与玩家指令

- 房间参数 `host_model_id` 用于主持规划、幕后结算与戏外主持私聊，与主持席位的 `model_id` 同步。未设置时先使用主持席位模型，再使用房间模型。
- `intent_expander_model_id` 指定玩家指令扩写模型，缺省时跟随房间模型。`narrator_model_id` 指定旁白模型。将房间模型覆盖字段设为 `null` 或空白可清除覆盖。
- `player_intent_word_target` 默认 120，范围 0～1000，设为 0 时取消篇幅引导。`player_intent_pov` 可选 `AUTO`、`FIRST_PERSON`、`SECOND_PERSON`、`THIRD_PERSON`。自动人称沿用已有剧情或开场白。
- `default_input_mode` 保存房间的默认输入模式，`INTENT` 扩写主角自身言行，`PROSE` 直接提交正文。指令模式的「继续」直接顺延剧情。纯戏外主持私聊和旁白保留原文。
- 幕后结算里的 `propose_player_choices` 使用 `{"choices":[{"label":"探查门锁","intent":"俯身观察锁孔附近是否有新划痕"},{"label":"绕到后门","intent":"沿墙绕到房屋后侧寻找入口"}]}`。每次提交 2～4 项单行意图。短标题 `label` 最长 24 个字符，具体行动 `intent` 最长 120 个字符。

## 工具分工

| 工具 | 用途 |
|---|---|
| `theater_query` | 查询房间、角色、人设、世界书、只读资料库与可用媒体。删除前用 `preview_delete` 核对目标与影响。 |
| `theater_room` | 创建房间。在未开演且未锁定的草稿中更新配置、开场、初始状态、席位和世界书绑定。开演后仍可按当前模式检查和迁移状态字段。 |
| `theater_character` | 创建或更新角色库卡片。修改特定已开演房间的席位用 `theater_admin`。 |
| `theater_persona` | 创建或更新玩家人设库条目。 |
| `theater_lorebook` | 创建或更新世界书，按词条 ID 更新、删除条目。 |
| `theater_media` | 用当前会话的工作区路径绑定媒体。库头像和库立绘同步至引用该库条目且沿用原头像或对应立绘槽的房间。房间头像与房间立绘覆盖只影响指定席位，主角头像可绑定玩家人设。 |
| `theater_admin` | 逐次审批。更新已开演房间或席位、设置在场、解绑世界书、切换模式与删除房间或库条目。 |
