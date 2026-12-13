package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

private object DesktopSensitiveClipboard {
    private val scheduler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "infinity-sensitive-clipboard-clear").apply { isDaemon = true }
    }
    private val lock = Any()
    private var pendingClear: ScheduledFuture<*>? = null

    fun copy(value: CharArray) {
        val text = String(value)
        val digest = sha256(text)
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            clipboard.setContents(StringSelection(text), null)
            synchronized(lock) {
                pendingClear?.cancel(false)
                pendingClear = scheduler.schedule(
                    {
                        runCatching {
                            val current = clipboard.getData(DataFlavor.stringFlavor) as? String ?: return@runCatching
                            if (sha256(current).contentEquals(digest)) {
                                clipboard.setContents(StringSelection(""), null)
                            }
                        }
                    },
                    SENSITIVE_CLIPBOARD_CLEAR_DELAY_MILLIS,
                    TimeUnit.MILLISECONDS,
                )
            }
        }
    }

    private fun sha256(text: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
}

@Composable
internal actual fun rememberSensitiveClipboardCopy(): (label: String, value: CharArray) -> Unit =
    remember {
        { _, value -> DesktopSensitiveClipboard.copy(value) }
    }

/** 桌面端依托当前已解锁的操作系统用户会话直接放行保密展示与复制。 */
@Composable
internal actual fun rememberSecretAuthenticator(): SecretAuthenticator =
    remember {
        SecretAuthenticator { _, onSuccess, _ -> onSuccess() }
    }
