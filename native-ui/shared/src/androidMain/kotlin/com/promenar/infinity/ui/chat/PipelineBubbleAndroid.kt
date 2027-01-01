package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.R
import com.promenar.infinity.data.local.db.recovery.LegacyAttachmentCodec
import com.promenar.infinity.data.local.db.recovery.LegacyAttachmentItem
import com.promenar.infinity.data.local.db.recovery.LegacyAttachmentOpenResult
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android 剪贴板复制兼容函数：保留供剧场页与知识库问答等既有 Android 调用方使用。
 */
fun copyToClipboard(context: android.content.Context, text: String) {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    val clip = android.content.ClipData.newPlainText("InfinityMessage", text)
    clipboard.setPrimaryClip(clip)
}

internal actual fun parseChatLegacyAttachments(payload: String?): List<ChatLegacyAttachmentItem> =
    LegacyAttachmentCodec.parse(payload).map { item ->
        ChatLegacyAttachmentItem(
            uri = item.uri,
            mimeType = item.mimeType,
            fileName = item.fileName,
            sizeBytes = item.sizeBytes,
            type = item.type,
            unreadableReason = item.unreadableReason,
        )
    }

@Composable
internal actual fun rememberChatLegacyAttachmentOpener(): (ChatLegacyAttachmentItem) -> Unit {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    return remember(context, noticeController, scope) {
        fun showUnreadableNotice() {
            val text = context.getString(R.string.chat_legacy_attachment_unreadable)
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.CHAT)
            } else {
                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            }
        }
        { item ->
            scope.launch {
                val legacy = LegacyAttachmentItem(
                    uri = item.uri,
                    mimeType = item.mimeType,
                    fileName = item.fileName,
                    sizeBytes = item.sizeBytes,
                    type = item.type,
                    unreadableReason = item.unreadableReason,
                )
                val result = withContext(Dispatchers.IO) { LegacyAttachmentCodec.open(context, legacy) }
                when (result) {
                    is LegacyAttachmentOpenResult.Ready -> runCatching { context.startActivity(result.intent) }
                        .onFailure { showUnreadableNotice() }
                    is LegacyAttachmentOpenResult.Unreadable -> showUnreadableNotice()
                }
            }
        }
    }
}

@Composable
internal actual fun rememberPlatformCommandOutputOpener(): ((messageId: String, callId: String) -> Unit)? {
    val navigation = com.promenar.infinity.ui.linux.LocalLinuxNavigation.current ?: return null
    return remember(navigation) {
        { messageId, callId -> navigation.openCommandOutput(messageId, callId) }
    }
}
