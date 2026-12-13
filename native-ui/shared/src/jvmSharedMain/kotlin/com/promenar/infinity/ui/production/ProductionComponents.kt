package com.promenar.infinity.ui.production

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.promenar.infinity.data.production.AssetKind
import com.promenar.infinity.data.production.AssetStatus
import com.promenar.infinity.data.production.InputRole
import com.promenar.infinity.data.production.PreviewKind
import com.promenar.infinity.data.production.ProductionStage
import com.promenar.infinity.data.production.ShotMode
import com.promenar.infinity.data.production.ShotStatus
import com.promenar.infinity.data.production.StageStatus
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import com.promenar.infinity.ui.media.WorkspaceMediaEnvironment
import com.promenar.infinity.ui.media.WorkspaceMediaModel
import com.promenar.infinity.ui.media.WorkspaceMediaReference
import com.promenar.infinity.ui.media.WorkspaceMediaUnavailable
import com.promenar.infinity.ui.media.MediaCardStyle
import com.promenar.infinity.ui.media.rememberWorkspaceMediaResolution
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.launch
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_frames
import com.promenar.infinity.resources.p2_stage_post_process
import com.promenar.infinity.resources.production_panel_asset_character
import com.promenar.infinity.resources.production_panel_asset_draft
import com.promenar.infinity.resources.production_panel_asset_location
import com.promenar.infinity.resources.production_panel_asset_locked
import com.promenar.infinity.resources.production_panel_asset_prop
import com.promenar.infinity.resources.production_panel_asset_redo
import com.promenar.infinity.resources.production_panel_asset_review
import com.promenar.infinity.resources.production_panel_asset_style
import com.promenar.infinity.resources.production_panel_mode_first_frame
import com.promenar.infinity.resources.production_panel_mode_first_last
import com.promenar.infinity.resources.production_panel_mode_last_frame
import com.promenar.infinity.resources.production_panel_mode_reference
import com.promenar.infinity.resources.production_panel_mode_text
import com.promenar.infinity.resources.production_panel_preview_draft_clip
import com.promenar.infinity.resources.production_panel_preview_keyframe
import com.promenar.infinity.resources.production_panel_preview_text_card
import com.promenar.infinity.resources.production_panel_role_anchor
import com.promenar.infinity.resources.production_panel_role_first_frame
import com.promenar.infinity.resources.production_panel_role_last_frame
import com.promenar.infinity.resources.production_panel_role_reference
import com.promenar.infinity.resources.production_panel_seconds
import com.promenar.infinity.resources.production_panel_shot_generating
import com.promenar.infinity.resources.production_panel_shot_locked
import com.promenar.infinity.resources.production_panel_shot_redo
import com.promenar.infinity.resources.production_panel_shot_review
import com.promenar.infinity.resources.production_panel_shot_todo
import com.promenar.infinity.resources.production_panel_stage_animatic
import com.promenar.infinity.resources.production_panel_stage_edit
import com.promenar.infinity.resources.production_panel_stage_in_progress
import com.promenar.infinity.resources.production_panel_stage_locked
import com.promenar.infinity.resources.production_panel_stage_not_started
import com.promenar.infinity.resources.production_panel_stage_script
import com.promenar.infinity.resources.production_panel_stage_skipped
import com.promenar.infinity.resources.production_panel_stage_sound
import com.promenar.infinity.resources.production_panel_stage_storyboard
import com.promenar.infinity.resources.production_panel_stage_visual_dev
import com.promenar.infinity.resources.production_phase2_asset_sound
import com.promenar.infinity.resources.production_phase2_stage_output
import org.jetbrains.compose.resources.stringResource

