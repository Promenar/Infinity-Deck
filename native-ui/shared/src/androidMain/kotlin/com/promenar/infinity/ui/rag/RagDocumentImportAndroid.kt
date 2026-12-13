package com.promenar.infinity.ui.rag

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.ShareRequest
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.share.core.AndroidSafContentSource
import com.promenar.infinity.share.core.AndroidSafImportRequestFactory
import com.promenar.infinity.share.core.AndroidShareIndexScheduler
import com.promenar.infinity.share.core.SharedFileImporter
import kotlinx.coroutines.CancellationException

@Composable
actual fun rememberRagDocumentPicker(
    onPicked: (List<RagImportRequestItem>) -> Unit,
): (() -> Unit)? {
    // 预览与截图测试没有 ActivityResultRegistry，返回 null 隐藏系统文件选择器入口。
    val launcher = if (LocalActivityResultRegistryOwner.current != null) {
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                onPicked(
                    uris.map { uri ->
                        RagImportRequestItem(
                            source = uri.toString(),
                            displayName = uri.lastPathSegment,
                            platformHandle = uri,
                        )
                    },
                )
            }
        }
    } else {
        null
    }
    return remember(launcher) {
        if (launcher != null) {
            { launcher.launch(arrayOf("*/*")) }
        } else {
            null
        }
    }
}

/**
 * Android 知识库导入适配：复用原 SAF `AndroidSafContentSource` + `SharedFileImporter` 安全管线零回归。
 */
internal class AndroidRagDocumentImporter(
    private val app: InfinityApplication,
    private val workspaceRepository: IWorkspaceRepository,
    injectedImporter: SharedFileImporter? = null,
    injectedRequestFactory: ((Uri, String) -> ShareRequest)? = null,
) : RagDocumentImporter {
    private val sharedFileImporter: SharedFileImporter by lazy {
        injectedImporter ?: SharedFileImporter(
            source = AndroidSafContentSource(app.contentResolver),
            workspace = workspaceRepository,
            indexScheduler = AndroidShareIndexScheduler(app),
        )
    }

    private val importRequestFactory: (Uri, String) -> ShareRequest by lazy {
        injectedRequestFactory ?: AndroidSafImportRequestFactory(app.contentResolver)::create
    }

    override suspend fun importItems(
        items: List<RagImportRequestItem>,
        workspaceRootUuid: String,
        parentUuid: String,
    ): RagImportBatchOutcome {
        var importedCount = 0
        val failures = mutableListOf<String>()

        for (item in items) {
            val uri = (item.platformHandle as? Uri) ?: Uri.parse(item.source)
            try {
                val request = importRequestFactory(uri, workspaceRootUuid)
                val result = sharedFileImporter.import(
                    request = request,
                    workspaceRootUuid = workspaceRootUuid,
                    parentUuid = parentUuid,
                )
                importedCount += result.created.size
                failures += result.rejected.map { rejected ->
                    "${rejected.displayName} (${rejected.reason?.name ?: "Rejected"})"
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val displayName = uri.lastPathSegment
                    ?: item.displayName
                    ?: app.getString(R.string.rag_import_unknown_file)
                val reason = failure.message?.take(80)
                    ?: app.getString(R.string.rag_import_unknown_error)
                failures += "$displayName - $reason"
            }
        }

        return RagImportBatchOutcome(
            importedCount = importedCount,
            failures = failures,
        )
    }
}
