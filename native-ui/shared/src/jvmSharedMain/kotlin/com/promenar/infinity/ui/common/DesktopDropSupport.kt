package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/** 桌面原生拖拽悬停阶段的负载预览；部分源应用仅在松手时提供实体文件，此时 [files] 为 null。 */
@Immutable
data class DesktopDropPreview(
    val files: List<File>? = null,
    val hasImageFlavor: Boolean = false,
)

/** 单个工作区或页面注册的桌面拖放接收器，按 [priority] 由高到低接管窗口级拖放事件。 */
interface DesktopDropTargetHandler {
    val priority: Int get() = 0
    fun onDragChanged(preview: DesktopDropPreview?)
    fun onDrop(files: List<File>): Boolean
}

/** 桌面窗口拖放路由表：Android 端不提供实例（[LocalDesktopDropRegistry] 为 null），零跨端开销。 */
class DesktopDropRegistry {
    private data class Registration(
        val id: Long,
        val handler: DesktopDropTargetHandler,
    )

    private val sequence = AtomicLong(0L)
    private val entries = CopyOnWriteArrayList<Registration>()
    @Volatile
    private var hoveredRegistrationId: Long? = null

    fun register(handler: DesktopDropTargetHandler): () -> Unit {
        val id = sequence.incrementAndGet()
        val registration = Registration(id, handler)
        entries.add(registration)
        return {
            if (hoveredRegistrationId == id) {
                hoveredRegistrationId = null
                runCatching { handler.onDragChanged(null) }
            }
            entries.remove(registration)
        }
    }

    fun hasActiveTarget(): Boolean = resolveActive() != null

    fun dispatchDragChanged(preview: DesktopDropPreview?) {
        val active = resolveActive()
        val previousId = hoveredRegistrationId
        if (preview == null || active == null) {
            hoveredRegistrationId = null
            if (previousId != null) {
                entries.firstOrNull { it.id == previousId }?.let { prev ->
                    runCatching { prev.handler.onDragChanged(null) }
                }
            }
            return
        }
        if (previousId != null && previousId != active.id) {
            entries.firstOrNull { it.id == previousId }?.let { prev ->
                runCatching { prev.handler.onDragChanged(null) }
            }
        }
        hoveredRegistrationId = active.id
        active.handler.onDragChanged(preview)
    }

    fun dispatchDrop(files: List<File>): Boolean {
        val active = resolveActive()
        dispatchDragChanged(null)
        if (active == null || files.isEmpty()) return false
        return active.handler.onDrop(files)
    }

    private fun resolveActive(): Registration? =
        entries.maxWithOrNull(compareBy<Registration>({ it.handler.priority }, { it.id }))
}

val LocalDesktopDropRegistry = staticCompositionLocalOf<DesktopDropRegistry?> { null }

/** 在当前组合作用域生命周期内注册桌面原生拖放目标，卸载或禁用时自动注销并清零悬停状态。 */
@Composable
fun RegisterDesktopDropTarget(
    enabled: Boolean = true,
    priority: Int = 10,
    onDragChanged: (DesktopDropPreview?) -> Unit,
    onDrop: (List<File>) -> Boolean,
) {
    val registry = LocalDesktopDropRegistry.current ?: return
    val latestOnDragChanged by rememberUpdatedState(onDragChanged)
    val latestOnDrop by rememberUpdatedState(onDrop)
    DisposableEffect(registry, enabled, priority) {
        if (!enabled) {
            latestOnDragChanged(null)
            return@DisposableEffect onDispose {}
        }
        val unregister = registry.register(
            object : DesktopDropTargetHandler {
                override val priority: Int = priority
                override fun onDragChanged(preview: DesktopDropPreview?) = latestOnDragChanged(preview)
                override fun onDrop(files: List<File>): Boolean = latestOnDrop(files)
            },
        )
        onDispose {
            unregister()
            latestOnDragChanged(null)
        }
    }
}

