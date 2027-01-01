package com.promenar.infinity.ui.files

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.files.AiIndexPolicy
import com.promenar.infinity.domain.files.DefaultResourceUriCodec
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.ResourceBackupDomain
import com.promenar.infinity.domain.files.ResourceRelativePath
import com.promenar.infinity.domain.files.ResourceUri
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_linux_root_home_short
import com.promenar.infinity.resources.explorer_linux_root_switch_cd
import com.promenar.infinity.resources.explorer_linux_root_system_short
import com.promenar.infinity.resources.explorer_path_builtin_exec
import com.promenar.infinity.resources.explorer_path_card_title
import com.promenar.infinity.resources.explorer_path_copied
import com.promenar.infinity.resources.explorer_path_copy
import com.promenar.infinity.resources.explorer_path_linux_exec
import com.promenar.infinity.resources.explorer_path_logical_uri
import com.promenar.infinity.resources.explorer_trait_alpine_container
import com.promenar.infinity.resources.explorer_trait_app_sandbox
import com.promenar.infinity.resources.explorer_trait_backup_core
import com.promenar.infinity.resources.explorer_trait_backup_knowledge
import com.promenar.infinity.resources.explorer_trait_backup_none
import com.promenar.infinity.resources.explorer_trait_backup_session
import com.promenar.infinity.resources.explorer_trait_index_knowledge
import com.promenar.infinity.resources.explorer_trait_index_none
import com.promenar.infinity.resources.explorer_trait_index_session
import com.promenar.infinity.resources.explorer_trait_keep_on_uninstall
import com.promenar.infinity.resources.explorer_trait_readonly_guard
import com.promenar.infinity.resources.explorer_trait_remote_sftp
import com.promenar.infinity.resources.explorer_trait_start_chat_ready
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

