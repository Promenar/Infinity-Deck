package com.promenar.infinity.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.ClassicSurfaces
import com.promenar.infinity.ui.theme.DeckSurfaces
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.ui.common.motion.createFrostedRenderEffect
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.abs
import kotlin.math.roundToInt

/** 毛玻璃背景模糊半径；饱和度略微提高，模糊后的正文颜色不发灰。 */
private val FrostedBlurRadius = 20.dp
private const val FrostedSaturation = 1.4f

/**
 * 毛玻璃的背景来源：被遮住的内容（会话列表、设置页正文）把自己录进 [layer] 再照常画出，
 * 毛玻璃表面在自身范围内把同一份内容模糊后垫在底下。内容每次重画后 [version] 加一，表面据此重录模糊层。
 */
@Stable
class BackdropSource internal constructor(internal val layer: GraphicsLayer) {
    /** 内容在根坐标中的左上角。 */
    internal var origin by mutableStateOf(Offset.Zero)
    internal var version by mutableIntStateOf(0)
    /** 背景来源后面的底色；未指定时用页面背景色。 */
    var background: Color = Color.Unspecified
}

/** 创建背景来源；[enabled] 为 false 或静态预览时返回 null，毛玻璃退化为半透明底色。 */
@Composable
fun rememberBackdropSource(enabled: Boolean = true): BackdropSource? {
    if (!enabled || LocalInspectionMode.current) return null
    val layer = rememberGraphicsLayer()
    return remember(layer) { BackdropSource(layer) }
}

/**
 * 挂在毛玻璃背后的内容上：内容先录进背景来源的图层再原样画出，不多画一遍内容本身。
 * [source] 为 null 时不做任何事。
 */
fun Modifier.backdropSource(source: BackdropSource?): Modifier =
    if (source == null) {
        this
    } else {
        this
            .onGloballyPositioned { source.origin = it.positionInRoot() }
            .drawWithContent {
                source.layer.record { this@drawWithContent.drawContent() }
                drawLayer(source.layer)
                // 只写不读：内容的绘制不订阅这个计数，不会因毛玻璃重画而反过来重画内容。
                Snapshot.withoutReadObservation { source.version++ }
            }
    }

internal class FrostedBlurRecordCache {
    var recorded = false
        private set
    var sourceVersion = -1
        private set
    var width = -1
        private set
    var height = -1
        private set
    var dx = Float.NaN
        private set
    var dy = Float.NaN
        private set
    var margin = -1
        private set
    var effectRadiusPx = Float.NaN
        private set

    /**
     * 判定模糊图层是否需要重新录制：
     * 仅当源内容版本、目标尺寸、相对位移 (dx, dy) 或模糊半径真正改变时返回 true；
     * NavHost 页面整体推入/弹出平移期间，source 与 target 的相对位移保持不变，直接复用模糊缓存，避免逐帧重模糊尖峰。
     */
    fun needsRecord(
        sourceVersion: Int,
        width: Int,
        height: Int,
        dx: Float,
        dy: Float,
        margin: Int,
        effectRadiusPx: Float,
    ): Boolean {
        if (!recorded) return true
        if (this.sourceVersion != sourceVersion) return true
        if (this.width != width || this.height != height || this.margin != margin) return true
        if (this.effectRadiusPx != effectRadiusPx) return true
        if (abs(this.dx - dx) > RELATIVE_OFFSET_EPSILON_PX) return true
        if (abs(this.dy - dy) > RELATIVE_OFFSET_EPSILON_PX) return true
        return false
    }

    fun markRecorded(
        sourceVersion: Int,
        width: Int,
        height: Int,
        dx: Float,
        dy: Float,
        margin: Int,
        effectRadiusPx: Float,
    ) {
        this.recorded = true
        this.sourceVersion = sourceVersion
        this.width = width
        this.height = height
        this.dx = dx
        this.dy = dy
        this.margin = margin
        this.effectRadiusPx = effectRadiusPx
    }

    companion object {
        /** 吸收整页同步平移时 `positionInRoot()` 浮点加减引入的极微舍入噪声（< 0.05px），同时保留真实相对位移重录。 */
        internal const val RELATIVE_OFFSET_EPSILON_PX = 0.05f
    }
}

