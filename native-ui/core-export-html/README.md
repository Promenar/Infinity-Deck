# `:core-export-html` 离线富文本导出引擎

零 Compose、零 Room、零 `Res` 字符串资源、零 `:shared` / `:core-platform` 依赖的 KMP 模块（`android` + `jvm("desktop")`，共享层为 `jvmShared`），负责：

- 离线 HTML 底座：页面骨架、CSP、安全 Markdown（GFM 表格、代码着色、KaTeX、Mermaid、ECharts、录音时间码）与打印分页样式；
- 纯文档渲染：`StandaloneHtmlExportRenderer`（通用文档）与 `RecordingHtmlDocumentBuilder`（录音转写文档）；
- 双端对称输出：`PlatformHtmlDocumentSnapshotRenderer` 把离线 HTML 写成 HTML / PDF / PNG（Android 离屏 `WebView`，macOS 离屏 `WKWebView` + `WkBridge.m`）；
- 离线 KaTeX / Mermaid / ECharts 资产的单一真源与读取工具 `ExportOfflineAssets`；
- macOS `libwkbridge.dylib` 原生桥（JNI 符号前缀 `Java_com_promenar_infinity_desktop_nativebridge_WkBridgeNative_` 保持不变）及自带加载器。

依赖仅有 `kotlinx-coroutines-core`（Android 另加 `-android`）、`kotlinx-serialization-json`（只用 JSON 元素 API，不需要序列化插件）与 `org.jetbrains:markdown`。

## 公开 API 与文件

包名与 `:shared` 原位置完全一致，迁移后调用点无需改 import。原 `internal` 的工具全部提升为 `public`，以便 `:shared` 跨模块调用。

| 源集 | 文件 | 内容 |
| --- | --- | --- |
| `jvmSharedMain` | `domain/export/SessionExportContract.kt` | `SessionExportFormat`、`SessionExportOptions`、`SessionExportEstimate`、`SessionExportFile`、`SessionExportResult`、`SessionExporter`（原样迁移） |
| `jvmSharedMain` | `data/export/ExportLayout.kt` | `ExportSlice`、`splitExportHeight`、`exportImageNames`、`safeExportEntryNames`、`splitExportPdfHeight` |
| `jvmSharedMain` | `data/export/ExportPagination.kt` | `splitUnboundedExportPdfHeight` |
| `jvmSharedMain` | `data/export/ExportTextUtils.kt` | `escapeExportHtml`、`dataUriMime`、`isExportImageDataUri`、`exportTimestamp`、`exportBaseName`、`exportUtf8Prefix`（自 `:shared` 的 `ExportDocument.kt` 提取） |
| `jvmSharedMain` | `data/export/PngStreamEncoder.kt` | 流式 RGBA PNG 编码器 |
| `jvmSharedMain` | `data/export/ExportBitmapBand.kt` | `expect class LegacyExportBitmap`、`expect fun readLegacyExportBand`（Android 为 `Bitmap` 别名，桌面包装 `BufferedImage`） |
| `jvmSharedMain` | `data/export/ExportSnapshotRenderer.kt` | `fun interface ExportSnapshotRenderer` |
| `jvmSharedMain` | `data/export/ExportAssets.kt` | `ExportAssets`（自 `ExportHtmlRenderer.kt` 提取，KaTeX 字体全部内联为 woff2 data URI） |
| `jvmSharedMain` | `data/export/ExportOfflineAssets.kt` | 离线资产路径常量、渲染库白名单、路径规范化与穿越拒绝 |
| `jvmSharedMain` | `data/export/ExportHtmlFoundation.kt` | `renderPage`、`markdownHtml`、`highlightCode`、`documentCss`、`recordingCss`、`renderScript` |
| `jvmSharedMain` | `data/export/StandaloneHtmlExportRenderer.kt` | `StandaloneHtmlDocument`、`StandaloneHtmlSection`、`TranscriptGroup`、`HtmlExportLayout`、`StandaloneHtmlExportRenderer` |
| `jvmSharedMain` | `data/export/RecordingHtmlDocumentBuilder.kt` | `RecordingHtmlDocument`、`RecordingHtmlSegment`、`RecordingHtmlLabels`、`formatRecordingTimecode`、`RecordingHtmlDocumentBuilder` |
| `jvmSharedMain` | `data/export/HtmlDocumentSnapshotRenderer.kt` | 双端对称接口 `HtmlDocumentSnapshotRenderer`、`writeHtmlExportFile` |
| `androidMain` | `data/export/ExportWebViewRenderer.kt` | 原样迁移，类可见性由 `internal` 改为 `public` |
| `androidMain` | `data/export/ExportBitmapBandAndroid.kt` | `LegacyExportBitmap` / `readLegacyExportBand` 的 Android 实现 |
| `androidMain` | `data/export/ExportOfflineAssetsAndroid.kt` | `ExportOfflineAssets.forContext(context)`、`ExportOfflineAssets.openAndroid(context, path)` |
| `androidMain` | `data/export/PlatformHtmlDocumentSnapshotRenderer.kt` | `PlatformHtmlDocumentSnapshotRenderer(context)` |
| `androidMain` | `assets/{katex,mermaid,echarts}` | 离线资产唯一物理副本 |
| `desktopMain` | `data/export/DesktopExportSnapshotRenderer.kt` | 原 `render` 行为不变，新增 `renderUnbounded`；兼容入口 `desktopExportSnapshotRenderer(context: Any? = null)` |
| `desktopMain` | `data/export/ExportBitmapBandDesktop.kt` | `LegacyExportBitmap` / `readLegacyExportBand` 的桌面实现 |
| `desktopMain` | `data/export/DesktopExportOfflineAssets.kt` | `DesktopExportOfflineAssets`（`open` / `readBytes` / `exists` / `list`）、`ExportOfflineAssets.desktop()` |
| `desktopMain` | `data/export/PlatformHtmlDocumentSnapshotRenderer.kt` | `PlatformHtmlDocumentSnapshotRenderer()` |
| `desktopMain` | `desktop/nativebridge/WkBridgeNative.kt` | `WkBridgeNative`、`WkBridgeListener`、`WkOffscreenClient`（`loadWebUrl`、`loadExportHtml`、`pdf` 由 `internal` 改为 `public`，`:shared` 现有调用点依赖它们） |
| `desktopMain` | `desktop/nativebridge/WkBridgeDylibLoader.kt` | `libwkbridge.dylib` 加载器 |
| `desktopMain` | `native/wkbridge/WkBridge.m` | 与 `:shared` 原文件逐字节一致 |

