# :core-design

遵循 `DESIGN_SYSTEM.md` v1.7 的跨端 Compose Multiplatform 设计系统模块，供 Infinity Deck（`:shared`）与独立录音应用 Infinity Voice（`:voice-shared` / `:feature-recording-ui`）共享。全部迁移类型保持原有包名与公开签名，`:shared`、录音 UI 与 P0/P1 原型既有 `import` 零改动。

- 插件：`kotlin.multiplatform` + `android.kmp.library` + `compose.multiplatform` + `kotlin.compose`；`languageVersion = KotlinVersion.KOTLIN_2_2`，`compileSdk = 36`，`minSdk = 31`，`namespace = "com.promenar.infinity.core.design"`，`androidResources.enable = true`，`withHostTest { isIncludeAndroidResources = true }`，`jvm("desktop")`，`jvmShared` 层级模板。
- Compose 资源：`packageOfResClass = "com.promenar.infinity.design.resources"`，`publicResClass = true`，`generateResClass = always`。
- 依赖边界：仅依赖 `api(project(":core-platform"))`、Compose Runtime / Foundation / Material3 / Components Resources、`material-kolor` 与 `multiplatform-markdown-renderer-m3` / `markdown-parser`；零 Room、零 Coil、零 Ktor/OkHttp、零 `:shared` 反向引用。
- 构建脚本：不捕获 `project` / `gradle` 顶层对象，无非安全自定义任务，完整兼容 Configuration Cache。

---

## 模块内容概览

| 源集 | 包 / 目录 | 说明 |
| --- | --- | --- |
| `jvmSharedMain` | `com.promenar.infinity.platform` | `PlatformCompositionLocals.kt`（含 `LocalPlatformCapabilities`）、`PlatformUiEffects.kt`、`PlatformFormattersCompose.kt`（零 `ui.settings` 耦合）、`PlatformUiActions.kt` |
| `jvmSharedMain` | `com.promenar.infinity.ui.theme` | 全套配色、排版、字距、圆角、海拔、动效令牌、`InfinityTheme`、`InfinityIndication`、`ThemePreferenceStore` 及可插拔壁纸契约 `ThemeWallpaperContract.kt`（`TerminalPaletteDesktop.kt` 留在 `:shared`） |
| `jvmSharedMain` | `com.promenar.infinity.navigation` | `PageStack.kt`、`PageTransition.kt`、`PageNavigationContainer.kt`（及 `InfinityPageStack` 类型别名） |
| `jvmSharedMain` | `com.promenar.infinity.ui.common` | 零 Deck 业务耦合的全部 `Infinity*` 原子组件与交互原语（按钮、卡片、设置行/组/开关、对话框、底部面板、紧贴下拉菜单、分段控件、就地搜索顶栏、徽章/状态胶囊、进度、空态、`SecretField`、`InfinityHaptics`、`DesktopDropSupport`、零 Coil 的 `ModelBrand`、轻量 GFM + 时间码渲染器 `MarkdownCore` 等） |
| `jvmSharedMain` | `com.promenar.infinity.ui.common.motion` | `PlatformRuntimeShader.kt`、`AmbientLightField.kt`、`ComposerGlowStyles.kt`、`GenerationIndicatorStyles.kt`、`EmptyChatVisuals.kt`、`LedMotionMath.kt`、`LedPainter.kt`、`LosslessGlowSprites.kt`、`MotionPalette.kt`、`GenerationMotionMath.kt`（`GenerationMotion.kt` 与 `TokenRateEstimator.kt` 留在 `:shared`） |
| `jvmSharedMain` | `com.promenar.infinity.ui.common.network` | `AnimationSettingsBridge.kt`（仅系统动画缩放检测 `rememberAnimationsEnabled`，零 Tailnet 依赖；`NetworkLights*.kt` 留在 `:shared`） |
| `androidMain` | `platform` / `ui.theme` / `ui.common` / `navigation` | 31 组 `expect` 对应的 Android `actual` 实现、`ThemePreferenceStoreAndroid.kt`、`ModelBrandAndroid.kt`、`SecretKeyboard.kt` |
| `desktopMain` | `platform` / `ui.theme` / `ui.common` / `navigation` | 31 组 `expect` 对应的 Desktop `actual` 实现 |
| `commonMain/composeResources` | `values*` / `drawable` / `font` | 中英双语极简原子组件文案（33 键，零 Deck 品牌词，`values`、`values-en`、`values-zh-rCN`、`values-zh` 四目录键集合严格一致）、全部 27 个 `ic_provider_*.xml` 矢量图标、`JetBrains Mono NL`（Regular/Bold，`tnum`）与 `infinity_avatar_symbols` 字体 |
| `androidMain/res` & `desktopMain/resources` | `drawable` / `font` / `fonts` | Android R 资源与 Desktop 类路径字体镜像，保持 `TypePlatformAndroid` / `TypePlatformDesktop` 零退化 |

