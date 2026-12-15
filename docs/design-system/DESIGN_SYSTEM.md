# Infinity Deck 视觉与交互宪法（Design System）

> Version: v1.5 (2026-12-08)
> Status: Active — 全站 UI 设计、原型评审、组件开发与视觉验收唯一权威规范
> Code Truth: `native-ui/app/src/main/java/com/promenar/infinity/ui/theme/` · `native-ui/app/src/main/java/com/promenar/infinity/ui/common/` · `website/src/styles/global.css`

---

## 1. 品牌人格与视觉宪法总则

Infinity Deck 的视觉定位是 **「黑曜石光学工作台（Obsidian Optical Deck）」**：会话域主打黑曜石毛玻璃沉浸感，非会话域（首页、资料、设置）采用同色阶克制的类 MD3 精修列表与轻描边浮层，以**精密微边扁平（Flat Precision）**按钮与筛选芯片体系贯穿全站。

### 1.1 五条不可违背的宪法铁律

1. **禁止裸文字替代按钮**：全站任何界面与评审原型不得用无边界的裸文字承担操作。所有交互按钮必须具备可见填充、描边或明确控件边界，并复用 [InfinityButtons.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt) 体系。
2. **禁止 Emoji 充当 UI 图标**：严禁使用 Emoji 符号充当图标、徽章、分类标识、状态指示或占位插画。所有图标统一使用 Material Rounded 矢量图标（`Icons.Rounded.*`）、项目内嵌矢量品牌图标（`res/drawable/ic_provider_*.xml` / `assets/model_brands`）或手绘矢量路径。
3. **禁止实时模糊嵌套叠加**：实时高斯模糊（`FrostedBackdrop` / `RenderEffect`）仅用于窗口级悬浮外框与顶栏（`TOP_BAR`、`FLOATING_INSPECTOR`、`FLOATING_STRIP`、`FLOATING_DRAWER`、`PORTRAIT_DRAWER`、输入浮岛、通知胶囊）。承载于面板内部的所有按钮、卡片、输入控件与芯片必须严格遵守**零实时模糊契约**，通过半透膜底色与 1dp 光轨描边融入玻璃背景。
4. **语义先于装饰，密度先于套盒**：界面以可扫读的信息层级和紧凑留白为核心；优先通过排版字重、色阶与间距建立分组，不为说明文本、单行提示或简单表单额外套嵌多层边框卡片。
5. **禁止前端 UI 文案塞入过度解释性文字与技术术语**：面向用户的开关、标题、副标题、页脚与提示严禁暴露底层实现原理、硬件能力探测、自动降级/回退机制或工程黑话（例如「线性马达 / LRA / 多原语 / 振幅波形 / 自动限频 / 防疲劳 / 系统回退 / 软硬件渲染回退」等）；平台差异与硬件自适应能力一律在底层静默完成，前端只呈现面向用户意图的极简开关与结果。

### 1.2 品牌标识与命名规范

- **产品名称**：`Infinity Deck`（中文语境统一保持英文产品名 `Infinity Deck`，不拼写为历史曾用名）。
- **核心图形**：深黑曜石圆角方砖承载无限环（`∞`）光学标志（Web 与发行资产位于 `website/public/icon.png`）。
- **默认视觉识别态**：暗色模式（`InfinityThemeMode.DARK`）+ 纯黑背景（`pureBlack = true`）+ **冰蓝默认主色种子**（`#3D9BE9`，`InfinitySchemeStyle.TONAL_SPOT`）+ 熏黑透视玻璃材质（`ComposerSurfaceStyle.FROSTED`）。

---

## 2. 表面纵深与双域材质分层（Surface & Material Elevation）

通过 [InfinitySurfaceMood.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySurfaceMood.kt)（`LocalInfinitySurfaceMood`）自动区分两大视觉语境，避免熏黑强立体浮层在密集列表页制造视觉噪点：

- **会话域（`InfinitySurfaceMood.Obsidian`，由 `ChatRoute` / `ChatScreenContent` 根注入）**：聊天画布、毛玻璃浮岛、检视器、工具/审批卡及会话内弹层/对话框/弹出菜单使用 **4 级黑曜石纵深基底 + 细白描边 + `obsidianTopGlint` 顶缘镜面高光**。
- **非会话域（`InfinitySurfaceMood.Standard`，默认，覆盖对话列表首页 / 资料库 / 设置与管理页）**：连续列表使用无描边填色分组（`BettboxListGroup`）；底部弹层、确认弹窗、弹出气泡、下拉菜单与独立表单输入框保持柔灰阶精修质感（深色采用 `surfaceContainer` / `surfaceContainerHigh` / `surfaceContainerHighest` 柔灰阶底 + `0.5dp` 柔和描边），全站按钮与芯片统一采用精密微边扁平（零拟物渐变、零顶缘反光弧）。

