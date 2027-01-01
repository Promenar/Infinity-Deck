# Infinity Deck 视觉与交互宪法（Design System）

> Version: v1.14 (2026-12-31)
> Status: Active — 全站 UI 设计、原型评审、组件开发与视觉验收唯一权威规范
> Code Truth: `native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/` · `native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/` · `website/src/styles/global.css`

---

## 1. 强制约束总纲（不可违背的宪法红线）

> 本节集中列出全站**双端（Android / macOS）与所有评审原型**必须无条件遵守的强制约束，排在一切材质、色板与组件参考之前。任何新增页面、局部修改、重构与原型均按本节逐项验收。

### 1.0 全站视觉设计追求与气质宣言（一切以「精致」为前提）

Infinity Deck 的全站视觉气质定义为**「神秘、深邃、精致的星尘光学与黑曜石精密仪器感」**，一切前端 UI/UX、原型、官网、品牌动效与实时图形均以此为最高审美北极星：

- **以「精致」为绝对前提**：微粒与像素级细腻、克制留白、温润光影、圆角同心、浑然一体，绝不以“功能能跑”或“原型试水”容忍粗糙毛刺、粗颗粒示意图或工程平庸。
- **四层一体精密数字造物**：统筹「空间留白与减法」「排版与光学材质」「实时图形与着色器（AGSL / SkSL / WebGL 光渗、蓝噪声星尘粒子、3D 莫比乌斯曲面景深、高斯卷积辉光叠加与微纹理）」「物理生命力动效（弹簧阻尼、错峰旋涡重组、连续呼吸）」四个平级层次，把 80% 工艺精度集中在 1–2 个视觉焦点，同时让四周留白彻底静谧并严守帧率与硬件功耗边界。
- **全站媒介统一与真实资产零降级**：字体、数字时钟、容器边界（光学雾带而非塑料硬框）、图标、着色器与动效必须像从同一束光、同一光学世界里长出来的；既有高品质品牌动画与自定义组件须 100% 直调同源实现，严禁手绘粗糙占位替代品。

### 1.1 容器与交互组件第一性原理、置顶组件零滥用白名单与防平铺铁律

全站所有交互原语与容器形态（原地内联、顶栏展开、下拉选单、底部上滑面板、顶部命令浮窗、居中弹窗、独立子页）必须首先遵循四条**可举一反三的第一性原则**，绝不因某组件现成而跨语义偷懒套壳：

1. **就地优先，能内联不新开层**：页面既有标题栏、列表区或卡片槽位已能自然承接该交互时，必须就地展开或原地刷新，严禁为了省事额外叠加上滑面板、模态弹窗或抽屉。典型如列表页搜索/筛选（`对话` 首页、二级列表页），必须就地从顶栏搜索按钮单行原地展开输入框（`+0px` 零纵向撑高）并原位过滤下方列表；简单分组展开、二态切换同理。
2. **载体形态与内容语义、输入方式及视口物理规律自洽**：容器弹出方向与锚点必须契合人机交互物理流向——搜索与跨页全局快速查找天然是“顶部输入 + 中部结果滚动 + 底部软键盘”布局，与自下而上的上滑抽屉天生冲突，因此无论窄屏还是宽屏均严禁使用上滑面板，须采用顶栏内联展开、顶部锚定浮层或顶部居中悬浮命令卡；同理，桌面端从业务工作区进入系统设置页（如录音设置、默认模型、本地模型）必须路由至桌面端 `SettingsTwoPane` 对应分栏，严禁在原工作区内压栈孤立单栏全屏设置页。
3. **顶层置顶组件零滥用白名单（弹窗 / 弹出面板 / 浮动面板三大类严控）**：
   - **居中模态弹窗（`InfinityConfirmDialog` / `RecordingDialog` / `Dialog`）、底部弹出面板（`InfinityBottomSheet` / `InfinityModalSheet`）与浮动面板（`InfinityPopover` / 自定义 `Popup` 面板）**均属打断视线的**前台置顶性质组件**，如无 **100% 不可替代的白名单理由**，坚决禁止使用；
   - **严禁伪装菜单**：凡点击 `⋯` / `⋮` / 选项按钮 / 模式按钮后展开的**纯动作菜单列表**或 **2–7 项闭合单选枚举**（点选即执行或生效关闭，无搜索、无多字段表单、无实时预览、非破坏性确认），双端**一律强制使用紧贴触发点展开的 `InfinityDropdownMenu` + `InfinityMenuItem`**，严禁套用任何居中弹窗、底部弹出面板或大块浮动面板；
   - **唯一合法白名单**：仅当存在以下 100% 必要条件之一时才允许拉起置顶组件——① 不可逆破坏性确认或安全/权限审批（L3）；② 多字段表单、文本/密文输入、实时预览/取色盘/扫码（L2/L3）；③ 动态长列表（需搜索或多级目录钻取的模型/工作区/文件选择器）或多选集合（L2）；
   - **严禁弹层套弹层**（任何 `InfinityBottomSheet` / `InfinityModalSheet` 内严禁再叠弹第二层弹层，须采用单层 `AnimatedContent` 页内钻取、原地折叠或 `InfinityDropdownMenu`）与**严禁业务层裸 `Dialog(`**。
4. **设置项严禁无故平铺单选铁律（防越级也防平铺）**：
   - 对于设置页、弹窗或表单内的 **2–7 项闭合单选枚举**及二态开关，**如无 100% 必要的同屏不可逆风险对比理由**（仅限破坏性删除时的数据命运分叉对比或首次引导整页选型向导），**坚决禁止直接平铺展开为多行 `RadioButton` / `selectableGroup()` 单选列表或卡片堆叠**；
   - 一律收口为最轻单行原语：二态布尔用 `SettingsToggle`，2–3 个极短高频互斥词（每项 ≤ 4 汉字、无副标题）用单行 `InfinitySegmentedControl`，其余 2–7 项闭合单选枚举强制用**单行设置项 + 行尾 `⌄` 紧贴展开的 `InfinityDropdownMenu`**。