### 新增的 5 个解耦契约与纯函数文件（`:shared` 无同名旧文件）

- `src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/ColorMath.kt`
- `src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/DesignSystemCatalogAliases.kt`
- `src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/MarkdownCore.kt`
- `src/jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/GenerationMotionMath.kt`
- `src/jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/ThemeWallpaperContract.kt`

---

## 核心解耦设计说明

1. **`PlatformFormattersComposeDesktop` 解耦 `ui.settings`**：
   - 原实现调用 `com.promenar.infinity.ui.settings.rememberAppDisplayLocale()`；现改为 `:core-design` 内部纯组合函数 `rememberPlatformDisplayLocale()`，直接读取 `LocalAppLocale.current` 与 `Locale.getDefault()`，零 `ui.settings` 依赖。
2. **`LocalPlatformCapabilities` 上浮至 `PlatformCompositionLocals.kt`**：
   - 默认值读取 `:core-platform` 的 `PlatformCapabilitiesRegistry.current()`（Deck 启动时由 `installDeckPlatformCapabilities()` 注册完整能力，Voice 未注册时自动走无品牌系统基线 `PlatformCapabilitiesBaseline`）。`:shared` 的 `PlatformCapabilities.kt` 保留 `defaultPlatformCapabilities()` 与 `installDeckPlatformCapabilities()`。
3. **`ThemePreferenceStore` 与 `ChatWallpaperConfig` 可插拔解耦**：
   - 新增轻量接口 `ThemeWallpaperSpec`（默认空实现 `NoThemeWallpaper`）、`ThemeWallpaperAdapter` 与全局注册表 `ThemeWallpaperRegistry`。
   - `InfinityThemePreferences.wallpaper` 类型升级为 `ThemeWallpaperSpec`（默认 `ThemeWallpaperRegistry.current().default`），`ThemePreferenceStore.setWallpaper(spec: ThemeWallpaperSpec)` 通过适配器读写。
   - `:shared` 侧 `ChatWallpaperConfig` 实现 `ThemeWallpaperSpec`，并在 `ChatWallpaperConfig.Companion.init` 中自动注册 `ChatWallpaperThemeAdapter`（同时提供显式 `installChatWallpaperThemeAdapter()` 供启动早期调用）及 `InfinityThemePreferences.chatWallpaper: ChatWallpaperConfig` 扩展属性。`:app` 的 `WallpaperFormalPreview.kt` 与 `:shared` 的 `ImageLightbox*.kt` 无需修改任何一行。
4. **`ModelBrand` 彻底去除 Coil 与外部 SVG 文件依赖**：
   - 将原先仅提供 SVG 的 3 个品牌（`ai21`、`perplexity`、`sensenova`）转换为原生 Compose/Android Vector Drawable（`ic_provider_ai21.xml`、`ic_provider_perplexity.xml`、`ic_provider_sensenova.xml`），连同原有 24 个矢量图标共 27 个 `ic_provider_*.xml` 全部内置于 `:core-design`，双端同步渲染，零异步图片加载器依赖。