/** 制作面板的测试标签。 */
object ProductionUiTags {
    const val PANEL = "production_panel"
    const val PLACEHOLDER = "production_placeholder"
    const val PLACEHOLDER_CARD = "production_placeholder_card"
    const val PLACEHOLDER_CANCEL = "production_placeholder_cancel"
    const val SEGMENT = "production_segment"
    const val SOURCE_CARD = "production_source_card"
    const val PROGRESS_ROW = "production_progress_row"
    const val UNREGISTERED = "production_unregistered"
    const val SCORE_VERSION = "production_score_version"
    const val HEADER = "production_header"
    const val MENU = "production_menu"
    const val EMPTY = "production_panel_empty"
    const val TAB_OVERVIEW = "production_tab_overview"
    const val TAB_POST_PROCESS = "production_tab_post_process"
    const val TAB_SCRIPT = "production_tab_script"
    const val TAB_ASSETS = "production_tab_assets"
    const val TAB_STORYBOARD = "production_tab_storyboard"
    const val MANIFEST_BANNER = "production_manifest_banner"
    const val MANIFEST_ADOPT = "production_manifest_adopt"
    const val MANIFEST_OVERWRITE = "production_manifest_overwrite"
    const val ERROR = "production_panel_error"
    const val SHOT_DETAIL = "production_shot_detail"
    const val SHOT_ROW = "production_shot_row"
    const val SHOT_PROMPT_EDIT = "production_shot_prompt_edit"
    const val TAKE = "production_take"
    const val ASSET_CARD = "production_asset_card"
    const val ASSET_SHEET = "production_asset_sheet"
    const val REASON_FIELD = "production_reason_field"
    const val PROMPT_FIELD = "production_prompt_field"
    const val DIALOG_CONFIRM = "production_dialog_confirm"
    const val SEND = "production_send"
    const val REVIEW_ENTRY = "production_review_entry"
    const val REVIEW_DIALOG = "production_review_dialog"
    const val REVIEW_RETRACT = "production_review_retract"
    const val SCRIPT_CARD = "production_script_card"
    const val TASK_CANCEL = "production_task_cancel"
}

internal val ProductionThumbShape = InfinityShapeTokens.Small

/** 制作相对路径映射为会话解析路径的进度；映射中不显示任何卡片，避免先闪出“不可用”。 */
internal sealed interface ProductionPathState {
    data object Loading : ProductionPathState
    data class Ready(val path: String) : ProductionPathState
    data object Failed : ProductionPathState
}

@Composable
internal fun rememberProductionPath(environment: WorkspaceMediaEnvironment?, path: String): ProductionPathState {
    return key(environment, path) {
        val mapped by produceState<ProductionPathState>(ProductionPathState.Loading, environment, path) {
            value = if (environment == null) ProductionPathState.Failed else try {
                ProductionPathState.Ready(environment.resolver.productionPath(environment.sessionId, path))
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ProductionPathState.Failed
            }
        }
        mapped
    }
}

@Composable
internal fun ProductionMediaReference(path: String, modifier: Modifier = Modifier, alt: String? = null, asLink: Boolean = false, style: MediaCardStyle = MediaCardStyle.MARKDOWN) {
    val environment = LocalWorkspaceMedia.current
    // 未关联会话时由媒体卡片自行显示“未关联会话”，不经过映射。
    if (environment == null) {
        WorkspaceMediaReference(path = "/${path.trimStart('/')}", modifier = modifier, alt = alt, asLink = asLink, style = style)
        return
    }
    when (val mapped = rememberProductionPath(environment, path)) {
        ProductionPathState.Loading -> Unit
        is ProductionPathState.Ready -> WorkspaceMediaReference(path = mapped.path, modifier = modifier, alt = alt, asLink = asLink, style = style)
        ProductionPathState.Failed -> WorkspaceMediaUnavailable(path = path, reason = null, onLocate = null, modifier = modifier)
    }
}

