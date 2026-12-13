package com.promenar.infinity.ui.library

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.rag.KgDocumentSetting

/** Android 兼容辅助：保留原有 `@StringRes` 返回签名供既有调用方与测试使用。 */
@StringRes
internal fun KgDocumentSetting.rowLabel(): Int = when (this) {
    KgDocumentSetting.FOLLOW_FOLDER -> R.string.kda_mode_follow
    KgDocumentSetting.STANDALONE -> R.string.kda_mode_standalone
    KgDocumentSetting.SHARED -> R.string.kda_mode_shared
    KgDocumentSetting.COLLECTION -> R.string.kda_mode_collection
}

@Composable
internal fun DocumentCollectionAssignmentSheet(
    app: InfinityApplication,
    documentId: String,
    documentName: String,
    onChanged: () -> Unit,
    onDismiss: () -> Unit,
) = DocumentCollectionAssignmentSheet(
    database = app.database,
    documentId = documentId,
    documentName = documentName,
    onChanged = onChanged,
    onDismiss = onDismiss,
)

@Composable
internal fun DocumentCollectionAssignmentSheet(
    app: InfinityApplication,
    documents: List<AssignmentDocument>,
    onChanged: () -> Unit,
    onDismiss: () -> Unit,
) = DocumentCollectionAssignmentSheet(
    database = app.database,
    documents = documents,
    onChanged = onChanged,
    onDismiss = onDismiss,
)