5. **`MarkdownCore` 轻量跨端渲染与 `richBlockRenderer` 插槽**：
   - `com.promenar.infinity.ui.common.MarkdownCore` 基于 `multiplatform-markdown-renderer-m3` 与 `markdown-parser` 原生支持标准 GFM（标题、粗斜体、有序/无序/任务列表、代码块与等宽横向安全视口、表格、引用与 GFM `[!NOTE]`/`[!TIP]`/`[!IMPORTANT]`/`[!WARNING]`/`[!CAUTION]` 提示块）。
   - 内置 `parseRecordingSeekMillis` 与安全链接拦截器：点击 `recording://seek/<ms>`（兼容 `#t=01:23` 锚点）直接回调 `onRecordingSeekMillis: ((Long) -> Unit)?`，并阻断 `javascript:` / `vbscript:` / `data:` / `file:` 危险协议。
   - 预留 `richBlockRenderer: MarkdownCoreRichBlockSlot?` 参数与 `LocalMarkdownCoreRichBlockSlot`，`:shared` 通过 `DeckMarkdownCoreBridge.kt` 将其 32 个 `ui/renderer/**` 富媒体块无缝挂载到插槽；`:voice-shared` 与 `:feature-recording-ui` 直接使用 `MarkdownCore` 即可零负担渲染 AI 摘要与整理稿。
   - 公共 Markdown 文本预处理函数（`ContentSegment`、`splitRichSegments`、`prepareMarkdownForRendering`、`sanitizeStreamingMarkdown`、`repairCompressedMarkdownBoundaries`、`normalizeLatexDelimiters`、`stripBlockQuoteMarkers`、`slugify`）统一收敛在 `MarkdownCore.kt` 并保持原包名，`MarkdownTextTest` 全量兼容。

---

## 单元测试覆盖

- `src/desktopTest`（JUnit 5）：
  - `DesignThemeTokensAndContrastTest`：深浅色 HCT 种子色相偏移、WCAG 对比度、纯黑表面、圆角/间距单调性。
  - `ThemePreferenceStoreDesktopTest`：缺省冰蓝/纯黑、`BUILT_IN_PRIMARY_COLOR` 显式零值标记、字号缩放钳制、最近自定义色去重上限、可插拔 `ThemeWallpaperAdapter` 读写与热更新。
  - `MarkdownCoreSecurityAndParsingTest`：`recording://seek/<ms>` 与 `#t=` 时间码解析、危险 URI 协议拦截、流式未闭合代码块补全、GFM 提示块解析、富块分割。
  - `MonospaceFontAndPrimitivesDesktopTest`：打包等宽与符号字体加载及 ASCII/制表符列宽一致性、禁止绕过主题直接使用系统 `Monospace`、`infinityMenuPlacement` 零脱节贴边与底部自动上翻、`ModelBrandResolver` 25 品牌映射、`indicationCornerRadius` 与 SDF 发光数学不变量。
- `src/androidHostTest`（Robolectric，`sdk=34`）：
  - `ThemePreferenceStoreAndroidTest`：`ThemePreferenceStore(Context)` 的 `SharedPreferences` 读写与外部变更监听同步。
  - `ModelBrandAndroidDrawableTest`：Android `@DrawableRes` 品牌图标映射、Google/Gemini 区分及 `ic_provider_gemini.xml` 多色渐变矢量校验。
- 运行入口：`:core-design:desktopTest`、`:core-design:testAndroidHostTest`。

---

## 集成清单（主控执行）

### 1. Gradle 挂载

1. `native-ui/settings.gradle.kts`：
   在 `include(":core-platform")` 之后新增：
   ```kotlin
   include(":core-design")
   ```
2. `native-ui/shared/build.gradle.kts`：
   在 `jvmSharedMain.dependencies` 的 `api(project(":core-platform"))` 之后新增：
   ```kotlin
   api(project(":core-design"))
   ```
   必须使用 `api`，使 `:app` 与 `:desktopApp` 通过 `:shared` 传递可见 `com.promenar.infinity.ui.theme.*`、`com.promenar.infinity.ui.common.*`、`com.promenar.infinity.navigation.*` 与 `com.promenar.infinity.platform.*`。

### 2. 应用 `:shared` 桥接与瘦身模板（共 15 个文件）

将 `native-ui/core-design/integration/shared/src/**` 下的全部 `*.kt.txt` 复制到 `native-ui/shared/src/` 对应路径并去掉 `.txt` 后缀：

```python
from pathlib import Path
import shutil

integ = Path("native-ui/core-design/integration/shared/src")
target_root = Path("native-ui/shared/src")
for src in sorted(integ.rglob("*.kt.txt")):
    rel = src.relative_to(integ).as_posix()[:-4]
    dst = target_root / rel
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)
```