| 档位 | 唯一标准载体 | 强制适用边界 | 严禁违规红线 |
| :--- | :--- | :--- | :--- |
| **L0 · 原地切换与内联展开** | `SettingsToggle` / `InfinitySegmentedControl` / `InfinityTabHeader`·`InfinitySearchTopBar` 顶栏内联搜索 | 二态开关；2–3 个高频短词互斥项（每项 ≤ 4 汉字且无副标题）；列表页原地搜索与筛选 | 严禁为开关、2–3 字高频切换或列表页搜索引入任何弹窗/弹出面板/浮动面板，也严禁将二态布尔平铺为 2 行单选列表 |
| **L1 · 轻量下拉选单 / 顶部命令浮窗** | `InfinityDropdownMenu` + `InfinityMenuItem`（紧贴触发点展开，`alignToAnchorEnd = true`，配 `Modifier.infinityMenuHost`）；跨页快速查找用顶部居中黑曜石命令浮窗或顶部锚定搜索浮层 | **所有 `⋯` / 行级纯动作菜单**；**2–7 项闭合单选枚举**（无搜索、无长表滚动、点选即关）；或跨页/快捷键（`⌘K`/`Ctrl+K`）全局快速查找 | **纯动作菜单与闭合单选强制用贴合下拉选单，严禁升格或套壳为居中弹窗、底部上滑面板或浮动面板，也严禁在页面/弹窗内平铺展开为多行单选卡**；下拉菜单必须紧贴入口（内置 `4dp` 间距），严禁悬空脱节 |
| **L2 · 底部弹出面板 / 桌面锚点浮层** | `InfinityBottomSheet` / `InfinityMultiChoiceSheet` / `InfinityValuePickerSheet` | 仅当**原地内联与 L1 均无法成立**且满足 100% 必要白名单之一时允许使用：① **≥ 8 项或动态数据选择器**（模型/工作区/目录/提供商预设，需检索或钻取）；② **多选集合**；③ **含富交互/预览/多字段表单**（滑块、动效预览、取色盘、多字段表单、进度反馈） | **严禁用弹出面板承载动作菜单、闭合单选或独立页面搜索**；**严禁弹层套弹层**（内部子项严禁再叠弹第二层 `InfinityBottomSheet`） |
| **L3 · 居中模态确认弹窗** | `InfinityConfirmDialog` / `InfinityFullscreenDialog` | 不可逆破坏性确认、阻塞性权限/安全审批或全屏编辑器/媒体灯箱 | **严禁用居中弹窗承载纯动作菜单（如 `⋯` 菜单）、普通单选枚举、单步提示或非阻塞搜索**；**严禁业务层直调裸 `Dialog(`** |

- **行尾指示图标语义强绑定（消除“一切都是 `>`”）**：
  - `Icons.Rounded.ExpandMore`（`⌄`）：明确表示原地展开 `InfinityDropdownMenu` 下拉选单；
  - `Icons.Rounded.ChevronRight`（`>`）：仅用于压栈跳转子页，或确需打开 L2 富弹层（搜索/表单/滑块/动效预览）。

### 1.2 UI 文案极端克制与零散落说明铁律

1. **严禁到处堆砌散落的解释性灰字与冗余脚注**：
   - 凡列表项标题、单行副标题、图标或开关状态已清楚表达含义的，所在分组的 **`footer` 必须留空（`null`）**。严禁在已有清晰双行设置项的卡片下方再附加一段小灰字重复解释“点开会怎样”“超时会怎样”“本功能用于什么”。
   - 严禁在设置页、抽屉或弹窗中随手散落与主控件脱离的灰色说明段落、防呆废话或“自我表扬式”功能介绍。
   - **唯一保留白名单**：仅当信息属于**安全风险、不可逆数据/存储边界、账号/权限硬前提、具体报错原因或不可推导的生效范围**且无法放进单行副标题时，才允许保留极简无边框注记（`InfinityTypographicFootnote`，单行 ≤ 16 汉字）。
2. **严禁暴露技术实现与工程黑话**：面向用户的开关、标题、副标题、页脚与提示严禁出现底层实现原理、硬件能力探测、自动降级/回退机制、内部工具 ID、UUID、`sqlite3`/`pandoc`、原始字节数/毫秒时间戳、未格式化的枚举名或默认展开的长哈希（例如「线性马达 / LRA / 多原语 / 振幅波形 / 自动限频 / 系统回退 / 软硬件渲染回退」等）；底层自适应一律静默完成，前端只呈现面向用户意图的极简开关与结果。
3. **单行说明硬限**：常规设置副标题、辅助提示与白名单脚注，以主流手机标准字号（`320–390dp`、`fontScale = 1.0f`）为准一律压至单行（常规中文 **≤ 16 汉字**，不带句尾句号），严禁写出略超行宽导致末尾掉出 2–6 字孤行的“丑陋双行”。
4. **双语同步**：中英文资源（`values/strings.xml` 与 `values-en/strings.xml`）同步维护，UI 源码严禁遗留未本地化的硬编码展示文案；错误提示遵循「发生了什么 + 可执行下一步」二段式结构。

### 1.3 交互原语、图形与材质红线

1. **禁止裸文字替代按钮**：全站任何界面与评审原型不得用无边界的裸文字承担操作。所有交互按钮必须具备可见填充、描边或明确控件边界，并复用 [InfinityButtons.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityButtons.kt) 体系；独立图标按钮须有可访问名称。
2. **禁止 Emoji 充当 UI 图标**：严禁使用 Emoji 符号充当图标、徽章、分类标识、状态指示或占位插画。所有图标统一使用 Material Rounded 矢量图标（`Icons.Rounded.*`）、项目内嵌矢量品牌图标（`res/drawable/ic_provider_*.xml` / `assets/model_brands`）或手绘矢量路径。
3. **禁止实时模糊嵌套叠加**：实时高斯模糊（`FrostedBackdrop` / `RenderEffect`）仅用于窗口级悬浮外框与顶栏（`TOP_BAR`、`FLOATING_INSPECTOR`、`FLOATING_STRIP`、`FLOATING_DRAWER`、`PORTRAIT_DRAWER`、输入浮岛、通知胶囊）。面板内部按钮、卡片、输入控件与芯片必须严格遵守**零实时模糊契约**。
4. **零裸色与原生 MD3 控件禁令**：除 `ui/theme/` 外业务代码严禁硬编码 `Color(0x...)`；严禁直调被拦截的原生 MD3 `Button` / `OutlinedTextField` / `AlertDialog` / `ModalBottomSheet` / `DropdownMenu` / `TabRow` / `Slider` 及业务层裸 `Dialog(`。
5. **语义先于装饰，密度先于套盒**：优先通过排版字重、色阶与间距建立分组，严禁为说明文本、单行提示或简单表单额外套嵌多层边框卡片；严禁出现大卡片内部仅一行字配右下角孤立按钮的“空腹卡”。

### 1.4 布局稳定性、同高与文本溢出红线