@Immutable
data class DesktopDropOverlayPill(
    val icon: ImageVector,
    val label: String,
    val accent: Boolean = false,
)

/**
 * 桌面三工作区统一的原生拖放悬停浮层：
 * 遵循黑曜石光学工作台 L2 卡片与单层半透幕布契约（无嵌套模糊、无 Emoji、遵循减少动态效果）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopDropOverlay(
    visible: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    pills: List<DesktopDropOverlayPill> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val enter = remember(animationsEnabled) {
        if (animationsEnabled) {
            fadeIn(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedDecelerate)) +
                scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedDecelerate),
                )
        } else {
            fadeIn(tween(0))
        }
    }
    val exit = remember(animationsEnabled) {
        if (animationsEnabled) {
            fadeOut(tween(InfinityMotion.DurationFadeOut, easing = InfinityMotion.EmphasizedAccelerate)) +
                scaleOut(
                    targetScale = 0.98f,
                    animationSpec = tween(InfinityMotion.DurationFadeOut, easing = InfinityMotion.EmphasizedAccelerate),
                )
        } else {
            fadeOut(tween(0))
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit,
        modifier = modifier.fillMaxSize().testTag("desktop_drop_overlay"),
    ) {
        val domainColors = MaterialTheme.infinityDomainColors
        val scheme = MaterialTheme.colorScheme
        val isDark = domainColors.isDark
        val scrimColor = if (isDark) InfinityObsidianGlassTint.copy(alpha = 0.78f) else InfinityPureWhite.copy(alpha = 0.80f)
        val dashedAccent = scheme.primary.copy(alpha = if (isDark) 0.50f else 0.52f)
        val radialGlow = scheme.primary.copy(alpha = if (isDark) 0.14f else 0.10f)
        val cardSurface = if (isDark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest
        val cardBorder = if (isDark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.65f)
        val topGlint = if (isDark) InfinityPureWhite.copy(alpha = 0.14f) else InfinityPureWhite.copy(alpha = 0.92f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val corner = 18.dp.toPx()
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(radialGlow, scrimColor.copy(alpha = 0f)),
                                center = Offset(size.width / 2f, size.height * 0.44f),
                                radius = maxOf(size.width, size.height) * 0.55f,
                            ),
                            cornerRadius = CornerRadius(corner, corner),
                        )
                        drawRoundRect(
                            color = dashedAccent,
                            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                            size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                            cornerRadius = CornerRadius(corner, corner),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f),
                            ),
                        )
                    }
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardSurface,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = if (isDark) 12.dp else 8.dp,
                    modifier = Modifier.widthIn(min = 280.dp, max = 460.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .drawBehind {
                                drawLine(
                                    color = topGlint,
                                    start = Offset(18.dp.toPx(), 0.75.dp.toPx()),
                                    end = Offset(size.width - 18.dp.toPx(), 0.75.dp.toPx()),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(scheme.primary.copy(alpha = 0.14f), RoundedCornerShape(15.dp))
                                .border(1.dp, scheme.primary.copy(alpha = 0.42f), RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (pills.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pills.forEach { pill ->
                                    val pillBg = if (pill.accent) {
                                        scheme.primary.copy(alpha = 0.14f)
                                    } else if (isDark) {
                                        InfinityObsidianDialogChip
                                    } else {
                                        scheme.surfaceContainerLow
                                    }
                                    val pillBorder = if (pill.accent) {
                                        scheme.primary.copy(alpha = 0.40f)
                                    } else {
                                        cardBorder
                                    }
                                    val pillContent = if (pill.accent) scheme.primary else scheme.onSurface
                                    Row(
                                        modifier = Modifier
                                            .background(pillBg, RoundedCornerShape(8.dp))
                                            .border(1.dp, pillBorder, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = pill.icon,
                                            contentDescription = null,
                                            tint = pillContent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = pill.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = pillContent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