/** 仅按相对位移阈值判定变化：页面整体水平滑入/滑出时抑制无意义的绘制失效与模糊重录。 */
internal val FrostedRelativeOffsetPolicy: SnapshotMutationPolicy<Offset> =
    object : SnapshotMutationPolicy<Offset> {
        override fun equivalent(a: Offset, b: Offset): Boolean =
            abs(a.x - b.x) <= FrostedBlurRecordCache.RELATIVE_OFFSET_EPSILON_PX &&
                abs(a.y - b.y) <= FrostedBlurRecordCache.RELATIVE_OFFSET_EPSILON_PX
    }

/**
 * 毛玻璃表面：先铺底色，再画 [source] 在本区域内的模糊内容，最后叠 [tint]。
 * 没有背景来源时只有底色与 [tint]。纯装饰，不进入无障碍树。
 */
@Composable
fun FrostedBackdrop(source: BackdropSource?, tint: Color, modifier: Modifier = Modifier) {
    val background = source?.background?.takeOrElse { MaterialTheme.colorScheme.background } ?: MaterialTheme.colorScheme.background
    val blurLayer = if (source != null) rememberGraphicsLayer() else null
    val selfOrigin = remember { mutableStateOf(Offset.Zero) }
    val relativeOrigin = remember(source) {
        derivedStateOf(FrostedRelativeOffsetPolicy) {
            if (source == null) Offset.Zero else source.origin - selfOrigin.value
        }
    }
    val blurCache = remember(source, blurLayer) { FrostedBlurRecordCache() }
    val density = LocalDensity.current
    val radiusPx = with(density) { FrostedBlurRadius.toPx() }
    val margin = radiusPx.roundToInt()
    // RenderEffect 仅依赖模糊半径与饱和度，移出 drawWithCache 并按 (roundToInt(radiusPx), saturation) 共享缓存，
    // 消除分栏展开/窗口缩放时 drawWithCache 尺寸失效引发的每帧 JNI/Skia 滤镜分配。
    val effect = if (source != null) {
        remember(margin) { frostedRenderEffect(radiusPx) }
    } else {
        null
    }
    Spacer(
        modifier
            .clearAndSetSemantics {}
            // 模糊层四周多录了一圈采样边，必须裁到自身范围，否则会在顶栏下方漏出一条暗带。
            .clipToBounds()
            .onGloballyPositioned { coordinates ->
                selfOrigin.value = coordinates.positionInRoot()
            }
            .drawWithCache {
                blurLayer?.renderEffect = effect
                blurLayer?.topLeft = IntOffset(-margin, -margin)
                onDrawBehind {
                    drawRect(background)
                    if (source != null && blurLayer != null) {
                        // 仅观察源版本与相对位移 (sourceOrigin - targetOrigin)：整页平移期间相对位移恒定，零重录模糊层。
                        val srcVer = source.version
                        val rel = relativeOrigin.value
                        val dx = rel.x + margin
                        val dy = rel.y + margin
                        val recW = size.width.roundToInt() + margin * 2
                        val recH = size.height.roundToInt() + margin * 2
                        if (
                            recW > 0 &&
                            recH > 0 &&
                            blurCache.needsRecord(
                                sourceVersion = srcVer,
                                width = recW,
                                height = recH,
                                dx = dx,
                                dy = dy,
                                margin = margin,
                                effectRadiusPx = radiusPx,
                            )
                        ) {
                            blurLayer.renderEffect = effect
                            blurLayer.topLeft = IntOffset(-margin, -margin)
                            // 四周多录一圈模糊半径，表面边缘也能采到外面的内容，不会发白。
                            blurLayer.record(size = IntSize(recW, recH)) {
                                translate(dx, dy) { drawLayer(source.layer) }
                            }
                            blurCache.markRecorded(
                                sourceVersion = srcVer,
                                width = recW,
                                height = recH,
                                dx = dx,
                                dy = dy,
                                margin = margin,
                                effectRadiusPx = radiusPx,
                            )
                        }
                        if (blurCache.recorded) {
                            drawLayer(blurLayer)
                        }
                    }
                    drawRect(tint)
                }
            },
    )
}

private data class FrostedRenderEffectKey(
    val radiusPx: Int,
    val saturation: Float,
)

/**
 * 轻量有界 [RenderEffect] 缓存：按 `(radiusPx.roundToInt(), saturation)` 复用不可变模糊着色效果，
 * 避免展开/缩放导致 `drawWithCache` 重建时逐帧分配 Android JNI / Skia 滤镜对象。
 */