### 2.1 会话域四级黑曜石纵深阶梯（暗色模式）

| 层级 | 语义角色 | 实底 Token（Kotlin） | Hex | 描边与顶缘高光 | 典型载体 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **L0** | 纯黑画布 / 暗夜页面基底 | `Color.Black` / `InfinityDarkColorScheme.background` | `#000000` / `#131315` | 无 | 页面底层画布、纯黑 OLED 背景 |
| **L1** | 固定面板 / 底部弹层 / 居中面板 | `InfinityObsidianSolidContainer`（内芯片 `InfinityObsidianSolidChip`） | `#070709`（芯片 `#111217`） | `1dp #FFFFFF @ 12–13%` + 顶缘 `1dp #FFFFFF @ 14%` | 固定检视器、底栏表单、侧边栏环境光省电档 |
| **L2** | 对话框 / Popover / 审批卡 / 聊天内联卡 | `InfinityObsidianDialogContainer`（内芯片 `InfinityObsidianDialogChip`） | `#0A0B0F`（芯片 `#13151C`） | `1dp #FFFFFF @ 14–16%` + `0.75dp obsidianTopGlint` | `InfinityConfirmDialog`、`InfinityPopover`、工具执行卡、审批卡 |
| **L3** | 悬浮菜单 / 选中态微层 | `InfinityObsidianMenuContainer`（选中 `InfinityObsidianMenuSelected`） | `#0E1016`（选中 `#191C26`） | `1dp #FFFFFF @ 16%` + `0.75dp obsidianTopGlint` | `InfinityDropdownMenu`、附件弹出菜单、按钮宝石底混色端 |

浅色模式（云白体系）以 `#FBF8FB` 页面底、`#FFFFFF`（`surfaceContainerLowest`）卡片层与 `outlineVariant @ 45–62%` 细描边配合低饱和度阴影建立纵深。

### 2.2 实时毛玻璃材质矩阵（`FrostedBackdrop.kt`）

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

## 3. 色彩与主题系统（Color Tokens）

源码真相源：[Color.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Color.kt)、[SeededColorScheme.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/SeededColorScheme.kt)、[tokens.json](tokens.json)。

### 3.1 零裸色铁律

除 `ui/theme/` 包内文件外，业务页面与通用组件**严禁硬编码 `Color(0x...)`**。所有颜色必须经 `MaterialTheme.colorScheme`、`MaterialTheme.infinityDomainColors` 或 `ui/theme/` 导出的语义常量获取。

### 3.2 主色种子与三档生成算法

- **默认主色**：冰蓝 `InfinityIceBlueSeed`（`#3D9BE9`），在 `TONAL_SPOT` 深色模式下产出通透低眩光的 `#9FD3FF` 级冰蓝强调色，在浅色模式下满足白字 WCAG AA 对比度。
- **内置 11 枚预设主色种子**：冰蓝 `#3D9BE9`、靛紫 `#6366F1`、绯红 `#F43F5E`、翡翠 `#10B981`、琥珀 `#F59E0B`、青碧 `#06B6D4`、星紫 `#8B5CF6`、烈橙 `#F97316`、松绿 `#14B8A6`、品红 `#D946EF`、晴空 `#0EA5E9`。
- **三档配色风格（`InfinitySchemeStyle`）**：
  - `TONAL_SPOT`（柔和，默认）：基于 HCT 压低中性层与主色饱和度，长时间阅读低疲劳；
  - `FIDELITY`（标准）：贴近原种子色相与饱和度，对比均衡；
  - `BRIGHT`（明亮）：严格锁定原色相（`hue` 不漂移），深色推入高饱和中亮区（Tone 58–64）、浅色推入清透高饱和亮区（Tone 44–48），并按实时 `luminance() > 0.34f` 自动切换深/白前景字色。
- **动态取色边界（`InfinityColorSource.DYNAMIC`）**：仅作用于 Material 3 基础色板与部分领域容器色；**网络信号灯三色（`signalOn/Pending/Down`）、浏览器网页高亮描边、触摸锁纯黑遮罩**永不随动态取色偏移，确保状态识别零歧义。

### 3.3 领域语义色（`InfinityDomainColors`）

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

## 4. 字体层级与 CJK 排版宪法（Typography）

源码真相源：[Type.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Type.kt)。

### 4.1 字体族契约

- **界面与阅读正文（`InfinitySans`）**：遵循系统无衬线字体（`FontFamily.SansSerif`），兼容用户系统字体与无障碍清晰度。
- **终端、代码块、标识符与命令输出（`InfinityMonospace`）**：强制使用应用内置打包的 **JetBrains Mono NL**（无连字，SIL OFL 1.1，`R.font.jetbrains_mono_nl_regular` / `bold`），杜绝厂商字体主题替换系统等宽字体导致终端列宽错位。
- **实时计数、耗时、配额与进度数字**：必须设置 `fontFeatureSettings = "tnum"`（等宽表格数字），避免数字跳变引发布局抖动。

