package com.promenar.infinity.data.export

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes as Elements
import org.intellij.markdown.MarkdownTokenTypes as Tokens
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.html.GeneratingProvider
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.parser.LinkMap
import org.intellij.markdown.parser.MarkdownParser
import java.net.URI
import java.util.UUID

/**
 * 离线富文本导出的 HTML 底座：零 Room、零 Compose、零字符串资源依赖。
 *
 * 安全模型：所有用户文本经 Markdown AST 或 [escapeExportHtml] 转义；原始 HTML、链接与网络图片只作为文本输出；
 * 页面 CSP 只允许带随机 nonce 的捆绑脚本执行，图片与字体只接受 data URI，网络请求一律禁止。
 *
 * 会话导出（`:shared` 的 `ExportHtmlRenderer`）、[StandaloneHtmlExportRenderer] 与 [RecordingHtmlDocumentBuilder]
 * 都通过本对象生成页面骨架、Markdown 片段和离线渲染脚本，三者外观与分页行为一致。
 */
object ExportHtmlFoundation {
    /** 渲染脚本完成后置为 true 的全局标志，平台快照渲染器据此开始测量。 */
    const val READY_FLAG = "window.__sessionExportReady"

    /** 渲染脚本暴露的测量函数，返回高度、宽度、像素缩放、分段边界与防切块。 */
    const val METRICS_FUNCTION = "window.__sessionExportMetrics"

    /** 不限页高布局（长图与加长页 PDF）使用的 body class，对应 720 CSS 像素基准宽度。 */
    const val UNBOUNDED_CLASS = "unbounded"

    /** 不限页高布局的 CSS 基准宽度。 */
    const val UNBOUNDED_CSS_WIDTH = 720

    /** 带有此属性的元素在长图切片时被视为优先断点（等价于会话导出中的 `.message`）。 */
    const val BOUNDARY_ATTRIBUTE = "data-export-boundary"

