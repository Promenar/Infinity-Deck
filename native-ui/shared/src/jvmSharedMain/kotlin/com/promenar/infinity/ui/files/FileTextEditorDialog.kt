@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.files

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_editor_conflict
import com.promenar.infinity.resources.explorer_editor_discard_confirm
import com.promenar.infinity.resources.explorer_editor_discard_msg
import com.promenar.infinity.resources.explorer_editor_discard_title
import com.promenar.infinity.resources.explorer_editor_reload
import com.promenar.infinity.resources.explorer_editor_save
import com.promenar.infinity.resources.explorer_editor_saved
import com.promenar.infinity.resources.explorer_editor_saving
import com.promenar.infinity.resources.explorer_editor_unsaved
import com.promenar.infinity.resources.fm_cancel
import com.promenar.infinity.resources.fm_error_io
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * 全空间统一 UTF-8 页内文本编辑器：使用 SHA-256 乐观并发校验防止静默覆盖外部修改，
 * 发生冲突时保留用户当前编辑缓冲区并提供显式重新加载入口。
 */
@Composable
internal fun FileTextEditorDialog(
    item: FileItem,
    location: FileLocation?,
    initialText: String,
    initialSha256: String,
    onSave: suspend (content: String, expectedSha256: String) -> FileItem,
    onReload: suspend () -> Pair<String, String>?,
    onSaved: (FileItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val noticeController = LocalInfinityNoticeController.current

    var baselineText by remember(item.ref, initialSha256) { mutableStateOf(initialText) }
    var currentSha256 by remember(item.ref, initialSha256) { mutableStateOf(initialSha256) }
    var text by rememberSaveable(item.ref.locationId, item.ref.path) { mutableStateOf(initialText) }
    var saving by remember { mutableStateOf(false) }
    var reloading by remember { mutableStateOf(false) }
    var conflictError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }

    val dirty = text != baselineText

    fun requestClose() {
        if (saving) return
        if (dirty) confirmDiscard = true else onDismiss()
    }

    InfinityFullscreenDialog(
        onDismissRequest = ::requestClose,
        systemBarColor = scheme.surfaceContainer,
    ) {
        BackHandler(enabled = !confirmDiscard) { requestClose() }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .navigationBarsPadding()
                .imePadding()
                .testTag("fm_text_editor_dialog"),
        ) {
            Surface(color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.XSmall),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
                    ) {
                        InfinityIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(Res.string.fm_cancel),
                            enabled = !saving,
                            onClick = ::requestClose,
                            modifier = Modifier.testTag("fm_text_editor_close"),
                        )
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinityHeaderTitle(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (dirty) {
                                    ProductionStatusChip(
                                        text = stringResource(Res.string.explorer_editor_unsaved),
                                        tone = ProductionTone.WARNING,
                                    )
                                }
                            }
                            val pathLabel = buildString {
                                location?.title?.takeIf { it.isNotBlank() }?.let {
                                    append(it)
                                    append(' ')
                                }
                                append(item.ref.path)
                            }
                            InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = true) {
                                Text(
                                    text = pathLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        InfinityPillButton(
                            text = stringResource(if (saving) Res.string.explorer_editor_saving else Res.string.explorer_editor_save),
                            icon = Icons.Rounded.Save,
                            tone = InfinityPillTone.PRIMARY,
                            compact = true,
                            enabled = !saving && !reloading && (dirty || conflictError),
                            onClick = {
                                if (saving) return@InfinityPillButton
                                saving = true
                                conflictError = false
                                errorMessage = null
                                scope.launch {
                                    try {
                                        val saved = onSave(text, currentSha256)
                                        baselineText = text
                                        saving = false
                                        noticeController?.show(
                                            InfinityNoticeSeverity.SUCCESS,
                                            getString(Res.string.explorer_editor_saved),
                                        )
                                        onSaved(saved)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (op: FileOpException) {
                                        saving = false
                                        if (op.code == FileOpCode.CONFLICT) {
                                            conflictError = true
                                            errorMessage = getString(Res.string.explorer_editor_conflict)
                                        } else {
                                            errorMessage = op.message ?: getString(opCodeReasonResource(op.code))
                                        }
                                    } catch (error: Exception) {
                                        saving = false
                                        errorMessage = error.message ?: getString(Res.string.fm_error_io)
                                    }
                                }
                            },
                            modifier = Modifier
                                .padding(end = InfinitySpacing.XSmall)
                                .testTag("fm_text_editor_save"),
                        )
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                }
            }

            AnimatedVisibility(
                visible = errorMessage != null,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                Surface(
                    color = scheme.errorContainer.copy(alpha = 0.5f),
                    shape = InfinityShapeTokens.Field,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small)
                        .border(0.5.dp, scheme.error.copy(alpha = 0.45f), InfinityShapeTokens.Field),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = scheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (conflictError) {
                            InfinityPillButton(
                                text = stringResource(Res.string.explorer_editor_reload),
                                icon = Icons.Rounded.Refresh,
                                tone = InfinityPillTone.NEUTRAL,
                                compact = true,
                                enabled = !reloading,
                                onClick = {
                                    reloading = true
                                    scope.launch {
                                        try {
                                            val reloaded = onReload()
                                            if (reloaded != null) {
                                                text = reloaded.first
                                                baselineText = reloaded.first
                                                currentSha256 = reloaded.second
                                                conflictError = false
                                                errorMessage = null
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (error: Exception) {
                                            errorMessage = error.message ?: getString(Res.string.fm_error_io)
                                        } finally {
                                            reloading = false
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("fm_text_editor_reload"),
                            )
                        }
                    }
                }
            }

            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium),
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (errorMessage != null && !conflictError) errorMessage = null
                    },
                    enabled = !saving && !reloading,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = InfinityMonospace,
                        color = scheme.onSurface,
                        lineHeight = 22.sp,
                    ).forInput(),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 360.dp)
                        .testTag("fm_text_editor_input"),
                )
            }
        }
    }

    if (confirmDiscard) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.explorer_editor_discard_title),
            message = stringResource(Res.string.explorer_editor_discard_msg),
            confirmText = stringResource(Res.string.explorer_editor_discard_confirm),
            cancelText = stringResource(Res.string.fm_cancel),
            isDestructive = true,
            onConfirm = {
                confirmDiscard = false
                onDismiss()
            },
            onCancel = { confirmDiscard = false },
        )
    }
}
