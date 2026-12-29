package com.promenar.infinity.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.backup_encrypt_package
import com.promenar.infinity.resources.backup_encrypt_required
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import org.jetbrains.compose.resources.stringResource

/** 加密生效时保持正常对比度。锁标记强制开启，交互与无障碍均由整行承接。 */
@Composable
internal fun BackupEncryptionRow(state: BackupUiState, onEncryptBackupChange: (Boolean) -> Unit) {
    val haptics = LocalInfinityHaptics.current
    val checked = state.encryptBackup || state.keysChecked
    val motion = rememberAnimationsEnabled()
    InfinitySettingsRowLayout(
        title = stringResource(Res.string.backup_encrypt_package),
        subtitle = if (state.keysChecked) stringResource(Res.string.backup_encrypt_required) else null,
        subtitleMaxLines = 1,
        modifier = Modifier.infinityPointerHand(!state.keysChecked).toggleable(
            value = checked,
            enabled = !state.keysChecked,
            role = Role.Switch,
            onValueChange = {
                haptics.toggle(it)
                onEncryptBackupChange(it)
            },
        ),
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = if (checked) {
                {
                    Crossfade(state.keysChecked, animationSpec = tween(if (motion) 140 else 0), label = "backup-lock") { locked ->
                        if (locked) Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp))
                    }
                }
            } else null,
        )
    }
}