1. **同页同类列表严格固定等高**：同一页面或同一分组内的同类列表项（设置行、云端模型行、选项表、单选卡、角色/房间卡等）必须保持统一行高（兄弟行高度差 `≤ 2px`），严禁因文本长短、选中态对勾或标签数量波动导致高度参差不齐。公共底座默认锁定 `singleLineTitle = true`、`subtitleMaxLines = 1` 与尾部 `20dp` 固定勾位。
2. **交互零高度抖动（`+0px` 布局稳定）**：交互中出现或消失的额外控件必须成对过渡并尊重 `rememberAnimationsEnabled()` / 系统减少动效设置；严禁通过增删外挂临时通知条或展开区域撑高已渲染浮窗、卡片或列表，瞬时反馈必须原地复用既有副标、加载态、常驻徽章位或顶部悬浮胶囊（`LocalInfinityNoticeController`）。
3. **字号层级严禁倒挂**：同一卡片或列表行内，说明/副标题字号严禁大于主标题字号（卡片标题下限为 `titleSmall 14sp`）。
4. **四档文本溢出归类（严禁 `TextOverflow.Clip` 硬腰斩）**：焦点状态槽用 `InfinityMarqueeLine`（T1，同屏 `≤ 2` 处）；高密度列表与行尾取值用 `InfinityScrollingLine` / `InfinityMetaLine`（T2）；单值输入框与实时等宽数字用 `singleLine = true` / `tnum` / `MiddleEllipsis`（T3）；仅白名单 6 类内容允许有界多行（T4）。标签行默认严格单行并自动收敛为 `+N`。
5. **禁止双重留白**。二级设置根页按可见顺序编号，组间距为 `InfinitySpacing.SequenceGap`（17dp）。可用宽度达到 640dp 时把组名放入左栏，移动端左栏宽 174dp。阈值与栏宽随大字号同比增加。独立懒列表保留通栏组头和逐行加载。首页及其他普通分组间距为 `InfinitySpacing.SectionGap`（移动端 24dp / 桌面端 20dp），避免上下容器重复留白。
   - 桌面设置双栏中的标准根页采用舒展。页头与分组使用同一组边距，额外空间向右侧多留，正文随窗口扩展至 1040dp，超宽时最多 1080dp。标题列从 152dp 渐增至 204dp，长组标题跟随滚动至组尾。搜索返回键与输入框同步过渡。
   - 普通单栏、移动端及下钻页保留 780dp 居中上限。专用宽度、全画布、检视器和嵌入页遵循各自宿主。

   - 管理多个同类对象时，桌面右侧内容区按实际可用宽度决定是否并排。默认字号中文达到 933dp 展开，低于 909dp 收起，英文额外预留 24dp，字号放大时增加余量。目录取可用宽度的 31.5%，标准字号限制在 310–416dp，详情最大 1040dp。选择和编辑按对象标识保留。单纯选中或缩放不触发连接、同步、授权或删除。
   - 资料库在折叠内屏完全展开时保留 40dp 合并栏，目录与全局入口共存。切离时暂停非活动页及其动效，保留阅读状态。手机和桌面沿用各自导航。

### 1.5 原型自检与自动化防退化门禁

- **原型零脱节自检红线**：评审原型必须直接复用正式组件与宿主内边距规范，严禁手拼裸 `Surface` 套用依赖宿主 padding 的子项；出图送审前必须逐图核对：① **左右对齐基准线**（标题、图标、选中勾是否对齐，零贴边歪斜）；② **弹层/下拉与触发入口的物理贴合关系**（下拉选单须紧贴触发行/按钮，无悬空脱节）；③ **零多余散落解释文案**；④ **深浅双色与窄宽双端无截断/无孤字折行**。
- **自动化静态护栏**：[scripts/ci/check-design-system.py](../../scripts/ci/check-design-system.py)、[scripts/ci/check-text-wrapping.py](../../scripts/ci/check-text-wrapping.py) 与 [scripts/ci/check-component-tree-geometry.py](../../scripts/ci/check-component-tree-geometry.py) 已并入 `scripts/ci/android-static-checks.sh`，自动拦截裸色、原生 MD3 控件、已退役组件、非法 `"·"` 拼接、非 T4 `subtitleMaxLines > 1`、中文列表槽超 16 净字或带句尾句号，并结合 Layoutlib 组件树几何校验同组兄弟行高度差 `≤ 2px`；选择器契约与布局合约同步由 `SettingsVisualPrimitivesContractTest` 守护。

### 1.6 场景与组件索引

先找同类页面，沿用它的网格、导航和信息密度。首页强调对象与分组，二级页强调稳定的浏览顺序，工作区把空间留给当前任务。局部创新先验证能否覆盖同类对象、空态、长文、异常和极端数据，再决定进入共享层。下表仅列正式采用的模式。目录相对 `native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/`。

| 场景 | 设计与交互基线 | 先查实现 |
|---|---|---|
| 外观与首页 | 经典和云银各自跟随明暗、主题色、动态取色及纯黑设置。一级入口共用浮屿导航、浮澜轻列表及选中底面，分组不编号。人物用圆形头像，房间属于场景，深幕用低对比斜剪卡司与蒙版，缺图保留可读层级。 | `IslandNavigation.kt`、`common/FloatingList.kt`、`hub/AgentHubScreen.kt`、`story/TheaterLobbyCast.kt` |
| 菜单与通用弹层 | 经纬用图标轴对齐动作、标题和快捷键，悬停与键盘选中共用反馈。确认框和通用面板以浮澜的柔光、留白区分层次，危险操作单独着色。保留原触发方式和专用表单，新建会话选定智能体即进入。 | `common/InfinityDropdownMenu.kt`、`common/InfinityConfirmDialog.kt`、`common/InfinityBottomSheet.kt` |
| 筛选与多选 | 经纬筛选和排序就近排列，数量与动作间用短线。浮澜批量操作显示已选数，每行勾选独立于当前浏览焦点。窄窗将次要操作收进更多，权限和可达性不变。 | `common/InfinityListTools.kt`、`files/FileManagerHeader.kt` |
| 特殊状态与品牌 | 星隙用于无可读内容的独立区域。空列表、无结果、加载、失败与离线按实际来源区分，缓存和局部错误留在原位。恢复直接回到真实内容。星洄沿用灯珠变形的时间轴、投影与手势，空会话、设置、引导和屏保共享绘制，保留用户选择、减动态和防烧屏移位。 | `common/InfinityPageState.kt`、`chat/LedMorphWordmark.kt`、`chat/LedMorphFilaments.kt` |
| 桌面对象管理 | 提供商、技能包、商店、MCP、媒体模型和主机共享自适应目录。对象间切换保留定位，窄窗逐层返回。表单和敏感操作保持原有确认。 | `common/SettingsObjectLayout.kt`、`DesktopProviderWorkspace.kt`、`settings/MediaObjectLayout.kt` |
| 细节与空间不足 | 文档标明真实发送方式，查看与移除分开。文件状态可查看，多选保留扩展名。录音先保留保存，推理无数据只显示一次。 | `common/FileIdentity.kt`、`recording/RecordingFooter.kt`、`runtime/RuntimeInferenceDetails.kt` |
| 设置与表单 | 行序统一二级页分组、序号、行尾和分隔线。桌面舒展布局让标题与正文共享对齐线。模型选择、会话设置和智能体编辑沿用光谱的功能布局与经纬小标题，能力和容量取实际配置。 | `settings/`、`common/` |
| 会话与检视器 | 保留左右身份差异、精序轮次线及编号。智能体与剧场检视器复用经纬，画室按潮线全宽。双栖工作区文件图标按目录深度对齐。多栏优先保证正文宽度。 | `chat/ChatScreen.kt`、`chat/ExecutionTurns.kt`、`story/TheaterInspectorTrace.kt` |
| 工作台候选与变更 | 查找和命令按真实对象组织，引用仅来自当前工作区，键盘选择优先于发送。日志与文件差异分别表达，按已存事实定位。片段标注省略，统计缺失时保留已知范围。 | `common/QuickFinderPanel.kt`、`chat/WorkbenchReading.kt`、`chat/ExecutionLogDetail.kt`、`common/diff/FileDiffView.kt`、`git/WorkspaceSummary.kt` |
| 阅读与导航 | 流光正文尊重自定义字体，标题用简洁下划线，引用和表格保持低反差。文档沉浸阅读保留读写位置、可选行号与章节细节。会话多轮用左侧刻度代替并列滚动条，按真实问题定位，目录与检视器互斥，原轮次标仍进入执行记录。 | `chat/ChatTurnDirectory.kt`、`chat/ChatTurnMeter.kt`、`rag/DocEditorScreen.kt` |
| 生成、审批与输入 | 流弦节点连接执行过程，可靠总量才显示进度刻度。普通说明轻量内联，长命令、文件差异、权限与多行选项由 `DecisionDetail` 局部承托。操作见 §6.2。潮汐浮岛保持圆形发送与状态光圈同心，菜单原点跟随入口。 | `chat/DecisionFlowLayout.kt`、`chat/TaskProgressScale.kt`、`chat/ChatInlineComponents.kt` |
| 多媒体与附件 | 映带·经纬。消息多图等高横排，溢出才循环，桌面悬停滚轮横移。查看器按原组计数，缩略图与刻度同步定位。返回当前图片，保留缩放、原图操作和减少动态效果。音视频仅展示真实采样和抽帧，缺失时保留可用操作。 | `media/Filmstrip.kt`、`renderer/ImageLightbox.kt`、`media/WorkspaceMediaCards.kt`、`media/WorkspaceMediaTimeline.kt` |
| 剧场与媒体 | 织境的立绘、消息与核心状态共用画面。保留展示模式，状态仅取真实剧本和状态板。桌面 HUD 在消息流顶部，避免不透明横条截断背景。录音与回放按实际采样和说话人着色。 | `story/TheaterStageFusion.kt`、`story/TheaterStageScreen.kt`、`recording/` |
| 全局运行中心 | 浮屿旁、会话顶栏和宽屏主导航共用流弦入口，桌面悬停预览，点按固定。潮讯首页展示潮线推理仪表、通知历史和网络、设备、活动三入口。指标写清范围与覆盖，缺测断开。流弦活动只展示来源确认的阶段与操作，分段进度随阶段重置。收起仅订阅轻量信号，曲线与进程采样限对应视图可见时。 | `runtime/RuntimeEntry.kt`、`runtime/RuntimeCenter.kt`、`runtime/RuntimeDashboard.kt`、`runtime/RuntimeTide.kt` |
| 资料、记忆与数据页 | 资料库经纬分组、澄境概要，长数值保留精确值入口。主动记忆按时间、来源、范围管理，分类用于筛选。潮线用量与流弦传输展示真实序列，统计范围、无数据和零值须可区分。 | `library/LibraryDigest.kt`、`memory/`、`settings/TokenUsageTrend.kt`、`library/TransferRateChart.kt` |