### 离线资产单一真源

物理文件只有 `src/androidMain/assets/{katex,mermaid,echarts}` 一份：

- Android：`androidResources { enable = true }`，资产随 AAR 合并进宿主 APK，运行期路径仍是 `katex/katex.min.js` 等，`RichContentRequestPolicy`、`LatexRenderer`、`MermaidRenderer`、`EChartsRenderer` 与 `WebViewAssetLoader` 不需要改动；
- 桌面：`syncDesktopExportAssets`（`Sync` 任务）构建期同步到 `build/generated/desktopExportAssets/assets/`，作为 classpath 资源 `/assets/{katex,mermaid,echarts}` 打进 `desktopJar`，并生成 `/assets/_export_asset_index.txt` 索引。生成目录不入库。

### 原生桥加载顺序

`WkBridgeNative.load()` 委托 `WkBridgeDylibLoader.load()`：

1. `-Dinfinity.macos.wkbridgeNativeDir=<目录>`（本模块 `desktopTest` 自动注入 `build/generated/macosNative/native/macos-arm64`）；
2. `-Dinfinity.macos.nativeDir=<目录>`（`desktopApp` 的 `run` / `test` 当前注入 `:shared` 的原生目录）；
3. classpath 资源 `/native/macos-arm64/libwkbridge.dylib`，按 SHA-256 解压到进程临时目录。

前两项只在目录中确实存在 `libwkbridge.dylib` 时生效，否则回退到第 3 项，所以 `desktopApp` 的现有系统属性无需修改即可工作。

### 构建任务（配置缓存安全）

- `:core-export-html:buildWkBridgeDylib`：`CompileWkBridgeDylib`（`ExecOperations` 注入，属性全部为 `Property`/`Provider`，无 `project` 捕获），`xcrun clang -arch arm64 -mmacosx-version-min=13.0 -O2 -dynamiclib -fobjc-arc`，链接 `Cocoa`、`WebKit`、`QuartzCore`、`PDFKit`，ad-hoc `codesign -s - -f` 后发布到 `build/generated/macosNative/native/macos-arm64/libwkbridge.dylib`；非 macOS 主机 `onlyIf` 跳过；
- `:core-export-html:syncDesktopExportAssets`：见上；
- 两者自动挂到 `desktopProcessResources`、`desktopJar`、`desktopSourcesJar` 与 `desktopTest`。

## 主控集成清单