| `:shared` 目标路径（`native-ui/shared/src/` 下） | 动作 | 作用 |
| --- | --- | --- |
| `jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformCapabilities.kt` | 替换 | 移除已上浮至 `:core-design` `PlatformCompositionLocals.kt` 的 `LocalPlatformCapabilities`，保留 `defaultPlatformCapabilities()` 与 `installDeckPlatformCapabilities()` |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/wallpaper/ChatWallpaperModels.kt` | 替换 | `ChatWallpaperConfig` 实现 `ThemeWallpaperSpec`，新增 `ChatWallpaperThemeAdapter`、`installChatWallpaperThemeAdapter()`（并在 `Companion.init` 自动注册）及 `InfinityThemePreferences.chatWallpaper` 扩展属性 |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/WallpaperSettingsScreen.kt` | 替换 | `themePreferences.wallpaper` 切换为 `themePreferences.chatWallpaper`（2 处读取） |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ThemeScreen.kt` | 替换 | `preferences.wallpaper` 切换为 `preferences.chatWallpaper`（1 处读取） |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ProvidersModelsLabels.kt` | 替换 | 补充 `com.promenar.infinity.design.resources.*` 中迁入设计系统的 3 个通用状态词 import |
| `jvmSharedMain/kotlin/com/promenar/infinity/data/remote/protocol/ProtocolTypeResources.kt` | 替换 | `ic_provider_*` 切换为 `com.promenar.infinity.design.resources.Res`（`DesignRes`），协议名称字符串仍读 `:shared` `Res.string.*` |
| `androidMain/kotlin/com/promenar/infinity/data/remote/protocol/ProtocolTypeResourcesAndroid.kt` | 替换 | `ic_provider_*` 切换为 `com.promenar.infinity.core.design.R`（`DesignR`） |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/settings/ProviderFormScreen.kt` | 替换 | 预设提供商图标切换为 `DesignRes.drawable.ic_provider_*` |
| `androidMain/kotlin/com/promenar/infinity/ui/settings/ProviderFormScreenAndroid.kt` | 替换 | Android 兼容预设图标映射切换为 `DesignR.drawable.ic_provider_*` -> `DesignRes.drawable.ic_provider_*` |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/common/MarkdownText.kt` | 替换 | 删除已上浮至 `:core-design` `MarkdownCore.kt` 的重复顶层函数/密封类（保留全部聊天富块、宽表格宿主与流式逐字揭示逻辑，`MarkdownTextTest` 与 `MarkdownWideContentContractTest` 零改动通过） |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/common/DeckMarkdownCoreBridge.kt` | 新增 | 提供 `DeckMarkdownCoreRichBlockSlot` 与 `ProvideDeckMarkdownCoreRichBlocks`，将 Deck 既有 32 个 `ui/renderer/**` 挂载到 `MarkdownCore` |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/common/GenerationDots.kt` | 替换 | 删除已上浮至 `GenerationMotionMath.kt` 的 `generationDotBounce` 重复定义 |
| `jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/GenerationMotion.kt` | 替换 | 删除已上浮至 `GenerationMotionMath.kt` / `ColorMath.kt` 的 `GenerationMotionPhase`、发光强度纯函数与 `hueMidpoint` 重复定义 |
| `androidHostTest/kotlin/com/promenar/infinity/util/SharedSourceTrees.kt` | 替换 | `sharedKotlinRoots` 与 `sharedKotlinPrefix` 纳入 `"core-design"`，使 30+ 个 `:shared` UI 源码契约测试自动定位迁出文件 |
| `androidHostTest/kotlin/com/promenar/infinity/ui/theme/MonospaceFontContractTest.kt` | 替换 | 字体校验目录指向 `core-design/src/androidMain/res/font` |

可选启动早期显式注册（`ChatWallpaperConfig.Companion.init` 已惰性兜底；若主控希望在读取首帧 `ThemePreferenceStore` 前确保壁纸适配器就绪，可在 `InfinityApplication.onCreate()` 与 `DesktopAppGraph` 创建 `ThemePreferenceStore` 前加一行 `com.promenar.infinity.ui.wallpaper.installChatWallpaperThemeAdapter()`）。

### 3. `:app` Debug 原型 `R.drawable.ic_provider_*` 适配（仅 2 个 debug 文件）

由于 AGP 非传递 R 类机制，从 `:shared` 删除 `ic_provider_*.xml` 后，`native-ui/app/src/debug/` 下有 2 个历史原型文件直接引用了 `com.promenar.infinity.R.drawable.ic_provider_*`：
- `native-ui/app/src/debug/java/com/promenar/infinity/ui/settings/ProviderModelManagementRedesignPrototype.kt`
- `native-ui/app/src/debug/java/com/promenar/infinity/ui/welcome/OnboardingOAuthRedesignPrototype.kt`

主控在集成时可将这两处 `R.drawable.ic_provider_` 替换为 `com.promenar.infinity.core.design.R.drawable.ic_provider_`（因 `:shared` 使用 `api(project(":core-design"))`，`com.promenar.infinity.core.design.R` 已在 `:app` 编译类路径上）。

### 4. 从 `:shared` 删除的重复生产 Kotlin 文件（共 149 个，均位于 `native-ui/shared/src/` 下）

```text
androidMain/kotlin/com/promenar/infinity/platform/AndroidPlatformUiActions.kt
androidMain/kotlin/com/promenar/infinity/platform/PlatformFormattersComposeAndroid.kt
androidMain/kotlin/com/promenar/infinity/platform/PlatformUiEffectsAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/FocusDismissPlatformAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/ImmersiveSystemBarsAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/InfinityDesktopScrollbarAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/InfinityHapticsAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/InfinityOptionSheetAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/InfinityPointerInputAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/ModelBrandAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/PlatformAdaptiveBackHostAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/RichTapHeHaptics.kt
androidMain/kotlin/com/promenar/infinity/ui/common/SecretTextInputAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/motion/MotionCompatAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/motion/PlatformCanvasEffectsAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/motion/PlatformRuntimeShaderAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/common/network/AnimationSettingsBridgeAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/theme/ThemePlatformAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/theme/ThemePreferenceStoreAndroid.kt
androidMain/kotlin/com/promenar/infinity/ui/theme/TypePlatformAndroid.kt
desktopMain/kotlin/com/promenar/infinity/platform/DesktopPlatformUiActions.kt
desktopMain/kotlin/com/promenar/infinity/platform/PlatformFormattersComposeDesktop.kt
desktopMain/kotlin/com/promenar/infinity/platform/PlatformUiEffectsDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/FocusDismissPlatformDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/ImmersiveSystemBarsDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/InfinityDesktopScrollbarDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/InfinityHapticsDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/InfinityPointerInputDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/PlatformAdaptiveBackHostDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/SecretTextInputDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/motion/PlatformCanvasEffectsDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/motion/PlatformRuntimeShaderDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/common/network/AnimationSettingsBridgeDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/theme/ThemePlatformDesktop.kt
desktopMain/kotlin/com/promenar/infinity/ui/theme/TypePlatformDesktop.kt
jvmSharedMain/kotlin/com/promenar/infinity/navigation/PageLayer.kt
jvmSharedMain/kotlin/com/promenar/infinity/navigation/PageTransitions.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformCompositionLocals.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformFormattersCompose.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformUiActions.kt
jvmSharedMain/kotlin/com/promenar/infinity/platform/PlatformUiEffects.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/AmbientLightField.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/BettboxListGroup.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/ColorPickerPanel.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/CommandSearch.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/CompactOutlinedTextField.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/DesktopDropSupport.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FilePathRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FocusDismiss.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FocusDismissPlatform.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FolderBreadcrumbs.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FrostedBackdrop.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/FullscreenHeader.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/ImmersiveSystemBars.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityAdaptivePane.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityBackButton.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityBottomSheet.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityButtonGroup.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityButtons.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityChip.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityChoiceOptionCard.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityChoiceSheet.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityCollapsibleSection.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityCommandBlock.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityConfirmDialog.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityDesktopScrollbar.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityDisclosureRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityDropdownMenu.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityFadingEdge.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityFieldRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityFullscreenDialog.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityHaptics.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityHelperContainer.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityIdentifierText.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityInlineStepper.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityKeyboard.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityLoadingIndicator.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityMenuTouch.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityMetaLine.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityNoticeHost.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityOptionSheet.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPageLayout.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPaneHeader.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPanelTabs.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPillButton.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPointerInput.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPopover.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPopupShadow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPress.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityProgressIndicator.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPropertyLayout.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityPropertyRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySearchBar.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySearchTopBar.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySegmented.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySettingsExpandableRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySettingsItem.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySettingsPageLayout.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySettingsSection.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySingleLine.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySlider.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySnackbar.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityStatusStrip.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityStepperSetting.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinitySurfaceMood.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityTabHeader.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityTagScrollRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityTextField.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityValuePickerSheet.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InfinityValueRow.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/InlineCodeSpanPainter.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/MarkdownBlankLines.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/MarkdownCjkEmphasis.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/MarkdownMathLiterals.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/ModelBrand.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/MonospaceTextDialog.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/NumericSettingSpec.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/PlatformAdaptiveBackHost.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/SecretField.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/SettingsInput.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/SettingsSectionHeader.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/SettingsToggle.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/SwipeableItem.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/TouchQuickFind.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/UniformRowHeight.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/GenerationIndicatorStyles.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/HaloShaders.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/LedMotionMath.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/LedPainter.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/LosslessGlowSprites.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/MotionPalette.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/PlatformCanvasEffects.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/motion/PlatformRuntimeShader.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/network/AnimationSettingsBridge.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/common/status/UiStatusNotice.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Color.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Elevation.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/InfinityContentIndication.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/InfinityIndication.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/InfinityMotionStyles.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/InfinityThemePreferences.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Motion.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/SeededColorScheme.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/SelectionColors.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Shape.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Spacing.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Theme.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/ThemePreferenceStore.kt
jvmSharedMain/kotlin/com/promenar/infinity/ui/theme/Type.kt
```

### 5. 从 `:shared` 删除的重复资源与重复测试文件（均位于 `native-ui/shared/src/` 下）

1. **字体资源（共 9 个）**：
   ```text
   androidMain/res/font/infinity_avatar_symbols.ttf
   androidMain/res/font/jetbrains_mono_nl_bold.ttf
   androidMain/res/font/jetbrains_mono_nl_regular.ttf
   commonMain/composeResources/font/infinity_avatar_symbols.ttf
   commonMain/composeResources/font/jetbrains_mono_nl_bold.ttf
   commonMain/composeResources/font/jetbrains_mono_nl_regular.ttf
   desktopMain/resources/fonts/infinity_avatar_symbols.ttf
   desktopMain/resources/fonts/jetbrains_mono_nl_bold.ttf
   desktopMain/resources/fonts/jetbrains_mono_nl_regular.ttf
   ```
2. **品牌矢量图标与 Compose SVG 副本（共 70 个）**：
   - `commonMain/composeResources/drawable/ic_provider_*.xml`（24 个）
   - `androidMain/res/drawable/ic_provider_*.xml`（24 个）
   - `commonMain/composeResources/files/model_brands/*.svg`（22 个）
   - 注意：**保留** `native-ui/shared/src/androidMain/assets/model_brands/*.svg`（`:core-platform` / `:shared` 的 `DesktopPlatformAssetsTest` 以该资产目录作为跨端资产读取基准夹具）。
3. **重复单元测试（1 个）**：
   - `androidHostTest/kotlin/com/promenar/infinity/ui/common/ModelBrandResolverTest.kt`（已迁入并升级为 `:core-design` 的 `ModelBrandAndroidDrawableTest.kt` 与 `MonospaceFontAndPrimitivesDesktopTest.kt`）。
4. **关于字符串 XML 的说明**：
   - `:core-design` 拥有独立命名空间 `com.promenar.infinity.design.resources.Res`，不会与 `:shared` 的 `com.promenar.infinity.resources.Res` 冲突；`:shared` 既有 `strings.xml` 中的 `common_cancel`、`common_clear`、`secret_field_*` 等键仍被 `:shared` 留存业务页面使用，**无需从 `:shared` 字符串 XML 中删除**。

### 6. 静态检查与截图基线注意点

- `scripts/ci/check-design-system.py` 与 `scripts/ci/check-text-wrapping.py` 已默认扫描 `native-ui/core-*/src`，本模块已全量通过两项静态门禁。
- `InfinityBottomSheet.kt`、`InfinityConfirmDialog.kt`、`InfinityFullscreenDialog.kt` 迁入 `:core-design` 后，因其相对路径前缀由 `native-ui/shared/...` 变为 `native-ui/core-design/...`，已在各自底层 `Dialog(` 调用行标注 `// design-system-check: allow 统一弹层原语底座`；主控删除 `:shared` 旧副本后无需修改 `check-design-system.py` 即可零告警通过。
- 所有视觉令牌、字体（含 `tnum` 等宽数字特性）、圆角、间距、海拔及品牌矢量路径与 `:shared` 原实现完全一致，不影响现有 Layoutlib 截图测试基线。