**交付检查**。确认具体组件与数据来源，复查手机、内屏和桌面的常用宽度及窄屏大字，覆盖明暗与连续操作。正文、卡片、键盘、浮岛和检视器切换时，已读位置和主要动作保持可达。材质和动效可以独立提升美感，按显示面积、使用频率和数据量核算代价，静态复用、离屏停绘。对高频界面以同场景滚动和交互实测为准。新增通用规则须同步本索引、令牌和同源示例，明确适用边界。

---

## 2. 品牌人格与视觉识别

Infinity Deck 的视觉定位是 **「黑曜石光学工作台（Obsidian Optical Deck）」**：会话域主打黑曜石毛玻璃沉浸感，非会话域（首页、资料、设置）采用同色阶克制的类 MD3 精修列表与轻描边浮层，以**精密微边扁平（Flat Precision）**按钮与筛选芯片体系贯穿全站。

- **产品名称**：`Infinity Deck`（中文语境统一保持英文产品名 `Infinity Deck`，不拼写为历史曾用名）。
- **核心图形**：深黑曜石圆角方砖承载无限环（`∞`）光学标志（Web 与发行资产位于 `website/public/icon.png`）。
- **默认视觉识别态**：暗色模式（`InfinityThemeMode.DARK`）+ 纯黑背景（`pureBlack = true`）+ **冰蓝默认主色种子**（`#3D9BE9`，`InfinitySchemeStyle.TONAL_SPOT`）+ 熏黑透视玻璃材质（`ComposerSurfaceStyle.FROSTED`）。
- **跨端视觉协同（Android / macOS + 官网）**：桌面端与移动端共享同一套 `jvmSharedMain` 组件原语，通过 `LocalPlatformCapabilities.current.isDesktop` 精准收紧桌面圆角（`14dp` + `0.5dp` 细描边）、行高（`44dp / 56dp`）与设置详情栏的可用宽度；官网 [website/src/styles/global.css](../../website/src/styles/global.css) 共享黑曜石底色阶梯、冰蓝强调色与毛玻璃质感。

---

## 3. 表面纵深与双域材质分层（Surface & Material Elevation）

通过 [InfinitySurfaceMood.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySurfaceMood.kt)（`LocalInfinitySurfaceMood`）自动区分两大视觉语境，避免熏黑强立体浮层在密集列表页制造视觉噪点：

- **会话域（`InfinitySurfaceMood.Obsidian`，由 `ChatRoute` / `ChatScreenContent` 根注入）**：聊天画布、毛玻璃浮岛、检视器、工具/审批卡及会话内弹层/对话框/弹出菜单使用 **4 级黑曜石纵深基底 + 细白描边 + `obsidianTopGlint` 顶缘镜面高光**。
- **非会话域（`InfinitySurfaceMood.Standard`，默认，覆盖对话列表首页 / 资料库 / 设置与管理页）**：一级首页遵循下方的目录规范。其他常规连续列表使用填色分组（`BettboxListGroup`，移动端无描边 `20dp`、桌面端 `14dp` + `0.5dp` 细描边）；底部弹层、确认弹窗、弹出气泡、下拉菜单与独立表单输入框保持柔灰阶精修质感（深色采用 `surfaceContainer` / `surfaceContainerHigh` / `surfaceContainerHighest` + `0.5dp` 柔和描边），全站按钮与芯片统一采用精密微边扁平（零拟物渐变、零顶缘反光弧）。
- **剧场大厅与房间**采用深幕目录与斜剪卡司底图，房间标题和剧情优先，重复班底错开醒目角色。融景立绘在窄栏与状态读数共享高度，宽栏将读数放在消息流顶部，右侧保留大幅立绘。读数只来自当前视角可见的状态板。
- **智能体会话检视器**采用经纬布局，收起与展开共享导航顺序。总览展示真实计划和近期执行，执行页按时间列出独立记录。只有明确的调用关系才能连接到精序消息流的提问轮次。计划进度取自计划步骤，跨任务的命令数量与耗时不表示完成度。资源页在目录前展示当前会话的产物，Git 独立。树状列表按层级预留展开箭头槽，同级文件与目录共用图标中心线和名称起点。
- **首页与分栏目录**采用浮澜。用留白、组名与真实计数组织普通行，省去重复卡片、序号和行间线。圆形头像、房间主图、行尾状态和时间保留业务差异。选中底面跟随可见行移动，滚出后停止绘制。
- **浮屿主导航**依次为对话、剧场、资料、录音、设置。手机底座高 56dp，选中项展开文字。按下时锁定触区，滑动预览，松手确认，滑出取消。底栏与最后一项之间预留滚动余量。宽屏使用侧栏，内屏展开对话时收为 40dp，上方保留列表抽屉和会话分支，下方保留五个入口。桌面同步和外观操作独立置底，纯黑背景保持同色。

