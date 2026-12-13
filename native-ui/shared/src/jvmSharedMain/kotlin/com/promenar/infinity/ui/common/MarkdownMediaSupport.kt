package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.ImageWidth
import com.mikepenz.markdown.model.PlaceholderConfig
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import com.promenar.infinity.domain.media.MediaKind
import java.io.File
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType

/** 段落中的一个工作区媒体引用：图片 `![说明](路径)` 或链接 `[名称](路径)`。 */
data class MarkdownMediaReference(
    val path: String,
    val label: String?,
    val isLink: Boolean,
)

/**
 * 跨端 Markdown 工作区媒体渲染槽位：隔离平台既有 `ui/media` 卡片、画廊与查看器实现。
 * Android 默认绑定至 `ui/media`，Desktop 在 Wave 2 U5 上浮工作区媒体前走安全降级。
 */
interface MarkdownMediaSlot {
    @Composable
    fun isWorkspaceMediaAvailable(): Boolean = false

    @Composable
    fun rememberLegacyGeneratedRoots(): List<String> = emptyList()

    @Composable
    fun MediaReference(
        path: String,
        alt: String?,
        asLink: Boolean = false,
        modifier: Modifier = Modifier,
    ) = Unit

    @Composable
    fun MediaGallery(
        items: List<MarkdownMediaReference>,
        modifier: Modifier = Modifier,
    ) = Unit

    @Composable
    fun MediaCarousel(
        items: List<MarkdownMediaReference>,
        modifier: Modifier = Modifier,
    ) = Unit

    @Composable
    fun MediaViewer(
        path: String,
        onDismiss: () -> Unit,
    ) = Unit
}

internal expect fun defaultMarkdownMediaSlot(): MarkdownMediaSlot

val LocalMarkdownMediaSlot = staticCompositionLocalOf<MarkdownMediaSlot> { defaultMarkdownMediaSlot() }

/** Markdown 图片目标 `![说明](目标)` 的跨端分类结果。 */
internal sealed interface MarkdownClassifiedImageTarget {
    data class Remote(val url: String) : MarkdownClassifiedImageTarget
    data class LegacyGenerated(val path: String) : MarkdownClassifiedImageTarget
    data class Workspace(val path: String) : MarkdownClassifiedImageTarget
    data object Blocked : MarkdownClassifiedImageTarget
}

/** Markdown 链接目标 `[名称](目标)` 的跨端分类结果。 */
internal sealed interface MarkdownClassifiedLinkTarget {
    data class Workspace(val path: String) : MarkdownClassifiedLinkTarget
    data object External : MarkdownClassifiedLinkTarget
}

private val markdownTargetSchemePattern = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
private val markdownImageExtensions = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif", "avif", "svg")
private val markdownVideoExtensions = setOf("mp4", "m4v", "mov", "webm", "mkv", "3gp", "ts")
private val markdownAudioExtensions = setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr")

private fun normalizeMarkdownTarget(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.length >= 2 && trimmed.first() == '<' && trimmed.last() == '>') {
        trimmed.substring(1, trimmed.lastIndex).trim()
    } else {
        trimmed
    }
}

private fun isLegacyGeneratedPath(path: String, roots: List<String>): Boolean {
    if (path.contains("/../") || path.endsWith("/..")) return false
    return roots.any { root ->
        val prefix = root.trimEnd('/') + "/"
        prefix.length > 1 && path.startsWith(prefix) && path.length > prefix.length
    }
}

/** 判定图片目标，与 `ui/media/MarkdownMediaTargets.kt` 保持一致边界。 */
internal fun classifyMarkdownImageUrl(raw: String, legacyGeneratedRoots: List<String>): MarkdownClassifiedImageTarget {
    val target = normalizeMarkdownTarget(raw)
    if (target.isEmpty()) return MarkdownClassifiedImageTarget.Blocked
    val lower = target.lowercase()
    return when {
        lower.startsWith("https://") -> MarkdownClassifiedImageTarget.Remote(target)
        lower.startsWith("data:image/") -> MarkdownClassifiedImageTarget.Remote(target)
        target.startsWith("//") -> MarkdownClassifiedImageTarget.Blocked
        target.startsWith("/") -> if (isLegacyGeneratedPath(target, legacyGeneratedRoots)) {
            MarkdownClassifiedImageTarget.LegacyGenerated(target)
        } else {
            MarkdownClassifiedImageTarget.Workspace(target)
        }
        markdownTargetSchemePattern.containsMatchIn(target) -> MarkdownClassifiedImageTarget.Blocked
        target.startsWith("#") || target.startsWith("?") -> MarkdownClassifiedImageTarget.Blocked
        else -> MarkdownClassifiedImageTarget.Workspace(target)
    }
}