internal class FrostedRenderEffectCache(
    private val maxEntries: Int = MAX_ENTRIES,
    private val factory: (radiusPx: Float, saturation: Float) -> RenderEffect = ::createFrostedRenderEffect,
) {
    private val entries = object : LinkedHashMap<FrostedRenderEffectKey, RenderEffect>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<FrostedRenderEffectKey, RenderEffect>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun getOrCreate(radiusPx: Float, saturation: Float): RenderEffect {
        val roundedRadius = radiusPx.roundToInt().coerceAtLeast(1)
        val key = FrostedRenderEffectKey(roundedRadius, saturation)
        entries[key]?.let { return it }
        return factory(radiusPx.coerceAtLeast(1f), saturation).also { created ->
            entries[key] = created
        }
    }

    @Synchronized
    internal fun size(): Int = entries.size

    companion object {
        private const val MAX_ENTRIES = 16
        internal val shared = FrostedRenderEffectCache()
    }
}

/** 背景模糊加轻度提饱和；跨平台委托 [createFrostedRenderEffect]（Android RenderEffect / Desktop Skia ImageFilter）并复用缓存。 */
private fun frostedRenderEffect(radiusPx: Float): RenderEffect =
    FrostedRenderEffectCache.shared.getOrCreate(radiusPx = radiusPx, saturation = FrostedSaturation)

/** 使用统一熏黑毛玻璃 / 环境光材质体系的界面角色。 */
enum class FrostedChromeRole {
    TOP_BAR,
    DOCKED_INSPECTOR,
    FLOATING_INSPECTOR,
    FLOATING_STRIP,
    FLOATING_DRAWER,
    PORTRAIT_DRAWER,
}

/**
 * 界面外框与顶栏的表面材质规格：
 * 在毛玻璃材质下提供熏黑（[DeckSurfaces.glassTint]）或冷白（[InfinityPureWhite]）半透遮罩、外描边、顶缘内高光与内嵌半透芯片；
 * 在环境光省电档下同步降级为熏黑实底（[DeckSurfaces.solidContainer]、芯片 [DeckSurfaces.solidChip]）。
 */
@Immutable
data class FrostedChromeMaterial(
    val container: Color,
    val frostedTint: Color?,
    val border: BorderStroke?,
    val topHighlight: Color?,
    val innerCard: Color,
    val innerCardBorder: BorderStroke?,
    val edgeDivider: Color,
    val isFrosted: Boolean,
)

/** 当前悬浮面板向下传递的外框材质；固定或全屏实底页面时为 null。 */
val LocalFrostedChromeMaterial = staticCompositionLocalOf<FrostedChromeMaterial?> { null }

