package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.ui.common.motion.PlatformRuntimeShader

@Composable expect fun PlatformSystemBarEffect(darkTheme: Boolean)
@Composable expect fun PlatformDialogWindowEffect(dimAmount: Float = 0.5f, fullscreen: Boolean = false)
expect fun platformFullscreenDialogProperties(contentTransition: Boolean = false): DialogProperties
expect fun platformConfirmDialogProperties(usePlatformDefaultWidth: Boolean = false): DialogProperties
@Composable expect fun PlatformKeepScreenOnEffect(enabled: Boolean)

enum class PlatformHapticKind { Tap, Confirm, Reject, Segment, LongPress, Success, Warning, Error }
interface PlatformHaptics { fun perform(kind: PlatformHapticKind) }
object NoopPlatformHaptics : PlatformHaptics { override fun perform(kind: PlatformHapticKind) = Unit }
val LocalPlatformHaptics = staticCompositionLocalOf<PlatformHaptics> { NoopPlatformHaptics }

expect fun Modifier.platformBlurEffect(radius: Dp): Modifier
expect fun Modifier.platformRuntimeShaderEffect(shader: PlatformRuntimeShader, uniformName: String = "composable"): Modifier