### 4.2 字号层级与严禁倒挂铁律

| 语义角色 | `InfinityTypography` | 字号 / 行高 | 字重 | 适用场景 |
| :--- | :--- | :--- | :--- | :--- |
| 页面大标题 | `headlineLarge` | `24sp / 36sp` | Bold | 引导页主标题、品牌大标题 |
| 面板 / 区域主标题 | `headlineMedium` | `20sp / 32sp` | SemiBold | 弹窗主标题、空态标题 |
| 顶栏标题 | `titleLarge` | `22sp / 28sp` | Normal | 顶栏页面名称 |
| 卡片与列表行标题 | `titleMedium` / `bodyLarge` | `16sp / 22–24sp` | Medium / Normal | 设置项主标题、卡片主标题 |
| 紧凑卡片主标题 | `titleSmall` | `14sp / 20sp` | Medium | 紧凑提示卡、子模块卡片主标题 |
| 常规正文与按钮文字 | `bodyMedium` / `labelLarge` | `14sp / 20sp` | Normal / Medium | 正文说明、标准按钮标签 |
| 副标题与次级说明 | `bodySmall` | `13sp / 18sp` | Normal | 列表副标题、卡片说明文、页脚注记 |
| 徽章与微标签 | `labelMedium` / `labelSmall` | `12sp / 16sp` · `11sp / 16sp` | Medium | 状态徽章、分类标签、时间戳 |

> **层级防倒挂铁律**：同一卡片或列表行内，**说明/副标题字号严禁大于其上方主标题字号**（例如禁止使用 `labelMedium 12sp` 做卡片标题而下方用 `bodySmall 13sp` 做正文）。卡片标题下限为 `titleSmall (14sp)` 或与正文同号加粗配高对比色，绝不允许主弱次强。

### 4.3 CJK 换行三策略与防孤字契约

- **界面文本（默认 `InfinityUiLineBreak`）**：`Strategy.HighQuality` + `Strictness.Strict`，严格执行中文避头尾规则（句号、问号、右引号不得落行首）并优先排满行宽。
- **长文阅读（`.forReading()` → `InfinityReadingLineBreak`）**：`LineBreak.Paragraph`，用于聊天消息正文、Markdown 渲染与知识库文档预览。
- **可编辑输入框（`.forInput()` → `InfinityInputLineBreak`）**：`LineBreak.Simple`，避免输入单个字符触发整段重排回流。
- **末字防孤与单位绑定（`.keepCjkTailTogether()`）**：短提示、横幅、对话框正文与页脚说明使用该方法绑定“数字 + 单位”不换行空格（`U+00A0`）及句尾双汉字词连接符（`U+2060`），防止窄屏大字号下留下单字孤行。
- **技术标识符断行（`.breakableIdentifier()`）**：文件路径、URL、模型 ID 与哈希值仅在分隔符后插入零宽断点（`U+200B`），严禁在单词或版本号（如 `3.1`）中间硬断。

### 4.4 单行约束、跑马灯与文本溢出四档契约（T1–T4）

源码真相源：[InfinitySingleLine.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinitySingleLine.kt)、[InfinityMetaLine.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityMetaLine.kt)、[InfinityTagScrollRow.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityTagScrollRow.kt)。

紧凑状态行、动态节点/模型/路径标识与单值配置行出现意外双行折行会破坏高度节奏与视觉秩序。全站所有文本与容器溢出严格按四档归类，严禁无约束折行、严禁漏写 `overflow` 导致 `TextOverflow.Clip` 硬腰斩，也严禁在全屏密集列表同时开启自动跑马灯制造视觉噪点：

