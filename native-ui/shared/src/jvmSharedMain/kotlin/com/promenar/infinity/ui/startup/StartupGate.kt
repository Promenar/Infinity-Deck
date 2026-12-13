package com.promenar.infinity.ui.startup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.startup_blocked_detail_label
import com.promenar.infinity.resources.startup_blocked_export
import com.promenar.infinity.resources.startup_blocked_icon_description
import com.promenar.infinity.resources.startup_blocked_message
import com.promenar.infinity.resources.startup_blocked_title
import com.promenar.infinity.resources.startup_dual_database_action
import com.promenar.infinity.resources.startup_dual_database_blocked_title
import com.promenar.infinity.resources.startup_dual_database_icon_description
import com.promenar.infinity.resources.startup_dual_database_title
import com.promenar.infinity.resources.startup_recovering_message
import com.promenar.infinity.resources.startup_recovering_title
import com.promenar.infinity.resources.startup_retry
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.theme.InfinityMonospace
import org.jetbrains.compose.resources.stringResource

object StartupGateTags {
    const val ROOT = "startup-gate"
    const val RECOVERING = "startup-recovering"
    const val BLOCKED = "startup-blocked"
    const val RETRY = "startup-retry"
    const val DUAL_DATABASE = "startup-dual-database"
    const val RECOVER_BOTH = "startup-recover-both"
    const val BLOCKED_DETAIL = "startup-blocked-detail"
    const val EXPORT = "startup-export-diagnostics"
}

@Composable
fun StartupGate(
    state: BackupStartupState,
    onRetry: () -> Unit,
    onRecoverBothDatabases: () -> Unit,
    /** 全局关键恢复失败时的脱敏原因；为 null 时只显示通用说明。 */
    blockedDetail: String? = null,
    /** 非空时阻断页提供“导出诊断”，不连电脑也能把诊断交给他人排查。 */
    onExportDiagnostics: (() -> Unit)? = null,
    readyContent: @Composable () -> Unit,
) {
    when (state) {
        BackupStartupState.Ready -> readyContent()
        BackupStartupState.Recovering -> StartupStatusSurface(
            stateTag = StartupGateTags.RECOVERING,
            icon = {
                InfinityCircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    strokeWidth = 3.dp,
                )
            },
            title = stringResource(Res.string.startup_recovering_title),
            message = stringResource(Res.string.startup_recovering_message),
        )
        BackupStartupState.Blocked -> StartupStatusSurface(
            stateTag = StartupGateTags.BLOCKED,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = stringResource(Res.string.startup_blocked_icon_description),
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = stringResource(Res.string.startup_blocked_title),
            message = stringResource(Res.string.startup_blocked_message),
            action = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    blockedDetail?.takeIf(String::isNotBlank)?.let { detail ->
                        Text(
                            text = stringResource(Res.string.startup_blocked_detail_label) + ": " + detail,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                                .padding(12.dp)
                                .testTag(StartupGateTags.BLOCKED_DETAIL),
                        )
                        Spacer(Modifier.height(20.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfinityButton(
                            text = stringResource(Res.string.startup_retry),
                            onClick = onRetry,
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Large,
                            icon = Icons.Rounded.Refresh,
                            modifier = Modifier
                                .testTag(StartupGateTags.RETRY)
                                .heightIn(min = 48.dp),
                        )
                        if (onExportDiagnostics != null) {
                            InfinityButton(
                                text = stringResource(Res.string.startup_blocked_export),
                                onClick = onExportDiagnostics,
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Large,
                                modifier = Modifier.testTag(StartupGateTags.EXPORT).heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            },
        )
        is BackupStartupState.DualDatabaseRecoveryRequired -> StartupStatusSurface(
            stateTag = StartupGateTags.DUAL_DATABASE,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = stringResource(Res.string.startup_dual_database_icon_description),
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = stringResource(Res.string.startup_dual_database_title),
            message = state.summary,
            action = {
                InfinityButton(
                    text = stringResource(Res.string.startup_dual_database_action),
                    onClick = onRecoverBothDatabases,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    modifier = Modifier.testTag(StartupGateTags.RECOVER_BOTH).heightIn(min = 48.dp),
                )
            },
        )
        is BackupStartupState.DualDatabaseRecoveryBlocked -> StartupStatusSurface(
            stateTag = StartupGateTags.BLOCKED,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = stringResource(Res.string.startup_blocked_icon_description),
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = stringResource(Res.string.startup_dual_database_blocked_title),
            message = state.detail,
            action = {
                InfinityButton(
                    text = stringResource(Res.string.startup_retry),
                    onClick = onRetry,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.testTag(StartupGateTags.RETRY).heightIn(min = 48.dp),
                )
            },
        )
    }
}

@Composable
private fun StartupStatusSurface(
    stateTag: String,
    icon: @Composable () -> Unit,
    title: String,
    message: String,
    action: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .testTag(StartupGateTags.ROOT),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(horizontal = 32.dp)
                .testTag(stateTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            icon()
            Spacer(Modifier.height(24.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(28.dp))
                action()
            }
        }
    }
}