internal const val LINUX_HOME_LOCATION_ID = "linux:home"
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
        -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_keep_on_uninstall), TraitChipTone.POSITIVE)
        FileLocationStorageKind.APP_PROJECT,
        FileLocationStorageKind.RETAINED_SESSION,
        FileLocationStorageKind.BRANCH_WORKTREE,
        -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_app_sandbox), TraitChipTone.NEUTRAL)
        FileLocationStorageKind.LINUX_HOME -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_alpine_container), TraitChipTone.NEUTRAL)
        FileLocationStorageKind.SFTP_REMOTE -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_remote_sftp), TraitChipTone.NEUTRAL)
        FileLocationStorageKind.USER_SKILLS -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_readonly_guard), TraitChipTone.WARNING)
        FileLocationStorageKind.BUILTIN -> null
    }
    val backupChip = when {
        location.storageKind == FileLocationStorageKind.APP_PROJECT ||
            location.storageKind == FileLocationStorageKind.RETAINED_SESSION ->
            SpaceTraitBadge(stringResource(Res.string.explorer_trait_backup_none), TraitChipTone.WARNING)
        traits?.backupDomain == ResourceBackupDomain.KNOWLEDGE ->
            SpaceTraitBadge(stringResource(Res.string.explorer_trait_backup_knowledge), TraitChipTone.POSITIVE)
        traits?.backupDomain == ResourceBackupDomain.CORE ->
            SpaceTraitBadge(stringResource(Res.string.explorer_trait_backup_core), TraitChipTone.POSITIVE)
        traits?.backupDomain == ResourceBackupDomain.WORKSPACE_FILES ||
            traits?.backupDomain == ResourceBackupDomain.SESSIONS ->
            SpaceTraitBadge(stringResource(Res.string.explorer_trait_backup_session), TraitChipTone.POSITIVE)
        traits?.backupDomain == ResourceBackupDomain.SECRETS ->
            SpaceTraitBadge(stringResource(Res.string.explorer_trait_backup_core), TraitChipTone.POSITIVE)
        traits != null -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_backup_none), TraitChipTone.WARNING)
        else -> null
    }
    val indexChip = when (traits?.aiIndexPolicy) {
        AiIndexPolicy.KNOWLEDGE_MANAGED -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_index_knowledge), TraitChipTone.ACCENT)
        AiIndexPolicy.SESSION_SCOPED -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_index_session), TraitChipTone.ACCENT)
        AiIndexPolicy.NONE -> SpaceTraitBadge(stringResource(Res.string.explorer_trait_index_none), TraitChipTone.NEUTRAL)
        null -> null
    }
    val chatChip = if (location.capabilities.supportsStartSession) {
        SpaceTraitBadge(stringResource(Res.string.explorer_trait_start_chat_ready), TraitChipTone.POSITIVE)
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
    val scheme = MaterialTheme.colorScheme
    val homeShort = stringResource(Res.string.explorer_linux_root_home_short)
    val rootShort = stringResource(Res.string.explorer_linux_root_system_short)
    val cd = stringResource(Res.string.explorer_linux_root_switch_cd)
    val selected = if (locationId == LINUX_ROOT_LOCATION_ID) LINUX_ROOT_LOCATION_ID else "linux:home"
    val pillShape = RoundedCornerShape(12.dp)
    Surface(
        shape = pillShape,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .semantics { contentDescription = cd }
            .testTag("fm_linux_root_toggle"),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("linux:home" to homeShort, LINUX_ROOT_LOCATION_ID to rootShort).forEach { (id, label) ->
                val active = id == selected
                Box(
                    modifier = Modifier
                        .widthIn(min = 32.dp)
                        .heightIn(min = 30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) scheme.primaryContainer else scheme.surfaceContainerHigh)
                        .clickable(interactionSource = null, indication = InfinityIndication) { if (!active) onSelectLocation(id) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InfinityMonospace,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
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
    val platformUiActions = LocalPlatformUiActions.current
    val clipboard = LocalClipboardManager.current
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val capabilities = LocalPlatformCapabilities.current
    val logicalUri = remember(location.rootUri, relativePath) { formatItemLogicalUri(location, relativePath) }
    val builtinPath = remember(location.builtinExecutionPath, relativePath) { joinExecutionPath(location.builtinExecutionPath, relativePath) }
    val linuxPath = remember(location.linuxExecutionPath, relativePath, capabilities.supportsLocalLinuxRuntime) {
        if (capabilities.supportsLocalLinuxRuntime) joinExecutionPath(location.linuxExecutionPath, relativePath) else null
    }
    val badges = if (capabilities.isDesktop) emptyList() else rememberSpaceTraitBadges(location)
    if (logicalUri == null && builtinPath == null && linuxPath == null && badges.isEmpty()) return

    val copyTarget = linuxPath ?: builtinPath ?: logicalUri
    val copiedMsg = stringResource(Res.string.explorer_path_copied)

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
                    text = stringResource(Res.string.explorer_path_card_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (copyTarget != null) {
                    InfinityButton(
                        text = stringResource(Res.string.explorer_path_copy),
                        onClick = {
                            if (platformUiActions !== NoopPlatformUiActions) {
                                platformUiActions.copyToClipboard(copyTarget)
                            } else {
                                clipboard.setText(AnnotatedString(copyTarget))
                            }
                            notice?.show(InfinityNoticeSeverity.SUCCESS, copiedMsg, source = InfinityNoticeSource.FILES)
                        },
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.ContentCopy,
                    )
                }
            }
            if (logicalUri != null) {
                DualPathLine(
                    label = stringResource(Res.string.explorer_path_logical_uri),
                    value = logicalUri,
                    accent = true,
                )
            }
            if (builtinPath != null) {
                DualPathLine(
                    label = stringResource(Res.string.explorer_path_builtin_exec),
                    value = builtinPath,
                )
            }
            if (linuxPath != null) {
                DualPathLine(
                    label = stringResource(Res.string.explorer_path_linux_exec),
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
