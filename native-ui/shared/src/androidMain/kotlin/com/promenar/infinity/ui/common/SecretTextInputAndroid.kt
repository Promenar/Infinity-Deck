package com.promenar.infinity.ui.common

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * 密钥输入向输入法声明的类型：普通文本并关闭候选词。不得带任何密码变体——ColorOS 对
 * 可见密码变体同样强制切换系统安全键盘（实测 com.oplus.securitykeyboard）。
 */
internal const val SECRET_INPUT_TYPE = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

internal fun secretImeOptions(imeOptions: Int): Int = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun SecretTextInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            val secretRequest = PlatformTextInputMethodRequest { outAttributes ->
                request.createInputConnection(outAttributes).also {
                    outAttributes.inputType = SECRET_INPUT_TYPE
                    outAttributes.imeOptions = secretImeOptions(outAttributes.imeOptions)
                }
            }
            nextHandler.startInputMethod(secretRequest)
        },
        content = content,
    )
}
