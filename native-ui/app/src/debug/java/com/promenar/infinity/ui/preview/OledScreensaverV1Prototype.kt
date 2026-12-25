package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.EmptyChatGesture
import com.promenar.infinity.ui.chat.MobiusLedLanes
import com.promenar.infinity.ui.chat.flushLedBeads
import com.promenar.infinity.ui.chat.mobiusLedColumns
import com.promenar.infinity.ui.chat.mobiusLedU
import com.promenar.infinity.ui.chat.mobiusLedV
import com.promenar.infinity.ui.chat.mobiusView
import com.promenar.infinity.ui.chat.rasterizeWordmark
import com.promenar.infinity.ui.chat.sampleWordmarkStardust
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.motion.LedBatch
import com.promenar.infinity.ui.common.motion.MobiusProjector
import com.promenar.infinity.ui.common.motion.beadLevel
import com.promenar.infinity.ui.common.motion.mobiusUnitTangent
import com.promenar.infinity.ui.common.motion.motionHash
import com.promenar.infinity.ui.common.motion.pow14
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTouchLockContent
import com.promenar.infinity.ui.theme.InfinityTouchLockWarning
import com.promenar.infinity.ui.theme.InfinityTypography
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun OledProtoTheme(content: @Composable () -> Unit) {
    val prefs = InfinityThemePreferences(
        mode = InfinityThemeMode.DARK,
        pureBlack = true,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = InfinityPureBlack,
                contentColor = MaterialTheme.colorScheme.onBackground,
                content = content,
            )
        }
    }
}

private fun pow6(x: Float): Float {
    val x2 = x * x
    val x3 = x2 * x
    return x3 * x3
}

/**
 * 与 LedMorphWordmark 100% 同源的星尘点阵字标/时钟渲染（使用 :shared 的 rasterizeWordmark + sampleWordmarkStardust + LedBatch + flushLedBeads）：
 * 相比纯默认 0.20 底亮，OLED 屏保模式下抬高暗部保底并收窄扫光峰谷比，确保时间数字与冒号在远距暗屏下一眼可读且不失细腻星尘感。
 */
@Composable
private fun OledProtoStardustClock(
    time: String,
    previewPhase: Float,
    wide: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val palette = rememberMotionPalette()
    val maxTextSizeDp = if (wide) 60f else 54f
    val beadCount = if (wide) 860 else 760
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(if (wide) 78.dp else 70.dp),
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val centerY = heightPx * 0.5f
        val dust = remember(time, widthPx, heightPx, density, maxTextSizeDp, beadCount) {
            val mask = rasterizeWordmark(
                wordmark = time,
                widthPx = widthPx,
                heightPx = heightPx,
                centerY = centerY,
                density = density,
                maxTextSizeDp = maxTextSizeDp,
            )
            sampleWordmarkStardust(mask, beadCount, seed = 23)
        }
        val batch = remember { LedBatch(levels = 8, glowFrom = 4) }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.88f },
        ) {
            val k = this.density
            batch.reset()
            for (i in dust.x.indices) {
                val xDp = dust.x[i]
                val yDp = dust.y[i]
                val dw = motionHash(i.toFloat(), 5.3f)
                val bandWave = sin(xDp * 0.042f - previewPhase)
                val band = pow6(0.5f + 0.5f * bandWave) * 0.62f
                // 稳定保底 0.42f，峰谷反差约 2.1:1，确保细笔画 1 与冒号 : 在任意帧均清晰辨识
                val level = beadLevel(i, previewPhase, band, 0.42f) * (0.78f + 0.22f * dw)
                val bead = (0.78f + 0.72f * dw) * k
                val amber = level > 0.62f && motionHash(i.toFloat(), 4.4f) < 0.05f
                batch.dot(if (amber) 1 else 0, level, xDp * k, yDp * k, bead, bead * 1.7f)
            }
            flushLedBeads(batch, palette)
        }
    }
}

/**
 * 100% 复用 :shared 的 LedMorphWordmark 品牌星尘字标管线（附带 OLED 屏保暗谷保底参数，正式实现将作为 LedMorphWordmark 可选参数内置）。
 */
