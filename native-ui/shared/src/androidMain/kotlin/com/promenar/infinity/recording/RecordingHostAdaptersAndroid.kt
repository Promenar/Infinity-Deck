package com.promenar.infinity.recording

import android.content.Context
import android.net.Uri
import com.promenar.infinity.recording.contracts.RecordingAttachmentHandle
import com.promenar.infinity.recording.contracts.RecordingAttachmentResolver
import java.io.FileNotFoundException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class AndroidRecordingAttachmentResolver(context: Context) : RecordingAttachmentResolver {
    private val appContext = context.applicationContext

    override suspend fun resolve(attachmentId: String): RecordingAttachmentHandle {
        var opened: RecordingAttachmentHandle? = null
        try {
            return withContext(Dispatchers.IO) {
                val uri = Uri.parse(attachmentId)
                val resolver = appContext.contentResolver
                val resolvedMimeType = resolver.getType(uri) ?: "application/octet-stream"
                val input = resolver.openInputStream(uri)
                    ?: throw FileNotFoundException("无法打开录音附件输入流")

                object : RecordingAttachmentHandle {
                    private val closed = AtomicBoolean(false)
                    override val mimeType: String = resolvedMimeType

                    override suspend fun read(destination: ByteArray, offset: Int, length: Int): Int {
                        require(offset >= 0 && offset <= destination.size &&
                            length >= 0 && length <= destination.size - offset
                        ) { "读取范围超出目标缓冲区边界" }
                        return withContext(Dispatchers.IO) {
                            // 将 InputStream 的 EOF（-1）转为 0，统一返回非负读取字节数。
                            input.read(destination, offset, length).coerceAtLeast(0)
                        }
                    }

                    override fun close() {
                        if (closed.compareAndSet(false, true)) {
                            input.close()
                        }
                    }
                }.also { opened = it }
            }
        } catch (cancelled: CancellationException) {
            // 协程在句柄交付前取消时，释放已经打开的输入流。
            withContext(NonCancellable + Dispatchers.IO) {
                runCatching { opened?.close() }.onFailure(cancelled::addSuppressed)
            }
            throw cancelled
        }
    }
}
