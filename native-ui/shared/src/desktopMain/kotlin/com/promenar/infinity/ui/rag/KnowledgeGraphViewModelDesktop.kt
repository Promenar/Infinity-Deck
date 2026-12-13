package com.promenar.infinity.ui.rag

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.desktop.DesktopWave3RagLibraryRuntime
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyKnowledgeGraphViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory = error("桌面宿主请使用 KnowledgeGraphViewModel.factory(runtime, database) 装配")

/** Desktop 装配工厂：对接 [DesktopWave3RagLibraryRuntime] 知识图谱仓储与 [GraphStore]。 */
fun KnowledgeGraphViewModel.Companion.factory(
    runtime: DesktopWave3RagLibraryRuntime,
    database: InfinityDatabase,
): ViewModelProvider.Factory = factory(
    repo = runtime.knowledgeGraphRepository,
    graphStore = GraphStore(database),
    database = database,
)