/** 制作面板内的多图查看器：先把每张图的相对路径映射为工作区路径，再交给 [com.promenar.infinity.ui.media.WorkspaceImageGroupViewer]。 */
@Composable
internal fun ProductionImageGroupViewer(
    items: List<com.promenar.infinity.ui.media.WorkspaceImageItem>,
    startIndex: Int,
    onDismiss: () -> Unit,
) {
    val environment = LocalWorkspaceMedia.current ?: return
    if (items.isEmpty()) return
    val states = items.map { rememberProductionPath(environment, it.path) }
    if (states.any { it is ProductionPathState.Loading }) return
    val mapped = items.zip(states).map { (item, state) ->
        val path = (state as? ProductionPathState.Ready)?.path ?: item.path
        item.copy(path = path)
    }
    com.promenar.infinity.ui.media.WorkspaceImageGroupViewer(
        items = mapped,
        startIndex = startIndex,
        onDismiss = onDismiss,
    )
}

/** 状态色调，映射到主题的状态色。 */
internal enum class ProductionTone { NEUTRAL, INFO, WARNING, SUCCESS, ERROR }

internal fun ShotStatus.tone(): ProductionTone = when (this) {
    ShotStatus.TODO -> ProductionTone.NEUTRAL
    ShotStatus.GENERATING -> ProductionTone.INFO
    ShotStatus.REVIEW -> ProductionTone.WARNING
    ShotStatus.LOCKED -> ProductionTone.SUCCESS
    ShotStatus.REDO -> ProductionTone.ERROR
}

internal fun AssetStatus.tone(): ProductionTone = when (this) {
    AssetStatus.DRAFT -> ProductionTone.NEUTRAL
    AssetStatus.REVIEW -> ProductionTone.WARNING
    AssetStatus.LOCKED -> ProductionTone.SUCCESS
    AssetStatus.REDO -> ProductionTone.ERROR
}

internal fun StageStatus.tone(): ProductionTone = when (this) {
    StageStatus.NOT_STARTED, StageStatus.SKIPPED -> ProductionTone.NEUTRAL
    StageStatus.IN_PROGRESS -> ProductionTone.INFO
    StageStatus.LOCKED -> ProductionTone.SUCCESS
}

@Composable
internal fun ProductionStatusChip(text: String, tone: ProductionTone, modifier: Modifier = Modifier, overlay: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (container, content) = when (tone) {
        ProductionTone.NEUTRAL -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
        ProductionTone.INFO -> domain.infoContainer to domain.onInfoContainer
        ProductionTone.WARNING -> domain.warningContainer to domain.onWarningContainer
        ProductionTone.SUCCESS -> domain.successContainer to domain.onSuccessContainer
        ProductionTone.ERROR -> scheme.errorContainer to scheme.onErrorContainer
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        border = if (overlay) BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.65f)) else null,
        shadowElevation = if (overlay) 1.dp else 0.dp,
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
internal fun ShotStatus.label(): String = stringResource(
    when (this) {
        ShotStatus.TODO -> Res.string.production_panel_shot_todo
        ShotStatus.GENERATING -> Res.string.production_panel_shot_generating
        ShotStatus.REVIEW -> Res.string.production_panel_shot_review
        ShotStatus.LOCKED -> Res.string.production_panel_shot_locked
        ShotStatus.REDO -> Res.string.production_panel_shot_redo
    },
)

@Composable
internal fun AssetStatus.label(): String = stringResource(
    when (this) {
        AssetStatus.DRAFT -> Res.string.production_panel_asset_draft
        AssetStatus.REVIEW -> Res.string.production_panel_asset_review
        AssetStatus.LOCKED -> Res.string.production_panel_asset_locked
        AssetStatus.REDO -> Res.string.production_panel_asset_redo
    },
)

@Composable
internal fun StageStatus.label(): String = stringResource(
    when (this) {
        StageStatus.NOT_STARTED -> Res.string.production_panel_stage_not_started
        StageStatus.IN_PROGRESS -> Res.string.production_panel_stage_in_progress
        StageStatus.LOCKED -> Res.string.production_panel_stage_locked
        StageStatus.SKIPPED -> Res.string.production_panel_stage_skipped
    },
)