### 3.1 会话域四级黑曜石纵深阶梯（暗色模式）

下表列出经典常规深色的默认层级。启用纯黑后，以 §4.1 前的纯黑覆盖规则为准。

| 层级 | 语义角色 | 实底 Token（Kotlin） | Hex | 描边与顶缘高光 | 典型载体 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **L0** | 纯黑画布 / 暗夜页面基底 | `Color.Black` / `InfinityDarkColorScheme.background` | `#000000` / `#131315` | 无 | 页面底层画布、纯黑 OLED 背景 |
| **L1** | 固定面板 / 底部弹层 / 居中面板 | `InfinityObsidianSolidContainer`（内芯片 `InfinityObsidianSolidChip`） | `#070709`（芯片 `#111217`） | `1dp #FFFFFF @ 12–13%` + 顶缘 `1dp #FFFFFF @ 14%` | 固定检视器、底栏表单、侧边栏环境光省电档 |
| **L2** | 对话框 / Popover / 审批卡 / 聊天内联卡 | `InfinityObsidianDialogContainer`（内芯片 `InfinityObsidianDialogChip`） | `#0A0B0F`（芯片 `#13151C`） | `1dp #FFFFFF @ 14–16%` + `0.75dp obsidianTopGlint` | `InfinityConfirmDialog`、`InfinityPopover`、工具执行卡、审批卡 |
| **L3** | 悬浮菜单 / 选中态微层 | `InfinityObsidianMenuContainer`（选中 `InfinityObsidianMenuSelected`） | `#0E1016`（选中 `#191C26`） | `1dp #FFFFFF @ 16%` + `0.75dp obsidianTopGlint` | `InfinityDropdownMenu`、附件弹出菜单、按钮宝石底混色端 |

浅色模式（云白体系）以 `#FBF8FB` 页面底、`#FFFFFF`（`surfaceContainerLowest`）卡片层与 `outlineVariant @ 45–62%` 细描边配合低饱和度阴影建立纵深。

### 3.2 实时毛玻璃材质矩阵（`FrostedBackdrop.kt`）

默认开启毛玻璃材质（`ComposerSurfaceStyle.FROSTED`）时，底层背景内容通过 `Modifier.backdropSource` 录入 `GraphicsLayer`，在接收面叠加 **`20dp` 高斯模糊 + `1.4×` 饱和度补偿**（`RenderEffect.createChainEffect`）与以下角色遮罩：

| 界面角色（`FrostedChromeRole`） | 深色遮罩（`#050508`） | 浅色遮罩（`#FFFFFF`） | 顶缘高光 | 降级策略（环境光省电档 / `AMBIENT`） |
| :--- | :--- | :--- | :--- | :--- |
| `TOP_BAR`（顶栏） | `76%` | `78%` | 无（底缘按滚动渐显 `0.75dp` 细线） | 零模糊熏黑实底 `#070709` / 浅色 `#FFFFFF` |
| `FLOATING_INSPECTOR`（悬浮/壁纸检视器） | `78%` | `78%` | 深 `14%` / 浅 `92%`（`1dp` 外轮廓渐变） | 同上 |
| `FLOATING_STRIP`（边缘浮条 / 输入浮岛） | `78%` | `78%` | 深 `14%` / 浅 `92%` | 同上 |
| `FLOATING_DRAWER`（展开抽屉） | `82%` | `82%` | 深 `10%` / 浅 `92%` | 同上 |
| `PORTRAIT_DRAWER`（竖屏抽屉） | `84%` | `84%` | 深 `15%` / 浅 `92%` | 同上 |
| `DOCKED_INSPECTOR`（无壁纸固定分栏） | 强制零模糊实底 | 强制零模糊实底 | 深 `14%` / 浅无 | 始终零模糊，零额外 GPU 开销 |
| `InfinityNoticeCapsule`（顶部悬浮通知） | `88%` | `90%` | 深 `14%` / 浅 `92%`（`18dp` 竖向高光 + 语义径向微光） | 实底 `#070709` / `#FFFFFF` |

> **聊天壁纸固定分栏例外**：当用户开启聊天壁纸且处于 `FROSTED` 材质时，右侧固定分栏检视器通过 `frosted = true` 切换至 `FLOATING_INSPECTOR`（`78%` 透度），保证与顶栏、输入浮岛通透一致。

---

## 4. 色彩与主题系统（Color Tokens）

源码真相源：[Color.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Color.kt)、[SeededColorScheme.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/SeededColorScheme.kt)、[tokens.json](tokens.json)。

### 外观风格与配色顺序

经典与云银共用组件和业务状态。风格按设备记忆，默认经典。云银以冷银与墨蓝表达精密仪器的金属边缘，列表按整组绘制细边与浅影，浮层复用原有模糊层。色板先解析实际明暗与取色，再应用风格，最后按需覆盖深色表面与交互材质。默认柔和冰蓝使用云银的配套强调色，其他种子、配色算法与系统动态取色保留原始前景和背景色对。聊天、剧场、菜单与面板使用 `LocalDeckSurfaces` 解析材质，网络信号、身份色和媒体内容保持独立语义。

**纯黑背景**在跟随系统、浅色和深色下均可独立设置。只在实际深色时应用，切换模式和风格不重写偏好。经典与云银的页面、固定侧栏、弹窗、菜单、输入区实底均为 `#000000`。浅层控件使用 `#090909`，较高层使用 `#121212`，悬浮菜单选中底使用 `#202020`。细边和高光保持可见，玻璃保留原透明度与模糊，未选中开关轨道使用黑底。焦点、按下、悬停、选中和危险操作保留状态反馈。回归样例见 `PureBlackScreenshotTest.kt`。

### 4.1 主色种子与三档生成算法

- **默认主色**：冰蓝 `InfinityIceBlueSeed`（`#3D9BE9`），在 `TONAL_SPOT` 深色模式下产出通透低眩光的 `#9FD3FF` 级冰蓝强调色，在浅色模式下满足白字 WCAG AA 对比度。
- **内置 11 枚预设主色种子**：冰蓝 `#3D9BE9`、靛紫 `#6366F1`、绯红 `#F43F5E`、翡翠 `#10B981`、琥珀 `#F59E0B`、青碧 `#06B6D4`、星紫 `#8B5CF6`、烈橙 `#F97316`、松绿 `#14B8A6`、品红 `#D946EF`、晴空 `#0EA5E9`。
- **三档配色风格（`InfinitySchemeStyle`）**：
  - `TONAL_SPOT`（柔和，默认）：基于 HCT 压低中性层与主色饱和度，长时间阅读低疲劳；
  - `FIDELITY`（标准）：贴近原种子色相与饱和度，对比均衡；
  - `BRIGHT`（明亮）：严格锁定原色相（`hue` 不漂移），深色推入高饱和中亮区（Tone 58–64）、浅色推入清透高饱和亮区（Tone 44–48），并按实时 `luminance() > 0.34f` 自动切换深/白前景字色。
