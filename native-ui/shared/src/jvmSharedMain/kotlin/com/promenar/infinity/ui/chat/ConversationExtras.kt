package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import java.io.File

/** 只由桌面会话注入。普通文件管理、移动端和生成中的步骤继续使用原组件。 */
internal interface ConversationExtras {
    @Composable fun fileSource(item: FileItem): Modifier
    @Composable fun composerTarget(): Modifier
    @Composable fun BindDrop(enabled: Boolean, workspace: File?, onDrop: (List<File>, File?) -> Boolean)
    @Composable fun Page(access: CanvasSessionAccess, page: CanvasInvocation)
    @Composable fun FilePreview(access: CanvasSessionAccess, item: ArtifactInvocation)
}

internal val LocalConversationExtras = staticCompositionLocalOf<ConversationExtras?> { null }