@Composable
internal fun ProductionStage.label(): String = stringResource(
    when (this) {
        ProductionStage.SCRIPT -> Res.string.production_panel_stage_script
        ProductionStage.VISUAL_DEV -> Res.string.production_panel_stage_visual_dev
        ProductionStage.STORYBOARD -> Res.string.production_panel_stage_storyboard
        ProductionStage.ANIMATIC -> Res.string.production_panel_stage_animatic
        ProductionStage.GENERATION -> Res.string.production_phase2_stage_output
        ProductionStage.POST_PROCESS -> Res.string.p2_stage_post_process
        ProductionStage.SOUND -> Res.string.production_panel_stage_sound
        ProductionStage.EDIT -> Res.string.production_panel_stage_edit
    },
)

@Composable
internal fun AssetKind.label(): String = stringResource(
    when (this) {
        AssetKind.CHARACTER -> Res.string.production_panel_asset_character
        AssetKind.LOCATION -> Res.string.production_panel_asset_location
        AssetKind.PROP -> Res.string.production_panel_asset_prop
        AssetKind.STYLE -> Res.string.production_panel_asset_style
        AssetKind.SOUND -> Res.string.production_phase2_asset_sound
    },
)

@Composable
internal fun InputRole.label(): String = stringResource(
    when (this) {
        InputRole.FIRST_FRAME -> Res.string.production_panel_role_first_frame
        InputRole.LAST_FRAME -> Res.string.production_panel_role_last_frame
        InputRole.ANCHOR -> Res.string.production_panel_role_anchor
        InputRole.REFERENCE -> Res.string.production_panel_role_reference
    },
)

@Composable
internal fun ShotMode.label(): String = stringResource(
    when (this) {
        ShotMode.TEXT -> Res.string.production_panel_mode_text
        ShotMode.FIRST_FRAME -> Res.string.production_panel_mode_first_frame
        ShotMode.LAST_FRAME -> Res.string.production_panel_mode_last_frame
        ShotMode.FIRST_LAST -> Res.string.production_panel_mode_first_last
        ShotMode.REFERENCE -> Res.string.production_panel_mode_reference
    },
)

@Composable
internal fun PreviewKind.label(): String = stringResource(
    when (this) {
        PreviewKind.KEYFRAME -> Res.string.production_panel_preview_keyframe
        PreviewKind.DRAFT_CLIP -> Res.string.production_panel_preview_draft_clip
        PreviewKind.TEXT_CARD -> Res.string.production_panel_preview_text_card
    },
)

@Composable
internal fun secondsLabel(seconds: Double): String = stringResource(Res.string.production_panel_seconds, formatShotSeconds(seconds))

/** 锁定工作流给出画幅或帧数时以其为准；否则显示通道分辨率、项目画幅与镜头时长。 */
@Composable
internal fun planSpecsSegments(preview: com.promenar.infinity.data.production.ShotPlanPreview?, production: com.promenar.infinity.data.production.Production, shot: com.promenar.infinity.data.production.Shot): List<String> {
    val specs = preview?.specs
    val size = specs?.width?.let { w -> specs.height?.let { h -> "$w×$h" } } ?: specs?.resolution
    val frames = specs?.frames?.let { stringResource(Res.string.p2_frames, it) }
    if (size != null || frames != null) return listOfNotNull(size, frames)
    return preview?.channel?.capabilities?.resolutions.orEmpty() + listOfNotNull(production.aspectRatio, secondsLabel(shot.durationSeconds))
}

/**
 * 工作区媒体缩略图：图片原图、视频取帧，裁切填满。路径为空、媒体环境缺失或文件不可用时显示占位图标。
 * 只展示，不响应点按；点按行为由外层决定。
 */