以下改动全部位于本模块之外，由主控在集成阶段统一完成；**删除与挂载必须在同一提交内完成**，否则 `:shared` 与本模块同包同名的公开声明会产生重复声明或重载歧义，Android 资产也会出现重复合并。

### 1. 挂载

`native-ui/settings.gradle.kts`：

```kotlin
include(":core-export-html")
```

`native-ui/shared/build.gradle.kts` 的 `jvmSharedMain` 依赖（`api`：`:shared` 公开签名暴露 `SessionExportFormat`、`ExportSnapshotRenderer` 等，`desktopApp` 也直接使用 `WkBridgeNative`）：

```kotlin
val jvmSharedMain by getting {
    dependencies {
        api(project(":core-export-html"))
    }
}
```

### 2. 从 `:shared` 删除的重复文件

```
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/domain/export/SessionExportContract.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/export/ExportLayout.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/export/ExportPagination.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/export/PngStreamEncoder.kt
native-ui/shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/export/ExportSnapshotRenderer.kt
native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/data/export/ExportWebViewRenderer.kt
native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/data/export/DesktopExportSnapshotRenderer.kt   （先按第 3 节保留 platformSessionExport）
native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/nativebridge/WkBridgeNative.kt
native-ui/shared/src/desktopMain/native/wkbridge/WkBridge.m                                               （整个 wkbridge 目录）
native-ui/shared/src/androidMain/assets/katex/                                                             （整个目录，含 fonts）
native-ui/shared/src/androidMain/assets/mermaid/
native-ui/shared/src/androidMain/assets/echarts/
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/export/ExportLayoutTest.kt
native-ui/shared/src/androidHostTest/kotlin/com/promenar/infinity/data/export/PngStreamEncoderTest.kt
```

### 3. `:shared` 中需要局部修改的文件

- `jvmSharedMain/.../data/export/SessionExportPlatform.kt`：删除 `internal expect class LegacyExportBitmap` 与 `internal expect fun readLegacyExportBand(...)` 两行（改由本模块的 public `expect` 提供）。
- `androidMain/.../data/export/SessionExportPlatformAndroid.kt`：删除 `internal actual typealias LegacyExportBitmap = Bitmap` 与 `readLegacyExportBand` 实现，以及随之无用的 `android.graphics.Bitmap` import。
- `desktopMain/.../data/export/`：新建 `SessionExportPlatformDesktop.kt`，只保留原 `DesktopExportSnapshotRenderer.kt` 末尾的宿主工厂：

  ```kotlin
  package com.promenar.infinity.data.export

  import com.promenar.infinity.platform.LegacyContext

  internal actual fun platformSessionExport(context: LegacyContext): SessionExportPlatform =
      SessionExportPlatform(context.services.paths.cacheDir, ExportAssets(context.services.assets::readBytes),
          DesktopExportSnapshotRenderer, ::composeExportLabels, { error("附件没有可用的本地来源") })
  ```

- `jvmSharedMain/.../data/export/ExportDocument.kt`：删除已迁入 `ExportTextUtils.kt` 的 `dataUriMime`、`isExportImageDataUri`、`exportTimestamp`、`exportBaseName`、`escapeExportHtml`、`exportUtf8Prefix`（同包同签名的 `internal` 与 `public` 声明会造成调用歧义）。`imageExtension`、`exportHeading`、`exportPresentationHeading`、`exportModelName`、`isExportTextMime` 等仍依赖 `ExportDocument` 的函数保留。
- `jvmSharedMain/.../data/export/ExportHtmlRenderer.kt`：删除 `ExportAssets` 类，以及文件尾部的 `exportLiteralRanges`、`highlightExportCode`、`exportCss`、`recordingExportCss`、`exportRenderScript`、`recordingSeekLink`；类内的 `renderPage` / `markdownHtml` 改为委托底座：

  ```kotlin
  private fun renderPage(title: String, body: String, htmlLang: String, bodyClass: String, libraries: Set<String>): String =
      ExportHtmlFoundation.renderPage(assets, title, body, htmlLang, bodyClass, libraries)

  private fun markdownHtml(text: String, libraries: MutableSet<String>, attachments: List<ExportAttachment>, showImages: Boolean, imageAlt: String): String =
      ExportHtmlFoundation.markdownHtml(text, libraries, showImages, imageAlt) { destination ->
          attachments.find { it.source == destination || it.name == destination }?.dataUri
      }
  ```

  `render(doc, format, includeAttachments)` 的正文结构、CSP、脚本内联与分页行为与迁移前一致；差异仅有两处且不影响会话页面：样式表追加了 `.export-tags`、`.speaker-group` 规则，测量脚本的分段边界额外识别 `[data-export-boundary]`（会话页面不含该属性）。`renderRecording`、`RecordingExportDocument`、`RecordingExportSegment`、`recordingExportMetadata` 在录音端改用 `RecordingHtmlDocumentBuilder`（第 5 节）后删除；`SessionExportHtmlTest` 中的录音用例同步改为构建 `RecordingHtmlDocument`。新构建器把相邻同一发言人的段落合并为一组，原有断言片段（标题转义、时间码、整理模型、“整理稿”“原始转写”、发言人、正文转义、表格、公式、图表、`recording-export`、`unbounded`、`scrollWidth`）仍全部成立。
