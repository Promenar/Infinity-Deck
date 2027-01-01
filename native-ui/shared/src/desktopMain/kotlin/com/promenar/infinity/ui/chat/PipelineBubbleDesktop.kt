package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_legacy_attachment_unreadable
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.jetbrains.compose.resources.stringResource

private const val MAX_LEGACY_ATTACHMENT_BYTES = 16L * 1024L * 1024L
private const val MAX_LEGACY_PAYLOAD_CHARS = 24 * 1024 * 1024
private const val MAX_LEGACY_ATTACHMENT_ITEMS = 32
private val LEGACY_ATTACHMENT_TYPES = setOf("IMAGE", "VIDEO", "AUDIO", "DOCUMENT")
private val LEGACY_JSON = Json { ignoreUnknownKeys = true; coerceInputValues = true }

@Serializable
private data class DesktopLegacyAttachmentRaw(
    val uri: String,
    val mimeType: String,
    val fileName: String = "",
    val sizeBytes: Long = 0,
    val type: String = "IMAGE",
)

private fun desktopMimeForType(type: String): String = when (type) {
    "IMAGE" -> "image/*"
    "VIDEO" -> "video/*"
    "AUDIO" -> "audio/*"
    else -> "application/octet-stream"
}

private fun desktopUriScheme(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.startsWith("data:", ignoreCase = true)) return "data"
    return runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull()
}

internal actual fun parseChatLegacyAttachments(payload: String?): List<ChatLegacyAttachmentItem> {
    if (payload.isNullOrBlank()) return emptyList()
    if (payload.length > MAX_LEGACY_PAYLOAD_CHARS) {
        return listOf(
            ChatLegacyAttachmentItem("", "application/octet-stream", "历史附件清单", 0, "DOCUMENT", "附件清单超过安全上限"),
        )
    }
    val elements = runCatching { Json.parseToJsonElement(payload).jsonArray }.getOrElse {
        return listOf(
            ChatLegacyAttachmentItem("", "application/octet-stream", "历史附件", 0, "DOCUMENT", "附件记录已损坏"),
        )
    }
    if (elements.size > MAX_LEGACY_ATTACHMENT_ITEMS) {
        return listOf(
            ChatLegacyAttachmentItem("", "application/octet-stream", "历史附件清单", 0, "DOCUMENT", "附件数量超过安全上限"),
        )
    }
    return elements.mapIndexed { index, element ->
        runCatching { LEGACY_JSON.decodeFromJsonElement(DesktopLegacyAttachmentRaw.serializer(), element) }.fold(
            onSuccess = { raw ->
                val normalizedType = raw.type.uppercase()
                val mime = raw.mimeType.ifBlank { desktopMimeForType(normalizedType) }
                val name = raw.fileName.ifBlank { "历史附件 ${index + 1}" }
                val scheme = desktopUriScheme(raw.uri)
                val reason = when {
                    normalizedType !in LEGACY_ATTACHMENT_TYPES -> "未知的历史附件类型"
                    raw.uri.isBlank() -> "附件地址为空"
                    raw.sizeBytes < 0 || raw.sizeBytes > MAX_LEGACY_ATTACHMENT_BYTES -> "附件大小超过安全上限"
                    scheme !in setOf("data", "file", null) -> "不支持的附件地址"
                    else -> null
                }
                ChatLegacyAttachmentItem(raw.uri, mime, name, raw.sizeBytes, normalizedType, reason)
            },
            onFailure = {
                ChatLegacyAttachmentItem("", "application/octet-stream", "历史附件 ${index + 1}", 0, "DOCUMENT", "附件记录已损坏")
            },
        )
    }
}

@Composable
internal actual fun rememberChatLegacyAttachmentOpener(): (ChatLegacyAttachmentItem) -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val notice = LocalInfinityNoticeController.current
    val unreadableText = stringResource(Res.string.chat_legacy_attachment_unreadable)
    val scope = rememberCoroutineScope()
    return remember(uiActions, notice, unreadableText, scope) {
        { item ->
            scope.launch {
                val opened = withContext(Dispatchers.IO) {
                    if (item.unreadableReason != null) return@withContext false
                    runCatching {
                        val targetFile = materializeDesktopLegacyAttachment(item) ?: return@runCatching false
                        uiActions.revealInFileManager(targetFile.absolutePath)
                    }.getOrDefault(false)
                }
                if (!opened) {
                    notice?.show(InfinityNoticeSeverity.ERROR, unreadableText, source = InfinityNoticeSource.CHAT)
                }
            }
        }
    }
}

private fun materializeDesktopLegacyAttachment(item: ChatLegacyAttachmentItem): File? {
    val raw = item.uri.trim()
    val scheme = desktopUriScheme(raw)
    return when (scheme) {
        "data" -> {
            val comma = raw.indexOf(',')
            if (comma <= 5 || !raw.substring(5, comma).contains(";base64", ignoreCase = true)) return null
            val encoded = raw.substring(comma + 1)
            if (encoded.length > ((MAX_LEGACY_ATTACHMENT_BYTES + 2) / 3 * 4 + 16).toInt()) return null
            val bytes = Base64.getMimeDecoder().decode(encoded)
            if (bytes.size.toLong() > MAX_LEGACY_ATTACHMENT_BYTES) return null
            val dir = File(System.getProperty("java.io.tmpdir"), "infinity-legacy-attachment-preview").apply { mkdirs() }
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            val ext = item.fileName.substringAfterLast('.', "bin").takeIf { it.matches(Regex("[A-Za-z0-9]{1,10}")) } ?: "bin"
            val output = File(dir, "$digest.$ext")
            if (!output.exists()) output.writeBytes(bytes)
            output
        }
        "file" -> resolveDesktopChatFile(raw)?.takeIf { it.isFile && it.length() <= MAX_LEGACY_ATTACHMENT_BYTES }
        null -> File(raw).takeIf { it.isFile && it.length() <= MAX_LEGACY_ATTACHMENT_BYTES }
        else -> null
    }
}

@Composable
internal actual fun rememberPlatformCommandOutputOpener(): ((messageId: String, callId: String) -> Unit)? = null
