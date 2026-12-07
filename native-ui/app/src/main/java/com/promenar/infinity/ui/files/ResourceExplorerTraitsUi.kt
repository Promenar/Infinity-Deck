package com.promenar.infinity.ui.files

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.domain.files.AiIndexPolicy
import com.promenar.infinity.domain.files.DefaultResourceUriCodec
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.ResourceBackupDomain
import com.promenar.infinity.domain.files.ResourceRelativePath
import com.promenar.infinity.domain.files.ResourceUri
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors

internal const val LINUX_ROOT_LOCATION_ID = "linux:root"

internal enum class TraitChipTone { NEUTRAL, POSITIVE, WARNING, ACCENT }

internal data class SpaceTraitBadge(val label: String, val tone: TraitChipTone)

/** 由后端 [FileLocation.traits] 与存储类型派生单行空间属性胶囊，避免各处硬编码猜测备份与检索边界。 */
@Composable
internal fun rememberSpaceTraitBadges(location: FileLocation): List<SpaceTraitBadge> {
    val traits = location.traits
    val storageChip = when (location.storageKind) {
        FileLocationStorageKind.SHARED_STORAGE,
        FileLocationStorageKind.EXTERNAL_MOUNT,
        -> SpaceTraitBadge(stringResource(R.string.explorer_trait_keep_on_uninstall), TraitChipTone.POSITIVE)
        FileLocationStorageKind.APP_PROJECT,
        FileLocationStorageKind.RETAINED_SESSION,
        FileLocationStorageKind.BRANCH_WORKTREE,
        -> SpaceTraitBadge(stringResource(R.string.explorer_trait_app_sandbox), TraitChipTone.NEUTRAL)
        FileLocationStorageKind.LINUX_HOME -> SpaceTraitBadge(stringResource(R.string.explorer_trait_alpine_container), TraitChipTone.NEUTRAL)
        FileLocationStorageKind.SFTP_REMOTE -> SpaceTraitBadge(stringResource(R.string.explorer_trait_remote_sftp), TraitChipTone.NEUTRAL)
        FileLocationStorageKind.USER_SKILLS -> SpaceTraitBadge(stringResource(R.string.explorer_trait_readonly_guard), TraitChipTone.WARNING)
        FileLocationStorageKind.BUILTIN -> null
    }
    val backupChip = when (traits?.backupDomain) {
        ResourceBackupDomain.KNOWLEDGE -> SpaceTraitBadge(stringResource(R.string.explorer_trait_backup_knowledge), TraitChipTone.POSITIVE)
        ResourceBackupDomain.CORE -> SpaceTraitBadge(stringResource(R.string.explorer_trait_backup_core), TraitChipTone.POSITIVE)
        ResourceBackupDomain.WORKSPACE_FILES,
        ResourceBackupDomain.SESSIONS,
        -> SpaceTraitBadge(stringResource(R.string.explorer_trait_backup_session), TraitChipTone.POSITIVE)
        ResourceBackupDomain.SECRETS -> SpaceTraitBadge(stringResource(R.string.explorer_trait_backup_core), TraitChipTone.POSITIVE)
        null -> if (traits != null) SpaceTraitBadge(stringResource(R.string.explorer_trait_backup_none), TraitChipTone.WARNING) else null
    }
    val indexChip = when (traits?.aiIndexPolicy) {
        AiIndexPolicy.KNOWLEDGE_MANAGED -> SpaceTraitBadge(stringResource(R.string.explorer_trait_index_knowledge), TraitChipTone.ACCENT)
        AiIndexPolicy.SESSION_SCOPED -> SpaceTraitBadge(stringResource(R.string.explorer_trait_index_session), TraitChipTone.ACCENT)
        AiIndexPolicy.NONE -> SpaceTraitBadge(stringResource(R.string.explorer_trait_index_none), TraitChipTone.NEUTRAL)
        null -> null
    }
    val chatChip = if (location.capabilities.supportsStartSession) {
        SpaceTraitBadge(stringResource(R.string.explorer_trait_start_chat_ready), TraitChipTone.POSITIVE)
    } else null
    return buildList {
        storageChip?.let(::add)
        backupChip?.let(::add)
        indexChip?.let(::add)
        chatChip?.let(::add)
    }
}

