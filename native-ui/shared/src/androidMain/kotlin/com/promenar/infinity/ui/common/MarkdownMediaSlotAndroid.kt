package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import com.promenar.infinity.ui.media.WorkspaceMediaCarousel
import com.promenar.infinity.ui.media.WorkspaceMediaGallery
import com.promenar.infinity.ui.media.WorkspaceMediaReference
import com.promenar.infinity.ui.media.WorkspaceMediaViewer

/** Android 默认工作区媒体槽位，直接接入既有 `ui/media` 实现，保住 Android 调用零改动零回归。 */
private object AndroidMarkdownMediaSlot : MarkdownMediaSlot {
    @Composable
    override fun isWorkspaceMediaAvailable(): Boolean = LocalWorkspaceMedia.current != null

    @Composable
    override fun rememberLegacyGeneratedRoots(): List<String> {
        val context = LocalContext.current
        return remember(context) { legacyGeneratedImageRoots(runCatching { context.filesDir }.getOrNull()) }
    }

    @Composable
    override fun MediaReference(path: String, alt: String?, asLink: Boolean, modifier: Modifier) {
        WorkspaceMediaReference(path = path, modifier = modifier, alt = alt, asLink = asLink)
    }

    @Composable
    override fun MediaGallery(items: List<MarkdownMediaReference>, modifier: Modifier) {
        WorkspaceMediaGallery(items = items, modifier = modifier)
    }

    @Composable
    override fun MediaCarousel(items: List<MarkdownMediaReference>, modifier: Modifier) {
        WorkspaceMediaCarousel(items = items, modifier = modifier)
    }

    @Composable
    override fun MediaViewer(path: String, onDismiss: () -> Unit) {
        WorkspaceMediaViewer(path = path, onDismiss = onDismiss)
    }
}

internal actual fun defaultMarkdownMediaSlot(): MarkdownMediaSlot = AndroidMarkdownMediaSlot