- **动态取色边界（`InfinityColorSource.DYNAMIC`）**：仅作用于 Material 3 基础色板与部分领域容器色；**网络信号灯三色（`signalOn/Pending/Down`）、浏览器网页高亮描边、触摸锁纯黑遮罩**永不随动态取色偏移，确保状态识别零歧义。

### 4.2 领域语义色（`InfinityDomainColors`）

| 语义组 | 深色 Hex | 浅色 Hex | 使用场景 |
| :--- | :--- | :--- | :--- |
| `success` / `ragReady` | `#4ADE80` | `#146C2E` | 校验通过、索引就绪、连接正常 |
| `warning` | `#FFB95F` | `#825500` | 需确认提示、代理建议、降级警告 |
| `info` / `ragIndexing` | `#AFC6FF` / `#60A5FA` | `#385D98` | 中性状态条、正在建立索引 |
| `error` / `ragError` | `#FFB4AB` / `#F87171` | `#BA1A1A` | 破坏性操作、失败态、拦截报错 |
| `signalOn / Pending / Down` | `#4ADE80` / `#FACC15` / `#F87171` | `#22C55E` / `#F59E0B` / `#EF4444` | 网络与服务连接指示灯（独立于动态取色） |
| 语法高亮（Keyword / Decl / Literal / Fn / String / Comment） | `#D8B4FE` / `#93C5FD` / `#FDE68A` / `#6EE7B7` / `#BAE6FD` / `#9CA3AF` | `#7E22CE` / `#1D4ED8` / `#92400E` / `#047857` / `#075985` / `#5F6368` | 代码块与编辑器高亮 |
| 终端 ANSI 16 色 & 知识图谱 8 实体色 | `InfinityAnsiDark` / `InfinityKgEntityDark` | `InfinityAnsiLight` / `InfinityKgEntityLight` | Linux 终端与原生 Canvas 知识图谱 |

---

## 5. 字体层级、CJK 排版与文本溢出（Typography）

源码真相源：[Type.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Type.kt)、[InfinitySingleLine.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySingleLine.kt)、[InfinityMetaLine.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityMetaLine.kt)、[InfinityTagScrollRow.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityTagScrollRow.kt)。

### 5.1 字体族与字号层级

- **界面与阅读正文（`InfinitySans`）**：遵循系统无衬线字体（`FontFamily.SansSerif`），兼容系统字体与无障碍清晰度。
- **终端、代码块、标识符与命令输出（`InfinityMonospace`）**：强制使用应用内置打包的 **JetBrains Mono NL**（无连字，SIL OFL 1.1），杜绝厂商字体替换导致终端列宽错位。
- **实时计数、耗时、配额与进度数字**：必须设置 `fontFeatureSettings = "tnum"`（等宽表格数字），避免数字跳变引发布局抖动。

| 语义角色 | `InfinityTypography` | 字号 / 行高 | 字重 | 适用场景 |
| :--- | :--- | :--- | :--- | :--- |
| 页面大标题 | `headlineLarge` | `24sp / 36sp` | Bold | 引导页主标题、品牌大标题 |
| 面板 / 区域主标题 | `headlineMedium` | `20sp / 32sp` | SemiBold | 弹窗主标题、空态标题 |
| 顶栏标题 | `titleLarge` | `22sp / 28sp` | Normal | 顶栏页面名称 |
| 卡片与列表行标题 | `titleMedium` / `bodyLarge` | `16sp / 22–24sp` | Medium / Normal | 设置项主标题、卡片主标题 |
| 紧凑卡片主标题 | `titleSmall` | `14sp / 20sp` | Medium | 紧凑提示卡、子模块卡片主标题 |
| 常规正文与按钮文字 | `bodyMedium` / `labelLarge` | `14sp / 20sp` | Normal / Medium | 正文说明、标准按钮标签 |
| 副标题与次级说明 | `bodySmall` | `13sp / 18sp` | Normal | 列表副标题、卡片说明文、白名单脚注 |
| 徽章与微标签 | `labelMedium` / `labelSmall` | `12sp / 16sp` · `11sp / 16sp` | Medium | 状态徽章、分类标签、时间戳 |

### 5.2 CJK 换行三策略与四档溢出（T1–T4）

- **界面文本（默认 `InfinityUiLineBreak`）**：`Strategy.HighQuality` + `Strictness.Strict`，严格执行中文避头尾规则并优先排满行宽。
- **长文阅读（`.forReading()`）**：`LineBreak.Paragraph`，用于聊天正文、Markdown 与文档预览。
- **可编辑输入框（`.forInput()`）**：`LineBreak.Simple`，避免输入单字符触发整段回流。
- **末字防孤（`.keepCjkTailTogether()`）与标识符断行（`.breakableIdentifier()`）**：短提示绑定数字+单位与句尾双字词；路径/URL/模型 ID 仅在分隔符后插入零宽断点。

| 档位 | 标准原语与交互行为 | 适用边界 | 禁令与降级红线 |
| :--- | :--- | :--- | :--- |
| **T1 · 单行自动跑马灯** | `InfinityMarqueeLine` / `InfinityMarqueeText`；严格 1 行、溢出侧 `24dp` 渐隐；起止停顿 `1.5s / 2.5s`、速度 `30dp/s` | **同屏 ≤ 2 处的强焦点动态长标识状态槽**：当前代理出口、当前 Tailnet 节点、自定义镜像域名、运行中单行命令摘要 | 严禁用于高密度并列列表行；减弱动画或静态渲染下自动降级为 T2 |
| **T2 · 单行静态渐隐横滑** | `InfinityScrollingLine` / `InfinityHeaderTitle` / `InfinityTagScrollRow`；严格 1 行不自动滚，溢出侧渐隐，按需横滑 | **高密度列表行、双列资产卡与并列动态标识**：会话/房间/角色/工作区/录音历史行标题与 `subtitleSegments`、顶栏动态标题、`InfinityValueRow` 右侧取值、横向标签条 | 严禁裸 `.horizontalScroll`；禁止 `maxLines = 1` 漏写 `overflow` 或 `softWrap = false` |
| **T3 · 单行静态（严禁跑马灯）** | 原生光标平移、`tnum`、`MiddleEllipsis` / `Ellipsis` | ① 单值可编辑输入框（`singleLine = true`）；② 可框选代码片段与短 ID；③ 实时数字/耗时/速率/百分比；④ 静态紧凑路径槽与短徽章 | 单值输入框禁止省略 `singleLine = true`；占位提示必须单行省略 |
| **T4 · 允许有界多行（明确白名单）** | 自然折行或 `maxLines = 2~6`；多行状态行上下内边距 `>= 10dp` | 仅 **6 类白名单**：① 聊天/剧场正文、Markdown、思考链与桌宠气泡；② 确需大段说明的安全警示、复杂权限边界、报错详情与引导横幅；③ 卡片内容摘要、简介与引用；④ 不可省略的核验值/指纹/密钥；⑤ 双列属性表 `InfinityPropertyRow`；⑥ 多行编辑器与批量输入框 | 严禁将常规设置项副标题借 T4 折成两行；多行项走独立高度档位，不得传染撑高相邻单行项 |