- `jvmSharedMain/.../ui/renderer/*` 与其它引用上述符号的文件：包名未变，无需改 import。
- `native-ui/shared/build.gradle.kts`：删除 `val buildWkBridgeDylib = tasks.register<CompileMacNativeDylib>("buildWkBridgeDylib") { ... }` 整段，并把 `buildMacNativeDylibs` 的 `dependsOn(...)` 列表中的 `buildWkBridgeDylib` 移除；`CompileMacNativeDylib` 仍服务其它原生库，保留。
- `desktopMain/.../platform/DesktopPlatformAssets.kt`：`syncDesktopSharedAssets` 只同步 `:shared` 自身资产后，`infinity-assets/` 中不再有 KaTeX / Mermaid / ECharts。`DesktopWkWebViewSupport`、`InlineLatexSpanDesktop`、`RichContentWebViewDesktop` 等经 `PlatformAssets` 读取 `katex/…` 的路径需委托本模块：

  ```kotlin
  private val offline = DesktopExportOfflineAssets(classLoader)

  override fun open(relativePath: String): InputStream {
      if (ExportOfflineAssets.isOfflineAssetPath(relativePath)) return offline.open(relativePath)
      // 原逻辑不变
  }
  override fun exists(relativePath: String): Boolean =
      if (ExportOfflineAssets.isOfflineAssetPath(relativePath)) offline.exists(relativePath) else /* 原逻辑 */
  override fun list(relativeDir: String): List<String> =
      if (ExportOfflineAssets.isOfflineAssetPath(relativeDir)) offline.list(relativeDir) else /* 原逻辑，根目录列举时并入 ExportOfflineAssets.libraries */
  ```

- `desktopTest/.../desktop/DesktopNativeBridgesTest.kt`：其对 `/native/macos-arm64/libwkbridge.dylib` 的资源断言改由本模块的桌面 jar 满足（`:shared` 经 `api` 依赖获得），无需修改；如需与资源目录解耦，可把 `wkbridge` 从该循环中移除，由本模块 `DesktopExportSnapshotRendererTest` 覆盖。
- `native-ui/desktopApp/build.gradle.kts`：无需改动即可运行（加载器回退到 classpath 资源）；若希望 `run` 直接从构建目录加载，可在 `run` 与 `test` 任务追加 `dependsOn(":core-export-html:buildWkBridgeDylib")`，并以 `-Dinfinity.macos.wkbridgeNativeDir` 指向 `core-export-html/build/generated/macosNative/native/macos-arm64`（沿用现有 `CommandLineArgumentProvider` 写法）。

### 4. 静态检查注意

- 迁移后 `:shared` 中 `NativeDylibLoader.load("wkbridge")` 不应再出现，`wkbridge` 只经 `WkBridgeNative.load()` 加载，避免同一库从两个解压路径重复 `System.load`。
- `:shared` 的 `MacChromeBridge`、`MacPtyBridge` 等其它原生桥继续使用 `:shared` 的 `NativeDylibLoader`，不受影响。

### 5. 录音文档 HTML / PDF / PNG 双端对称导出

`:core-recording`（或过渡期 `:shared`）的 `RecordingDocumentExportRenderer` 双端实现统一为：