| 档位 | 标准原语与交互行为 | 适用边界 | 禁令与降级红线 |
| :--- | :--- | :--- | :--- |
| **T1 · 单行自动跑马灯** | `InfinityMarqueeLine` / `InfinityMarqueeText`；严格 1 行、溢出侧 `24dp` `BlendMode.DstIn` 渐隐；起止停顿 `1.5s / 2.5s`、速度 `30dp/s`；手指触碰可随时接管横滑 | **同屏 ≤ 2 处的强焦点动态长标识状态槽**：当前代理出口、当前 Tailnet 连接节点、自定义镜像源域名、终端/后台运行中单行命令摘要 | 严禁用于高密度并列列表行；必须尊重 `rememberAnimationsEnabled()` 与 `LocalInspectionMode`，减弱动画或静态渲染下自动静默降级为 T2（零后台帧循环） |
| **T2 · 单行静态渐隐横滑** | `InfinityScrollingLine` / `InfinityHeaderTitle` / `InfinityTagScrollRow`；严格 1 行不自动滚，溢出侧 `BlendMode.DstIn` 渐隐，按需手指横滑（路径类设 `alignEnd = true` 优先露出末尾文件名） | **高密度列表行、双列资产卡片与并列动态标识**：会话/房间/角色/世界书/目录/工作区/分支/合集/录音历史行标题与 `subtitleSegments`；影视制片等双列资产网格卡片标题与底栏元信息；顶栏动态标题与副行；MCP / ComfyUI / 模型 / 路由 / 下载路径；`InfinityValueRow` 右侧值与所有横向标签/胶囊条 | 严禁使用无渐隐的裸 `.horizontalScroll`；双列资产卡禁止用 `minLines = 2, maxLines = 2` 制造孤字折行与空行空洞；`InfinitySettingsRowLayout` 的 `subtitleSegments` 与 `InfinityMetaLine(maxLines = 1)` 必须保持真单行；禁止 `maxLines = 1` 漏写 `overflow` 或 `softWrap = false` |
| **T3 · 单行静态（严禁自动跑马灯）** | 原生光标平移、`fontFeatureSettings = "tnum"`、`TextOverflow.MiddleEllipsis` / `TextOverflow.Ellipsis` | ① **所有单值可编辑输入框**（`singleLine = true`：URL、名称、搜索栏、地址栏、密钥框，聚焦后由原生光标横向滚动，严禁叠加跑马灯）；② **可核对/框选的代码片段与短 ID**；③ **实时数字、耗时、速率与百分比**（`maxLines = 1, softWrap = false, tnum`）；④ **静态紧凑路径槽**（`MiddleEllipsis` 保头尾与后缀）及短状态徽章 | 单值输入框禁止省略 `singleLine = true`；输入框与搜索栏占位提示必须 `maxLines = 1, overflow = TextOverflow.Ellipsis` |
| **T4 · 允许双行 / 多行折行（明确白名单）** | 自然折行或有界 `maxLines = 2~6`；**多行状态行外层容器上下内边距必须 `>= 10dp`**，杜绝与分割线贴边挤压 | 仅以下 **6 类内容**允许保留多行：① 聊天/剧场正文、流式 Markdown、展开思考链与桌宠气泡；② **确需大段文字才可说明清楚**的安全警示、复杂权限边界说明、连接异常、报错详情与引导横幅（常规设置项说明文严禁借 T4 折成两行，详见第 8.2 条）；③ 卡片内容摘要、简介、提示词预览与引用摘录；④ 不可省略的安全核验值与完整凭据（SSH SHA-256 指纹对比、公钥、解锁后密钥）；⑤ 详情查看器双列属性表（`InfinityPropertyRow`）；⑥ 多行编辑器与批量输入框（YAML / JSON / Prompt / 代码 / 每行一条规则或节点 URI） | 严禁将「动态单标识」与「静态多行警示」混用同一 `maxLines = 2` 文本框；严禁把普通配置项说明文写超一行产生丑陋双行或 2–4 字孤行；多行说明项须走独立高度档位，不得传染撑高相邻单行列表项 |

---

## 5. 间距、圆角与高密度布局规范

源码真相源：[Spacing.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Spacing.kt)、[Shape.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Shape.kt)。

### 5.1 4dp 网格间距标尺（`InfinitySpacing`）

| Token | 数值 | 语义用途 |
| :--- | :--- | :--- |
| `XSmall` / `Small` / `Medium` | `4dp` / `8dp` / `12dp` | 图标与文字间距、关联元素紧间距、卡片内小块间距 |
| `Large` / `ScreenHorizontal` / `RowHorizontal` | `16dp` | 标准页面左右边距、列表行左右内边距、常规块内边距 |
| `ChatHorizontal` / `ChatMaxWidth` | `20dp` / `720dp` | 聊天正文水平呼吸距、宽屏阅读最大行宽 |
| `SectionGap` / `XLarge` | `24dp` | 相邻设置分组之间的唯一标准间距（**严禁上下容器叠加产生 40–48dp 双重留白**） |
| `RowSingleLineHeight` / `RowTwoLineHeight` / `RowMultiLineSubtitleHeight` | `48dp` / `64dp` / `84dp` | 单行/双行/明确 T4 多行副标题列表行标准最小高度 |
| `MinimumTouchTarget` | `48dp` | 全站所有可点击控件的无障碍最小触控热区 |

### 5.2 语义圆角家族

