package com.promenar.infinity.platform

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.io.InterruptedIOException
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock

/** 宿主持有当前 Activity；销毁或取消选择返回空结果，不启动额外服务。 */
class AndroidPlatformUiActions(
    private val activity: ComponentActivity,
    private val clipboardLabel: String = "Infinity",
) : PlatformUiActions {
    private val main = Handler(Looper.getMainLooper())
    private val pickerLock = ReentrantLock()
    private val clipboard get() = activity.getSystemService(ClipboardManager::class.java)

    override fun copyToClipboard(text: String) {
        clipboard?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, text))
    }

    override fun readClipboardText(): String? = clipboard?.primaryClip?.let {
        if (it.itemCount > 0) it.getItemAt(0).coerceToText(activity)?.toString() else null
    }

    private fun launch(intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (_: android.content.ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    override fun openExternalUrl(url: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    override fun revealInFileManager(path: String): Boolean = try {
        val uri = if (path.startsWith("content:")) {
            Uri.parse(path)
        } else {
            FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", File(path))
        }
        launch(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "resource/folder")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    } catch (_: IllegalArgumentException) {
        false
    }

    override fun shareText(text: String, title: String?): Boolean = launch(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
                .putExtra(Intent.EXTRA_SUBJECT, title),
            title,
        ),
    )

    override fun pickFiles(mimeTypes: List<String>, allowMultiple: Boolean): List<PickedFile> {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mimeTypes.singleOrNull() ?: "*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        if (mimeTypes.size > 1) intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
        val result = awaitResult(intent) ?: return emptyList()
        val data = result.data ?: return emptyList()
        val uris = buildList {
            data.data?.let(::add)
            data.clipData?.let { clip -> for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri) }
        }.distinct().let { if (allowMultiple) it else it.take(1) }
        return uris.map { uri -> persistPermission(uri, data.flags); describe(uri) }
    }

    override fun pickDirectory(initialPath: String?): String? {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        initialPath?.takeIf { it.startsWith("content:") }?.let {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(it))
        }
        val data = awaitResult(intent)?.data ?: return null
        val uri = data.data ?: return null
        persistPermission(uri, data.flags)
        return uri.toString()
    }

    override fun saveFile(suggestedName: String, mimeType: String?): String? {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mimeType ?: MimeTypes.fromFileName(suggestedName) ?: "application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE, File(suggestedName).name)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        val data = awaitResult(intent)?.data ?: return null
        val uri = data.data ?: return null
        persistPermission(uri, data.flags)
        return uri.toString()
    }

    private fun persistPermission(uri: Uri, flags: Int) {
        val granted = flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try {
            activity.contentResolver.takePersistableUriPermission(uri, granted)
        } catch (_: SecurityException) {
        }
    }

    private fun describe(uri: Uri): PickedFile {
        var name = uri.lastPathSegment.orEmpty()
        var size: Long? = null
        activity.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameColumn >= 0 && !cursor.isNull(nameColumn)) name = cursor.getString(nameColumn)
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn).takeIf { it >= 0 }
            }
        }
        return PickedFile(uri.toString(), name, activity.contentResolver.getType(uri), size)
    }

    private fun awaitResult(intent: Intent): ActivityResult? {
        check(Looper.myLooper() != Looper.getMainLooper()) { "同步文件选择必须从 IO 线程调用" }
        try {
            pickerLock.lockInterruptibly()
        } catch (failure: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("等待文件选择已中断").apply { initCause(failure) }
        }
        return try {
            awaitResultLocked(intent)
        } finally {
            pickerLock.unlock()
        }
    }

    private fun awaitResultLocked(intent: Intent): ActivityResult? {
        val result = CompletableFuture<ActivityResult?>()
        val finished = AtomicBoolean(false)
        var launcher: ActivityResultLauncher<Intent>? = null
        val observer = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                result.complete(null)
            }
        }
        main.post {
            if (finished.get() || activity.isDestroyed || activity.isFinishing) {
                result.complete(null)
            } else {
                try {
                    activity.lifecycle.addObserver(observer)
                    launcher = activity.activityResultRegistry.register(
                        "infinity-platform-${UUID.randomUUID()}",
                        ActivityResultContracts.StartActivityForResult(),
                    ) { response -> result.complete(response.takeIf { it.resultCode == Activity.RESULT_OK }) }
                    launcher?.launch(intent)
                } catch (failure: Exception) {
                    result.completeExceptionally(failure)
                }
            }
        }
        return try {
            result.get()
        } catch (failure: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("文件选择已中断").apply { initCause(failure) }
        } catch (failure: ExecutionException) {
            val cause = failure.cause
            if (cause is android.content.ActivityNotFoundException) null
            else throw IllegalStateException("无法打开系统文件选择器", cause)
        } finally {
            finished.set(true)
            main.post {
                launcher?.unregister()
                activity.lifecycle.removeObserver(observer)
            }
        }
    }
}
