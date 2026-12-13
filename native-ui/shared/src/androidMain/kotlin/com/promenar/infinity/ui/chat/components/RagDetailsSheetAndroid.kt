package com.promenar.infinity.ui.chat.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import com.promenar.infinity.R
import com.promenar.infinity.ui.library.LocalOpenLibraryDocument

@Composable
internal actual fun currentOpenLibraryDocument(): ((documentId: String, chunkContent: String?) -> Unit)? =
    LocalRagOpenLibraryDocument.current ?: LocalOpenLibraryDocument.current

/** Android 兼容属性：保留 [RagDetailsTab.labelRes] 供尚未迁移的 Android 测试/调用方使用。 */
@get:StringRes
val RagDetailsTab.labelRes: Int
    get() = when (this) {
        RagDetailsTab.Retrieved -> R.string.rag_details_tab_retrieved
        RagDetailsTab.WebSearch -> R.string.rag_details_tab_web_search
        RagDetailsTab.KnowledgeGraph -> R.string.rag_details_tab_knowledge_graph
    }
