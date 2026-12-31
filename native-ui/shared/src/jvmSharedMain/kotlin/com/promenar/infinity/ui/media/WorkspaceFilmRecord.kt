package com.promenar.infinity.ui.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_card_reveal
import com.promenar.infinity.resources.doc_viewer_save_as
import com.promenar.infinity.resources.fm_copy_path
import com.promenar.infinity.resources.fm_more
import com.promenar.infinity.resources.media_action_open_with
import com.promenar.infinity.resources.media_action_save
import com.promenar.infinity.resources.media_action_share
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 消息附件和工作区记录共用同一行高、光边和触控区域。 */
@Composable
internal fun FilmRecord(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = InfinityShapeTokens.Large
    val alpha = if (MaterialTheme.infinityDomainColors.isDark) .34f else .45f
    Row(
        modifier = modifier.fillMaxWidth().clip(shape)
            .background(colors.surfaceVariant.copy(alpha = alpha))
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = .055f), accent.copy(alpha = 0f))))
            .border(.7.dp, colors.onSurface.copy(alpha = .09f), shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .padding(start = 12.dp, top = 10.dp, end = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun FilmRecordIcon(icon: ImageVector, accent: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.size(42.dp).background(accent.copy(alpha = .13f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = accent)
    }
    Spacer(Modifier.width(11.dp))
}

@Composable
internal fun FilmCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.background(MaterialTheme.colorScheme.scrim.copy(alpha = .62f), CircleShape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.infinityDomainColors.overlayContent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 仅收拢当前平台支持的操作，沿用原有的授权、保存和提示通道。 */
@Composable
internal fun WorkspaceFilmActions(
    available: MediaResolution.Available,
    modifier: Modifier = Modifier,
    overlay: Boolean = false,
) {
    val environment = LocalWorkspaceMedia.current ?: return
    val runner = rememberMediaActionRunner(environment)
    val desktop = LocalPlatformCapabilities.current.isDesktop
    var expanded by remember(available.ref.path) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(modifier) {
        InfinityIconButton(
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = stringResource(Res.string.fm_more),
            size = InfinityIconButtonSize.Compact,
            onClick = { expanded = true },
            tint = if (overlay) MaterialTheme.infinityDomainColors.overlayContent else colors.onSurfaceVariant,
            modifier = if (overlay) Modifier.background(colors.scrim.copy(alpha = .38f), CircleShape) else Modifier,
        )
        InfinityDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, alignToAnchorEnd = true) {
            FilmAction(Icons.Rounded.OpenInNew, Res.string.media_action_open_with) {
                expanded = false
                runner.openWith(available)
            }
            FilmAction(Icons.Rounded.SaveAlt, if (desktop) Res.string.doc_viewer_save_as else Res.string.media_action_save) {
                expanded = false
                runner.save(available)
            }
            if (desktop) {
                FilmAction(Icons.Rounded.FolderOpen, Res.string.canvas_card_reveal) {
                    expanded = false
                    runner.revealInFileManager(available)
                }
                FilmAction(Icons.Rounded.ContentCopy, Res.string.fm_copy_path) {
                    expanded = false
                    runner.copyPath(available)
                }
            } else {
                FilmAction(Icons.Rounded.Share, Res.string.media_action_share) {
                    expanded = false
                    runner.share(available)
                }
            }
        }
    }
}

@Composable
private fun FilmAction(icon: ImageVector, title: StringResource, onClick: () -> Unit) {
    InfinityMenuItem(
        text = { Text(stringResource(title)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
    )
}