| 级别 | Token（`InfinityShapeTokens`） | 数值 | 适用组件 |
| :--- | :--- | :--- | :--- |
| 微圆角 | `XSmall` | `4dp` | 分体胶囊内接边、行内代码徽章、极细标签 |
| 小圆角 | `Small` | `8dp` | 品牌微标底砖、小型状态徽章、弹出菜单项 |
| 筛选芯片 | `Chip` | `10dp` | `InfinityFilterChip` / `InfinityChip` 筛选芯片 |
| 中圆角 | `Medium` | `12dp` | 内嵌代码卡、状态条、列表内子卡 |
| 输入框凹槽 | `Field` | `14dp` | `InfinityTextField` 表单输入框与紧凑输入槽 |
| 大圆角 | `Large` | `16dp` | 标准内容卡、工具执行卡、聊天消息气泡（用户右下角收口 `4dp`） |
| 列表分组 | `ListGroup` | `20dp` | `InfinitySettingsSection` / `BettboxListGroup` 连续列表容器 |
| 超大圆角 | `XLarge` / `SheetTop` | `24dp` | 对话框容器、底部弹层顶角、输入浮岛、顶部悬浮通知胶囊 |
| 全胶囊 | `Capsule` (`CircleShape`) | `50%` | 全部行动按钮、圆形图标按钮、进度条轨道 |

### 5.3 高密度、定高与零空腹布局铁律

1. **去框化页脚优先**：`InfinitySettingsSection` 默认启用 `typographicFooter = true`，分组说明直接采用无边框排版注记（`InfinityTypographicFootnote`），不为辅助说明画灰色底盒。
2. **同页同类列表严格固定等高铁律**：同一页面或同一列表分组内的同类列表项（设置行、云端模型选择行、选项表、单选卡片、剧场角色卡、世界书卡、房间卡等）必须保持统一固定行高，明确限定标题、副标题与摘要的最大行数并单行省略或渐隐横滑；严禁因单条文本较长、点选态切换对勾或标签数量波动导致同一类列表项高度参差不齐。公共列表底座（`InfinitySettingsRowLayout`、`InfinityOptionItem`、`InfinityStepperSetting`）默认锁定 `singleLineTitle = true`、`subtitleMaxLines = 1` 与尾部 `20dp` 固定勾选占位；设置分组内混有单行与标准双行副标题项时，经 `UniformRowHeight` 统一按 `64dp` 对齐；仅明确声明合法 T4 多行说明项时升至 `84dp`（对齐 2 行副标题实测高度），且不得传染撑高相邻项。窄屏确认弹窗统一由 `InfinityConfirmDialog` 默认启用 `usePlatformDefaultWidth = false`（水平 `24dp` 边距、上限 `360dp`）释放外屏横向空间，多选项弹窗卡片统一复用 `InfinityChoiceOptionCard`。
3. **标签默认单行与 `+N` 收敛铁律**：列表项与卡片内的标签行默认严格单行展示，超出可用宽度时通过实测剩余宽度自动收敛为 `+N` 徽章（严禁横向裁切半个字，也严禁放任无约束折行）。仅当该位置的标签数量可预期、并经过预先版式设计确保双行视觉均衡不会出现大半空行时，才允许采用双行标签。
4. **无框输入行留白守卫**：分组内 `InfinityFieldRow` 的聚焦底线底部内缩 `10dp`，其下方紧跟的状态提示行（如 `ProviderAddressHint`）必须保有上下留白，禁止贴近或重合分组卡片 `20dp` 圆角底边。
5. **禁止空腹单按钮卡与多层套盒**：不得出现大卡片内部仅放一行简短说明加右下角一颗孤立按钮的空腹布局；操作按钮应紧贴主信息右侧或紧凑底部操作行。
6. **单页双栏最大阅读宽度**：设置页与表单页在大屏右侧栏约束阅读宽（常规 `560–720dp`），避免宽屏下输入框与开关横跨全屏失去视觉关联。

---

## 6. 组件原语库与选用矩阵

### 6.1 按钮与芯片体系（精密微边扁平 · Flat Precision）

统一入口：[InfinityButtons.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt)、[InfinityPillButton.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPillButton.kt) 与 [InfinityChip.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityChip.kt)。

- **视觉机理（零拟物渐变 · 零顶缘反光弧）**：全站所有按钮、圆形图标钮与筛选芯片均采用纯平 2D 表面与 `graphicsLayer` 按压缩放（`0.975×`，零重组），严禁叠加纵向明暗鼓包渐变或 `obsidianTopGlint` 顶缘高光弧。主行动（`Primary`）与危险主操作（`Destructive`）采用纯色高对比实底无描边，清晰锚定唯一主操作；强调次按钮（`AccentSurface`）、中性次按钮（`Surface`）、弱描边（`Outline`）、轻量有界（`Subtle`）与危险次按钮（`DestructiveSurface`）采用纯色低透微染底面 + `0.5–0.75dp` 极细发丝边，与扁平分段控件和分组卡片浑然一体；位于毛玻璃容器内自动感知 `LocalFrostedChromeMaterial` 微调透度，零额外模糊开销。
- **筛选芯片与互斥页签边界**：`InfinityFilterChip` / `InfinityChip` 采用 `10dp` 柔润圆角与纯平底面（选中态 `primary @ 16%` 暗 / `12%` 浅 + `0.75dp` 柔边，未选中态 `surfaceContainerHigh` 暗 / `surfaceContainerLow` 浅 + `0.55dp` 极轻边）；面板顶部等互斥单选页签（含剧场检视器顶部「状态 / 演员 / 图谱 / 设置」）统一采用 `InfinitySegmentedControl` 单轨扁平滑块，避免独立芯片堆叠。
- **`InfinityButton` vs `InfinityPillButton` 分工边界**：
  - 常规独立按钮、工具栏、底栏与表单操作统一使用 `InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton`；
  - 卡片/审批区多按钮自适应防折行行组使用 `InfinityPillRow` + `InfinityPillButton`（底层已收敛至同一 `InfinityButtonSurface`），带附加下拉菜单的主操作使用 `InfinitySplitPillButton` / `InfinityPillMenuButton`。