/** 按角色与主题档位解析与输入浮岛视觉对齐的材质规格。 */
internal fun resolveFrostedChromeMaterial(
    role: FrostedChromeRole,
    scheme: ColorScheme,
    dark: Boolean,
    surface: ComposerSurfaceStyle,
    surfaces: DeckSurfaces = ClassicSurfaces,
): FrostedChromeMaterial {
    fun hairline(color: Color, alpha: Float, width: Dp = 1.dp) = BorderStroke(width, color.copy(alpha = alpha))

    if (role == FrostedChromeRole.DOCKED_INSPECTOR) {
        // 固定分栏底面无动态内容，无论毛玻璃或环境光档均走零模糊熏黑实底，视觉与浮岛和扩大抽屉无缝衔接且零模糊开销。
        return if (dark) {
            FrostedChromeMaterial(
                container = surfaces.solidContainer,
                frostedTint = null,
                border = hairline(InfinityPureWhite, 0.12f),
                topHighlight = InfinityPureWhite.copy(alpha = 0.14f),
                innerCard = surfaces.solidChip,
                innerCardBorder = hairline(InfinityPureWhite, 0.08f, 0.5.dp),
                edgeDivider = InfinityPureWhite.copy(alpha = 0.10f),
                isFrosted = false,
            )
        } else {
            FrostedChromeMaterial(
                container = scheme.surfaceContainerLowest,
                frostedTint = null,
                border = hairline(scheme.outlineVariant, 0.56f),
                topHighlight = null,
                innerCard = scheme.surfaceContainerLow,
                innerCardBorder = hairline(scheme.outlineVariant, 0.45f, 0.5.dp),
                edgeDivider = scheme.outlineVariant.copy(alpha = 0.50f),
                isFrosted = false,
            )
        }
    }

    if (surface == ComposerSurfaceStyle.FROSTED) {
        return when (role) {
            FrostedChromeRole.DOCKED_INSPECTOR -> error("unreachable")
            FrostedChromeRole.TOP_BAR -> if (dark) {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.glassTint.copy(alpha = 0.76f),
                    border = null,
                    topHighlight = null,
                    innerCard = InfinityPureWhite.copy(alpha = 0.07f),
                    innerCardBorder = hairline(InfinityPureWhite, 0.10f, 0.5.dp),
                    edgeDivider = InfinityPureWhite.copy(alpha = 0.10f),
                    isFrosted = true,
                )
            } else {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.lightGlassTint.copy(alpha = 0.78f),
                    border = null,
                    topHighlight = null,
                    innerCard = scheme.onSurface.copy(alpha = 0.05f),
                    innerCardBorder = hairline(scheme.outlineVariant, 0.42f, 0.5.dp),
                    edgeDivider = scheme.outlineVariant.copy(alpha = 0.45f),
                    isFrosted = true,
                )
            }

            FrostedChromeRole.FLOATING_INSPECTOR -> if (dark) {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.glassTint.copy(alpha = 0.78f),
                    border = hairline(InfinityPureWhite, 0.12f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.14f),
                    innerCard = InfinityPureWhite.copy(alpha = 0.07f),
                    innerCardBorder = hairline(InfinityPureWhite, 0.08f, 0.5.dp),
                    edgeDivider = InfinityPureWhite.copy(alpha = 0.10f),
                    isFrosted = true,
                )
            } else {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.lightGlassTint.copy(alpha = 0.78f),
                    border = hairline(scheme.outlineVariant, 0.45f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.92f),
                    innerCard = scheme.onSurface.copy(alpha = 0.05f),
                    innerCardBorder = hairline(scheme.outlineVariant, 0.42f, 0.5.dp),
                    edgeDivider = scheme.outlineVariant.copy(alpha = 0.45f),
                    isFrosted = true,
                )
            }

            FrostedChromeRole.FLOATING_STRIP -> if (dark) {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.glassTint.copy(alpha = 0.78f),
                    border = hairline(InfinityPureWhite, 0.12f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.14f),
                    innerCard = InfinityPureWhite.copy(alpha = 0.06f),
                    innerCardBorder = hairline(InfinityPureWhite, 0.08f, 0.5.dp),
                    edgeDivider = InfinityPureWhite.copy(alpha = 0.10f),
                    isFrosted = true,
                )
            } else {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.lightGlassTint.copy(alpha = 0.78f),
                    border = hairline(scheme.outlineVariant, 0.45f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.92f),
                    innerCard = scheme.onSurface.copy(alpha = 0.05f),
                    innerCardBorder = hairline(scheme.outlineVariant, 0.42f, 0.5.dp),
                    edgeDivider = scheme.outlineVariant.copy(alpha = 0.45f),
                    isFrosted = true,
                )
            }

            FrostedChromeRole.FLOATING_DRAWER -> if (dark) {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.glassTint.copy(alpha = 0.82f),
                    border = hairline(InfinityPureWhite, 0.12f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.10f),
                    innerCard = InfinityPureWhite.copy(alpha = 0.08f),
                    innerCardBorder = hairline(InfinityPureWhite, 0.09f, 0.5.dp),
                    edgeDivider = InfinityPureWhite.copy(alpha = 0.12f),
                    isFrosted = true,
                )
            } else {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.lightGlassTint.copy(alpha = 0.82f),
                    border = hairline(scheme.outlineVariant, 0.45f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.92f),
                    innerCard = scheme.onSurface.copy(alpha = 0.06f),
                    innerCardBorder = hairline(scheme.outlineVariant, 0.45f, 0.5.dp),
                    edgeDivider = scheme.outlineVariant.copy(alpha = 0.45f),
                    isFrosted = true,
                )
            }

            FrostedChromeRole.PORTRAIT_DRAWER -> if (dark) {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.glassTint.copy(alpha = 0.84f),
                    border = hairline(InfinityPureWhite, 0.12f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.15f),
                    innerCard = InfinityPureWhite.copy(alpha = 0.07f),
                    innerCardBorder = hairline(InfinityPureWhite, 0.08f, 0.5.dp),
                    edgeDivider = InfinityPureWhite.copy(alpha = 0.10f),
                    isFrosted = true,
                )
            } else {
                FrostedChromeMaterial(
                    container = Color.Transparent,
                    frostedTint = surfaces.lightGlassTint.copy(alpha = 0.84f),
                    border = hairline(scheme.outlineVariant, 0.48f),
                    topHighlight = InfinityPureWhite.copy(alpha = 0.92f),
                    innerCard = scheme.onSurface.copy(alpha = 0.05f),
                    innerCardBorder = hairline(scheme.outlineVariant, 0.42f, 0.5.dp),
                    edgeDivider = scheme.outlineVariant.copy(alpha = 0.45f),
                    isFrosted = true,
                )
            }
        }
    }

    val isHeader = role == FrostedChromeRole.TOP_BAR
    return if (dark) {
        FrostedChromeMaterial(
            container = surfaces.solidContainer,
            frostedTint = null,
            border = if (isHeader) null else hairline(InfinityPureWhite, 0.13f),
            topHighlight = if (isHeader) null else InfinityPureWhite.copy(alpha = 0.14f),
            innerCard = surfaces.solidChip,
            innerCardBorder = hairline(InfinityPureWhite, 0.08f, 0.5.dp),
            edgeDivider = InfinityPureWhite.copy(alpha = 0.12f),
            isFrosted = false,
        )
    } else {
        FrostedChromeMaterial(
            container = scheme.surfaceContainerLowest,
            frostedTint = null,
            border = if (isHeader) null else hairline(scheme.outlineVariant, 0.56f),
            topHighlight = null,
            innerCard = scheme.surfaceContainerLow,
            innerCardBorder = hairline(scheme.outlineVariant, 0.45f, 0.5.dp),
            edgeDivider = scheme.outlineVariant.copy(alpha = 0.50f),
            isFrosted = false,
        )
    }
}

