package com.promenar.infinity.ui.story

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File

@Composable
internal fun InspectorCastFace(
    name: String,
    id: String,
    avatarPath: String?,
    avatarColor: String?,
    isGm: Boolean,
    absent: Boolean,
    linkedScene: SessionSceneAssetEntity?,
) {
    val scheme = MaterialTheme.colorScheme
    val image = remember(linkedScene?.manifestJson) {
        linkedScene?.manifest()?.primaryImagePath()?.takeIf(String::isNotBlank)?.let(::File)
    }
    val tone = if (absent) MaterialTheme.infinityDomainColors.warning else scheme.primary
    Box(
        modifier = Modifier.width(if (image == null) 44.dp else 67.dp).height(44.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (image != null) {
            AsyncImage(
                model = image,
                contentDescription = linkedScene?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.CenterEnd).size(40.dp, 30.dp)
                    .clip(InfinityShapeTokens.Small).border(0.6.dp, tone.copy(alpha = 0.44f), InfinityShapeTokens.Small),
            )
        }
        TheaterActorAvatar(
            name = name,
            seed = id,
            avatarPath = avatarPath,
            avatarColor = avatarColor,
            isGm = isGm,
            size = 40.dp,
            modifier = Modifier.border(1.dp, tone.copy(alpha = 0.52f), CircleShape).padding(2.dp),
        )
    }
}

/** 头像与同一行的名单来自当前分支中可见的演员。 */
@Composable
internal fun InspectorSceneFaces(linkedActors: List<SessionParticipantEntity>) {
    Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
        linkedActors.take(3).forEach { seat ->
            TheaterActorAvatar(
                name = seat.displayName,
                seed = seat.id,
                avatarPath = seat.avatarPath,
                avatarColor = remember(seat.characterSnapshotJson) { seat.profile().avatarColor },
                size = 24.dp,
                cutoutRingColor = InfinityPureWhite.copy(alpha = 0.65f),
                cutoutRingWidth = 0.8.dp,
            )
        }
    }
}

/** 使用已解码图片的实际比例。横图居中裁切，竖图固定上边缘，保留肩线渐隐。 */
@Composable
internal fun InspectorGalleryArt(
    file: File,
    caption: String,
    scene: SessionSceneAssetEntity?,
    fallback: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    SubcomposeAsyncImage(
        model = file,
        contentDescription = caption,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        error = { fallback() },
        success = { state ->
            val image = state.result.image
            if (image.height <= image.width || image.width <= 0) {
                Image(
                    painter = state.painter,
                    contentDescription = caption,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(listOf(scheme.surfaceContainerHigh, scheme.primaryContainer)),
                    ),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val backdrop = remember(scene?.manifestJson, file) {
                        scene?.manifest()?.primaryImagePath()?.takeIf(String::isNotBlank)
                            ?.let(::File)?.takeUnless { it == file }
                    }
                    if (backdrop != null) {
                        AsyncImage(
                            model = backdrop,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Box(Modifier.fillMaxSize().background(InfinityPureBlack.copy(alpha = 0.45f)))
                    }
                    Image(
                        painter = state.painter,
                        contentDescription = caption,
                        alignment = Alignment.TopCenter,
                        contentScale = ContentScale.FillHeight,
                        modifier = Modifier.fillMaxHeight().aspectRatio(image.width.toFloat() / image.height)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                scaleX = 1.44f
                                scaleY = 1.44f
                            }
                            .stagePortraitEdge(),
                    )
                }
            }
        },
    )
}
