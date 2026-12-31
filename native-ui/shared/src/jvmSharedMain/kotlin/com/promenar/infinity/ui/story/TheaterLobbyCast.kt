package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityPureBlack
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.data.story.orchestration.StoryRoomBackdropItem
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos

// 只在快照提供的可见素材内排序。续演保留在场顺序的主角，常规卡优先最近没有占据右侧的角色。
internal fun theaterLobbyCast(
    rows: List<List<StoryRoomBackdropItem>>,
    narrow: Boolean,
): List<List<StoryRoomBackdropItem>> {
    val lastSeen = mutableMapOf<String, Int>()
    return rows.mapIndexed { index, media ->
        val slots = media.filter { it.path.isNotBlank() }.distinctBy { it.path }.take(4)
        val actors = slots.filter { it.isPortrait }
        val focus = if (index == 0) actors.firstOrNull() else {
            actors.asReversed().minByOrNull { lastSeen[it.path] ?: -1 }
        }
        if (focus == null) return@mapIndexed slots
        lastSeen[focus.path] = index
        val rest = slots - focus
        when {
            index != 0 -> rest + focus
            narrow -> listOfNotNull(rest.firstOrNull { it.isPortrait } ?: rest.firstOrNull(), focus)
            else -> rest.takeLast(2) + focus
        }
    }
}

private data class DrapeRasterKey(
    val id: String,
    val main: Boolean,
    val fabricArgb: Int,
    val glowArgb: Int,
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
)

private class DrapeRasterCache {
    var key: DrapeRasterKey? = null
    var bitmap: ImageBitmap? = null
}

// 无图时用房间标识固定一组帷幕曲线。按尺寸、标识与主题色离屏光栅化一次，后续帧单次贴图，像素完全一致。
@Composable
internal fun TheaterLobbyDrape(id: String, m: Modifier, main: Boolean) {
    val c = MaterialTheme.colorScheme
    val midnight = lerp(InfinityPureBlack, c.primary, .33f)
    val fabric = if (main) midnight else c.surface
    val hue = when (abs(id.hashCode() % 3)) { 0 -> c.tertiary; 1 -> c.primary; else -> c.secondary }
    val glow = if (main) lerp(if (c.background.luminance() > .4f) c.inversePrimary else c.primary, Color.Cyan, .28f) else hue
    val seed = ((id.hashCode().toLong().times(37).mod(97L)).toFloat() / 97f)
    val rasterCache = remember { DrapeRasterCache() }
    val fabricArgb = fabric.toArgb()
    val glowArgb = glow.toArgb()
    Box(m.drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            return@drawWithCache onDrawBehind {}
        }
        val wPx = ceil(w).toInt().coerceAtLeast(1)
        val hPx = ceil(h).toInt().coerceAtLeast(1)
        val cacheKey = DrapeRasterKey(id, main, fabricArgb, glowArgb, wPx, hPx, density)
        val cached = if (rasterCache.key == cacheKey) rasterCache.bitmap else null
        val bitmap = cached ?: if (wPx <= 4096 && hPx <= 4096) {
            val target = ImageBitmap(wPx, hPx)
            val floor = Brush.horizontalGradient(listOf(fabric, lerp(fabric, glow, if (main) .14f else .05f)))
            val light = Brush.radialGradient(listOf(glow.copy(if (main) .33f else .064f), Color.Transparent), Offset(w * .82f, h * .28f), h * 1.05f)
            val threads = List(if (main) 56 else 27) { j ->
                val t = j.toFloat() / (if (main) 55 else 26)
                val bend = .21f * seed
                Path().apply {
                    moveTo(.09f * w, h * (.54f + .59f * t))
                    cubicTo(
                        .65f * w, h * (.22f + bend + .52f * t), .55f * w, h * (.84f - bend - .58f * t),
                        .80f * w, h * (.44f + bend - .26f * t),
                    )
                    cubicTo(
                        w * (.96f + t * .08f), h * (.23f - .38f * t), w * (.53f + .21f * t), h * (.12f - .66f * t),
                        w * (1.12f - .07f * t), -h * .12f,
                    )
                }
            }
            val line = Stroke(.68.dp.toPx())
            val fade = Brush.horizontalGradient(listOf(fabric, fabric.copy(.93f), fabric.copy(.06f), Color.Transparent))
            CanvasDrawScope().draw(this, layoutDirection, Canvas(target), Size(w, h)) {
                drawRect(floor)
                drawRect(light)
                threads.forEachIndexed { i, path ->
                    val a = .11f + .39f * (.5f + .5f * cos(i * .22f + seed * 8f))
                    drawPath(path, glow.copy(if (main) a else a * .25f), style = line)
                }
                if (main) {
                    val glint = lerp(glow, InfinityPureWhite, .45f)
                    for (j in 0..33) {
                        val x = (j * 73 % 37) / 37f
                        val y = (j * j * 31 % 79) / 79f
                        drawCircle(glint.copy(.25f + .46f * x), (.36f + .62f * y).dp.toPx(), Offset(w * (.52f + .46f * x), h * (.1f + .53f * y)))
                    }
                }
                drawRect(fade)
            }
            rasterCache.key = cacheKey
            rasterCache.bitmap = target
            target
        } else {
            null
        }
        if (bitmap != null) {
            onDrawBehind { drawImage(bitmap) }
        } else {
            val floor = Brush.horizontalGradient(listOf(fabric, lerp(fabric, glow, if (main) .14f else .05f)))
            val light = Brush.radialGradient(listOf(glow.copy(if (main) .33f else .064f), Color.Transparent), Offset(w * .82f, h * .28f), h * 1.05f)
            val threads = List(if (main) 56 else 27) { j ->
                val t = j.toFloat() / (if (main) 55 else 26)
                val bend = .21f * seed
                Path().apply {
                    moveTo(.09f * w, h * (.54f + .59f * t))
                    cubicTo(
                        .65f * w, h * (.22f + bend + .52f * t), .55f * w, h * (.84f - bend - .58f * t),
                        .80f * w, h * (.44f + bend - .26f * t),
                    )
                    cubicTo(
                        w * (.96f + t * .08f), h * (.23f - .38f * t), w * (.53f + .21f * t), h * (.12f - .66f * t),
                        w * (1.12f - .07f * t), -h * .12f,
                    )
                }
            }
            val line = Stroke(.68.dp.toPx())
            val fade = Brush.horizontalGradient(listOf(fabric, fabric.copy(.93f), fabric.copy(.06f), Color.Transparent))
            onDrawBehind {
                drawRect(floor)
                drawRect(light)
                threads.forEachIndexed { i, path ->
                    val a = .11f + .39f * (.5f + .5f * cos(i * .22f + seed * 8f))
                    drawPath(path, glow.copy(if (main) a else a * .25f), style = line)
                }
                if (main) {
                    val glint = lerp(glow, InfinityPureWhite, .45f)
                    for (j in 0..33) {
                        val x = (j * 73 % 37) / 37f
                        val y = (j * j * 31 % 79) / 79f
                        drawCircle(glint.copy(.25f + .46f * x), (.36f + .62f * y).dp.toPx(), Offset(w * (.52f + .46f * x), h * (.1f + .53f * y)))
                    }
                }
                drawRect(fade)
            }
        }
    })
}