- **顶栏图标按钮与侧栏切换图标全站统一**：对话、资料库、剧场等主工作区顶栏互动按钮统一使用无边框沉浸式 `InfinityIconButtonVariant.Ghost`（禁止为顶栏图标额外加画圆形外框）；宽屏/展开态下侧边栏收起与展开按钮全站统一采用 `Icons.AutoMirrored.Rounded.MenuOpen`（收起侧栏）与 `Icons.Rounded.Menu`（展开侧栏）。
- **全站云端模型选择器列表行规范**：全站所有云端模型选择器（会话模型、默认模型、智能体/子代理、资料库、桌宠、剧场等）统一复用提供商模型管理行视觉结构——左侧 `38dp`（`11dp` 圆角 + 细描边）`ModelBrandTile`，中央严格三行定高（模型名 `15sp SemiBold` / 等宽 `模型 ID · 提供商` `11.5sp` / 彩色类型微标 + 等宽上下文窗 + 能力图标串与 `+N`），右侧固定勾选槽，收纳于 `BettboxListGroup` 与对齐正文起点的 `InfinityGroupDivider`。

### 6.2 标准组件选用矩阵与静态护栏禁用清单

| 场景 | 唯一标准原语 | 禁止直调的旧/原生控件（由 `check-design-system.py` 强制拦截） |
| :--- | :--- | :--- |
| 普通 / 图标 / 悬浮按钮 | `InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton` | 原生 MD3 `Button`、`OutlinedButton`、`TextButton`、`FilledTonalButton`、`ElevatedButton`、`IconButton`、`FloatingActionButton` |
| 表单输入框 | `InfinityTextField`（14dp 黑曜石凹槽 + 1.2dp 聚焦光轨）、`InfinityFieldRow`（分组内无框行）、`InfinitySearchBar` | 原生 MD3 `OutlinedTextField` |
| 筛选芯片 | `InfinityFilterChip` / `InfinityChip`（10dp 圆角 + 精密微边纯平底面） | 原生 MD3 `FilterChip`、`InputChip` |
| 进度与加载指示器 | `InfinityLinearProgressIndicator`（6dp 微光渐变胶囊轨）、`InfinityCircularProgressIndicator`（圆端细环）、`InfinityLoadingIndicator`（三点律动） | 原生 MD3 `LinearProgressIndicator`、`CircularProgressIndicator` |
| 设置分组与列表行 | `InfinitySettingsSection`（底层共享 `BettboxListGroup` 连续表面）+ `InfinitySettingsItem` / `SettingsToggle` / `InfinityValueRow` | 零散手绘套盒卡片 |
| 折叠分区 | `InfinityCollapsibleSection` | 已退役 `CollapsibleSection` |
| 确认与提示弹窗 | `InfinityConfirmDialog`（默认 `usePlatformDefaultWidth = false`，水平 `24dp` 边距上限 `360dp`） / `InfinityFullscreenDialog` | 已退役 `ConfirmDialog`、裸 MD3 `AlertDialog`、业务层裸 `Dialog(` |
| 弹窗/弹层单选卡片 | `InfinityChoiceOptionCard`（标题内联图标 + 通栏单行副标题 + 右侧垂直居中单选指示） | 各页面手写 `Surface`/`Row` 单选选项卡 |
| 底部弹层与选项表 | `InfinityBottomSheet` / `InfinityModalSheet` / `InfinityChoiceSheet` / `InfinityOptionSheet`（默认严格单行 + `20dp` 固定勾位） | 裸 MD3 `ModalBottomSheet` |
| 弹出菜单与气泡面板 | `InfinityDropdownMenu` / `InfinityPopover` | 裸 MD3 `DropdownMenu` |
| 单选分段切换 | `InfinitySegmentedControl` | 裸 MD3 `TabRow` |
| 滑块与步进 | `InfinitySlider` / `InfinitySliderInt` / `InfinityInlineStepper` | 裸 MD3 `Slider` |
| 一次性反馈 vs 持久状态 | 一次性结果走 `LocalInfinityNoticeController`（顶部悬浮胶囊），浮窗/卡片内瞬时反馈原地复用既有行内副标、按钮文案或常驻徽章位（`+0px` 高度变化）；持久阻塞/校验错误留原位 `InfinityStatusStrip` | 页面私有 `SnackbarHost`、会引发浮窗或列表高度跳动的外挂一次性内联通知条/展开区 |
| 单行溢出与多段元数据 | 焦点状态槽 `InfinityMarqueeLine` / `InfinityMarqueeText`（T1）；列表与顶栏 `InfinityScrollingLine` / `InfinityHeaderTitle` / `InfinityTagScrollRow`（T2）；分段元数据 `InfinityMetaLine` | 裸 `.horizontalScroll` 无渐隐、单值框漏写 `singleLine = true`、`maxLines = 1` 漏写 `overflow`、多段 `" · "` 裸拼串 |