---

## 6. 间距、圆角与组件原语选用矩阵

源码真相源：[Spacing.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Spacing.kt)、[Shape.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Shape.kt)、[InfinityButtons.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityButtons.kt)、[InfinityPillButton.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPillButton.kt)、[InfinityChip.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityChip.kt)。

### 6.1 4dp 网格间距标尺与语义圆角

| Token | 数值 | 语义用途 |
| :--- | :--- | :--- |
| `XSmall` / `Small` / `Medium` | `4dp` / `8dp` / `12dp` | 图标与文字间距、下拉菜单贴合锚点间距、卡片内小块间距 |
| `Large` / `ScreenHorizontal` / `RowHorizontal` | `16dp` | 标准页面左右边距、列表行左右内边距、常规块内边距 |
| `ChatHorizontal` / `ChatMaxWidth` / `SettingsMaxWidth` | `20dp` / `720dp` / `780dp` | 聊天水平呼吸距、宽屏阅读最大行宽、普通设置页居中最大列宽 |
| `SectionGap` / `XLarge` | `24dp`（桌面 `20dp`） | 普通分组间距 |
| `SequenceGap` | `17dp` | 二级设置行序分组间距 |
| `RowSingleLineHeight` / `RowTwoLineHeight` / `RowMultiLineSubtitleHeight` | `48dp` / `64dp` / `84dp`（桌面 `44dp / 56dp`） | 单行/双行/明确 T4 多行副标题列表行标准最小高度 |
| `MinimumTouchTarget` | `48dp` | 全站移动端可点击控件的无障碍最小触控热区 |

| 级别 | Token（`InfinityShapeTokens`） | 数值 | 适用组件 |
| :--- | :--- | :--- | :--- |
| 微圆角 / 小圆角 | `XSmall` / `Small` | `4dp` / `8dp` | 分体操作内接边、状态徽章 |
| 筛选芯片 / 中圆角 | `Chip` / `Medium` | `10dp` / `12dp` | `InfinityFilterChip` / `InfinityChip`、内嵌代码卡、状态条 |
| 输入框凹槽 / 桌面分组 | `Field` / Desktop Group | `14dp` | `InfinityTextField`、桌面端 `BettboxListGroup` |
| 大圆角 / 移动端分组 | `Large` / `ListGroup` | `16dp` / `20dp` | 内容卡、聊天气泡（用户右下 `4dp`）、移动端 `BettboxListGroup` |
| 动作菜单 | `MenuCornerRadius` | `10dp` | 内衬和行圆角各 `5dp`，移动端行高至少 `48dp`，桌面至少 `35dp` |
| 通用确认框与面板 | `InfinityPanelCorner` | `18dp` | 确认框最大宽度 `396dp`，窄窗外边距 `16dp`。专用面板沿用自身外壳 |
| 超大圆角 / 全胶囊 | `XLarge` / `Capsule` | `24dp` / `50%` | 输入浮岛、通知胶囊与进度轨 |

### 6.2 按钮、芯片与列表行细节规范

- **隐锋**是双端通用文字动作。12dp 圆角、低饱和底和细描边。普通动作使用中性色，主要动作以主题色突出，破坏性动作使用错误色并明确后果。保留可见边界，不叠加高光、渐变或实时模糊。
- **微棱**用于提问、保密输入输出及对应回执。在 `PrecisionActions` 作用域内复用同一组件，紧凑与标准圆角分别为 8 和 10dp，主动作实色，次动作细边。多行选项按同组最高行排版，自填与提交留出间距。保密内容不得进入目录、日志和动画残影。
- **动作布局**。紧凑与标准可见高度在触屏为 32 / 34dp、桌面为 28 / 30dp，随字号增长。触屏热区至少 48dp，桌面默认 36dp。按钮按内容取宽，整组对齐逻辑末端，常规间距至少 8dp。宽度不足按优先级整组转竖排，分体箭头保留独立命中区域。键盘焦点、悬停、按压、禁用与完成反馈不得改变布局。圆形图标按钮、发送光圈、筛选页签和通知保持各自的形状。
- **筛选芯片与互斥页签边界**：面板顶部与表单内的互斥单选页签（含剧场检视器顶部「状态 / 判定 / 存档」、画室「插画 / 视频」等）统一采用 `InfinitySegmentedControl` **全圆角微光胶囊**（`CircleShape` 纤薄 `36dp`/`32dp` 可见轨道，保留 `48dp`/`40dp` 无障碍热区，四周严格 `3dp` 等距同心，深色主色微光染底 + `0.75dp` 描边、浅色纯白软阴影 + 主色细描边，图文同色），避免独立芯片堆叠与不对称死灰线框。
- **`InfinityButton` vs `InfinityPillButton`**：常规按钮用 `InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton`；卡片/审批区多按钮自适应防折行行组用 `InfinityPillRow` + `InfinityPillButton`，带附加下拉菜单的主操作用 `InfinitySplitPillButton` / `InfinityPillMenuButton`。
- **顶栏图标按钮、消息操作行与侧栏切换图标**：主工作区顶栏互动按钮统一使用无边框 `InfinityIconButtonVariant.Ghost`；对话与剧场消息底部操作行统一复用 `AssistantActionRow` 单行 `48dp` 无底纹 `Ghost` 图标栅格（剧场剧情正文将 `AutoAwesome` 主色图标作为内置首槽，戏外私聊仅留更多与右键菜单），严禁在 `AssistantActionRow` 外部前置胶囊按钮与负出血重叠；宽屏侧边栏收起/展开图标全站统一采用 `Icons.AutoMirrored.Rounded.MenuOpen` 与 `Icons.Rounded.Menu`。
- **全站内联状态 / 失败 / 建议 / 警示雾带（Obsidian Optical Veil）**：全站所有非瞬时内联条带（`InfinityStatusStrip`、`InfinityInlineFailureStrip`、剧场画室建议/失败/待审批条、草稿预算条、启动/写入暂停/冲突警示横幅）统一采用 `InfinityOpticalVeilContainer`——零封闭圆角外框，左侧 `2dp` 纵向柔化语义光柱配向右渐隐微光雾带（深色 `11% → 3.5% → 0%`、浅色 `8% → 2.5% → 0%`），操作组统一收于正文左对齐下方，采用 `6dp` 柔角低存在感微动作按钮（`InfinityStripActionButton`：`Primary` / `Secondary` / `QuietDismiss`）；严禁在条带右端放置突兀孤立的 `×` 图标，可忽略条带一律提供低权重 `QuietDismiss` 收口词（`暂不` / `忽略` / `收起`）并配合左滑忽略手势。
- **云端模型选择器列表行**：全站所有云端模型选择器统一复用提供商模型管理行视觉结构——左侧 `38dp`（`11dp` 圆角）`ModelBrandTile`，中央严格三行定高（模型名 `15sp SemiBold` / 等宽 `模型 ID · 提供商` `11.5sp` / 彩色类型微标 + 等宽上下文窗 + 能力图标串与 `+N`），右侧固定勾选槽。
- **无框输入行留白守卫**：分组内 `InfinityFieldRow` 的聚焦底线底部内缩 `10dp`，下方紧跟的状态提示行须保有上下留白，禁止贴近分组卡片底边。