@Composable
fun rememberFrostedChromeMaterial(role: FrostedChromeRole): FrostedChromeMaterial = resolveFrostedChromeMaterial(
    surfaces = LocalDeckSurfaces.current,
    role = role,
    scheme = MaterialTheme.colorScheme,
    dark = MaterialTheme.infinityDomainColors.isDark,
    surface = LocalInfinityMotionStyles.current.surface,
)

/**
 * 在容器最底层绘制实时模糊底 + 熏黑/冷白半透遮罩（或环境光实底），并叠加与输入浮岛同源的 1dp 顶缘镜面高光细边
 * （不向容器内部铺白色渐变，保持熏黑玻璃纯粹感）、单侧右缘亮边（用于贴屏幕左缘抽屉）与底缘分割细线。纯装饰不进入无障碍树。
 */
@Composable
fun FrostedChromeBackdropLayer(
    source: BackdropSource?,
    material: FrostedChromeMaterial,
    modifier: Modifier = Modifier,
    highlightHeight: Dp = 48.dp,
    cornerRadius: Dp = 0.dp,
    rightEdgeBorder: Boolean = false,
    bottomHairlineAlpha: Float = 0f,
) {
    val bottomAlphaState = rememberUpdatedState(bottomHairlineAlpha.coerceIn(0f, 1f))
    val borderStroke = material.border
    val borderColor = (borderStroke?.brush as? SolidColor)?.value ?: Color.Transparent
    val borderWidth = borderStroke?.width ?: 0.dp
    val edgeDivider = material.edgeDivider

    Box(modifier.clearAndSetSemantics {}) {
        if (material.frostedTint != null) {
            FrostedBackdrop(
                source = source,
                tint = material.frostedTint,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Spacer(Modifier.matchParentSize().background(material.container))
        }
        // 独立绘制层：仅在毛玻璃材质开启全局光效浸润且处于 235dp 物理受光范围内时按需绘制，不影响模糊层与静态描边缓存。
        Spacer(
            Modifier
                .matchParentSize()
                .ambientGlassInfiltration(cornerRadius = cornerRadius),
        )
        Spacer(
            Modifier
                .matchParentSize()
                .drawWithCache {
                    val hiPx = highlightHeight.toPx().coerceAtMost(size.height)
                    val hiStrokePx = 1.dp.toPx()
                    val hiHalf = hiStrokePx / 2f
                    val cornerPx = cornerRadius.toPx().coerceAtLeast(0f)
                    val topHighlightColor = material.topHighlight
                    val hiBrush = topHighlightColor?.takeIf { hiPx > 0f }?.let {
                        Brush.verticalGradient(
                            0f to it,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = hiPx,
                        )
                    }
                    val rightBorderPx = if (rightEdgeBorder) borderWidth.toPx() else 0f
                    val hairlinePx = 0.75.dp.toPx()
                    onDrawBehind {
                        if (hiBrush != null) {
                            when {
                                cornerPx > 0f -> {
                                    // 对齐输入浮岛 composerIslandGlow：仅沿圆角外轮廓画 1dp 顶缘高光描边，容器内部零白雾。
                                    val insetRadius = (cornerPx - hiHalf).coerceAtLeast(0f)
                                    drawRoundRect(
                                        brush = hiBrush,
                                        topLeft = Offset(hiHalf, hiHalf),
                                        size = Size(
                                            (size.width - hiStrokePx).coerceAtLeast(0f),
                                            (size.height - hiStrokePx).coerceAtLeast(0f),
                                        ),
                                        cornerRadius = CornerRadius(insetRadius, insetRadius),
                                        style = Stroke(hiStrokePx),
                                    )
                                }
                                rightEdgeBorder -> {
                                    drawLine(
                                        brush = hiBrush,
                                        start = Offset(size.width - hiHalf, 0f),
                                        end = Offset(size.width - hiHalf, hiPx),
                                        strokeWidth = hiStrokePx,
                                    )
                                }
                                else -> {
                                    drawLine(
                                        color = requireNotNull(topHighlightColor),
                                        start = Offset(0f, hiHalf),
                                        end = Offset(size.width, hiHalf),
                                        strokeWidth = hiStrokePx,
                                    )
                                }
                            }
                        }
                        if (rightBorderPx > 0f && borderColor.alpha > 0f) {
                            drawLine(
                                color = borderColor,
                                start = Offset(size.width - rightBorderPx / 2f, 0f),
                                end = Offset(size.width - rightBorderPx / 2f, size.height),
                                strokeWidth = rightBorderPx,
                            )
                        }
                        val bottomAlpha = bottomAlphaState.value
                        if (bottomAlpha > 0f) {
                            drawLine(
                                color = edgeDivider.copy(alpha = edgeDivider.alpha * bottomAlpha),
                                start = Offset(0f, size.height - hairlinePx / 2f),
                                end = Offset(size.width, size.height - hairlinePx / 2f),
                                strokeWidth = hairlinePx,
                            )
                        }
                    }
                },
        )
    }
}

/**
 * 全站熏黑弹窗、弹出面板、Popover 与审批卡共用的顶缘 0.75dp 镜面渐变细高光。
 * 浅色或透明颜色时不绘制，保持纯零开销。
 */
internal fun Modifier.obsidianTopGlint(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp = 0.75.dp,
): Modifier = if (color.alpha <= 0f) this else drawWithCache {
    val inset = cornerRadius.toPx() * 0.45f
    val stroke = strokeWidth.toPx()
    val brush = Brush.horizontalGradient(
        0f to Color.Transparent,
        0.18f to color,
        0.82f to color,
        1f to Color.Transparent,
    )
    onDrawWithContent {
        drawContent()
        drawLine(
            brush = brush,
            start = Offset(inset, stroke / 2f),
            end = Offset((size.width - inset).coerceAtLeast(inset), stroke / 2f),
            strokeWidth = stroke,
        )
    }
}

/**
 * 全站毛玻璃顶栏容器：顶栏本身用透明底色放在 [content] 里，背后画与输入浮岛同源的熏黑/冷白磨砂层
 * （或在环境光省电档下降级为熏黑实底）；正文需挂 [backdropSource] 并从顶栏下方延伸到屏幕顶端。
 */
@Composable
fun FrostedTopBar(
    source: BackdropSource?,
    modifier: Modifier = Modifier,
    bottomEdgeAlpha: Float = 0f,
    content: @Composable () -> Unit,
) {
    val material = rememberFrostedChromeMaterial(FrostedChromeRole.TOP_BAR)
    Box(modifier) {
        FrostedChromeBackdropLayer(
            source = source,
            material = material,
            highlightHeight = 0.dp,
            bottomHairlineAlpha = bottomEdgeAlpha,
            modifier = Modifier.matchParentSize(),
        )
        content()
    }
}
