# :core-doc-text-extract

零 Room、零 Apache POI 的文档抽字模块，供 Infinity Deck（`:shared`）与 Infinity Voice（`:voice-shared`）共享。包名为 `com.promenar.infinity.doctext`。

## 能力

| 格式 | 实现 | 安全边界 |
| --- | --- | --- |
| TXT / MD / Markdown / CSV / TSV / JSON | BOM 与 UTF-8 / GB18030 流式严格解码 | 源文件 ≤ 100 MiB，含 NUL 或控制字符过多判为二进制 |
| HTML / HTM | jsoup 离线解析，不执行脚本、不发起请求 | 源文件 ≤ 8 MiB，标记 / 节点 ≤ 10 万，深度 ≤ 256 |
| PDF | Android `pdfbox-android` / 桌面 Apache PDFBox，逐页写入 | 源文件 ≤ 100 MiB，预算耗尽即中止，无文字层报 `PDF_NO_TEXT_LAYER` |
| DOCX | `ZipInputStream` + `SAXParser`，纯 JDK | 条目 ≤ 2048、单条目 ≤ 32 MiB、总解压 ≤ 64 MiB、压缩比 ≤ 100:1；拒绝 DTD 与外部实体 |
| DOC | 不支持 | 返回 `LEGACY_DOC_UNSUPPORTED` 与另存为 `.docx` 提示；误命名的 DOCX 仍按 DOCX 处理 |

所有上限可通过 `DocumentTextLimits` / `DocxArchiveLimits` 调整。

## 用法

```kotlin
val extractor = DocumentTextExtractor()
val result = extractor.extract(file, maxChars = 80_000) // DocumentTextResult(text, format, truncated)
val text = extractor.readText(file, maxChars = 80_000)  // 正文为空白时抛出 EMPTY_CONTENT
```

失败统一抛出 `DocumentTextException`（继承 `IOException`），`error` 字段为 `DocumentTextError` 枚举，`message` 为可直接展示的中文说明。

Android 宿主须在 `Application.onCreate` 中调用一次 `PdfTextExtractor.initialize(context)`，载入 PDFBox 字体资源。

## 测试

单元测试位于 `src/desktopTest`（JUnit 5），覆盖编码识别、HTML 结构、DOCX 段落 / 表格 / 实体、XXE 与 ZIP 炸弹拒绝、`maxChars` 截断、`.doc` 拒绝和 PDF 抽取。运行入口：`:core-doc-text-extract:desktopTest`。

## 集成说明

- 在 `settings.gradle.kts` 中 `include(":core-doc-text-extract")`，消费方在 `jvmSharedMain` 依赖 `project(":core-doc-text-extract")`。
- 本模块的类型位于独立包 `com.promenar.infinity.doctext`，与 `:shared` 的 `com.promenar.infinity.data.rag` 不冲突；`:shared` 可以逐步把 `InfinityRecordingHotwordDocumentReader` 等入口改为委托本模块，再移除对 Apache POI 的依赖。
