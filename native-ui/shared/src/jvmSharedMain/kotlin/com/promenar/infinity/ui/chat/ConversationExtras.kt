package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import java.io.File

/** 由会话宿主注入。文件管理器只在当前会话作用域内提供草稿操作。 */
internal interface ConversationExtras {
    @Composable fun fileSource(item: FileItem): Modifier = Modifier
    @Composable fun composerTarget(): Modifier
    @Composable fun BindDrop(enabled: Boolean, workspace: File?, onDrop: (List<File>, File?) -> Boolean) = Unit
    @Composable fun Page(access: CanvasSessionAccess, page: CanvasInvocation)
    @Composable fun FilePreview(access: CanvasSessionAccess, item: ArtifactInvocation)
}

internal val LocalConversationExtras = staticCompositionLocalOf<ConversationExtras?> { null }
