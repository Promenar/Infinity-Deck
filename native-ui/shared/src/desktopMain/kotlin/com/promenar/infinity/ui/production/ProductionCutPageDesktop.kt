package com.promenar.infinity.ui.production

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_no_shots
import com.promenar.infinity.resources.production_cut_placeholder_empty_hint
import com.promenar.infinity.resources.production_cut_placeholder_no_preview
import com.promenar.infinity.resources.production_cut_placeholder_no_take
import com.promenar.infinity.resources.production_cut_planned_duration
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import java.io.File
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal actual fun rememberProductionCacheDir(): File = remember {
    File(System.getProperty("java.io.tmpdir") ?: ".", "infinity-deck-production").apply { mkdirs() }
}

/**
 * 桌面端粗剪监视器回退实现：不依赖 Android Media3/FFmpeg。
 * 有可用文件路径时直接委托 [ProductionMediaReference]（图片展示、音频播放、视频由系统应用打开）；
 * 空白镜头呈现 16:9 语义占位卡。
 */
@Composable
internal actual fun ProductionCutPlayer(
    clip: ProductionCutClip?,
    playing: Boolean,
    onComplete: () -> Unit,
    onStop: () -> Unit,
    clipIndex: Int,
    totalClips: Int,
    isPreviewMode: Boolean,
    embeddedInMonitor: Boolean,
) {
    val path = clip?.path
    if (path != null) {
        ProductionMediaReference(path, Modifier.fillMaxWidth())
        LaunchedEffect(path, playing) {
            if (playing) {
                delay(((clip.seconds) * 1000).toLong().coerceAtLeast(1L))
                onComplete()
            }
        }
        return
    }
    LaunchedEffect(clip, playing) {
        if (!playing) return@LaunchedEffect
        if (clip == null) {
            onStop()
        } else {
            delay((clip.seconds * 1000).toLong().coerceAtLeast(1L))
            onComplete()
        }
    }
    val scheme = MaterialTheme.colorScheme
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (clip == null) {
                Text(
                    text = stringResource(Res.string.p2_no_shots),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.production_cut_placeholder_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                val primaryTitle = listOfNotNull(
                    clip.shotCode.takeIf(String::isNotBlank),
                    clip.title.takeIf(String::isNotBlank),
                ).joinToString(" $InfinityMetaSeparator ") // wrap-check: allow 监视器占位卡镜号与标题固定单行省略
                    .ifBlank { stringResource(Res.string.p2_no_shots) }
                val statusPhrase = stringResource(
                    if (isPreviewMode) Res.string.production_cut_placeholder_no_preview else Res.string.production_cut_placeholder_no_take,
                )
                val durationPhrase = stringResource(Res.string.production_cut_planned_duration, secondsLabel(clip.seconds))
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = listOf(statusPhrase, durationPhrase).joinToString(" $InfinityMetaSeparator "), // wrap-check: allow 监视器占位副标题居中显示完整状态与计划时长
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    if (embeddedInMonitor) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(scheme.surfaceContainerHigh),
        ) {
            content()
        }
    } else {
        Surface(
            shape = InfinityShapeTokens.Large,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        ) {
            content()
        }
    }
}
