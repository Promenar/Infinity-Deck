package com.promenar.infinity.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.promenar.infinity.ui.common.motion.PlatformRuntimeShader

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.takeIf { it !== this }?.findActivity()
    else -> null
}

@Composable
actual fun PlatformSystemBarEffect(darkTheme: Boolean) {
    val view = LocalView.current
    // 全屏对话框有独立窗口，只修改当前窗口的系统栏外观。
    val window = (view.parent as? DialogWindowProvider)?.window ?: view.context.findActivity()?.window ?: return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val previousStatus = controller.isAppearanceLightStatusBars
        val previousNavigation = controller.isAppearanceLightNavigationBars
        onDispose {
            controller.isAppearanceLightStatusBars = previousStatus
            controller.isAppearanceLightNavigationBars = previousNavigation
        }
    }
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}

@Composable
actual fun PlatformDialogWindowEffect(dimAmount: Float, fullscreen: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(window, dimAmount, fullscreen) {
        val previous = WindowManager.LayoutParams().apply { copyFrom(window.attributes) }
        window.attributes = WindowManager.LayoutParams().apply {
            copyFrom(previous)
            this.dimAmount = dimAmount.coerceIn(0f, 1f)
            flags = flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            if (fullscreen) {
                width = WindowManager.LayoutParams.MATCH_PARENT
                height = WindowManager.LayoutParams.MATCH_PARENT
            }
        }
        onDispose { window.attributes = previous }
    }
}

actual fun platformFullscreenDialogProperties(contentTransition: Boolean): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

actual fun platformConfirmDialogProperties(usePlatformDefaultWidth: Boolean): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = usePlatformDefaultWidth)

@Composable
actual fun PlatformKeepScreenOnEffect(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val previous = view.keepScreenOn
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = previous }
    }
}

class AndroidPlatformHaptics(private val view: View) : PlatformHaptics {
    override fun perform(kind: PlatformHapticKind) {
        val feedback = when (kind) {
            PlatformHapticKind.Tap -> HapticFeedbackConstants.KEYBOARD_TAP
            PlatformHapticKind.Confirm, PlatformHapticKind.Success -> HapticFeedbackConstants.CONFIRM
            PlatformHapticKind.Reject, PlatformHapticKind.Warning, PlatformHapticKind.Error -> HapticFeedbackConstants.REJECT
            PlatformHapticKind.Segment -> HapticFeedbackConstants.CLOCK_TICK
            PlatformHapticKind.LongPress -> HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(feedback)
    }
}

actual fun Modifier.platformBlurEffect(radius: Dp): Modifier = if (radius.value > 0f) blur(radius) else this

actual fun Modifier.platformRuntimeShaderEffect(shader: PlatformRuntimeShader, uniformName: String): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    // ShaderBrush 的公开工厂返回原 RuntimeShader，无需越过封装读取私有字段。
    val native = shader.toComposeShaderBrush().createShader(Size.Zero) as? RuntimeShader ?: return this
    return graphicsLayer { renderEffect = RenderEffect.createRuntimeShaderEffect(native, uniformName).asComposeRenderEffect() }
}