@Composable
internal fun SpaceTruthChip(badge: SpaceTraitBadge, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val fg = when (badge.tone) {
        TraitChipTone.POSITIVE -> domain.success
        TraitChipTone.WARNING -> domain.warning
        TraitChipTone.ACCENT -> scheme.primary
        TraitChipTone.NEUTRAL -> scheme.onSurfaceVariant
    }
    val bg = when (badge.tone) {
        TraitChipTone.POSITIVE -> domain.success.copy(alpha = 0.12f)
        TraitChipTone.WARNING -> domain.warning.copy(alpha = 0.12f)
        TraitChipTone.ACCENT -> scheme.primary.copy(alpha = 0.12f)
        TraitChipTone.NEUTRAL -> scheme.surfaceContainerHigh
    }
    val stroke = when (badge.tone) {
        TraitChipTone.POSITIVE -> domain.success.copy(alpha = 0.28f)
        TraitChipTone.WARNING -> domain.warning.copy(alpha = 0.28f)
        TraitChipTone.ACCENT -> scheme.primary.copy(alpha = 0.28f)
        TraitChipTone.NEUTRAL -> scheme.outlineVariant.copy(alpha = 0.55f)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(0.75.dp, stroke, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = badge.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 列表顶部单行空间属性胶囊条（T2 渐隐横滑，绝不折行）。 */
@Composable
internal fun SpaceTruthStrip(location: FileLocation, modifier: Modifier = Modifier) {
    val badges = rememberSpaceTraitBadges(location)
    if (badges.isEmpty()) return
    InfinityTagScrollRow(
        spacing = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("fm_space_truth_strip"),
    ) {
        badges.forEach { badge -> SpaceTruthChip(badge) }
    }
}

/** 统一资源管理器顶栏内置的 Linux `~ | /` 根路径切换器。 */
@Composable
internal fun LinuxRootToggleControl(
    locationId: String,
    onSelectLocation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeShort = stringResource(R.string.explorer_linux_root_home_short)
    val rootShort = stringResource(R.string.explorer_linux_root_system_short)
    val cd = stringResource(R.string.explorer_linux_root_switch_cd)
    val selected = if (locationId == LINUX_ROOT_LOCATION_ID) LINUX_ROOT_LOCATION_ID else "linux:home"
    InfinitySegmentedControl(
        segments = remember(homeShort, rootShort) {
            listOf(
                InfinitySegment("linux:home", homeShort),
                InfinitySegment(LINUX_ROOT_LOCATION_ID, rootShort),
            )
        },
        selected = selected,
        onSelect = { target -> if (target != selected) onSelectLocation(target) },
        compact = true,
        modifier = modifier
            .semantics { contentDescription = cd }
            .testTag("fm_linux_root_toggle"),
    )
}

internal fun formatItemLogicalUri(location: FileLocation, relativePath: String): String? {
    val rootUri = location.rootUri ?: return null
    val baseSegments = if (rootUri.path.displayPath == "/") emptyList()
        else rootUri.path.displayPath.removePrefix("/").split('/').filter { it.isNotEmpty() }
    val relSegments = relativePath.trim().trim('/').split('/').filter { it.isNotEmpty() }
    return runCatching {
        val combined = ResourceRelativePath.fromSegments(baseSegments + relSegments)
        DefaultResourceUriCodec.format(ResourceUri(rootUri.identity, combined))
    }.getOrElse {
        DefaultResourceUriCodec.format(rootUri)
    }
}

internal fun joinExecutionPath(base: String?, relativePath: String): String? {
    val cleanBase = base?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val rel = relativePath.trim().trim('/')
    if (rel.isEmpty()) return cleanBase
    return if (cleanBase == "/") "/$rel" else "${cleanBase.trimEnd('/')}/$rel"
}

/** 检视器与目录详情共用的双层路径与生命周期真相卡（逻辑 URI + 当前模式真实执行路径 + 备份/索引标签）。 */
@Composable
internal fun DualLayerPathTruthCard(
    location: FileLocation,
    relativePath: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val logicalUri = remember(location.rootUri, relativePath) { formatItemLogicalUri(location, relativePath) }
    val builtinPath = remember(location.builtinExecutionPath, relativePath) { joinExecutionPath(location.builtinExecutionPath, relativePath) }
    val linuxPath = remember(location.linuxExecutionPath, relativePath) { joinExecutionPath(location.linuxExecutionPath, relativePath) }
    val badges = rememberSpaceTraitBadges(location)
    if (logicalUri == null && builtinPath == null && linuxPath == null && badges.isEmpty()) return

    val copyTarget = linuxPath ?: builtinPath ?: logicalUri
    val copiedMsg = stringResource(R.string.explorer_path_copied)

    Surface(
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth().testTag("fm_dual_path_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.explorer_path_card_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (copyTarget != null) {
                    InfinityButton(
                        text = stringResource(R.string.explorer_path_copy),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("path", copyTarget))
                            notice?.show(InfinityNoticeSeverity.SUCCESS, copiedMsg)
                        },
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.ContentCopy,
                    )
                }
            }
            if (logicalUri != null) {
                DualPathLine(
                    label = stringResource(R.string.explorer_path_logical_uri),
                    value = logicalUri,
                    accent = true,
                )
            }
            if (builtinPath != null) {
                DualPathLine(
                    label = stringResource(R.string.explorer_path_builtin_exec),
                    value = builtinPath,
                )
            }
            if (linuxPath != null) {
                DualPathLine(
                    label = stringResource(R.string.explorer_path_linux_exec),
                    value = linuxPath,
                )
            }
            if (badges.isNotEmpty()) {
                InfinityTagScrollRow(spacing = 6.dp) {
                    badges.forEach { badge -> SpaceTruthChip(badge) }
                }
            }
        }
    }
}

@Composable
private fun DualPathLine(label: String, value: String, accent: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        InfinityScrollingLine(alignEnd = true, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                color = if (accent) scheme.primary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
