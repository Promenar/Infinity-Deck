package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.promenar.infinity.ui.common.motion.PlatformRuntimeShader
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeShaderBuilder

// 桌面窗口生命周期由宿主统一管理，Android 系统栏、窗口遮罩与亮屏标记不在桌面创建副作用。
@Composable actual fun PlatformSystemBarEffect(darkTheme: Boolean) = Unit
@Composable actual fun PlatformDialogWindowEffect(dimAmount: Float, fullscreen: Boolean) = Unit
@Composable actual fun PlatformKeepScreenOnEffect(enabled: Boolean) = Unit

class DesktopPlatformHaptics : PlatformHaptics { override fun perform(kind: PlatformHapticKind) = Unit }
actual fun Modifier.platformBlurEffect(radius: Dp): Modifier = if (radius.value > 0f) blur(radius) else this

/** 过渡桥仅绑定已核实的现有字段；后续公开内部效果 API 后可移除此处反射。 */
private val runtimeShaderBuilderField by lazy {
    PlatformRuntimeShader::class.java.getDeclaredField("builder").apply { isAccessible = true }
}
actual fun Modifier.platformRuntimeShaderEffect(shader: PlatformRuntimeShader, uniformName: String): Modifier {
    val builder = runtimeShaderBuilderField.get(shader) as RuntimeShaderBuilder
    return graphicsLayer {
        renderEffect = ImageFilter.makeRuntimeShader(builder, uniformName, null).asComposeRenderEffect()
    }
}
