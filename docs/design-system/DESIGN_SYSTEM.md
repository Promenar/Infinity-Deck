# Infinity Deck 视觉与交互宪法（Design System）

> Version: v1.0 (2026-12-01)
> Status: Active — 全站 UI 设计、原型评审、组件开发与视觉验收唯一权威规范
> Code Truth: `native-ui/app/src/main/java/com/promenar/infinity/ui/theme/` · `native-ui/app/src/main/java/com/promenar/infinity/ui/common/` · `website/src/styles/global.css`

---

## 1. 品牌人格与视觉宪法总则

Infinity Deck 的视觉定位是 **「黑曜石光学工作台（Obsidian Optical Deck）」**：克制、高密、精确、低眩光，兼具工程仪器的锐度与光学玻璃的层次感。

### 1.1 四条不可违背的宪法铁律

1. **禁止裸文字替代按钮**：全站任何界面与评审原型不得用无边界的裸文字承担操作。所有交互按钮必须具备可见填充、描边或明确控件边界，并复用 [InfinityButtons.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt) 体系。
2. **禁止 Emoji 充当 UI 图标**：严禁使用 Emoji 符号充当图标、徽章、分类标识、状态指示或占位插画。所有图标统一使用 Material Rounded 矢量图标（`Icons.Rounded.*`）、项目内嵌矢量品牌图标（`res/drawable/ic_provider_*.xml` / `assets/model_brands`）或手绘矢量路径。
3. **禁止实时模糊嵌套叠加**：实时高斯模糊（`FrostedBackdrop` / `RenderEffect`）仅用于窗口级悬浮外框与顶栏（`TOP_BAR`、`FLOATING_INSPECTOR`、`FLOATING_STRIP`、`FLOATING_DRAWER`、`PORTRAIT_DRAWER`、输入浮岛、通知胶囊）。承载于面板内部的所有按钮、卡片、输入控件与芯片必须严格遵守**零实时模糊契约**，通过半透膜底色与 1dp 光轨描边融入玻璃背景。
4. **语义先于装饰，密度先于套盒**：界面以可扫读的信息层级和紧凑留白为核心；优先通过排版字重、色阶与间距建立分组，不为说明文本、单行提示或简单表单额外套嵌多层边框卡片。

### 1.2 品牌标识与命名规范

- **产品名称**：`Infinity Deck`（中文语境统一保持英文产品名 `Infinity Deck`，不拼写为历史曾用名）。
- **核心图形**：深黑曜石圆角方砖承载无限环（`∞`）光学标志（Web 与发行资产位于 `website/public/icon.png`）。
- **默认视觉识别态**：暗色模式（`InfinityThemeMode.DARK`）+ 纯黑背景（`pureBlack = true`）+ **冰蓝默认主色种子**（`#3D9BE9`，`InfinitySchemeStyle.TONAL_SPOT`）+ 熏黑透视玻璃材质（`ComposerSurfaceStyle.FROSTED`）。

---

## 2. 表面纵深与材质阶梯（Surface & Material Elevation）

暗色黑曜石体系不依赖传统投影建立层次，而依靠 **4 级黑曜石纵深基底 + 细描边 + 顶缘镜面高光（`obsidianTopGlint`）** 构成清晰的空间前后关系。

### 2.1 四级黑曜石纵深阶梯（暗色模式）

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
| `RowSingleLineHeight` / `RowTwoLineHeight` / `RowMultiLineSubtitleHeight` | `48dp` / `64dp` / `76dp` | 单行/双行/多行副标题列表行标准最小高度 |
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

### 5.3 高密度与零空腹布局铁律

1. **去框化页脚优先**：`InfinitySettingsSection` 默认启用 `typographicFooter = true`，分组说明直接采用无边框排版注记（`InfinityTypographicFootnote`），不为辅助说明画灰色底盒。
2. **禁止同组行高传染**：多行设置项不得通过 `UniformRowHeight` 拉高同组单行设置项，消除列表项内大块垂直空白。
3. **禁止空腹单按钮卡与多层套盒**：不得出现大卡片内部仅放一行简短说明加右下角一颗孤立按钮的空腹布局；操作按钮应紧贴主信息右侧或紧凑底部操作行。
4. **单页双栏最大阅读宽度**：设置页与表单页在大屏右侧栏约束阅读宽（常规 `560–720dp`），避免宽屏下输入框与开关横跨全屏失去视觉关联。

---

## 6. 组件原语库与选用矩阵

### 6.1 按钮体系（方案 C · 微光暗夜光轨胶囊）

