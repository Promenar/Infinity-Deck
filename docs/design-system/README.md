# Infinity Deck 设计系统（Design System）

> Version: v1.14 (2026-12-31)
> Scope: Infinity Deck Android 与 macOS 原生客户端（共享 Compose）与品牌官网（Astro / Web）
> Authority: 本目录是 Infinity Deck 视觉人格、交互契约、设计令牌、可视化 VI 大卡与特殊渲染效果参考实现的单一权威归档根。

---

先读 [视觉与交互宪法](DESIGN_SYSTEM.md) §1.6 的场景与组件索引，再查看对应正式实现。通用操作遵循 §6.2。原型候选独立存放，产品基线由本目录维护。

## 1. 归档目录结构

| 路径 | 职责 | 消费方 |
| :--- | :--- | :--- |
| [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) | **视觉与交互宪法**：色彩、表面阶梯、字体排版、间距密度、组件选用矩阵、动效触感、多屏适配与微文案铁律 | 开发者、设计师、所有前端与审阅 Agent |
| [tokens.json](tokens.json) | **三层设计令牌清单**：Primitive → Semantic → Component 机器可读映射（同步覆盖 Android Compose 与 Web CSS） | 代码实现、跨端同步、自动化校验 |
| [vi-board.html](vi-board.html) | **交互式可视化 VI 系统大卡**：零依赖单页 HTML，支持 5 态主题切换、实时毛玻璃折射调参、一键复制色值与 Token（页面骨架仅作视觉语言示意） | 快速评审、跨会话视觉定调、品牌传播 |
| [recipes/README.md](recipes/README.md) | **特殊视觉效果参考实现库**：高斯模糊毛玻璃、厚玻璃环境光浸润、AGSL 极光光晕、零模糊光轨按钮、纯整数 StackBlur、CJK 排版与动效 | Android Compose / AGSL / Web CSS 工程落地 |
| `native-ui/app/src/debug/java/com/promenar/infinity/ui/preview/DesignSystemCatalogPrototype.kt` | **Android Compose 活体组件与页面原型陈列馆**：直接调用生产组件（含真实 `ChatInputBar` + `RunDockRow`）与 `InfinityTheme` 渲染全量原语与页面拼板 | Android Compose Preview Sidecar 实时像素核验 |

---

## 2. 载体形式评估与取舍

设计系统载体采用 **「双载体互补 + 机器令牌」** 架构，而非单一静态海报或单一工具链依赖：

1. **为什么 VI 系统大卡选用零依赖单页 HTML（`vi-board.html`）？**
   - **开箱即用**：无需启动 Gradle 或 Node 服务，双击或任意浏览器秒开；不依赖外部 CDN 与远程字体，仓库离线可永久复现。
   - **可交互验证材质**：支持切换黑曜石暗夜（冰蓝默认）、云白浅色、明亮翡翠、炽焰绯红与极夜壁纸透膜 5 套现场主题，可拖动滑块实测 `backdrop-filter` 模糊半径与遮罩透度，并支持点击任意色卡直接复制 Hex / Kotlin Token / CSS 变量。
   - **跨端桥接**：同一视角统一展示 Android 原生客户端与 `website/` 官网共享的品牌语言。
2. **为什么组件与页面原型坚持保留 Jetpack Compose Preview（`DesignSystemCatalogPrototype.kt`）？**
   - **像素级真实性**：Android 的字体渲染（系统 Sans + 打包 `JetBrains Mono NL`）、CJK 严格避头尾换行、`FontScale 1.3×` 窄屏挤压、以及生产级 `InfinityButton` / `InfinitySettingsSection` / `InfinityConfirmDialog` / `InfinityNoticeHost` 只有通过真实 Layoutlib 渲染才能保证所见即所得。
   - **构建隔离**：原型文件严格位于 `src/debug/`，与 `src/testSupport/` 和 `release` 构建完全隔离，零运行时体积开销、不拖慢 CI `deviceTest` 编译。
3. **为什么特殊视觉效果单独沉淀为 `recipes/` 代码手册？**
   - 高斯模糊毛玻璃、235dp 厚玻璃环境光浸润、AGSL 极光光晕、隐锋与微棱按钮等核心视觉资产均带有严格的性能预算与平台边界（如避免模糊嵌套、minSdk 31 `RenderEffect` 与 Android 13 `RuntimeShader` 分层降级、`Snapshot.withoutReadObservation` 防重绘环路）。将可直接参考的 Android Compose / AGSL / Web CSS 代码片段与防坑清单就地归档，避免跨会话或跨栈复刻时重新踩坑。

---

## 3. 单一事实源与演进纪律

- **数值单一事实源**：Android 侧具体色值、字号、圆角、间距与动效参数以 `native-ui/app/src/main/java/com/promenar/infinity/ui/theme/` 源码为最终代码真相源；Web 侧以 `website/src/styles/global.css` 为样式真相源。修改任何核心令牌时，同步更新 `tokens.json`、`DESIGN_SYSTEM.md` 与 `vi-board.html`。
- **视觉示意与源码边界**：`vi-board.html` 中的页面骨架与光学实验室仅用于跨端展示视觉语言、色彩材质与版式比例，不承诺 1:1 复刻线上全部业务功能或动态交互细节；组件行为与像素级实现以 Android 生产源码及 `DesignSystemCatalogPrototype.kt` 活体 Compose Preview 为唯一事实源。
- **原型先行门禁**：新增或重构全站共享组件、变更核心视觉语言前，先在 Compose Preview 原型中以深/浅/窄屏/大字号多态呈现并取得确认，再合入 `src/main` 并刷新截图基线。
- **版本与治理**：本目录纳入项目 DIA（文档影响评估）核心范围，任何设计令牌、视觉规则或核心原语的实质变更须同步维护本目录并在 `.agent/registry.md` 保持索引准确。
