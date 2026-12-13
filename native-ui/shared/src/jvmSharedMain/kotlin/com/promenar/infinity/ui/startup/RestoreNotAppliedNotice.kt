package com.promenar.infinity.ui.startup

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.restore_not_applied_dismiss
import com.promenar.infinity.resources.restore_not_applied_message
import com.promenar.infinity.resources.restore_not_applied_title
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import org.jetbrains.compose.resources.stringResource

const val RESTORE_NOT_APPLIED_NOTICE_TAG = "restore_not_applied_notice"

/** 启动期待恢复事务确定性失败且已完整回滚时的一次性告知；数据保持恢复前状态。 */
@Composable
fun RestoreNotAppliedDialog(onDismiss: () -> Unit) {
    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(RESTORE_NOT_APPLIED_NOTICE_TAG),
        title = stringResource(Res.string.restore_not_applied_title),
        message = stringResource(Res.string.restore_not_applied_message),
        confirmText = stringResource(Res.string.restore_not_applied_dismiss),
        cancelText = null,
        onConfirm = onDismiss,
        onCancel = onDismiss,
    )
}