> **自动化防退化门禁**：[scripts/ci/check-design-system.py](../../scripts/ci/check-design-system.py)、[scripts/ci/check-text-wrapping.py](../../scripts/ci/check-text-wrapping.py) 与 [scripts/ci/check-component-tree-geometry.py](../../scripts/ci/check-component-tree-geometry.py) 已并入 `scripts/ci/android-static-checks.sh`，每次静态门禁自动拦截 `ui/theme/` 外的裸色 `Color(0x...)`、未受控的原生 MD3 控件与裸 `Dialog(`、已退役组件、全量拆分 XML 与 `<plurals>` 未分类声明豁免（`<!-- wrap-check: allow (non-ui|title|single-line|sentence): <原因> -->`）的含 `"·"` 拼接串、新增非 T4 `subtitleMaxLines > 1`、中文列表槽超过 16 净字或带句尾句号的文案，并结合 Layoutlib 组件树几何校验（同组兄弟行高度差 `≤ 2px`）；存量棘轮（`scripts/ci/baselines/text-wrapping-ratchet.json`）已清零至 `0 / 0 / 0`。

---

## 7. 交互、动效、触感与多形态适配

### 7.1 动效层级（[Motion.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/theme/Motion.kt)）

| 场景 | 标准转场 | 时长与曲线 |
| :--- | :--- | :--- |
| 页面级推入与返回（`NavHost`） | 视差推入（下层左移 `-25%` + 压暗 `12%` 浅 / `30%` 深 + `16dp` 左缘阴影） | 推入 `360ms` / 返回 `300ms` · `PageSlideEasing (0.2, 0, 0, 1)` |
| 面板与弹层内层级深入 | 共享 X 轴（`1/10` 宽度位移 + `90ms` 淡出后淡入） | `300ms` · `EmphasizedDecelerate (0.05, 0.7, 0.1, 1)` |
| 短文本数值 / 状态跃迁 | 共享 Y 轴（増上减下）或交叉淡入 | `150–300ms` |
| 额外控件局部显隐 | `expandVertically + fadeIn` / `shrinkVertically + fadeOut`（必须成对进出） | `150–300ms` |
| 按钮按压反馈 | `graphicsLayer { scaleX/Y = 0.975f }` | 按下 `60ms` / 回弹 `150ms` |

- **系统减少动效铁律**：所有自定义动画（按压缩放、光晕、环境光浸润、LED 点阵、`InfinityMarqueeLine` 跑马灯）必须尊重 `rememberAnimationsEnabled()` 与系统移除动画设置；关闭时保持静默零帧循环（跑马灯自动降级为静态渐隐横滑）。
- **布局稳定性铁律**：交互中严禁通过增删外挂通知条或展开区域改变已渲染浮窗、卡片或列表的容器高度；测连中/同步中/已最新/无连接等瞬时或一次性反馈必须原地复用既有行内副标、按钮加载态、常驻徽章位或顶部悬浮胶囊，确保零高度抖动（`+0px`）。

### 7.2 线性马达自适应触感与极简开关契约（[InfinityHaptics.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHaptics.kt)）

