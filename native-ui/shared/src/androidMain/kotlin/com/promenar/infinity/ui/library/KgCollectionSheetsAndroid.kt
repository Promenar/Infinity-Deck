package com.promenar.infinity.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.ui.theme.InfinitySpacing

/** Android 兼容属性：保留原有 `@StringRes` 访问入口。 */
@get:StringRes
internal val FolderGraphMode.label: Int
    get() = when (this) {
        FolderGraphMode.WORK -> R.string.ks_folder_mode_work
        FolderGraphMode.SHARED -> R.string.ks_folder_mode_shared
        FolderGraphMode.MERGE_PARENT -> R.string.ks_folder_mode_merge
    }

/** Android 兼容属性：保留原有 `@StringRes` 描述入口。 */
@get:StringRes
internal val FolderGraphMode.description: Int
    get() = when (this) {
        FolderGraphMode.WORK -> R.string.ks_folder_mode_work_desc
        FolderGraphMode.SHARED -> R.string.ks_folder_mode_shared_desc
        FolderGraphMode.MERGE_PARENT -> R.string.ks_folder_mode_merge_desc
    }

@Composable
internal fun SectionHeader(@StringRes label: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = InfinitySpacing.Large, bottom = InfinitySpacing.XSmall),
    )
}

@Composable
internal fun KgBatchExtractionHost(
    app: InfinityApplication,
    target: KgBatchTarget,
    onQueued: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val host = remember(app) { AndroidLibraryKgActionsHost(app) }
    KgBatchExtractionHost(
        kgHost = host,
        target = target,
        onQueued = onQueued,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun KgCollectionSettingsHost(
    app: InfinityApplication,
    title: String,
    folderId: String?,
    collectionId: String?,
    onDismiss: () -> Unit,
) {
    val host = remember(app) { AndroidLibraryKgActionsHost(app) }
    KgCollectionSettingsHost(
        kgHost = host,
        title = title,
        folderId = folderId,
        collectionId = collectionId,
        onDismiss = onDismiss,
    )
}
