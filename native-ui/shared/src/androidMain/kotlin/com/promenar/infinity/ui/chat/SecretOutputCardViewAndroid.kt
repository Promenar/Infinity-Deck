package com.promenar.infinity.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.promenar.infinity.R
import java.nio.CharBuffer

/**
 * 复制保密值：剪贴板条目标记为敏感（系统不在复制提示与键盘建议里显示原文），
 * [CLEAR_DELAY_MILLIS] 后若剪贴板仍是这一条则清空。延时任务挂在主线程 Handler 上，离开页面后照常执行。
 */
internal object SensitiveClipboard {
    const val CLEAR_DELAY_MILLIS = SENSITIVE_CLIPBOARD_CLEAR_DELAY_MILLIS
    /** `ClipDescription.EXTRA_IS_SENSITIVE`（API 33 起的常量），低版本系统忽略该标记。 */
    private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var pendingClear: Runnable? = null

    /** 写入剪贴板；[value] 由调用方在返回后清零（系统在本调用内已复制出数据）。 */
    fun copy(context: Context, label: String, value: CharArray) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(label, CharBuffer.wrap(value))
        clip.description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, true) }
        clipboard.setPrimaryClip(clip)
        val stamp = clipboard.primaryClipDescription?.timestamp
        pendingClear?.let(handler::removeCallbacks)
        val clear = Runnable {
            pendingClear = null
            val current = clipboard.primaryClipDescription
            if (shouldClearSensitiveClip(current != null, current?.label, current?.timestamp, label, stamp)) {
                clipboard.clearPrimaryClip()
            }
        }
        pendingClear = clear
        handler.postDelayed(clear, CLEAR_DELAY_MILLIS)
    }
}

@Composable
internal actual fun rememberSensitiveClipboardCopy(): (label: String, value: CharArray) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { label, value -> SensitiveClipboard.copy(context, label, value) }
    }
}

/** 框架 BiometricPrompt：强生物识别或锁屏凭据（PIN、图案、密码）任一通过即可。 */
@Composable
internal actual fun rememberSecretAuthenticator(): SecretAuthenticator {
    val context = LocalContext.current
    val title = stringResource(R.string.secret_output_auth_title)
    val unavailable = stringResource(R.string.secret_output_auth_unavailable)
    return remember(context, title, unavailable) {
        SecretAuthenticator { subtitle, onSuccess, onError ->
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val manager = context.getSystemService(BiometricManager::class.java)
            if (manager?.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
                onError(unavailable)
                return@SecretAuthenticator
            }
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)
                .build()
            prompt.authenticate(
                CancellationSignal(),
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            return
                        }
                        onError(errString?.toString() ?: unavailable)
                    }
                },
            )
        }
    }
}