    /**
     * 组装完整离线 HTML 页面。
     *
     * @param libraries 正文中实际出现的渲染库（`katex` / `mermaid` / `echarts`），仅这些脚本会被内联。
     * @param bodyClass 例如 `snapshot pdf`、`snapshot recording-export unbounded`；为空时不输出 class 属性。
     * @param extraCss 追加在内置样式之后的受信任样式，不得来自用户输入。
     */
    fun renderPage(
        assets: ExportAssets,
        title: String,
        body: String,
        htmlLang: String,
        bodyClass: String,
        libraries: Set<String>,
        extraCss: String = "",
    ): String {
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val viewport = if (UNBOUNDED_CLASS in bodyClass.split(' ')) "width=$UNBOUNDED_CSS_WIDTH" else "width=device-width,initial-scale=1"
        fun script(code: String, library: String? = null): String = "<script nonce=\"$nonce\"${library?.let { " data-export-library=\"$it\"" }.orEmpty()}>" +
            code.replace(Regex("</script", RegexOption.IGNORE_CASE), Regex.escapeReplacement("<\\/script")) + "</script>"
        return buildString {
            append("<!DOCTYPE html><html lang=\"${escapeExportHtml(htmlLang)}\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"$viewport\">")
            append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; img-src data:; font-src data:; style-src 'unsafe-inline'; script-src 'nonce-$nonce'; connect-src 'none'; base-uri 'none'; form-action 'none'\">")
            append("<title>${escapeExportHtml(title)}</title><style>$documentCss\n$recordingCss")
            if (extraCss.isNotBlank()) append("\n").append(extraCss.replace(Regex("</style", RegexOption.IGNORE_CASE), Regex.escapeReplacement("<\\/style")))
            append("</style>")
            if ("katex" in libraries) append("<style>${assets.mathCss()}</style>")
            append("</head><body${if (bodyClass.isNotEmpty()) " class=\"${escapeExportHtml(bodyClass)}\"" else ""}><main>$body</main>")
            libraries.forEach { kind -> append(script(assets.text(ExportOfflineAssets.libraryScript(kind)), kind)) }
            append(script(renderScript))
            append("</body></html>")
        }
    }

    /**
     * 把 Markdown 渲染为安全 HTML 片段，并把检测到的公式与图表种类写入 [libraries]。
     *
     * - `$…$`、`$$…$$`、`\(…\)`、`\[…\]` 生成 KaTeX 占位，代码与链接内的公式保持字面量；
     * - ```` ```mermaid ```` / ```` ```echarts ```` 生成图表容器并保留源码回退；
     * - `[mm:ss](recording://seek/<ms>)` 渲染为时间码胶囊，其它链接只作为文本；
     * - 图片只在 [showImages] 为真且能解析为位图 data URI 时内嵌，[resolveImage] 可把附件名或来源映射为 data URI。
     */
    fun markdownHtml(
        text: String,
        libraries: MutableSet<String>,
        showImages: Boolean,
        imageAlt: String,
        resolveImage: (destination: String) -> String? = { null },
    ): String {
        val fragments = linkedMapOf<String, String>()
        val prefix = "IWEXPORT${UUID.randomUUID().toString().replace("-", "")}TOKEN"
        fun fragment(html: String): String = (prefix + fragments.size + "END").also { fragments[it] = html }
        val ranges = exportLiteralRanges(text)
        val math = Regex("""\$\$([\s\S]+?)\$\$|\\\[([\s\S]*?)\\]|\\\(([^\n]*?)\\\)|(?<![\\\$])\$(?!\$)(?!\s)([^\$\n]+?)(?<!\s)(?<!\\)\$(?!\$)(?!\d)""")
        val matches = mutableListOf<MatchResult>()
        var offset = 0
        while (offset < text.length) {
            val match = math.find(text, offset) ?: break
            if (ranges.any { it.first <= match.range.last && match.range.first <= it.last }) offset = match.range.first + 1
            else { matches += match; offset = match.range.last + 1 }
        }
        val source = buildString {
            var cursor = 0
            matches.forEach { match ->
                append(text, cursor, match.range.first)
                val latex = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }
                if (latex == null) {
                    append(escapeExportHtml(match.value))
                    cursor = match.range.last + 1
                    return@forEach
                }
                val display = match.value.startsWith("$$") || match.value.startsWith("\\[")
                libraries += "katex"
                append(fragment("<span class=\"math${if (display) " display" else ""}\" data-math=\"${if (display) "display" else "inline"}\">${escapeExportHtml(latex)}</span>"))
                cursor = match.range.last + 1
            }
            append(text, cursor, text.length)
        }
        val flavour = object : GFMFlavourDescriptor() {
            override fun createHtmlGeneratingProviders(linkMap: LinkMap, baseURI: URI?): Map<IElementType, GeneratingProvider> {
                val providers = super.createHtmlGeneratingProviders(linkMap, baseURI).toMutableMap()
                val raw = object : GeneratingProvider {
                    override fun processNode(visitor: HtmlGenerator.HtmlGeneratingVisitor, text: String, node: ASTNode) {
                        visitor.consumeHtml(escapeExportHtml(text.substring(node.startOffset, node.endOffset)))
                    }
                }
                providers[Elements.HTML_BLOCK] = raw
                providers[Tokens.HTML_TAG] = raw
                val code = object : GeneratingProvider {
                    override fun processNode(visitor: HtmlGenerator.HtmlGeneratingVisitor, text: String, node: ASTNode) {
                        val language = node.children.firstOrNull { it.type == Tokens.FENCE_LANG }?.let { text.substring(it.startOffset, it.endOffset).trim().substringBefore(' ').lowercase() }.orEmpty()
                        val value = if (node.type == Elements.CODE_FENCE) {
                            val content = node.children.filter { it.type == Tokens.CODE_FENCE_CONTENT || it.type == Tokens.EOL }
                            content.joinToString("") { text.substring(it.startOffset, it.endOffset) }.trim('\n')
                        } else text.substring(node.startOffset, node.endOffset).trimIndent()
                        val lang = language.takeIf { it.matches(Regex("[a-z0-9_+-]{1,32}")) } ?: "text"
                        val block = "<pre><code class=\"language-$lang\">${highlightCode(value)}</code></pre>"
                        if (lang in setOf("echarts", "mermaid")) {
                            libraries += lang
                            visitor.consumeHtml("<div class=\"diagram\" data-diagram=\"$lang\"><div class=\"diagram-target\"></div><div class=\"diagram-source\">$block</div></div>")
                        } else visitor.consumeHtml(block)
                    }
                }
                providers[Elements.CODE_FENCE] = code
                providers[Elements.CODE_BLOCK] = code
                providers[Elements.IMAGE] = object : GeneratingProvider {
                    override fun processNode(visitor: HtmlGenerator.HtmlGeneratingVisitor, text: String, node: ASTNode) {
                        fun find(n: ASTNode, type: IElementType): ASTNode? = if (n.type == type) n else n.children.firstNotNullOfOrNull { find(it, type) }
                        val destination = find(node, Elements.LINK_DESTINATION)?.let { text.substring(it.startOffset, it.endOffset).trim('<', '>') }
                        val resolved = destination?.let(resolveImage)?.takeIf(::isExportImageDataUri)
                            ?: destination?.takeIf(::isExportImageDataUri)
                        if (showImages && resolved != null) visitor.consumeHtml("<img src=\"${escapeExportHtml(resolved)}\" alt=\"${escapeExportHtml(imageAlt)}\">")
                        else visitor.consumeHtml(escapeExportHtml(text.substring(node.startOffset, node.endOffset)))
                    }
                }
                // 导出文件中的链接只作为文本，禁止 javascript、file、content 和网络导航。
                listOf(Elements.INLINE_LINK, Elements.FULL_REFERENCE_LINK, Elements.SHORT_REFERENCE_LINK, Elements.AUTOLINK).forEach { providers[it] = raw }
                providers[Elements.INLINE_LINK] = object : GeneratingProvider {
                    override fun processNode(visitor: HtmlGenerator.HtmlGeneratingVisitor, text: String, node: ASTNode) {
                        val full = text.substring(node.startOffset, node.endOffset)
                        val label = recordingSeekLink.matchEntire(full)?.groupValues?.get(1)
                        if (label == null) raw.processNode(visitor, text, node)
                        else visitor.consumeHtml("<span class=\"seek-stamp\">${escapeExportHtml(label)}</span>")
                    }
                }
                return providers
            }
        }
        var html = HtmlGenerator(source, MarkdownParser(flavour).buildMarkdownTreeFromString(source), flavour).generateHtml()
        fragments.forEach { (token, value) -> html = html.replace(token, value) }
        return html.replace("<table>", "<div class=\"table-wrap\"><table>").replace("</table>", "</table></div>")
    }

    /** 轻量词法着色，绝不把代码当 HTML 或 JavaScript 执行。 */
    fun highlightCode(text: String): String {
        val tokens = Regex("""("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(//[^\n]*|\#[^\n]*)|\b(fun|val|var|class|const|let|def|return|if|else|true|false|null|import|public|private)\b|\b\d+(?:\.\d+)?\b""")
        return buildString {
            var cursor = 0
            tokens.findAll(text).forEach { match ->
                append(escapeExportHtml(text.substring(cursor, match.range.first)))
                val color = when { match.groups[1] != null -> "#126b36"; match.groups[2] != null -> "#667085"; else -> "#7e22ce" }
                append("<span style=\"color:$color\">${escapeExportHtml(match.value)}</span>")
                cursor = match.range.last + 1
            }
            append(escapeExportHtml(text.substring(cursor)))
        }
    }

    /** 通用文档、会话与打印分页样式。 */
    val documentCss: String = """
*{box-sizing:border-box}html{background:white;color:#202632;font:16px/1.65 sans-serif}body{margin:0;padding:28px}main{max-width:760px;margin:auto}h1{font-size:28px;line-height:1.3;overflow-wrap:anywhere}.document-head{border-bottom:2px solid #ccd5e0;margin-bottom:28px}.document-head p,.message-head{color:#536174;font-size:13px}.message{border-bottom:1px solid #dbe2ea;padding:16px 20px;margin-bottom:16px;overflow-wrap:anywhere}.user{background:#f3f7fc;border-radius:8px}.message-head{margin:0 0 16px;break-after:avoid;break-inside:avoid}.thinking{color:#566274;border-left:3px solid #b9c7d8;padding:8px 12px}.tool,.attachments,figcaption{font-size:13px;color:#566274}pre{padding:14px;background:#f5f6f8;white-space:pre-wrap;overflow-wrap:anywhere;break-inside:avoid}code{font-family:monospace;font-size:.9em}.table-wrap{overflow-x:auto}table{border-collapse:collapse;width:100%}td,th{border:1px solid #cbd5e1;padding:8px 12px;text-align:left}tr:nth-child(even){background:#f3f6fa}tr{break-inside:avoid}img{max-width:100%;height:auto;break-inside:avoid}figure{margin:16px 0;break-inside:avoid}blockquote{margin-left:0;padding-left:16px;border-left:3px solid #cbd5e1}.math.display{display:block;text-align:center;margin:16px 0}.diagram-target{width:100%;min-height:0}.diagram[data-rendered] .diagram-target{min-height:320px}.diagram[data-diagram=mermaid][data-rendered] .diagram-target{min-height:0}.diagram[data-rendered] .diagram-source{display:none}.snapshot *{animation:none!important;transition:none!important}.pdf{padding:0}.snapshot .table-wrap{overflow:visible}.snapshot table{table-layout:fixed}.snapshot td,.snapshot th{overflow-wrap:anywhere}.snapshot details>summary{display:block}.snapshot details>*{display:block}@page{size:A4;margin:15mm}@media print{body{padding:0}.table-wrap{overflow:visible}table{table-layout:fixed}td,th{overflow-wrap:anywhere}a{color:inherit}details>*{display:block}}
""".trimIndent()

    /** 录音文档（时间码胶囊、元数据、标签、发言人分组）与不限页高布局样式。 */
    val recordingCss: String = """
.seek-stamp{display:inline-block;padding:.08em .55em;border:1px solid #9aadc4;border-radius:1em;background:#edf3f9;color:#24364b;font:600 .85em/1.5 monospace}
.recording-export .document-head p{margin:.35rem 0;color:#38475a}
.recording-export .recording-segments{margin:0;padding:0;list-style:none}
.recording-export .recording-segments li{margin:0 0 .9rem;padding:0 0 .6rem;border-bottom:1px solid #dbe2ea;overflow-wrap:anywhere}
.recording-export .recording-segments p{margin:.3rem 0;white-space:pre-wrap}
.export-tags{display:flex;flex-wrap:wrap;gap:.4rem;margin:.5rem 0 0;padding:0;list-style:none}
.export-tags li{padding:.05em .6em;border:1px solid #cbd5e1;border-radius:1em;background:#f3f6fa;color:#38475a;font-size:13px}
.speaker-group{margin:0 0 1.1rem;padding:0 0 .7rem;border-bottom:1px solid #dbe2ea;break-inside:auto}
.speaker-group h3{margin:0 0 .4rem;font-size:15px;color:#24364b;break-after:avoid}
.speaker-group .recording-segments li{border-bottom:none;margin:0 0 .5rem;padding:0}
.unbounded main{max-inline-size:664px;margin-inline:0}
.unbounded .table-wrap{overflow:visible}
.unbounded table{inline-size:max-content;min-inline-size:100%;table-layout:auto}
.unbounded td,.unbounded th{overflow-wrap:normal}
.unbounded pre{inline-size:max-content;min-inline-size:100%;white-space:pre;overflow-wrap:normal}
.unbounded .diagram svg{display:block;max-inline-size:none!important}
.unbounded .katex-display{inline-size:max-content;min-inline-size:100%;overflow:visible}
""".trimIndent()

    /** 离线渲染与测量脚本：KaTeX、Mermaid、ECharts 全部本地执行，完成后暴露 [METRICS_FUNCTION]。 */
    val renderScript: String = """
(async function(){
 window.__sessionExportReady=false;window.__sessionExportErrors=[];
 const tasks=[];
 const unbounded=document.body.classList.contains('unbounded');
 document.querySelectorAll('[data-math]').forEach(el=>{try{if(window.katex)katex.render(el.textContent,el,{displayMode:el.dataset.math==='display',throwOnError:false,trust:false});}catch(e){window.__sessionExportErrors.push('katex');}});
 if(window.mermaid)mermaid.initialize({
  startOnLoad:false,securityLevel:'strict',theme:'default',suppressErrorRendering:true,
  ...(unbounded?{flowchart:{useMaxWidth:false},sequence:{useMaxWidth:false},state:{useMaxWidth:false}}:{})
 });
 document.querySelectorAll('[data-diagram]').forEach((el,i)=>{
  const code=el.querySelector('code').textContent,target=el.querySelector('.diagram-target');
  if(el.dataset.diagram==='mermaid'&&window.mermaid){tasks.push((async()=>{try{
   const r=await mermaid.render('export-diagram-'+i,code);
   target.innerHTML=r.svg;
   const svg=target.querySelector('svg');
   if(unbounded&&svg&&svg.viewBox.baseVal.width>0)svg.style.width=svg.viewBox.baseVal.width+'px';
   if(r.bindFunctions)r.bindFunctions(target);
   el.dataset.rendered='true';
  }catch(e){target.textContent='';window.__sessionExportErrors.push('mermaid');}})());}
  if(el.dataset.diagram==='echarts'&&window.echarts){try{const option=JSON.parse(code);option.animation=false;target.style.height='360px';const chart=echarts.init(target,null,{renderer:'svg'});chart.setOption(option);el.dataset.rendered='true';window.addEventListener('resize',()=>chart.resize());}catch(e){target.textContent='';window.__sessionExportErrors.push('echarts');}}
 });
 await Promise.allSettled(tasks);
 await Promise.all(Array.from(document.images).map(img=>img.complete?Promise.resolve():new Promise(resolve=>{img.onload=resolve;img.onerror=resolve;})));
 if(document.fonts&&document.fonts.ready)await document.fonts.ready;
 // 不依赖离屏页面的 requestAnimationFrame，WebView 未附着窗口时也能完成。
 await new Promise(resolve=>setTimeout(resolve,60));
 window.__sessionExportMetrics=function(){
  const protectedBlocks='.message-head,pre,tr,figure,img'+(unbounded?',.diagram,.math.display,blockquote,h2,h3':'');
  return {
   height:unbounded?document.body.offsetHeight:Math.ceil(Math.max(document.documentElement.scrollHeight,document.body.scrollHeight)),
   width:window.innerWidth,
   pixelScale:(window.visualViewport?window.visualViewport.scale:1)*window.devicePixelRatio,
   scrollWidth:Math.ceil(Math.max(document.documentElement.scrollWidth,document.body.scrollWidth,window.innerWidth)),
   boundaries:Array.from(document.querySelectorAll('.message,[data-export-boundary]')).map(el=>Math.floor(el.getBoundingClientRect().top+window.scrollY)),
   blocks:Array.from(document.querySelectorAll(protectedBlocks)).filter(el=>!unbounded||el.getClientRects().length>0).map(el=>{
    const rect=el.getBoundingClientRect();
    return {top:Math.floor(rect.top+window.scrollY),bottom:Math.ceil(rect.bottom+window.scrollY)};
   }),
   errors:window.__sessionExportErrors
  };
 };
 window.__sessionExportReady=true;
})().catch(()=>{window.__sessionExportErrors.push('document');});
""".trimIndent()

    private val recordingSeekLink = Regex("""\[(.*?)\]\(recording://seek/[0-9]+\)""")

    private fun exportLiteralRanges(text: String): List<IntRange> {
        val types = setOf(Elements.CODE_FENCE, Elements.CODE_BLOCK, Elements.CODE_SPAN, Elements.INLINE_LINK, Elements.LINK_DEFINITION, Elements.AUTOLINK, Elements.IMAGE)
        val ranges = mutableListOf<IntRange>()
        fun visit(node: ASTNode) {
            if (node.type in types) ranges += node.startOffset until node.endOffset else node.children.forEach(::visit)
        }
        visit(MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(text))
        return ranges
    }
}