@Composable
private fun OledProtoBrandWordmark(
    previewPhase: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val palette = rememberMotionPalette()
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val centerY = heightPx * 0.5f
        val beadCount = mobiusLedColumns(1f) * MobiusLedLanes
        val dust = remember(widthPx, heightPx, density, beadCount) {
            val mask = rasterizeWordmark(
                wordmark = "INFINITY",
                widthPx = widthPx,
                heightPx = heightPx,
                centerY = centerY,
                density = density,
            )
            sampleWordmarkStardust(mask, beadCount, seed = 11)
        }
        val batch = remember { LedBatch(levels = 8, glowFrom = 4) }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.90f },
        ) {
            val k = this.density
            batch.reset()
            for (i in dust.x.indices) {
                val xDp = dust.x[i]
                val yDp = dust.y[i]
                val dw = motionHash(i.toFloat(), 5.3f)
                val bandWave = sin(xDp * 0.048f - previewPhase)
                val band = pow14(0.5f + 0.5f * bandWave)
                val level = beadLevel(i, previewPhase, band, 0.34f) * (0.72f + 0.28f * dw)
                val bead = (0.75f + 0.80f * dw) * k
                val amber = level > 0.54f && motionHash(i.toFloat(), 4.4f) < 0.06f
                batch.dot(if (amber) 1 else 0, level, xDp * k, yDp * k, bead, bead * 1.8f)
            }
            flushLedBeads(batch, palette)
        }
    }
}

/**
 * 100% 复用 :shared 的 3D 莫比乌斯 ∞ 灯珠环投影与绘制管线（附带 OLED 屏保前景保底与强化 Z 轴纵深反差，
 * 正式实现将作为 LedMorphWordmark 环阶段可选参数内置，确保前后丝带交叉遮挡清晰且稳居主角亮度层级）。
 */
@Composable
private fun OledProtoBrandMobiusRing(
    previewTime: Float,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMotionPalette()
    val projector = remember { MobiusProjector() }
    val gesture = remember { EmptyChatGesture() }
    val point = remember { FloatArray(3) }
    val tangent = remember { FloatArray(2) }
    val batch = remember { LedBatch(levels = 8, glowFrom = 4) }
    Canvas(
        modifier = modifier.graphicsLayer { alpha = 0.92f },
    ) {
        val k = density
        val view = mobiusView(projector, gesture, size.height * 0.5f, previewTime)
        val columns = mobiusLedColumns(1f)
        val lanes = MobiusLedLanes
        val halfWidth = view.halfWidth
        val bandPhase = previewTime * 1.6f
        val cosBand = cos(bandPhase)
        val sinBand = sin(bandPhase)
        batch.reset()
        for (i in 0 until columns) {
            val u = mobiusLedU(i, columns)
            val su = sin(u)
            val cu = cos(u)
            val sa = sin(u * 0.5f)
            val ca = cos(u * 0.5f)
            mobiusUnitTangent(su, cu, tangent)
            val unitTx = tangent[0]
            val unitTy = tangent[1]
            val sin2U = 2f * su * cu
            val cos2U = cu * cu - su * su
            val band = pow14(0.5f + 0.5f * (sin2U * cosBand - cos2U * sinBand))
            for (j in 0 until lanes) {
                val v = mobiusLedV(j) * halfWidth
                val id = i * lanes + j
                view.projectPrecomputed(su, cu, sa, ca, unitTx, unitTy, v, point, 0.6f)
                // 强化前后景 Z 轴遮挡梯度：前景丝带清晰明亮、后景丝带压暗退后，交叉处立体感一目了然
                val depth = point[2].coerceIn(0f, 1f)
                val depthShade = 0.16f + 0.84f * depth * depth
                val level = beadLevel(id, previewTime, band, 0.38f) * depthShade
                val s = (0.78f + 1.05f * depth) * k
                val amber = level > 0.54f && motionHash(id.toFloat(), 4.4f) < 0.06f
                batch.dot(if (amber) 1 else 0, level, point[0], point[1], s, s * 1.85f)
            }
        }
        flushLedBeads(batch, palette)
    }
}

