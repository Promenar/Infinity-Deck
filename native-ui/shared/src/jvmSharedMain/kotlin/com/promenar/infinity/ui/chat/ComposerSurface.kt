package com.promenar.infinity.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.promenar.infinity.ui.common.BackdropSource
import com.promenar.infinity.ui.common.FrostedBackdrop
import com.promenar.infinity.ui.common.backdropSource
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.breath
import com.promenar.infinity.ui.common.motion.evenBlink
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.motion.slowBlink
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

/** 毛玻璃材质下外圈光效的强度系数：沿用所选流光样式，但减弱。 */
internal const val FrostedGlowScale = 0.6f

/** 毛玻璃浮岛的背景来源：会话列表把自己录进图层，浮岛在自身范围内模糊后垫在底下。 */
internal typealias ComposerBackdrop = BackdropSource

/** 当前浮岛可用的背景来源；没有提供时毛玻璃只叠半透明色，不模糊。 */
internal val LocalComposerBackdrop = staticCompositionLocalOf<ComposerBackdrop?> { null }

/** 只在毛玻璃材质下创建背景来源；静态预览不录制图层。 */
@Composable
internal fun rememberComposerBackdrop(surface: ComposerSurfaceStyle): ComposerBackdrop? =
    rememberBackdropSource(enabled = surface == ComposerSurfaceStyle.FROSTED)

/** 挂在浮岛背后的内容（会话列表）上；[backdrop] 为 null 时不做任何事，环境光材质没有额外开销。 */
internal fun Modifier.composerBackdropSource(backdrop: ComposerBackdrop?): Modifier = backdropSource(backdrop)

/**
 * 浮岛表面层：铺在浮岛内容最底下、已被浮岛形状裁剪。
 * 熏黑透视玻璃先画实时模糊背景与熏黑半透明遮罩，再叠加从点阵屏漫开的内部阶段光散射；
 * 环境光材质不模糊背景，仅画内部柔光。空闲时两种材质都不画额外柔光，纯装饰不进入无障碍树。
 */
@Composable
internal fun ComposerIslandSurface(state: ComposerGlowState, modifier: Modifier = Modifier) {
    when (LocalInfinityMotionStyles.current.surface) {
        ComposerSurfaceStyle.FROSTED -> {
            val tint = composerIslandMaterial().frostedTint ?: Color.Transparent
            Box(modifier.clearAndSetSemantics {}) {
                FrostedBackdrop(
                    source = LocalComposerBackdrop.current,
                    tint = tint,
                    modifier = Modifier.matchParentSize(),
                )
                AmbientWash(state, frosted = true, modifier = Modifier.matchParentSize())
            }
        }
        ComposerSurfaceStyle.AMBIENT -> AmbientWash(state, frosted = false, modifier = modifier.clearAndSetSemantics {})
    }
}

/**
 * 环境光柔光的中心（像素）：运行坞点阵屏在显示时取它的中心 [scopeCenter]；没有点阵屏时取输入行右侧
 * （距右缘 [ComposerWashFallbackEndDp]，距底边 [ComposerInputRowCenterDp]），中心不高于浮岛 30% 高度。
 */
internal fun composerWashAnchor(scopeCenter: Offset, width: Float, height: Float, dp: Float): Offset {
    if (scopeCenter.isSpecified) return Offset(scopeCenter.x.coerceIn(0f, width), scopeCenter.y.coerceIn(0f, height))
    val x = (width - ComposerWashFallbackEndDp * dp).coerceAtLeast(width * 0.5f)
    val y = (height - ComposerInputRowCenterDp * dp).coerceAtLeast(height * 0.3f)
    return Offset(x, y)
}

/** 没有运行坞点阵屏时，环境光柔光中心距浮岛右缘的距离。 */
internal const val ComposerWashFallbackEndDp = 90f

/** 各阶段柔光的颜色序号（0 主色、1 第三色、2 审批警示色）与亮度 0..1。 */
internal fun washLevel(phase: GenerationMotionPhase, t: Float, act: Float): Float = when (phase) {
    GenerationMotionPhase.WAIT -> 0.35f + 0.35f * breath(t, 3.2f)
    GenerationMotionPhase.STREAM -> 0.55f + 0.45f * act
    GenerationMotionPhase.TOOL -> 0.5f + 0.4f * breath(t, 1.2f)
    GenerationMotionPhase.APPROVAL -> 0.35f + 0.6f * slowBlink(t)
    GenerationMotionPhase.RETRY -> 0.15f + 0.3f * evenBlink(t)
}

internal fun washColorIndex(phase: GenerationMotionPhase): Int = when (phase) {
    GenerationMotionPhase.TOOL -> 1
    GenerationMotionPhase.APPROVAL -> 2
    else -> 0
}

@Composable
private fun AmbientWash(state: ComposerGlowState, frosted: Boolean, modifier: Modifier) {
    val palette = rememberMotionPalette()
    val motion = LocalGenerationMotion.current
    val domain = MaterialTheme.infinityDomainColors
    val errorColor = domain.signalDown
    val peak = if (palette.dark) 0.38f else 0.24f
    Spacer(modifier.composerAmbientWash(state, frosted, palette, motion, errorColor, peak))
}

internal expect fun Modifier.composerAmbientWash(
    state: ComposerGlowState,
    frosted: Boolean,
    palette: MotionPalette,
    motion: GenerationMotion,
    errorColor: Color,
    peak: Float,
): Modifier
