# Infinity Deck 开发者/Agent 协同规范 (AGENTS.md)

本文件遵循 [AGENTS.md 开放标准](https://agents.md/)，为所有参与 Infinity Deck（曾用名 Infinity Workbench、Nexara）开发的 AI Agent 和人类开发者提供核心开发规范。

## 1. 视觉与交互宪法（最高优先 UI 红线，所有界面与原型改动前必读）

本项目唯一权威视觉规范为 **[视觉与交互宪法（DESIGN_SYSTEM.md）](docs/design-system/DESIGN_SYSTEM.md)**（总入口与交互式 VI 大卡、特效参考实现库见 [docs/design-system/README.md](docs/design-system/README.md)）。凡涉及任何界面设计、原型制作、动效着色器、文案编写或组件实现，以下气质主张与硬约束优先于一切局部习惯，**双端（Android / macOS）与评审原型同步验收**：

- **开发前先对照场景**：所有前端设计、原型、实现与评审先读视觉宪法 §1.6「场景与组件索引」，再读对应章节与同类正式页面源码，明确复用的原语、状态和验收场景。跨页面模式只能在共享层演进。新增或改变通用视觉决策时，同一变更同步宪法、相关令牌、示例与回归证据，执行 `python3 scripts/ci/check-design-system.py`。实验资产归档和已采用的产品规范分开维护。
- **全站视觉气质与「精致」造物追求（最高审美北极星）**：
  - 一切界面、原型与动效必须以**「精致」**为第一前提，全站锁定**「神秘、深邃、精致的星尘光学与黑曜石精密仪器气质」**——四周极致克制留白与静谧，焦点处以蓝噪声星尘微粒、3D 莫比乌斯光学景深、实时着色器（AGSL / SkSL / WebGL）光渗、光学左渐隐雾带与物理微动效承载高密度精密数字造物感；
  - 统筹「空间留白与减法 × 排版光学材质 × 实时图形/着色器 × 物理生命力动效」四层一体，全站文字、容器、时钟、状态与动效须服从同一光学世界观，**既有高品质品牌动效与特效原语须 100% 直调同源实现（严禁粗颗粒示意图、降级仿画或默认塑料控件拼贴）**。
- **容器与交互组件第一性原理、置顶组件零滥用与防平铺铁律（就地优先、最轻载体、双端强制验收）**：
  - 选择任何容器或交互原语前，必须先判断当前页面既有空间与控件是否已能自然承接：**能原地内联就绝不新开层**，严禁因现成组件顺手就跨语义套壳；列表页搜索/筛选须就地从顶栏原地单行展开（`+0px`），跨页全局快速查找须采用顶部锚定浮层或顶部居中命令浮窗；**桌面端从业务工作区进入系统设置页（如录音设置、默认模型、本地模型）必须路由至桌面端 `SettingsTwoPane` 对应分栏，严禁在原工作区内压栈孤立单栏全屏设置页**；
  - **坚决杜绝顶层置顶组件（弹窗 / 弹出面板 / 浮动面板）滥用**：凡点击 `⋯` / `⋮` / 选项按钮 / 模式按钮展开的**纯动作菜单列表**或 **2–7 项闭合单选枚举**（无搜索、无多字段表单、无实时预览、非破坏性确认），双端**一律强制使用紧贴触发点展开的 `InfinityDropdownMenu` + `InfinityMenuItem`**，如无 **100% 必要白名单理由**（不可逆破坏性确认/安全审批、多字段表单/实时预览、≥8 项需搜索的动态选择器、多选集合），坚决禁止弹出居中模态弹窗、底部弹出面板或浮动面板；同时**严禁弹层套弹层**与**严禁业务层裸 `Dialog(`**；
  - **坚决杜绝设置项无故平铺单选**：二态开关用 `SettingsToggle`；2–3 个极短高频互斥项用单行 `InfinitySegmentedControl`；**2–7 项闭合单选枚举强制收口为单行设置项 + 行尾 `⌄`（`Icons.Rounded.ExpandMore`）紧贴展开的 `InfinityDropdownMenu`**，如无 100% 必要的同屏不可逆风险对比理由（如删除会话的数据命运分叉），**坚决禁止在设置页或弹窗内直接平铺展开为多行 `RadioButton` / `selectableGroup()` 单选列表或卡片堆叠**；
  - 行尾箭头语义严格绑定：`⌄`（`ExpandMore`）表示原地展开下拉选单，`>`（`ChevronRight`）仅用于压栈跳转子页或打开合法白名单富弹层。
- **UI 文案极端克制与零散落说明铁律**：
  - **禁止到处乱怼散落的解释性小灰字与冗余脚注**：凡列表项标题、单行副标题、开关状态或控件图标已清楚表达语义的，分组 `footer` **默认留空（`null`）**，严禁在双行设置项下方再补一行重复解释、操作教导或防呆废话；
  - **禁止技术自嗨与过度解释**：面向用户的文案严禁暴露底层实现原理、硬件探测、回退机制或工程黑话；
  - **说明文单行硬限**：常规设置副标题与仅限白名单（安全风险、不可逆数据边界、权限前提）保留的极简脚注，按主流手机标准字号（`320–390dp`）必须严格控制在单行（≤ 16 汉字），严禁拖出孤字双行。
- **按钮、图标、同高与布局稳定红线**：
  - 禁止用裸文字替代按钮组件；复用 `InfinityButtons` 体系，独立图标按钮须有可访问名称；
  - 严禁使用 Emoji 充当图标、徽章或占位插画，统一使用矢量图标；
  - 严禁在实时毛玻璃面板内嵌套实时模糊；`ui/theme/` 外严禁硬编码 `Color(0x...)`；
  - 同组兄弟列表项严格等高；交互中出现或消失的额外控件必须成对过渡并遵循系统减少动态效果设置，严禁外挂临时提示条撑高已渲染布局（`+0px` 稳定）。
- **原型对齐自检红线**：评审原型严禁手拼脱离宿主内边距的裸容器；提交前必须逐图核对左右对齐基准线、下拉菜单与入口的贴合关系、以及零冗余解释文案。

## 2. 核心开发规则与项目治理目录

本项目严格遵循模型全局开发规则，包含：
- **语言规范**：所有解释、规划、文档、注释必须使用简体中文。技术转译时，禁止直接搬运大段英文日志。
- **闭环工作流**：在声称任务完成前，必须通过 **DIA 检查**。
- **文档治理 (DIA 机制)**：每次修改必须评估对核心及按需文档的影响。核心文档包含 `CHANGELOG.md`、`README.md`、`.agent/handover.md`。

`.agent/`（交接、计划、注册表）与 `.pdec`（开发执行契约）是本地治理目录，不进入本仓库：`.agent/` 本身是私有仓库 `Promenar/Infinity-Workbench-governance` 的工作区，`.pdec` 是指向 `.agent/pdec` 的符号链接。新机器上在仓库根执行 `git clone https://github.com/Promenar/Infinity-Workbench-governance.git .agent && ln -s .agent/pdec .pdec`；写入 handover 后在 `.agent/` 内单独提交推送。

项目治理入口：
- **[文档注册表]** — [.agent/registry.md](.agent/registry.md)
- **[跨会话交接说明]** — [.agent/handover.md](.agent/handover.md)
- **[视觉探索资产库](.agent/visual-lab/README.md)** — 每轮视觉探索交付前，将所有候选（含未采用方案）的可复现源码、必要素材、原生预览或网页入口、动态证据、独立评审、用户反馈与采用状态同步到私有治理仓。按库内流程脱敏和校验，更新索引与 HLG，单独提交推送并核对远端；后续反馈或落地时同步更新。禁止只留下本机路径或将实验材料提交到产品仓。

## 3. 技术栈特定红线
本项目是一个包含 Android 原生 Compose UI (`native-ui`) 的多模块项目。
- 遵循 **Jetpack Compose 性能红线** 与 **滚动容器嵌套红线**：
  - 避免在第三方组件回调中叠加 `horizontalScroll()` / `verticalScroll()` 导致崩溃；
  - 网络/IO 必须在 `Dispatchers.IO`。
- **单元测试门禁**：对核心业务逻辑（数据转换、状态流转、ViewModel 等）的更改，必须同步编写并运行通过对应的单元测试。
- **Android/Gradle 编译清理**：当出现诡异的编译问题时，务必首先执行 `./gradlew clean`。

## 4. 项目排障沉淀

当前 Android 任务显式指定 `distribution` 风味；日常默认仅验证侧载（`sideload`）渠道，全量门禁日常使用标准命令包括 `native-ui/` 下的 `:shared:testAndroidHostTest`、`:app:testSideloadDebugUnitTest`、`:app:lintSideloadDebug`、`:app:assembleSideloadDebug`、多进程并行截图 `python3 scripts/ci/validate-screenshots-parallel.py`（等价全量 `:app:validateSideloadDebugScreenshotTest`），以及仓库根下的 `bash scripts/ci/android-static-checks.sh`、`python3 scripts/ci/check-native-page-alignment.py`；仅在用户显式要求、改动触及 Play 专属边界或准备 Play 发行时补跑 `:app:testPlayDebugUnitTest`、`:app:assemblePlayDebug` 与 `python3 scripts/ci/check-distribution-manifests.py`。两个渠道的 APK、mapping 与设备构建入口见 [docs/distribution-builds.md](docs/distribution-builds.md)。

验证与出包门禁按变更范围分为三档执行：

- **L1 局部快门禁（含日常签名包真机验收）**：适用于边界清晰、无跨模块交叉调用的局部 UI 调整、文案/样式微调或独立小修复（包含通过 `scripts/release/build-signed-local.py` 构建签名侧载 Release 包装到真机验收）。执行对应静态检查（`check-text-wrapping.py` 或 `bash scripts/ci/android-static-checks.sh`）、Compose Preview 对照、受影响组件的定向截图校验（`python3 scripts/ci/validate-screenshots-parallel.py --tests '<过滤>'` 或 `:app:validateSideloadDebugScreenshotTest --tests <过滤>`）、受影响类的定向 `:shared:testAndroidHostTest --tests <过滤>`（渠道单测用 `:app:testSideloadDebugUnitTest --tests <过滤>`；纯视觉无逻辑改动仅编译核验 `:shared:compileAndroidMain :app:compileSideloadDebugKotlin`）以及签名包真机实测；可跳过全量单元测试、全量截图基线、全量 `:app:lintSideloadDebug` 与 `play` 渠道构建。
- **L2 高风险与共享边界回归**：适用于触及全站共享 UI 原语或全局排版（如 `Type.kt`、`InfinitySettingsItem`、`InfinityDialog`、`MarkdownText`）、Room Schema/迁移、备份恢复、安全/权限/审批、工具执行与协议路由、构建/清单/R8 混淆规则或 `play`/`sideload` 渠道分流的改动。默认只跑 `sideload` 渠道完整回归（分阶段执行全量 `:shared:testAndroidHostTest` + `:app:testSideloadDebugUnitTest`、多进程全量 `python3 scripts/ci/validate-screenshots-parallel.py` 与 `:app:lintSideloadDebug`）；**除非用户显式指定或本轮改动触及 Play 专属代码/测试/清单/渠道分流边界，禁止顺带运行 Play 单元测试与构建**。
- **L3 对外公开发版门禁（仅限 GitHub Release）**：仅适用于对外推送版本标签触发 `.github/workflows/release.yml` 发布 GitHub Release（不作用于日常构签名包真机验收）。发版目标须具备本机全量门禁与签名侧载 Release 真机验收通过证据；自最近一次全量门禁通过后若源码、资源与构建配置均无实质变动（仅同步版本号、`CHANGELOG.md` 或文档），直接复用既有全量证据并跳过重复执行，仅核验静态检查与发行元数据。

`release.yml` 保留静态契约、版本输入校验、API 31 / `minimum` deviceTest、API 36 minifiedTest 黑盒及侧载 API 31/36 的签名 APK 冷安装；签名构建只依赖静态检查和版本输入校验，只构建侧载 Release 并检查 16KB 页对齐。GitHub Release 只发布侧载 APK；版本名无后缀或为 `-beta` 时设为 Latest，其它后缀标为预发布。发布等待冷安装与两类设备作业全部通过。API 35/36 的 `full` deviceTest 由仅手动触发的 `device-regression.yml` 按需执行。

- **ADB 脱敏诊断桥优先排障与覆盖度维护门禁**：
  - 诊断真机业务逻辑故障（工具调用反复失败、入参/回执偏差、状态板或剧场编排异常、审批目标异常、消息或持久化状态错乱等）时，**优先通过宿主机脚本 `scripts/dev/adb_session_trace.py`**（底层走 `DiagnosticDumpProvider`，需设备端在「设置 → 开发者选项」启用开发者模式与 ADB 实时调试桥）非侵入导出完整脱敏文本或 `rich-jsonl` 轨迹，禁止优先通过串流截屏/人工翻屏读取业务日志，也不得无故打断用户当前会话。常用入口：`sessions`（含普通会话与剧场房间）、`timeline latest --failed-only`、`call latest <callId> [--attempt N]`、`message latest <messageId>`、`recent --since <seq>`（Sideload 正式版与 Debug 版开放本地脱敏业务正文，含剧场活跃分支私聊、思考过程、同步回合、状态板工具载荷及防剧透锁定房间业务内容；Play 正式版自动走 `distribution_policy` 省略；凭据/密钥清洗与 `secret_tool` 保密工具及回执始终硬防泄露）。
  - **业务逻辑变更同步核查覆盖度**：凡新增或修改会话消息结构、工具调用账本、审批流、剧场编排、状态板、子代理、后台任务、保密工具或相关 Room/持久化字段与错误码时，必须同步检查并补全 `DiagnosticDumpProvider`、`SessionTraceExporter`、`RichSessionTrace`、`AdbTraceRedactor` 与 `scripts/dev/adb_session_trace.py` 的可观测性覆盖及脱敏策略，防止排障接口滞后于业务演进。
- **真机端到端验收真实模型调用与临时会话隔离规范**：
  - Android 与 macOS 真机端到端验收均允许发起真实模型调用（包括流式对话、工具调用与少量生图测试），但必须在**单独新建的临时测试会话**中执行，严禁向用户既有日常会话发送测试消息，验收完成后及时删除该临时测试会话以避免污染跨设备同步历史。
  - 真实调用优先选择已有订阅的模型（如 DeepSeek、GLM、MiniMax 等）；Gemini 系列按 API 用量计费，除明确验证 Gemini 专属能力外尽量避免调用。
- **Markdown 渲染排障分层**：遇到“Markdown 标记存在但排版堆成一坨”时，必须先区分两类根因：
  - 文本中已有换行，但渲染库按 CommonMark 软换行规则吞掉换行；
  - 上游模型原始输出已经缺少真实换行，只剩标题、列表、表格等 Markdown 标记压在同一行。
- 对第一类问题优先检查渲染库配置（例如 `eolAsNewLine`、段落 padding）；对第二类问题优先检查流式/协议层是否丢换行，再考虑在 `MarkdownText` 预处理层做窄范围边界修复，且必须保护行内代码、链接和缩进代码块。

### 构建、测试加速与硬件并行纪律

本节为长期固化纪律，所有会话与压缩续跑均须严格遵守：

- **多代理与 Swarm 主控串行把控构建验证**：多代理或 Swarm 协作实行职责分离——主控独占需求确认与原型对齐、总体架构与施工拆解、代码/分支/工作树合并，以及全部本地 `./gradlew`（编译、单测、Lint、打包）、`validate-screenshots-parallel.py`、Compose Preview 渲染、`Nexara-release` 签名构建、真机/模拟器 ADB 端到端验收与发版部署；子代理（含外部 CLI / Sol 施工节点）仅负责功能探索、代码施工、编写配套局部单元测试源码及不触发编译与设备占用的纯文本级静态自查，严禁自行执行编译、跑测、渲染、打包或设备验证。
- **默认仅侧载（禁止擅自跑 Play）**：当前未在 Google Play 正式发版，日常开发、L1/L2 回归与真机签名出包一律只跑 `sideload` 渠道；除非用户当轮显式要求，或改动触及 `src/play/`、`src/testPlay/`、双渠道清单/权限分流逻辑或准备正式 Play 上架，否则禁止执行 `:app:testPlay*`、`:app:assemblePlay*` 或 `build-signed-local.py --play`。
- **常开构建缓存与配置缓存**：`native-ui/gradle.properties` 已固定开启 `org.gradle.caching=true`、`org.gradle.parallel=true`、`org.gradle.configuration-cache=true` 与 `org.gradle.configuration-cache.parallel=true`；严禁在命令中添加 `--no-daemon`、`--no-parallel`、`--no-build-cache` 或 `--no-configuration-cache`（排查缓存损坏除外）。新增或修改 `build.gradle.kts` 任务与 Provider 时，禁止在 `.map {}` / `provider {}` 中捕获顶层脚本属性、`project` 或 `gradle` 对象，确保配置缓存持续命中。
- **多核多进程并行执行测试与截图**：
  - 全量截图验证在多核主机**禁止**直接跑单进程串行的 `./gradlew :app:validateSideloadDebugScreenshotTest`；统一执行 `python3 scripts/ci/validate-screenshots-parallel.py`（自动按本机 CPU 与内存启动多进程 Layoutlib JVM 并行渲染，并复用配置缓存、增量编译与完整 XML 校验；支持 `--tests '<过滤>'` 定向校验、`--shards <N>` 调并发度与 `--update` 并行更新参考图）。
  - 完整 Sideload JVM 单测已在 `build.gradle.kts` 按多核并行（本机开发机默认上限 `12` 进程、CI 上限 `8` 进程，单进程 `1g` 堆，可用 `-Pinfinity.unitTestForks=<n>` 调节）。
- **分阶段跑重型 Gradle 任务（禁止一锅烩并行塞爆守护进程）**：严禁在单条 `./gradlew` 命令中同时拼接全量单测 + 全量截图 + Lint + 多变体 APK 打包（易触发 Gradle 守护进程 OOM 生成大 `.hprof` 并在 Worker 屏障处挂死）。迭代期使用 `--tests` 定向快验；全量回归按阶段串行切分执行（静态检查 → 单测 → 并行截图脚本 → 必要时 Lint / 打包），跨阶段复用配置缓存与常驻守护进程，切换开销 `<1s`。
- **延迟升版与复用增量产物**：`versionCode`/`versionName` 变更会触发 `BuildConfig` 重编译，务必在全部测试、截图与 Lint 通过后，于最终提交与出包前一次性升版；签名包用 `python3 scripts/release/build-signed-local.py --sha <提交>` 在仓库同级长期发行工作树 `Nexara-release` 构建，只装真机时只构建侧载渠道（不加 `--play`）。
- **其余日常效率守则**：截图参考先在 Compose Preview 确认窄屏、大字号与中英文布局再更新基线；改变既有行为前先检索并同步测试旧预期；纯 UI 且已有单测覆盖时跳过 `deviceTest` 变体直接真机验收；清理开发缓存只修剪过期条目，不整体删除活跃 `~/.gradle/caches`。

## 5. 交付 Git 闭环

- 用户已授权：每轮任务完成验证、准备向用户交付前，必须将本轮应纳管成果提交并推送当前工作分支，不再等待用户逐次提醒。
- 提交前必须复核暂存清单与 diff，排除密钥、签名材料、`secure_env/`、`artifacts/`、构建产物及任何 `.infinity-*`、`.nexara-*` 测试临时目录（如 `.infinity-workspace-*`、`.nexara-backup-test*`）；不得借机纳入无关或无法确认来源的修改。
- commit/push 授权不包含 tag、PR、GitHub Release、强推或历史改写；这些操作仍需用户明确授权。用户当轮明确要求暂停提交或不推送时，以最新指令为准。

## 6. 版本号规则

- 每次构建签名正式版装到真机，或对外发布安装包，都先把 `native-ui/app/build.gradle.kts` 的 `versionCode` 加 1。debug 构建、只跑门禁或重装同一提交的安装包不升版本。
- `versionName` 采用 `主.次.补丁-beta`：
  - 包含一组用户可见的新功能时，次版本号加 1，补丁号归零；
  - 只含修复时，补丁号加 1；
  - `-beta` 后缀保留到用户决定转为正式版。
- 升版本与出包在同一提交完成：
  - 把 `CHANGELOG.md` 顶部 `[Unreleased]` 的内容切为 `## [版本名] - YYYY-MM-DD` 工程记录小节，并新开空的 `[Unreleased]`；
  - 按 [docs/release-notes-style.md](docs/release-notes-style.md) 在 `docs/release-notes/v<versionName>.md` 编写面向用户的精简版 GitHub Release 说明（常规版 150–450 字、跨多版里程碑 ≤600 字，禁源码路径、内部设计代号与夸张词），并用 `python3 scripts/ci/release-metadata.py --check-style` 校验；**准备对外发版前必须先核对上一公开 GitHub Release 标签——若自上一公开版以来跨越了多个内部装机版，须将本版 `docs/release-notes/v<versionName>.md` 补全为覆盖自上一公开版至今的完整用户向汇总说明，不能只写最后一个补丁版**；
  - 同步 `README.md`、`docs/guide/` 与 `.agent/registry.md` 中的当前版本描述。
- 交付报告写明版本名、versionCode 与安装包 SHA-256。
- 对外发布与官网同步闭环（发版会话须完整执行以下四步，缺一不可）：
  1. **发版前核验**：确认本版已通过 L3 门禁，且 `docs/release-notes/v<versionName>.md` 已覆盖自上一公开 Release 以来的全部用户可见变更并通过 `python3 scripts/ci/release-metadata.py --check-style`，版本提交已推送 `main`；
  2. **推送注释标签并跟踪 CI**：经用户明确授权后执行 `git tag -a v<versionName> -m "Infinity Deck v<versionName>"` 与 `git push origin v<versionName>`，追踪 `.github/workflows/release.yml`（已对 `release-metadata.py` 强制启用 `--check-style` 拦截漏写精选说明）全部作业通过，并核对 GitHub Release 公开页面正文、侧载 APK 与 `.sha256` 资产一致；
  3. **发版后刷新官网与部署上线**：GitHub Release 公开后，在 `website/` 执行 `npm run snapshot`（将最新公开 Release 写入 `website/src/data/release-snapshot.json`），核对 `README.md`、`docs/guide/` 与官网 `website/src/data/gallery.mjs` / `website/src/i18n.mjs` 内容后运行 `npm test && npm run build`，将快照与同步改动提交推送 `main`，再执行 `npx wrangler@4.152.0 pages deploy dist --project-name infinity-workbench --branch main --commit-hash <HEAD_SHA>` 部署到 Cloudflare Pages（`https://infinityware.work`），实测回读 `/download/` 与 `/changelog/` 确认新版本与校验值已生效；
  4. **治理闭环**：同步 `.agent/registry.md` 的最新公开发行版、Actions 运行号与官网部署链接，按 HLG 追加交接记录并在 `.agent/` 提交推送。完整构建与发布细节见 [docs/distribution-builds.md](docs/distribution-builds.md)。

---
*规范更新于 2026-12-26。请每次开启新会话时首先阅读本文件（尤其是第 1 节视觉与交互宪法），并检查 `.agent/handover.md` 的 Next Steps！*