### 6.3 标准组件选用矩阵

| 场景 | 唯一标准原语 | 禁止直调的旧/原生控件（`check-design-system.py` 拦截） |
| :--- | :--- | :--- |
| 普通 / 图标 / 悬浮按钮 | `InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton` | 原生 MD3 `Button`、`OutlinedButton`、`TextButton`、`FilledTonalButton`、`ElevatedButton`、`IconButton`、`FloatingActionButton` |
| 表单输入框 | `InfinityTextField`、`InfinityFieldRow`、`InfinitySearchBar` | 原生 MD3 `OutlinedTextField` |
| 筛选芯片 | `InfinityFilterChip` / `InfinityChip` | 原生 MD3 `FilterChip`、`InputChip` |
| 进度与加载指示器 | `InfinityLinearProgressIndicator`、`InfinityCircularProgressIndicator`、`InfinityLoadingIndicator` | 原生 MD3 `LinearProgressIndicator`、`CircularProgressIndicator` |
| 设置分组与列表行 | `InfinitySettingsSection`（二级根页显式传 `ordinal`，`footer` 默认留空）+ `InfinitySettingsItem` / `SettingsToggle` / `InfinityValueRow` | 零散手绘套盒卡片、多余小灰字脚注 |
| 闭合单选枚举（2–7 项）与所有 `⋯`/行级纯动作菜单 | `InfinityDropdownMenu` + `InfinityMenuItem`（行尾配 `ExpandMore` `⌄`，贴合展开） | 裸 MD3 `DropdownMenu`、越级 `InfinityBottomSheet` / `RecordingDialog` / 居中弹窗 / 浮动面板、页面或弹窗内多行平铺单选列表 |
| 富交互 / 动态长列表 / 多选弹出面板 | `InfinityBottomSheet` / `InfinityMultiChoiceSheet` / `InfinityValuePickerSheet`（仅限 100% 必要白名单） | 裸 MD3 `ModalBottomSheet`、弹层套弹层、用弹层冒充动作菜单或闭合单选 |
| 破坏性确认与全屏查看/编辑弹窗 | `InfinityConfirmDialog` / `InfinityFullscreenDialog` | 已退役 `ConfirmDialog`、裸 MD3 `AlertDialog`、业务层裸 `Dialog(`、用居中弹窗承载动作菜单或设置项平铺 |
| 不可逆风险分叉单选卡（极严苛例外） | `InfinityChoiceOptionCard`（仅限不可逆数据后果对比） | 手写 `Surface`/`Row`/`RadioButton` 平铺单选卡 |
| 折叠分区 / 单选分段 / 滑块步进 | `InfinityCollapsibleSection` / `InfinitySegmentedControl` / `InfinitySlider` / `InfinityInlineStepper` | 已退役 `CollapsibleSection`、裸 MD3 `TabRow` / `Slider` |
| 一次性反馈 vs 内联持久条带 | 站内短通知统一走 `LocalInfinityNoticeController`（顶部悬浮胶囊），独立窗口就近挂载同源宿主，共享脱敏历史，操作仅在当前提示中有效。已就地表达的结果无需重复通知；持久状态/失败/建议/警示统一走 `InfinityOpticalVeilContainer`（`InfinityStatusStrip` / `InfinityInlineFailureStrip`）+ `InfinityStripActionButton` | 页面私有 `SnackbarHost`、撑高布局的外挂临时条、封闭硬边框警示方盒与右侧孤立 `×` 图标 |

---

## 7. 交互、动效、触感与多形态适配

### 7.1 动效层级（[Motion.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Motion.kt)）

| 场景 | 标准转场 | 时长与曲线 |
| :--- | :--- | :--- |
| 页面级推入与返回（`NavHost`） | 视差推入（下层左移 `-25%` + 压暗 `12%` 浅 / `30%` 深 + `16dp` 左缘阴影） | 推入 `360ms` / 返回 `300ms`（桌面快切自适应）· `PageSlideEasing` |
| 面板与弹层内层级深入 | 共享 X 轴（`1/10` 宽度位移 + `90ms` 淡出后淡入） | `300ms` · `EmphasizedDecelerate` |
| 短文本数值 / 状态跃迁 | 共享 Y 轴（增上减下）或交叉淡入 | `150–300ms` |
| 额外控件局部显隐 | `expandVertically + fadeIn` / `shrinkVertically + fadeOut`（必须成对进出） | `150–300ms` |
| 按钮按压反馈 | `graphicsLayer { scaleX/Y = 0.975f }` | 按下 `60ms` / 回弹 `150ms` |

### 7.2 线性马达自适应触感与极简开关契约（[InfinityHaptics.kt](../../native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityHaptics.kt)）

触感分为 **交互类**（`TAP` / `STEP` / `SELECTION` / `PRIMARY_ACTION` / `TOGGLE_ON/OFF` / `CONFIRM` / `REJECT` / `DESTRUCTIVE`）、**状态类**（`ATTENTION` / `COMPLETED` / `FAILED`）与 **流式打字类**（`STREAM_TICK`，前台 `RESUMED` 且最小间隔 `52ms`，连续超 `15s` 自动静默）。外观设置仅暴露唯一开关 **「触感反馈」**，底层按 Android 12+ `VibratorManager`（多原语合成 → 旗舰振幅短脉冲 → 系统标准回退）静默自适应，并通过 `dispatchSeq` 去重避免双重振动。

### 7.3 多形态与折叠屏适配契约

- **外屏竖屏窄栏（`≤ 360dp`）与大字号（`1.3×–1.4×`）**：顶栏非标题固定图标区总宽 `≤ 200dp`，超长元数据徽章下沉至副行渐隐横滑（`InfinityPaneHeaderTitle`）；浮岛计数/耗时独立占槽（`tnum`）；按钮组宽度不足时通过 `InfinityPillRow` 整组转竖排满宽。
- **内屏展开、平板与 macOS 宽屏**：左侧导航轨、中央主区、右侧检视器遵循 `InfinityAdaptivePaneHost` 与 `ReportInfinityNoticeHorizontalClearance` 避让协议；挤压分栏所有尺寸计算做好 `<= 0` 边界守卫与最大虚拟尺寸上限。