/** 判定链接目标：只有工作区虚拟路径与无 scheme 相对路径接管，其它保持普通链接行为。 */
internal fun classifyMarkdownLinkUrl(raw: String): MarkdownClassifiedLinkTarget {
    val target = normalizeMarkdownTarget(raw)
    return when {
        target.isEmpty() -> MarkdownClassifiedLinkTarget.External
        target.startsWith("#") || target.startsWith("?") -> MarkdownClassifiedLinkTarget.External
        target.startsWith("//") -> MarkdownClassifiedLinkTarget.External
        markdownTargetSchemePattern.containsMatchIn(target) -> MarkdownClassifiedLinkTarget.External
        else -> MarkdownClassifiedLinkTarget.Workspace(target)
    }
}

internal fun markdownMediaDisplayName(path: String): String =
    path.trimEnd('/').substringAfterLast('/').ifBlank { path }

internal fun markdownMediaKindForFileName(name: String): MediaKind {
    val extension = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return when (extension) {
        in markdownImageExtensions -> MediaKind.IMAGE
        in markdownVideoExtensions -> MediaKind.VIDEO
        in markdownAudioExtensions -> MediaKind.AUDIO
        else -> MediaKind.FILE
    }
}

/** 旧生图目录 `filesDir/generated_images/`。 */
internal fun legacyGeneratedImageRoots(filesDir: File?): List<String> =
    listOfNotNull(filesDir?.let { File(it, "generated_images").absolutePath })

/**
 * 段落只由工作区媒体引用与空白组成时返回这些引用，由块级卡片整体接管；否则返回 null，
 * 段落仍走渲染库原有路径，文字排版不受影响。
 */
internal fun markdownMediaOnlyReferences(
    paragraph: ASTNode,
    content: String,
    legacyGeneratedRoots: List<String>,
): List<MarkdownMediaReference>? {
    if (paragraph.type != MarkdownElementTypes.PARAGRAPH) return null
    val references = mutableListOf<MarkdownMediaReference>()
    for (child in paragraph.children) {
        when (child.type) {
            MarkdownTokenTypes.WHITE_SPACE, MarkdownTokenTypes.EOL, MarkdownTokenTypes.HARD_LINE_BREAK -> Unit
            MarkdownTokenTypes.TEXT -> if (child.getUnescapedTextInNode(content).isNotBlank()) return null
            MarkdownElementTypes.IMAGE -> {
                val link = child.findChildOfType(MarkdownElementTypes.INLINE_LINK) ?: return null
                val destination = link.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                    ?.getUnescapedTextInNode(content) ?: return null
                val target = classifyMarkdownImageUrl(destination, legacyGeneratedRoots)
                    as? MarkdownClassifiedImageTarget.Workspace ?: return null
                references += MarkdownMediaReference(target.path, link.linkLabel(content), isLink = false)
            }
            MarkdownElementTypes.INLINE_LINK -> {
                val destination = child.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                    ?.getUnescapedTextInNode(content) ?: return null
                val target = classifyMarkdownLinkUrl(destination) as? MarkdownClassifiedLinkTarget.Workspace ?: return null
                references += MarkdownMediaReference(target.path, child.linkLabel(content), isLink = true)
            }
            else -> return null
        }
    }
    return references.takeIf { it.isNotEmpty() }
}

private fun ASTNode.linkLabel(content: String): String? =
    findChildOfType(MarkdownElementTypes.LINK_TEXT)
        ?.getUnescapedTextInNode(content)
        ?.removePrefix("[")
        ?.removeSuffix("]")
        ?.trim()
        ?.takeIf(String::isNotEmpty)

