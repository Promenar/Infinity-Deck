package com.promenar.infinity.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.recording.resources.Res as RecordingRes
import com.promenar.infinity.recording.resources.recording_entry
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_storage_manage_local
import com.promenar.infinity.resources.explorer_action_add_location
import com.promenar.infinity.resources.explorer_action_add_remote_host
import com.promenar.infinity.resources.explorer_action_manage_device_storage
import com.promenar.infinity.resources.explorer_action_new_project
import com.promenar.infinity.resources.library_add_import
import com.promenar.infinity.resources.library_note_body
import com.promenar.infinity.resources.library_note_default_name
import com.promenar.infinity.resources.library_note_name
import com.promenar.infinity.resources.library_note_save
import com.promenar.infinity.resources.library_note_title
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LibraryAddMenu(
    onRecord: () -> Unit,
    onImport: () -> Unit,
    onNote: () -> Unit,
    onNewProject: (() -> Unit)? = null,
    onManageDeviceStorage: (() -> Unit)? = null,
    onAddRemoteHost: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val hasLocationActions = onNewProject != null || onManageDeviceStorage != null || onAddRemoteHost != null
    Box {
        InfinityTabHeaderCircleAction(
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(Res.string.explorer_action_add_location),
            onClick = { expanded = true },
        )
        InfinityDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            minWidth = 212.dp,
            alignToAnchorEnd = true,
        ) {
            if (hasLocationActions) {
                if (onNewProject != null) {
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.explorer_action_new_project)) },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                        onClick = { expanded = false; onNewProject() },
                    )
                }
                if (onManageDeviceStorage != null) {
                    val isDesktop = LocalPlatformCapabilities.current.isDesktop
                    InfinityMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (isDesktop) Res.string.desktop_storage_manage_local
                                    else Res.string.explorer_action_manage_device_storage,
                                ),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (isDesktop) Icons.Rounded.Computer else Icons.Rounded.Smartphone,
                                contentDescription = null,
                            )
                        },
                        onClick = { expanded = false; onManageDeviceStorage() },
                    )
                }
                if (onAddRemoteHost != null) {
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.explorer_action_add_remote_host)) },
                        leadingIcon = { Icon(Icons.Rounded.CloudUpload, contentDescription = null) },
                        onClick = { expanded = false; onAddRemoteHost() },
                    )
                }
                InfinityMenuDivider()
            }
            InfinityMenuItem(
                text = { Text(stringResource(RecordingRes.string.recording_entry)) },
                leadingIcon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                onClick = { expanded = false; onRecord() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.library_add_import)) },
                leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                onClick = { expanded = false; onImport() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.library_note_title)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.NoteAdd, contentDescription = null) },
                onClick = { expanded = false; onNote() },
            )
        }
    }
}

@Composable
internal fun LibraryNoteDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    val defaultName = stringResource(Res.string.library_note_default_name)
    var name by rememberSaveable { mutableStateOf(defaultName) }
    var text by rememberSaveable { mutableStateOf("") }
    InfinityConfirmDialog(
        title = stringResource(Res.string.library_note_title),
        message = "",
        confirmText = stringResource(Res.string.library_note_save),
        confirmEnabled = name.isNotBlank() && text.isNotBlank(),
        onConfirm = { onSave(name.trim(), text) },
        onCancel = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(Res.string.library_note_name)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(Res.string.library_note_body)) },
                minLines = 4,
                maxLines = 10,
                textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