```kotlin
internal class OfflineRecordingDocumentExportRenderer(
    private val builder: RecordingHtmlDocumentBuilder,
    private val pages: HtmlDocumentSnapshotRenderer,
) : RecordingDocumentExportRenderer {
    override fun renderHtml(content: RecordingExportContent, format: RecordingExportFormat): String =
        builder.build(content.toRecordingHtmlDocument(), format.toDocumentFormat())

    override suspend fun renderPages(
        html: String, workDir: File, baseName: String, format: RecordingExportFormat, widthPx: Int,
    ): List<RecordingExportFile> =
        pages.renderDocument(html, workDir, baseName, format.toDocumentFormat(), HtmlExportLayout.UNBOUNDED, widthPx)
            .map { RecordingExportFile(it.file, it.displayName, it.mimeType) }

    override fun formatBaseName(title: String, createdAtEpochMs: Long): String = exportBaseName(title, createdAtEpochMs)
}

private fun RecordingExportContent.toRecordingHtmlDocument() = RecordingHtmlDocument(
    title = title, recordedAt = createdAt, durationMs = durationMs, exportedAt = exportedAt,
    speakerCount = speakerCount, modelSummary = modelSummary, summaryMarkdown = organizedMarkdown,
    segments = rawSegments.map { RecordingHtmlSegment(it.timestamp, it.speaker, it.text) },
)

private fun RecordingExportFormat.toDocumentFormat(): SessionExportFormat = when (this) {
    RecordingExportFormat.MARKDOWN, RecordingExportFormat.TXT, RecordingExportFormat.HTML,
    RecordingExportFormat.PDF, RecordingExportFormat.PNG -> SessionExportFormat.valueOf(name)
    RecordingExportFormat.WAV, RecordingExportFormat.M4A -> throw IllegalArgumentException("录音文档渲染不支持音频格式：$name")
}
```

- Android（替换 `RecordingExporterAndroid.kt` 中 `AndroidRecordingDocumentExportRenderer` 的内部实现）：

  ```kotlin
  OfflineRecordingDocumentExportRenderer(
      RecordingHtmlDocumentBuilder(ExportOfflineAssets.forContext(appContext)),
      PlatformHtmlDocumentSnapshotRenderer(appContext),
  )
  ```

- macOS（`native-ui/shared/src/desktopMain/kotlin/com/promenar/infinity/desktop/DesktopRecordingRuntime.kt` 第 82 行起的 `val exporter = RecordingExporter(...)`）：改用带 `documentRenderer` 的次构造函数，其余参数原样保留：

  ```kotlin
  val exporter = RecordingExporter(
      cacheDir = { paths.cacheDir },
      documentRenderer = OfflineRecordingDocumentExportRenderer(
          RecordingHtmlDocumentBuilder(ExportOfflineAssets.desktop()),
          PlatformHtmlDocumentSnapshotRenderer(),
      ),
      audioSourceProvider = archiveCoordinator.asResolvingAudioSourceProvider(/* 原参数不变 */),
      audioArchiveLocator = object : RecordingAudioArchiveLocator { /* 原实现不变 */ },
  )
  ```

  `RecordingExporter` 以 `EXPORT_WIDTH_PX = 1440` 调用 `renderPages`，与本模块 720 CSS 像素 × 2 的基准一致。接入后 `RecordingDesktopEntry.kt` 的 `DesktopExportFormats`（当前仅 `MARKDOWN`、`TXT`）即可放开为与 Android 相同的 `PNG`、`PDF`、`MARKDOWN`、`HTML`、`TXT`；这属于用户可见的面板选项变化，按视觉宪法先取得确认后再放开。
- 桌面渲染依赖 AppKit 主线程事件循环：桌面应用启动后天然满足；`RecordingExporter.export` 已在 `Dispatchers.IO` 上调用，`DesktopExportSnapshotRenderer` 内部也切到 `Dispatchers.IO`，不会阻塞 Compose 主线程。

## 测试

| 源集 | 测试 | 覆盖 |
| --- | --- | --- |
| `jvmSharedTest`（Android host 与桌面各跑一次） | `ExportLayoutTest`、`PngStreamEncoderTest` | 自 `:shared` 原样迁移 |
| `jvmSharedTest` | `RecordingHtmlDocumentBuilderTest` | XSS 转义、内联脚本结束标签拆分、CSP nonce、发言人分组、时间码、KaTeX / Mermaid / ECharts 按需离线注入、字体 data URI 与回退、版式 class、元数据与标签、资产路径校验 |
| `desktopTest` | `ExportOfflineAssetsTest` | 构建期同步的 classpath 资源完整可读、索引与目录列举、KaTeX 字体内联、越界拒绝 |
| `desktopTest` | `DesktopExportSnapshotRendererTest` | Apple Silicon macOS 上实测加载 `libwkbridge.dylib` 并输出不限页高 PNG（1440 宽、白底）、PDF（`%PDF-` 头、临时分页文件清理）与分页 PNG；其它主机校验 HTML 直写、格式拒绝与加载器主机检查 |

建议的验证命令（由主控在集成后执行）：

```bash
cd native-ui
./gradlew :core-export-html:testAndroidHostTest :core-export-html:desktopTest
```