/** 块级媒体卡片组：每个引用一张卡片，纵向排列。 */
@Composable
internal fun MarkdownMediaBlock(references: List<MarkdownMediaReference>, modifier: Modifier = Modifier) {
    val slot = LocalMarkdownMediaSlot.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        references.forEach { reference ->
            slot.MediaReference(path = reference.path, alt = reference.label, asLink = reference.isLink)
        }
    }
}

/**
 * 媒体围栏块：```gallery 排成矩阵，```carousel 显示为内嵌查看器；可视项不足两个时按默认单列渲染。
 * 音频与非媒体文件不进入矩阵或查看器，在块下方按现有卡片逐个渲染。
 */
@Composable
internal fun MarkdownMediaGroupBlock(group: MarkdownMediaGroup, modifier: Modifier = Modifier) {
    val slot = LocalMarkdownMediaSlot.current
    if (group.rendersAsColumn) {
        val references = group.items + group.trailing
        if (references.isNotEmpty()) MarkdownMediaBlock(references, modifier)
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (group.layout) {
            MarkdownMediaGroupLayout.GALLERY -> slot.MediaGallery(group.items)
            MarkdownMediaGroupLayout.CAROUSEL -> slot.MediaCarousel(group.items)
        }
        group.trailing.forEach { reference ->
            slot.MediaReference(path = reference.path, alt = reference.label, asLink = reference.isLink)
        }
    }
}

/** 占位画笔：工作区目标报告较大的固有尺寸，使渲染库把它提升为块级元素并交给 image 组件绘制卡片。 */
internal object WorkspaceMediaMarkerPainter : Painter() {
    override val intrinsicSize: Size = Size(1024f, 1024f)
    override fun DrawScope.onDraw() = Unit
}

/**
 * Markdown 图片加载：https、data:image 与旧生图路径沿用 Coil；工作区目标交给卡片；其它 scheme 不加载且不占位。
 */
internal object InfinityMarkdownImageTransformer : ImageTransformer {
    @Composable
    override fun transform(link: String): ImageData? {
        val roots = rememberLegacyGeneratedRoots()
        return when (classifyMarkdownImageUrl(link, roots)) {
            is MarkdownClassifiedImageTarget.Remote, is MarkdownClassifiedImageTarget.LegacyGenerated ->
                Coil3ImageTransformerImpl.transform(link)
            is MarkdownClassifiedImageTarget.Workspace ->
                ImageData(painter = WorkspaceMediaMarkerPainter, contentDescription = null)
            MarkdownClassifiedImageTarget.Blocked -> null
        }
    }

    @Composable
    override fun intrinsicSize(painter: Painter): Size =
        if (painter === WorkspaceMediaMarkerPainter) painter.intrinsicSize else Coil3ImageTransformerImpl.intrinsicSize(painter)

    override fun placeholderConfig(
        link: String,
        density: Density,
        containerSize: Size,
        imageWidth: ImageWidth,
        imageSize: Size,
        imageSizeChanged: ((link: String, Size) -> Unit)?,
    ): PlaceholderConfig {
        // 被拦截的目标不加载，也不在行内留出空白。
        if (isBlockedImageTarget(link)) return PlaceholderConfig(Size(0f, 0f), PlaceholderVerticalAlign.Bottom)
        return Coil3ImageTransformerImpl.placeholderConfig(link, density, containerSize, imageWidth, imageSize, imageSizeChanged)
    }

    private fun isBlockedImageTarget(link: String): Boolean =
        // 旧生图路径以 `/` 开头，不会被判为拦截；此处无需应用目录。
        classifyMarkdownImageUrl(link, emptyList()) == MarkdownClassifiedImageTarget.Blocked
}

@Composable
internal fun rememberLegacyGeneratedRoots(): List<String> =
    LocalMarkdownMediaSlot.current.rememberLegacyGeneratedRoots()

/** 正文内工作区链接的点击交给 [onWorkspaceLink]，其它链接交回原处理器，行为不变。 */
internal class WorkspaceLinkUriHandler(
    private val delegate: UriHandler,
    private val onWorkspaceLink: (String) -> Unit,
) : UriHandler {
    override fun openUri(uri: String) {
        when (val target = classifyMarkdownLinkUrl(uri)) {
            is MarkdownClassifiedLinkTarget.Workspace -> onWorkspaceLink(target.path)
            MarkdownClassifiedLinkTarget.External -> delegate.openUri(uri)
        }
    }
}
