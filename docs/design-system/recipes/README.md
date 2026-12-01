# Infinity Deck 特殊视觉效果参考实现库（Recipes）

> 本目录归档 Infinity Deck 标志性视觉与交互效果的**跨技术栈标准参考实现**（Kotlin / Jetpack Compose、AGSL RuntimeShader、Web CSS）。每份配方均提炼自当前已真机验证的生产源码，包含核心参数、可直接参考的代码骨架、平台降级边界与性能红线。

## 配方索引

| 配方 | 适用场景 | 涉及技术栈 | 生产源码锚点 |
| :--- | :--- | :--- | :--- |
| [01 · 实时高斯模糊毛玻璃](frosted-glass.md) | 顶栏、悬浮检视器、输入浮岛、侧边抽屉、顶部悬浮胶囊 | Android 12+ Compose (`GraphicsLayer` + `RenderEffect`) · Web CSS (`backdrop-filter`) | `ui/common/FrostedBackdrop.kt` · `website/src/styles/global.css` |
| [02 · 窗口级厚玻璃环境光浸润](ambient-light-infiltration.md) | 生成态主光源对 235dp 内相邻毛玻璃切面的物理受光漫射与切面高光 | Android Compose (`drawWithCache` + Native `Canvas` / `ComposeShader`) | `ui/common/AmbientLightField.kt` |
| [03 · 浮岛极光环行光晕](aurora-halo-agsl.md) | 生成态输入浮岛外圈 FBM 噪声弧段光晕与错误红晕 | Android 13+ AGSL (`RuntimeShader`) · Android 12 `SweepGradient` 降级 · Web CSS | `ui/chat/ComposerIsland.kt` |
| [04 · 方案 C 零实时模糊光轨胶囊与顶缘高光](obsidian-rail-buttons.md) | 全站按钮、审批胶囊、弹窗/Popover 顶缘镜面高光与通知径向微光 | Android Compose (`drawWithCache` + `graphicsLayer`) · Web CSS | `ui/common/InfinityButtons.kt` · `ui/common/InfinityNoticeHost.kt` |
| [05 · 离线预烘焙纯整数 StackBlur 壁纸管线](wallpaper-stackblur.md) | 聊天自定义图片壁纸后台模糊缓存与内外屏零黑边构图 | Android Kotlin 后台整数运算 + Compose `BiasAlignment` | `data/wallpaper/WallpaperImageProcessing.kt` · `ui/wallpaper/ChatWallpaperCanvas.kt` |
| [06 · CJK 避头尾排版与物理感转场动效](cjk-typography-motion.md) | 中文严谨断行、防孤字、标识符断行、视差推入与共享轴切换 | Android Compose (`LineBreak` / `NavHost` / `AnimatedContent`) · Web CSS | `ui/theme/Type.kt` · `ui/theme/Motion.kt` |

## 通用性能与安全红线

1. **禁止模糊套模糊**：实时 `RenderEffect` 模糊仅存在于窗口级外框层，内部控件严格使用零模糊透膜（读取 `LocalFrostedChromeMaterial`）与静态渐变描边。
2. **禁止绘制期订阅导致死循环**：背景内容写入 `BackdropSource.version` 必须包裹 `Snapshot.withoutReadObservation`，防止“背景绘制 → 触发毛玻璃重绘 → 反推背景重组”的循环。
3. **禁止渲染期分配重对象**：所有 `Paint`、`Brush`、`Matrix`、`Path`、`RenderEffect` 与 `RuntimeShader` 必须在 `remember` 或 `drawWithCache` 阶段缓存，严禁在 `onDrawBehind` / `onDrawWithContent` 逐帧 `new`。
4. **尊重系统省电与减少动效**：环境光省电档（`ComposerSurfaceStyle.AMBIENT`）与系统关闭动画（`rememberAnimationsEnabled() == false`）下必须跳过实时模糊与逐帧光场采样，切回熏黑/云白零模糊实底。
