package com.promenar.infinity.ui.workspace

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.workspace_picker_name_empty
import com.promenar.infinity.resources.workspace_picker_name_exists
import com.promenar.infinity.resources.workspace_picker_name_invalid_folder
import com.promenar.infinity.resources.workspace_picker_name_invalid_project
import com.promenar.infinity.resources.workspace_picker_name_reserved
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.theme.forInput
import org.jetbrains.compose.resources.stringResource

/** 工作区或目录新建/重命名校验错误类型（跨端共享，与 S3 `FolderNameError` 一一对应）。 */
enum class WorkspaceFolderNameError { EMPTY, INVALID, RESERVED, EXISTS }

/** 新建项目、新建文件夹与重命名登记共用的名称输入框；[error] 由调用方在提交后给出。 */
@Composable
internal fun WorkspaceNameDialog(
    title: String,
    label: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialValue: String = "",
    hint: String? = null,
    error: String? = null,
    busy: Boolean = false,
    onValueChange: () -> Unit = {},
) {
    var value by rememberSaveable { mutableStateOf(initialValue) }
    InfinityConfirmDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = title,
        message = "",
        confirmText = confirmLabel,
        cancelText = stringResource(Res.string.common_btn_cancel),
        onConfirm = { onConfirm(value.trim()) },
        // 忙碌时取消按钮原为禁用；统一对话框无禁用态，改为忙碌期间忽略点击。
        onCancel = onDismiss,
        cancelEnabled = !busy,
        confirmEnabled = !busy && value.isNotBlank(),
        confirmButtonModifier = Modifier.testTag("workspace_name_confirm"),
        content = {
            Column {
                InfinityTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        onValueChange()
                    },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forInput(),
                    label = { Text(label) },
                    isError = error != null,
                    supportingText = (error ?: hint)?.let { message -> { Text(message) } },
                    modifier = Modifier.fillMaxWidth().testTag("workspace_name_input"),
                )
            }
        },
    )
}

@Composable
internal fun folderNameErrorText(error: WorkspaceFolderNameError, project: Boolean): String = when (error) {
    WorkspaceFolderNameError.EMPTY -> stringResource(Res.string.workspace_picker_name_empty)
    WorkspaceFolderNameError.INVALID -> stringResource(
        if (project) Res.string.workspace_picker_name_invalid_project else Res.string.workspace_picker_name_invalid_folder,
    )
    WorkspaceFolderNameError.RESERVED -> stringResource(Res.string.workspace_picker_name_reserved)
    WorkspaceFolderNameError.EXISTS -> stringResource(Res.string.workspace_picker_name_exists)
}