统一入口：[InfinityButtons.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityButtons.kt) 与 [InfinityPillButton.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityPillButton.kt)。

- **视觉机理**：暗色主按钮采用黑曜石深底与主色垂直微渐变（上 `lerp(#191C26, accent, 0.36)` → 下 `lerp(#0A0B0F, accent, 0.22)`）+ `1dp` 主色发光轨边（`84%`）+ `0.85dp` 顶缘镜面高光 + `graphicsLayer` 按压缩放（`0.975×`，零重组）；位于毛玻璃容器内自动感知 `LocalFrostedChromeMaterial` 切换半透膜底，零额外模糊开销。
- **7 种语义变体**：`Primary`（主行动）、`AccentSurface`（语义强调次按钮，支持 `accentOverride`）、`Surface`（中性次按钮）、`Outline`（透明细描边）、`Subtle`（轻底细边，替代原生 `TextButton`）、`Destructive`（破坏性主操作）、`DestructiveSurface`（破坏性次操作）。
- **`InfinityButton` vs `InfinityPillButton` 分工边界**：
  - 常规独立按钮、工具栏、底栏与表单操作统一使用 `InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton`；
  - 卡片/审批区多按钮自适应防折行行组使用 `InfinityPillRow` + `InfinityPillButton`（底层已收敛至同一 `InfinityButtonSurface`），带附加下拉菜单的主操作使用 `InfinitySplitPillButton` / `InfinityPillMenuButton`。

### 6.2 标准组件选用矩阵与静态护栏禁用清单

| 场景 | 唯一标准原语 | 禁止直调的旧/原生控件（由 `check-design-system.py` 强制拦截） |
| :--- | :--- | :--- |
| 普通 / 图标 / 悬浮按钮 | `InfinityButton` / `InfinityIconButton` / `InfinityFloatingActionButton` | 原生 MD3 `Button`、`OutlinedButton`、`TextButton`、`FilledTonalButton`、`ElevatedButton`、`IconButton`、`FloatingActionButton` |
| 表单输入框 | `InfinityTextField`（14dp 黑曜石凹槽 + 1.2dp 聚焦光轨）、`InfinityFieldRow`（分组内无框行）、`InfinitySearchBar` | 原生 MD3 `OutlinedTextField` |
| 筛选芯片 | `InfinityFilterChip` / `InfinityChip`（10dp 圆角 + 方案 C 光轨选中态） | 原生 MD3 `FilterChip`、`InputChip` |
| 进度与加载指示器 | `InfinityLinearProgressIndicator`（6dp 微光渐变胶囊轨）、`InfinityCircularProgressIndicator`（圆端细环）、`InfinityLoadingIndicator`（三点律动） | 原生 MD3 `LinearProgressIndicator`、`CircularProgressIndicator` |
| 设置分组与列表行 | `InfinitySettingsSection`（底层共享 `BettboxListGroup` 连续表面）+ `InfinitySettingsItem` / `SettingsToggle` / `InfinityValueRow` | 零散手绘套盒卡片 |
| 折叠分区 | `InfinityCollapsibleSection` | 已退役 `CollapsibleSection` |
| 确认与提示弹窗 | `InfinityConfirmDialog` / `InfinityFullscreenDialog` | 已退役 `ConfirmDialog`、裸 MD3 `AlertDialog` |
| 底部弹层与选项表 | `InfinityBottomSheet` / `InfinityModalSheet` / `InfinityChoiceSheet` / `InfinityOptionSheet` | 裸 MD3 `ModalBottomSheet` |
| 弹出菜单与气泡面板 | `InfinityDropdownMenu` / `InfinityPopover` | 裸 MD3 `DropdownMenu` |
| 单选分段切换 | `InfinitySegmentedControl` | 裸 MD3 `TabRow` |
| 滑块与步进 | `InfinitySlider` / `InfinitySliderInt` / `InfinityInlineStepper` | 裸 MD3 `Slider` |
| 一次性反馈 vs 持久状态 | 一次性结果走 `LocalInfinityNoticeController`（顶部悬浮胶囊）；持久阻塞/校验错误留原位 `InfinityStatusStrip` | 页面私有 `SnackbarHost`、会引发列表跳动的一次性内联结果条 |

> **自动化防退化门禁**：[scripts/ci/check-design-system.py](../../scripts/ci/check-design-system.py) 已并入 `scripts/ci/android-static-checks.sh`，每次静态门禁自动拦截 `ui/theme/` 外的裸色 `Color(0x...)`、未受控的原生 MD3 按钮/输入框/筛选芯片/进度条/弹窗直调、已退役组件以及设计系统资产中的 Emoji 与外链。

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