@Composable
internal fun ProductionThumbnail(
    path: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val placeholderTint = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier.clip(ProductionThumbShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val environment = LocalWorkspaceMedia.current
        if (path == null || environment == null) {
            Icon(Icons.Rounded.Movie, contentDescription = contentDescription, tint = placeholderTint, modifier = Modifier.size(20.dp))
        } else {
            ResolvedThumbnail(environment, path, contentDescription)
        }
    }
}

@Composable
private fun BoxScope.ResolvedThumbnail(
    environment: WorkspaceMediaEnvironment,
    path: String,
    contentDescription: String?,
) {
    val placeholderTint = MaterialTheme.colorScheme.onSurfaceVariant
    val virtualPath = (rememberProductionPath(environment, path) as? ProductionPathState.Ready)?.path ?: return
    val resolved = rememberWorkspaceMediaResolution(environment, virtualPath)
    when (val resolution = resolved?.resolution) {
        is MediaResolution.Available -> {
            AsyncImage(
                model = WorkspaceMediaModel(environment.sessionId, virtualPath, resolved.identity),
                contentDescription = contentDescription,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            if (resolution.ref.kind == MediaKind.VIDEO) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.infinityDomainColors.overlayContent,
                        modifier = Modifier.padding(2.dp).size(16.dp),
                    )
                }
            }
        }
        is MediaResolution.Unavailable -> Icon(Icons.Rounded.BrokenImage, contentDescription = contentDescription, tint = placeholderTint, modifier = Modifier.size(20.dp))
        null -> Unit
    }
}

/** 小节标题。 */
@Composable
internal fun ProductionSectionTitle(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = modifier,
    )
}

/**
 * 单字段文本输入对话框：否决原因、建议、编辑提示词共用。[message] 为输入框上方的对象称呼。
 * [onSubmit] 返回错误文本，成功时返回 null 并关闭。
 */
@Composable
internal fun ProductionTextDialog(
    title: String,
    label: String,
    initial: String,
    confirmText: String,
    maxLength: Int,
    minLines: Int,
    fieldTag: String,
    onDismiss: () -> Unit,
    onSubmit: suspend (String) -> String?,
    allowEmpty: Boolean = true,
    message: String = "",
    messageSegments: List<String>? = null,
) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    InfinityConfirmDialog(
        title = title,
        message = message,
        messageSegments = messageSegments,
        confirmText = confirmText,
        onConfirm = {
            saving = true
            scope.launch {
                try {
                    error = onSubmit(text.trim())
                    if (error == null) onDismiss()
                } finally {
                    saving = false
                }
            }
        },
        onCancel = onDismiss,
        onDismissRequest = { if (!saving) onDismiss() },
        confirmEnabled = !saving && (allowEmpty || text.isNotBlank()),
        cancelEnabled = !saving,
        confirmButtonModifier = Modifier.heightIn(min = 48.dp).testTag(ProductionUiTags.DIALOG_CONFIRM),
        cancelButtonModifier = Modifier.heightIn(min = 48.dp),
        content = {
            Column(
                Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp, bottom = 6.dp),
            ) {
                InfinityTextField(
                    value = text,
                    onValueChange = { text = it.take(maxLength) },
                    label = { Text(label) },
                    enabled = !saving,
                    minLines = minLines,
                    textStyle = LocalTextStyle.current.forInput(),
                    modifier = Modifier.fillMaxWidth().testTag(fieldTag),
                )
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = InfinitySpacing.Small),
                    )
                }
            }
        },
    )
}

/** 单选标签：一行排列，放不下时整行横向滚动。 */
@Composable
internal fun <T> ProductionChoiceRow(
    choices: List<com.promenar.infinity.ui.common.InfinityChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    com.promenar.infinity.ui.common.InfinitySegmentedControl(
        segments = choices.map { com.promenar.infinity.ui.common.InfinitySegment(it.value, it.label) },
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
    )
}