@Composable
private fun OledProtoClockBlock(
    time: String,
    dateLine: String,
    previewPhase: Float,
    wide: Boolean = false,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        OledProtoStardustClock(
            time = time,
            previewPhase = previewPhase,
            wide = wide,
        )
        Text(
            text = dateLine,
            style = InfinityTypography.labelMedium.copy(
                letterSpacing = 1.2.sp,
                fontFeatureSettings = "tnum",
            ),
            // 柔和退居星尘时间之下（约 RGB 52），避免实心日期亮度反超点阵时间
            color = InfinityTouchLockContent.copy(alpha = 0.24f),
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------
// S1: 手机竖屏 OLED 待机屏保（空闲态：同源星尘点阵时钟 + 真实星尘品牌字标，无运行态底部纯黑留白）
// ---------------------------------------------------------------------------
@Preview(name = "S1 Phone OLED Screensaver Idle", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun S1_PhoneOledScreensaverIdlePreview() {
    OledProtoTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(0.17f))
                OledProtoClockBlock(time = "21:38", dateLine = "12月25日 · 周五", previewPhase = 2.1f)
                Spacer(Modifier.weight(0.08f))
                OledProtoBrandWordmark(
                    previewPhase = 1.3f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                )
                // 与 S2 保持固定垂直锚点，空闲态底部保持纯黑留白
                Spacer(Modifier.height(92.dp))
                Spacer(Modifier.weight(0.25f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// S2: 手机竖屏 OLED 待机屏保（智能体运行态：同源星尘点阵时钟 + 真实 3D 莫比乌斯 ∞ 灯珠环 + 低亮运行概要与步骤）
// ---------------------------------------------------------------------------
@Preview(name = "S2 Phone OLED Screensaver Agent Running", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun S2_PhoneOledScreensaverRunningPreview() {
    OledProtoTheme {
        val primary = MaterialTheme.colorScheme.primary
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(0.17f))
                OledProtoClockBlock(time = "21:42", dateLine = "12月25日 · 周五", previewPhase = 3.2f)
                Spacer(Modifier.weight(0.08f))
                OledProtoBrandMobiusRing(
                    previewTime = 1.3f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                )
                // 固定高度底部状态区，与 S1 垂直锚点严格一致，亮度退居中央主角与顶部时间之后
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 304.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(primary.copy(alpha = 0.44f)),
                            )
                            InfinityMetaLine(
                                segments = listOf("代码重构助手", "第 4 轮", "2/5 步"),
                                style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = InfinityTouchLockContent.copy(alpha = 0.28f),
                            )
                        }
                        Text(
                            text = "核对全量单元测试与截图基线",
                            style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                            color = InfinityTouchLockContent.copy(alpha = 0.34f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Canvas(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .width(124.dp)
                                .height(2.dp),
                        ) {
                            val r = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = InfinityTouchLockContent.copy(alpha = 0.14f),
                                size = size,
                                cornerRadius = r,
                            )
                            drawRoundRect(
                                color = primary.copy(alpha = 0.42f),
                                size = Size(size.width * 0.40f, size.height),
                                cornerRadius = r,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(0.25f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// S3: 折叠屏内屏/横屏底座 OLED 待机屏保（同源星尘点阵时钟 + 真实星尘品牌字标 + 下方柔和琥珀待确认微光提示）
// ---------------------------------------------------------------------------
@Preview(name = "S3 Foldable OLED Screensaver Pending Approval", widthDp = 840, heightDp = 640, showBackground = true)
@Composable
fun S3_FoldableOledScreensaverApprovalPreview() {
    OledProtoTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(0.16f))
                OledProtoClockBlock(time = "21:45", dateLine = "12月25日 · 周五", previewPhase = 2.4f, wide = true)
                Spacer(Modifier.weight(0.06f))
                OledProtoBrandWordmark(
                    previewPhase = 2.1f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .padding(horizontal = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 420.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                InfinityTouchLockWarning.copy(alpha = 0.28f),
                                                Color.Transparent,
                                            ),
                                        ),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(InfinityTouchLockWarning.copy(alpha = 0.62f)),
                                )
                            }
                            InfinityMetaLine(
                                segments = listOf("等待确认", "轻点屏幕处理"),
                                style = InfinityTypography.labelMedium,
                                color = InfinityTouchLockWarning.copy(alpha = 0.56f),
                            )
                        }
                        Text(
                            text = "代码重构助手 · 允许执行命令 git push",
                            style = InfinityTypography.bodyMedium,
                            color = InfinityTouchLockContent.copy(alpha = 0.31f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.weight(0.18f))
            }
        }
    }
}

@Composable
private fun OledProtoSettingsContent(
    showTriggerMenu: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize().background(InfinityPureBlack)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
                Text("外观", style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface)
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 上方既有「防误触锁」分组（保持单行分段控件）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("防误触锁", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerLow,
                    ) {
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("hold", "长按解锁"),
                                InfinitySegment("slide", "滑动解锁"),
                            ),
                            selected = "hold",
                            onSelect = {},
                            fillWidth = true,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }

                // 新增「待机屏保」分组（无平铺单选、无冗余小灰字、全部闭合枚举用无描边行尾值 + ⌄ 紧贴下拉）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("待机屏保", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerLow,
                    ) {
                        Column {
                            // 1. 总开关
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("启用待机屏保", style = InfinityTypography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                Switch(checked = true, onCheckedChange = null)
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.42f), modifier = Modifier.padding(horizontal = 16.dp))
                            // 2. 触发条件
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(start = 16.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("触发条件", style = InfinityTypography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("充电时", style = InfinityTypography.bodyMedium, color = if (showTriggerMenu) scheme.primary else scheme.onSurfaceVariant)
                                    Icon(Icons.Rounded.ExpandMore, null, tint = if (showTriggerMenu) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.42f), modifier = Modifier.padding(horizontal = 16.dp))
                            // 3. 无操作等待
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(start = 16.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("无操作等待", style = InfinityTypography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("3 分钟", style = InfinityTypography.bodyMedium, color = scheme.onSurfaceVariant)
                                    Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.42f), modifier = Modifier.padding(horizontal = 16.dp))
                            // 4. 显示时间
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("显示时间", style = InfinityTypography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                Switch(checked = true, onCheckedChange = null)
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.42f), modifier = Modifier.padding(horizontal = 16.dp))
                            // 5. 屏幕亮度
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(start = 16.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("屏幕亮度", style = InfinityTypography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("柔暗", style = InfinityTypography.bodyMedium, color = scheme.onSurfaceVariant)
                                    Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.42f), modifier = Modifier.padding(horizontal = 16.dp))
                            // 6. 立即预览
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(start = 16.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("立即预览", style = InfinityTypography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        if (showTriggerMenu) {
            // 紧贴「触发条件」底部分割线下方展开的 3 项 InfinityDropdownMenu（单行极简项，严格对齐右缘，底缘收于「柔暗 ⌄」上方零半截裁切）
            val menuShape = RoundedCornerShape(14.dp)
            Surface(
                shape = menuShape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 326.dp, end = 32.dp)
                    .width(156.dp)
                    .shadow(12.dp, menuShape),
            ) {
                Column(modifier = Modifier.padding(5.dp)) {
                    listOf(
                        "充电时" to true,
                        "仅无线充电" to false,
                        "始终" to false,
                    ).forEach { (title, selected) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = title,
                                style = InfinityTypography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (selected) scheme.primary else scheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// S4: 设置 → 外观中新增的「待机屏保」设置组（展开态：验证紧贴行尾展开的 3 项下拉选单）
// ---------------------------------------------------------------------------
@Preview(name = "S4 Theme Settings Screensaver Section Expanded", widthDp = 411, heightDp = 820, showBackground = true)
@Composable
fun S4_ThemeSettingsScreensaverSectionPreview() {
    OledProtoTheme {
        OledProtoSettingsContent(showTriggerMenu = true)
    }
}

// ---------------------------------------------------------------------------
// S5: 设置 → 外观中新增的「待机屏保」设置组（收起态：验证全部 6 行控件与右缘基准线完整全貌）
// ---------------------------------------------------------------------------
@Preview(name = "S5 Theme Settings Screensaver Section Collapsed", widthDp = 411, heightDp = 820, showBackground = true)
@Composable
fun S5_ThemeSettingsScreensaverCollapsedPreview() {
    OledProtoTheme {
        OledProtoSettingsContent(showTriggerMenu = false)
    }
}