- **系统减少动效铁律**：所有自定义动画（按压缩放、光晕、环境光浸润、LED 点阵）必须尊重 `rememberAnimationsEnabled()` 与系统移除动画设置；关闭时保持静默零帧循环。
- **布局稳定性铁律**：交互中谨慎改变已渲染区域高度；测连中/同步中等状态优先复用按钮内加载态与顶部悬浮胶囊，杜绝整页抖动。

### 7.2 线性马达精细触感与防疲劳契约（[InfinityHaptics.kt](../../native-ui/app/src/main/java/com/promenar/infinity/ui/common/InfinityHaptics.kt)）

触感分为 **交互类（立即反馈）**、**状态类（关键节点单次提醒）** 与 **流式打字类（可选高频微振）**，共 13 档语义事件：
- **交互类**：`TAP`（次级按钮/图标钮轻点）、`STEP`（滑块/步进刻度）、`SELECTION`（芯片/分段/选项离散切换，点已选不振）、`PRIMARY_ACTION`（发送/保存/录音启停双段机械感）、`TOGGLE_ON` / `TOGGLE_OFF`（开关升降双音）、`CONFIRM`（批准/复制上扬双点）、`REJECT`（拒绝下沉双点）、`DESTRUCTIVE`（删除/清空双沉振）。
- **状态类**：`ATTENTION`（待审批/警告三连轻叩）、`COMPLETED`（超过 10 秒的长回复完成和弦）、`FAILED`（失败三重沉振）；同步接入 `InfinityNoticeHost` 状态悬浮胶囊。
- **流式打字类**：`STREAM_TICK`（回复实时流式输出时的轻柔高频微振），严格限定在前台 `RESUMED`、未开启触摸锁、支持线性马达精细驱动（多原语或硬件振幅短脉冲）的机型上生效；最小间隔 `52ms`（句末标点与换行微幅加重），连续输出超 `15s` 自动静默防疲劳。
- **三档硬件自适应与零重振纪律**：基于 Android 12+ 原生 `VibratorManager`（使用普通权限 `VIBRATE`，零运行时弹窗）并遵循系统触摸振动总开关，按硬件能力自动命中三档驱动：① **多原语合成**（`VibrationEffect.Composition`，如 Pixel/Samsung 等支持 `PRIMITIVE_CLICK`/`PRIMITIVE_TICK` 的机型）；② **高精振幅波形**（`VibrationEffect.createWaveform` 8–24ms 振幅短脉冲，适配 ColorOS O-Haptics / OriginOS / HyperOS 等未开放 AIDL 原语但具备 `AMPLITUDE_CONTROL` 与硬件预置 `EFFECT_CLICK`/`EFFECT_TICK` 的旗舰 X/Z 轴线性马达）；③ **系统标准回退**（不具备上述硬件能力的机型回退 `View.performHapticFeedback` 并静默忽略流式打字微振）。`InfinityButton` / `InfinityIconButton` / `InfinityPillButton` 内置变体默认触感并通过 `dispatchSeq` 自动去重，绝不同一次点按触发双重振动。外观设置页提供 4 项独立开关（总开关、线性马达精细波形、流式打字触感、状态提醒）及内嵌试振条。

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

1. **说人话，清技术黑话**：面向用户的可见文本禁止直接暴露内部工具 ID、UUID、`sqlite3`/`pandoc`、原始字节数/毫秒时间戳、未格式化的枚举名或默认展开的长哈希（SHA-256 仅在校验/复制详情按需呈现）。
2. **禁止同页重复与教学式赘述**：主标题与图标/状态徽章已清晰传达的语义，不再在副标题或底部页脚用整段话重复解释；一次说明只留在一处，优先用 1 行短句（≤ 24 汉字）说明后果或动作边界。
3. **双语一致性**：中英文资源（`values/strings.xml` 与 `values-en/strings.xml`）同步维护，UI 源码禁止遗留未本地化的硬编码展示文案；错误提示遵循「发生了什么 + 可执行下一步」二段式结构。
4. **跨端视觉协同（Android + 官网）**：官网 [website/src/styles/global.css](../../website/src/styles/global.css) 共享黑曜石底色阶梯（`#000000` / `#08090C` / `#0F1117` / `#191C26`）、冰蓝光轨强调色（`#87C6F8` / `#C5E6FF` / `#3979C8`）、胶囊按钮与毛玻璃表面质感，同时保持 Web 原生排版与悬浮交互习惯。