触感分为 **交互类（立即反馈）**、**状态类（关键节点单次提醒）** 与 **流式打字类（前台高频微振）**，共 13 档语义事件：
- **交互类**：`TAP`（次级按钮/图标钮轻点）、`STEP`（滑块/步进刻度）、`SELECTION`（芯片/分段/选项离散切换，点已选不振）、`PRIMARY_ACTION`（发送/保存/录音启停双段机械感）、`TOGGLE_ON` / `TOGGLE_OFF`（开关升降双音）、`CONFIRM`（批准/复制上扬双点）、`REJECT`（拒绝下沉双点）、`DESTRUCTIVE`（删除/清空双沉振）。
- **状态类**：`ATTENTION`（待审批/警告三连轻叩）、`COMPLETED`（超过 10 秒的长回复完成和弦）、`FAILED`（失败三重沉振）；同步接入 `InfinityNoticeHost` 状态悬浮胶囊。
- **流式打字类**：`STREAM_TICK`（回复实时流式输出时的轻柔高频微振），仅在前台 `RESUMED`、未开启触摸锁且具备线性马达硬件能力时触发；最小间隔 `52ms`（句末标点与换行微幅加重），连续输出超 `15s` 自动静默防疲劳。
- **单开关 + 三档硬件静默自适应**：外观设置仅暴露唯一开关 **「触感反馈」**（禁止堆砌线性马达、流式开关、试振条或硬件状态技术文案）。底层基于 Android 12+ `VibratorManager`（普通权限 `VIBRATE`，零运行时弹窗）在启动时无振静默探测并按三档自适应：① **多原语合成**（`VibrationEffect.Composition`）；② **旗舰振幅短脉冲**（`hasAmplitudeControl()` 且四项预置短效果 `EFFECT_CLICK / EFFECT_TICK / EFFECT_HEAVY_CLICK / EFFECT_DOUBLE_CLICK` 均受硬件支持，以 8–24ms 振幅短脉冲适配 ColorOS O-Haptics / OriginOS / HyperOS 等 X/Z 轴线性马达）；③ **系统标准回退**（不具备线性马达硬件时自动回退 `View.performHapticFeedback` 并静默忽略流式微振）。`InfinityButton` / `InfinityIconButton` / `InfinityPillButton` 内置变体触感并通过 `dispatchSeq` 去重，绝不双重振动。

### 7.3 多形态与折叠屏适配契约

- **外屏竖屏窄栏（`≤ 360dp`）与大字号（`1.3×–1.4×`）**：
  - 顶栏非标题固定图标区总宽控制在 `≤ 200dp`，超长元数据徽章自动下沉至标题副行渐隐横滑（`InfinityPaneHeaderTitle`），杜绝页头挤压重叠；
  - 浮岛与运行坞计数/耗时独立占槽（`tnum` 不折行不截断），标题槽允许省略；
  - 按钮组宽度不足时通过 `InfinityPillRow` 整组转竖排满宽，按钮文字永不拆两行。
- **内屏展开与平板宽屏（双栏 / 三栏）**：
  - 左侧导航轨、中央主区、右侧检视器或详情页遵循 `InfinityAdaptivePaneHost` 与 `ReportInfinityNoticeHorizontalClearance` 避让协议，确保顶部悬浮胶囊精准居中于当前主操作栏上方；
  - 挤压分栏（如同时打开画布与检视器）所有尺寸计算必须做好 `<= 0` 边界守卫与最大虚拟尺寸上限，杜绝除零或约束溢出崩溃。

---

## 8. 微文案与信息表达规范

1. **说人话，严禁过度解释性与技术性文案（宪法铁律）**：面向用户的可见文本禁止塞入实现原理、硬件能力探测、降级/回退机制、内部工具 ID、UUID、`sqlite3`/`pandoc`、原始字节数/毫秒时间戳、未格式化的枚举名或默认展开的长哈希；底层自动适配能力静默完成，前端只保留面向用户意图的极简文案与开关。
2. **UI 说明文字硬性单行铁律（宪法强制）**：所有设置项副文、滑块说明、辅助提示、开关解释与表单脚注，**除确因语义复杂、非多行无法表达清楚的白名单内容（如安全风险警示、复杂权限边界说明、具体报错原因）外，一律强制压缩至单行**，严禁写出略超行宽导致末尾掉出 2–6 字孤行的“丑陋双行”。单行达标基准**以主流手机分辨率/DPI 与标准字号（典型容器宽 `320–390dp`、`fontScale = 1.0f`）为准**（常规中文说明文控制在 **≤ 16 汉字**），不按超大展开屏放宽字数上限，也不因大字号无障碍缩放的极端折行而放任标准字号下出现双行；主标题与图标/状态徽章已清晰传达的语义严禁在副标题中重复解释。
3. **双语一致性**：中英文资源（`values/strings.xml` 与 `values-en/strings.xml`）同步维护，UI 源码禁止遗留未本地化的硬编码展示文案；错误提示遵循「发生了什么 + 可执行下一步」二段式结构。
4. **跨端视觉协同（Android + 官网）**：官网 [website/src/styles/global.css](../../website/src/styles/global.css) 共享黑曜石底色阶梯（`#000000` / `#08090C` / `#0F1117` / `#191C26`）、冰蓝光轨强调色（`#87C6F8` / `#C5E6FF` / `#3979C8`）、胶囊按钮与毛玻璃表面质感，同时保持 Web 原生排版与悬浮交互习惯。
